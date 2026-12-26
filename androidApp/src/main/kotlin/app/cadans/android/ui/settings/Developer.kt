package app.cadans.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.platform.News
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.food.FoodForm
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.rows
import app.cadans.android.ui.social.Media
import app.cadans.android.ui.social.NotifyToggle
import app.cadans.android.ui.social.Problem
import app.cadans.android.ui.social.Requests
import app.cadans.android.ui.social.rememberRequests
import app.cadans.app.AdminBook
import app.cadans.app.SocialBook
import app.cadans.app.Trouble
import app.cadans.social.AskedProduct
import app.cadans.social.DecisionKind
import app.cadans.social.Member
import app.cadans.social.OpenAppeal
import app.cadans.social.OpenFeedback
import app.cadans.social.OpenReport
import app.cadans.sync.CloudException
import app.cadans.text.T

/** Where the notification about what waits leads. */
@Composable
fun DeveloperScreen(go: Navigator) = Screen(LocalTexts.current[T.Developer], go::back) { item { DeveloperSection(go, titled = false) } }

/** At the bottom of the settings, and only for who runs the app. The server checks that again at every request. */
@Composable
fun DeveloperSection(go: Navigator, titled: Boolean = true) {
    val core = LocalCore.current
    val social = core.social ?: return
    val admin = core.admin ?: return
    val t = LocalTexts.current
    val known by social.state.collectAsStateWithLifecycle()
    val waiting by admin.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(known?.moderator) {
        try {
            social.look()
            if (admin.allowed && admin.ready) admin.refresh()
        } catch (_: CloudException) {
            // The pages themselves say what is wrong.
        }
        // Who sees this section has seen what waits.
        admin.looked()
        News.clear(context, News.Goal.Desk)
    }
    if (!admin.allowed) return
    fun open(count: Int?) = count?.takeIf { it > 0 }?.let { t.with(T.AdminOpen, it) }
    val desk = remember(known, waiting) { admin.waiting() }
    val list: @Composable ColumnScope.() -> Unit = list@{
        desk?.problems?.forEach { Text(t.of(it), Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.error) }
        if (!admin.ready) return@list
        Entry(t[T.AdminReports], open(waiting?.let { it.reports.size + it.appeals.size }), R.drawable.ic_flag) { go.open(Route.AdminReports) }
        Entry(t[T.AdminFeedback], open(waiting?.feedback?.size), R.drawable.ic_chat_bubble) { go.open(Route.AdminFeedback) }
        Entry(t[T.AdminProducts], open(desk?.products), R.drawable.ic_barcode_scanner) { go.open(Route.AdminProducts) }
        Entry(t[T.AdminPeople], icon = R.drawable.ic_group) { go.open(Route.AdminPeople) }
        Entry(t[T.AdminLetIn], icon = R.drawable.ic_lock) { go.open(Route.AdminLetIn) }
        Entry(t[T.AdminServer], icon = R.drawable.ic_cloud) { go.open(Route.AdminServer) }
        NotifyToggle(t[T.AdminNotify], t.with(T.AdminNotifyBody, AdminBook.AGAIN_HOURS), admin::notifies)
    }
    if (titled) Section(t[T.Developer], content = list) else Column(content = list)
}

@Composable
fun AdminReportsScreen(go: Navigator) {
    val core = LocalCore.current
    val admin = core.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    val state by admin.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { requests.run { admin.refresh() } }
    Screen(t[T.AdminReports], go::back) {
        item { Problem(requests) }
        val open = state ?: return@Screen
        if (open.reports.isEmpty()) item { Quiet(t[T.AdminReportsNone]) }
        items(open.reports.size, { "report${open.reports[it].id}" }) { ReportCard(admin, checkNotNull(core.social), open.reports[it], requests) }
        if (open.appeals.isNotEmpty()) item { Section(t[T.AdminAppeals]) { } }
        items(open.appeals.size, { "appeal${open.appeals[it].id}" }) { AppealCard(admin, checkNotNull(core.social), open.appeals[it], requests) }
    }
}

