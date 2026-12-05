package com.carmedia.player.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.settings.ThemeMode
import com.carmedia.player.ui.components.FilterDropdown
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.driving.DrivingMode
import com.carmedia.player.ui.theme.CarColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CarSettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val driving: DrivingMode,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val drivingActive: StateFlow<Boolean> = driving.active

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(transform) }
    }

    fun setDriving(on: Boolean) = driving.set(on)
}

/** P05-03 (AR-07, A7): start-up behaviour. Both off by default. */
@Composable
fun GeneralPane(vm: CarSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    PaneColumn(R.string.settings_general) {
        ToggleRow(
            Icons.Outlined.PowerSettingsNew,
            stringResource(R.string.set_auto_boot),
            stringResource(R.string.set_auto_boot_desc),
            s.autoBoot,
        ) { v -> vm.update { it.copy(autoBoot = v) } }
        Divider()
        ToggleRow(
            Icons.Outlined.PlayCircleOutline,
            stringResource(R.string.set_auto_play),
            stringResource(R.string.set_auto_play_desc),
            s.autoPlayOnStart,
        ) { v -> vm.update { it.copy(autoPlayOnStart = v) } }
        Divider()
        Text(stringResource(R.string.placeholder_phase, "06"), style = MaterialTheme.typography.bodyMedium, color = CarColors.TextSecondary)
    }
}

/** P05-04 theme, P05-05 screen saver. */
@Composable
fun DisplayPane(vm: CarSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    PaneColumn(R.string.settings_display) {
        SettingRow(Icons.Outlined.Palette, stringResource(R.string.set_theme), stringResource(R.string.set_theme_desc)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple(ThemeMode.DARK, R.string.theme_dark, Icons.Outlined.DarkMode),
                    Triple(ThemeMode.LIGHT, R.string.theme_light, Icons.Outlined.LightMode),
                    Triple(ThemeMode.AUTO, R.string.theme_auto, Icons.Outlined.Brightness6),
                ).forEach { (mode, label, icon) ->
                    TabButton(stringResource(label), if (s.theme == mode) Icons.Outlined.CheckCircle else icon, s.theme == mode, { vm.update { it.copy(theme = mode) } })
                }
            }
        }
        Divider()
        val saverLabel = @Composable { m: Int -> if (m == 0) stringResource(R.string.set_off) else pluralStringResource(R.plurals.minutes, m, m) }
        SettingRow(Icons.Outlined.Bedtime, stringResource(R.string.set_screen_saver), stringResource(R.string.set_screen_saver_desc)) {
            val options = SAVER_MINUTES.map { m -> saverLabel(m) to { vm.update { it.copy(screenSaverMinutes = m) } } }
            FilterDropdown(saverLabel(s.screenSaverMinutes), s.screenSaverMinutes > 0, options)
        }
    }
}

/** P05-01/02/05 (D1, D2, A6): no speed rules, no duck %; focus behaviour is always on. */
@Composable
fun DrivingPane(vm: CarSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val active by vm.drivingActive.collectAsStateWithLifecycle()
    PaneColumn(R.string.settings_driving) {
        ToggleRow(Icons.Outlined.DirectionsCar, stringResource(R.string.set_driving_now), stringResource(R.string.set_driving_now_desc), active) { vm.setDriving(it) }
        Divider()
        ToggleRow(Icons.Outlined.DirectionsCar, stringResource(R.string.set_driving_on_start), stringResource(R.string.set_driving_on_start_desc), s.drivingModeOnStart) { v ->
            vm.update { it.copy(drivingModeOnStart = v) }
        }
        Divider()
        SettingRow(Icons.Outlined.Navigation, stringResource(R.string.set_duck), stringResource(R.string.set_duck_desc)) { AlwaysOn() }
        Divider()
        SettingRow(Icons.Outlined.Call, stringResource(R.string.set_call_pause), stringResource(R.string.set_call_pause_desc)) { AlwaysOn() }
        Divider()
        val restLabel = @Composable { h: Int -> if (h == 0) stringResource(R.string.set_off) else pluralStringResource(R.plurals.hours, h, h) }
        SettingRow(Icons.Outlined.Coffee, stringResource(R.string.set_rest), stringResource(R.string.set_rest_desc)) {
            val options = REST_HOURS.map { h -> restLabel(h) to { vm.update { it.copy(restReminderHours = h) } } }
            FilterDropdown(restLabel(s.restReminderHours), s.restReminderHours > 0, options)
        }
    }
}

private val SAVER_MINUTES = listOf(0, 1, 5, 10, 30)
private val REST_HOURS = listOf(0, 1, 2, 3, 4)

@Composable
private fun PaneColumn(title: Int, content: @Composable () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
        Spacer(Modifier.size(4.dp))
        content()
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = CarColors.Border)

@Composable
private fun SettingRow(icon: ImageVector, title: String, description: String?, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CarColors.Text)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
        }
        trailing()
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    SettingRow(icon, title, description) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CarColors.Primary,
                uncheckedThumbColor = CarColors.TextSecondary,
                uncheckedTrackColor = CarColors.SurfaceHigh,
                uncheckedBorderColor = CarColors.Border,
            ),
        )
    }

@Composable
private fun AlwaysOn() {
    Text(stringResource(R.string.set_always_on), style = MaterialTheme.typography.titleSmall, color = CarColors.Success)
}
