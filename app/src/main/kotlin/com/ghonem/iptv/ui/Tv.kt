package com.ghonem.iptv.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius

/** True on an Android TV device, where the edge of the screen is not safe to draw on. */
val LocalTv = staticCompositionLocalOf { false }

/**
 * The one tap target the app uses. It is a D-pad target too: focusable, with a gold ring
 * while it holds focus, and it scrolls itself into view in both axes so a remote can reach
 * every card in a rail and every row in a grid. Centre/OK is the click.
 */
/**
 * The focus look: a gold border, a gold glow around it, and a small lift. It has to read
 * from across a room, so it is deliberately not a tint.
 */
fun Modifier.tvFocusVisual(focused: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val lift = if (focused) 1.05f else 1f
    return this
        .graphicsLayer {
            scaleX = lift
            scaleY = lift
        }
        .then(
            if (focused) {
                Modifier
                    .shadow(
                        elevation = 18.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Palette.Violet,
                        spotColor = Palette.Violet
                    )
                    .border(3.dp, Palette.Violet, shape)
            } else {
                Modifier
            }
        )
}

/**
 * The one tap target the app uses. It is a D-pad target too: focusable, with the focus look
 * above while it holds focus, and it scrolls itself into view in both axes so a remote can
 * reach every card in a rail and every row in a grid. Centre/OK is the click.
 */
fun Modifier.tvClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // A mouse on a big screen gets the very same look as a remote: hover and focus share
    // one visual, so every target in the app lights up the same way.
    val hovered by source.collectIsHoveredAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) runCatching { bring.bringIntoView() }
    }
    this
        .bringIntoViewRequester(bring)
        .hoverable(source)
        .tvFocusVisual(focused || hovered, RoundedCornerShape(Radius.m))
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}
