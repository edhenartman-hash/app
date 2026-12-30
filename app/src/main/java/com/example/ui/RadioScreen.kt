package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SocialPlatform
import com.example.player.AudioSpectrumSnapshot
import com.example.player.RadioPlaybackStatus
import com.example.player.RadioUiState
import com.example.ui.components.NeonFloatingTag
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SocialLinksBar
import com.example.ui.components.SocialSettingsSheet
import com.example.ui.components.formatTimerSeconds
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.BroadcastError
import com.example.ui.theme.ChromeWhite
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VoidBackground

@Composable
fun RadioScreen(
    uiState: RadioUiState,
    spectrum: AudioSpectrumSnapshot,
    onTogglePlayPause: () -> Unit,
    onReconnect: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSaveSocialLinks: (whatsapp: String, instagram: String, facebook: String) -> Unit,
    onOpenSocialPlatform: (SocialPlatform) -> Unit,
    onShareRadio: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.userMessage) {
        val msg = uiState.userMessage
        if (!msg.isNullOrEmpty()) {
            snackbarHostState.showSnackbar(msg)
            onMessageShown()
        }
    }

    Scaffold(
        containerColor = VoidBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed atmospheric studio backdrop
            val previewBg = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_retro_studio_bg)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_retro_studio_bg,
                contentDescription = null,
                placeholder = previewBg,
                error = previewBg,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            // Balanced dark vignette so the vibrant boombox background stands out while preserving crisp UI contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                VoidBackground.copy(alpha = 0.62f),
                                VoidBackground.copy(alpha = 0.28f),
                                VoidBackground.copy(alpha = 0.34f),
                                VoidBackground.copy(alpha = 0.72f),
                            )
                        )
                    ),
            )

            // Subtle bass-reactive neon pulse overlay when playing
            val ambientAlpha = if (uiState.isPlaying && spectrum.isActive) {
                0.04f + spectrum.bass * 0.14f
            } else {
                0.0f
            }
            if (ambientAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    NeonCyan.copy(alpha = ambientAlpha * 0.65f),
                                    NeonMagenta.copy(alpha = ambientAlpha),
                                    Color.Transparent,
                                ),
                                radius = 1100f,
                            )
                        ),
                )
            }

            // Adaptive content shell (Compact single column vs Expanded two-pane studio)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val isWideLayout = maxWidth >= 600.dp

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            NeonFloatingTag(
                                spectrum = spectrum,
                                playbackStatus = uiState.playbackStatus,
                                liveTrackTitle = uiState.liveTrackTitle,
                                parsedArtist = uiState.parsedArtist,
                                parsedSongTitle = uiState.parsedSongTitle,
                                coverArtwork = uiState.coverArtwork,
                                modifier = Modifier.widthIn(max = 380.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            StationTopHeader(
                                uiState = uiState,
                                onOpenTimer = { showTimerSheet = true },
                                onShare = onShareRadio,
                                onOpenSettings = { showSettingsSheet = true },
                            )
                            NowPlayingInfo(uiState = uiState)
                            PlaybackControlsSection(
                                uiState = uiState,
                                spectrum = spectrum,
                                onTogglePlayPause = onTogglePlayPause,
                                onReconnect = onReconnect,
                                onVolumeChange = onVolumeChange,
                                onToggleMute = onToggleMute,
                            )
                            SocialLinksBar(
                                onOpenPlatform = onOpenSocialPlatform,
                                modifier = Modifier.widthIn(max = 460.dp),
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StationTopHeader(
                            uiState = uiState,
                            onOpenTimer = { showTimerSheet = true },
                            onShare = onShareRadio,
                            onOpenSettings = { showSettingsSheet = true },
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        NeonFloatingTag(
                            spectrum = spectrum,
                            playbackStatus = uiState.playbackStatus,
                            liveTrackTitle = uiState.liveTrackTitle,
                            parsedArtist = uiState.parsedArtist,
                            parsedSongTitle = uiState.parsedSongTitle,
                            coverArtwork = uiState.coverArtwork,
                            modifier = Modifier.widthIn(max = 380.dp),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        NowPlayingInfo(uiState = uiState)

                        Spacer(modifier = Modifier.height(16.dp))

                        PlaybackControlsSection(
                            uiState = uiState,
                            spectrum = spectrum,
                            onTogglePlayPause = onTogglePlayPause,
                            onReconnect = onReconnect,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = onToggleMute,
                            modifier = Modifier.widthIn(max = 440.dp),
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        SocialLinksBar(
                            onOpenPlatform = onOpenSocialPlatform,
                            modifier = Modifier.widthIn(max = 460.dp),
                        )
                    }
                }
            }
        }
    }

    if (showTimerSheet) {
        SleepTimerSheet(
            activeMinutes = uiState.sleepTimerMinutes,
            remainingSec = uiState.sleepTimerRemainingSec,
            onSelectMinutes = onSetSleepTimer,
            onDismiss = { showTimerSheet = false },
        )
    }

    if (showSettingsSheet) {
        SocialSettingsSheet(
            currentLinks = uiState.socialLinks,
            bitrateKbps = uiState.bitrateKbps,
            onSave = onSaveSocialLinks,
            onDismiss = { showSettingsSheet = false },
        )
    }
}

