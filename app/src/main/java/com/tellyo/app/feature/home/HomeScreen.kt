package com.tellyo.app.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.tellyo.app.R
import com.tellyo.app.core.model.Channel
import com.tellyo.app.core.model.Program
import com.tellyo.app.core.ui.components.ChannelLogo
import com.tellyo.app.core.ui.components.LiveBadge
import com.tellyo.app.core.ui.components.SectionHeading
import com.tellyo.app.core.ui.components.TellyoButton
import com.tellyo.app.core.ui.components.TellyoFocusStyles
import com.tellyo.app.core.ui.components.TellyoFocusableSurface
import com.tellyo.app.core.ui.components.TellyoIcon
import com.tellyo.app.core.ui.components.TellyoIcon as TellyoIconType
import com.tellyo.app.core.ui.components.TellyoLogo
import com.tellyo.app.core.ui.components.TellyoProgressBar
import com.tellyo.app.core.ui.components.channelAmbient
import com.tellyo.app.core.ui.components.rememberChannelAmbientColor
import com.tellyo.app.core.ui.theme.LocalTellyoReduceMotion
import com.tellyo.app.core.ui.theme.TellyoColors
import com.tellyo.app.feature.diagnostics.DiagnosticsAction
import com.tellyo.app.feature.diagnostics.DiagnosticsScreen
import com.tellyo.app.feature.diagnostics.DiagnosticsUiState
import com.tellyo.app.feature.guide.GuideAction
import com.tellyo.app.feature.guide.GuideScreen
import com.tellyo.app.feature.guide.GuideUiState
import com.tellyo.app.feature.settings.SettingsAction
import com.tellyo.app.feature.settings.SettingsScreen
import com.tellyo.app.feature.settings.SettingsUiState
import com.tellyo.app.feature.update.UpdateCheckStatus
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    guideUiState: GuideUiState = GuideUiState(),
    onGuideAction: (GuideAction) -> Unit = {},
    diagnosticsUiState: DiagnosticsUiState = DiagnosticsUiState(),
    onDiagnosticsAction: (DiagnosticsAction) -> Unit = {},
    settingsUiState: SettingsUiState = SettingsUiState(),
    onSettingsAction: (SettingsAction) -> Unit = {},
    updateCheck: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    onCheckForUpdates: () -> Unit = {},
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val systemDensity = LocalDensity.current
        val widthPx = with(systemDensity) { maxWidth.toPx() }
        val heightPx = with(systemDensity) { maxHeight.toPx() }
        val dashboardDensity = min(
            widthPx / DASHBOARD_REFERENCE_WIDTH,
            heightPx / DASHBOARD_REFERENCE_HEIGHT,
        ).coerceAtLeast(0.1f)

        CompositionLocalProvider(
            LocalDensity provides Density(
                density = dashboardDensity,
                fontScale = systemDensity.fontScale,
            ),
        ) {
            HomeDashboardFrame(
                uiState = uiState,
                onAction = onAction,
                guideUiState = guideUiState,
                onGuideAction = onGuideAction,
                diagnosticsUiState = diagnosticsUiState,
                onDiagnosticsAction = onDiagnosticsAction,
                settingsUiState = settingsUiState,
                onSettingsAction = onSettingsAction,
                updateCheck = updateCheck,
                onCheckForUpdates = onCheckForUpdates,
            )
        }
    }
}

