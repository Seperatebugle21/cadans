package app.cadans.android.platform

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.cadans.android.R
import app.cadans.coach.Topic
import app.cadans.text.Texts

/**
 * Questions for Coach that appear when somebody holds the icon of the app. Coach answers and reads it aloud. The
 * assistant of Google only takes own sentences from apps in the Play Store, so this is the nearest thing to asking Siri.
 */
object Shortcuts {
    private val topics = listOf(Topic.Today, Topic.TrainNow, Topic.WhatTrain, Topic.Eat)

    /** In the language of the app, so again when somebody changes that. */
    fun put(context: Context, t: Texts) {
        val all = topics.mapIndexed { index, topic ->
            ShortcutInfoCompat.Builder(context, topic.name).setShortLabel(t.of(topic)).setLongLabel(t.of(topic)).setRank(index)
                .setIcon(IconCompat.createWithResource(context, R.drawable.shortcut_ask)).setIntent(News.ask(context, topic).setAction(Intent.ACTION_VIEW)).build()
        }
        ShortcutManagerCompat.setDynamicShortcuts(context, all)
    }
}
