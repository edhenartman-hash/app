package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SocialPlatform
import com.example.ui.theme.ChromeWhite
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.InstagramOrange
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.WhatsAppGreen

/**
 * Glass dock displaying luminous social media access symbols for WhatsApp, Instagram, and Facebook.
 */
@Composable
fun SocialLinksBar(
    onOpenPlatform: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("social_links_bar"),
        shape = RoundedCornerShape(28.dp),
        color = GlassCardSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.social_section_label),
                style = MaterialTheme.typography.labelSmall,
                color = MutedLavender,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SocialIconButton(
                    iconRes = R.drawable.ic_whatsapp,
                    label = stringResource(R.string.social_whatsapp),
                    contentDesc = stringResource(R.string.social_whatsapp_cd),
                    accentColors = listOf(WhatsAppGreen, WhatsAppGreen.copy(alpha = 0.7f)),
                    borderTint = WhatsAppGreen.copy(alpha = 0.65f),
                    testTag = "social_whatsapp_button",
                    onClick = { onOpenPlatform(SocialPlatform.WHATSAPP) },
                )

                SocialIconButton(
                    iconRes = R.drawable.ic_instagram,
                    label = stringResource(R.string.social_instagram),
                    contentDesc = stringResource(R.string.social_instagram_cd),
                    accentColors = listOf(InstagramPink, InstagramOrange),
                    borderTint = InstagramPink.copy(alpha = 0.7f),
                    testTag = "social_instagram_button",
                    onClick = { onOpenPlatform(SocialPlatform.INSTAGRAM) },
                )

                SocialIconButton(
                    iconRes = R.drawable.ic_facebook,
                    label = stringResource(R.string.social_facebook),
                    contentDesc = stringResource(R.string.social_facebook_cd),
                    accentColors = listOf(FacebookBlue, FacebookBlue.copy(alpha = 0.75f)),
                    borderTint = FacebookBlue.copy(alpha = 0.7f),
                    testTag = "social_facebook_button",
                    onClick = { onOpenPlatform(SocialPlatform.FACEBOOK) },
                )
            }
        }
    }
}

@Composable
private fun SocialIconButton(
    @DrawableRes iconRes: Int,
    label: String,
    contentDesc: String,
    accentColors: List<Color>,
    borderTint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, borderTint),
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            colors = accentColors.map { it.copy(alpha = 0.24f) }
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = ChromeWhite,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ChromeWhite.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
