package app.cadans.android

import android.app.NotificationManager
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.widget.FrameLayout
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import app.cadans.android.platform.News
import app.cadans.android.platform.Reminders
import app.cadans.android.ui.Route
import app.cadans.android.widget.ScanWidget
import app.cadans.app.CoachStep
import app.cadans.app.DayCall
import app.cadans.app.PlanState
import app.cadans.app.Reminder
import app.cadans.coach.Diet
import app.cadans.coach.Topic
import app.cadans.model.CoachPermission
import app.cadans.model.Equipment
import app.cadans.model.Repeat
import app.cadans.model.Schedule
import app.cadans.product.Allergen
import app.cadans.product.Extra
import app.cadans.product.ProductAsk
import app.cadans.text.T
import app.cadans.text.effort
import app.cadans.text.of
import app.cadans.training.MuscleFocus
import app.cadans.training.PlanIntensity
import app.cadans.training.PlanWish
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Routines on days, going below the advice for calories, and the coach page. */
class PlanAndCoachTest : AppTest() {
    /** A routine that nobody did yet, on one day of the week. */
    private fun Harness.plan(name: String, exercise: String, weekday: Int) = with(core.training) {
        newRoutine(name).copy(exercises = listOf(planned(exercise(exercise)!!)), schedule = Schedule(now.today().minus(9, DateTimeUnit.DAY), setOf(weekday))).also(::saveRoutine)
    }

