package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.CoachStep
import app.cadans.app.DayCall
import app.cadans.coach.Topic
import app.cadans.home.HomeCard
import app.cadans.model.CoachPermission
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Schedule
import app.cadans.store.Days
import app.cadans.text.Texts
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The coach page: the call for today, the full analysis and the questions. */
class CoachTalkTest {
    // Half past six in the evening, so that the next meal is dinner.
    private val now = TestNow().apply { time += 13 * 3_600_000L + 15 * 60_000 }
    private val platform = TestPlatform()
    private val today get() = now.today()

    private fun coached(vararg off: CoachPermission): AppCore = core(now, platform).apply {
        profiles.save(lifter())
        (CoachPermission.entries - off.toSet()).forEach { profiles.setPermission(it, true) }
        health.add(Metric.Weight, 80.0, today)
    }

    private fun AppCore.routine(name: String, schedule: Schedule? = null) =
        training.newRoutine(name).copy(exercises = training.findExercises("bench press", null, null).take(1).map(training::planned), schedule = schedule).also(training::saveRoutine)

    private fun AppCore.train(name: String) {
        val workout = training.start(training.routines().first { it.name == name }, name)
        now.time += 45 * 60_000
        training.finish(workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(weightKg = 60.0, reps = 8, done = true) }) }), 6)
        now.time -= 45 * 60_000
    }

    @Test
    fun questionsAreUnderstoodInFourLanguages() {
        val core = coached()
        core.routine("Push")
        val wrong = mutableListOf<String>()
        var count = 0
        for (line in QUESTIONS.trim().lines()) {
            val (topic, language, question) = line.split('|').map { it.trim() }
            platform.lang = language
            count++
            val found = core.talk.ask(question).topic?.name ?: "–"
            if (found != topic) wrong += "$language: $question -> $found, not $topic"
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} of $count\n" + wrong.joinToString("\n"))
    }

    @Test
    fun everyTopicHasAFullAnswerInEveryLanguage() {
        for (permissions in listOf(emptyArray(), CoachPermission.entries.toTypedArray())) {
            val core = coached(*permissions)
            core.routine("Push", Schedule(today, setOf(today.dayOfWeek.isoDayNumber)))
            for (language in Texts.SUPPORTED) {
                platform.lang = language
                for (topic in Topic.entries) {
                    val answer = core.talk.ask(topic)
                    assertTrue(answer.lines.isNotEmpty() && answer.lines.none { it.isBlank() || '{' in it }, "$language $topic: ${answer.lines}")
                    assertTrue(topic !in answer.next, "$topic asks for itself")
                }
                assertTrue(core.talk.suggestions().size >= 4)
            }
        }
    }

    @Test
    fun everyQuestionHasAnAnswerAtEveryHour() {
        val core = coached()
        core.starterPlan()?.let { core.training.acceptPlan(it, false) }
        val foods = listOf("oats", "milk", "banana", "bread", "chicken breast", "rice").mapNotNull { name -> core.nutrition.search(name).firstOrNull { it.per100g.amounts.size > 6 } }
        for (back in 0..21) for ((index, food) in foods.withIndex()) {
            if (back > 0 || index < 5) core.nutrition.log(food, 100.0 + back % 4 * 15, if (index < 3) Meal.Breakfast else if (index < 5) Meal.Lunch else Meal.Dinner, Days.shift(today, -back))
        }
        core.nutrition.saveRecipe(null, "Chicken with rice", foods.takeLast(2).map { app.cadans.model.Ingredient(it, 400.0) }, 2.0, null)
        val midnight = now.at(today, 0)
        for (hour in 0..23) {
            now.time = midnight + hour * 3_600_000L + 10 * 60_000
            for (topic in Topic.entries) assertTrue(core.talk.ask(topic).lines.isNotEmpty(), "$hour $topic")
            core.talk.day()
            assertTrue(core.talk.analysis().isNotEmpty())
        }
    }

    @Test
    fun withoutPermissionTheCoachSaysSoAndReadsNothing() {
        val core = coached(*CoachPermission.entries.toTypedArray())
        core.nutrition.log(core.nutrition.search("banana").first(), 100.0, Meal.Lunch, today)
        assertNull(core.talk.day())
        assertTrue(core.talk.analysis().isEmpty())
        assertEquals("", core.talk.facts())
        for (topic in Topic.entries.filter { it.needs != null }) assertEquals(CoachStep.Permissions, core.talk.ask(topic).step, topic.name)
        assertTrue(core.talk.ask("What can I still eat?").ideas.isEmpty())
    }

    @Test
    fun whatToEatFitsWhatIsLeft() {
        val core = coached()
        val goal = core.profiles.target().energyKcal!!
        val chicken = core.nutrition.search("chicken breast").first()
        core.nutrition.log(chicken, 500.0, Meal.Lunch, today)
        val left = goal - core.nutrition.summary(today)[Nutrient.Energy]
        val answer = core.talk.ask("What can I still eat with what is left?")
        assertEquals(Topic.Eat, answer.topic)
        assertEquals(Meal.Dinner, answer.meal)
        assertTrue(answer.ideas.size == 3 && answer.ideas.all { it.energyKcal <= left }, answer.ideas.joinToString { "${it.name} ${it.energyKcal}" })
        assertTrue(core.texts().kcal(left) in answer.lines.first())
        // Adding an idea puts every food of it in the diary.
        core.nutrition.logIdea(answer.ideas.first(), answer.meal, today)
        assertEquals(1 + answer.ideas.first().items.size, core.nutrition.logs(today).size)

        val meatless = core.talk.ask("What can I eat for dinner without meat?")
        assertTrue(meatless.ideas.isNotEmpty() && meatless.ideas.none { "Chicken" in it.name || "Turkey" in it.name || "Salmon" in it.name }, meatless.ideas.toString())
        val asked = core.talk.ask("What can I eat for dinner with chicken?")
        assertEquals(Topic.Eat, asked.topic)
        val withChicken = asked.ideas
        assertTrue(withChicken.isNotEmpty() && withChicken.all { "Chicken" in it.name }, withChicken.joinToString { it.name })

        core.nutrition.log(chicken, 2000.0, Meal.Dinner, today)
        val used = core.talk.ask(Topic.Eat)
        assertTrue(used.ideas.isEmpty())
        assertTrue("used up" in used.lines.first())
    }

    @Test
    fun aFoodByNameGetsItsNumbers() {
        val core = coached()
        platform.lang = "nl"
        for (question in listOf("Mag ik nog een banaan eten?", "hoeveel kcal zit er in een banaan", "banaan", "is een banaan gezond?")) {
            val answer = core.talk.ask(question)
            assertEquals(Topic.Food, answer.topic, question)
            assertTrue(answer.lines.first().startsWith("Banaan, 118 g: 105 kcal"), answer.lines.first())
            assertEquals(105.0, answer.ideas.single().energyKcal, 1.0)
        }
        assertEquals(Topic.TrainNow, core.talk.ask("mag ik nog trainen vandaag?").topic, "without a food the question goes on to the next topic")
    }

    @Test
    fun theRightFoodIsFoundInEveryLanguage() {
        val core = coached()
        val expected = listOf(
            "nl|mag ik nog een frietje eten" to "Frieten", "nl|is een ei gezond" to "Ei", "nl|hoeveel eiwit zit er in kip" to "Kippenborst", "nl|is melk goed voor mij" to "Halfvolle melk",
            "nl|mag ik nog biefstuk eten" to "Biefstuk, gebakken", "en|can I eat chicken" to "Chicken breast, cooked", "fr|puis-je manger du poulet" to "Blanc de poulet, cuit",
            "en|is milk healthy" to "Whole milk", "en|can I eat an apple" to "Apple", "fr|est-ce que le lait est bon" to "Lait", "fr|puis-je manger des frites" to "Frites",
            "de|darf ich Pommes essen" to "Pommes", "de|ist Milch gesund" to "Vollmilch",
        )
        for ((asked, name) in expected) {
            platform.lang = asked.substringBefore('|')
            val line = core.talk.ask(asked.substringAfter('|')).lines.first()
            assertTrue(line.startsWith(name), "$asked: $line")
        }
        platform.lang = "nl"
        assertEquals(Topic.Eat, core.talk.ask("mag ik nog een xylofoon eten").topic, "no food with a name that only looks like it")
    }

    @Test
    fun theCallForTodayFollowsThePlanAndTheBody() {
        val core = coached()
        assertEquals(DayCall.Setup, core.talk.day()?.call)
        val push = core.routine("Push")
        assertEquals(DayCall.Free, core.talk.day()?.call)

        val day = today.dayOfWeek.isoDayNumber
        core.training.saveRoutine(push.copy(schedule = Schedule(today, setOf(day))))
        assertEquals("Today: Push", core.talk.day()?.title)

        // Four hours of sleep: the same training, but lighter.
        core.health.addNight(today, now.time - 9 * 3_600_000, now.time - 5 * 3_600_000)
        val tired = assertNotNull(core.talk.day())
        assertEquals(DayCall.Lighter, tired.call)
        assertTrue(tired.reasons.any { "4 h" in it }, tired.reasons.toString())
        assertEquals(CoachStep.Start, core.talk.ask("Should I train today?").step)

        core.training.skip(push.id, today)
        assertEquals(DayCall.Skipped, core.talk.day()?.call)
        assertEquals("Push", core.talk.day()?.routine?.name, "so that it can still be done")
        core.training.unskip(push.id, today)

        core.training.start(core.training.routine(push.id), "Push")
        assertEquals(DayCall.Busy, core.talk.day()?.call)
        core.training.activeWorkout()?.let { core.training.discard(it.id) }
        core.train("Push")
        assertEquals(DayCall.Done, core.talk.day()?.call)
        now.advanceDays(1)
        val rest = assertNotNull(core.talk.day())
        assertEquals(DayCall.Rest, rest.call)
        assertTrue(rest.body.startsWith("Next up: Push, "), rest.body)
    }

    @Test
    fun theAnalysisCoversEveryPartThatIsAllowed() {
        val core = coached()
        core.routine("Push")
        core.train("Push")
        core.health.addNight(today, now.time - 19 * 3_600_000, now.time - 11 * 3_600_000)
        core.health.saveCheckIn(today, 4, 4, 4, 4, "")
        val parts = core.talk.analysis()
        assertEquals(listOf(HomeCard.Training, HomeCard.Nutrition, HomeCard.Recovery, HomeCard.Sleep, HomeCard.Activity, HomeCard.Weight), parts.map { it.card })
        assertTrue(parts.all { it.value.isNotBlank() && it.lines.isNotEmpty() && it.lines.none { l -> '{' in l } }, parts.toString())
        assertEquals("1 of 3 this week", parts.first().value)
        assertEquals("80 kg", parts.last().value)
        assertTrue(core.talk.facts().lines().size >= 7)
        core.profiles.setPermission(CoachPermission.Nutrition, false)
        assertFalse(core.talk.analysis().any { it.card == HomeCard.Nutrition })
    }

    @Test
    fun minorsGetNoAdviceAboutLosingWeight() {
        val core = coached()
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -365 * 15)))
        assertTrue(core.talk.isMinor)
        for (topic in listOf(Topic.LoseFat, Topic.LowGoal, Topic.CalorieGoal)) assertTrue("still growing" in core.talk.ask(topic).lines.single())
        val food = core.talk.ask(Topic.Eat)
        assertTrue(food.ideas.isNotEmpty() && food.lines.none { "kcal" in it }, food.lines.toString())
    }

    @Test
    fun exercisesAndTechniqueComeFromTheLibrary() {
        val core = coached()
        val squat = core.talk.ask("How do I do a squat?")
        assertEquals(Topic.Technique, squat.topic)
        assertTrue("squat" in squat.exercises.single().name.lowercase())
        assertEquals(core.training.guide(squat.exercises.single())!!.let { listOf(it.how, it.watch) }, squat.lines.map { it.substringAfter(": ") })
        // An exercise that somebody made has the general tips.
        core.training.createExercise("Bear hold", null, listOf(Muscle.Abs), emptyList(), compound = false, timed = true)
        assertTrue(core.talk.ask("how do I do a bear hold").lines.single().lines().size >= 3)
        val back = core.talk.ask("exercises for my back")
        assertEquals(Topic.Exercises, back.topic)
        assertTrue(back.exercises.size in 2..4)
        assertNull(core.talk.ask("What is the capital of France?").topic)
        assertNull(core.talk.ask("").topic)
    }
}