@Composable
private fun ReportCard(admin: AdminBook, social: SocialBook, report: OpenReport, requests: Requests) {
    val t = LocalTexts.current
    var chosen by remember(report.id) { mutableStateOf<DecisionKind?>(null) }
    Panel(Modifier.padding(vertical = 6.dp)) {
        Text(report.name, style = MaterialTheme.typography.titleMedium)
        Quiet("${t.of(report.reason)} · ${t.moment(report.at)}")
        report.nameNow?.let { if (it != report.name) Quiet(t.with(T.AdminNameNow, it)) }
        Reported(social, report.quote, report.media, report.video)
        if (report.note.isNotEmpty()) Quiet(report.note)
        if (report.minor) Text(t[T.AdminMinor], Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
        if (report.earlier > 0 || report.decisions > 0) Quiet(t.with(T.AdminEarlier, report.earlier, report.decisions))
        if (report.gone) Quiet(t[T.AdminGone])
        val kind = chosen
        if (kind != null) {
            Decide(kind, requests, { chosen = null }) { reason, days -> admin.decide(report.id, kind, reason, days) }
        } else FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            report.choices.forEach { choice ->
                if (choice == DecisionKind.Removal) Button({ chosen = choice }, enabled = !requests.busy) { Text(t.choice(choice)) }
                else SoftButton({ chosen = choice }, enabled = !requests.busy) { Text(t.choice(choice)) }
            }
            SoftButton({ requests.run { admin.decide(report.id, null, "", 0) } }, enabled = !requests.busy) { Text(t[T.AdminNothingWrong]) }
        }
    }
}

/** The text or picture that it is about, as it was at that moment. */
@Composable
private fun Reported(social: SocialBook, quote: String?, media: String?, video: Boolean) {
    val t = LocalTexts.current
    if (!quote.isNullOrEmpty()) Text("“$quote”", Modifier.padding(vertical = 8.dp))
    if (media != null) Media(social, media, video, null, null, t[if (video) T.VideoPlay else T.PostPhoto], Modifier.padding(vertical = 8.dp))
}

/** The person who it is about reads the reason, so it can be changed before it goes. */
@Composable
private fun Decide(kind: DecisionKind, requests: Requests, onCancel: () -> Unit, send: suspend (String, Int) -> Unit) {
    val t = LocalTexts.current
    var reason by rememberSaveable(kind) { mutableStateOf(t.reason(kind)) }
    var days by rememberSaveable(kind) { mutableStateOf(7) }
    Column(Modifier.padding(top = 12.dp)) {
        if (kind == DecisionKind.Suspension) Stepper(t[T.AdminDays], days, 1..365) { days = it }
        Reason(reason, t[T.AdminReason]) { reason = it }
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Button({ requests.run { send(reason, days); onCancel() } }, enabled = !requests.busy && reason.trim().length >= AdminBook.SHORTEST_REASON) { Text(t.choice(kind)) }
            SoftButton(onCancel) { Text(t[T.Cancel]) }
        }
    }
}

@Composable
private fun Reason(text: String, label: String, onChange: (String) -> Unit) {
    val t = LocalTexts.current
    val short = text.trim().length < AdminBook.SHORTEST_REASON
    Field(text, { onChange(it.take(1000)) }, Modifier.fillMaxWidth(), label = { Text(label) }, minLines = 3)
    if (short) Quiet(t.with(T.AdminShort, AdminBook.SHORTEST_REASON), Modifier.padding(top = 4.dp))
}

