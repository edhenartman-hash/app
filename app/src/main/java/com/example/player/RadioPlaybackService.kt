package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyHeaders
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.data.RadioPreferencesRepository

@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer

    override fun onCreate() {
        super.onCreate()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelName(R.string.notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_radio_notification)
            }
        setMediaNotificationProvider(notificationProvider)

        val reactiveProcessor = AudioReactiveProcessor()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(reactiveProcessor))
                    .build()
            }
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("RetroSigmaWebRadio/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(mapOf("Icy-MetaData" to "1"))

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onMetadata(metadata: Metadata) {
                for (i in 0 until metadata.length()) {
                    when (val entry = metadata[i]) {
                        is IcyHeaders -> {
                            if (entry.bitrate != FormatUnknown.NO_VALUE && entry.bitrate > 0) {
                                AudioSpectrumBridge.setBitrate(entry.bitrate / 1000)
                            }
                        }
                        is IcyInfo -> {
                            val title = entry.title?.trim()
                            if (!title.isNullOrEmpty()) {
                                AudioSpectrumBridge.setTrackTitle(title)
                            }
                            val icyUrl = entry.url?.trim()
                            if (!icyUrl.isNullOrEmpty() && isLikelyImageUrl(icyUrl)) {
                                AudioSpectrumBridge.setStreamArtwork(CoverArtwork.RemoteUrl(icyUrl))
                            }
                        }
                    }
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                val metaTitle = mediaMetadata.title?.toString()?.trim()
                if (!metaTitle.isNullOrEmpty() &&
                    !metaTitle.equals(RadioPreferencesRepository.STATION_NAME, ignoreCase = true)
                ) {
                    AudioSpectrumBridge.setTrackTitle(metaTitle)
                }

                val embeddedBytes = mediaMetadata.artworkData
                val artworkUri = mediaMetadata.artworkUri?.toString()?.trim()
                when {
                    embeddedBytes != null && embeddedBytes.isNotEmpty() -> {
                        AudioSpectrumBridge.setStreamArtwork(CoverArtwork.EmbeddedBytes(embeddedBytes))
                    }
                    !artworkUri.isNullOrEmpty() && isLikelyImageUrl(artworkUri) -> {
                        AudioSpectrumBridge.setStreamArtwork(CoverArtwork.RemoteUrl(artworkUri))
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    AudioSpectrumBridge.clearSpectrum()
                }
            }
        })

        player.setMediaItem(buildRadioMediaItem())

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AudioSpectrumBridge.clearSpectrum()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private object FormatUnknown {
            const val NO_VALUE = -1
        }

        private fun isLikelyImageUrl(url: String): Boolean {
            val lower = url.lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
            val path = lower.substringBefore('?')
            return path.endsWith(".jpg") ||
                path.endsWith(".jpeg") ||
                path.endsWith(".png") ||
                path.endsWith(".webp")
        }

        fun buildRadioMediaItem(): MediaItem {
            val metadata = MediaMetadata.Builder()
                .setTitle(RadioPreferencesRepository.STATION_NAME)
                .setArtist("Web Rádio • Ao Vivo")
                .setStation(RadioPreferencesRepository.STATION_NAME)
                .setIsPlayable(true)
                .build()

            return MediaItem.Builder()
                .setMediaId("retro_sigma_live_stream")
                .setUri(RadioPreferencesRepository.STREAM_URL)
                .setMediaMetadata(metadata)
                .build()
        }
    }
}
