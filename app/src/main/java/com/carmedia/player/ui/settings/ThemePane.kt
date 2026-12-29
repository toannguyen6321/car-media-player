package com.carmedia.player.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.theme.BuiltInTheme
import com.carmedia.player.data.theme.BuiltInThemes
import com.carmedia.player.data.theme.ContrastIssue
import com.carmedia.player.data.theme.DEFAULT_THEME_ID
import com.carmedia.player.data.theme.InstalledTheme
import com.carmedia.player.data.theme.PreparedTheme
import com.carmedia.player.data.theme.ThemeFormatException
import com.carmedia.player.data.theme.ThemeResolver
import com.carmedia.player.data.theme.ThemeStore
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.ConfirmDialog
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.CarPalette
import com.carmedia.player.ui.theme.Dimens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

sealed interface ThemeUi {
    data object Idle : ThemeUi
    data object Working : ThemeUi
    /** Same id installed and/or low contrast: ask before installing (contrast only warns). */
    data class Confirm(val prepared: PreparedTheme) : ThemeUi
    data class Imported(val spec: com.carmedia.player.data.theme.ThemeSpec) : ThemeUi
    data class Failed(val message: Int, val detail: String?) : ThemeUi
}

/** 2026-12-28 (user decision): imported themes, docs/10-THEME-FORMAT.md. */
@HiltViewModel
class ThemeSettingsViewModel @Inject constructor(
    private val store: ThemeStore,
    private val repo: SettingsRepository,
) : ViewModel() {
    val installed: StateFlow<List<InstalledTheme>> = store.installed
    val selectedId: StateFlow<String> = repo.settings.map { it.themeId }.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_THEME_ID)
    private val _ui = MutableStateFlow<ThemeUi>(ThemeUi.Idle)
    val ui: StateFlow<ThemeUi> = _ui.asStateFlow()

    fun open(uri: Uri) {
        if (_ui.value == ThemeUi.Working) return
        _ui.value = ThemeUi.Working
        viewModelScope.launch {
            _ui.value = try {
                val p = store.prepare(uri)
                if (p.issues.isEmpty() && p.replaces == null && BuiltInThemes.find(p.spec.id) == null) install(p) else ThemeUi.Confirm(p)
            } catch (e: ThemeFormatException) {
                AppLog.w(TAG, "Theme rejected: ${e.message}")
                ThemeUi.Failed(e.reason.message(), e.detail)
            } catch (e: Exception) {
                AppLog.e(TAG, "Theme import failed", e)
                ThemeUi.Failed(R.string.theme_err_read, e.message)
            }
        }
    }

    fun confirm(p: PreparedTheme) {
        _ui.value = ThemeUi.Working
        viewModelScope.launch {
            _ui.value = try {
                install(p)
            } catch (e: Exception) {
                AppLog.e(TAG, "Theme install failed", e)
                ThemeUi.Failed(R.string.theme_err_read, e.message)
            }
        }
    }

    fun cancel(p: PreparedTheme) {
        _ui.value = ThemeUi.Idle
        viewModelScope.launch { store.discard(p) }
    }

    /** An imported theme is applied at once: importing it means the user wants to use it. */
    private suspend fun install(p: PreparedTheme): ThemeUi {
        val t = store.commit(p)
        repo.update { it.copy(themeId = t.spec.id) }
        return ThemeUi.Imported(t.spec)
    }

    fun apply(id: String) {
        _ui.value = ThemeUi.Idle
        viewModelScope.launch { repo.update { it.copy(themeId = id) } }
    }

    fun delete(id: String) {
        _ui.value = ThemeUi.Idle
        viewModelScope.launch {
            store.delete(id)
            // Removing a built-in's override keeps it selected: the original shows again.
            if (BuiltInThemes.find(id) == null) repo.update { if (it.themeId == id) it.copy(themeId = DEFAULT_THEME_ID) else it }
        }
    }

    fun dismiss() { _ui.value = ThemeUi.Idle }

    private fun ThemeFormatException.Reason.message(): Int = when (this) {
        ThemeFormatException.Reason.NOT_ZIP -> R.string.theme_err_not_zip
        ThemeFormatException.Reason.NOT_A_THEME -> R.string.theme_err_not_a_theme
        ThemeFormatException.Reason.NO_THEME_JSON -> R.string.theme_err_no_json
        ThemeFormatException.Reason.BAD_JSON -> R.string.theme_err_bad_json
        ThemeFormatException.Reason.NEWER_FORMAT -> R.string.theme_err_newer
        ThemeFormatException.Reason.MISSING_FIELD -> R.string.theme_err_missing
        ThemeFormatException.Reason.BAD_ID -> R.string.theme_err_bad_id
        ThemeFormatException.Reason.BAD_COLOR -> R.string.theme_err_bad_color
        ThemeFormatException.Reason.BAD_VALUE -> R.string.theme_err_bad_value
        ThemeFormatException.Reason.BAD_IMAGE -> R.string.theme_err_bad_image
        ThemeFormatException.Reason.TOO_LARGE -> R.string.theme_err_too_large
        ThemeFormatException.Reason.UNSAFE_PATH -> R.string.theme_err_unsafe_path
    }

    private companion object { const val TAG = "Themes" }
}

