package app.cadans.android.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import app.cadans.android.BuildConfig
import app.cadans.android.R
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.HealthReader
import app.cadans.android.platform.HealthWorker
import app.cadans.android.platform.Reminders
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDevice
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Label
import app.cadans.android.ui.onboarding.Pick
import app.cadans.android.ui.onboarding.Radio
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.TimePick
import app.cadans.android.ui.parts.clockOf
import app.cadans.android.ui.parts.openFirst
import app.cadans.android.ui.parts.rows
import app.cadans.app.Reminder
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Profile
import app.cadans.sync.Backup
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(go: Navigator) {
    val t = LocalTexts.current
    val device = LocalDevice.current
    val backupFails = live { it.autoBackup.state?.failing == true } == true
    val hasCloud = LocalCore.current.social != null
    val newer = live { listOfNotNull(it.updates.newer()) }?.firstOrNull()
    var picking by remember { mutableStateOf<T?>(null) }
    val themes = listOf("" to t[T.ThemeSystem], "light" to t[T.ThemeLight], "dark" to t[T.ThemeDark])
    val languages = listOf("" to t[T.LanguageSystem]) + Texts.SUPPORTED.map { it to Texts.ownNames.getValue(it) }
    Screen(t[T.Settings], go::back) {
        if (newer != null) item { UpdateCard(newer, Modifier.padding(bottom = 14.dp)) { go.open(Route.Updates) } }
        item {
            Entry(t[T.ProfileAndGoals], icon = R.drawable.ic_person) { go.open(Route.ProfileSettings) }
            Entry(t[T.CoachPermissions], icon = R.drawable.ic_lightbulb) { go.open(Route.Permissions) }
            Entry(t[T.AvoidTitle], icon = R.drawable.ic_restaurant) { go.open(Route.Avoid) }
            Entry(t[T.Reminders], icon = R.drawable.ic_notifications) { go.open(Route.Reminders) }
            Entry(t[T.HealthData], icon = R.drawable.ic_monitor_heart) { go.open(Route.HealthData) }
            Rule()
            Entry(t[T.LanguageLabel], languages.first { it.first == device.language }.second, R.drawable.ic_language) { picking = T.LanguageLabel }
            Entry(t[T.Appearance], themes.first { it.first == device.theme }.second, R.drawable.ic_palette) { picking = T.Appearance }
            LockSwitch()
            Rule()
            Entry(t[T.Account], icon = R.drawable.ic_cloud) { go.open(Route.Account) }
            if (hasCloud) Entry(t[T.Friends], icon = R.drawable.ic_group) { go.open(Route.Friends) }
            Entry(t[T.BackupTitle], t[T.AutoBackupFailsShort].takeIf { backupFails }, icon = R.drawable.ic_backup) { go.open(Route.Backup) }
            Entry(t[T.Trash], icon = R.drawable.ic_delete) { go.open(Route.Trash) }
            Rule()
            Entry(t[T.FeedbackTitle], icon = R.drawable.ic_thumb_up) { go.open(Route.Feedback) }
            Entry(t[T.Updates], if (newer == null) null else t.with(T.UpdateReady, newer.name), R.drawable.ic_autorenew) { go.open(Route.Updates) }
            Entry(t[T.About], icon = R.drawable.ic_info) { go.open(Route.About) }
            DeveloperSection(go)
        }
    }
    picking?.let { what ->
        val options = if (what == T.Appearance) themes else languages
        val now = if (what == T.Appearance) device.theme else device.language
        AlertDialog(
            onDismissRequest = { picking = null },
            confirmButton = { TextButton({ picking = null }) { Text(t[T.Close]) } },
            title = { Text(t[what]) },
            text = {
                Column(Modifier.selectableGroup()) {
                    options.forEach { (value, name) -> Radio(name, value == now) { if (what == T.Appearance) device.theme = value else device.language = value; picking = null } }
                }
            },
        )
    }
}

