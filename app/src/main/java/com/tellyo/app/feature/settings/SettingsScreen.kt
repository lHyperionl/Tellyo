package com.tellyo.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tellyo.app.BuildConfig
import com.tellyo.app.core.model.VideoQualityPreference
import com.tellyo.app.core.ui.components.SectionHeading
import com.tellyo.app.core.ui.components.TellyoButton
import com.tellyo.app.core.ui.components.TellyoFocusableSurface
import com.tellyo.app.core.ui.components.TellyoFocusStyles
import com.tellyo.app.core.ui.components.TellyoIcon
import com.tellyo.app.core.ui.components.TellyoIcon as TellyoIconType
import com.tellyo.app.core.ui.theme.TellyoColors
import com.tellyo.app.feature.update.UpdateCheckStatus

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    navigationFocus: FocusRequester,
    entryFocus: FocusRequester? = null,
    autoFocusContent: Boolean = true,
    updateCheck: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    onCheckForUpdates: () -> Unit = {},
    onAction: (SettingsAction) -> Unit,
) {
    val motionFocus = entryFocus ?: remember { FocusRequester() }
    val qualityFocus = remember { FocusRequester() }
    val ambientFocus = remember { FocusRequester() }
    val adFilterFocus = remember { FocusRequester() }
    val updateFocus = remember { FocusRequester() }
    val resetFocus = remember { FocusRequester() }

    LaunchedEffect(autoFocusContent) {
        if (autoFocusContent) motionFocus.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Nastavenia", color = TellyoColors.TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
            val buildLabel = if (BuildConfig.DEBUG) " (vývojová verzia)" else ""
            Text("Tellyo ${BuildConfig.VERSION_NAME}$buildLabel", color = TellyoColors.TextMuted, fontSize = 17.sp)
        }

        SectionHeading(text = "Vzhľad a ovládanie")
        SettingsToggleRow(
            title = "Obmedziť animácie",
            description = "Vypne zväčšovanie a prechody pri pohybe ovládačom.",
            enabled = state.reduceMotion,
            focusRequester = motionFocus,
            navigationFocus = navigationFocus,
            downFocus = ambientFocus,
            onClick = { onAction(SettingsAction.ToggleReduceMotion) },
        )

        SettingsToggleRow(
            title = "Ambientné farby kanálov",
            description = "Použije farby loga na kartách kanálov a pri prepínaní počas prehrávania.",
            enabled = state.ambientChannelColors,
            focusRequester = ambientFocus,
            navigationFocus = navigationFocus,
            upFocus = motionFocus,
            downFocus = qualityFocus,
            onClick = { onAction(SettingsAction.ToggleAmbientChannelColors) },
        )

        SectionHeading(text = "Prehrávanie")
        SettingsChoiceRow(
            title = "Kvalita videa",
            description = state.videoQuality.description,
            value = state.videoQuality.label,
            focusRequester = qualityFocus,
            navigationFocus = navigationFocus,
            upFocus = ambientFocus,
            downFocus = adFilterFocus,
            onClick = { onAction(SettingsAction.CycleVideoQuality) },
        )
        SettingsInfoRow(
            title = "Prehrávač",
            description = "Media3 / ExoPlayer",
            icon = TellyoIconType.PLAY,
        )
        SettingsToggleRow(
            title = "Blokovať reklamy v prehrávači",
            description = "Blokuje reklamné požiadavky. Pri problémoch s prehrávaním vypnite.",
            enabled = state.blockEmbedAds,
            focusRequester = adFilterFocus,
            navigationFocus = navigationFocus,
            upFocus = qualityFocus,
            downFocus = updateFocus,
            onClick = { onAction(SettingsAction.ToggleBlockEmbedAds) },
        )

        SectionHeading(text = "Údržba")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TellyoButton(
                text = "Skontrolovať aktualizácie",
                icon = TellyoIconType.REFRESH,
                focusRequester = updateFocus,
                modifier = Modifier.focusProperties {
                    left = navigationFocus
                    up = adFilterFocus
                    down = resetFocus
                },
                enabled = updateCheck != UpdateCheckStatus.CHECKING,
                onClick = onCheckForUpdates,
            )
            val message = when (updateCheck) {
                UpdateCheckStatus.IDLE -> null
                UpdateCheckStatus.CHECKING -> "Kontrolujem aktualizácie…"
                UpdateCheckStatus.NONE_AVAILABLE -> if (BuildConfig.DEBUG) {
                    "Vývojová verzia nepodporuje aktualizácie."
                } else {
                    "Nie je dostupná nová aktualizácia."
                }
                UpdateCheckStatus.FAILED -> "Kontrola zlyhala. Skúste to znova."
            }
            if (message != null) {
                Text(
                    message,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    fontSize = 16.sp,
                    color = if (updateCheck == UpdateCheckStatus.FAILED) TellyoColors.Warning else TellyoColors.TextSecondary,
                )
            }
        }
        TellyoButton(
            text = "Obnoviť predvolené nastavenia",
            icon = TellyoIconType.SETTINGS,
            focusRequester = resetFocus,
            modifier = Modifier.focusProperties {
                left = navigationFocus
                up = updateFocus
            },
            onClick = { onAction(SettingsAction.Reset) },
        )
    }
}

