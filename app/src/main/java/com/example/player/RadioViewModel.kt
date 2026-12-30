package com.example.player

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.RadioPreferencesRepository
import com.example.data.SocialLinks
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RadioPlaybackStatus {
    READY,
    BUFFERING,
    PLAYING,
    PAUSED,
    ERROR,
}

data class RadioUiState(
    val playbackStatus: RadioPlaybackStatus = RadioPlaybackStatus.READY,
    val liveTrackTitle: String? = null,
    val parsedArtist: String? = null,
    val parsedSongTitle: String? = null,
    val coverArtwork: CoverArtwork = CoverArtwork.Default,
    val bitrateKbps: Int? = null,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val sleepTimerRemainingSec: Int? = null,
    val sleepTimerMinutes: Int? = null,
    val socialLinks: SocialLinks = SocialLinks(),
    val userMessage: String? = null,
) {
    val isPlaying: Boolean get() = playbackStatus == RadioPlaybackStatus.PLAYING
    val isBuffering: Boolean get() = playbackStatus == RadioPlaybackStatus.BUFFERING
}

class RadioViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = RadioPreferencesRepository(application)
    private val artworkRepository = ArtworkRepository()

    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    val spectrumFlow: StateFlow<AudioSpectrumSnapshot> = AudioSpectrumBridge.snapshot

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var lastNonZeroVolume: Float = 1.0f
    private var sleepTimerJob: Job? = null
    private var artworkLookupJob: Job? = null
    private var metadataPollJob: Job? = null
    private var lastResolvedTitle: String? = null
    private var userRequestedPlay = false

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            syncPlaybackState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncPlaybackState()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            syncPlaybackState()
        }

        override fun onPlayerError(error: PlaybackException) {
            AudioSpectrumBridge.clearSpectrum()
            _uiState.update {
                it.copy(
                    playbackStatus = RadioPlaybackStatus.ERROR,
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            preferences.socialLinksFlow.collect { links ->
                _uiState.update { it.copy(socialLinks = links) }
            }
        }
        viewModelScope.launch {
            preferences.volumeFlow.collect { savedVol ->
                if (savedVol > 0f) {
                    lastNonZeroVolume = savedVol
                }
                _uiState.update {
                    it.copy(
                        volume = savedVol,
                        isMuted = savedVol <= 0.001f,
                    )
                }
                mediaController?.volume = savedVol
            }
        }
        viewModelScope.launch {
            AudioSpectrumBridge.liveTrackTitle.collect { title ->
                _uiState.update { it.copy(liveTrackTitle = title) }
                resolveArtworkForTitle(title)
            }
        }
        viewModelScope.launch {
            AudioSpectrumBridge.streamArtwork.collect { embeddedOrUrl ->
                if (embeddedOrUrl != null) {
                    _uiState.update { it.copy(coverArtwork = embeddedOrUrl) }
                }
            }
        }
        viewModelScope.launch {
            AudioSpectrumBridge.liveBitrateKbps.collect { kbps ->
                _uiState.update { it.copy(bitrateKbps = kbps) }
            }
        }
        startMetadataPolling()
    }

    private fun resolveArtworkForTitle(rawTitle: String?) {
        val normalized = rawTitle?.trim()
        if (normalized.isNullOrEmpty() || normalized.equals(lastResolvedTitle, ignoreCase = true)) {
            return
        }
        lastResolvedTitle = normalized

        val parsed = artworkRepository.parseTrackTitle(normalized)
        _uiState.update {
            it.copy(
                parsedArtist = parsed?.artist,
                parsedSongTitle = parsed?.songTitle,
            )
        }

        if (parsed == null) {
            _uiState.update { it.copy(coverArtwork = CoverArtwork.Default) }
            return
        }

        artworkLookupJob?.cancel()
        artworkLookupJob = viewModelScope.launch {
            val coverUrl = artworkRepository.fetchCoverUrl(parsed)
            if (coverUrl != null) {
                AudioSpectrumBridge.setResolvedArtworkUrl(coverUrl)
                _uiState.update { it.copy(coverArtwork = CoverArtwork.RemoteUrl(coverUrl)) }
            } else if (AudioSpectrumBridge.streamArtwork.value == null) {
                _uiState.update { it.copy(coverArtwork = CoverArtwork.Default) }
            }
        }
    }

    private fun startMetadataPolling() {
        metadataPollJob?.cancel()
        metadataPollJob = viewModelScope.launch {
            // Do an immediate fetch so cover/title can appear quickly, then poll gently every 15s
            while (true) {
                val polledTitle = artworkRepository.fetchServerNowPlayingTitle(
                    RadioPreferencesRepository.STREAM_URL
                )
                if (!polledTitle.isNullOrBlank()) {
                    val current = _uiState.value.liveTrackTitle
                    if (current.isNullOrBlank() || !current.equals(polledTitle, ignoreCase = true)) {
                        AudioSpectrumBridge.setTrackTitle(polledTitle)
                    }
                }
                delay(15_000L)
            }
        }
    }

    fun connectController() {
        if (controllerFuture != null) return
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, RadioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    controller.volume = if (_uiState.value.isMuted) 0f else _uiState.value.volume
                    syncPlaybackState()
                    if (userRequestedPlay) {
                        userRequestedPlay = false
                        startLiveStream(controller)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun disconnectController() {
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller == null) {
            userRequestedPlay = true
            _uiState.update { it.copy(playbackStatus = RadioPlaybackStatus.BUFFERING) }
            connectController()
            return
        }

        if (controller.isPlaying || _uiState.value.playbackStatus == RadioPlaybackStatus.BUFFERING) {
            controller.pause()
            AudioSpectrumBridge.clearSpectrum()
            _uiState.update { it.copy(playbackStatus = RadioPlaybackStatus.PAUSED) }
        } else {
            startLiveStream(controller)
        }
    }

    fun reconnect() {
        val controller = mediaController
        if (controller == null) {
            userRequestedPlay = true
            _uiState.update { it.copy(playbackStatus = RadioPlaybackStatus.BUFFERING) }
            connectController()
            return
        }
        controller.stop()
        controller.clearMediaItems()
        controller.setMediaItem(RadioPlaybackService.buildRadioMediaItem())
        startLiveStream(controller)
    }

    private fun startLiveStream(controller: MediaController) {
        if (controller.mediaItemCount == 0) {
            controller.setMediaItem(RadioPlaybackService.buildRadioMediaItem())
        }
        _uiState.update { it.copy(playbackStatus = RadioPlaybackStatus.BUFFERING) }
        controller.prepare()
        controller.play()
    }

    private fun syncPlaybackState() {
        val controller = mediaController ?: return
        val status = when {
            controller.playerError != null -> RadioPlaybackStatus.ERROR
            controller.playbackState == Player.STATE_BUFFERING -> RadioPlaybackStatus.BUFFERING
            controller.isPlaying -> RadioPlaybackStatus.PLAYING
            controller.playbackState == Player.STATE_READY && !controller.playWhenReady ->
                RadioPlaybackStatus.PAUSED
            controller.playbackState == Player.STATE_IDLE -> RadioPlaybackStatus.READY
            else -> RadioPlaybackStatus.PAUSED
        }
        _uiState.update { it.copy(playbackStatus = status) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            lastNonZeroVolume = clamped
        }
        mediaController?.volume = clamped
        _uiState.update {
            it.copy(
                volume = clamped,
                isMuted = clamped <= 0.001f,
            )
        }
        viewModelScope.launch {
            preferences.saveVolume(clamped)
        }
    }

    fun toggleMute() {
        if (_uiState.value.isMuted) {
            setVolume(lastNonZeroVolume.coerceAtLeast(0.5f))
        } else {
            lastNonZeroVolume = _uiState.value.volume.coerceAtLeast(0.5f)
            mediaController?.volume = 0f
            _uiState.update { it.copy(volume = 0f, isMuted = true) }
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update {
                it.copy(sleepTimerRemainingSec = null, sleepTimerMinutes = null)
            }
            return
        }

        val totalSec = minutes * 60
        _uiState.update {
            it.copy(sleepTimerRemainingSec = totalSec, sleepTimerMinutes = minutes)
        }

        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            // Pause radio automatically when timer finishes
            mediaController?.pause()
            AudioSpectrumBridge.clearSpectrum()
            _uiState.update {
                it.copy(
                    playbackStatus = RadioPlaybackStatus.PAUSED,
                    sleepTimerRemainingSec = null,
                    sleepTimerMinutes = null,
                )
            }
        }
    }

    fun saveSocialLinks(whatsapp: String, instagram: String, facebook: String) {
        viewModelScope.launch {
            preferences.saveSocialLinks(
                SocialLinks(
                    whatsapp = whatsapp,
                    instagram = instagram,
                    facebook = facebook,
                )
            )
            _uiState.update { it.copy(userMessage = "Links salvos com sucesso") }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(userMessage = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        artworkLookupJob?.cancel()
        metadataPollJob?.cancel()
        disconnectController()
        super.onCleared()
    }
}
