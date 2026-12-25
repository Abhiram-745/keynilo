package app.safetykeyboard.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import app.safetykeyboard.R
import kotlin.math.sin

// Who moves in which picture. All places are in the picture's own pixels: a new or resized file needs new ones here.

private fun eyes(vararg at: Float) = at.toList().chunked(4) { it.toFloatArray() }

/** A head that tilts on its neck at [x], [y]. */
private fun head(midX: Float, midY: Float, reachX: Float, reachY: Float, x: Float, y: Float, turn: Float, every: Float) =
    Pin(midX, midY, reachX, reachY, x, y, turn, every)

internal val cast: Map<Int, Part> = mapOf(
    R.drawable.art_teen to Part(
        eyes(256f, 186f, 9f, 11.5f, 312f, 201f, 8f, 10.5f),
        listOf(head(260f, 170f, 260f, 270f, 225f, 300f, -1.8f, 6.4f), Pin(330f, 400f, 140f, 110f, -2f, -6f, every = 5.2f, way = Way.Pat)),
    ),
    R.drawable.art_gran to Part(
        eyes(184f, 180f, 9f, 10.5f, 246f, 166f, 9f, 11f),
        listOf(head(235f, 150f, 280f, 260f, 290f, 285f, 1.8f, 7f), Pin(150f, 400f, 150f, 120f, 2f, -6f, every = 6.1f, way = Way.Pat)),
    ),
    // Its dots are drawn on the lens, so that holds still.
    R.drawable.art_spot to Part(
        eyes(218f, 164f, 8f, 11f, 279f, 148f, 7.5f, 10.5f),
        listOf(head(180f, 130f, 230f, 250f, 180f, 280f, 1.6f, 6f)),
    ),
    R.drawable.art_nudge to Part(
        eyes(260f, 200f, 9f, 11f, 312f, 213f, 8f, 10.5f),
        listOf(head(250f, 180f, 230f, 260f, 225f, 325f, 1.7f, 6.2f), Pin(330f, 410f, 75f, 65f, 5f, -4f, every = 4.4f, way = Way.Pat)),
    ),
    R.drawable.art_choose to Part(
        eyes(262f, 181f, 8.5f, 10.5f, 326f, 162f, 9f, 11f),
        listOf(head(250f, 140f, 240f, 250f, 245f, 290f, 1.7f, 6.6f), Pin(430f, 410f, 95f, 100f, 0f, 8f, every = 4.8f, way = Way.Pat)),
    ),
    R.drawable.art_celebrate to Part(
        eyes(148f, 147f, 7.5f, 9.5f, 192f, 136f, 6.5f, 9f, 412f, 120f, 7f, 9f, 464f, 130f, 7f, 9.5f),
        listOf(head(140f, 115f, 150f, 185f, 155f, 220f, 2f, 5.4f), head(475f, 110f, 150f, 190f, 470f, 220f, -2f, 6.2f)),
    ),
    R.drawable.art_people to Part(
        eyes(171f, 144f, 7.5f, 9.5f, 220f, 130f, 7f, 9f, 430f, 109f, 7f, 8.5f, 486f, 118f, 7f, 9f, 642f, 150f, 5.5f, 7.5f, 684f, 144f, 6f, 8f),
        listOf(
            head(170f, 105f, 150f, 190f, 190f, 215f, 2f, 5.8f), head(460f, 100f, 130f, 185f, 450f, 205f, -1.7f, 6.6f), head(690f, 130f, 145f, 170f, 690f, 230f, 1.9f, 7f),
            Pin(57f, 215f, 85f, 100f, 60f, 275f, 10f, 5f, Way.Wave), Pin(330f, 185f, 78f, 100f, 345f, 245f, -9f, 6.5f, Way.Wave), Pin(828f, 230f, 85f, 100f, 812f, 285f, 10f, 5.8f, Way.Wave),
        ),
    ),
    R.drawable.art_help to Part(
        eyes(282f, 123f, 6f, 8.5f, 316f, 124f, 5f, 8f, 564f, 124f, 5f, 7f, 602f, 118f, 6f, 7.5f),
        listOf(
            head(260f, 95f, 150f, 180f, 265f, 205f, 2f, 5.2f), head(620f, 105f, 165f, 180f, 625f, 205f, -1.8f, 6.6f),
            Pin(400f, 230f, 95f, 90f, 345f, 300f, 6f, 3.4f),
        ),
    ),
    R.drawable.art_alerts to Part(
        eyes(248f, 174f, 6f, 8f, 287f, 181f, 5.5f, 7.5f, 732f, 171f, 6f, 7.5f, 770f, 178f, 5f, 7f),
        listOf(
            head(235f, 150f, 195f, 210f, 240f, 265f, 1.9f, 7f), head(725f, 130f, 170f, 210f, 715f, 250f, -1.9f, 6f),
            Pin(335f, 320f, 110f, 90f, 2f, -6f, every = 5.4f, way = Way.Pat), Pin(785f, 345f, 80f, 70f, -3f, 4f, every = 4.6f, way = Way.Pat),
        ),
    ),
    R.drawable.art_sign_in to Part(
        eyes(102f, 160f, 4f, 5.5f, 130f, 160f, 3.5f, 5.5f),
        listOf(head(97f, 150f, 80f, 95f, 97f, 212f, 2.8f, 5.6f), Pin(228f, 288f, 65f, 50f, 262f, 288f, 9f, 4.6f, Way.Pat)),
    ),
    R.drawable.art_mail to Part(
        eyes(259f, 152f, 8.5f, 11.5f, 318f, 155f, 8f, 10.5f),
        listOf(head(250f, 140f, 260f, 260f, 270f, 285f, 1.7f, 6.4f), Pin(570f, 300f, 170f, 150f, -9f, 5f, every = 4.2f)),
    ),
    R.drawable.art_create to Part(
        eyes(97f, 103f, 5f, 7f, 130f, 93f, 5f, 6.5f),
        listOf(head(85f, 85f, 115f, 135f, 105f, 160f, 2.4f, 5.6f), Pin(318f, 160f, 160f, 200f, 316f, 8f, 1.3f, 4.4f)),
    ),
    R.drawable.art_invite to Part(
        eyes(208f, 174f, 8.5f, 11.5f, 267f, 182f, 7.5f, 11f),
        listOf(head(205f, 145f, 235f, 260f, 195f, 285f, 1.8f, 6f), Pin(430f, 305f, 105f, 105f, 6f, -9f, every = 3.8f)),
    ),
    R.drawable.art_join to Part(
        eyes(264f, 174f, 7f, 10f, 316f, 173f, 6.5f, 10.5f, 559f, 168f, 6.5f, 10f, 610f, 171f, 7f, 10.5f),
        listOf(head(255f, 150f, 180f, 205f, 250f, 270f, 1.9f, 5.8f), head(620f, 140f, 185f, 215f, 615f, 270f, -1.9f, 6.7f)),
    ),
    R.drawable.art_together to Part(
        eyes(170f, 196f, 6f, 8f, 207f, 193f, 5.5f, 7.5f, 377f, 124f, 5.5f, 8f, 417f, 125f, 5.5f, 7.5f, 578f, 153f, 5f, 6.5f, 615f, 152f, 5.5f, 7f, 786f, 172f, 6f, 7.5f, 827f, 174f, 5.5f, 8f),
        listOf(
            head(160f, 175f, 130f, 150f, 160f, 268f, 2f, 5.2f), head(370f, 100f, 150f, 175f, 355f, 205f, -1.8f, 6.4f),
            head(610f, 140f, 145f, 160f, 610f, 230f, 1.9f, 6f), head(835f, 155f, 145f, 165f, 845f, 250f, -1.9f, 6.9f),
            Pin(495f, 325f, 130f, 95f, 6f, -5f, every = 4f), Pin(630f, 345f, 85f, 80f, 810f, 380f, 3f, 4f),
        ),
    ),
    // Asleep, both of them: they only breathe.
    R.drawable.art_quiet to Part(pins = listOf(
        Pin(190f, 235f, 180f, 150f, 0f, -4f, every = 4.8f), head(190f, 80f, 135f, 150f, 195f, 165f, 1.8f, 9.6f), Pin(165f, 530f, 125f, 75f, 0f, -4f, every = 3.6f),
    )),
    R.drawable.art_garden to Part(
        eyes(395f, 158f, 6.5f, 9f, 438f, 146f, 6.5f, 8.5f),
        listOf(
            head(450f, 130f, 175f, 180f, 480f, 225f, -1.9f, 6.4f), Pin(350f, 385f, 130f, 110f, 420f, 370f, 3.5f, 4.2f),
            Pin(235f, 175f, 80f, 130f, 235f, 60f, 3f, 3.8f), Pin(85f, 350f, 95f, 120f, 85f, 435f, 2.6f, 4.6f), Pin(178f, 365f, 60f, 100f, 178f, 435f, -3f, 3.9f),
        ),
    ),
    R.drawable.art_board to Part(pins = listOf(Pin(490f, 447f, 80f, 112f, 487f, 362f, 8f, 2.8f))),
    R.drawable.art_letter to Part(
        eyes(288f, 166f, 9f, 11.5f, 365f, 174f, 8.5f, 11.5f),
        listOf(head(270f, 155f, 280f, 270f, 290f, 305f, 1.7f, 6.2f), Pin(610f, 280f, 180f, 250f, 600f, 450f, 3f, 4.4f)),
    ),
    R.drawable.art_wait to Part(
        eyes(271f, 160f, 7.5f, 11f, 327f, 169f, 7.5f, 10.5f),
        listOf(head(265f, 135f, 215f, 240f, 245f, 275f, 1.5f, 6.4f), Pin(470f, 295f, 115f, 140f, 435f, 420f, 5f, 4f)),
    ),
    R.drawable.art_books to Part(
        eyes(230f, 146f, 6f, 8f, 271f, 153f, 5.5f, 7.5f),
        listOf(head(220f, 110f, 165f, 200f, 210f, 215f, 2f, 5.8f), Pin(280f, 395f, 95f, 75f, 0f, -7f, every = 4.6f, way = Way.Pat)),
    ),
    R.drawable.art_train to Part(eyes(273f, 201f, 5.5f, 8.5f, 312f, 202f, 5f, 8.5f), listOf(head(262f, 170f, 150f, 170f, 265f, 290f, 1.1f, 5.6f))) { t ->
        // Lights go by in the dark outside.
        clipPath(window) {
            for (i in 0..4) {
                val x = 700f - (t * (120f + 38 * i) + i * 170) % 460
                val y = 120f + i * 47 + 22 * sin(i * 2.4f)
                drawLine(Color(0xFFFFD98A), Offset(x, y - (600 - x) * .06f), Offset(x + 14 + 5 * i, y - (600 - x) * .06f - 1), 5f + i, StrokeCap.Round, alpha = .55f)
            }
        }
    },
    R.drawable.art_picnic to Part(
        eyes(340f, 95f, 5f, 7.5f, 378f, 102f, 4.5f, 6.5f, 543f, 117f, 5f, 7f, 579f, 112f, 5f, 7.5f),
        listOf(
            head(326.9f, 85.7f, 123.1f, 128f, 322f, 159.5f, 1.9f, 6.4f),
            head(582.9f, 80.7f, 113.2f, 123.1f, 607.5f, 174.3f, -2f, 5.4f),
            Pin(381.1f, 282.6f, 93.5f, 93.5f, 341.7f, 258f, 4f, 4.6f),
            Pin(115.2f, 371.2f, 49.2f, 68.9f, 120.1f, 415.5f, 4f, 3.6f),
            Pin(789.7f, 361.4f, 49.2f, 68.9f, 784.8f, 410.6f, -4f, 4.1f),
        ),
    ),
    R.drawable.art_lantern to Part(
        eyes(300f, 91f, 5f, 7f, 334f, 82f, 4.5f, 6.5f, 439f, 88f, 4.5f, 6f, 472f, 95f, 5f, 6.5f),
        listOf(
            head(289f, 73f, 105f, 115f, 304f, 156f, 1.8f, 6.2f),
            head(479f, 91f, 110f, 115f, 474f, 161f, -1.8f, 7f),
        ),
    ) { t -> flicker(t) },
    R.drawable.art_handbag to Part(
        eyes(320f, 137f, 7f, 8.5f, 371f, 125f, 7.5f, 9f),
        listOf(
            head(388.9f, 104.4f, 169.2f, 154.8f, 406.9f, 208.8f, 1.6f, 6.6f),
            Pin(327.6f, 421.3f, 72f, 50.4f, 0f, -5f, every = 5.4f, way = Way.Pat),
        ),
    ),
    R.drawable.art_comfort to Part(
        eyes(247f, 169f, 6.5f, 8.5f, 293f, 179f, 6f, 8.5f),
        listOf(
            head(236.2f, 126.7f, 134.1f, 163.9f, 228.8f, 245.9f, 1.5f, 6.8f),
            head(400.2f, 178.8f, 111.8f, 126.7f, 415.1f, 264.5f, -1.4f, 7.6f),
            Pin(523.1f, 286.9f, 63.3f, 55.9f, 0f, 6.7f, every = 4.2f, way = Way.Pat),
        ),
    ),
    R.drawable.art_show to Part(
        eyes(237f, 154f, 7.5f, 10.5f, 289f, 157f, 6.5f, 10f, 449f, 162f, 6.5f, 9.5f, 506f, 158f, 7f, 9.5f),
        listOf(
            head(227.8f, 122.4f, 155.1f, 171.4f, 199.2f, 244.9f, 1.8f, 5.6f),
            head(513.5f, 114.3f, 146.9f, 151f, 550.2f, 220.4f, -1.6f, 6.8f),
            Pin(342f, 326.5f, 89.8f, 81.6f, 4.9f, -4.1f, every = 3.8f),
        ),
    ),
    R.drawable.art_tea to Part(
        eyes(283f, 108f, 6.5f, 8f, 328f, 112f, 6f, 7.5f),
        listOf(
            head(271.6f, 92.4f, 139.1f, 135f, 271.6f, 182.4f, 1.8f, 6.6f),
            Pin(304.3f, 329.6f, 90f, 73.6f, 1.6f, -5.7f, every = 5f),
        ),
    ),
    R.drawable.art_diary to Part(
        eyes(254f, 202f, 7f, 8.5f, 299f, 213f, 6.5f, 8.5f),
        listOf(
            head(264f, 165f, 150f, 150f, 229f, 265f, 1.6f, 6f),
            Pin(244f, 460f, 85f, 65f, 6f, 1.5f, every = 1.5f),
            Pin(559f, 315f, 75f, 210f, 559f, 15f, 1.6f, 5.4f),
            Pin(379f, 275f, 60f, 180f, 384f, 35f, -1.4f, 4.7f),
        ),
    ),
    R.drawable.art_bus to Part(
        eyes(283f, 187f, 6f, 8.5f, 327f, 191f, 5.5f, 8f),
        listOf(
            head(280f, 152.8f, 137.3f, 155.6f, 280f, 271.8f, 2f, 4.6f),
            Pin(412.7f, 335.8f, 77.8f, 82.4f, 2.7f, -4.6f, every = 3.8f),
        ),
    ),
    R.drawable.art_book to Part(
        eyes(309f, 148f, 8f, 9.5f, 371f, 159f, 7f, 9.5f),
        listOf(
            head(317f, 132f, 165f, 180f, 287f, 267f, 1.7f, 6f),
            Pin(232f, 472f, 95f, 75f, 6f, 1.5f, every = 1.5f),
        ),
    ),
    R.drawable.art_clock to Part(
        eyes(322f, 184f, 4f, 6.5f, 358f, 182f, 4.5f, 6.5f),
        listOf(
            head(362f, 179f, 90f, 110f, 377f, 249f, 1.9f, 6.2f),
            Pin(148f, 424f, 50f, 160f, 154f, 264f, 4f, 2f, Way.Swing),
            Pin(222f, 324f, 70f, 50f, -5f, 0f, every = 5f, way = Way.Pat),
        ),
    ),
    R.drawable.art_lamp to Part(
        eyes(372f, 322f, 6.5f, 9.5f, 421f, 330f, 7f, 10f),
        listOf(
            head(433f, 295f, 140f, 145f, 428f, 420f, -1.8f, 5.8f),
            Pin(143f, 350f, 80f, 75f, -5f, 0f, every = 4.6f, way = Way.Pat),
        ),
    ),
    R.drawable.art_meadow to Part(fills = true, pins = listOf(
        Pin(1090f, 200f, 330f, 170f, 16f, 0f, every = 17f), Pin(1085f, 545f, 170f, 150f, 1085f, 660f, 4f, 4.2f), Pin(1096f, 385f, 42f, 110f, 1096f, 450f, 2.5f, 5f),
        Pin(430f, 560f, 330f, 70f, 7f, 0f, every = 5f),
    )),
    R.drawable.art_lake to Part(fills = true, pins = listOf(
        Pin(900f, 70f, 210f, 200f, 14f, 8f, every = 9f), Pin(880f, 215f, 300f, 130f, -16f, 7f, every = 11f), Pin(1130f, 420f, 75f, 170f, 1130f, 560f, 1.6f, 6f),
    )),
)

/** The glass of the train's window, right of his hand. */
private val window = Path().apply {
    moveTo(350f, 60f); lineTo(585f, 25f); lineTo(596f, 40f); lineTo(596f, 385f); lineTo(350f, 345f); close()
}

/** The flame in the lantern is never quite still, and nor is its light. */
private fun DrawScope.flicker(t: Float) {
    val much = .30f + .07f * sin(t * 7.3f) * sin(t * 2.9f) + .05f * sin(t * 13f)
    val at = Offset(575f, 411f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD36B), Color(0x00FFD36B)), at, 150f), 150f, at, alpha = if (t == 0f) .30f else much)
}
