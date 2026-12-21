package com.stormgrafx.emulator.ui.ra

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaAchievementBadge
import com.stormgrafx.emulator.data.RaConnectionDiagnostics
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RaLeaderboard
import com.stormgrafx.emulator.data.RaLeaderboardEntry
import com.stormgrafx.emulator.data.RaUserProfile
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.ui.common.GamepadHint
import com.stormgrafx.emulator.ui.common.GamepadHintsFooter
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDialogImmersiveEffect
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormBackButtonBottomPadding
import com.stormgrafx.emulator.ui.common.StormModalBackBarReservedHeight
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.theme.DarkWatermelonColors
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat


@Composable
fun AchievementDetailOverlay(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClose: () -> Unit,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080709))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.key == Key.ButtonB || event.key == Key.Back)) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            AchievementBadgeBox(
                badgeUrl = achievement.badgeUrl,
                unlocked = unlocked,
                size = 84.dp,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusText = stringResource(if (unlocked) R.string.ra_tab_unlocked else R.string.ra_tab_locked)
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) colors.green else colors.text3),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusText.uppercase(),
                    color = if (unlocked) colors.green else colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "- ${achievement.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ra_points).uppercase(),
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = achievement.description,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface2),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                }
            }
            if (achievement.type.equals("missable", ignoreCase = true)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ra_tab_missable),
                        color = colors.text3,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GamepadHintsFooter(
                hints = listOf(GamepadHint("B", stringResource(R.string.back))),
                showTopBorder = false,
            )
        }
    }
}

@Composable
fun GameAchievementsDialog(
    gameTitleFallback: String,
    session: RaGameSession?,
    isLoading: Boolean = false,
    raHardcoreActive: Boolean = GrafxPrefs.isRaHardcore(),
    richPresenceText: String = "",
    primedIds: Set<Int> = emptySet(),
    measuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    onToggleHardcoreMode: ((Boolean) -> Unit)? = null,
    onOpenLogin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val isLoggedIn = GrafxPrefs.getRaUsername().isNotBlank() && GrafxPrefs.getRaToken().isNotBlank()

    var detailAchievement by remember { mutableStateOf<RaAchievementBadge?>(null) }
    var closeSelectedLeaderboard by remember { mutableStateOf<(() -> Unit)?>(null) }
    val handleBack: () -> Unit = {
        when {
            detailAchievement != null -> detailAchievement = null
            closeSelectedLeaderboard != null -> closeSelectedLeaderboard?.invoke()
            else -> onDismiss()
        }
    }

    BackHandler(onBack = handleBack)

    StormDsDialogScaffold(
        onDismiss = handleBack,
        title = session?.gameTitle ?: gameTitleFallback,
        subtitle = if (richPresenceText.isNotBlank()) richPresenceText else "RetroAchievements",
        icon = Icons.Filled.EmojiEvents,
        iconTint = WatermelonColors.gold,
        maxWidth = 840.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (session != null && onToggleHardcoreMode != null) {
                    val modeColor = if (raHardcoreActive) WatermelonColors.gold else Color(0xFF38BDF8)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(modeColor.copy(alpha = 0.16f))
                            .border(1.dp, modeColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .clickable { onToggleHardcoreMode(!raHardcoreActive) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = stringResource(if (raHardcoreActive) R.string.ra_mode_hardcore else R.string.ra_mode_casual),
                            color = modeColor,
                            fontFamily = WatermelonMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                        )
                    }
                }
                if (session != null) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.webUrl)))
                            }
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.ra_open_web),
                            tint = colors.green,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            isLoading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = colors.green)
                                        Spacer(Modifier.height(10.dp))
                                        Text(stringResource(R.string.ra_loading), color = colors.text, fontSize = 13.sp)
                                    }
                                }
                            }
                            !isLoggedIn -> {
                                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ra_not_connected),
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = stringResource(R.string.ra_enable_sub),
                                            color = colors.text2,
                                            fontSize = 12.5.sp,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (onOpenLogin != null) {
                                            val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.green)
                                                    .clickable { onOpenLogin() }
                                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.ra_sign_in),
                                                    color = onAccent,
                                                    fontFamily = SpaceGrotesk,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            session == null -> {
                                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ra_not_found_title),
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                        )
                                        Text(
                                            text = stringResource(R.string.ra_not_found_desc),
                                            color = colors.text2,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                            else -> {
                                WatermelonAchievementList(
                                    session = session,
                                    modifier = Modifier.fillMaxSize(),
                                    raHardcoreActive = raHardcoreActive,
                                    primedIds = primedIds,
                                    measuredMap = measuredMap,
                                    onAchievementSelected = { detailAchievement = it },
                                    onOpenWeb = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.webUrl)))
                                        }
                                    },
                                    onBackHandlingChanged = { closeSelectedLeaderboard = it },
                                )
                            }
                        }

                        detailAchievement?.let { ach ->
                            AchievementDetailOverlay(
                                achievement = ach,
                                measured = measuredMap[ach.id],
                                onClose = { detailAchievement = null },
                            )
                        }
                    }
    }
}

@Composable
fun WatermelonRaCard(
    modifier: Modifier = Modifier,
    iconUrl: String?,
    iconShape: Shape = RoundedCornerShape(10.dp),
    eyebrowIcon: ImageVector = Icons.Filled.EmojiEvents,
    eyebrow: String,
    title: String,
    subtitle: String = "",
    subtitleMaxLines: Int = 1,
    accent: Color = WatermelonColors.gold,
    isCompact: Boolean = false,
) {
    val colors = DarkWatermelonColors
    if (isCompact) {
        val compactShape = RoundedCornerShape(10.dp)
        Box(
            modifier = modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 320.dp)
                .shadow(8.dp, compactShape)
                .clip(compactShape)
                .background(colors.surface2)
                .border(1.dp, accent.copy(alpha = 0.35f), compactShape),
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (iconUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(17.dp))
                    }
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(iconUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(30.dp).clip(iconShape),
                    )
                }

                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
        }
        return
    }
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .padding(12.dp)
            .widthIn(max = 400.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, accent.copy(alpha = 0.35f), shape),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier.size(48.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(26.dp))
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(iconUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(iconShape),
                )
            }

            Column(Modifier.padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(12.dp))
                    Text(
                        text = eyebrow,
                        color = accent,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
