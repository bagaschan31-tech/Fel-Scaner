package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ConfirmDialogState
import com.example.model.NavTab
import com.example.model.ThemeMode
import com.example.model.ToastMessage
import com.example.model.ToastTone
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionConfig
import com.example.util.Constants

@Composable
fun FelScanTopBar(
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    showBackButton: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showBackButton && onBackClick != null) {
                Surface(
                    shape = CircleShape,
                    color = glass.cardFillElevated,
                    border = BorderStroke(1.dp, glass.cardSpecularTop.copy(alpha = 0.7f)),
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("topbar_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            FelScanBrandMark(size = 40.dp)

            Column {
                Text(
                    text = Constants.APP_NAME,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = Constants.APP_TAGLINE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isDark = glass.isDark || themeMode == ThemeMode.DARK
            Surface(
                shape = CircleShape,
                color = glass.cardFillElevated,
                border = BorderStroke(1.dp, glass.cardSpecularTop.copy(alpha = 0.75f)),
                shadowElevation = 4.dp,
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_quick_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDark) "Ganti ke Mode Terang" else "Ganti ke Mode Gelap",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = glass.cardFillElevated,
                border = BorderStroke(1.dp, glass.cardSpecularTop.copy(alpha = 0.75f)),
                shadowElevation = 4.dp,
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Buka Pengaturan",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidGlassBottomBar(
    currentTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val motion = LocalMotionConfig.current
    val navCorner = (glass.cornerRadiusDp + 4.dp).coerceIn(16.dp, 32.dp)
    val pillCorner = (navCorner - 6.dp).coerceAtLeast(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(navCorner),
                    ambientColor = glass.shadowColor,
                    spotColor = glass.shadowColor,
                )
                .clip(RoundedCornerShape(navCorner))
                .background(glass.navBarFill)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(glass.cardSpecularTop, glass.cardSpecularBottom)
                    ),
                    shape = RoundedCornerShape(navCorner),
                )
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val interaction = remember { MutableInteractionSource() }
                val pillColor by animateColorAsState(
                    targetValue = if (selected) glass.navActivePill else Color.Transparent,
                    animationSpec = if (motion.isMotionReduced) snap() else spring(),
                    label = "nav_pill",
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = if (motion.isMotionReduced) snap() else spring(),
                    label = "nav_tint",
                )

                val icon = when (tab) {
                    NavTab.SCAN -> if (selected) Icons.Rounded.QrCodeScanner else Icons.Outlined.QrCodeScanner
                    NavTab.GENERATOR -> if (selected) Icons.Rounded.QrCode2 else Icons.Outlined.QrCode2
                    NavTab.BATCH -> if (selected) Icons.Rounded.DynamicFeed else Icons.Outlined.DynamicFeed
                    NavTab.HISTORY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .subtlePressScale(interaction, pressedScale = 0.96f)
                        .clip(RoundedCornerShape(pillCorner))
                        .background(pillColor)
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectTab(tab)
                        }
                        .testTag("nav_${tab.route}")
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.contentDescription,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FelScanSplashOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionConfig.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(motion.duration(150))),
        exit = fadeOut(tween(motion.duration(340))),
        modifier = modifier,
    ) {
        LiquidGlassBackground {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                FelScanBrandMark(size = 76.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = Constants.APP_NAME,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = Constants.APP_TAGLINE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun FelScanToastHost(
    toast: ToastMessage?,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val motion = LocalMotionConfig.current
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(tween(motion.duration(200))) + slideInVertically(tween(motion.duration(200))) { -it / 2 },
        exit = fadeOut(tween(motion.duration(180))) + slideOutVertically(tween(motion.duration(180))) { -it / 2 },
        modifier = modifier,
    ) {
        if (toast != null) {
            val accent = when (toast.tone) {
                ToastTone.INFO -> MaterialTheme.colorScheme.primary
                ToastTone.SUCCESS -> EmeraldAccent
                ToastTone.WARNING -> AmberGlassWarning
            }
            val icon = when (toast.tone) {
                ToastTone.INFO -> Icons.Rounded.Info
                ToastTone.SUCCESS -> Icons.Rounded.CheckCircle
                ToastTone.WARNING -> Icons.Rounded.WarningAmber
            }
            Surface(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 440.dp)
                    .testTag("toast_banner"),
                shape = CircleShape,
                color = glass.cardFillElevated,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = toast.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FelScanLoadingIndicator(
    label: String,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionConfig.current
    val alpha = if (motion.isMotionReduced) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "loading_pulse")
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "loading_alpha",
        )
        animatedAlpha
    }

    LiquidGlassCard(
        modifier = modifier.testTag("loading_indicator"),
        shape = RoundedCornerShape(18.dp),
        contentPadding = 14.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun FelScanEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    @DrawableRes artworkRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = false,
        contentPadding = 22.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (artworkRes != null) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(artworkRes)
                } else {
                    null
                }
                AsyncImage(
                    model = artworkRes,
                    contentDescription = title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(18.dp),
                        ),
                )
            } else if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
fun FelScanConfirmDialog(
    state: ConfirmDialogState?,
    onDismiss: () -> Unit,
) {
    if (state == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    state.onConfirm()
                    onDismiss()
                },
                colors = if (state.isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_confirm_button"),
            ) {
                Text(state.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_dismiss_button"),
            ) {
                Text(state.dismissLabel)
            }
        },
    )
}
