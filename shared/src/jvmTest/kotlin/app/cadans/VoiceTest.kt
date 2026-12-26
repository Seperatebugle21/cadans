package app.cadans

import app.cadans.app.DayCall
import app.cadans.coach.Topic
import app.cadans.model.CoachPermission
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Schedule
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.datetime.isoDayNumber
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What Coach says aloud, and the sentences with which somebody asks it through Siri. */
class VoiceTest {
    // Half past six in the evening.
    private val now = TestNow().apply { time += 13 * 3_600_000L + 15 * 60_000 }
    private val platform = TestPlatform()
    private val today get() = now.today()

    private fun coached(vararg off: CoachPermission) = core(now, platform).apply {
        profiles.save(lifter())
        (CoachPermission.entries - off.toSet()).forEach { profiles.setPermission(it, true) }
        health.add(Metric.Weight, 80.0, today)
    }

    private val code = File("../iosApp/App/Core/SiriQuestions.swift").readText()

    /** The sentences of every shortcut in the code, by the name of its topic. */
    private val sentences: Map<String, List<String>> = code.split("AppShortcut(").drop(1).associate { part ->
        Regex("intent: (\\w+)Intent\\(\\)").find(part)!!.groupValues[1] to Regex("\"(.*)\",\n").findAll(part).map { it.groupValues[1].replace("\\(.applicationName)", APP).replace("\\(\\.\$subject)", SUBJECT) }.toList()
    }

    /** The sentences as they stand in the list, by the name of their kind, and what the questions that share a shortcut are about. */
    private val table: Map<String, List<List<String>>> = File("../i18n/siri.psv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.let { lines ->
        val found = mutableMapOf<String, MutableList<List<String>>>()
        var now = ""
        for (line in lines) if (line.startsWith("[")) now = line.trim('[', ']') else found.getOrPut(now) { mutableListOf() } += line.split(" | ")
        found
    }
    private val questions = table.filterKeys { it.startsWith("?") }.mapKeys { it.key.drop(1).split(' ').let { (name, topic) -> name to topic } }

    private fun strings(language: String): Map<String, String> =
        Regex("^\"(.+)\" = \"(.+)\";$", RegexOption.MULTILINE).findAll(File("../iosApp/App/Resources/$language.lproj/AppShortcuts.strings").readText()).associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun siriKnowsEverySentenceInFourLanguagesAndCoachUnderstandsItTheSameWay() {
        val core = coached()
        assertTrue(sentences.size in 1..10, "iOS takes at most ten")
        assertEquals(table.filterKeys { !it.startsWith("?") }.mapValues { (_, lines) -> lines.map { it.first().replace("$", SUBJECT).replace("@", APP) } }, sentences, "tools/build_siri.py was run")
        val ways = Texts.SUPPORTED.size * (sentences.values.sumOf { it.size } + (sentences.getValue("AskAbout").size) * questions.values.sumOf { it.size })
        assertTrue(ways in 800..1000, "$ways sentences, and Siri learns at most a thousand of an app, all languages together")
        assertEquals(sentences.size, Regex("struct \\w+Intent: AppIntent").findAll(code).count())
        val wrong = mutableListOf<String>()
        for (language in Texts.SUPPORTED) {
            platform.lang = language
            val known = strings(language)
            assertEquals(sentences.values.flatten().toSet(), known.keys, language)
            assertEquals(known.size, known.values.map { it.lowercase() }.toSet().size, "$language says two things with the same words")
            for ((name, asked) in sentences) for (sentence in asked) {
                val said = known.getValue(sentence)
                assertEquals(1, said.split(APP).size - 1, "$said needs the name of the app once")
                if (language == "en") assertEquals(sentence, said)
                assertEquals(SUBJECT in sentence, SUBJECT in said, said)
                if (name == "Question" || name == "AskAbout") continue
                val topic = core.talk.ask(said.replace(APP, "Coach")).topic
                if (topic != Topic.valueOf(name)) wrong += "$language: $said -> $topic, not $name"
            }
        }
        // The title of a question is what Coach hears, and the other ways to say it have to mean the same.
        val titles = File("../iosApp/Shared/Localizable.xcstrings").readText()
        for ((question, said) in questions) {
            val (name, topic) = question
            assertTrue("case ${name.replaceFirstChar(Char::lowercase)}\n" in code && "\"SiriAsk$name${if (said.size > 1) said.size else ""}\"" in titles, name)
            for (way in said) for ((at, language) in listOf("en", "nl", "fr", "de").withIndex()) {
                platform.lang = language
                val answer = core.talk.ask(way[at])
                if (answer.topic != Topic.valueOf(topic)) wrong += "$language: ${way[at]} -> ${answer.topic}, not $topic"
                if (topic == "Eat" && answer.meal.name != name) wrong += "$language: ${way[at]} -> ${answer.meal}, not $name"
                if (topic == "Exercises" && answer.exercises.isEmpty()) wrong += "$language: ${way[at]} names no exercise"
            }
        }
        val all = questions.values.flatten()
        for (at in 0..3) assertEquals(all.size, all.map { it[at].lowercase() }.toSet().size, "Two questions with the same words: ${all.map { it[at].lowercase() }.groupBy { it }.filter { it.value.size > 1 }.keys}")
        assertTrue(wrong.isEmpty(), "${wrong.size}\n" + wrong.joinToString("\n"))
        // What the user of the app sees in the Shortcuts app.
        for (name in sentences.keys) assertTrue("\"Siri$name\"" in titles, name)
    }

