package app.cadans.android.ui.coach

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.platform.News
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.food.NameDialog
import app.cadans.android.ui.food.ScannerDialog
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Trash
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.rows
import app.cadans.android.workout.Voice
import app.cadans.app.AppCore
import app.cadans.app.CoachAnswer
import app.cadans.app.CoachNote
import app.cadans.app.CoachPart
import app.cadans.app.CoachStep
import app.cadans.app.DayAdvice
import app.cadans.app.DayCall
import app.cadans.coach.CoachMemory
import app.cadans.coach.Insight
import app.cadans.coach.Proposal
import app.cadans.coach.ProposalStatus
import app.cadans.coach.Topic
import app.cadans.health.Rating
import app.cadans.home.HomeCard
import app.cadans.home.Place
import app.cadans.model.CoachPermission
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.Routine
import app.cadans.product.Product
import app.cadans.product.ProductAsk
import app.cadans.text.T
import kotlinx.coroutines.launch

private data class CoachData(val day: DayAdvice?, val parts: List<CoachPart>, val suggestions: List<Topic>, val on: Boolean, val all: Boolean, val insights: List<Insight>, val decisions: List<Proposal>, val memories: List<CoachMemory>, val mayRemember: Boolean)

@Composable
fun CoachScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CoachMemory?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val data = live { c -> CoachData(c.talk.day(), c.talk.analysis(), c.talk.suggestions(), c.profiles.consents().granted.any { it != CoachPermission.Memory && it != CoachPermission.Proactive }, CoachPermission.entries.all { it == CoachPermission.Memory || it == CoachPermission.Proactive || c.profiles.allows(it) }, c.coach.insights(), c.coach.decisions(), c.coach.memories(), c.profiles.allows(CoachPermission.Memory)) }
    Screen(t[T.TabCoach], actions = { Action(R.drawable.ic_tune, t[T.CoachPermissions]) { go.open(Route.Permissions) } }, snackbar = { SnackbarHost(messages) }) {
        if (data == null) return@Screen
        if (!data.on) item { Empty(t[T.CoachOffTitle], t[T.CoachOffBody], t[T.CoachPermissions]) { go.open(Route.Permissions) } }
        data.day?.let { day -> item { DayCard(day, go) } }
        item { Ask(data.suggestions, go) }
        if (data.parts.isNotEmpty()) item {
            Section(t[T.AnalysisTitle]) {
                if (!data.all) Quiet(t[T.AnalysisOff], Modifier.padding(bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { data.parts.forEach { PartCard(it, go) } }
                Entry(t[T.LinksTitle]) { go.open(Route.Links) }
            }
        }
        if (data.on) item {
            Section(t[T.NoticedTitle]) { if (data.insights.isEmpty()) Empty(t[T.CoachQuietTitle], t[T.CoachQuietBody]) }
        }
        rows(data.insights, { "${it.kind}${it.facts.hashCode()}" }) { insight ->
            InsightBlock(insight, onApprove = {
                val applied = core.coach.approve(insight)
                scope.launch { messages.showSnackbar(t[if (applied) T.DecisionApproved else T.ProposalOutdated]) }
            }) { core.coach.decline(insight) }
        }
        if (data.mayRemember) item {
            Section(t[T.CoachNotes], trailing = { Action(R.drawable.ic_add, "${t[T.Add]}: ${t[T.CoachNotes]}") { writing = true } }) {
                Quiet(t[T.CoachNotesBody])
                data.memories.forEach { memory ->
                    Row {
                        Column(Modifier.weight(1f)) { Line(memory.text, "", t.relative(core.store.now.dayOf(memory.createdAtMs)), onClick = { editing = memory }) }
                        Trash(memory.text) { core.coach.forget(memory.id) }
                    }
                }
                if (data.memories.isNotEmpty()) Flush({ clearing = true }) { Text(t[T.ForgetEverything], color = MaterialTheme.colorScheme.error) }
            }
        }
        if (data.decisions.isNotEmpty()) item {
            Section(t[T.Decisions]) {
                data.decisions.take(20).forEach { p -> Line(t.change(p.change), t[if (p.status == ProposalStatus.Approved) T.DecisionApproved else T.DecisionDeclined], p.decidedAtMs?.let { t.relative(core.store.now.dayOf(it)) }) }
            }
        }
    }
    if (writing) NameDialog(t[T.CoachNotes], "", { writing = false }) { core.coach.remember(it) }
    editing?.let { memory -> NameDialog(t[T.CoachNotes], memory.text, { editing = null }) { core.coach.editMemory(memory.copy(text = it)) } }
    if (clearing) Confirm(t[T.ForgetEverything], t[T.DiscardWorkoutBody], t[T.ForgetEverything], { clearing = false }) { core.coach.forgetEverything() }
}

private fun begin(core: AppCore, go: Navigator, routine: Routine?) {
    if (core.training.activeWorkout() == null && routine != null) core.training.start(routine, routine.name)
    go.open(if (core.training.activeWorkout() == null) Route.Training else Route.ActiveWorkout)
}

private fun colour(call: DayCall): Place = when (call) {
    DayCall.Busy, DayCall.Go, DayCall.Lighter, DayCall.Free, DayCall.Setup -> Place.Training
    DayCall.Done -> Place.Friends
    DayCall.Easy, DayCall.Rest, DayCall.Skipped -> Place.Sky
}

/** What the coach thinks of a night or an activity: a sign and a few words to see at a glance, and why in a few lines. */
@Composable
internal fun CoachSays(note: CoachNote, modifier: Modifier = Modifier) = Painted(Place.Night) {
    val ground = LocalGround.current
    val t = LocalTexts.current
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(ground.field).padding(24.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).background(ground.pop, CircleShape), Alignment.Center) {
                val sign = when (note.rating) { Rating.Good -> R.drawable.ic_thumb_up; Rating.Fair -> R.drawable.ic_trending_up; Rating.Poor -> R.drawable.ic_priority_high }
                Icon(painterResource(sign), null, Modifier.size(24.dp), ground.onPop)
            }
            Column(Modifier.weight(1f)) {
                Quiet(t[T.TabCoach])
                Headline(note.title, style = MaterialTheme.typography.headlineSmall)
            }
        }
        note.lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

