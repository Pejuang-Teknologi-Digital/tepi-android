package io.github.odlaver.tepi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import android.util.DisplayMetrics
import android.widget.LinearLayout

// Why the island shows or hides
class Check : Page() {
    private val told = ArrayList<String>()
    private var again = false

    override fun onResume() {
        super.onResume()
        if (again) rebuild()
        again = true
    }

    private fun over() = Settings.canDrawOverlays(this)
    private fun a11y() = Access.instance != null

    override fun build() {
        told.clear()
        told.add("Tepi ${BuildConfig.VERSION_NAME} ${BuildConfig.FLAVOR}, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})")
        header(getString(R.string.check))
        now()
        if (prefs.enabled) elsewhere()
        label(getString(R.string.check_group_window))
        window()
        label(getString(R.string.check_group_device))
        device()
        addButton(button(getString(R.string.check_copy), icon = Icon.Copy) { copy() })
    }

    // One fact per row, plus its fix
    private fun fact(g: LinearLayout, title: Int, value: String, icon: Icon, fix: Int = 0, act: () -> Unit = {}) {
        told.add("${getString(title)}: ${value.replace('\n', ' ')}")
        row(g, getString(title), value, if (fix != 0) button(getString(fix), false) { act() } else null, icon)
    }

    private fun now() {
        val g = group()
        val l = Listener.instance
        val isl = l?.island
        when {
            !prefs.enabled -> fact(g, R.string.check_island, getString(R.string.status_off), Icon.Power, R.string.turn_on) {
                prefs.enabled = true
                if (l != null) l.applyEnabled() else Listener.revive(this)
                soon(500)
            }
            !Listener.hasAccess(this) -> fact(g, R.string.check_island, getString(R.string.check_no_access), Icon.Hide, R.string.grant) { Listener.openSettings(this) }
            l == null || !Listener.connected -> fact(g, R.string.check_island, getString(R.string.check_cut), Icon.Hide, R.string.check_connect) { Listener.revive(this); soon(1500) }
            !over() && !a11y() -> fact(g, R.string.check_island, getString(R.string.check_no_window), Icon.Hide, R.string.grant) { overlay() }
            isl == null -> fact(g, R.string.check_island, getString(R.string.check_refused, Listener.refused ?: "?"), Icon.Hide, R.string.check_retry) { l.rehost(); soon(500) }
            else -> reason(g, isl)
        }
    }

    private fun reason(g: LinearLayout, isl: Island) {
        val past = if (isl.lastHideAt > 0) "\n" + getString(R.string.check_last, at(isl.lastHideAt), name(isl.lastHide)) else ""
        when (isl.reason) {
            Hide.Hour -> fact(g, R.string.check_island, getString(R.string.check_hour, ((prefs.hourLeft() + 59_999) / 60_000).toInt()), Icon.Hide, R.string.unhide) { isl.hideHour(false); soon(500) }
            Hide.Landscape, Hide.Fullscreen, Hide.LockOff -> fact(g, R.string.check_island, getString(R.string.check_hidden, name(isl.reason)), Icon.Hide, R.string.change) { section() }
            Hide.LockNeedsAccess -> fact(g, R.string.check_island, getString(R.string.check_hidden, name(isl.reason)), Icon.Hide, R.string.turn_on) { Access.openSettings(this) }
            Hide.IdleOff -> fact(g, R.string.check_island, getString(R.string.check_idle) + past, Icon.Hide, R.string.change) {
                startActivity(Intent(this, Pane::class.java).putExtra(Pane.MODE, Pane.LOOK))
            }
            Hide.None -> fact(g, R.string.check_island, getString(R.string.check_shown) + past, Icon.Eye)
        }
    }

    private fun name(h: Hide) = getString(when (h) {
        Hide.Hour -> R.string.check_by_hour
        Hide.Landscape -> R.string.check_by_landscape
        Hide.Fullscreen -> R.string.check_by_full
        Hide.LockOff -> R.string.check_by_lock
        Hide.LockNeedsAccess -> R.string.check_by_access
        else -> R.string.check_by_idle
    })

    // Same rules for states not on screen
    private fun elsewhere() {
        label(getString(R.string.check_group_else))
        val g = group()
        val lens = Listener.instance?.island?.scr?.lens ?: false
        val ask = { locked: Boolean, full: Boolean, wide: Boolean ->
            Show.quiet(Look(wide, full, locked, a11y(), false, prefs.hideLandscape, prefs.hideFullscreen, prefs.bool("lockscreen", true), prefs.idleShape, lens))
        }
        val shown = getString(R.string.check_shown)
        val chosen = getString(R.string.check_chosen)
        when (ask(true, false, false)) {
            Hide.LockNeedsAccess -> fact(g, R.string.check_on_lock, getString(R.string.check_hidden, name(Hide.LockNeedsAccess)), Icon.Shield, R.string.turn_on) { Access.openSettings(this) }
            Hide.None -> fact(g, R.string.check_on_lock, shown, Icon.Shield)
            else -> fact(g, R.string.check_on_lock, chosen, Icon.Shield, R.string.change) { section() }
        }
        val sees = Listener.instance?.island?.seesBars ?: over()
        when {
            prefs.hideFullscreen && !sees -> fact(g, R.string.check_on_full, getString(R.string.check_blind), Icon.Hide, R.string.grant) { overlay() }
            ask(false, true, false) == Hide.None -> fact(g, R.string.check_on_full, shown, Icon.Hide)
            else -> fact(g, R.string.check_on_full, chosen, Icon.Hide, R.string.change) { section() }
        }
        if (ask(false, false, true) == Hide.None) fact(g, R.string.check_on_wide, shown, Icon.Layers)
        else fact(g, R.string.check_on_wide, chosen, Icon.Layers, R.string.change) { section() }
    }

