package com.tellyo.app.feature.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tellyo.app.core.ui.components.TellyoButton
import com.tellyo.app.core.ui.components.TellyoProgressBar
import com.tellyo.app.core.ui.theme.TellyoColors
import java.io.File
import kotlinx.coroutines.flow.StateFlow

/** Leave playback alone until the viewer accepts. Keep it suspended across
 * verification, retries and trips to the system installer until dismissal. */
@Composable
internal fun UpdatePlaybackHost(
    updates: StateFlow<UpdateUiState>,
    playerVisible: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = updates.collectAsStateWithLifecycle()
    // Progress changes should only recompose the dialog.
    val suspended by remember(state) {
        derivedStateOf { state.value.phase != UpdatePhase.AVAILABLE || state.value.error != null }
    }
    if (suspended && playerVisible) {
        // Removing the player from composition disposes its WebView and video surface.
        Box(Modifier.fillMaxSize().background(TellyoColors.BackgroundPrimary))
    } else {
        // Keep Settings mounted so cancellation returns to the update button.
        LifecycleStartEffect(Unit) {
            onStart()
            onStopOrDispose { onStop() }
        }
        content()
    }
}

@Composable
fun UpdatePromptHost(viewModel: UpdateViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val apk = viewModel.uiState.value.apk
        if (apk != null && canInstallUpdates(context)) {
            launchInstaller(context, apk, viewModel::installFailed)
        } else viewModel.installFailed()
    }
    UpdatePrompt(
        state = state,
        onDownload = viewModel::downloadUpdate,
        onDismiss = viewModel::dismiss,
        onInstall = {
            state.apk?.let { apk ->
                if (canInstallUpdates(context)) {
                    launchInstaller(context, apk, viewModel::installFailed)
                } else {
                    try {
                        permissionLauncher.launch(Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}"),
                        ))
                    } catch (_: Exception) {
                        viewModel.installFailed()
                    }
                }
            }
        },
    )
}

private fun canInstallUpdates(context: Context): Boolean =
    Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

private fun launchInstaller(context: Context, apk: File, onFailure: () -> Unit) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("Tellyo update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    } catch (_: Exception) {
        onFailure()
    }
}

@Composable
fun UpdatePrompt(
    state: UpdateUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val update = state.update ?: return
    val actionFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LaunchedEffect(state.phase) {
            withFrameNanos { }
            actionFocus.requestFocus()
        }
        Column(
            modifier = Modifier.width(490.dp)
                .background(TellyoColors.SurfaceElevated, RoundedCornerShape(18.dp))
                .padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Aktualizácia Tellyo", fontSize = 25.sp, fontWeight = FontWeight.SemiBold,
                color = TellyoColors.TextPrimary)
            Text("K dispozícii je verzia ${update.versionName}.", fontSize = 17.sp,
                color = TellyoColors.TextPrimary)
            Text(
                when (state.phase) {
                    UpdatePhase.AVAILABLE -> "Chcete aktualizovať aplikáciu teraz?"
                    UpdatePhase.BLOCKED -> "Túto aktualizáciu nemožno bezpečne nainštalovať."
                    UpdatePhase.DOWNLOADING -> if (state.progress >= 1f) "Overuje sa aktualizácia…"
                        else "Sťahovanie aktualizácie… ${(state.progress * 100).toInt()} %"
                    UpdatePhase.READY -> "Aktualizácia je pripravená. Inštaláciu potvrďte na ďalšej obrazovke. TV môže požiadať o povolenie inštalovať aplikácie."
                },
                fontSize = 16.sp, color = TellyoColors.TextSecondary,
            )
            if (state.phase == UpdatePhase.DOWNLOADING) {
                TellyoProgressBar(state.progress, modifier = Modifier.fillMaxWidth())
            }
            state.error?.let { error ->
                Text(
                    when (error) {
                        UpdateError.DOWNLOAD -> "Sťahovanie zlyhalo. Skontrolujte pripojenie a voľné miesto v TV."
                        UpdateError.INTEGRITY -> "Súbor je neúplný alebo poškodený. Skúste ho stiahnuť znova."
                        UpdateError.PACKAGE -> "TV nedokáže overiť aplikáciu alebo jej verziu. Skontrolujte súbor APK na stránke vydania."
                        UpdateError.CERTIFICATE_UNAVAILABLE -> "TV nedokáže prečítať podpis aplikácie. Skúste otvoriť oficiálny súbor APK v inštalátore TV."
                        UpdateError.SIGNER_MISMATCH -> "Podpis aktualizácie sa líši od podpisu nainštalovanej aplikácie. Overte zdroj inštalácie. Opakované sťahovanie nepomôže."
                        UpdateError.INSTALL -> "Inštalátor sa nepodarilo otvoriť. Povoľte Tellyo inštalovať aplikácie v nastaveniach TV a skúste znova."
                    },
                    fontSize = 14.sp, color = TellyoColors.Warning,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val blocked = state.phase == UpdatePhase.BLOCKED
                if (state.phase != UpdatePhase.DOWNLOADING && !blocked) {
                    TellyoButton(
                        text = if (state.phase == UpdatePhase.READY) "Nainštalovať"
                            else if (state.error != null) "Skúsiť znova" else "Aktualizovať",
                        focusRequester = actionFocus,
                        primary = true,
                        onClick = if (state.phase == UpdatePhase.READY) onInstall else onDownload,
                    )
                }
                TellyoButton(
                    text = when (state.phase) {
                        UpdatePhase.DOWNLOADING -> "Zrušiť"
                        UpdatePhase.BLOCKED -> "Zavrieť"
                        else -> "Neskôr"
                    },
                    focusRequester = if (state.phase == UpdatePhase.DOWNLOADING || blocked) actionFocus else null,
                    onClick = onDismiss,
                )
            }
        }
    }
}