@Composable
private fun AppealCard(admin: AdminBook, social: SocialBook, appeal: OpenAppeal, requests: Requests) {
    val t = LocalTexts.current
    var answer by rememberSaveable(appeal.id) { mutableStateOf("") }
    Panel(Modifier.padding(vertical = 6.dp)) {
        Text(t.of(appeal.kind), style = MaterialTheme.typography.titleMedium)
        Quiet(t.moment(appeal.at))
        Quiet(t.with(T.DecisionReason, appeal.reason))
        Reported(social, appeal.quote, appeal.media, appeal.video)
        Text(appeal.appeal, Modifier.padding(vertical = 8.dp))
        Reason(answer, t[T.AdminAnswer]) { answer = it }
        val ready = !requests.busy && answer.trim().length >= AdminBook.SHORTEST_REASON
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            SoftButton({ requests.run { admin.answer(appeal.id, false, answer) } }, enabled = ready) { Text(t[T.AdminStands]) }
            SoftButton({ requests.run { admin.answer(appeal.id, true, answer) } }, enabled = ready) { Text(t[T.AdminTakeBack]) }
        }
    }
}

@Composable
fun AdminFeedbackScreen(go: Navigator) {
    val admin = LocalCore.current.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    val state by admin.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { requests.run { admin.refresh() } }
    Screen(t[T.AdminFeedback], go::back) {
        item { Problem(requests) }
        val open = state?.feedback ?: return@Screen
        if (open.isEmpty()) item { Quiet(t[T.AdminFeedbackNone]) }
        items(open.size, { open[it].id }) { FeedbackCard(admin, open[it], requests) }
    }
}

@Composable
private fun FeedbackCard(admin: AdminBook, feedback: OpenFeedback, requests: Requests) {
    val t = LocalTexts.current
    val links = LocalUriHandler.current
    Panel(Modifier.padding(vertical = 6.dp)) {
        val trouble = remember(feedback) { Trouble.ofMessage(feedback.message, feedback.about) }
        Text(if (trouble == null) t.of(feedback.kind) else t.title(trouble), style = MaterialTheme.typography.titleMedium)
        Quiet(t.moment(feedback.at))
        if (trouble == null) Text(feedback.message, Modifier.padding(vertical = 8.dp)) else TroubleLines(trouble)
        Quiet(feedback.about)
        val email = feedback.email
        if (email != null) Quiet(email)
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            if (email != null) SoftButton({ links.openUri("mailto:$email?subject=Cadans") }) { Text(t[T.AdminMail]) }
            SoftButton({ requests.run { admin.close(feedback.id) } }, enabled = !requests.busy) { Text(t[T.Done]) }
        }
    }
}

/** A fault that a phone sent: which error, on which page, and where in the code. */
@Composable
private fun TroubleLines(trouble: Trouble) = Column(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(6.dp)) {
    Text(listOfNotNull(trouble.what, trouble.place).joinToString(" · "))
    if (trouble.lines.isNotEmpty()) Text(trouble.lines.joinToString("\n"), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
}

/** What people typed over from a label. An admin compares it, corrects it where needed, and then everybody finds it. */
@Composable
fun AdminProductsScreen(go: Navigator) {
    val core = LocalCore.current
    val admin = core.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var open by remember { mutableStateOf<List<AskedProduct>?>(null) }
    var changing by remember { mutableStateOf<AskedProduct?>(null) }
    fun settle(action: suspend () -> Unit) = requests.run {
        action()
        open = admin.products()
        // The own phone then finds it at once.
        core.products.keepUp()
    }
    LaunchedEffect(Unit) { requests.run { open = admin.products() } }
    Screen(t[T.AdminProducts], go::back) {
        item { Quiet(t[T.AdminProductsBody], Modifier.padding(bottom = 10.dp)) }
        item { Problem(requests) }
        val products = open ?: return@Screen
        if (products.isEmpty()) item { Quiet(t[T.AdminProductsNone]) }
        items(products.size, { products[it].id }) { index ->
            val product = products[index]
            ProductCard(product, !requests.busy, onChange = { changing = product }, onRefuse = { settle { admin.refuse(product) } }) {
                settle { admin.approve(product, product.name, product.brand, product.nutrients, product.serving) }
            }
        }
    }
    changing?.let { product ->
        FoodForm(t[T.AdminApprove], product.code, full = true, { changing = null }, product.food) { typed ->
            changing = null
            settle { admin.approve(product, typed.name, typed.brand, typed.nutrients, typed.serving) }
        }
    }
}

@Composable
private fun ProductCard(product: AskedProduct, free: Boolean, onChange: () -> Unit, onRefuse: () -> Unit, onApprove: () -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.padding(vertical = 6.dp)) {
        Text(product.name, style = MaterialTheme.typography.titleMedium)
        Quiet(listOfNotNull(product.brand, product.code, t.moment(product.at)).joinToString(" · "), Modifier.padding(bottom = 6.dp))
        product.nutrients.amounts.forEach { (nutrient, amount) -> Line(t.of(nutrient), "${t.number(amount, 1)} ${nutrient.unit}") }
        product.serving?.let { Line(t[T.ServingWeight], "${t.number(it, 1)} g") }
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Button(onApprove, enabled = free) { Text(t[T.AdminApprove]) }
            SoftButton(onChange, enabled = free) { Text(t[T.Edit]) }
            SoftButton(onRefuse, enabled = free) { Text(t[T.AdminRefuse]) }
        }
    }
}