    private fun window() {
        val g = group()
        if (a11y()) fact(g, R.string.check_window, getString(R.string.check_above), Icon.Layers)
        else fact(g, R.string.check_window, getString(R.string.check_below), Icon.Layers, R.string.turn_on) { Access.openSettings(this) }
        if (over()) fact(g, R.string.perm_overlay, getString(R.string.check_yes), Icon.Layers)
        else fact(g, R.string.perm_overlay, getString(R.string.check_no), Icon.Layers, R.string.grant) { overlay() }
        val since = prefs.sp.getLong(Listener.SINCE, 0L)
        val until = prefs.sp.getLong(Listener.UNTIL, 0L)
        when {
            !Listener.hasAccess(this) -> fact(g, R.string.perm_listener, getString(R.string.check_no), Icon.Bell, R.string.grant) { Listener.openSettings(this) }
            Listener.connected -> fact(g, R.string.perm_listener, getString(R.string.check_since, at(since)), Icon.Bell)
            until > 0 -> fact(g, R.string.perm_listener, getString(R.string.check_until, at(until)), Icon.Bell, R.string.check_connect) { Listener.revive(this); soon(1500) }
            else -> fact(g, R.string.perm_listener, getString(R.string.status_waiting), Icon.Bell, R.string.check_connect) { Listener.revive(this); soon(1500) }
        }
        if (Oem.batteryFree(this)) fact(g, R.string.battery, getString(R.string.check_battery_free), Icon.Battery)
        else fact(g, R.string.battery, getString(R.string.check_battery_held), Icon.Battery, R.string.change) { Oem.askBattery(this) }
        if (Oem.hasAutostart) when (Oem.autostart(this)) {
            true -> fact(g, R.string.autostart, getString(R.string.on), Icon.Power)
            false -> fact(g, R.string.autostart, getString(R.string.autostart_off, Oem.name), Icon.Power, R.string.open) { Oem.openAutostart(this) }
            null -> fact(g, R.string.autostart, getString(R.string.autostart_sub, Oem.name), Icon.Power, R.string.open) { Oem.openAutostart(this) }
        }
    }

    private fun device() {
        val g = group()
        val s = Listener.instance?.island?.scr
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        val turn = windowManager.defaultDisplay.run { getRealMetrics(m); rotation * 90 }
        fact(g, R.string.check_screen, getString(R.string.check_screen_value, m.widthPixels, m.heightPixels, resources.configuration.smallestScreenWidthDp, turn,
            getString(if (s?.lens ?: hasCutout()) R.string.check_lens else R.string.check_no_lens)), Icon.Camera)
        val read = prefs.sp.getLong(Listener.OTP_READ, 0L)
        val masked = prefs.sp.getLong(Listener.OTP_MASKED, 0L)
        fact(g, R.string.check_otp, when {
            masked > read -> getString(R.string.check_otp_masked)
            read > 0 -> getString(R.string.check_otp_read, at(read))
            else -> getString(R.string.check_otp_none)
        }, Icon.Shield)
        val v = Listener.instance?.verse
        fact(g, R.string.lyrics, getString(when {
            !prefs.lyrics || !prefs.music -> R.string.off
            Power.low(prefs) -> R.string.lock_low
            v?.playing != true -> R.string.check_silent
            v.song == null -> R.string.check_searching
            v.song?.failed == true -> R.string.check_offline
            v.synced -> R.string.check_synced
            v.song?.kind == LyricKind.Plain -> R.string.check_plain
            v.song?.kind == LyricKind.Instrumental -> R.string.check_instrumental
            else -> R.string.check_none
        }), Icon.Lyrics)
    }

    // Today shows the time alone
    private fun at(ms: Long): String = DateUtils.formatDateTime(this, ms, DateUtils.FORMAT_SHOW_TIME or
        if (DateUtils.isToday(ms)) 0 else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

    private fun section() = startActivity(Intent(this, Section::class.java).putExtra(Section.MODE, Section.ISLAND))

    private fun overlay() = startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))

    // No song, message, or account in here
    private fun copy() {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.check), told.joinToString("\n")))
        // Android 13 shows its own
        if (Build.VERSION.SDK_INT < 33) toast(getString(R.string.copied))
    }
}
