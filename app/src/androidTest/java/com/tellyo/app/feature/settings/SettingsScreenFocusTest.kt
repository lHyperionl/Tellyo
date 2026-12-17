package com.tellyo.app.feature.settings

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tellyo.app.core.ui.theme.TellyoTheme
import com.tellyo.app.core.update.AppUpdate
import com.tellyo.app.core.update.UpdateDownloader
import com.tellyo.app.core.update.UpdateRepository
import com.tellyo.app.feature.update.UpdatePlaybackHost
import com.tellyo.app.feature.update.UpdatePromptHost
import com.tellyo.app.feature.update.UpdateViewModel
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class SettingsScreenFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun remoteCheckOpensOfferAndCancelReturnsFocusToUpdateButton() {
        val result = CompletableDeferred<AppUpdate>()
        var requests = 0
        var downloads = 0
        val model = UpdateViewModel(
            object : UpdateRepository {
                override suspend fun checkForUpdate(): AppUpdate {
                    requests++
                    return result.await()
                }
            },
            object : UpdateDownloader {
                override suspend fun download(update: AppUpdate, onProgress: (Float) -> Unit): File {
                    downloads++
                    onProgress(.18f)
                    awaitCancellation()
                }
            },
        )
        composeRule.setContent {
            TellyoTheme {
                UpdatePlaybackHost(model.uiState, playerVisible = false, onStart = {}, onStop = {}) {
                    SettingsScreen(
                        state = SettingsUiState(isLoading = false),
                        navigationFocus = remember { FocusRequester() },
                        updateCheck = model.checkStatus.collectAsStateWithLifecycle().value,
                        onCheckForUpdates = model::checkFromSettings,
                        onAction = { error("Unexpected settings change") },
                    )
                }
                UpdatePromptHost(model)
            }
        }
        fun press(label: String, key: Key) {
            composeRule.onNodeWithContentDescription(label).assertIsFocused().performKeyInput { pressKey(key) }
        }
        val check = "Skontrolovať aktualizácie"
        press("Obmedziť animácie: vypnuté", Key.DirectionDown)
        press("Ambientné farby kanálov: zapnuté", Key.DirectionDown)
        press("Kvalita videa: AUTO", Key.DirectionDown)
        press("Blokovať reklamy v prehrávači: zapnuté", Key.DirectionDown)
        press(check, Key.DirectionDown)
        press("Obnoviť predvolené nastavenia", Key.DirectionUp)
        press(check, Key.Enter)
        composeRule.onNodeWithText("Kontrolujem aktualizácie…").assertIsDisplayed()
        press(check, Key.Enter)
        composeRule.runOnIdle {
            assertEquals(1, requests)
            result.complete(AppUpdate(1006, "0.1.1006", "https://example.com/tellyo.apk", "a".repeat(64), 100))
        }
        composeRule.onNodeWithContentDescription("Aktualizovať").assertIsFocused()
        composeRule.runOnIdle { assertEquals(0, downloads) }
        press("Aktualizovať", Key.Enter)
        press("Zrušiť", Key.Enter)
        composeRule.onNodeWithContentDescription(check).assertIsFocused().assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(1, downloads) }
    }

    @Test
    fun settingsToggleReceivesFocusAndHandlesOk() {
        var toggled = false

        composeRule.setContent {
            TellyoTheme {
                SettingsScreen(
                    state = SettingsUiState(reduceMotion = false, isLoading = false),
                    navigationFocus = remember { FocusRequester() },
                    onAction = { action ->
                        if (action == SettingsAction.ToggleReduceMotion) toggled = true
                    },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Obmedziť animácie: vypnuté")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }

        composeRule.runOnIdle { assertTrue(toggled) }
    }

    @Test
    fun ambientToggleHandlesOkAndQualityRemainsReachable() {
        var cycled = false
        var ambientToggled = false

        composeRule.setContent {
            TellyoTheme {
                SettingsScreen(
                    state = SettingsUiState(isLoading = false),
                    navigationFocus = remember { FocusRequester() },
                    onAction = { action ->
                        if (action == SettingsAction.CycleVideoQuality) cycled = true
                        if (action == SettingsAction.ToggleAmbientChannelColors) ambientToggled = true
                    },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Obmedziť animácie: vypnuté")
            .performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Ambientné farby kanálov: zapnuté")
            .assertIsFocused()
            .performKeyInput {
                pressKey(Key.Enter)
                pressKey(Key.DirectionDown)
            }
        composeRule.onNodeWithContentDescription("Kvalita videa: AUTO")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }

        composeRule.runOnIdle {
            assertTrue(cycled)
            assertTrue(ambientToggled)
        }
    }
}