    @Test
    @Config(sdk = [32])
    fun aRoutineGetsDays() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.nextRoutine()!!
        app.show(Route.RoutineEditor(routine.id))
        tap(t.of(Repeat.Weekdays))
        // It is Wednesday, and that day is chosen to begin with.
        ui.onNodeWithContentDescription("woensdag").assertIsOn()
        ui.onNodeWithContentDescription("vrijdag").assertIsOff().performClick()
        shoot("routine-days")
        ui.onNode(hasText(t[T.RemindOpen]) and isToggleable()).assertIsOn()
        tap(t[T.Save])
        assertEquals(setOf(3, 5), app.core.training.routine(routine.id)!!.schedule!!.weekdays)
        assertEquals(19 * 60, app.core.reminders.time(Reminder.Training), "an hour after the usual start")
    }

    @Test
    fun aPlannedTrainingCanBeSkipped() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        app.core.training.saveRoutine(routine.copy(schedule = Schedule(app.now.today().minus(9, DateTimeUnit.DAY), setOf(1, 3, 6))))
        app.show(Route.Training)
        ui.onNodeWithContentDescription("woensdag: ${routine.name}, nog te doen").assertExists()
        shoot("training-plan")
        tap(t[T.Do_Skip])
        see(t[T.Do_Unskip])
        ui.onNodeWithContentDescription("woensdag: ${routine.name}, overgeslagen").assertExists()
        assertEquals(PlanState.Skipped, app.core.training.planToday().state)
        shoot("training-skipped")
        tap(t[T.Do_Unskip])
        assertEquals(PlanState.Open, app.core.training.planToday().state)
    }

    @Test
    fun aMissedTrainingGoesToAnotherDay() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val today = app.now.today()
        // Wednesday: Tuesday went by, and Friday is taken.
        val first = app.plan("Benen", "barbell-squat", 2)
        app.plan("Borst", "barbell-bench-press-medium-grip", 5)
        val late = assertNotNull(app.core.training.catchUp())
        assertEquals(today.minus(1, DateTimeUnit.DAY), late.missed.day)
        app.show()
        ui.onNodeWithText(t.missed(late)).assertIsDisplayed()
        shoot("today-missed")
        tap(t.missed(late))
        see(t[T.CatchUpTitle])
        shoot("day-missed")
        // The proposal is chosen, and another day can be too.
        ui.onNodeWithText(t.choice(late.day!!)).assertIsSelected()
        val other = late.days.last { it != late.day }
        tap(t.choice(other))
        shoot("day-missed-other")
        tap(t.with(T.CatchUpDo, t.soon(other)))
        // The page goes along to the new day.
        see(t.about(app.core.dayPlan(other).trainings.single()))
        shoot("day-moved")
        assertEquals(other, app.core.training.planned(today, today.plus(4, DateTimeUnit.DAY)).first { it.routine.id == first.id }.day)
        assertNull(app.core.training.catchUp())
        tapIcon(t[T.Back])
        ui.onNodeWithText(t.missed(late)).assertDoesNotExist()
        tapIcon(t[T.TabTraining])
        see(t[T.CatchUpMoved])
        shoot("training-moved")
        tap(t[T.CatchUpBack])
        assertEquals(late.missed.day, app.core.training.catchUp()?.missed?.day)
        shoot("training-missed")
    }

    @Test
    fun aMissedTrainingCanBeLetGo() {
        val app = Harness("en").apply { fill() }
        val t = app.core.texts()
        val today = app.now.today()
        app.plan("Legs", "barbell-squat", 1)
        app.show(Route.Day(today.minus(2, DateTimeUnit.DAY).toString()))
        tap(t[T.CatchUpDrop])
        assertNull(app.core.training.catchUp())
        tap(t[T.Undo])
        assertNotNull(app.core.training.catchUp())
        see(t[T.CatchUpTitle])
    }

    @Test
    fun everySoManyDaysStartsWhenChosen() {
        val app = Harness("en").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        app.show(Route.RoutineEditor(routine.id))
        tap(t.of(Repeat.Every))
        tapIcon("${t[T.RepeatDays]} +1")
        ui.onNode(hasText(t[T.RemindOpen]) and isToggleable()).assertIsOn().performClick()
        tap(t[T.Save])
        assertEquals(Schedule(app.now.today(), everyDays = 3), app.core.training.routine(routine.id)!!.schedule)
        assertNull(app.core.reminders.time(Reminder.Training), "switched off is off")
    }

    @Test
    fun todaySaysWhenItIsARestDay() {
        val app = Harness("en").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        app.core.training.saveRoutine(routine.copy(schedule = Schedule(app.now.today(), setOf(5))))
        app.show()
        ui.onNodeWithText(t[T.Day_Rest]).assertIsDisplayed()
        ui.onNodeWithText("Next up: ${routine.name}, Friday.").assertIsDisplayed()
        shoot("today-rest")
    }

    @Test
    fun theReminderNamesWhatIsStillOpen() {
        val app = Harness("nl").apply { fill() }
        val routine = app.core.training.routines().first()
        app.core.training.saveRoutine(routine.copy(schedule = Schedule(app.now.today(), setOf(3))))
        app.core.reminders.set(Reminder.Training, 19 * 60)
        val manager = shadowOf(app.context.getSystemService<NotificationManager>())
        app.core.training.skip(routine.id, app.now.today())
        Reminders.show(app.context, app.core, Reminder.Training)
        assertTrue(manager.allNotifications.isEmpty(), "skipped is settled")
        app.core.training.unskip(routine.id, app.now.today())
        Reminders.show(app.context, app.core, Reminder.Training)
        assertEquals("${routine.name} staat vandaag op je schema en is nog niet gedaan.", manager.allNotifications.single().extras.getCharSequence("android.text").toString())
    }

    @Test
    fun aLowCalorieGoalTakesAnExtraStep() {
        val app = Harness("nl").apply { fill() }.show(Route.Targets)
        val t = app.core.texts()
        val before = app.core.profiles.target().energyKcal
        val lowest = app.core.profiles.lowestAdvised()!!
        val low = lowest - 150
        reach(hasText("kcal") and hasSetTextAction())
        type("kcal", "$low")
        reach(hasText(t[T.Save]))
        tap(t[T.Save])
        assertEquals(before, app.core.profiles.target().energyKcal)
        reach(hasText(t[T.Insist]))
        tap(t[T.Insist])
        reach(hasText(t[T.InsistTitle]))
        ui.onNodeWithText(t[T.Say_LowGoal]).assertExists()
        assertEquals(before, app.core.profiles.target().energyKcal, "reading the reasons changes nothing")
        val confirm = t.with(T.InsistConfirm, t.kcal(low.toDouble()))
        reach(hasText(confirm))
        shoot("targets-insist")
        tap(confirm)
        assertEquals(low, app.core.profiles.target().energyKcal)
        reach(hasText(t[T.BelowAdvice]))
        shoot("targets-below")

        // Far too low stays closed, whatever somebody taps.
        reach(hasText("kcal") and hasSetTextAction())
        type("kcal", "700")
        reach(hasText(t[T.Save]))
        tap(t[T.Save])
        ui.onNodeWithText(t[T.Problem_FarTooLow]).assertExists()
        ui.onNodeWithText(t[T.Insist]).assertDoesNotExist()
        assertEquals(low, app.core.profiles.target().energyKcal)
    }

    @Test
    fun theCoachAnswersAndHelps() {
        val app = Harness("nl").apply { fill() }.show()
        val t = app.core.texts()
        tapIcon(t[T.TabCoach])
        ui.waitForIdle()
        ui.onNodeWithContentDescription(t[T.TabCoach]).assertIsSelected()
        ui.onNodeWithText(app.core.talk.day()!!.title).assertIsDisplayed()
        shoot("coach-nl")

        reach(hasSetTextAction())
        ui.onNodeWithContentDescription(t[T.AskSend]).assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("Wat kan ik nog eten met wat ik over heb?")
        ui.onNode(hasSetTextAction()).performImeAction()
        val answer = app.core.talk.answers.single()
        assertEquals(Topic.Eat, answer.topic)
        see(answer.question)
        val idea = answer.ideas.first()
        val add = "${t[T.Do_LogIdea]}: ${idea.name}"
        reach(hasContentDescription(add))
        shoot("coach-answer")
        val before = app.core.nutrition.logs(app.now.today()).size
        tapIcon(add)
        assertEquals(before + idea.items.size, app.core.nutrition.logs(app.now.today()).size)
        ui.onNodeWithContentDescription("${t[T.Do_Logged]}: ${idea.name}").assertIsNotEnabled()

        // A question that follows from the answer, and one that nobody can answer.
        reach(hasText(t.of(answer.next.first())))
        tap(t.of(answer.next.first()))
        assertEquals(listOf(answer.next.first(), Topic.Eat), app.core.talk.answers.map { it.topic })
        reach(hasSetTextAction())
        ui.onNode(hasSetTextAction()).performTextInput("wie wint het WK")
        tapIcon(t[T.AskSend])
        see(t[T.Say_Unknown])
        reach(hasText(t[T.AskClear]))
        tap(t[T.AskClear])
        assertTrue(app.core.talk.answers.isEmpty())
    }

    @Test
    fun aQuestionFromOutsideTheAppOpensCoachWithTheAnswer() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        News.take(News.ask(app.context, Topic.Today))
        app.show()
        ui.waitUntil(5_000) { app.core.talk.answers.isNotEmpty() }
        assertEquals(Topic.Today, app.core.talk.answers.single().topic)
        reach(hasText(t.of(Topic.Today)))
        shoot("coach-asked")
        assertNull(News.question.value, "It is answered once")

        // Holding the icon of the app shows the questions in the language of the app.
        val shortcuts = ShortcutManagerCompat.getDynamicShortcuts(app.context)
        assertEquals(listOf(Topic.Today, Topic.TrainNow, Topic.WhatTrain, Topic.Eat).map { t.of(it) }.toSet(), shortcuts.map { "${it.shortLabel}" }.toSet())

        // "Search for … in Cadans", said to the assistant of the phone.
        News.take(Intent("com.google.android.gms.actions.SEARCH_ACTION").putExtra(SearchManager.QUERY, "moet ik vandaag trainen"))
        ui.waitUntil(5_000) { app.core.talk.answers.size == 2 }
        assertEquals(Topic.TrainNow, app.core.talk.answers.first().topic)
        News.take(Intent("com.google.android.gms.actions.SEARCH_ACTION"))
        // Also so that the next test does not open here.
        ui.waitUntil(5_000) { News.asked.value == null }
        ui.waitForIdle()
        assertEquals(2, app.core.talk.answers.size, "Without words there is nothing to answer")
    }

    @Test
    fun theCoachMakesAMenuForTheWeek() {
        val app = Harness("nl").apply { fill() }.show(Route.Coach)
        val t = app.core.texts()
        val question = t.of(Topic.Menu)
        reach(hasText(question))
        tap(question)
        val menu = app.core.talk.answers.single().menu!!
        val first = menu.days.first().meals.first { !it.fixed }
        val other = "${t[T.Menu_Swap]}: ${first.idea.name}"
        reach(hasContentDescription(other))
        shoot("coach-menu")
        tapIcon(other)
        val changed = app.core.talk.answers.single().menu!!
        assertTrue(changed.days.first().meals.none { it.key == first.key })
        reach(hasText(t[T.Menu_Plan]))
        tap(t[T.Menu_Plan])
        see(t[T.Menu_Added])
        assertTrue(changed.days.all { app.core.nutrition.planned(it.day).isNotEmpty() })
        reach(hasText(t[T.Menu_Undo]))
        tap(t[T.Menu_Undo])
        assertTrue(app.core.nutrition.shoppingList().isEmpty())
        reach(hasText(t[T.Menu_Plan]))
        tap(t[T.Menu_Plan])
        reach(hasText(t[T.ShoppingList]))
        tap(t[T.ShoppingList])
        see(app.core.nutrition.shoppingList().first().food.name)
        shoot("menu-shopping")
    }

    @Test
    fun theCoachPageFollowsThePlan() {
        val app = Harness("en").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        app.core.training.saveRoutine(routine.copy(schedule = Schedule(app.now.today().minus(7, DateTimeUnit.DAY), setOf(3))))
        app.show(Route.Coach)
        assertTrue(app.core.talk.day()!!.call in setOf(DayCall.Go, DayCall.Lighter))
        tap(t[T.Do_Skip])
        see(t[T.Day_Skipped])
        tap(t[T.Do_Unskip])
        tap(t[T.Do_Start])
        assertEquals(routine.id, assertNotNull(app.core.training.activeWorkout()).routineId)
    }

    @Test
    fun withoutPermissionTheCoachOnlyAnswersInGeneral() {
        val app = Harness("en").apply { fill() }
        CoachPermission.entries.forEach { app.core.profiles.setPermission(it, false) }
        val t = app.core.texts()
        app.show(Route.Coach)
        ui.onNodeWithText(t[T.CoachOffTitle]).assertIsDisplayed()
        ui.onNodeWithText(t[T.AnalysisTitle]).assertDoesNotExist()
        reach(hasSetTextAction())
        ui.onNode(hasSetTextAction()).performTextInput("why is my recovery low")
        tapIcon(t[T.AskSend])
        val answer = app.core.talk.answers.single()
        assertEquals(CoachStep.Permissions, answer.step)
        assertFalse(answer.lines.any { "/ 100" in it })
        see(t.of(CoachStep.Permissions))
    }

    @Test
    fun aScannedProductShowsEverythingAndAnswers() {
        val app = Harness("nl").apply { fill(); scanned() }.show(Route.Coach)
        val t = app.core.texts()
        reach(hasText(t[T.ScanProduct]))
        tap(t[T.ScanProduct])
        ui.onNode(hasText(t[T.TypeBarcode]) and hasSetTextAction()).performTextInput("3017620422003")
        tap(t[T.Search])
        ui.onNodeWithText(t[T.Judged_Sometimes]).assertExists()
        shoot("product")

        reach(hasText(t.of(ProductAsk.Tomorrow)))
        tap(t.of(ProductAsk.Tomorrow))
        val answer = app.core.talk.answers.single()
        assertEquals(app.now.today().plus(1, DateTimeUnit.DAY), answer.day)
        val plan = "${t[T.ProductTomorrow]}: ${answer.ideas.single().name}"
        reach(hasContentDescription(plan))
        shoot("product-tomorrow")
        val before = app.core.nutrition.planned(answer.day!!).size
        tapIcon(plan)
        assertEquals(before + 1, app.core.nutrition.planned(answer.day!!).size, "planned for tomorrow and not eaten today")

        reach(hasSetTextAction())
        ui.onNode(hasSetTextAction()).performTextInput("zit er palmolie in?")
        ui.onNode(hasSetTextAction()).performImeAction()
        see("Ja, het bevat palmolie.")
        for ((name, words) in listOf("product-values" to t.of(Extra.AddedSugar), "product-ingredients" to t[T.ProductAllergens], "product-scores" to t.nova(4), "product-more" to "3017620422003")) {
            reach(hasText(words))
            shoot(name)
        }
        reach(hasText(t[T.AvoidTitle]))
        tap(t[T.AvoidTitle])
        reach(hasText(t.of(Allergen.Nuts)) and isToggleable())
        ui.onNode(hasText(t.of(Allergen.Nuts)) and isToggleable()).assertIsOff().performClick().assertIsOn()
        assertEquals(setOf(Allergen.Nuts), app.core.products.wishes().avoids)
        shoot("avoid")
        tapIcon(t[T.Back])
        reach(hasText("noten", substring = true))
        assertTrue(app.core.talk.product.card(app.core.products.last()!!).warning)
    }

    @Test
    fun theWidgetOpensTheScannerOfCoach() {
        val app = Harness("nl").apply { fill(); scanned() }.show(Route.Food())
        val t = app.core.texts()
        News.take(News.open(app.context, News.Goal.Scan))
        ui.waitForIdle()
        assertNull(News.asked.value, "Once is enough")
        shoot("widget-scanner")
        ui.onNode(hasText(t[T.TypeBarcode]) and hasSetTextAction()).performTextInput("3017620422003")
        tap(t[T.Search])
        ui.onNodeWithText(t[T.Judged_Sometimes]).assertExists()
        tapIcon(t[T.Back])
        reach(hasText(t[T.ScanProduct]))
    }

    @Test
    fun theWidgetLooksRightInEverySize() {
        val app = Harness("nl").apply { fill() }
        val widget = object : GlanceAppWidget() {
            override val sizeMode = ScanWidget().sizeMode
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { ScanWidget().Content(app.core) }
        }
        for ((name, size) in listOf("small" to DpSize(60.dp, 60.dp), "wide" to DpSize(160.dp, 60.dp), "large" to DpSize(160.dp, 160.dp))) {
            val views = runBlocking { widget.compose(app.context, size = size) }
            ui.runOnUiThread {
                val room = FrameLayout(ui.activity)
                val d = ui.activity.resources.displayMetrics.density
                room.addView(views.apply(ui.activity, room), FrameLayout.LayoutParams((size.width.value * d).toInt(), (size.height.value * d).toInt()))
                ui.activity.setContentView(room)
            }
            shoot("widget-$name")
        }
    }

    @Test
    fun theWarningAndTheLastProductAreEasyToFind() {
        val app = Harness("nl", theme = "dark").apply { fill(); scanned() }
        app.core.products.saveWishes(setOf(Allergen.Nuts), Diet.Vegan)
        val t = app.core.texts()
        app.show(Route.Coach)
        reach(hasText(t[T.LastProduct]))
        shoot("coach-scan")
        tap("Nutella")
        see(app.core.talk.product.card(app.core.products.last()!!).lines.first())
        shoot("product-warning")
    }

    @Test
    fun nothingIsLookedUpBeforeSomebodyChoseThat() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        app.show(Route.Product("9876543210982"))
        see(t[T.ProductUnknown])
        reach(hasText(t[T.ProductOnlineYes]))
        shoot("product-ask")
        assertFalse(app.core.products.online)
        assertTrue(app.core.products.unasked)
        reach(hasText(t[T.CreateFood]))
        tap(t[T.CreateFood])
        see("9876543210982")
    }

    @Test
    fun aPlanFollowsWhatSomebodyAsksFor() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val before = app.core.training.routines().map { it.name }
        app.show(Route.Plan)
        see(t[T.PlanWholeBody])
        shoot("plan-ask")
        tap(t.of(MuscleFocus.Chest))
        tap(t.of(MuscleFocus.Triceps))
        tap(t.of(PlanIntensity.Hard))
        see(t.effort(PlanIntensity.Hard))
        shoot("plan-ask-chosen")
        val fewer = "${t[T.DaysPerWeek]} −1"
        reach(hasContentDescription(fewer))
        repeat(app.core.training.planWish()!!.days - 2) { tapIcon(fewer) }
        reach(hasText(t[T.PlanShow]))
        tap(t[T.PlanShow])
        see("Borst, triceps A")
        see(t[T.PlanDaysUsual])
        shoot("plan")
        // Another day more, chosen by hand, and back to what was suggested.
        val free = (1..7).map { t.weekday(it) }.first { day -> ui.onAllNodes(hasContentDescription(day) and isOn()).fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithContentDescription(free).assertIsOff().performClick()
        ui.onNodeWithContentDescription(free).assertIsOn()
        see(t[T.PlanDaysBack])
        shoot("plan-days")
        tap(t[T.PlanDaysBack])
        ui.onNodeWithContentDescription(free).assertIsOff()
        reach(hasText(t[T.PlanKept]))
        shoot("plan-others")
        reach(hasText(t[T.UsePlan]))
        tap(t[T.UsePlan])
        val after = app.core.training.routines()
        assertEquals(before.size + 2, after.size, "the routines that were there stay")
        val new = after.filter { it.name.startsWith("Borst, triceps") }
        assertEquals(2, new.size)
        assertTrue(new.all { it.schedule?.weekdays?.size == 1 })
        assertEquals(4, new.first().exercises.first().sets)
    }

    @Test
    fun aPlanCanTakeThePlaceOfTheOldOneWithoutFixedDays() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val old = app.core.training.routines().size
        app.show(Route.Proposal(PlanWish(setOf(MuscleFocus.Back), days = 5, minutes = 60, equipment = Equipment.entries.toSet()).asText()))
        assertEquals(4, ui.onAllNodes(isToggleable() and isNotEnabled()).fetchSemanticsNodes().size, "three days are the most, so the other four are off")
        tap(t[T.PlanDays])
        see(t[T.PlanFree])
        reach(hasText(t.with(T.PlanNote_FewerDays, 3)))
        reach(hasText(t[T.ReplaceRoutines]))
        tap(t[T.ReplaceRoutines])
        reach(hasText(t[T.PlanReplaced]))
        shoot("plan-replace")
        reach(hasText(t[T.UsePlan]))
        tap(t[T.UsePlan])
        val now = app.core.training.routines()
        assertEquals(listOf("Back A", "Back B", "Back C"), now.map { it.name })
        assertTrue(now.all { it.schedule == null })
        assertEquals(old, app.core.trash.items().count { it.kind == t[T.Routines] })
    }
}
