package app.cadans

import app.cadans.app.HealthImport
import app.cadans.app.ReportPeriod
import app.cadans.app.movements
import app.cadans.coach.InsightKind
import app.cadans.coach.ProposedChange
import app.cadans.health.Phase
import app.cadans.health.Signal
import app.cadans.health.SignalReading
import app.cadans.health.Vital
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.DataSource
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.SetEntry
import app.cadans.model.SleepNight
import app.cadans.nutrition.Targets
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.store.Days
import app.cadans.training.Split
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whole journeys through the app, on the real databases. */
class AppCoreTest {
    private val now = TestNow()
    private val core = core(now)
    private val today get() = now.today()

    private fun plan() = core.training.proposePlan("Plan") { split, i -> "$split $i" }!!

    private fun train(reps: Int? = null, kg: Double? = null) {
        val routine = core.training.nextRoutine()
        val workout = core.training.start(routine, "x")
        now.time += 3_000_000
        core.training.finish(workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true, weightKg = kg ?: it.weightKg ?: 40.0, reps = reps ?: it.reps) }) }), 7)
    }

    @Test
    fun fromOnboardingToAFinishedWorkout() {
        assertNull(core.profiles.profile())
        core.profiles.finishOnboarding(
            OnboardingAnswers(Days.of(1990, 1, 1), listOf(GoalType.BuildMuscle), experience = Experience.Beginner, equipment = setOf(Equipment.Dumbbell), heightCm = 175.0, weightKg = 70.0, permissions = setOf(CoachPermission.Training)),
        )
        assertEquals(70.0, core.profiles.latestWeight())
        assertNotNull(core.profiles.target().energyKcal)
        assertTrue(core.profiles.allows(CoachPermission.Training))
        assertFalse(core.profiles.allows(CoachPermission.Sleep))

        val plan = plan()
        assertTrue(core.training.routines().isEmpty(), "A proposal must not be stored")
        core.training.acceptPlan(plan, replace = false)
        assertEquals(3, core.training.routines().size)

        val workout = core.training.start(core.training.nextRoutine(), "x")
        assertEquals(workout.id, core.training.start(null, "y").id, "Only one workout runs at a time")
        assertNull(workout.exercises.first().sets.first().weightKg, "No weight is made up for a first session")
        now.time += 2_700_000
        val first = workout.exercises.first()
        val logged = workout.copy(exercises = listOf(first.copy(sets = first.sets.mapIndexed { i, s -> s.copy(weightKg = 20.0, reps = 10, done = i < 2) })) + workout.exercises.drop(1))
        core.training.saveWorkout(logged)
        val finished = assertNotNull(core.training.finish(core.training.activeWorkout()!!, 6))
        assertEquals(1, finished.workout.exercises.size, "Exercises without a finished set are dropped")
        assertEquals(400.0, finished.workout.volumeKg)
        assertEquals(45, finished.workout.minutes)
        assertNull(core.training.activeWorkout())
        assertEquals(2, core.training.lastSets(first.exerciseId).size)
        assertTrue(core.training.nextRoutine()!!.id != finished.workout.routineId, "The routines take turns")
    }

    @Test
    fun aWorkoutWithoutFinishedSetsIsDiscarded() {
        core.profiles.save(lifter())
        val workout = core.training.start(null, "Empty")
        assertNull(core.training.finish(workout, null))
        assertTrue(core.training.history().isEmpty())
    }

    @Test
    fun plansOnlyUseWhatTheUserOwnsAndNeverRepeatInADay() {
        for (equipment in listOf(emptySet(), setOf(Equipment.Dumbbell), setOf(Equipment.Bands), setOf(Equipment.Kettlebell), setOf(Equipment.Barbell, Equipment.Machine, Equipment.Cable))) {
            for (days in 1..6) for (level in Experience.entries) for (goal in listOf(GoalType.BuildMuscle, GoalType.GetStronger)) {
                val owned = equipment + Equipment.Bodyweight
                core.profiles.save(lifter().copy(equipment = owned, trainingDaysPerWeek = days, experience = level, goals = listOf(Goal(goal))))
                val routines = plan().routines
                assertTrue(routines.isNotEmpty() && routines.size <= days)
                for (routine in routines) {
                    val label = "$equipment, $days days, $level: ${routine.name}"
                    assertTrue(routine.exercises.size >= 3, label)
                    assertEquals(routine.exercises.size, routine.exercises.distinctBy { it.exerciseId }.size, label)
                    for (e in routine.exercises) {
                        val used = core.training.exercise(e.exerciseId)!!.equipment
                        assertTrue(used == null || used in owned, "$label uses $used for ${e.name}")
                    }
                }
            }
        }
    }

    @Test
    fun minorsGetNoHeavyLowRepWork() {
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -365 * 16), goals = listOf(Goal(GoalType.GetStronger)), experience = Experience.Advanced, trainingDaysPerWeek = 4))
        assertTrue(plan().routines.flatMap { it.exercises }.all { it.reps.low >= 6 })
        core.profiles.save(lifter().copy(goals = listOf(Goal(GoalType.GetStronger)), experience = Experience.Advanced, trainingDaysPerWeek = 4))
        assertEquals(Split.UpperLower, plan().split)
        assertTrue(plan().routines.flatMap { it.exercises }.any { it.reps.low == 3 })
    }

    @Test
    fun replacingAPlanKeepsTheOldOneInTheTrash() {
        core.profiles.save(lifter())
        core.training.acceptPlan(plan(), replace = false)
        val old = core.training.routines().map { it.id }
        core.training.acceptPlan(plan(), replace = true)
        assertTrue(core.training.routines().none { it.id in old })
        core.store.restore("routine", old.first())
        assertTrue(core.training.routines().any { it.id == old.first() })
    }

    @Test
    fun aPlannedMealOnlyCountsOnceItIsEaten() {
        val banana = core.nutrition.search("banana").first()
        val oats = core.nutrition.search("oats").first()
        val tomorrow = Days.shift(today, 1)
        val porridge = core.nutrition.saveRecipe(null, "Porridge", listOf(Ingredient(banana, 100.0), Ingredient(oats, 60.0)), 2.0, 400.0)
        core.nutrition.log(core.nutrition.search("porridge").first(), 200.0, Meal.Breakfast, tomorrow)
        core.nutrition.log(banana, 120.0, Meal.Snack, tomorrow)
        assertTrue(core.nutrition.logs(tomorrow).isEmpty())
        assertTrue(core.nutrition.summary(tomorrow)[Nutrient.Energy] > 100, "A coming day shows what the plan adds up to")

        // Half a recipe needs half of its ingredients, and the same food is added up.
        val list = core.nutrition.shoppingList().associate { it.food.code to it.grams }
        assertEquals(mapOf(banana.code to 170.0, oats.code to 30.0), list)
        core.nutrition.setBought(core.nutrition.shoppingList().first { it.food.code == banana.code }, true)
        assertEquals(setOf(banana.code), core.nutrition.shoppingList().filter { it.bought }.map { it.food.code }.toSet())
        assertTrue(oats.name in core.texts().shoppingText(core.nutrition.shoppingList()))
        assertTrue(banana.name !in core.texts().shoppingText(core.nutrition.shoppingList()))
        core.nutrition.log(banana, 100.0, Meal.Lunch, Days.shift(today, 3))
        assertTrue(core.nutrition.shoppingList().none { it.bought }, "More is needed than was bought")

        now.time += 86_400_000L
        assertEquals(0, core.nutrition.summary(tomorrow).items)
        assertTrue(core.nutrition.recent().isEmpty())
        core.nutrition.markEaten(core.nutrition.planned(tomorrow).first().id)
        assertEquals(1, core.nutrition.summary(tomorrow).items)
        assertEquals("recipe:${porridge.id}", core.nutrition.logs(tomorrow).single().food.code)
        assertEquals(1, core.nutrition.planned(tomorrow).size)
    }

    @Test
    fun aDayOfEatingAndDrinking() {
        val banana = core.nutrition.search("banana").first()
        val entry = core.nutrition.log(banana, 118.0, Meal.Breakfast, today)
        core.nutrition.log(banana, 100.0, Meal.Snack, today)
        assertEquals(194.0, core.nutrition.summary(today)[Nutrient.Energy], 1.0)
        core.nutrition.delete(entry.id)
        assertEquals(89.0, core.nutrition.summary(today)[Nutrient.Energy], 1.0)
        core.nutrition.undoDelete(entry.id)
        assertEquals(2, core.nutrition.logs(today).size)
        core.nutrition.saveMeal("Usual", today, Meal.Breakfast)
        core.nutrition.logMeal(core.nutrition.savedMeals().single(), Meal.Lunch, Days.shift(today, 1))
        assertEquals(1, core.nutrition.planned(Days.shift(today, 1)).size)
        assertEquals(banana.code, core.nutrition.recent().first().food.code)
        core.nutrition.addWater(250, today)
        core.nutrition.addWater(500, today)
        core.nutrition.undoWater(today)
        assertEquals(250, core.nutrition.water(today))
        assertFailsWith<IllegalArgumentException> { core.nutrition.log(banana, 0.0, Meal.Lunch, today) }
    }

    @Test
    fun anOwnFoodWithABarcodeIsFoundByScanning() {
        core.nutrition.createFood("Oma's soep", null, "2000000000015", Nutrients(mapOf(Nutrient.Energy to 40.0)), 250.0)
        assertEquals("Oma's soep", core.nutrition.byBarcode("2000000000015")?.name)
        assertEquals("Oma's soep", core.nutrition.search("soep").first().name)
    }

    @Test
    fun manualTargetsSurviveAWeightChangeAndCalculatedOnesMove() {
        core.profiles.save(lifter())
        core.health.add(Metric.Weight, 80.0, today)
        val calculated = core.profiles.target().energyKcal!!
        core.health.add(Metric.Weight, 90.0, today)
        assertTrue(core.profiles.target().energyKcal!! > calculated)
        assertNull(core.profiles.setManualTarget(core.profiles.target().copy(energyKcal = 2600), insist = false))
        core.health.add(Metric.Weight, 95.0, today)
        assertEquals(2600, core.profiles.target().energyKcal)
        assertNotNull(core.profiles.setManualTarget(core.profiles.target().copy(energyKcal = 900), insist = true))
        assertEquals(2600, core.profiles.target().energyKcal)
    }

    @Test
    fun anAdultCanChooseLessThanAdvisedAfterTheWarning() {
        core.profiles.save(lifter())
        core.health.add(Metric.Weight, 80.0, today)
        val low = core.profiles.target().copy(energyKcal = 1500)
        assertNull(core.profiles.targetWarning())
        assertEquals(Targets.ManualProblem.BelowResting, core.profiles.setManualTarget(low, insist = false))
        assertTrue(core.profiles.target().energyKcal!! > 1500, "nothing is saved before somebody read why")
        assertNull(core.profiles.setManualTarget(low, insist = true))
        assertEquals(1500, core.profiles.target().energyKcal)
        assertEquals(Targets.ManualProblem.BelowResting, core.profiles.targetWarning(), "the screen keeps saying it is not advised")
        val advised = core.profiles.lowestAdvised()!!
        assertNull(core.profiles.setManualTarget(low.copy(energyKcal = advised), insist = false))
        assertNotNull(core.profiles.setManualTarget(low.copy(energyKcal = advised - 10), insist = false))
    }

    @Test
    fun aCorrectionForThePastReplacesTheFirstEntry() {
        val yesterday = Days.shift(today, -1)
        repeat(20) { core.health.add(Metric.Weight, 70.0 + it, yesterday) }
        assertEquals(89.0, core.profiles.latestWeight())
        assertEquals(89.0, core.health.latest(Metric.Weight)?.value)
    }

    @Test
    fun aRowOfDaysGivesWhatEveryDayGivesByItself() {
        val end = now.time
        for (back in 40 downTo 0) {
            now.time = end - back * 86_400_000L
            val day = now.today()
            if (back % 3 != 1) core.health.add(Metric.RestingHeartRate, 52.0 + back % 7, day)
            if (back % 5 != 2) core.health.add(Metric.HeartRateVariability, 60.0 - back % 9, day)
            if (back % 4 != 0) core.health.addNight(day, now.ms() - 27_000_000 - back * 60_000, now.ms())
            if (back % 6 == 0) core.health.addActivity(ActivityType.Running, day, now.ms(), 30 + back, 5000.0, 6, "")
            if (back % 11 == 0) core.health.saveCheckIn(day, 3, 4, null, 2, "")
        }
        val alone = (13 downTo 0).mapNotNull { core.health.recovery(Days.shift(today, -it)) }
        assertTrue(alone.size > 8)
        assertEquals(alone, core.health.recoveries(today, 14))
        val latest = core.health.latest()
        assertEquals(listOf(Metric.RestingHeartRate, Metric.HeartRateVariability).toSet(), latest.map { it.metric }.toSet())
        latest.forEach { assertEquals(core.health.daily(it.metric, Days.shift(today, -40), today).last().day, it.day) }
    }

    @Test
    fun importingTwiceChangesNothingAndDeletedItemsStayAway() {
        val data = HealthImport(
            listOf(Measurement("", Metric.Steps, 8000.0, today, now.ms(), DataSource.HealthKit, "s1")),
            listOf(SleepNight("", today, now.ms() - 28_800_000, now.ms(), 450, source = DataSource.HealthKit, externalId = "n1")),
            listOf(Activity("", ActivityType.Running, today, now.ms(), 30, 5000.0, source = DataSource.HealthKit, externalId = "a1")),
        )
        assertEquals(3, core.health.import(data))
        assertEquals(0, core.health.import(data))
        core.health.deleteActivity("HealthKit:a1")
        assertEquals(0, core.health.import(data))
        assertTrue(core.health.activities(today, today).isEmpty())
    }

    @Test
    fun whatWasMeasuredAtNightStaysWithTheNight() {
        val start = now.ms() - 28_800_000
        fun night(phases: String?) = SleepNight("", today, start, now.ms(), 450, 80, source = DataSource.HealthKit, externalId = "n1", phases = phases)
        fun signals(vararg all: Pair<Signal, Double>) = all.map { SignalReading(it.first, start + 3_600_000, it.second) }
        fun read(night: SleepNight, signals: List<SignalReading>) = core.health.import(HealthImport(emptyList(), listOf(night), emptyList(), signals))
        assertEquals(1, read(night("L100D80"), signals(Signal.Heart to 52.0, Signal.Breathing to 14.0)))
        assertEquals(0, read(night("L100D80"), signals(Signal.Heart to 52.0, Signal.Breathing to 14.0)))
        // Later on the phone gives less, for example because it may no longer read it.
        assertEquals(0, read(night(null), emptyList()))
        assertEquals(1, read(night(null), signals(Signal.Oxygen to 96.0)))
        val report = assertNotNull(core.health.nightReport(today))
        assertEquals(listOf(Vital.HeartAverage, Vital.HeartLow, Vital.Breathing, Vital.Oxygen), report.vitals.map { it.vital })
        assertEquals(listOf(Phase.Light, Phase.Deep), report.spans.map { it.phase })
        assertNull(core.health.nightReport(Days.shift(today, -1)))
    }

    @Test
    fun stepsFromTwoDevicesAreNotAddedUp() {
        core.health.import(
            HealthImport(
                listOf(
                    Measurement("", Metric.Steps, 5000.0, today, 1, DataSource.HealthKit, "a"),
                    Measurement("", Metric.Steps, 3000.0, today, 2, DataSource.HealthKit, "b"),
                    Measurement("", Metric.Steps, 7500.0, today, 3, DataSource.HealthConnect, "c"),
                ),
                emptyList(), emptyList(),
            ),
        )
        assertEquals(8000.0, core.health.daily(Metric.Steps, today, today).single().value)
    }

    @Test
    fun theSameSessionInTwoPlacesCountsOnceForLoad() {
        core.profiles.save(lifter())
        core.training.acceptPlan(plan(), false)
        train()
        val workout = core.training.history().single()
        val before = core.health.load(today, 1).single().today
        core.health.import(HealthImport(emptyList(), emptyList(), listOf(Activity("", ActivityType.Gym, today, workout.startedAtMs + 60_000, 45, source = DataSource.HealthKit, externalId = "x"))))
        assertEquals(before, core.health.load(today, 1).single().today)
        core.health.import(HealthImport(emptyList(), emptyList(), listOf(Activity("", ActivityType.Running, today, workout.startedAtMs + 20_000_000, 30, source = DataSource.HealthKit, externalId = "y"))))
        assertTrue(core.health.load(today, 1).single().today > before)
    }

    @Test
    fun aTrainingOfThisAppIsAnActivityToo() {
        core.profiles.save(lifter())
        core.training.acceptPlan(plan(), false)
        train()
        val workout = core.training.history().single()
        fun imported(id: String, type: ActivityType, startMs: Long, minutes: Int) =
            core.health.import(HealthImport(emptyList(), emptyList(), listOf(Activity("", type, now.dayOf(startMs), startMs, minutes, source = DataSource.HealthKit, externalId = id))))

        assertEquals(listOf(workout), core.movements(today, 7).map { it.workout })
        val facts = core.texts().facts(workout)
        assertTrue(facts.startsWith("${core.texts().relative(today)} · 50 min · "), facts)

        // What somebody notes, a run to warm up and a walk of the day before do not take its place.
        imported("warm", ActivityType.Running, workout.startedAtMs, 10)
        imported("walk", ActivityType.Walking, workout.startedAtMs - 86_400_000, 40)
        val noted = core.health.addActivity(ActivityType.Gym, today, workout.startedAtMs + 1000, 50, null, null, "")
        val all = core.movements(today, 7)
        assertEquals(listOf(noted.id, workout.id, "HealthKit:warm", "HealthKit:walk").sorted(), all.map { it.id }.sorted())
        assertEquals("HealthKit:walk", all.last().id, "The newest comes first")
        assertEquals(3, core.movements(today, 1).size)

        // A watch that recorded the same training knows more about it, and the training stands there once.
        imported("watch", ActivityType.Gym, workout.startedAtMs + 60_000, 45)
        assertTrue(core.movements(today, 7).none { it.workout != null })
        assertEquals(1, core.training.history().size)
    }

    private fun fourDaysOfLowProtein() {
        val soup = Food("soup", "Soup", source = FoodSource.Custom, per100g = Nutrients(mapOf(Nutrient.Energy to 50.0, Nutrient.Protein to 1.0, Nutrient.Fiber to 0.5)))
        for (back in 1..6) core.nutrition.log(soup, 1500.0, Meal.Dinner, Days.shift(today, -back))
    }

    @Test
    fun theCoachOnlySpeaksAboutWhatItMayRead() {
        core.profiles.save(lifter())
        core.health.add(Metric.Weight, 80.0, today)
        fourDaysOfLowProtein()
        assertTrue(core.coach.insights().isEmpty())
        core.profiles.setPermission(CoachPermission.Nutrition, true)
        assertEquals(setOf(InsightKind.EatingTooLittle, InsightKind.ProteinLow, InsightKind.FiberLow), core.coach.insights().map { it.kind }.toSet())
        core.profiles.setPermission(CoachPermission.Nutrition, false)
        assertTrue(core.coach.insights().isEmpty())
    }

    @Test
    fun theCoachGivesMinorsNoEnergyAdvice() {
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -365 * 15)))
        core.health.add(Metric.Weight, 60.0, today)
        fourDaysOfLowProtein()
        CoachPermission.entries.forEach { core.profiles.setPermission(it, true) }
        assertTrue(core.coach.insights().none { it.kind in setOf(InsightKind.EatingTooLittle, InsightKind.LosingTooFast, InsightKind.ProteinLow) })
    }

    @Test
    fun aSuggestedChangeWaitsForApproval() {
        core.profiles.save(lifter().copy(goals = listOf(Goal(GoalType.LoseFat))))
        for (i in 0..4) {
            core.health.add(Metric.Weight, 90.0 - i * 2.0, today)
            now.advanceDays(6)
        }
        core.profiles.setPermission(CoachPermission.Health, true)
        core.profiles.setPermission(CoachPermission.Nutrition, true)
        val before = core.profiles.target()
        val insight = core.coach.insights().first { it.kind == InsightKind.LosingTooFast }
        assertEquals(before, core.profiles.target(), "Nothing changes before approval")
        val change = insight.proposal as ProposedChange.NewTarget
        assertTrue(core.coach.approve(insight))
        assertEquals(change.after, core.profiles.target())
        assertFalse(core.coach.approve(insight), "A proposal for old values no longer applies")
        core.coach.decline(core.coach.insights().first { it.kind == InsightKind.LosingTooFast })
        assertNull(core.coach.insights().first { it.kind == InsightKind.LosingTooFast }.proposal)
    }

    @Test
    fun theCoachNoticesReadyToProgressAndConsistency() {
        core.profiles.save(lifter().copy(trainingDaysPerWeek = 2))
        core.profiles.setPermission(CoachPermission.Training, true)
        core.training.acceptPlan(plan(), false)
        repeat(12) {
            train(reps = 15, kg = 40.0)
            now.advanceDays(3)
        }
        val kinds = core.coach.insights().map { it.kind }
        assertTrue(InsightKind.ReadyToProgress in kinds && InsightKind.OnARoll in kinds, "$kinds")
        assertTrue(core.training.weeks(8).count { it.workouts > 0 } >= 5)
        assertTrue(core.training.muscleVolume(Days.shift(today, -7)).any { it.sets > 0 })
    }

    @Test
    fun memoryNeedsPermissionAndCanBeWiped() {
        core.profiles.save(lifter())
        assertNull(core.coach.remember("Knee hurts when running"))
        core.profiles.setPermission(CoachPermission.Memory, true)
        assertNotNull(core.coach.remember("Knee hurts when running"))
        core.coach.forgetEverything()
        assertTrue(core.coach.memories().isEmpty())
    }

    @Test
    fun ownExercisesWorkLikeTheOthers() {
        val e = core.training.createExercise("Zandzak dragen", null, listOf(Muscle.Traps), emptyList(), true, timed = false)
        assertEquals(e, core.training.findExercises("zandzak", null, null).single())
        assertTrue(core.training.added(e).sets.isNotEmpty())
        assertTrue(core.training.alternatives("barbell-squat").all { core.training.exercise(it.id)!!.pattern == "Squat" })
    }

    @Test
    fun erasingLeavesNothingBehind() {
        core.profiles.save(lifter())
        core.nutrition.addWater(200, today)
        core.eraseThisDevice()
        assertNull(core.profiles.profile())
        assertTrue(core.store.snapshot().isEmpty() && core.store.trash().isEmpty())
        core.nutrition.addWater(300, today)
        assertEquals(300, core.nutrition.water(today))
    }

    @Test
    fun whatTheAppRemembersFollowsEveryChange() {
        core.profiles.save(lifter())
        core.training.acceptPlan(plan(), replace = false)
        fun kcal() = core.nutrition.trend(Nutrient.Energy, Days.shift(today, -7), today).sumOf { it.value }
        assertEquals(0 to 0.0, core.training.history().size to kcal())
        assertNull(core.training.activeWorkout())

        val running = core.training.start(core.training.nextRoutine(), "x")
        assertEquals(running.id, core.training.activeWorkout()?.id)
        core.training.discard(running.id)
        assertNull(core.training.activeWorkout())
        train()
        val done = core.training.history().single()
        core.training.saveWorkout(done.copy(name = "y"))
        assertEquals("y", core.training.history().single().name)

        val log = core.nutrition.log(core.nutrition.search("banana").first(), 100.0, Meal.Lunch, today)
        val eaten = kcal()
        assertTrue(eaten > 0)
        core.nutrition.update(log.copy(grams = 200.0))
        assertEquals(eaten * 2, kcal(), 0.01)

        // In and out of the trash, and from another phone.
        core.training.discard(done.id)
        core.nutrition.delete(log.id)
        assertEquals(0 to 0.0, core.training.history().size to kcal())
        val trash = core.store.trash()
        core.nutrition.undoDelete(log.id)
        core.store.restore("workout", done.id)
        assertEquals(1 to eaten * 2, core.training.history().size to kcal())
        val other = core(now)
        assertTrue(other.training.history().isEmpty())
        other.store.merge(core.store.snapshot(), fromSync = true)
        assertEquals(1, other.training.history().size)
        assertTrue(trash.any { it.id == done.id })
        core.eraseThisDevice()
        assertEquals(0 to 0.0, core.training.history().size to kcal())
    }

    @Test
    fun yearsOfDataStayFast() {
        core.profiles.save(lifter())
        CoachPermission.entries.forEach { core.profiles.setPermission(it, true) }
        core.training.acceptPlan(plan(), replace = false)
        val food = core.nutrition.search("banana").first()
        val exercise = core.training.exercise("barbell-squat")!!
        val logs = (0 until 1500).flatMap { d -> (0 until 8).map { app.cadans.model.FoodLog("f$d-$it", Days.shift(today, -d), Meal.Lunch, food, 100.0, 0) } }
        core.store.saveAll(app.cadans.store.Shelves(now).foodLogs, logs)
        val workouts = (0 until 700).map { i ->
            app.cadans.model.Workout("w$i", "W", now.ms() - i * 2 * 86_400_000L, now.ms() - i * 2 * 86_400_000L + 3_600_000, exercises = List(6) { n -> core.training.added(exercise).copy(id = "$i-$n", sets = List(4) { s -> SetEntry("$i-$n-$s", weightKg = 100.0, reps = 8, done = true) }) })
        }
        core.store.saveAll(app.cadans.store.Shelves(now).workouts, workouts)
        // The fastest of five: a busy machine only makes a run slower, never faster.
        fun time(block: () -> Unit): Long = (0..5).map { val t = System.nanoTime(); block(); (System.nanoTime() - t) / 1_000_000 }.drop(1).also { println("runs in ms: $it") }.min()
        val day = time { core.nutrition.summary(today) }
        val week = time { core.training.muscleVolume(today) }

        // After a change nothing is remembered, so these read everything again.
        fun fresh(block: () -> Unit) = time { core.nutrition.addWater(100, today); block() }
        val year = fresh { core.nutrition.trend(Nutrient.Energy, Days.shift(today, -365), today) }
        val history = fresh { core.training.history() }
        val coach = fresh { core.talk.day(); core.talk.analysis(); core.talk.suggestions(); core.coach.insights() }
        val report = fresh { core.reports.report(ReportPeriod.Everything, 0) }
        println("4 years of data: day $day ms, week $week ms, year trend $year ms, full history $history ms, coach $coach ms, report $report ms")
        assertTrue(day < 50 && week < 200 && year < 1000 && history < 1500 && coach < 1500 && report < 3000, "$day $week $year $history $coach $report")
    }
}
