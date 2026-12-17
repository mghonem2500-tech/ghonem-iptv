package com.ghonem.iptv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Design tokens for the premium dark theme. Everything the UI draws takes its
 * colour, spacing and radius from here so the whole app stays consistent.
 */
object Palette {
    /** Near-black with a violet cast, so cards read as raised surfaces. */
    val Bg = Color(0xFF07060C)
    val BgSoft = Color(0xFF0C0A14)
    val Surface = Color(0xFF130F1F)
    val SurfaceHigh = Color(0xFF1B1530)
    val Stroke = Color(0xFF2A2140)

    /** Violet accent, from 1.0.43 on. The gold of the first designs is gone. */
    val Violet = Color(0xFF8B5CF6)
    val VioletSoft = Color(0xFFA855F7)
    val VioletDeep = Color(0xFF6D28D9)
    val VioletGlow = Color(0x558B5CF6)
    val VioletFaint = Color(0x228B5CF6)

    val Text = Color(0xFFF5F7FA)
    val TextDim = Color(0xFF98A3B3)
    val TextFaint = Color(0xFF6B7686)
    val Danger = Color(0xFFFF7B72)
    val Success = Color(0xFF5FD1A0)
    /** Medium quality: readable on the dark background, not as loud as the danger red. */
    val Amber = Color(0xFFFFC24B)
}

/** 4/8/12/16/24/32 spacing scale. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii: small controls, cards, big sheets, pills. */
object Radius {
    val s = 10.dp
    val m = 16.dp
    val l = 22.dp
    val xl = 28.dp
    val pill = 50.dp
}

/** Type scale in sp, kept small enough to read on a weak phone. */
object Type {
    const val display = 30
    const val title = 22
    const val section = 17
    const val body = 14
    const val label = 13
    const val caption = 11
}