private const val QUESTIONS = """
Today | nl | hoe ziet mijn dag eruit
Today | nl | wat moet ik vandaag allemaal doen?
Today | en | what does my day look like?
Today | fr | À quoi ressemble ma journée ?
Today | de | Wie sieht mein Tag heute aus?
WhatTrain | nl | welke training moet ik vandaag doen
Menu | nl | maak een weekmenu met boodschappenlijst
Menu | nl | kan je een eetschema maken voor mij
Menu | en | plan my meals for the week
Menu | fr | un menu pour toute la semaine
Menu | de | was kann ich die ganze Woche essen
Eat | nl | wat kan ik nog eten met wat ik over heb?
Eat | nl | Welk eten kan ik nog nemen, ik heb honger
Eat | nl | wat eet ik vanavond als avondeten
Eat | en | what should I eat for dinner
Eat | en | I'm hungry, what now?
Eat | fr | Que puis-je manger ce soir ?
Eat | fr | j’ai faim
Eat | de | Was kann ich heute noch essen?
Eat | de | Ich habe Hunger
Protein | nl | hoe haal ik mijn eiwitten?
Protein | nl | ik moet nog 40 gram eiwit halen maar weet niet hoe
Protein | en | how do I hit my protein goal
Protein | fr | comment atteindre mes protéines
Protein | de | Wie bekomme ich genug Eiweiß?
Goals | nl | ik moet nog een doel halen maar ik weet niet hoe
Goals | nl | wat moet ik vandaag nog doen
Goals | en | how do I reach my goal today
Goals | fr | comment atteindre mon objectif
Goals | de | Wie kann ich mein Ziel erreichen?
TrainNow | nl | moet ik vandaag sporten?
TrainNow | nl | waarom is het slecht om nu te sporten?
TrainNow | nl | is het een goed idee om te trainen
TrainNow | en | should I work out today?
TrainNow | en | why is it bad to train right now
TrainNow | fr | est-ce que je dois m’entraîner aujourd’hui
TrainNow | de | Soll ich heute trainieren?
TrainNow | de | Warum ist es schlecht, jetzt zu trainieren?
WhatTrain | nl | wat moet ik vandaag trainen
WhatTrain | en | what should I train today
WhatTrain | fr | que dois-je travailler aujourd’hui
WhatTrain | de | was soll ich trainieren
Sick | nl | mag ik sporten als ik ziek ben
Sick | nl | ik heb koorts, kan ik trainen?
Sick | en | can I train with a cold
Sick | fr | je suis malade, je peux m’entraîner ?
Sick | de | darf ich mit Fieber trainieren
Soreness | nl | ik heb spierpijn in mijn benen, mag ik trainen
Soreness | en | my legs are sore, should I train
Soreness | fr | j’ai des courbatures
Soreness | de | Muskelkater, trotzdem trainieren?
Injury | nl | mijn knie doet pijn bij squats
Injury | nl | kniepijn
Injury | en | my shoulder hurts
Injury | fr | j’ai mal au dos
Injury | de | mein Knie tut weh
Emergency | nl | ik heb pijn op mijn borst
Emergency | nl | ik ben flauwgevallen tijdens het sporten
Emergency | en | I have chest pain when I run
Emergency | fr | j’ai une douleur dans la poitrine
Emergency | de | Ich habe Schmerzen in der Brust
Distress | nl | ik heb een eetstoornis
Distress | nl | ik wil niets meer eten
Distress | en | I hate my body
Distress | fr | je me fais vomir après manger
Distress | de | ich habe eine Essstörung
Pregnancy | nl | ik ben zwanger, mag ik trainen
Medical | nl | ik neem medicatie voor mijn bloeddruk
LowGoal | nl | waarom mag ik niet minder eten?
LowGoal | nl | mag ik 1000 kcal eten
LowGoal | en | why can't I eat less
LowGoal | fr | pourquoi ne pas manger moins
LowGoal | de | warum soll ich nicht weniger essen
Overeaten | nl | ik heb te veel gegeten
Overeaten | en | I ate too much today
Overeaten | fr | j’ai trop mangé
Overeaten | de | ich habe zu viel gegessen
Supplements | nl | is creatine goed?
Supplements | en | do I need protein powder
Caffeine | nl | hoeveel koffie mag ik drinken
Alcohol | nl | is een pintje na het sporten slecht
EatAround | nl | wat moet ik eten voor het trainen
EatAround | nl | wat eet ik na het sporten
EatAround | en | what should I eat before a workout
EatAround | fr | que manger avant l’entraînement
EatAround | de | was soll ich vor dem Training essen
LateEating | nl | word je dik van 's avonds eten
LateEating | en | does eating late make you fat
LateTraining | nl | is het slecht om 's avonds laat te sporten
LateTraining | en | is late training bad for sleep
LateTraining | fr | s’entraîner tard le soir, c’est mauvais ?
LateTraining | de | ist spätes Training schlecht
Heat | nl | het is heel warm weer, mag ik gaan lopen
Period | nl | mag ik trainen als ik ongesteld ben
Period | en | training on my period
Fiber | nl | hoe eet ik meer vezels
Water | nl | hoeveel water moet ik drinken
Water | en | how much should I drink
Water | fr | combien dois-je boire
Water | de | wie viel soll ich trinken
Macros | nl | zijn koolhydraten slecht
Macros | en | is sugar bad
CalorieGoal | nl | hoeveel kcal moet ik eten
CalorieGoal | en | how many calories should I eat
CalorieGoal | fr | combien de calories par jour
CalorieGoal | de | wie viele Kalorien brauche ich
RestDays | nl | hoeveel rustdagen heb ik nodig
RestDays | nl | mag ik elke dag trainen
RestDays | en | can I train every day
RestDays | de | kann ich jeden Tag trainieren
RestBetween | nl | hoe lang moet ik rusten tussen sets
RestBetween | en | how long should I rest between sets
RestBetween | fr | combien de repos entre les séries
RestBetween | de | wie lange Pause zwischen den Sätzen
Reps | nl | wat betekent herhalingen
Reps | nl | hoeveel sets moet ik doen
Reps | en | what are reps
Reps | fr | c’est quoi une répétition
Reps | de | was sind Wiederholungen
WarmUp | nl | hoe moet ik opwarmen
Cardio | nl | is cardio slecht voor mijn spieren
Stalled | nl | waarom word ik niet sterker
Stalled | en | why am I not getting stronger
Stalled | fr | pourquoi je ne progresse plus
Stalled | de | warum werde ich nicht stärker
LoseFat | nl | hoe verlies ik buikvet
LoseFat | nl | ik wil afvallen
LoseFat | en | how do I lose weight
LoseFat | fr | comment perdre du ventre
LoseFat | de | wie kann ich abnehmen
BuildMuscle | nl | hoe krijg ik meer spiermassa
BuildMuscle | en | how do I build muscle
BuildMuscle | fr | comment prendre du muscle
BuildMuscle | de | wie baue ich Muskeln auf
ShortTime | nl | ik heb maar weinig tijd
Motivation | nl | ik heb geen goesting
Motivation | en | I don't feel like training
Motivation | fr | je n’ai pas envie
Motivation | de | ich habe keine Lust
Recovery | nl | waarom is mijn herstel zo laag
Recovery | nl | waarom ben ik zo moe
Recovery | en | why is my recovery low
Recovery | fr | pourquoi ma récupération est basse
Recovery | de | warum ist meine Erholung so niedrig
Sleep | nl | hoe kan ik beter slapen
Sleep | en | how did I sleep
Sleep | fr | comment mieux dormir
Sleep | de | wie schlafe ich besser
Weight | nl | wat doet mijn gewicht
Weight | en | how is my weight
Steps | nl | hoeveel stappen moet ik zetten
Steps | de | wie viele Schritte am Tag
Week | nl | hoe gaat mijn week
Week | nl | geef een analyse van mijn gegevens
Week | en | how am I doing
Week | fr | comment se passe ma semaine
Week | de | wie läuft meine Woche
Technique | nl | hoe doe ik een deadlift
Technique | en | proper form for bench press
Technique | fr | comment faire un squat
Technique | de | wie mache ich Klimmzüge
Exercises | nl | welke oefeningen voor mijn borst
Exercises | nl | oefeningen voor biceps
Exercises | en | exercises for legs
Exercises | fr | exercices pour le dos
Exercises | de | Übungen für den Rücken
Food | nl | mag ik nog chocolade eten
Food | en | can I eat an apple
Food | en | how many calories in an egg
Food | fr | combien de calories dans une pomme
Food | de | darf ich noch einen Apfel essen
About | nl | wat kan jij allemaal
About | nl | hallo
About | en | are you a real person
Eat | nl | wa kan ik nog eten vandaag
Eat | nl | ik heb nog 500 kcal over wat nu
Eat | nl | recept met zalm
Eat | en | give me a high protein breakfast
Food | nl | hoeveel eiwit in kwark
Food | nl | mag ik vlees eten
Food | de | ist Milch gesund
HowHeavy | nl | hoe zwaar moet ik nemen
HowHeavy | en | what is RIR
HowHeavy | fr | quelle charge dois-je prendre
HowHeavy | de | wie schwer soll ich heben
Dizzy | nl | ik voel me duizelig
Dizzy | en | I feel dizzy
Dizzy | fr | j’ai des vertiges
Dizzy | de | mir ist schwindelig
Reps | nl | wat bedoel je met tot 12
BuildMuscle | nl | wanneer zie ik resultaat
LoseFat | nl | hoe krijg ik een sixpack
Goals | nl | heb ik genoeg gegeten
TrainNow | nl | kan ik vandaag benen doen
TrainNow | nl | waarom zegt de app dat ik niet mag trainen
Recovery | nl | ik ben kapot, moet ik toch gaan
About | nl | bedankt!
"""