@Composable
fun ProfileScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var profile by remember { mutableStateOf(core.profiles.profile()) }
    val p = profile ?: return
    val minor = p.ageBandOn(core.store.now.today()).isMinor
    var height by remember { mutableStateOf(p.heightCm?.let { t.number(it, 1) } ?: "") }

    fun save(new: Profile) {
        profile = new
        core.profiles.save(new)
    }
    Screen(t[T.ProfileAndGoals], go::back) {
        item {
            Field(p.displayName, { save(p.copy(displayName = it.take(40))) }, Modifier.fillMaxWidth(), label = { Text("${t[T.NameLabel]} (${t[T.Optional]})") }, singleLine = true)
            Label(T.GoalsTitle)
            Quiet(t[T.GoalsBody])
        }
        val goals = GoalType.entries.filter { it != GoalType.LoseFat || !minor }
        rows(goals, { it }) { goal ->
            val rank = p.goals.indexOfFirst { it.type == goal }
            Pick(t.of(goal), rank >= 0, mark = if (rank >= 0) "${rank + 1}" else null) {
                val next = if (rank >= 0) p.goals.filter { it.type != goal } else p.goals + Goal(goal)
                if (next.isNotEmpty()) save(p.copy(goals = next))
            }
        }
        item {
            Label(T.ScheduleTitle)
            Stepper(t[T.DaysPerWeek], p.trainingDaysPerWeek, 1..6) { save(p.copy(trainingDaysPerWeek = it)) }
            Stepper(t[T.MinutesPerSession], p.sessionMinutes, 20..120, 10) { save(p.copy(sessionMinutes = it)) }
            Label(T.ExperienceTitle)
            Column(Modifier.selectableGroup()) { Experience.entries.forEach { Radio(t.of(it), p.experience == it) { save(p.copy(experience = it)) } } }
            Label(T.EquipmentTitle)
            Choices(Equipment.entries, { it in p.equipment }, t::of) { save(p.copy(equipment = if (it in p.equipment) p.equipment - it else p.equipment + it)) }
            Label(T.ActivitiesTitle)
            Choices(ActivityType.entries.filter { it != ActivityType.Other }, { it in p.activities }, t::of) { save(p.copy(activities = if (it in p.activities) p.activities - it else p.activities + it)) }
        }
        if (!minor) item {
            Label(T.BodyTitle)
            val value = t.parse(height)
            NumberField(t[T.Height], height, { height = it; t.parse(it)?.takeIf { v -> v in 100.0..250.0 }?.let { v -> save(p.copy(heightCm = v)) } }, Modifier.fillMaxWidth(), "cm", error = t[T.CheckNumber].takeIf { value != null && value !in 100.0..250.0 }, last = true)
            Label(T.EnergySexLabel)
            Choices(EnergySex.entries, { it == p.energySex }, t::of) { save(p.copy(energySex = it)) }
            Label(T.ActivityLevelLabel)
            Column(Modifier.selectableGroup()) { ActivityLevel.entries.forEach { Radio(t.of(it), p.activityLevel == it) { save(p.copy(activityLevel = it)) } } }
            Toggle(t[T.PregnantLabel], null, p.pregnantOrNursing) { save(p.copy(pregnantOrNursing = !p.pregnantOrNursing)) }
        }
    }
}

@Composable
fun PermissionsScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val granted = live { it.profiles.consents().granted }
    var online by remember { mutableStateOf(core.products.online) }
    Screen(t[T.CoachPermissions], go::back) {
        if (granted == null) return@Screen
        val all = granted.size == CoachPermission.entries.size
        item {
            Quiet(t[T.CoachBody], Modifier.padding(bottom = 8.dp))
            SoftButton({ core.profiles.setPermissions(!all) }, Modifier.padding(bottom = 8.dp)) { Text(t[if (all) T.AllOff else T.AllOn]) }
        }
        rows(CoachPermission.entries, { it }) { permission -> Toggle(t.of(permission), t.about(permission), permission in granted) { core.profiles.setPermission(permission, permission !in granted) } }
        item {
            Toggle(t[T.ProductOnlineSwitch], t[T.ProductOnlineBody], online) {
                online = !online
                core.products.online = online
            }
        }
    }
}

/** One reminder that can be switched on from another screen. The phone asks for permission when that is still needed. */
class ReminderSwitch(val on: Boolean, val minute: Int, val set: (on: Boolean, then: () -> Unit) -> Unit)

