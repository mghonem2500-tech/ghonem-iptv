package com.ghonem.iptv.ui

import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius

/** True on an Android TV device, where the edge of the screen is not safe to draw on. */
val LocalTv = staticCompositionLocalOf { false }

/**
 * Lets a test read whether a target is showing its active look. It carries no meaning for a
 * screen reader, which is the point: it exists so the hover path can be asserted.
 */
val TvActive = SemanticsPropertyKey<Boolean>("TvActive")
var SemanticsPropertyReceiver.tvActive by TvActive

/**
 * The focus look: a violet border, a violet glow around it, and a small lift. It has to read
 * from across a room, so it is deliberately not a tint.
 */
fun Modifier.tvFocusVisual(active: Boolean, shape: Shape): Modifier {
    if (!active) return this
    return this
        // The ring has to sit on top of the artwork. A card's poster is drawn after a border in
        // the same chain, which hides the border on every card that has an image; drawing the
        // ring after the content puts it back on top. The glow is drawn here too, as a wider
        // translucent stroke, so it does not depend on a shadow layer.
        .drawWithContent {
            drawContent()
            val stroke = 3.dp.toPx()
            val inset = stroke / 2f
            val radius = when (shape) {
                is RoundedCornerShape -> shape.topStart.toPx(size, this) - inset
                else -> 0f
            }.coerceAtLeast(0f)
            val w = (size.width - stroke).coerceAtLeast(0f)
            val h = (size.height - stroke).coerceAtLeast(0f)
            val topLeft = Offset(inset, inset)
            val corner = CornerRadius(radius, radius)
            drawRoundRect(
                color = Palette.Violet.copy(alpha = 0.22f),
                topLeft = topLeft,
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(width = stroke * 3.2f)
            )
            drawRoundRect(
                color = Palette.Violet,
                topLeft = topLeft,
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(width = stroke)
            )
        }
}

/**
 * The one tap target the app uses: a click, a D-pad target and a mouse target.
 *
 * Focus, hover and press all light the same visual, from one place. Hover is taken two ways
 * on purpose: through its own `hoverable` interaction source, and from the raw pointer
 * Enter/Exit events, because some devices and launchers never emit hover interactions and the
 * pointer would otherwise rest on a card with nothing happening.
 */
fun Modifier.tvClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val hoverSource = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val pressed by source.collectIsPressedAsState()
    val hovered by hoverSource.collectIsHoveredAsState()
    var pointerInside by remember { mutableStateOf(false) }
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) runCatching { bring.bringIntoView() }
    }
    val active = enabled && (focused || pressed || hovered || pointerInside)
    this
        .bringIntoViewRequester(bring)
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Enter -> pointerInside = true
                        PointerEventType.Exit -> pointerInside = false
                        else -> Unit
                    }
                }
            }
        }
        .hoverable(hoverSource)
        .semantics { tvActive = active }
        .tvFocusVisual(active, RoundedCornerShape(Radius.m))
        // Some TV boxes report touch mode even when a remote is attached.
        .focusProperties { canFocus = enabled }
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}