    @Test
    fun theDayInAFewLines() {
        val core = coached()
        platform.lang = "nl"
        assertEquals(DayCall.Setup, core.talk.day()?.call)
        assertTrue(core.talk.say(Topic.Today).startsWith("Nog geen schema."))
        val push = core.training.newRoutine("Push").copy(exercises = core.training.findExercises("bench press", null, null).take(2).map(core.training::planned), schedule = Schedule(today, setOf(today.dayOfWeek.isoDayNumber)))
        core.training.saveRoutine(push)
        val answer = core.talk.ask("Coach, hoe ziet mijn dag eruit?")
        assertEquals(Topic.Today, answer.topic)
        assertTrue(answer.lines.first().startsWith("Vandaag staat Push op je schema, ongeveer "), answer.lines.first())
        assertTrue(answer.lines.any { "kcal" in it })
        assertTrue(Topic.Today in core.talk.suggestions(), "It stands with the other questions")

        // Tomorrow is a day without training. Then it does not sound as if there is one.
        now.time += 86_400_000
        assertEquals(DayCall.Rest, core.talk.day()?.call)
        assertTrue(core.talk.say(Topic.Today).startsWith("Rustdag. "))
        assertTrue(core.talk.say("welke training moet ik vandaag doen").startsWith("Rustdag. "))
    }

    @Test
    fun whatIsSaidIsShortAndHasNoSigns() {
        val core = coached()
        core.starterPlan()?.let { core.training.acceptPlan(it, false) }
        core.nutrition.log(core.nutrition.search("chicken breast").first(), 300.0, Meal.Lunch, today)
        for (language in Texts.SUPPORTED) {
            platform.lang = language
            val t = core.texts()
            for (topic in Topic.entries) {
                val said = core.talk.say(topic)
                assertTrue(said.isNotBlank() && said.last() in ".!?", "$language $topic: $said")
                assertFalse("•" in said || "\n" in said || "  " in said || ".." in said, "$language $topic: $said")
                assertTrue(topic.fixed || said.length < 520, "$language $topic: ${said.length}")
            }
            assertEquals(t[T.Aloud_Unknown], core.talk.say("blablabla blibli"))
            assertTrue(core.talk.say(Topic.Menu).endsWith(t[T.Aloud_More]))
        }
        platform.lang = "nl"
        assertFalse(core.texts()[T.Say_TrainNow] in core.talk.say("Moet ik vandaag trainen?"), "The explanation is for on the screen")
        val eat = core.talk.ask(Topic.Eat)
        assertTrue(eat.ideas.isNotEmpty() && eat.ideas.all { it.name in core.talk.spoken(eat) })
        assertTrue(core.talk.answers.isEmpty(), "Nothing that somebody says is kept")
    }

    @Test
    fun withoutPermissionItOnlySaysThat() {
        val core = coached(*CoachPermission.entries.toTypedArray())
        platform.lang = "nl"
        assertTrue("Ik mag niet naar" in core.talk.say(Topic.Today))
        assertTrue("Ik mag niet naar" in core.talk.say(Topic.Eat))
    }

    private companion object {
        const val APP = "\${applicationName}"
        const val SUBJECT = "\${subject}"
    }
}
