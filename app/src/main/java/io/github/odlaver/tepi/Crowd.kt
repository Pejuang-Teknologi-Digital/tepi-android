package io.github.odlaver.tepi

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.StatusBarNotification

// Cards waiting on the lock screen
class Crowd(private val secret: (StatusBarNotification) -> Secret, private val changed: () -> Unit) {
    private class Card(val group: String, val summary: Boolean)

    private val cards = HashMap<String, Card>()
    private val xiaomi = Oem.family == Oem.Family.Xiaomi

    // Height of the list, in dp
    private var tall = 0f

    fun fill(all: Array<StatusBarNotification>, rank: (String) -> Ranking?) {
        cards.clear()
        for (sbn in all) if (shows(sbn, rank(sbn.key))) cards[sbn.key] = card(sbn)
        count()
    }

    fun put(sbn: StatusBarNotification, rank: Ranking?) {
        if (shows(sbn, rank)) cards[sbn.key] = card(sbn) else if (cards.remove(sbn.key) == null) return
        count()
    }

    fun drop(key: String) { if (cards.remove(key) != null) count() }

    fun clear() {
        cards.clear()
        count()
    }

    private fun card(sbn: StatusBarNotification) = Card(sbn.groupKey, sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0)

    private fun count() {
        val children = HashMap<String, Int>()
        for (c in cards.values) children[c.group] = (children[c.group] ?: 0) + if (c.summary) 0 else 1
        var sum = 0f
        for (n in children.values) sum += GAP + if (n > 1) GROUP else SINGLE
        if (sum == tall) return
        tall = sum
        changed()
    }

    private fun shows(sbn: StatusBarNotification, rank: Ranking?): Boolean {
        val n = sbn.notification
        // The player card is counted apart
        if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) || secret(sbn) == Secret.Hidden) return false
        if (rank != null && rank.importance < if (xiaomi) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW) return false
        if (rank != null && Build.VERSION.SDK_INT >= 28 && rank.isSuspended) return false
        // HyperOS keeps running services off it
        return !xiaomi || (sbn.isClearable && n.flags and SILENT == 0)
    }

    // Lowest edge of player and notifications
    fun floor(h: Float, d: Float): Float {
        val top = when (Oem.family) {
            Oem.Family.Xiaomi -> 0.262f
            Oem.Family.Other -> 0.27f
            // Lists here start anywhere
            else -> if (tall > 0f) return h else 0.34f
        }
        return h * top + (PLAYER + tall + CLEAR) * d
    }

    private companion object {
        // Notification.FLAG_SILENT, Android 16
        const val SILENT = 1 shl 17
        const val PLAYER = 186f
        const val SINGLE = 100f
        const val GROUP = 148f
        const val GAP = 11f
        const val CLEAR = 12f
    }
}