@Composable
private fun HomeDashboardFrame(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    guideUiState: GuideUiState,
    onGuideAction: (GuideAction) -> Unit,
    diagnosticsUiState: DiagnosticsUiState,
    onDiagnosticsAction: (DiagnosticsAction) -> Unit,
    settingsUiState: SettingsUiState,
    onSettingsAction: (SettingsAction) -> Unit,
    updateCheck: UpdateCheckStatus,
    onCheckForUpdates: () -> Unit,
) {
    val firstNavigationFocus = remember { FocusRequester() }
    val heroFocus = remember { FocusRequester() }
    val destinationFocus = remember { FocusRequester() }
    var initialChannelFocusPending by remember {
        mutableStateOf(uiState.selectedDestination == NavigationDestination.HOME && !uiState.restoreChannelFocus)
    }

    BackHandler(
        enabled = uiState.selectedDestination != NavigationDestination.HOME,
    ) {
        onAction(HomeAction.SelectDestination(NavigationDestination.HOME))
    }

    LaunchedEffect(uiState.selectedDestination) {
        if (uiState.selectedDestination != NavigationDestination.HOME) {
            initialChannelFocusPending = false
        } else if (!uiState.restoreChannelFocus && (!initialChannelFocusPending || uiState.channels.isEmpty())) {
            firstNavigationFocus.requestFocus()
        }
    }

    val home = uiState.selectedDestination == NavigationDestination.HOME
    var menuFocused by remember { mutableStateOf(false) }
    val compact = home && !menuFocused
    val expandedGutter = if (LocalDensity.current.fontScale > 1.15f) 336.dp else 304.dp

    val gutter by animateDpAsState(
        targetValue = if (compact) 144.dp else expandedGutter,
        animationSpec = tween(if (home && !LocalTellyoReduceMotion.current) 170 else 0),
        label = "navigation-width",
    )

    Box(Modifier.fillMaxSize().background(TellyoColors.BackgroundPrimary)) {
        // Keep the focus targets mounted as the menu opens and closes.
        Box(
            Modifier.padding(start = 38.dp, top = 126.dp)
                .width(if (compact) 62.dp else gutter - 76.dp)
                .zIndex(1f)
                .onFocusChanged { menuFocused = it.hasFocus }
                .focusGroup(),
        ) {
            NavigationSidebar(
                compact = compact || gutter < expandedGutter - 12.dp,
                selectedDestination = uiState.selectedDestination,
                firstNavigationFocus = firstNavigationFocus,
                contentFocus = if (home) heroFocus else destinationFocus,
                onDestinationSelected = {
                    onAction(HomeAction.SelectDestination(it, requestContentFocus = false))
                },
            )
        }

        val inset = PaddingValues(start = gutter, end = 48.dp, top = 104.dp, bottom = 34.dp)
        Box(modifier = Modifier.fillMaxSize().then(if (home) Modifier else Modifier.padding(inset))) {
            if (home) {
                DashboardContent(
                    inset = inset,
                    uiState = uiState,
                    onGuideAction = onGuideAction,
                    focusFirstChannel = initialChannelFocusPending,
                    onInitialChannelFocusHandled = { initialChannelFocusPending = false },
                    heroFocus = heroFocus,
                    navigationFocus = firstNavigationFocus,
                    onAction = onAction,
                )
            } else if (uiState.selectedDestination == NavigationDestination.GUIDE) {
                GuideScreen(
                    state = guideUiState,
                    entryFocus = destinationFocus,
                    autoFocusContent = uiState.focusContentOnDestination,
                    onAction = onGuideAction,
                )
            } else if (uiState.selectedDestination == NavigationDestination.DIAGNOSTICS) {
                DiagnosticsScreen(
                    state = diagnosticsUiState,
                    entryFocus = destinationFocus,
                    autoFocusContent = uiState.focusContentOnDestination,
                    onAction = onDiagnosticsAction,
                )
            } else if (uiState.selectedDestination == NavigationDestination.SETTINGS) {
                SettingsScreen(
                    state = settingsUiState,
                    navigationFocus = firstNavigationFocus,
                    entryFocus = destinationFocus,
                    autoFocusContent = uiState.focusContentOnDestination,
                    onAction = onSettingsAction,
                    updateCheck = updateCheck,
                    onCheckForUpdates = onCheckForUpdates,
                )
            } else if (uiState.selectedDestination == NavigationDestination.FAVORITES) {
                FavoritesScreen(
                    channels = uiState.channels,
                    favoriteSettings = uiState.favoriteSettings,
                    navigationFocus = firstNavigationFocus,
                    entryFocus = destinationFocus,
                    autoFocusContent = uiState.focusContentOnDestination,
                    onToggle = { channelId -> onAction(HomeAction.ToggleFavorite(channelId)) },
                    onMove = { channelId, direction -> onAction(HomeAction.MoveFavorite(channelId, direction)) },
                )
            } else {
                DestinationPlaceholder(
                    destination = uiState.selectedDestination,
                    entryFocus = destinationFocus,
                    autoFocusContent = uiState.focusContentOnDestination,
                    onReturnHome = { onAction(HomeAction.SelectDestination(NavigationDestination.HOME)) },
                )
            }
        }
        DashboardHeader(uiState.now)
    }
}

