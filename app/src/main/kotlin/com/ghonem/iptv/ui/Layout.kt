package com.ghonem.iptv.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sizes derived from the screen, never fixed column counts, so the same UI works on
 * a small phone, a phone in landscape, a tablet and a big display.
 */
object Grid {

    /**
     * Smallest width a poster card may take; the grid then fits as many as it can. A wide,
     * short screen gets smaller cards, so a phone in landscape fills the row instead of
     * showing the same four cards with air around them.
     */
    fun minPoster(width: Dp, height: Dp = width): Dp {
        val wide = width > height * 1.4f
        return when {
            width < 400.dp -> 104.dp
            width < 600.dp -> if (wide) 96.dp else 112.dp
            width < 900.dp -> if (wide) 108.dp else 124.dp
            else -> if (wide) 120.dp else 136.dp
        }
    }

    /**
     * Category tiles are wider than posters. The thresholds are chosen so a phone in
     * portrait fits two, a phone in landscape four or more, and a tablet five or six.
     */
    fun minCategory(width: Dp, height: Dp = width): Dp {
        val wide = width > height * 1.4f
        return when {
            width < 400.dp -> 150.dp
            width < 600.dp -> if (wide) 140.dp else 164.dp
            width < 900.dp -> if (wide) 148.dp else 180.dp
            else -> if (wide) 170.dp else 190.dp
        }
    }

    fun gap(width: Dp): Dp = if (width < 600.dp) 12.dp else 16.dp

    /**
     * Width for cards in a horizontal rail: whole cards that exactly fill the row,
     * so no card is left half cut at rest and no big gutter is left at the end.
     */
    fun railCardWidth(available: Dp, availableHeight: Dp, minCard: Dp, gap: Dp, padding: Dp): Dp {
        val usable = (available - padding * 2).coerceAtLeast(minCard)
        // A 2:3 card must also fit the visible height, or its title never shows in landscape.
        val byHeight = (availableHeight * 0.66f) * 2f / 3f
        val target = minOf(minCard, byHeight).coerceAtLeast(88.dp)
        val count = ((usable + gap) / (target + gap)).toInt().coerceAtLeast(2)
        return (usable - gap * (count - 1).toFloat()) / count.toFloat()
    }

    /** Bottom padding for scrollable content, so the last row clears the bottom bar. */
    fun scrollBottom(compact: Boolean): Dp = if (compact) 64.dp else 88.dp

    /** Hero banners are shorter in landscape so a rail is visible without scrolling. */
    fun heroHeight(width: Dp, height: Dp): Dp =
        if (width > height) (height * 0.34f).coerceIn(120.dp, 170.dp) else 300.dp

    fun detailHeroHeight(width: Dp, height: Dp): Dp =
        if (width > height) 190.dp else 260.dp
}
