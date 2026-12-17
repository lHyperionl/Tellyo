package com.tellyo.app.feature.player

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.tellyo.app.core.ui.components.NetworkStatusOverlay
import com.tellyo.app.core.ui.theme.TellyoTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Rule
import org.junit.Test

class NetworkStatusOverlayTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun offlineErrorAppearsOverContentAndDisappearsOnReconnect() {
        val online = mutableStateOf(true)
        rule.setContent {
            TellyoTheme {
                NetworkStatusOverlay(isInternetAvailable = online.value) {
                    Text("Player content")
                }
            }
        }
        rule.onNodeWithText("Internetové pripojenie je nedostupné.").assertDoesNotExist()
        rule.runOnIdle { online.value = false }
        rule.onNodeWithText("Internetové pripojenie je nedostupné.").assertIsDisplayed()
        rule.onNodeWithText("Čakám na obnovenie pripojenia…").assertIsDisplayed()
        rule.onNodeWithText("Player content").assertIsDisplayed()
        rule.runOnIdle { online.value = true }
        rule.onNodeWithText("Internetové pripojenie je nedostupné.").assertDoesNotExist()
        rule.onNodeWithText("Player content").assertIsDisplayed()
    }

    @Test fun reconnectReloadsBroadcasterPageEvenWhenUrlIsUnchanged() {
        val generation = mutableStateOf(0)
        rule.setContent {
            OfficialEmbedPlayerScreen(url = "about:blank", onBack = {}, reloadGeneration = generation.value)
        }
        lateinit var view: WebView
        rule.runOnIdle { view = requireNotNull(findWebView(rule.activity.window.decorView)) }
        rule.waitUntil(5_000) { script(view, "document.readyState") == "\"complete\"" }
        assertEquals("1", script(view, "window.__tellyoReloadMarker = 1"))
        rule.runOnIdle { generation.value++ }
        // Navigation can discard a pending JavaScript callback from the old page.
        // Poll without blocking on any one callback during the document change.
        val reloaded = AtomicBoolean(false)
        rule.waitUntil(5_000) {
            rule.runOnUiThread {
                view.evaluateJavascript(
                    "document.readyState === 'complete' && typeof window.__tellyoReloadMarker === 'undefined'",
                ) { if (it == "true") reloaded.set(true) }
            }
            reloaded.get()
        }
        rule.runOnIdle {
            assertSame(view, findWebView(rule.activity.window.decorView))
            assertEquals(Triple("about:blank", 1, true), view.tag)
        }
    }

    @SdkSuppress(minSdkVersion = 29)
    @Test fun rendererExitOffersRemoteRetryWithAFreshWebView() {
        rule.setContent {
            TellyoTheme { OfficialEmbedPlayerScreen(url = "about:blank", onBack = {}) }
        }
        val root = rule.activity.window.decorView
        val original = rule.runOnIdle { requireNotNull(findWebView(root)) }
        rule.waitUntil(10_000) { script(original, "document.readyState") == "\"complete\"" }
        val renderer = rule.runOnIdle { original.webViewRenderProcess }
        assumeNotNull(renderer) // Single-process WebView has no separate renderer.
        rule.runOnIdle { assertTrue(requireNotNull(renderer).terminate()) }
        rule.waitUntil(10_000) { rule.runOnUiThread { findWebView(root) == null } }
        rule.runOnIdle { assertNull(findWebView(root)) }
        rule.onNodeWithContentDescription("Skúsiť znova").assertIsDisplayed().assertIsFocused()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER)
        val replacement = rule.runOnIdle { requireNotNull(findWebView(root)) }
        assertNotSame(original, replacement)
        rule.waitUntil(10_000) { script(replacement, "document.readyState") == "\"complete\"" }
    }

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findWebView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun script(view: WebView, code: String): String? {
        val latch = CountDownLatch(1)
        var result: String? = null
        rule.runOnUiThread { view.evaluateJavascript(code) { result = it; latch.countDown() } }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
        return result
    }
}
