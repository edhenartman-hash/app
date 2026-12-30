package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.RadioPreferencesRepository
import com.example.data.SocialPlatform
import com.example.player.RadioViewModel
import com.example.ui.RadioScreen
import com.example.ui.theme.RetroSigmaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RadioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            RetroSigmaTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val spectrum by viewModel.spectrumFlow.collectAsStateWithLifecycle()

                // Request notification permission on Android 13+ so media controls appear cleanly
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { /* Gracefully continue playback regardless of notification consent */ }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                RadioScreen(
                    uiState = uiState,
                    spectrum = spectrum,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onReconnect = viewModel::reconnect,
                    onVolumeChange = viewModel::setVolume,
                    onToggleMute = viewModel::toggleMute,
                    onSetSleepTimer = viewModel::setSleepTimer,
                    onSaveSocialLinks = viewModel::saveSocialLinks,
                    onOpenSocialPlatform = { platform ->
                        val raw = when (platform) {
                            SocialPlatform.WHATSAPP -> uiState.socialLinks.whatsapp
                            SocialPlatform.INSTAGRAM -> uiState.socialLinks.instagram
                            SocialPlatform.FACEBOOK -> uiState.socialLinks.facebook
                        }
                        val targetUrl = RadioPreferencesRepository.resolveSocialUrl(platform, raw)
                        openExternalUrl(targetUrl)
                    },
                    onShareRadio = { shareRadio() },
                    onMessageShown = viewModel::clearMessage,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.connectController()
    }

    override fun onStop() {
        viewModel.disconnectController()
        super.onStop()
    }

    private fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.showMessage(getString(R.string.social_open_error))
        }
    }

    private fun shareRadio() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.station_name))
            putExtra(Intent.EXTRA_TEXT, getString(R.string.share_message))
        }
        startActivity(
            Intent.createChooser(shareIntent, getString(R.string.share_chooser_title))
        )
    }
}