@Composable
fun AdminPeopleScreen(go: Navigator) {
    val admin = LocalCore.current.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var search by rememberSaveable { mutableStateOf("") }
    var people by remember { mutableStateOf<List<Member>?>(null) }
    var more by remember { mutableStateOf(false) }
    fun load(next: Boolean) = requests.run {
        val before = people.orEmpty().takeIf { next }.orEmpty()
        val page = admin.people(search, before.size)
        more = page.size == PAGE
        people = (before + page).distinctBy { it.id }
    }
    LaunchedEffect(Unit) { load(next = false) }
    Screen(t[T.AdminPeople], go::back) {
        item {
            Field(search, { search = it }, Modifier.fillMaxWidth(), label = { Text(t[T.AdminSearch]) }, singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search), keyboardActions = KeyboardActions { load(next = false) })
            SoftButton({ load(next = false) }, Modifier.padding(vertical = 8.dp), enabled = !requests.busy) { Text(t[T.Search]) }
            Problem(requests)
            if (people?.isEmpty() == true) Quiet(t[T.AdminPeopleNone])
        }
        rows(people.orEmpty(), { it.id }) { member -> Entry(t.name(member), t.about(member)) { go.open(Route.AdminPerson(member.id)) } }
        if (more) item { Flush({ load(next = true) }, enabled = !requests.busy) { Text(t[T.More]) } }
        item { Quiet(t[T.AdminCannotSee], Modifier.padding(top = 16.dp)) }
    }
}

@Composable
fun AdminPersonScreen(go: Navigator, id: String) {
    val admin = LocalCore.current.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var member by remember { mutableStateOf(admin.known(id)) }
    var pausing by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { requests.run { member = admin.person(id) } }
    val person = member
    Screen(person?.let(t::name) ?: t[T.AdminPeople], go::back) {
        item { Problem(requests) }
        if (person == null) return@Screen
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (person.name != null) person.email?.let { Text(it) }
                t.notes(person).forEach { Quiet(it) }
            }
            Column(Modifier.padding(vertical = 12.dp)) { t.facts(person).forEach { (label, value) -> Line(label, value); Rule() } }
            said?.let { Text(it, Modifier.padding(bottom = 12.dp)) }
        }
        if (person.locked && !admin.isMe(person)) item { LetIn(admin, person, requests) { member = it } }
        item {
            FlowRow(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                if (!person.confirmed) SoftButton({ confirming = true }, enabled = !requests.busy) { Text(t[T.AdminConfirm]) }
                if (person.hasPassword) SoftButton({ requests.run { admin.mailPassword(person); said = t.with(T.AdminPasswordSent, person.email.orEmpty()) } }, enabled = !requests.busy) { Text(t[T.AdminPassword]) }
                if (person.paused != null) SoftButton({ requests.run { member = admin.resume(person) } }, enabled = !requests.busy) { Text(t[T.AdminResume]) }
                else if (person.name != null && !person.helper && !pausing) SoftButton({ pausing = true }) { Text(t.choice(DecisionKind.Suspension)) }
            }
            if (pausing) Decide(DecisionKind.Suspension, requests, { pausing = false }) { reason, days -> member = admin.pause(person, reason, days) }
            Quiet(t[T.AdminCannotSee], Modifier.padding(top = 20.dp))
        }
    }
    if (confirming && person != null) Confirm(t[T.AdminConfirm], t[T.AdminConfirmBody], t[T.AdminConfirm], { confirming = false }) { requests.run { member = admin.confirm(person) } }
}