private const val DASHBOARD_REFERENCE_WIDTH = 1672f
private const val DASHBOARD_REFERENCE_HEIGHT = 941f
private const val CHANNEL_PREVIEW_DELAY_MS = 160L

private data class ChannelPresentation(
    val channel: Channel,
    val programs: List<Program>,
    val currentProgram: Program?,
    val displayProgram: Program?,
)

private fun HomeUiState.presentation(channel: Channel, now: Instant = this.now): ChannelPresentation {
    val programs = programsByChannel[channel.id].orEmpty().sortedBy { it.start }
    val current = programs.firstOrNull { it.start <= now && it.end.isAfter(now) }
    // Do not present an expired cached record as if it were the current show.
    // The official STVR endpoint can briefly omit metadata during a handover;
    // in that case showing no programme is more accurate than stale data.
    val display = current ?: programs.firstOrNull { it.start.isAfter(now) }
    return ChannelPresentation(
        channel = channel,
        programs = programs,
        currentProgram = current,
        displayProgram = display,
    )
}

@Composable
private fun HomeUiState.rememberPresentation(channel: Channel): ChannelPresentation {
    // Focus changes should not re-sort the guide for every visible channel.
    val programs = programsByChannel[channel.id]
    return remember(channel, programs, now) { presentation(channel) }
}

internal fun channelLogoKey(channel: Channel): String = when (channel.id) {
    "stvr-jednotka" -> "stvr"
    "stvr-dvojka" -> "dvojka"
    "stvr-24" -> "24"
    "stvr-sport" -> "sport"
    "joj" -> "joj"
    "joj-plus" -> "joj-plus"
    "joj-krimi" -> "joj-krimi"
    "joj-24" -> "joj-24"
    "markiza" -> "markiza"
    "markiza-doma" -> "markiza-doma"
    "markiza-dajto" -> "markiza-dajto"
    "markiza-krimi" -> "markiza-krimi"
    "markiza-klasik" -> "markiza-klasik"
    "ta3" -> "ta3"
    else -> channel.shortName
}

private fun formatTime(instant: Instant): String =
    timeFormatter.withZone(ZoneId.systemDefault()).format(instant)

private fun formatDateTime(instant: Instant): String =
    dateFormatter
        .withZone(ZoneId.systemDefault())
        .format(instant)

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale("sk", "SK"))

private fun formatProgramRange(program: Program?): String =
    program?.let { "${formatTime(it.start)} – ${formatTime(it.end)}" } ?: ""

private fun programProgress(program: Program?, now: Instant = Instant.now()): Float {
    if (program == null || !program.end.isAfter(program.start)) return 0f
    return Duration.between(program.start, now).toMillis()
        .toFloat()
        .div(Duration.between(program.start, program.end).toMillis().toFloat())
        .coerceIn(0f, 1f)
}