@Composable
fun rememberReminderSwitch(kind: Reminder): ReminderSwitch {
    val core = LocalCore.current
    val context = LocalContext.current
    var after by remember { mutableStateOf<() -> Unit>({}) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { after() }
    return remember {
        val time = core.reminders.time(kind)
        val minute = time ?: core.reminders.suggested(kind)
        ReminderSwitch(time != null, minute) { on, then ->
            core.reminders.set(kind, minute.takeIf { on })
            Reminders.schedule(context, core)
            after = then
            if (on && Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else then()
        }
    }
}

@Composable
fun RemindersScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    var times by remember { mutableStateOf(Reminder.entries.associateWith { core.reminders.time(it) }) }
    var picking by remember { mutableStateOf<Reminder?>(null) }
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

    fun set(kind: Reminder, minute: Int?) {
        core.reminders.set(kind, minute)
        times = times + (kind to minute)
        Reminders.schedule(context, core)
        if (minute != null && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    Screen(t[T.Reminders], go::back) {
        item { Quiet(t[T.RemindersBody], Modifier.padding(bottom = 8.dp)) }
        rows(Reminder.entries, { it }) { kind ->
            val time = times[kind]
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (time != null) TextButton({ picking = kind }) { Text(clockOf(time), style = MaterialTheme.typography.titleMedium) }
                Column(Modifier.weight(1f)) { Toggle(t.of(kind), null, time != null) { set(kind, if (time == null) core.reminders.suggested(kind) else null) } }
            }
        }
        if (!allowed && times.values.any { it != null }) item {
            Column(Modifier.padding(top = 12.dp)) {
                Text(t[T.NotificationsOff], color = MaterialTheme.colorScheme.error)
                Flush({ context.openFirst(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text(t[T.OpenSettings]) }
            }
        }
    }
    picking?.let { kind -> TimePick(times[kind] ?: kind.defaultMinute, { picking = null }) { set(kind, it) } }
}

/** Asks permission and reads what was allowed. Shows the result in place. */
@Composable
fun HealthConnectButton() {
    val core = LocalCore.current
    val t = LocalTexts.current
    val device = LocalDevice.current
    val context = LocalContext.current
    val reader = remember { HealthReader(context, core.store.now) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var older by remember { mutableStateOf(false) }
    var closed by remember { mutableStateOf<Boolean?>(null) }

    suspend fun look() {
        older = device.healthConnected && reader.couldReadMore()
        closed = if (device.healthConnected) reader.readsWhenClosed() else null
    }

    fun read() {
        scope.launch {
            busy = true
            message = try {
                val count = withContext(Dispatchers.IO) { reader.update(core) }
                if (count == 0) t[T.HealthNothingNew] else t.with(T.HealthImported, count)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Health Connect can be busy, updating or without permission. Trying again is always safe.
                t[T.HealthUnavailable]
            }
            look()
            busy = false
        }
    }
    LaunchedEffect(Unit) { look() }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        device.healthConnected = granted.isNotEmpty()
        scope.launch { HealthWorker.schedule(context) }
        if (granted.isNotEmpty()) read()
    }
    Column {
        when (reader.status) {
            HealthReader.Status.Unavailable -> Quiet(t[T.HealthUnavailable])
            HealthReader.Status.NeedsUpdate -> Button({ context.openFirst(Intent(Intent.ACTION_VIEW, "market://details?id=$HEALTH_CONNECT".toUri()), Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT".toUri())) }) { Text(t[T.ConnectHealthConnect]) }
            HealthReader.Status.Ready -> Button({ if (device.healthConnected) read() else ask.launch(reader.wanted()) }, enabled = !busy) {
                Text(t[if (busy) T.Loading else if (device.healthConnected) T.HealthImportNow else T.ConnectHealthConnect])
            }
        }
        if (older) SoftButton({ ask.launch(reader.wanted()) }, Modifier.padding(top = 8.dp), enabled = !busy) { Text(t[T.HealthOlder]) }
        if (closed == false) SoftButton({ ask.launch(reader.wanted()) }, Modifier.padding(top = 8.dp), enabled = !busy) { Text(t[T.HealthWhenClosed]) }
        message?.let { Text(it, Modifier.padding(top = 8.dp)) }
        if (device.healthConnected) HealthRhythm(if (closed == true) t[T.HealthEveryHour] else null, remember(busy) { DevicePreferences(context).healthReadAt })
        Quiet(t[T.HealthReadOnly], Modifier.padding(top = 8.dp))
    }
}

/** When the app reads by itself, and when it last did. */
@Composable
fun HealthRhythm(more: String?, readAt: Long) {
    val t = LocalTexts.current
    Quiet(listOfNotNull(t[T.HealthByItself], more).joinToString(" "), Modifier.padding(top = 8.dp))
    if (readAt > 0) Quiet(t.lastRead(readAt), Modifier.padding(top = 8.dp))
}

@Composable
fun HealthDataScreen(go: Navigator) {
    val t = LocalTexts.current
    val device = LocalDevice.current
    val context = LocalContext.current
    Screen(t[T.HealthData], go::back) {
        item {
            if (device.healthConnected) Line("Health Connect", t[T.HealthConnected], onClick = { context.openFirst(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) })
            HealthConnectButton()
        }
        item {
            Column(Modifier.padding(top = 20.dp)) {
                Toggle(t[T.MapSetting], t[T.MapAskOsm], device.showsMaps) { device.showsMaps = !device.showsMaps }
            }
        }
    }
}

@Composable
fun TrashScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val items = live { it.trash.items() }
    // With large letters there is no room left for the name next to the button.
    val large = LocalDensity.current.fontScale > 1.3f
    Screen(t[T.Trash], go::back) {
        if (items == null) return@Screen
        item { Quiet(t[if (items.isEmpty()) T.TrashEmpty else T.TrashBody], Modifier.padding(bottom = 8.dp)) }
        rows(items, { "${it.collection}/${it.id}" }) { entry ->
            val back = @Composable { TextButton({ core.trash.restore(entry) }) { Text(t[T.Restore]) } }
            Entry(entry.title, "${entry.kind} · ${t.relative(core.store.now.dayOf(entry.deletedAtMs))}", trailing = { if (!large) back() }) { core.trash.restore(entry) }
            if (large) back()
        }
    }
}

private class Source(val name: String, val licence: String, val url: String)

private val sources = listOf(
    Source("Open Food Facts", "ODbL 1.0", "https://world.openfoodfacts.org/"),
    Source("USDA FoodData Central", "CC0 1.0", "https://fdc.nal.usda.gov/"),
    Source("Free Exercise DB", "Unlicense", "https://github.com/yuhonas/free-exercise-db"),
    Source("Funnel Display", "SIL OFL 1.1", "https://github.com/Dicotype/Funnel"),
    Source("Material Symbols", "Apache 2.0", "https://github.com/google/material-design-icons"),
    Source("ZXing, ZXing-C++", "Apache 2.0", "https://github.com/zxing-cpp/zxing-cpp"),
    Source("BlazePose, LiteRT", "Apache 2.0", "https://ai.google.dev/edge/mediapipe/solutions/vision/pose_landmarker"),
    Source("SigLIP 2", "Apache 2.0", "https://github.com/google-research/big_vision"),
    Source("Nutrition5k", "CC BY 4.0", "https://github.com/google-research-datasets/Nutrition5k"),
    Source("Open Images", "CC BY 4.0, CC BY 2.0", "https://storage.googleapis.com/openimages/web/index.html"),
    Source("OpenStreetMap", "ODbL 1.0", "https://www.openstreetmap.org/copyright"),
    Source("Jetpack, Kotlin, Ktor, SQLDelight", "Apache 2.0", "https://github.com/Seperatebugle21/Cadans"),
)

@Composable
fun AboutScreen(go: Navigator) {
    val t = LocalTexts.current
    val links = LocalUriHandler.current
    Screen(t[T.About], go::back) {
        item {
            Quiet(t.with(T.VersionLabel, BuildConfig.VERSION_NAME))
            Section(t[T.DataAndPrivacy]) { Text(t[T.PrivacyBody]) }
            Text(t[T.NotMedical])
            Section(t[T.SourcesAndLicences]) {
                Quiet(t[T.FoodAttribution])
                sources.forEach { source -> Entry(source.name, source.licence) { links.openUri(source.url) } }
            }
        }
    }
}

private const val HEALTH_CONNECT = "com.google.android.apps.healthdata"