/** Settings › Hiển thị › Theme: built-in Default + imported themes, import / apply / delete. */
@Composable
fun ThemeSection(vm: ThemeSettingsViewModel = hiltViewModel()) {
    val installed by vm.installed.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::open) }
    val vietnamese = LocalConfiguration.current.locales[0].language == Locale("vi").language
    // The selected theme may have been deleted / be unreadable: then the default is what shows.
    val current = selectedId.takeIf { id -> BuiltInThemes.find(id) != null || installed.any { it.spec.id == id } } ?: DEFAULT_THEME_ID
    var deleting by remember { mutableStateOf<InstalledTheme?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingRow(Icons.Outlined.Style, stringResource(R.string.set_theme_pack), stringResource(R.string.set_theme_pack_desc)) {
            CarButton(stringResource(R.string.theme_import), { picker.launch(ZIP_TYPES) }, icon = Icons.Outlined.FileOpen)
        }
        BuiltInThemes.all.forEach { b ->
            val override = installed.firstOrNull { it.spec.id == b.spec.id }
            val shown = override?.spec ?: b.spec
            ThemeRow(
                name = b.displayName(vietnamese),
                detail = if (override == null) {
                    stringResource(R.string.theme_builtin) + " · " + variants(b.spec)
                } else {
                    stringResource(R.string.theme_builtin_overridden, override.spec.displayName(vietnamese), override.spec.version ?: "—") + " · " + variants(shown)
                },
                swatch = ThemeResolver.palette(shown, CarColors.lightMode),
                selected = current == b.spec.id,
                onApply = { vm.apply(b.spec.id) },
                onDelete = override?.let { { deleting = it } },
                restore = true,
            )
        }
        installed.filter { BuiltInThemes.find(it.spec.id) == null }.forEach { t ->
            val s = t.spec
            ThemeRow(
                name = s.displayName(vietnamese),
                detail = listOfNotNull(s.author, s.version?.let { "v$it" }, variants(s)).joinToString(" · "),
                swatch = ThemeResolver.palette(s, CarColors.lightMode),
                selected = current == s.id,
                onApply = { vm.apply(s.id) },
                onDelete = { deleting = t },
            )
        }
        when (val u = ui) {
            ThemeUi.Working -> LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = CarColors.Active, trackColor = CarColors.Border)
            is ThemeUi.Imported -> Text(stringResource(R.string.theme_imported, u.spec.displayName(vietnamese)), style = MaterialTheme.typography.bodyMedium, color = CarColors.Success)
            is ThemeUi.Failed -> Text(
                stringResource(u.message, u.detail ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.Warning,
            )
            else -> Unit
        }
    }

    (ui as? ThemeUi.Confirm)?.let { c -> ConfirmImportDialog(c.prepared, vietnamese, vm) }

    deleting?.let { t ->
        val builtIn = BuiltInThemes.find(t.spec.id)
        ConfirmDialog(
            title = stringResource(if (builtIn != null) R.string.theme_restore_title else R.string.theme_delete_title),
            text = if (builtIn != null) {
                stringResource(R.string.theme_restore_text, builtIn.displayName(vietnamese), t.spec.displayName(vietnamese))
            } else {
                stringResource(R.string.theme_delete_text, t.spec.displayName(vietnamese))
            },
            confirm = stringResource(if (builtIn != null) R.string.theme_restore else R.string.action_delete),
            onConfirm = { vm.delete(t.spec.id); deleting = null },
            onDismiss = { deleting = null },
            destructive = builtIn == null,
        )
    }
}