@Composable
private fun NavigationSidebar(
    compact: Boolean,
    selectedDestination: NavigationDestination,
    firstNavigationFocus: FocusRequester,
    contentFocus: FocusRequester,
    onDestinationSelected: (NavigationDestination) -> Unit,
) {
    val navigationItems = listOf(
        NavigationDestination.HOME to TellyoIconType.HOME,
        NavigationDestination.GUIDE to TellyoIconType.GUIDE,
        NavigationDestination.FAVORITES to TellyoIconType.FAVORITES,
        NavigationDestination.SETTINGS to TellyoIconType.SETTINGS,
        NavigationDestination.DIAGNOSTICS to TellyoIconType.INFO,
    )
    val itemFocusRequesters = remember {
        List(navigationItems.size) { FocusRequester() }
    }

    val largeText = LocalDensity.current.fontScale > 1.15f
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        navigationItems.forEachIndexed { index, (destination, icon) ->
            val selected = selectedDestination == destination
            var focused by remember { mutableStateOf(false) }
            val tint = when {
                focused -> TellyoColors.BackgroundPrimary
                selected -> TellyoColors.TextPrimary
                else -> TellyoColors.TextMuted
            }
            TellyoFocusableSurface(
                modifier = Modifier.fillMaxWidth().height(62.dp).focusProperties {
                    right = contentFocus
                    if (index > 0) up = if (index == 1) firstNavigationFocus else itemFocusRequesters[index - 1]
                    if (index < navigationItems.lastIndex) down = itemFocusRequesters[index + 1]
                },
                shape = RoundedCornerShape(if (compact) 31.dp else 16.dp),
                selected = selected,
                focusRequester = if (index == 0) firstNavigationFocus else itemFocusRequesters[index],
                contentDescription = destination.label,
                focusStyle = TellyoFocusStyles.Navigation,
                onFocusChanged = { focused = it },
                onClick = { onDestinationSelected(destination) },
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TellyoIcon(icon, Modifier.size(30.dp), tint = tint)
                    if (!compact) Text(
                        text = destination.label,
                        color = tint,
                        fontSize = if (largeText) 20.sp else 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(now: Instant) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 40.dp, top = 32.dp, end = 50.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        TellyoLogo()
        Spacer(Modifier.weight(1f))
        Text(
            text = formatDateTime(now).replaceFirstChar { it.titlecase(Locale("sk", "SK")) },
            color = TellyoColors.TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = formatTime(now),
            color = TellyoColors.TextPrimary,
            fontSize = 30.sp,
            letterSpacing = (-0.6).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DashboardContent(
    inset: PaddingValues,
    onGuideAction: (GuideAction) -> Unit,
    uiState: HomeUiState,
    focusFirstChannel: Boolean,
    onInitialChannelFocusHandled: () -> Unit,
    heroFocus: FocusRequester,
    navigationFocus: FocusRequester,
    onAction: (HomeAction) -> Unit,
) {
    val favoriteFocus = remember { FocusRequester() }
    val epgFocus = remember { FocusRequester() }
    val channels = remember(uiState.channels, uiState.favoriteSettings) { uiState.homeChannels() }
    // Keep selection, OK and the counter immediate. While a direction is held,
    // avoid rebuilding the programme strip and requesting artwork for every stop.
    var previewId by remember(channels) { mutableStateOf(uiState.selectedChannelId) }
    var enteringSchedule by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.selectedChannelId) {
        if (previewId != uiState.selectedChannelId) {
            delay(CHANNEL_PREVIEW_DELAY_MS)
            previewId = uiState.selectedChannelId
        }
    }
    LaunchedEffect(enteringSchedule) {
        if (enteringSchedule) {
            // Wait for the new channel's first programme (or empty state) to attach.
            withFrameNanos { }
            epgFocus.requestFocus()
            enteringSchedule = false
        }
    }
    val preview = channels.firstOrNull { it.id == previewId }?.let { uiState.rememberPresentation(it) }

    Box(Modifier.fillMaxSize()) {
        if (preview != null) ProgramPreviewArtwork(
            presentation = preview,
            modifier = Modifier.align(Alignment.TopEnd).height(556.dp).aspectRatio(16f / 9f),
        )
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(inset).focusGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HeroPanel(
            selected = preview,
            now = uiState.now,
            isLoading = uiState.isLoading,
            dataError = uiState.dataError,
            heroFocus = heroFocus,
            navigationFocus = navigationFocus,
            favoriteFocus = favoriteFocus,
            onAction = onAction,
        )

        SectionHeading(text = "Kanály", trailing = {
            if (uiState.channels.isNotEmpty()) {
                val index = channels.indexOfFirst { it.id == uiState.selectedChannelId }
                if (index >= 0) Text(
                    text = "${index + 1} / ${channels.size}",
                    color = TellyoColors.TextMuted,
                    fontSize = 17.sp,
                )
            }
        })
        FavoriteChannels(
            channels = channels,
            uiState = uiState,
            focusFirstChannel = focusFirstChannel,
            onInitialChannelFocusHandled = onInitialChannelFocusHandled,
            firstFocus = favoriteFocus,
            heroFocus = heroFocus,
            epgFocus = epgFocus,
            onLeaveRow = { channelId, down ->
                val pending = previewId != channelId
                previewId = channelId
                if (down && pending) enteringSchedule = true
                down && pending
            },
            navigationFocus = navigationFocus,
            onAction = onAction,
        )

        EpgPreview(
            channels = channels,
            onGuideAction = onGuideAction,
            preview = preview,
            now = uiState.now,
            programsByChannel = uiState.programsByChannel,
            isLoading = uiState.isLoading,
            modifier = Modifier.weight(1f),
            entryFocus = epgFocus,
            favoriteFocus = favoriteFocus,
            navigationFocus = navigationFocus,
            onAction = onAction,
        )
    }
}

@Composable
private fun HeroPanel(
    selected: ChannelPresentation?,
    now: Instant,
    isLoading: Boolean,
    dataError: String?,
    heroFocus: FocusRequester,
    navigationFocus: FocusRequester,
    favoriteFocus: FocusRequester,
    onAction: (HomeAction) -> Unit,
) {
    val largeText = LocalDensity.current.fontScale > 1.15f
    var focused by remember { mutableStateOf(false) }
    TellyoFocusableSurface(
        modifier = Modifier
            .width(660.dp)
            .height(330.dp)
            .focusProperties {
                left = navigationFocus
                down = favoriteFocus
            },
        shape = RoundedCornerShape(16.dp),
        focusStyle = if (selected == null) TellyoFocusStyles.Standard else TellyoFocusStyles.Hero,
        focusRequester = heroFocus,
        onFocusChanged = { focused = it },
        contentDescription = "Náhľad ${selected?.channel?.name ?: "Tellyo"}",
        onClick = { onAction(HomeAction.OpenPlayer) },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (selected == null) {
                Text(
                    text = if (isLoading) "Načítavam kanály…" else {
                        dataError ?: "Kanály nie sú dostupné."
                    },
                    modifier = Modifier.align(Alignment.CenterStart).padding(36.dp),
                    color = TellyoColors.TextSecondary,
                    fontSize = 24.sp,
                )
                return@Box
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val program = selected.displayProgram
                if (program != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (selected.currentProgram != null) LiveBadge()
                        Text(
                            text = selected.channel.name,
                            modifier = Modifier.weight(1f, fill = false),
                            color = TellyoColors.TextPrimary,
                            fontSize = 22.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = program?.title ?: selected.channel.name,
                    color = TellyoColors.TextPrimary,
                    fontSize = if (largeText) 42.sp else 58.sp,
                    lineHeight = if (largeText) 48.sp else 61.sp,
                    letterSpacing = (-1.6).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = if (largeText) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (program != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = if (selected.currentProgram != null) formatProgramRange(program)
                                else "Nasleduje  ·  ${formatProgramRange(program)}",
                            color = TellyoColors.TextSecondary,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            maxLines = 1,
                        )
                        if (selected.currentProgram != null) {
                            TellyoProgressBar(
                                progress = programProgress(program, now),
                                modifier = Modifier.weight(1f),
                                height = 5.dp,
                            )
                            val remaining = (Duration.between(now, program.end).seconds + 59) / 60
                            Text(
                                text = "Zostáva ${remaining.coerceAtLeast(1)} min",
                                color = TellyoColors.TextSecondary,
                                fontSize = 18.sp,
                                lineHeight = 24.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                val description = if (program == null) {
                    "Programový sprievod pre tento kanál nie je dostupný."
                } else program.description?.takeIf { it.isNotBlank() }
                if (description != null) Text(
                    text = description,
                    modifier = Modifier.weight(1f, fill = false),
                    color = TellyoColors.TextSecondary,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    maxLines = if (largeText) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                // The whole preview is one D-pad target, including this play label.
                Row(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .background(if (focused) TellyoColors.PrimaryBlue else TellyoColors.TextPrimary, RoundedCornerShape(50))
                        .border(3.dp, if (focused) TellyoColors.FocusRing else Color.Transparent, RoundedCornerShape(50))
                        .padding(start = 20.dp, end = 28.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TellyoIcon(TellyoIconType.PLAY, Modifier.size(26.dp), tint = TellyoColors.BackgroundPrimary)
                    Text(
                        text = if (selected.currentProgram == null) "Sledovať kanál" else "Sledovať",
                        color = TellyoColors.BackgroundPrimary,
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgramPreviewArtwork(
    presentation: ChannelPresentation,
    modifier: Modifier = Modifier,
) {
    val program = presentation.displayProgram
    val ground = TellyoColors.BackgroundPrimary
    Box(modifier = modifier) {
        if (!program?.artworkUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = program.artworkUrl,
                contentDescription = "Obrazový náhľad programu ${program.title}",
                contentScale = ContentScale.Fit,
                alignment = Alignment.TopEnd,
                modifier = Modifier.fillMaxSize(),
                loading = { ChannelArtworkFallback(presentation) },
                error = { ChannelArtworkFallback(presentation) },
                success = { SubcomposeAsyncImageContent() },
            )
        } else {
            ChannelArtworkFallback(presentation)
        }
        // Keep the entire 16:9 frame and shade only the edges under the TV controls.
        Box(
            Modifier.fillMaxSize()
                .background(Brush.horizontalGradient(
                    0f to ground, 0.13f to ground.copy(alpha = 0.94f),
                    0.29f to ground.copy(alpha = 0.65f), 0.55f to Color.Transparent,
                ))
                .background(Brush.verticalGradient(
                    0f to ground.copy(alpha = 0.85f), 0.12f to ground.copy(alpha = 0.48f),
                    0.28f to Color.Transparent,
                    0.54f to Color.Transparent, 0.80f to ground.copy(alpha = 0.83f),
                    1f to ground,
                )),
        )
    }
}

@Composable
private fun ChannelArtworkFallback(presentation: ChannelPresentation) {
    val color = rememberChannelAmbientColor(channelLogoKey(presentation.channel), presentation.channel.logoUrl)
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.tellyo_light),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().channelAmbient(color, highlighted = false))
        ChannelLogo(
            logoKey = channelLogoKey(presentation.channel),
            large = true,
            textSize = 90.sp,
            logoUrl = presentation.channel.logoUrl,
            modifier = Modifier.padding(start = 110.dp, bottom = 46.dp).width(260.dp).height(130.dp),
        )
    }
}

@Composable
private fun FavoriteChannels(
    channels: List<Channel>,
    uiState: HomeUiState,
    focusFirstChannel: Boolean,
    onInitialChannelFocusHandled: () -> Unit,
    firstFocus: FocusRequester,
    heroFocus: FocusRequester,
    epgFocus: FocusRequester,
    onLeaveRow: (channelId: String, down: Boolean) -> Boolean,
    navigationFocus: FocusRequester,
    onAction: (HomeAction) -> Unit,
) {
    // Keep every registered channel reachable through the horizontally
    // navigable row; LazyRow provides the off-screen scrolling on TV.
    val channelIds = remember(channels) { channels.map { it.id } }
    val cardFocusRequesters = remember(channelIds) {
        List(channelIds.size) { FocusRequester() }
    }
    var focusedCardId by remember(channelIds) {
        mutableStateOf(uiState.selectedChannelId.takeIf { it in channelIds } ?: channelIds.firstOrNull())
    }
    val listState = rememberLazyListState()
    LaunchedEffect(focusFirstChannel, uiState.restoreChannelFocus, channelIds) {
        if ((focusFirstChannel || uiState.restoreChannelFocus) && channels.isNotEmpty()) {
            val index = if (uiState.restoreChannelFocus) {
                channelIds.indexOf(uiState.selectedChannelId).coerceAtLeast(0)
            } else {
                0
            }
            focusedCardId = channelIds[index]
            listState.scrollToItem(index)
            // Off-screen cards must be composed and attached before requesting focus.
            withFrameNanos { }
            cardFocusRequesters[index].requestFocus()
            onInitialChannelFocusHandled()
            if (uiState.restoreChannelFocus) onAction(HomeAction.ChannelFocusRestored)
        }
    }

    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .height(162.dp)
            .focusGroup(),
        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(channels, key = { _, item -> item.id }) { index, item ->
            val presentation = uiState.rememberPresentation(item)
            val ambientColor = rememberChannelAmbientColor(channelLogoKey(item), item.logoUrl)
            var cardFocused by remember(item.id) { mutableStateOf(false) }
            TellyoFocusableSurface(
                modifier = Modifier
                    .width(231.dp)
                    .fillMaxHeight()
                    .then(if (item.id == focusedCardId) Modifier.focusRequester(firstFocus) else Modifier)
                    .semantics { selected = item.id == uiState.focusedFavoriteId }
                    .focusProperties {
                        up = heroFocus
                        down = epgFocus
                        // LazyRow's focus search composes and scrolls off-screen
                        // cards. Explicit neighbour requesters may be unattached.
                        if (index == 0) left = navigationFocus
                    },
                shape = RoundedCornerShape(16.dp),
                selected = item.id == uiState.focusedFavoriteId,
                focusStyle = TellyoFocusStyles.Channel,
                focusRequester = cardFocusRequesters[index],
                onKeyInput = { key, type ->
                    type == KeyEventType.KeyDown && (key == Key.DirectionDown || key == Key.DirectionUp) &&
                        onLeaveRow(item.id, key == Key.DirectionDown)
                },
                contentDescription = "${item.name}, ${presentation.displayProgram?.title ?: "Programové údaje nie sú dostupné"}",
                onFocusChanged = { focused ->
                    cardFocused = focused
                    if (focused) {
                        focusedCardId = item.id
                        onAction(HomeAction.FocusFavorite(item.id))
                    }
                },
                onClick = { onAction(HomeAction.PlayChannel(item.id)) },
            ) {
                ChannelCardContent(presentation, uiState.now, ambientColor, cardFocused)
            }
        }
    }
}

@Composable
private fun ChannelCardContent(
    presentation: ChannelPresentation,
    now: Instant,
    ambientColor: Color?,
    cardFocused: Boolean,
) {
    val item = presentation.channel
    val largeText = LocalDensity.current.fontScale > 1.15f
    val program = presentation.displayProgram
    Column(
        modifier = Modifier.fillMaxSize()
            .channelAmbient(ambientColor, cardFocused, logoOnRight = false)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ChannelLogo(
                channelLogoKey(item),
                textSize = 22.sp,
                logoUrl = item.logoUrl,
                modifier = Modifier.width(102.dp).height(44.dp),
                alignment = Alignment.CenterStart,
            )
            Text(
                text = item.number.toString(),
                color = TellyoColors.TextSecondary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.name,
                modifier = Modifier.weight(1f),
                color = TellyoColors.TextPrimary,
                fontSize = 21.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!largeText && program != null) Text(
                text = if (presentation.currentProgram != null) "do ${formatTime(program.end)}"
                    else "od ${formatTime(program.start)}",
                color = TellyoColors.TextSecondary,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                maxLines = 1,
            )
        }
        Text(
            text = program?.title ?: "Bez programu",
            color = TellyoColors.TextSecondary,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (presentation.currentProgram != null) TellyoProgressBar(
            progress = programProgress(presentation.currentProgram, now),
            modifier = Modifier.fillMaxWidth(),
            height = 4.dp,
        ) else Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EpgPreview(
    channels: List<Channel>,
    onGuideAction: (GuideAction) -> Unit,
    preview: ChannelPresentation?,
    now: Instant,
    programsByChannel: Map<String, List<Program>>,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    entryFocus: FocusRequester,
    favoriteFocus: FocusRequester,
    navigationFocus: FocusRequester,
    onAction: (HomeAction) -> Unit,
) {
    val channel = preview?.channel
    val channelPrograms = preview?.programs.orEmpty()
    val schedule = remember(channelPrograms, now) { channelPrograms.filter { it.end > now } }
    // With no upcoming schedule, show live alternatives in the saved order.
    val liveOnly = schedule.isEmpty() || schedule.singleOrNull()?.let { it.start <= now } == true
    val previews = remember(schedule, channel, liveOnly, channels, programsByChannel, now) {
        buildList {
            if (channel == null) return@buildList
            schedule.forEach { add(channel to it) }
            if (liveOnly) {
                for (other in channels) {
                    if (other.id == channel.id) continue
                    val current = programsByChannel[other.id]?.firstOrNull { it.start <= now && now < it.end }
                    if (current != null) add(other to current)
                }
            }
        }
    }
    val listState = rememberLazyListState()
    // The first card can be detached after scrolling. Return to the card the
    // viewer left, and start over when switching channels or the listing expires.
    var lastProgramId by remember(channel?.id) { mutableStateOf<String?>(null) }
    val entryIndex = previews.indexOfFirst { it.second.id == lastProgramId }.coerceAtLeast(0)
    LaunchedEffect(channel?.id, previews.firstOrNull()?.second?.id) {
        if (entryIndex == 0 && listState.canScrollBackward) listState.scrollToItem(0)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading(
            text = when {
                liveOnly && previews.isNotEmpty() -> "Práve vysielajú"
                channel != null -> "TV program  ·  ${channel.name}"
                else -> "TV program"
            },
            trailing = {
                if (previews.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Celý program", color = TellyoColors.TextSecondary, fontSize = 17.sp)
                    TellyoIcon(TellyoIconType.CHEVRON_RIGHT, Modifier.size(22.dp), tint = TellyoColors.TextSecondary)
                }
            },
        )
        if (previews.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .background(TellyoColors.SurfacePrimary, RoundedCornerShape(14.dp)).padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    text = if (isLoading && channel == null) "Načítavam TV program…"
                        else "Programové údaje nie sú dostupné",
                    modifier = Modifier.weight(1f),
                    color = TellyoColors.TextSecondary,
                    fontSize = 21.sp,
                )
                TellyoButton(
                    text = "Celý program",
                    focusRequester = entryFocus,
                    primary = true,
                    modifier = Modifier.focusProperties { up = favoriteFocus; left = navigationFocus },
                    onClick = { onAction(HomeAction.SelectDestination(NavigationDestination.GUIDE)) },
                )
            }
        } else LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).focusGroup(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(previews, key = { _, (station, program) -> "${station.id}:${program.id}" }) { index, (station, program) ->
                val isCurrent = program.start <= now && program.end > now
                TellyoFocusableSurface(
                    modifier = Modifier.width(356.dp).aspectRatio(16f / 9f).focusProperties {
                        up = favoriteFocus
                        if (index == 0) left = navigationFocus
                    },
                    shape = RoundedCornerShape(14.dp),
                    selected = isCurrent && !liveOnly,
                    focusRequester = if (index == entryIndex) entryFocus else null,
                    onFocusChanged = { if (it) lastProgramId = program.id },
                    contentDescription = "${station.name}: ${program.title}",
                    focusStyle = TellyoFocusStyles.FilledSelection,
                    onClick = {
                        onGuideAction(GuideAction.FocusProgram(program))
                        onAction(HomeAction.SelectDestination(NavigationDestination.GUIDE))
                    },
                ) {
                    ProgrammeCard(station, program, liveOnly, isCurrent)
                }
            }
        }
    }
}

@Composable
private fun ProgrammeCard(channel: Channel, program: Program, liveOnly: Boolean, isCurrent: Boolean) {
    Box(Modifier.fillMaxSize()) {
        if (!program.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = program.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.12f),
                    0.50f to Color.Black.copy(alpha = 0.48f),
                    1f to Color.Black.copy(alpha = 0.93f),
                ),
            ))
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Bottom),
        ) {
            if (liveOnly) {
                Text(
                    text = channel.name,
                    color = TellyoColors.TextPrimary,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (isCurrent) LiveBadge()
            Text(
                text = program.title,
                color = TellyoColors.TextPrimary,
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (LocalDensity.current.fontScale > 1.15f) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatProgramRange(program),
                color = TellyoColors.TextSecondary,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DestinationPlaceholder(
    destination: NavigationDestination,
    entryFocus: FocusRequester,
    autoFocusContent: Boolean,
    onReturnHome: () -> Unit,
) {
    LaunchedEffect(autoFocusContent) {
        if (autoFocusContent) entryFocus.requestFocus()
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(text = destination.label, color = TellyoColors.TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Táto obrazovka je pripravená pre ďalšiu fázu Tellyo.",
                color = TellyoColors.TextSecondary,
                fontSize = 17.sp,
            )
            TellyoButton(
                text = "Späť na Domov",
                icon = TellyoIconType.HOME,
                focusRequester = entryFocus,
                onClick = onReturnHome,
            )
        }
    }
}
