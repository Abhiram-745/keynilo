package app.safetykeyboard.ui.art

import app.safetykeyboard.R

// What moves in a painted landscape. All places are in the picture's own pixels: a new or resized file needs new ones here.
// People are never bent: those who move are drawn in parts, see Acting.kt.

internal val cast: Map<Int, Part> = mapOf(
    R.drawable.art_meadow to Part(fills = true, pins = listOf(
        Pin(1090f, 200f, 330f, 170f, 16f, 0f, every = 17f), Pin(1085f, 545f, 170f, 150f, 1085f, 660f, 4f, 4.2f), Pin(1096f, 385f, 42f, 110f, 1096f, 450f, 2.5f, 5f),
        Pin(430f, 560f, 330f, 70f, 7f, 0f, every = 5f),
    )),
    R.drawable.art_lake to Part(fills = true, pins = listOf(
        Pin(900f, 70f, 210f, 200f, 14f, 8f, every = 9f), Pin(880f, 215f, 300f, 130f, -16f, 7f, every = 11f), Pin(1130f, 420f, 75f, 170f, 1130f, 560f, 1.6f, 6f),
    )),
)
