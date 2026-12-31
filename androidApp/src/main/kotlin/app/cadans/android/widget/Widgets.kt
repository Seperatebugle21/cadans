package app.cadans.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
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
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cadans.android.MainActivity
import app.cadans.android.R
import app.cadans.android.cadans
import app.cadans.android.platform.News
import app.cadans.app.AppCore
import app.cadans.app.GlanceKind
import app.cadans.app.glance
import app.cadans.model.Nutrient
import app.cadans.text.T
import androidx.glance.appwidget.action.actionStartActivity as startActivity

/** Widgets. They read the same local data as the app and refresh after every change. */
object Widgets {
    suspend fun refresh(context: Context) {
        FoodWidget().updateAll(context)
        TrainingWidget().updateAll(context)
        TodayWidget().updateAll(context)
        ScanWidget().updateAll(context)
    }
}

class FoodWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FoodWidget()
}

class TrainingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrainingWidget()
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class ScanWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScanWidget()
}

private fun both(day: Long, night: Long) = ColorProvider(day = Color(day), night = Color(night))

/** The same colours as the part of the app that a widget opens. */
private class Field(val back: ColorProvider, val ink: ColorProvider, val quiet: ColorProvider, val track: ColorProvider, val mark: ColorProvider) {
    val title = TextStyle(quiet, 13.sp, FontWeight.Bold)
    val body = TextStyle(quiet, 14.sp, FontWeight.Medium)
}

private val food = Field(both(0xFFFFC62E, 0xFF241800), both(0xFF2B1D00, 0xFFFFE9B0), both(0xFF5F460A, 0xFFAE9B6F), both(0xFFFFEBB0, 0xFF3A2D12), both(0xFF2B1D00, 0xFFFFC62E))
private val coach = Field(both(0xFF1C0803, 0xFF000000), both(0xFFFFEDE6, 0xFFFFEDE6), both(0xFFB09A92, 0xFF9E8F89), both(0xFF40302B, 0xFF2E2320), both(0xFFFF7452, 0xFFFF7452))
private val training = Field(both(0xFFFF6540, 0xFF260B04), both(0xFF210600, 0xFFFFD9CC), both(0xFF42140A, 0xFFAE8D82), both(0xFFED5D3B, 0xFF3C2018), both(0xFF210600, 0xFFFF7452))

@Composable
private fun Frame(field: Field, opens: Action = actionStartActivity<MainActivity>(), sides: Dp = 16.dp, ends: Dp = 16.dp, content: @Composable () -> Unit) = GlanceTheme {
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(field.back).cornerRadius(28.dp).padding(sides, ends).clickable(opens),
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
    internal fun Content(core: AppCore) = Frame(food) {
        val t = core.texts()
        if (core.profiles.profile() == null) return@Frame Text(t[T.WidgetEmpty], style = food.body)
        val eaten = core.nutrition.summary(core.store.now.today())
        val target = core.profiles.target()
        val energy = eaten.totals[Nutrient.Energy]?.amount ?: 0.0
        val protein = eaten.totals[Nutrient.Protein]?.amount ?: 0.0
        Text(t[T.WidgetFoodTitle], style = food.title)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(t.number(energy), style = TextStyle(food.ink, 30.sp, FontWeight.Bold))
            Text(target.energyKcal?.let { " / ${t.number(it.toDouble())} kcal" } ?: " kcal", GlanceModifier.padding(bottom = 4.dp), food.body)
        }
        target.energyKcal?.let { goal ->
            LinearProgressIndicator((energy / goal).coerceIn(0.0, 1.0).toFloat(), GlanceModifier.fillMaxWidth().height(10.dp).cornerRadius(5.dp), food.mark, food.track)
            Spacer(GlanceModifier.height(6.dp))
        }
        Text("${t.of(Nutrient.Protein)} ${t.number(protein)}${target.proteinG?.let { " / $it" } ?: ""} g", style = food.body)
    }
}

class TrainingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 50.dp), DpSize(180.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val core = context.cadans.core.await()
        provideContent { Content(core) }
    }

    @Composable
    internal fun Content(core: AppCore) = Frame(training) {
        val t = core.texts()
        if (core.profiles.profile() == null) return@Frame Text(t[T.WidgetEmpty], style = training.body)
        val active = core.training.activeWorkout()
        Text(t[if (active != null) T.ResumeWorkout else T.WidgetTrainingTitle], style = training.title)
        Text(active?.name ?: core.training.nextRoutine()?.name ?: t[T.NoRoutinesTitle], style = TextStyle(training.ink, 20.sp, FontWeight.Bold), maxLines = 1)
        Spacer(GlanceModifier.height(10.dp))
        val week = core.weekRhythm()
        val top = week.maxOf { it.value }.coerceAtLeast(45.0)
        Row(verticalAlignment = Alignment.Bottom) {
            week.forEach { day ->
                val height = if (day.value > 0) (12 + 22 * day.value / top).dp else 10.dp
                Box(GlanceModifier.width(10.dp).height(height).cornerRadius(5.dp).background(if (day.value > 0) training.mark else training.track)) { }
                Spacer(GlanceModifier.width(6.dp))
            }
        }
    }
}

/** What there is to do today: the training, the challenges that are still open, or that it is a day of rest. Some phones also have room for it on the lock screen. */
class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 50.dp), DpSize(110.dp, 110.dp), DpSize(110.dp, 160.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val core = context.cadans.core.await()
        provideContent { Content(core) }
    }

    @Composable
    internal fun Content(core: AppCore) = Frame(training, ends = 8.dp) {
        val t = core.texts()
        val today = core.glance(core.store.now.today())
        Text(today.title, style = TextStyle(training.ink, 18.sp, FontWeight.Bold), maxLines = 1)
        if (core.profiles.profile() == null) return@Frame Text(t[T.WidgetEmpty], style = training.body, maxLines = 2)
        val room = LocalSize.current.height
        val next = today.next
        // What does not fit is counted, so that nobody thinks that this was all.
        val most = if (room >= 160.dp) 4 else if (room >= 110.dp) 2 else 1
        today.lines.take(most).forEachIndexed { index, line ->
            val more = today.lines.size - most
            Row(GlanceModifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(icon(line.kind)), null, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(training.mark))
                Spacer(GlanceModifier.width(8.dp))
                Text(line.text, GlanceModifier.defaultWeight(), TextStyle(training.ink, 15.sp, FontWeight.Medium), maxLines = 1)
                if (index == most - 1 && more > 0) Text("+$more", GlanceModifier.padding(start = 6.dp), TextStyle(training.ink, 15.sp, FontWeight.Bold), maxLines = 1)
            }
        }
        if (next != null && room >= 110.dp) Text(next, GlanceModifier.padding(top = 6.dp), training.body, maxLines = 2)
    }

    private fun icon(kind: GlanceKind) = when (kind) {
        GlanceKind.Training -> R.drawable.ic_exercise
        GlanceKind.Challenge -> R.drawable.ic_trophy
        GlanceKind.Done -> R.drawable.ic_check
        GlanceKind.Rest -> R.drawable.ic_bedtime
        GlanceKind.Free -> R.drawable.ic_today
    }
}

/** Opens the scanner of Coach. It shows no data, so there is nothing to wait for. */
class ScanWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, DpSize(140.dp, 50.dp), DpSize(110.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val core = context.cadans.core.await()
        provideContent { Content(core) }
    }

    @Composable
    internal fun Content(core: AppCore) = Frame(coach, startActivity(News.open(LocalContext.current, News.Goal.Scan)), ends = 4.dp) {
        val name = core.texts()[T.ScanProduct]
        val size = LocalSize.current
        val icon = @Composable { side: Dp -> Image(ImageProvider(R.drawable.ic_barcode_scanner), name, GlanceModifier.size(side), colorFilter = ColorFilter.tint(coach.mark)) }
        val words = @Composable { Text(name, style = TextStyle(coach.ink, 16.sp, FontWeight.Bold), maxLines = 2) }
        when {
            size.height >= 110.dp -> {
                icon(40.dp)
                Spacer(GlanceModifier.height(10.dp))
                words()
            }
            size.width >= 140.dp -> Row(verticalAlignment = Alignment.CenterVertically) {
                icon(28.dp)
                Spacer(GlanceModifier.width(12.dp))
                words()
            }
            else -> Box(GlanceModifier.fillMaxSize(), Alignment.Center) { icon(28.dp) }
        }
    }

    private companion object {
        val SMALL = DpSize(50.dp, 50.dp)
    }
}
