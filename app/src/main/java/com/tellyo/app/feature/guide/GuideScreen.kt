package com.tellyo.app.feature.guide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tellyo.app.core.model.Program
import com.tellyo.app.feature.home.channelLogoKey
import com.tellyo.app.core.ui.components.TellyoButton
import com.tellyo.app.core.ui.components.TellyoFocusableSurface
import com.tellyo.app.core.ui.components.TellyoFocusStyles
import com.tellyo.app.core.ui.components.TellyoIcon as TellyoIconType
import com.tellyo.app.core.ui.components.ChannelLogo
import com.tellyo.app.core.ui.theme.TellyoColors
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

@Composable
fun GuideScreen(
    state: GuideUiState,
    entryFocus: FocusRequester? = null,
    autoFocusContent: Boolean = true,
    onAction: (GuideAction) -> Unit,
) {
    BackHandler(enabled = state.selectedProgram != null) {
        onAction(GuideAction.DismissProgram)
    }

    val firstProgramFocus = remember { FocusRequester() }
    val toolbarFocus = entryFocus ?: remember { FocusRequester() }
    val listState = rememberLazyListState()
    val windowEnd = state.windowStart.plus(Duration.ofHours(state.windowHours.toLong()))
    // Capture the entry request only once. Selecting a detail later must not scroll the grid.
    val entryId = remember(state.windowStart) { state.focusedProgramId }
    val (firstProgramRow, firstProgramId) = remember(state.rows, entryId, state.windowStart, windowEnd) {
        var first: Pair<Int, String?> = -1 to null
        state.rows.forEachIndexed { index, row ->
            for (program in row.programs) {
                if (program.end <= state.windowStart || program.start >= windowEnd) continue
                if (program.id == entryId) return@remember index to program.id
                if (first.first < 0) first = index to program.id
                if (entryId == null) return@remember first
            }
        }
        first
    }
    LaunchedEffect(firstProgramId, autoFocusContent) {
        if (autoFocusContent) {
            if (firstProgramId != null) listState.scrollToItem(firstProgramRow)
            withFrameNanos { }
            if (firstProgramId != null) firstProgramFocus.requestFocus() else toolbarFocus.requestFocus()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "TV program",
                    modifier = Modifier.weight(1f),
                    color = TellyoColors.TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TellyoButton(
                        text = "−2 h",
                        onClick = { onAction(GuideAction.ShiftWindow(-2)) },
                    )
                    TellyoButton(
                        text = "+2 h",
                        onClick = { onAction(GuideAction.ShiftWindow(2)) },
                    )
                    TellyoButton(
                        text = "Obnoviť",
                        focusRequester = toolbarFocus,
                        icon = TellyoIconType.REFRESH,
                        onClick = { onAction(GuideAction.Refresh) },
                    )
                }
            }

            Text(
                text = "Všetky kanály · ${formatDate(state.windowStart)}",
                color = TellyoColors.TextSecondary,
                fontSize = 18.sp,
            )

            if (state.error != null) {
                Text(text = state.error, color = TellyoColors.Warning, fontSize = 15.sp)
            }

            if (state.rows.isEmpty()) {
                Text(
                    text = if (state.isRefreshing) "Načítavam TV program…" else "TV program nie je dostupný.",
                    color = TellyoColors.TextSecondary,
                    fontSize = 18.sp,
                )
            } else {
                GuideGrid(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    state = state,
                    firstProgramFocus = firstProgramFocus,
                    firstProgramId = firstProgramId,
                    listState = listState,
                    onAction = onAction,
                )
            }
        }

        state.selectedProgram?.let { program ->
            ProgramDetail(
                program = program,
                onDismiss = { onAction(GuideAction.DismissProgram) },
                onOpenChannel = { onAction(GuideAction.OpenChannel(program.channelId)) },
            )
        }
    }
}

@Composable
private fun GuideGrid(
    modifier: Modifier,
    state: GuideUiState,
    firstProgramFocus: FocusRequester,
    firstProgramId: String?,
    listState: LazyListState,
    onAction: (GuideAction) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier,
    ) {
        val channelColumn = if (LocalDensity.current.fontScale > 1.15f) 248.dp else 214.dp
        val timelineWidth = (maxWidth - channelColumn).coerceAtLeast(1.dp)
        val windowMinutes = state.windowHours * 60f
        val markerMinutes = Duration.between(state.windowStart, state.now).toMinutes().toFloat()
        val markerFraction = markerMinutes / windowMinutes

        Column(modifier = Modifier.fillMaxSize()) {
            TimelineHeader(
                channelColumn = channelColumn,
                timelineWidth = timelineWidth,
                state = state,
            )
            Box(modifier = Modifier.fillMaxSize()) {
                // The time marker runs behind the cells so that it never crosses a title.
                if (markerFraction in 0f..<1f) Box(
                    modifier = Modifier
                        .offset(x = channelColumn + timelineWidth * markerFraction)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(TellyoColors.PrimaryBlue),
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(state.rows, key = { _, row -> row.channel.id }) { _, row ->
                        GuideRow(
                            row = row,
                            channelColumn = channelColumn,
                            timelineWidth = timelineWidth,
                            windowStart = state.windowStart,
                            windowMinutes = windowMinutes,
                            firstProgramFocus = firstProgramFocus,
                            firstProgramId = firstProgramId,
                            now = state.now,
                            onAction = onAction,
                        )
                    }
                }
                if (markerFraction in 0f..<1f) Box(
                    modifier = Modifier
                        .offset(x = channelColumn + timelineWidth * markerFraction - 4.dp)
                        .size(10.dp)
                        .background(TellyoColors.PrimaryBlue, RoundedCornerShape(50)),
                )
            }
        }
    }
}

