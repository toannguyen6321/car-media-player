package com.carmedia.player.ui.keyboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the keyboard types into: read the current text, write the new one. */
class KeyboardTarget(val read: () -> String, val write: (String) -> Unit)

/**
 * The app's own on-screen keyboard (2026-12-13, user decision): replaces the OS keyboard for the
 * search fields so it matches the player's look, can always be closed, and types Vietnamese with
 * [Telex] (toggle VI/EN). One per activity, provided by AppScaffold via [LocalCarKeyboard]; the
 * keyboard is laid out under the screen content (which shrinks) while a field is being edited.
 */
@Stable
class CarKeyboardState {
    var target by mutableStateOf<KeyboardTarget?>(null)
        private set
    var telex by mutableStateOf(true)
    val visible: Boolean get() = target != null
    private val composer = TelexComposer()

    fun open(t: KeyboardTarget) {
        if (target !== t) composer.reset()
        target = t
    }

    fun toggleTelex() {
        telex = !telex
        composer.reset()
    }

    /** Closes the keyboard; with [t], only if that field is the one being edited. */
    fun close(t: KeyboardTarget? = null) {
        if (t == null || target === t) target = null
    }

    fun type(c: Char) {
        val t = target ?: return
        t.write(composer.type(t.read(), c, telex))
    }

    fun backspace() {
        val t = target ?: return
        val s = t.read()
        composer.reset()
        if (s.isNotEmpty()) t.write(s.dropLast(1))
    }
}

/** Null where there is no in-app keyboard (dialogs keep the OS keyboard). */
val LocalCarKeyboard = staticCompositionLocalOf<CarKeyboardState?> { null }

private const val ROW_NUMBERS = "1234567890"
private const val ROW_1 = "qwertyuiop"
private const val ROW_2 = "asdfghjkl"
private const val ROW_3 = "zxcvbnm"

@Composable
fun CarKeyboard(state: CarKeyboardState, modifier: Modifier = Modifier) {
    BackHandler(enabled = state.visible) { state.close() }
    // 1080p head unit (~720dp high): 54dp keys ≈ 300dp keyboard; 600px-class screens: 46dp.
    val keyHeight = if (LocalConfiguration.current.screenHeightDp < 650) 46.dp else 54.dp
    val gap = 6.dp
    Box(
        modifier
            .fillMaxWidth()
            .background(CarColors.Surface)
            .border(1.dp, CarColors.Border)
            .padding(horizontal = Dimens.GutterLarge, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 1280.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            KeyRow(gap) { ROW_NUMBERS.forEach { c -> CharKey(c, keyHeight, state) } }
            KeyRow(gap) { ROW_1.forEach { c -> CharKey(c, keyHeight, state) } }
            KeyRow(gap) {
                Spacer(Modifier.weight(0.5f))
                ROW_2.forEach { c -> CharKey(c, keyHeight, state) }
                Spacer(Modifier.weight(0.5f))
            }
            KeyRow(gap) {
                val desc = stringResource(R.string.kb_telex)
                Key(
                    keyHeight,
                    weight = 1.5f,
                    onClick = { state.toggleTelex() },
                    description = desc,
                    background = if (state.telex) CarColors.Primary else CarColors.SurfaceHigh,
                ) {
                    Text(
                        if (state.telex) "VI" else "EN",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.telex) CarColors.OnPrimary else CarColors.Text,
                    )
                }
                ROW_3.forEach { c -> CharKey(c, keyHeight, state) }
                BackspaceKey(keyHeight, state)
            }
            KeyRow(gap) {
                IconKey(Icons.Outlined.KeyboardHide, stringResource(R.string.kb_hide), keyHeight, 2f) { state.close() }
                Key(keyHeight, weight = 6f, onClick = { state.type(' ') }, description = stringResource(R.string.kb_space)) {
                    Text(
                        if (state.telex) stringResource(R.string.kb_space_telex) else stringResource(R.string.kb_space),
                        style = MaterialTheme.typography.labelLarge,
                        color = CarColors.TextSecondary,
                    )
                }
                Key(keyHeight, weight = 2f, onClick = { state.close() }, description = null, background = CarColors.Primary) {
                    Text(stringResource(R.string.kb_done), style = MaterialTheme.typography.titleMedium, color = CarColors.OnPrimary)
                }
            }
        }
    }
}

@Composable
private fun KeyRow(gap: Dp, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), content = content)

@Composable
private fun RowScope.Key(
    height: Dp,
    weight: Float = 1f,
    onClick: () -> Unit,
    description: String?,
    background: Color = CarColors.SurfaceHigh,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .weight(weight)
            .height(height)
            .clip(KeyShape)
            .background(if (pressed) CarColors.Active.copy(alpha = 0.45f) else background)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun RowScope.CharKey(c: Char, height: Dp, state: CarKeyboardState) =
    Key(height, onClick = { state.type(c) }, description = null) {
        Text(c.toString(), style = MaterialTheme.typography.headlineSmall, color = CarColors.Text)
    }

@Composable
private fun RowScope.IconKey(icon: ImageVector, description: String, height: Dp, weight: Float, onClick: () -> Unit) =
    Key(height, weight, onClick, description) {
        Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(30.dp))
    }

/** Deletes one character per tap; held down it repeats. */
@Composable
private fun RowScope.BackspaceKey(height: Dp, state: CarKeyboardState) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val desc = stringResource(R.string.kb_backspace)
    Box(
        Modifier
            .weight(1.5f)
            .height(height)
            .clip(KeyShape)
            .background(if (pressed) CarColors.Active.copy(alpha = 0.45f) else CarColors.SurfaceHigh)
            .semantics { contentDescription = desc; role = Role.Button }
            .pointerInput(state) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        state.backspace()
                        val repeat = scope.launch {
                            delay(450)
                            while (true) {
                                state.backspace()
                                delay(70)
                            }
                        }
                        tryAwaitRelease()
                        repeat.cancel()
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Backspace, null, tint = CarColors.Text, modifier = Modifier.size(30.dp))
    }
}

private val KeyShape = RoundedCornerShape(8.dp)
