package com.example.sociomusic.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

@Composable
fun Modifier.bounce(): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (pressed) .90f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "bounce")
    return graphicsLayer { scaleX = scale; scaleY = scale }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            pressed = true
            while (true) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                if (!c.pressed) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); break }
            }
            pressed = false
        }
    }
}

object Popups { var open by mutableIntStateOf(0) }

@Composable
fun Modifier.popIn(): Modifier {
    val a = remember { Animatable(.82f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    return graphicsLayer { scaleX = a.value; scaleY = a.value }
}

@Composable
private fun BlurBehind() = DisposableEffect(Unit) { Popups.open++; onDispose { Popups.open-- } }

@Composable
fun BIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    IconButton(onClick, modifier.bounce(), enabled, content = content)

@Composable
fun BFilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(), content: @Composable () -> Unit) =
    FilledIconButton(onClick, modifier.bounce(), colors = colors, content = content)

@Composable
fun BTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: ButtonColors = ButtonDefaults.textButtonColors(), content: @Composable RowScope.() -> Unit) =
    TextButton(onClick, modifier.bounce(), enabled, colors = colors, content = content)

@Composable
fun BFilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) =
    FilterChip(selected, onClick, label, modifier.bounce())

@Composable
fun BAlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, dismissButton: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null, text: (@Composable () -> Unit)? = null) {
    BlurBehind()
    AlertDialog(onDismissRequest, confirmButton, Modifier.popIn(), dismissButton, title = title, text = text)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BSheet(onDismissRequest: () -> Unit, containerColor: Color = BottomSheetDefaults.ContainerColor, content: @Composable ColumnScope.() -> Unit) {
    BlurBehind()
    ModalBottomSheet(onDismissRequest, containerColor = containerColor) { Column(Modifier.popIn(), content = content) }
}