@Composable
private fun StationTopHeader(
    uiState: RadioUiState,
    onOpenTimer: () -> Unit,
    onShare: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Subtle utility bar for Sleep Timer, Share, and Social Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                status = uiState.playbackStatus,
                sleepRemainingSec = uiState.sleepTimerRemainingSec,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenTimer,
                    modifier = Modifier.testTag("timer_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = stringResource(R.string.action_sleep_timer),
                        tint = if (uiState.sleepTimerRemainingSec != null) NeonCyan else ChromeWhite.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = ChromeWhite.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = ChromeWhite.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Highlighted "Retrô Sigma" display wordmark with layered neon glow
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.station_name).uppercase(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    shadow = Shadow(
                        color = NeonMagenta.copy(alpha = 0.85f),
                        offset = Offset(0f, 0f),
                        blurRadius = 26f,
                    ),
                ),
                color = NeonMagenta.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.station_name).uppercase(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    brush = Brush.linearGradient(
                        colors = listOf(NeonCyan, ChromeWhite, NeonMagenta),
                    ),
                    shadow = Shadow(
                        color = NeonCyan.copy(alpha = 0.72f),
                        offset = Offset(0f, 2f),
                        blurRadius = 12f,
                    ),
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("station_title"),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (uiState.bitrateKbps != null && uiState.bitrateKbps > 0) {
                "${stringResource(R.string.station_tagline)} • ${uiState.bitrateKbps} KBPS"
            } else {
                stringResource(R.string.station_tagline)
            },
            style = MaterialTheme.typography.labelSmall,
            color = NeonCyan.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatusPill(
    status: RadioPlaybackStatus,
    sleepRemainingSec: Int?,
) {
    val dotColor by animateColorAsState(
        targetValue = when (status) {
            RadioPlaybackStatus.PLAYING -> NeonMagenta
            RadioPlaybackStatus.BUFFERING -> BroadcastAmber
            RadioPlaybackStatus.ERROR -> BroadcastError
            RadioPlaybackStatus.READY, RadioPlaybackStatus.PAUSED -> NeonCyan.copy(alpha = 0.6f)
        },
        animationSpec = tween(250),
        label = "status_dot_color",
    )

    val labelText = when {
        sleepRemainingSec != null && sleepRemainingSec > 0 ->
            formatTimerSeconds(sleepRemainingSec)
        status == RadioPlaybackStatus.PLAYING -> stringResource(R.string.status_live)
        status == RadioPlaybackStatus.BUFFERING -> stringResource(R.string.status_buffering)
        status == RadioPlaybackStatus.ERROR -> "OFFLINE"
        status == RadioPlaybackStatus.PAUSED -> stringResource(R.string.status_paused)
        else -> "ONLINE"
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = GlassCardSurface,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall,
                color = ChromeWhite,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NowPlayingInfo(uiState: RadioUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = when {
                uiState.playbackStatus == RadioPlaybackStatus.ERROR ->
                    stringResource(R.string.status_error)
                !uiState.parsedSongTitle.isNullOrBlank() -> uiState.parsedSongTitle
                !uiState.liveTrackTitle.isNullOrBlank() -> uiState.liveTrackTitle
                else -> stringResource(R.string.default_track_title)
            },
            style = MaterialTheme.typography.titleLarge,
            color = if (uiState.playbackStatus == RadioPlaybackStatus.ERROR) {
                BroadcastError
            } else {
                ChromeWhite
            },
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (!uiState.parsedArtist.isNullOrBlank()) {
                uiState.parsedArtist
            } else {
                stringResource(R.string.default_track_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (!uiState.parsedArtist.isNullOrBlank()) NeonCyan else MutedLavender,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaybackControlsSection(
    uiState: RadioUiState,
    spectrum: AudioSpectrumSnapshot,
    onTogglePlayPause: () -> Unit,
    onReconnect: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Glowing main Play / Pause / Reconnect control
        val isError = uiState.playbackStatus == RadioPlaybackStatus.ERROR
        val isBuffering = uiState.isBuffering
        val isPlaying = uiState.isPlaying
        val pulseGlow = if (isPlaying && spectrum.isActive) 0.45f + spectrum.bass * 0.45f else 0.35f

        Box(contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.size(86.dp),
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(
                    width = 2.dp,
                    brush = Brush.linearGradient(
                        colors = if (isError) {
                            listOf(BroadcastError, BroadcastAmber)
                        } else {
                            listOf(
                                NeonCyan.copy(alpha = pulseGlow),
                                NeonViolet.copy(alpha = pulseGlow),
                                NeonMagenta.copy(alpha = pulseGlow),
                            )
                        }
                    ),
                ),
            ) {}

            Surface(
                onClick = if (isError) onReconnect else onTogglePlayPause,
                shape = CircleShape,
                color = VoidBackground,
                modifier = Modifier
                    .size(72.dp)
                    .testTag(if (isError) "reconnect_button" else "play_pause_button"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = if (isError) {
                                    listOf(BroadcastError, BroadcastAmber)
                                } else {
                                    listOf(NeonCyan, NeonMagenta)
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isBuffering -> CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = VoidBackground,
                            strokeWidth = 3.dp,
                        )
                        isError -> Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_reconnect),
                            tint = VoidBackground,
                            modifier = Modifier.size(34.dp),
                        )
                        isPlaying -> Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.action_pause),
                            tint = VoidBackground,
                            modifier = Modifier.size(36.dp),
                        )
                        else -> Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.action_play),
                            tint = VoidBackground,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
            }
        }

        // Sleek volume slider pill
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GlassCardSurface,
            border = BorderStroke(1.dp, SubtleOutline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mute_button"),
                ) {
                    Icon(
                        imageVector = if (uiState.isMuted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = stringResource(
                            if (uiState.isMuted) R.string.action_unmute else R.string.action_mute
                        ),
                        tint = if (uiState.isMuted) NeonMagenta else NeonCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Slider(
                    value = if (uiState.isMuted) 0f else uiState.volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChromeWhite,
                        activeTrackColor = NeonCyan,
                        inactiveTrackColor = SubtleOutline,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("volume_slider"),
                )

                Text(
                    text = stringResource(
                        R.string.volume_percent_format,
                        ((if (uiState.isMuted) 0f else uiState.volume) * 100f).toInt(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedLavender,
                    modifier = Modifier.padding(end = 12.dp, start = 4.dp),
                )
            }
        }
    }
}