/** What today asks for, why, and the button that goes with it. */
@Composable
private fun DayCard(day: DayAdvice, go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    Painted(colour(day.call)) {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(24.dp)) {
            Text(t[T.Today], style = MaterialTheme.typography.titleMedium)
            Headline(day.title, Modifier.padding(top = 4.dp, bottom = 8.dp), MaterialTheme.typography.headlineLarge)
            if (day.body.isNotEmpty()) Text(day.body, style = MaterialTheme.typography.bodyLarge)
            if (day.reasons.isNotEmpty()) Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(4.dp)) { day.reasons.forEach { Quiet(it) } }
            val routine = day.routine
            if (day.call !in setOf(DayCall.Done, DayCall.Easy, DayCall.Rest)) Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(10.dp)) {
                when (day.call) {
                    DayCall.Busy -> Go(t[T.Do_Continue], { go.open(Route.ActiveWorkout) })
                    DayCall.Go, DayCall.Free, DayCall.Lighter -> Go(t[T.Do_Start], { begin(core, go, routine) })
                    DayCall.Setup -> Go(t[T.MakePlan], { go.open(Route.Plan) })
                    else -> Unit
                }
                if (routine != null) when (day.call) {
                    DayCall.Go, DayCall.Lighter -> SoftButton({ core.training.skip(routine.id, today) }) { Text(t[T.Do_Skip]) }
                    DayCall.Skipped -> SoftButton({ core.training.unskip(routine.id, today) }) { Text(t[T.Do_Unskip]) }
                    else -> Unit
                }
            }
        }
    }
}

/**
 * A field for a question, questions that make sense now, and the answers with the newest first. With a [product]
 * everything is about that product.
 */
