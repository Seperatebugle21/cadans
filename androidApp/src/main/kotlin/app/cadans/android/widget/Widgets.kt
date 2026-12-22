package app.cadans.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cadans.android.MainActivity
import app.cadans.android.cadans
import app.cadans.app.AppCore
import app.cadans.model.Nutrient
import app.cadans.text.T

/** Home screen widgets. They read the same local data as the app and refresh after every change. */
object Widgets {
    suspend fun refresh(context: Context) {
        FoodWidget().updateAll(context)
        TrainingWidget().updateAll(context)
    }
}

class FoodWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FoodWidget()
}

class TrainingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrainingWidget()
}

private val ink = ColorProvider(day = Color(0xFF0E1719), night = Color(0xFFEDF2F1))
private val quiet = ColorProvider(day = Color(0xFF4A585C), night = Color(0xFFA9B8BC))
private val paper = ColorProvider(day = Color.White, night = Color(0xFF152024))
private val track = ColorProvider(day = Color(0xFFDFE5E5), night = Color(0xFF2A3639))
private val fuel = ColorProvider(day = Color(0xFFA87900), night = Color(0xFFC79400))
private val train = ColorProvider(day = Color(0xFFA8321A), night = Color(0xFFE0533A))

private val title = TextStyle(quiet, 13.sp, FontWeight.Medium)
private val body = TextStyle(quiet, 14.sp)

@Composable
private fun Frame(content: @Composable () -> Unit) = GlanceTheme {
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(paper).cornerRadius(20.dp).padding(16.dp).clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

class FoodWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val core = context.cadans.core.await()
        provideContent { Content(core) }
    }

    @Composable
    internal fun Content(core: AppCore) = Frame {
        val t = core.texts()
        if (core.profiles.profile() == null) return@Frame Text(t[T.WidgetEmpty], style = body)
        val food = core.nutrition.summary(core.store.now.today())
        val target = core.profiles.target()
        val energy = food.totals[Nutrient.Energy]?.amount ?: 0.0
        val protein = food.totals[Nutrient.Protein]?.amount ?: 0.0
        Text(t[T.WidgetFoodTitle], style = title)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(t.number(energy), style = TextStyle(ink, 28.sp, FontWeight.Bold))
            Text(target.energyKcal?.let { " / ${t.number(it.toDouble())} kcal" } ?: " kcal", GlanceModifier.padding(bottom = 4.dp), body)
        }
        target.energyKcal?.let { goal ->
            LinearProgressIndicator((energy / goal).coerceIn(0.0, 1.0).toFloat(), GlanceModifier.fillMaxWidth().height(6.dp).padding(vertical = 0.dp), fuel, track)
            Spacer(GlanceModifier.height(6.dp))
        }
        Text("${t.of(Nutrient.Protein)} ${t.number(protein)}${target.proteinG?.let { " / $it" } ?: ""} g", style = body)
    }
}

class TrainingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 50.dp), DpSize(180.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val core = context.cadans.core.await()
        provideContent { Content(core) }
    }

    @Composable
    internal fun Content(core: AppCore) = Frame {
        val t = core.texts()
        if (core.profiles.profile() == null) return@Frame Text(t[T.WidgetEmpty], style = body)
        val active = core.training.activeWorkout()
        Text(t[if (active != null) T.ResumeWorkout else T.WidgetTrainingTitle], style = title)
        Text(active?.name ?: core.training.nextRoutine()?.name ?: t[T.NoRoutinesTitle], style = TextStyle(ink, 18.sp, FontWeight.Bold), maxLines = 1)
        Spacer(GlanceModifier.height(10.dp))
        val week = core.weekRhythm()
        val top = week.maxOf { it.value }.coerceAtLeast(45.0)
        Row(verticalAlignment = Alignment.Bottom) {
            week.forEach { day ->
                val height = if (day.value > 0) (6 + 22 * day.value / top).dp else 3.dp
                Box(GlanceModifier.width(8.dp).height(height).cornerRadius(2.dp).background(if (day.value > 0) train else track)) { }
                Spacer(GlanceModifier.width(8.dp))
            }
        }
    }
}
