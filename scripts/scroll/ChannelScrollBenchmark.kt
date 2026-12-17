package com.tellyo.app.feature.home

import android.view.KeyEvent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.tellyo.app.core.model.Channel
import com.tellyo.app.core.model.ChannelCategory
import com.tellyo.app.core.model.Program
import com.tellyo.app.core.ui.theme.TellyoTheme
import com.tellyo.app.feature.player.QuickChannelSwitcher
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Host time including input dispatch, Compose work and test synchronization. No network or playback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-mdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalTestApi::class)
class ChannelScrollBenchmark {
    @get:Rule val rule = createComposeRule()
    private val now = Instant.parse("2026-10-12T18:00:00Z")
    private val ids = listOf(
        "stvr-jednotka", "stvr-dvojka", "stvr-24", "stvr-sport", "joj", "joj-plus", "joj-krimi", "joj-24",
        "markiza", "markiza-doma", "markiza-dajto", "markiza-krimi", "markiza-klasik", "ta3",
    )
    private val channels = List(100) {
        val id = ids.getOrNull(it) ?: "id-$it"
        Channel(id, it + 1, id, id, null, "test", ChannelCategory.GENERAL, true)
    }
    private val programs = channels.associate { c ->
        c.id to List(48) {
            val start = now.plusSeconds(1800L * it - 900)
            Program("${c.id}-$it", c.id, "Program ${c.number} - $it", "Live description here",
                start, start.plusSeconds(1800), null)
        }
    }

    @Test fun dashboard() {
        val state = mutableStateOf(HomeUiState(now = now, selectedChannelId = channels.first().id,
            channels = channels, programsByChannel = programs, isLoading = false))
        rule.setContent {
            TellyoTheme {
                HomeScreen(state.value, {
                    if (it is HomeAction.FocusFavorite) {
                        state.value = state.value.copy(selectedChannelId = it.channelId, focusedFavoriteId = it.channelId)
                    }
                })
            }
        }
        measure("dashboard", verify = { channel ->
            rule.onNode(isFocused()).assert(hasContentDescription(channel.name + ",", substring = true))
        }) { right ->
            // 50 ms press plus five frames gives 130 ms between dashboard inputs.
            rule.onRoot().performKeyInput { pressKey(if (right) Key.DirectionRight else Key.DirectionLeft) }
        }
    }

    @Test fun rail() {
        var handler: ((KeyEvent) -> Boolean)? = null
        rule.setContent {
            TellyoTheme {
                QuickChannelSwitcher(channels, channels.first().id, programs, now, {}, {},
                    registerKeyHandler = { handler = it }) {}
            }
        }
        measure("rail", verify = { channel ->
            rule.onNode(hasText(channel.name) and isSelected()).assertIsDisplayed()
        }) { down ->
            val code = if (down) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
            rule.runOnUiThread { check(requireNotNull(handler)(KeyEvent(KeyEvent.ACTION_DOWN, code))) }
        }
    }

    private fun measure(label: String, verify: (Channel) -> Unit, press: (Boolean) -> Unit) {
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        repeat(4) { pass ->
            val samples = List(48) { i ->
                val start = System.nanoTime()
                press(i < 24)
                repeat(5) {
                    rule.mainClock.advanceTimeByFrame()
                    rule.waitForIdle()
                }
                val elapsed = (System.nanoTime() - start) / 1_000_000.0
                if (i == 23 || i == 47) verify(channels[if (i == 23) 24 else 0])
                elapsed
            }.sorted()
            println("SCROLL $label pass=$pass totalMs=${samples.sum()} " +
                "medianMs=${(samples[23] + samples[24]) / 2} p95Ms=${samples[45]} maxMs=${samples.last()}")
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }
}
