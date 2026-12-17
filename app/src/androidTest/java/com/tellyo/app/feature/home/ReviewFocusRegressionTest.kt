package com.tellyo.app.feature.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.tellyo.app.core.model.Channel
import com.tellyo.app.core.model.ChannelCategory
import com.tellyo.app.core.model.Program
import com.tellyo.app.core.settings.FavoriteSettings
import com.tellyo.app.core.ui.theme.TellyoTheme
import com.tellyo.app.feature.guide.*
import com.tellyo.app.feature.diagnostics.*
import java.time.Instant
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ReviewFocusRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test fun menuLabelsFollowFocusWithoutChangingTheSelectedChannel() {
        val station = channel(0)
        rule.setContent { TellyoTheme {
            HomeScreen(HomeUiState(channels = listOf(station), selectedChannelId = station.id, isLoading = false), {})
        } }
        rule.waitForIdle()
        rule.onNodeWithText("Domov").assertDoesNotExist()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        rule.onNodeWithContentDescription("Domov").assertIsFocused()
        rule.onNodeWithText("Domov").assertIsDisplayed()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithContentDescription("Náhľad Channel 0").assertIsFocused()
        rule.onNodeWithText("Domov").assertDoesNotExist()
    }

    @Test fun missingScheduleStillShowsOtherLiveChannelsWithoutClaimingTheSelectedOneIsLive() {
        val now = Instant.parse("2026-10-03T12:30:00Z")
        val live = program(channel(1), "Live", now, now.plusSeconds(1800))
        val state = HomeUiState(
            now = now, channels = listOf(channel(0), channel(1)), selectedChannelId = channel(0).id,
            programsByChannel = mapOf(live.channelId to listOf(live)), isLoading = false,
        )
        rule.setContent { TellyoTheme { HomeScreen(state, {}) } }
        rule.waitForIdle()
        rule.onNodeWithText("NAŽIVO").assertDoesNotExist()
        rule.onNodeWithText("Sledovať kanál").assertIsDisplayed()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithContentDescription("Channel 1: Live").assertIsFocused()
    }

    @Test fun homeChannelRowScrollsPastInitiallyComposedCardsAndReturnsFromHero() {
        val channels = (0 until 30).map(::channel)
        rule.setContent { TellyoTheme {
            HomeScreen(HomeUiState(channels = channels, selectedChannelId = channels.first().id, isLoading = false), {})
        } }
        rule.waitForIdle()
        repeat(29) { rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }; rule.waitForIdle() }
        rule.onNodeWithContentDescription("Channel 29, Programové údaje nie sú dostupné").assertIsFocused()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionUp); pressKey(Key.DirectionDown) }
        rule.onNode(isFocused()).assert(hasContentDescription("Channel 29, Programové údaje nie sú dostupné"))
    }

    @Test fun enteringFavoritesDoesNotReorderTheFirstChannel() {
        val channels = listOf(channel(0), channel(1))
        val moves = mutableListOf<HomeAction.MoveFavorite>()
        rule.setContent {
            TellyoTheme {
                HomeScreen(HomeUiState(channels = channels, isLoading = false,
                    selectedDestination = NavigationDestination.FAVORITES,
                    favoriteSettings = FavoriteSettings(true, channels.map { it.id }.toSet())),
                    onAction = { if (it is HomeAction.MoveFavorite) moves.add(it) })
            }
        }
        rule.waitForIdle()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        rule.onNodeWithContentDescription("Domov").assertIsFocused().performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithContentDescription("Channel 0: v obľúbených").assertIsFocused()
        rule.runOnIdle { check(moves.isEmpty()) }
        rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        rule.runOnIdle { check(moves.single() == HomeAction.MoveFavorite(channels.first().id, 1)) }
    }

    @Test fun favoritesMovesUpFromSecondRowAndScrollsToLastChannel() {
        val channels = (0 until 60).map(::channel)
        rule.setContent {
            TellyoTheme {
                HomeScreen(HomeUiState(channels = channels, isLoading = false,
                    selectedDestination = NavigationDestination.FAVORITES,
                    favoriteSettings = FavoriteSettings(true, channels.map { it.id }.toSet())), {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Channel 0: v obľúbených").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Channel 1: v obľúbených").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionUp) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Channel 0: v obľúbených").assertIsFocused()
        repeat(59) { rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }; rule.waitForIdle() }
        rule.onNodeWithContentDescription("Channel 59: v obľúbených").assertIsFocused().assertIsDisplayed()
    }

    @Test fun guideSkipsBoundaryProgrammeAndEmptyFirstChannel() {
        val start = Instant.parse("2026-10-03T12:00:00Z")
        val old = program(channel(1), "Expired", start.minusSeconds(3600), start)
        val visible = program(channel(1), "Visible", start, start.plusSeconds(3600))
        rule.setContent {
            TellyoTheme {
                GuideScreen(GuideUiState(windowStart = start, now = start, rows = listOf(
                    GuideRowState(channel(0)), GuideRowState(channel(1), listOf(old, visible)),
                ), isRefreshing = false), onAction = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Channel 1: Visible").assertIsFocused()
        rule.onNodeWithContentDescription("Channel 1: Expired").assertDoesNotExist()
    }

    @Test fun homeDownEntersFirstVisibleProgrammeEvenWithExpiredStoredRecord() {
        val now = Instant.parse("2026-10-03T12:30:00Z")
        val channel = channel(0)
        val old = program(channel, "Expired", now.minusSeconds(7200), now.minusSeconds(5400))
        val visible = program(channel, "Visible", now.minusSeconds(1800), now.plusSeconds(1800))
        rule.setContent { TellyoTheme {
            HomeScreen(HomeUiState(now = now, channels = listOf(channel), selectedChannelId = channel.id,
                programsByChannel = mapOf(channel.id to listOf(old, visible)), isLoading = false), {})
        } }
        rule.waitForIdle()
        rule.onNode(isFocused()).performKeyInput {
            pressKey(Key.DirectionDown)
        }
        rule.onNodeWithContentDescription("Channel 0: Visible").assertIsFocused()
    }

    @Test fun homeWithNoProgrammesStillHasAnEpgEntryTarget() {
        val channel = channel(0)
        rule.setContent { TellyoTheme {
            HomeScreen(HomeUiState(channels = listOf(channel), selectedChannelId = channel.id, isLoading = false), {})
        } }
        rule.waitForIdle()
        rule.onNode(isFocused()).performKeyInput {
            pressKey(Key.DirectionDown)
        }
        rule.onNode(isFocused()).assert(hasContentDescription("Celý program"))
    }

    @Test fun returningToAScrolledScheduleKeepsTheLastProgrammeFocused() {
        val now = Instant.parse("2026-10-03T12:30:00Z")
        val station = channel(0)
        val schedule = List(12) { index ->
            val start = now.plusSeconds(1800L * index)
            program(station, "Show $index", start, start.plusSeconds(1800))
        }
        val state = HomeUiState(
            now = now, channels = listOf(station), selectedChannelId = station.id,
            programsByChannel = mapOf(station.id to schedule), isLoading = false,
        )
        rule.setContent { TellyoTheme { HomeScreen(state, {}) } }
        rule.waitForIdle()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        repeat(10) { rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }; rule.waitForIdle() }
        rule.onNodeWithContentDescription("Channel 0: Show 10").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionUp) }
        rule.onNodeWithContentDescription("Channel 0, Show 0").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithContentDescription("Channel 0: Show 10").assertIsFocused()
    }

    @Test fun liveAlternativesExcludeUpcomingShowsAndOpenTheChosenGuideRow() {
        val now = Instant.parse("2026-10-03T12:30:00Z")
        val channels = (0..20).map(::channel)
        val shows = channels.mapIndexed { index, station ->
            val start = if (index == 0 || index == 20) now else now.plusSeconds(600)
            program(station, "Show $index", start, start.plusSeconds(3600))
        }
        val home = androidx.compose.runtime.mutableStateOf(HomeUiState(
            now = now, channels = channels, selectedChannelId = channels.first().id,
            programsByChannel = shows.groupBy { it.channelId }, isLoading = false,
        ))
        val guide = androidx.compose.runtime.mutableStateOf(GuideUiState(
            windowStart = now, now = now, isRefreshing = false,
            rows = channels.mapIndexed { index, station -> GuideRowState(station, listOf(shows[index])) },
        ))
        rule.setContent {
            TellyoTheme {
                HomeScreen(
                    uiState = home.value,
                    onAction = {
                        if (it is HomeAction.SelectDestination) home.value = home.value.copy(selectedDestination = it.destination)
                    },
                    guideUiState = guide.value,
                    onGuideAction = {
                        if (it is GuideAction.FocusProgram) guide.value = guide.value.copy(focusedProgramId = it.program.id)
                    },
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Zostáva 60 min").assertIsDisplayed()
        rule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithContentDescription("Channel 0: Show 0").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithContentDescription("Channel 20: Show 20").assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        rule.onNodeWithText("Práve vysielajú").assertDoesNotExist()
        rule.onNodeWithContentDescription("Channel 20: Show 20").assertIsDisplayed().assertIsFocused()
    }

    @Test fun diagnosticsVirtualizesAndScrollsToFinalResult() {
        val health = (0 until 64).map { ChannelHealth(channel(it)) }
        rule.setContent { TellyoTheme {
            HomeScreen(HomeUiState(selectedDestination = NavigationDestination.DIAGNOSTICS), {},
                diagnosticsUiState = DiagnosticsUiState(channelHealth = health))
        } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Channel 63: Idle").assertDoesNotExist()
        repeat(65) { rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }; rule.waitForIdle() }
        rule.onNodeWithContentDescription("Channel 63: Idle").assertIsDisplayed().assertIsFocused()
    }

    private fun channel(index: Int) = Channel("review-$index", index + 1, "Channel $index", "C$index", null,
        "review", ChannelCategory.GENERAL, true)
    private fun program(channel: Channel, title: String, start: Instant, end: Instant) =
        Program("${channel.id}-$title", channel.id, title, null, start, end, null)
}
