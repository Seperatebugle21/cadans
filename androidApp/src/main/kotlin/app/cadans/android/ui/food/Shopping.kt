package app.cadans.android.ui.food

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Tick
import app.cadans.text.T

@Composable
fun ShoppingScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val list = live { it.nutrition.shoppingList() }
    Screen(
        t[T.ShoppingList],
        go::back,
        actions = {
            if (list.orEmpty().any { !it.bought }) Action(R.drawable.ic_share, t[T.Share]) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.shoppingText(list.orEmpty()))
                context.startActivity(Intent.createChooser(send, t[T.ShoppingList]))
            }
        },
    ) {
        if (list == null) return@Screen
        if (list.isEmpty()) item { Empty(null, t[T.ShoppingEmpty], t[T.TabFood], go::back) }
        items(list.size) { index ->
            val item = list[index]
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(item.bought, role = Role.Checkbox) { core.nutrition.setBought(item, it) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tick(item.bought)
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Text(item.food.name, style = MaterialTheme.typography.bodyLarge, textDecoration = if (item.bought) TextDecoration.LineThrough else null)
                    item.food.brand?.let { Quiet(it) }
                }
                Text("${t.number(item.grams)} g", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
