package app.cadans.android.ui.parts

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalGround

@Composable
private fun Pill(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, back: Color, ink: Color, inside: PaddingValues, content: @Composable RowScope.() -> Unit) {
    val ground = LocalGround.current
    CompositionLocalProvider(LocalContentColor provides if (enabled) ink else ground.quiet, LocalTextStyle provides MaterialTheme.typography.labelLarge) {
        Row(
            modifier.clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).background(if (enabled) back else ground.panel)
                .defaultMinSize(48.dp, 48.dp).padding(inside),
            Arrangement.Center, Alignment.CenterVertically, content,
        )
    }
}

private val roomy = PaddingValues(horizontal = 22.dp, vertical = 12.dp)

/** What most people came to do. */
@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    LocalGround.current.let { Pill(onClick, modifier, enabled, it.action, it.onAction, roomy, content) }

/** Everything else that can be done here. */
@Composable
fun SoftButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    LocalGround.current.let { Pill(onClick, modifier, enabled, it.panel, it.ink, roomy, content) }

/** Only words, for dialogs and at the end of a list. */
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Pill(onClick, modifier, enabled, Color.Transparent, LocalGround.current.ink, PaddingValues(horizontal = 14.dp, vertical = 10.dp), content)

/** A text button whose text lines up with the text around it. */
@Composable
fun Flush(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    TextButton(onClick, modifier.offset(x = (-14).dp), enabled, content)

/** The one big button of a screen: wide, with an arrow in the colour of the place. */
@Composable
fun Go(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, @DrawableRes icon: Int = R.drawable.ic_arrow_forward) {
    val ground = LocalGround.current
    Row(
        modifier.fillMaxWidth().clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).background(if (enabled) ground.action else ground.panel)
            .heightIn(min = 72.dp).padding(start = 28.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = if (enabled) ground.onAction else ground.quiet, style = MaterialTheme.typography.titleLarge)
        if (enabled) Box(Modifier.size(48.dp).background(if (ground.dark) ground.onAction else ground.field, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(24.dp), if (ground.dark) ground.action else ground.ink)
        }
    }
}

/** A round button with only an icon. [strong] is for the thing to do, the others stay back. */
@Composable
fun Round(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, strong: Boolean = false, enabled: Boolean = true) {
    val ground = LocalGround.current
    val back = if (strong && enabled) ground.action else ground.panel
    Box(modifier.size(48.dp).clip(CircleShape).clickable(enabled, label, role = Role.Button, onClick = onClick).background(back), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, Modifier.size(22.dp), if (!enabled) ground.outline else if (strong) ground.onAction else ground.ink)
    }
}

@Composable
fun Action(@DrawableRes icon: Int, label: String, onClick: () -> Unit) = Round(icon, label, onClick, Modifier.padding(start = 8.dp))

/** One of several. The chosen one is filled. */
@Composable
fun <V> Choices(options: List<V>, selected: (V) -> Boolean, name: (V) -> String, enabled: (V) -> Boolean = { true }, onPick: (V) -> Unit) {
    FlowRow(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> Choice(name(option), selected(option), enabled(option)) { onPick(option) } }
    }
}

@Composable
fun Choice(name: String, on: Boolean, enabled: Boolean = true, style: TextStyle = MaterialTheme.typography.labelLarge, onPick: () -> Unit) {
    val ground = LocalGround.current
    val back by animateColorAsState(if (on) ground.action else ground.panel, settle(), label = "choice")
    val ink by animateColorAsState(if (on) ground.onAction else if (enabled) ground.ink else ground.outline, settle(), label = "choice ink")
    Box(
        Modifier.clip(CircleShape).selectable(on, enabled = enabled, role = Role.Checkbox, onClick = onPick).background(back).defaultMinSize(48.dp, 48.dp).padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(name, color = ink, style = style) }
}