@Composable
private fun TimelineHeader(
    channelColumn: Dp,
    timelineWidth: Dp,
    state: GuideUiState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Teraz  ${formatTime(state.now)}",
            modifier = Modifier.width(channelColumn).padding(start = 12.dp),
            color = TellyoColors.PrimaryBlueBright,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Box(modifier = Modifier.width(timelineWidth).fillMaxHeight()) {
            (0..state.windowHours).forEach { hourOffset ->
                Text(
                    text = formatTime(state.windowStart.plus(Duration.ofHours(hourOffset.toLong()))),
                    modifier = if (hourOffset == state.windowHours) Modifier.align(Alignment.CenterEnd) else Modifier
                        .offset(x = timelineWidth * (hourOffset.toFloat() / state.windowHours))
                        .align(Alignment.CenterStart),
                    color = TellyoColors.TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun GuideRow(
    row: GuideRowState,
    channelColumn: Dp,
    timelineWidth: Dp,
    windowStart: Instant,
    windowMinutes: Float,
    firstProgramFocus: FocusRequester,
    firstProgramId: String?,
    now: Instant,
    onAction: (GuideAction) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
    ) {
        Row(
            modifier = Modifier
                .width(channelColumn)
                .fillMaxHeight()
                .background(TellyoColors.SurfacePrimary, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ChannelLogo(
                logoKey = channelLogoKey(row.channel),
                logoUrl = row.channel.logoUrl,
                modifier = Modifier.width(66.dp).height(36.dp),
                textSize = 18.sp,
            )
            Text(
                text = row.channel.name,
                color = TellyoColors.TextPrimary,
                fontSize = 16.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(
            modifier = Modifier
                .offset(x = channelColumn)
                .width(timelineWidth)
                .fillMaxHeight(),
        ) {
            row.programs.forEach { program ->
                val startMinutes = Duration.between(windowStart, program.start).toMillis() / 60_000f
                val endMinutes = Duration.between(windowStart, program.end).toMillis() / 60_000f
                val visibleStart = max(0f, startMinutes)
                val visibleEnd = min(windowMinutes, endMinutes)
                if (visibleEnd > visibleStart) {
                    val x = timelineWidth * (visibleStart / windowMinutes)
                    val width = timelineWidth * ((visibleEnd - visibleStart) / windowMinutes)
                    val isCurrent = program.start <= now && program.end > now
                    TellyoFocusableSurface(
                        modifier = Modifier
                            .offset(x = x)
                            .width(width)
                            .fillMaxHeight()
                            .padding(horizontal = if (width < 10.dp) 0.dp else 1.dp),
                        shape = RoundedCornerShape(7.dp),
                        selected = isCurrent,
                        focusRequester = if (program.id == firstProgramId) firstProgramFocus else null,
                        contentDescription = "${row.channel.name}: ${program.title}",
                        focusStyle = TellyoFocusStyles.FilledSelection,
                        onClick = { onAction(GuideAction.SelectProgram(program.id)) },
                    ) {
                        val scale = LocalDensity.current.fontScale
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        ) {
                            if (width >= 58.dp * scale) Text(
                                text = if (width >= 110.dp * scale) {
                                    "${formatTime(program.start)} - ${formatTime(program.end)}"
                                } else formatTime(program.start),
                                color = TellyoColors.TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = program.title,
                                color = TellyoColors.TextPrimary,
                                fontSize = 16.sp,
                                lineHeight = 19.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = if (scale > 1.15f || width < 100.dp) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgramDetail(
    program: Program,
    onDismiss: () -> Unit,
    onOpenChannel: () -> Unit,
) {
    val openChannelFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(program.id) {
            withFrameNanos { }
            openChannelFocus.requestFocus()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            TellyoFocusableSurface(
                modifier = Modifier
                    .padding(bottom = 18.dp)
                    .width(500.dp),
                shape = RoundedCornerShape(14.dp),
                selected = true,
                contentDescription = "Detail programu ${program.title}",
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(text = program.title, color = TellyoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${formatTime(program.start)} - ${formatTime(program.end)}",
                        color = TellyoColors.PrimaryBlueBright,
                        fontSize = 14.sp,
                    )
                    program.description?.let { description ->
                        Text(text = description, color = TellyoColors.TextSecondary, fontSize = 15.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TellyoButton(
                            text = "Otvoriť kanál",
                            icon = TellyoIconType.PLAY,
                            primary = true,
                            focusRequester = openChannelFocus,
                            onClick = onOpenChannel,
                        )
                        TellyoButton(text = "Zavrieť", onClick = onDismiss)
                    }
                }
            }
        }
    }
}

private fun formatTime(instant: Instant): String =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(instant)

private fun formatDate(instant: Instant): String =
    DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault()).format(instant)