@Composable
private fun SettingsChoiceRow(
    title: String,
    description: String,
    value: String,
    focusRequester: FocusRequester,
    navigationFocus: FocusRequester,
    upFocus: FocusRequester,
    downFocus: FocusRequester,
    onClick: () -> Unit,
) {
    TellyoFocusableSurface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .focusProperties {
                left = navigationFocus
                up = upFocus
                down = downFocus
            },
        shape = RoundedCornerShape(12.dp),
        focusRequester = focusRequester,
        contentDescription = "$title: $value",
        focusStyle = TellyoFocusStyles.Standard,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, color = TellyoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text(text = description, color = TellyoColors.TextSecondary, fontSize = 16.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = value, color = TellyoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                TellyoIcon(TellyoIconType.REFRESH, Modifier.size(22.dp), tint = TellyoColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    navigationFocus: FocusRequester,
    downFocus: FocusRequester,
    upFocus: FocusRequester? = null,
    onClick: () -> Unit,
) {
    TellyoFocusableSurface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .focusProperties {
                left = navigationFocus
                upFocus?.let { up = it }
                down = downFocus
            },
        shape = RoundedCornerShape(12.dp),
        focusRequester = focusRequester,
        contentDescription = "$title: ${if (enabled) "zapnuté" else "vypnuté"}",
        focusStyle = TellyoFocusStyles.Standard,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    color = TellyoColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(text = description, color = TellyoColors.TextSecondary, fontSize = 16.sp)
            }
            SettingIndicator(enabled = enabled)
        }
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    description: String,
    icon: TellyoIcon,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TellyoIcon(icon = icon, tint = TellyoColors.TextSecondary, modifier = Modifier.width(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = TellyoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(text = description, color = TellyoColors.TextSecondary, fontSize = 16.sp)
        }
    }
}

@Composable
private fun SettingIndicator(enabled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = if (enabled) "Zapnuté" else "Vypnuté",
            color = if (enabled) TellyoColors.TextPrimary else TellyoColors.TextSecondary,
            fontSize = 17.sp,
        )
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 30.dp)
                .background(if (enabled) TellyoColors.PrimaryBlue else TellyoColors.TextMuted, RoundedCornerShape(50))
                .padding(4.dp),
            contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Spacer(Modifier.size(22.dp).background(TellyoColors.BackgroundPrimary, RoundedCornerShape(50)))
        }
    }
}

private val VideoQualityPreference.label: String
    get() = when (this) {
        VideoQualityPreference.AUTO -> "AUTO"
        VideoQualityPreference.HIGH -> "VYSOKÁ"
        VideoQualityPreference.STABLE -> "STABILNÁ"
    }

private val VideoQualityPreference.description: String
    get() = when (this) {
        VideoQualityPreference.AUTO -> "Prispôsobí kvalitu pripojeniu (odporúčané)."
        VideoQualityPreference.HIGH -> "Preferuje najvyššiu dostupnú kvalitu. Načítanie môže trvať dlhšie."
        VideoQualityPreference.STABLE -> "Uprednostní plynulosť pri slabšom pripojení."
    }
