package app.safetykeyboard.ui.screens

import android.content.Context
import android.util.SizeF
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.safetykeyboard.connect.ButtonsWidget
import app.safetykeyboard.connect.HomeWidget
import app.safetykeyboard.connect.SafetyWidget
import app.safetykeyboard.connect.Tip
import app.safetykeyboard.connect.TipWidget
import app.safetykeyboard.connect.WeekWidget
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.ui.components.DetailPage
import app.safetykeyboard.ui.components.LinkRow
import app.safetykeyboard.ui.components.RowCard
import app.safetykeyboard.ui.theme.SafetyShape
import java.time.LocalDate

/** The widgets with an example in each, drawn by the same code as the ones on the home screen. */
private enum class Example(val title: String, val help: String, val widget: Class<out SafetyWidget>, val views: (Context, SizeF) -> RemoteViews) {
    Protection("Protection", "See that it’s on", HomeWidget::class.java, { c, s -> HomeWidget.views(c, s, app.safetykeyboard.ui.screens.Protection.On, WEEK.sum()) }),
    Garden("Your garden", "A flower for each day", WeekWidget::class.java, { c, s ->
        WeekWidget.views(c, s, WEEK.mapIndexed { i, n -> StatsStore.Day(LocalDate.now().minusDays(WEEK.lastIndex - i.toLong()), n) })
    }),
    Buttons("Quick buttons", "Check, ask or get help", ButtonsWidget::class.java, { c, s -> ButtonsWidget.views(c, s) }),
    Tips("Good to know", "A new tip every day", TipWidget::class.java, { c, s -> TipWidget.views(c, s, Tip.Parcel) }),
}

private val WEEK = listOf(12, 21, 9, 26, 17, 30, 14)

@Composable
fun WidgetsScreen(onBack: () -> Unit, onAdd: (Class<out SafetyWidget>) -> Unit) =
    DetailPage("Widgets", onBack, "Put a little of Keynilo on your home screen. Hold a widget there to make it larger or smaller.") {
        Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(28.dp)) {
            for (example in Example.entries) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Preview(example)
                RowCard(rows = listOf({ LinkRow(example.title, example.help, trailing = "Add") { onAdd(example.widget) } }))
            }
        }
    }

/** Only to look at: the row under it says what it is, and adds it. */
@Composable
private fun Preview(example: Example) = BoxWithConstraints(
    Modifier.fillMaxWidth().clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial) }
    },
) {
    val size = SizeF(maxWidth.value, 158f)
    val context = LocalContext.current
    key(size, LocalConfiguration.current) {
        AndroidView({ example.views(context, size).apply(context, FrameLayout(context)) }, Modifier.fillMaxWidth().height(size.height.dp).clip(SafetyShape.Hero))
    }
    Box(Modifier.matchParentSize().pointerInput(Unit) {})   // so that a touch does not reach the buttons in the picture
}