@Composable
internal fun Ask(suggestions: List<Topic>, go: Navigator, product: Product? = null) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val keyboard = LocalSoftwareKeyboardController.current
    var typed by rememberSaveable { mutableStateOf("") }
    fun kept() = core.talk.answers.filter { product == null || it.product?.code == product.code }
    var answers by remember(product?.code) { mutableStateOf(kept()) }
    var scanning by remember { mutableStateOf(false) }

    fun put(answer: CoachAnswer) {
        core.talk.keep(answer)
        answers = kept()
        keyboard?.hide()
    }

    fun send() {
        if (typed.isBlank()) return
        put(if (product == null) core.talk.ask(typed) else core.talk.product.ask(typed, product))
        typed = ""
    }
    if (product == null) Aloud { question ->
        val topic = Topic.entries.firstOrNull { it.name == question }
        (if (topic != null) core.talk.ask(topic) else core.talk.ask(question)).also(::put)
    }
    Section(t[if (product == null) T.AskTitle else T.ProductAskTitle]) {
        Field(
            typed, { typed = it.take(300) }, Modifier.fillMaxWidth(), placeholder = { Text(t[if (product == null) T.AskHint else T.ProductAskHint]) }, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions { send() }, trailingIcon = { Round(R.drawable.ic_send, t[T.AskSend], ::send, Modifier.padding(end = 4.dp), strong = typed.isNotBlank(), enabled = typed.isNotBlank()) },
        )
        Quiet(t[if (product == null) T.AskRules else T.ProductAskRules], Modifier.padding(top = 8.dp, bottom = 8.dp))
        if (product == null) {
            SoftButton({ scanning = true }, Modifier.padding(bottom = 8.dp)) {
                Glyph(R.drawable.ic_barcode_scanner)
                Text(t[T.ScanProduct], Modifier.padding(start = 8.dp))
            }
            remember { core.products.last() }?.let { last -> Entry(last.food.name, t[T.LastProduct]) { go.open(Route.Product(last.code)) } }
        }
        if (answers.isEmpty()) if (product == null) Topics(suggestions) { put(core.talk.ask(it)) } else Asks(core.talk.product.asks(product)) { put(core.talk.product.ask(it, product)) }
        Column(Modifier.animateContentSize(), Arrangement.spacedBy(10.dp)) {
            answers.forEachIndexed { index, answer -> key(System.identityHashCode(answer)) { AnswerBlock(answer, newest = index == 0, onPage = product != null, go, { ask, about -> put(core.talk.product.ask(ask, about)) }) { put(core.talk.ask(it)) } } }
        }
        if (answers.isNotEmpty()) Flush({ core.talk.clear(); answers = emptyList() }) { Text(t[T.AskClear]) }
    }
    if (scanning) ScannerDialog({ scanning = false }) { code ->
        scanning = false
        go.open(Route.Product(code))
    }
}

/** A question that somebody asked outside the app, by holding its icon or through the assistant of the phone, gets a spoken answer. */
@Composable
private fun Aloud(onQuestion: (String) -> CoachAnswer) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val question by News.question.collectAsStateWithLifecycle()
    var voice by remember { mutableStateOf<Voice?>(null) }
    LaunchedEffect(question) {
        val asked = question?.what ?: return@LaunchedEffect
        News.question.value = null
        val speaker = voice ?: Voice(context, t.language).also { voice = it }
        speaker.tell(core.talk.spoken(onQuestion(asked)))
    }
    DisposableEffect(Unit) { onDispose { voice?.close() } }
}

@Composable
private fun Asks(asks: List<ProductAsk>, onPick: (ProductAsk) -> Unit) {
    val t = LocalTexts.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        asks.forEach { ask -> SoftButton({ onPick(ask) }) { Text(t.of(ask)) } }
    }
}

@Composable
private fun Topics(topics: List<Topic>, onPick: (Topic) -> Unit) {
    val t = LocalTexts.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        topics.forEach { topic -> SoftButton({ onPick(topic) }) { Text(t.of(topic)) } }
    }
}

