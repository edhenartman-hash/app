package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RadioPreferencesRepository
import com.example.data.SocialLinks
import com.example.ui.theme.ChromeWhite
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VoidBackground
import com.example.ui.theme.WhatsAppGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    activeMinutes: Int?,
    remainingSec: Int?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = listOf<Int?>(null, 15, 30, 45, 60, 90)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepIndigoSurface,
        contentColor = ChromeWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = null,
                    tint = NeonCyan,
                )
                Text(
                    text = stringResource(R.string.timer_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ChromeWhite,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.timer_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLavender,
            )

            if (remainingSec != null && remainingSec > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedSurface,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = stringResource(
                            R.string.timer_remaining_format,
                            formatTimerSeconds(remainingSec),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                options.forEach { minutes ->
                    val isSelected = activeMinutes == minutes
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectMinutes(minutes)
                            onDismiss()
                        },
                        label = {
                            Text(
                                text = if (minutes == null) {
                                    stringResource(R.string.timer_off)
                                } else {
                                    stringResource(R.string.timer_minutes_format, minutes)
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ElevatedSurface,
                            labelColor = ChromeWhite,
                            selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                            selectedLabelColor = NeonCyan,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = SubtleOutline,
                            selectedBorderColor = NeonCyan,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("timer_chip_${minutes ?: "off"}"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialSettingsSheet(
    currentLinks: SocialLinks,
    bitrateKbps: Int?,
    onSave: (whatsapp: String, instagram: String, facebook: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var whatsapp by remember(currentLinks.whatsapp) { mutableStateOf(currentLinks.whatsapp) }
    var instagram by remember(currentLinks.instagram) { mutableStateOf(currentLinks.instagram) }
    var facebook by remember(currentLinks.facebook) { mutableStateOf(currentLinks.facebook) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeonCyan,
        unfocusedBorderColor = SubtleOutline,
        focusedLabelColor = NeonCyan,
        unfocusedLabelColor = MutedLavender,
        cursorColor = NeonCyan,
        focusedTextColor = ChromeWhite,
        unfocusedTextColor = ChromeWhite,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepIndigoSurface,
        contentColor = ChromeWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = ChromeWhite,
            )
            Text(
                text = stringResource(R.string.settings_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLavender,
            )

            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it },
                label = { Text(stringResource(R.string.settings_whatsapp_label)) },
                placeholder = { Text(stringResource(R.string.settings_whatsapp_hint)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_whatsapp),
                        contentDescription = null,
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_whatsapp_input"),
            )

            OutlinedTextField(
                value = instagram,
                onValueChange = { instagram = it },
                label = { Text(stringResource(R.string.settings_instagram_label)) },
                placeholder = { Text(stringResource(R.string.settings_instagram_hint)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_instagram),
                        contentDescription = null,
                        tint = InstagramPink,
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_instagram_input"),
            )

            OutlinedTextField(
                value = facebook,
                onValueChange = { facebook = it },
                label = { Text(stringResource(R.string.settings_facebook_label)) },
                placeholder = { Text(stringResource(R.string.settings_facebook_hint)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_facebook),
                        contentDescription = null,
                        tint = FacebookBlue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_facebook_input"),
            )

            // Stream details info box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElevatedSurface,
                border = BorderStroke(1.dp, SubtleOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Radio,
                            contentDescription = null,
                            tint = NeonMagenta,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_stream_info_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = ChromeWhite,
                        )
                    }
                    Text(
                        text = RadioPreferencesRepository.STREAM_URL,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedLavender,
                    )
                    if (bitrateKbps != null && bitrateKbps > 0) {
                        Text(
                            text = "$bitrateKbps kbps • AO VIVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, SubtleOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("settings_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_close), color = ChromeWhite)
                }
                Button(
                    onClick = {
                        onSave(whatsapp, instagram, facebook)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = VoidBackground,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("settings_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

fun formatTimerSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