/** The way back for somebody without a code. First it says who it is, and what is lost. */
@Composable
private fun LetIn(admin: AdminBook, member: Member, requests: Requests, onDone: (Member) -> Unit) {
    val t = LocalTexts.current
    var asking by remember { mutableStateOf(false) }
    Quiet(t[T.AdminLetInBody])
    Button({ asking = true }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), enabled = !requests.busy) { Text(t[T.AdminLetInGo]) }
    if (asking) Confirm(t[T.AdminLetInGo], t.with(if (member.kept) T.AdminLetInMail else T.AdminLetInSure, t.name(member)), t[T.AdminLetInGo], { asking = false }) { requests.run { onDone(admin.letIn(member)) } }
}

@Composable
fun AdminLetInScreen(go: Navigator) {
    val admin = LocalCore.current.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var email by rememberSaveable { mutableStateOf("") }
    var member by remember { mutableStateOf<Member?>(null) }
    var said by remember { mutableStateOf<String?>(null) }
    fun look() = requests.run {
        said = null
        member = null
        member = admin.find(email)
        if (member == null) said = t[T.AdminLetInNobody]
    }
    Screen(t[T.AdminLetIn], go::back) {
        item {
            Text(t[T.AdminLetInBody], Modifier.padding(bottom = 12.dp))
            Field(email, { email = it.trim() }, Modifier.fillMaxWidth(), label = { Text(t[T.Email]) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Search), keyboardActions = KeyboardActions { look() })
            SoftButton({ look() }, Modifier.padding(top = 12.dp), enabled = !requests.busy && '@' in email) { Text(t[T.Search]) }
            Problem(requests)
            said?.let { Text(it, Modifier.padding(top = 16.dp)) }
        }
        val found = member ?: return@Screen
        item {
            Panel(Modifier.padding(top = 16.dp)) {
                Text(t.name(found), style = MaterialTheme.typography.titleMedium)
                Quiet(t.about(found), Modifier.padding(bottom = 12.dp))
                if (admin.isMe(found)) Text(t[T.AdminLetInSelf])
                else if (!found.locked) Text(t.with(T.AdminLetInFree, t.name(found)))
                else LetIn(admin, found, requests) {
                    member = null
                    said = t.with(T.AdminLetInDone, t.name(it))
                }
            }
        }
    }
}

@Composable
fun AdminServerScreen(go: Navigator) {
    val admin = LocalCore.current.admin ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    val state by admin.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { requests.run { admin.refresh() } }
    Screen(t[T.AdminServer], go::back) {
        item { Problem(requests) }
        val numbers = state?.numbers ?: return@Screen
        rows(t.numbers(numbers)) { (label, value) -> Line(label, value) }
        item { Quiet(t[T.AdminCannotSee], Modifier.padding(top = 16.dp)) }
    }
}

/** As many people as the server sends at once. */
private const val PAGE = 50