/** [onPage] is true on the page of the product itself, so there is no need to lead to it. */
@Composable
private fun AnswerBlock(answer: CoachAnswer, newest: Boolean, onPage: Boolean, go: Navigator, onAskProduct: (ProductAsk, Product) -> Unit, onAsk: (Topic) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var logged by remember { mutableStateOf(emptySet<Int>()) }
    Panel(Modifier.semantics { if (newest) liveRegion = LiveRegionMode.Polite }) {
        Text(answer.question, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        answer.lines.forEach { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge) }
        if (answer.modelled) Quiet(t[T.AskModel], Modifier.padding(top = 10.dp))
        if (answer.ideas.isNotEmpty()) Column(Modifier.padding(top = 8.dp)) {
            answer.ideas.forEachIndexed { index, idea ->
                val done = index in logged
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(idea.name, style = MaterialTheme.typography.titleMedium)
                        Quiet(listOfNotNull(t.kcal(idea.energyKcal), idea.proteinG?.let { "${t.number(it)} g ${t.within(t.of(Nutrient.Protein))}" }).joinToString(" · "))
                    }
                    Round(if (done) R.drawable.ic_check else R.drawable.ic_add, "${t[if (answer.day == null) if (done) T.Do_Logged else T.Do_LogIdea else if (done) T.ProductAdded else T.ProductTomorrow]}: ${idea.name}", {
                        core.nutrition.logIdea(idea, answer.meal, answer.day ?: core.store.now.today())
                        logged = logged + index
                    }, strong = !done, enabled = !done)
                }
            }
        }
        answer.menu?.let { menu -> MenuBlock(menu, go) { core.talk.keep(answer, it) } }
        answer.exercises.forEach { exercise -> Entry(exercise.name) { go.open(Route.ExerciseDetail(exercise.id)) } }
        answer.step?.let { step -> Button({ follow(step, core, go) }, Modifier.padding(top = 14.dp)) { Text(t.of(step)) } }
        answer.product?.let { product ->
            if (!onPage) Entry(product.food.name) { go.open(Route.Product(product.code)) }
            if (newest && answer.asks.isNotEmpty()) Column(Modifier.padding(top = 14.dp)) { Asks(answer.asks) { onAskProduct(it, product) } }
        }
        if (newest && answer.next.isNotEmpty()) Column(Modifier.padding(top = 14.dp)) { Topics(answer.next, onAsk) }
    }
}

private fun follow(step: CoachStep, core: AppCore, go: Navigator) = when (step) {
    CoachStep.Start, CoachStep.Continue -> begin(core, go, core.training.nextRoutine())
    CoachStep.Food -> go.open(Route.Food())
    CoachStep.Targets -> go.open(Route.Targets)
    CoachStep.Recovery -> go.open(Route.Recovery)
    CoachStep.Sleep -> go.open(Route.Sleep)
    CoachStep.CheckIn -> go.open(Route.CheckIn(core.store.now.today().toString()))
    CoachStep.Training -> go.open(Route.Training)
    CoachStep.Weight -> go.open(Route.MetricDetail(Metric.Weight.name))
    CoachStep.Links -> go.open(Route.Links)
    CoachStep.Permissions -> go.open(Route.Permissions)
}

/** One part of the analysis, in the colour of the part of the app that it opens. */
@Composable
private fun PartCard(part: CoachPart, go: Navigator) {
    val t = LocalTexts.current
    val key = "coach-${part.card}"
    Painted(part.card.place) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { go.open(place(part.card), key) }.grows(key).clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(horizontal = 24.dp, vertical = 20.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            Text(part.title, style = MaterialTheme.typography.titleMedium)
            Fitted(part.value, style = MaterialTheme.typography.headlineMedium)
            part.lines.forEach { Quiet(it) }
        }
    }
}

private fun place(card: HomeCard): Route = when (card) {
    HomeCard.Training -> Route.Training
    HomeCard.Nutrition -> Route.Food()
    HomeCard.Recovery -> Route.Recovery
    HomeCard.Sleep -> Route.Sleep
    HomeCard.Activity -> Route.Activities
    HomeCard.Weight -> Route.MetricDetail(Metric.Weight.name)
    else -> Route.Health
}

@Composable
private fun InsightBlock(insight: Insight, onApprove: () -> Unit, onDecline: () -> Unit) {
    val t = LocalTexts.current
    var why by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Headline(t.title(insight), style = MaterialTheme.typography.headlineMedium)
        Text(t.body(insight), style = MaterialTheme.typography.bodyLarge)
        insight.proposal?.let { change ->
            Panel(Modifier.padding(top = 4.dp)) {
                Quiet(t[T.ProposalTitle])
                Text(t.change(change), Modifier.padding(top = 4.dp, bottom = 14.dp), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onApprove) { Text(t[T.Approve]) }
                    SoftButton(onDecline) { Text(t[T.Decline]) }
                }
            }
        }
        if (why) insight.facts.forEach { Line(t.label(it), t.value(it)) }
        if (insight.facts.isNotEmpty()) Flush({ why = !why }) { Text(t[if (why) T.Close else T.WhyThis]) }
    }
}