/** Dark / Light have a string; a bundled theme uses its theme.json name. */
@Composable
private fun BuiltInTheme.displayName(vietnamese: Boolean): String = name?.let { stringResource(it) } ?: spec.displayName(vietnamese)

/** Zip only (user decision 2026-12-29); some providers report the Windows zip type. */
private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed")

@Composable
private fun variants(s: com.carmedia.player.data.theme.ThemeSpec): String = stringResource(
    when {
        s.dark != null && s.light != null -> R.string.theme_variants_both
        s.dark != null -> R.string.theme_variants_dark
        else -> R.string.theme_variants_light
    },
)

@Composable
private fun ConfirmImportDialog(p: PreparedTheme, vietnamese: Boolean, vm: ThemeSettingsViewModel) {
    val builtIn = BuiltInThemes.find(p.spec.id)
    val lines = buildList {
        if (builtIn != null) add(stringResource(R.string.theme_override_text, builtIn.displayName(vietnamese)))
        p.replaces?.let { old ->
            add(stringResource(R.string.theme_replace_text, old.spec.displayName(vietnamese), old.spec.version ?: "—", p.spec.version ?: "—"))
        }
        if (p.issues.isNotEmpty()) {
            add(stringResource(R.string.theme_contrast_text))
            p.issues.forEach { add(issueLine(it)) }
        }
    }
    ConfirmDialog(
        title = stringResource(R.string.theme_confirm_title, p.spec.displayName(vietnamese)),
        text = lines.joinToString("\n"),
        confirm = stringResource(if (p.issues.isNotEmpty()) R.string.theme_import_anyway else R.string.theme_replace),
        onConfirm = { vm.confirm(p) },
        onDismiss = { vm.cancel(p) },
    )
}

@Composable
private fun issueLine(i: ContrastIssue): String {
    val variant = stringResource(if (i.variant == "light") R.string.theme_light else R.string.theme_dark)
    return "• $variant: ${i.foreground} / ${i.background} " +
        String.format(Locale.ROOT, "%.1f:1", i.ratio) + " (" + String.format(Locale.ROOT, "≥ %.1f:1", i.minimum) + ")"
}

@Composable
private fun ThemeRow(
    name: String,
    detail: String,
    swatch: CarPalette,
    selected: Boolean,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?,
    /** [onDelete] removes a built-in's override: "Restore original" instead of a bin. */
    restore: Boolean = false,
) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(CarColors.Control)
            .border(if (selected) 2.dp else 1.dp, if (selected) CarColors.Active else CarColors.Border, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(swatch)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) {
            TabButton(stringResource(R.string.theme_in_use), Icons.Outlined.CheckCircle, true, {})
        } else {
            CarButton(stringResource(R.string.theme_apply), onApply)
        }
        if (onDelete != null) {
            Spacer(Modifier.width(8.dp))
            if (restore) {
                CarIconButton(Icons.Outlined.Restore, stringResource(R.string.theme_restore), onDelete)
            } else {
                CarIconButton(Icons.Outlined.Delete, stringResource(R.string.action_delete), onDelete, tint = CarColors.Error)
            }
        }
    }
}

/** Mini preview: the theme's background with surface, primary, active, text and favourite dots. */
@Composable
private fun Swatch(p: CarPalette) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(p.background)
            .border(1.dp, CarColors.Border, RoundedCornerShape(8.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(p.surface, p.primary, p.active, p.text, p.favorite).forEach { c -> Dot(c) }
    }
}

@Composable
private fun Dot(c: Color) {
    Box(Modifier.size(22.dp).clip(CircleShape).background(c).border(1.dp, Color(0x33808080), CircleShape))
}
