package com.ghonem.iptv.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sizes derived from the screen, never fixed column counts, so the same UI works on
 * a small phone, a phone in landscape, a tablet and a big display.
 */
object Grid {

    /** Smallest width a poster card may take; the grid then fits as many as it can. */
    fun minPoster(width: Dp): Dp = when {
        width < 400.dp -> 104.dp
        width < 600.dp -> 112.dp
        width < 900.dp -> 124.dp
        else -> 136.dp
    }

    /** Category tiles are wider than posters. */
    fun minCategory(width: Dp): Dp = when {
        width < 400.dp -> 150.dp
        width < 600.dp -> 164.dp
        width < 900.dp -> 180.dp
        else -> 200.dp
    }

    fun gap(width: Dp): Dp = if (width < 600.dp) 12.dp else 16.dp

    /**
     * Width for cards in a horizontal rail: whole cards that exactly fill the row,
     * so no card is left half cut at rest and no big gutter is left at the end.
     */
    fun railCardWidth(available: Dp, minCard: Dp, gap: Dp, padding: Dp): Dp {
        val usable = (available - padding * 2).coerceAtLeast(minCard)
        val count = ((usable + gap) / (minCard + gap)).toInt().coerceAtLeast(2)
        return (usable - gap * (count - 1).toFloat()) / count.toFloat()
    }

    /** Hero banners are shorter in landscape so a rail is visible without scrolling. */
    fun heroHeight(width: Dp, height: Dp): Dp =
        if (width > height) (height * 0.34f).coerceIn(120.dp, 170.dp) else 300.dp

    fun detailHeroHeight(width: Dp, height: Dp): Dp =
        if (width > height) 190.dp else 260.dp
}
