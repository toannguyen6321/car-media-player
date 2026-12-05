package com.carmedia.player.ui.settings

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.carmedia.player.BuildConfig
import com.carmedia.player.R
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.KeyValueRow
import com.carmedia.player.ui.components.ScreenHeader
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** Settings categories (P06-01). No "Âm thanh" category in V1.0 (decision D1). */
enum class SettingsSection(@StringRes val title: Int, val icon: ImageVector, val ready: Boolean) {
    GENERAL(R.string.settings_general, Icons.Outlined.Tune, true),
    STORAGE(R.string.settings_storage, Icons.Outlined.SdStorage, true),
    PLAYBACK(R.string.settings_playback, Icons.Outlined.PlayCircleOutline, false),
    DISPLAY(R.string.settings_display, Icons.Outlined.Tv, true),
    DRIVING(R.string.settings_driving, Icons.Outlined.DirectionsCar, true),
    LANGUAGE(R.string.settings_language, Icons.Outlined.Language, true),
    ABOUT(R.string.settings_about, Icons.Outlined.Info, true),
}

@Composable
fun SettingsScreen(onOpenDiagnostics: () -> Unit, initialSection: SettingsSection = SettingsSection.STORAGE) {
    var section by rememberSaveable { mutableStateOf(initialSection) }
    CarPanel(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_settings), Icons.Outlined.Settings)
        Spacer(Modifier.height(Dimens.Gutter))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.GutterLarge)) {
            Column(
                Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SettingsSection.entries.forEach { s ->
                    SectionItem(s, s == section) { section = s }
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(Dimens.Corner))
                    .border(1.dp, CarColors.Border, RoundedCornerShape(Dimens.Corner))
                    .padding(Dimens.GutterLarge),
            ) {
                when (section) {
                    SettingsSection.STORAGE -> StoragePane()
                    SettingsSection.GENERAL -> GeneralPane()
                    SettingsSection.DISPLAY -> DisplayPane()
                    SettingsSection.DRIVING -> DrivingPane()
                    SettingsSection.LANGUAGE -> LanguagePane()
                    SettingsSection.ABOUT -> AboutPane(onOpenDiagnostics)
                    else -> Text(
                        stringResource(R.string.placeholder_phase, "06"),
                        style = MaterialTheme.typography.titleMedium,
                        color = CarColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionItem(section: SettingsSection, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Dimens.TouchMin)
            .clip(RoundedCornerShape(Dimens.CornerSmall))
            .background(if (selected) CarColors.Primary else CarColors.Surface)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(section.icon, null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            stringResource(section.title),
            style = MaterialTheme.typography.titleSmall,
            color = if (section.ready || selected) (if (selected) CarColors.OnPrimary else CarColors.Text) else CarColors.TextSecondary,
        )
    }
}

@Composable
private fun LanguagePane() {
    // Empty list = follow system: Vietnamese if the device locale is vi, otherwise English.
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val options = listOf(
        "" to stringResource(R.string.language_system),
        "vi" to stringResource(R.string.language_vi),
        "en" to stringResource(R.string.language_en),
    )
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
        options.forEach { (tag, label) ->
            val selected = current.substringBefore('-') == tag || (tag.isEmpty() && current.isEmpty())
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(Dimens.TouchLarge)
                    .clip(RoundedCornerShape(Dimens.CornerSmall))
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) CarColors.Primary else CarColors.Border,
                        RoundedCornerShape(Dimens.CornerSmall),
                    )
                    .clickable(role = Role.RadioButton) {
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                        )
                    }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    tint = if (selected) CarColors.Primary else CarColors.TextSecondary,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.width(20.dp))
                Text(label, style = MaterialTheme.typography.titleMedium, color = CarColors.Text)
            }
        }
    }
}

@Composable
private fun AboutPane(onOpenDiagnostics: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
        Spacer(Modifier.height(12.dp))
        KeyValueRow(stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = CarColors.Border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.MonitorHeart, null, tint = CarColors.Text, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.nav_diagnostics), style = MaterialTheme.typography.titleMedium, color = CarColors.Text)
                Text(stringResource(R.string.settings_diagnostics_desc), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
            }
            CarButton(stringResource(R.string.action_open), onOpenDiagnostics, primary = true)
        }
    }
}
