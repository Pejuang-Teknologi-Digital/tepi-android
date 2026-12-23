package io.github.odlaver.tepi

import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout

// One settings category per page
class Section : Page() {
    private val agenda get() = Listener.instance?.agenda
    private val mode get() = intent.getStringExtra(MODE)
    private var again = false

    // Asked for before any permission allows it
    private var want = false

    override fun onCreate(savedInstanceState: Bundle?) {
        want = savedInstanceState?.getBoolean(WANT) ?: intent.getBooleanExtra(WANT, false)
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean(WANT, want)
    }

    // Permissions and sub-pages may have changed meanwhile
    override fun onResume() {
        super.onResume()
        if (again && mode in LIVE) rebuild()
        again = true
    }

    override fun build() {
        when (mode) {
            ISLAND -> island()
            ACTIVITIES -> activities()
            LYRICS -> lyrics()
            PRODUCTIVITY -> productivity()
            REMINDERS -> reminders()
            CONNECT -> connect()
            else -> about()
        }
    }

    private fun a11y() = Access.instance != null

    private fun island() {
        header(getString(R.string.section_island))
        row(group(), getString(R.string.check), getString(R.string.check_sub), icon = Icon.Info) { startActivity(Intent(this, Check::class.java)) }
        val g = group().also { (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpi(12f) }
        // Both need the accessibility window
        if (a11y()) {
            toggle(g, getString(R.string.camera_tap), getString(R.string.camera_tap_sub), prefs.cameraTap, icon = Icon.Camera) { prefs.cameraTap = it; changed() }
            toggle(g, getString(R.string.lockscreen), getString(R.string.lockscreen_sub), prefs.bool("lockscreen", true), icon = Icon.Shield) { prefs.set("lockscreen", it); changed() }
        } else {
            row(g, getString(R.string.camera_tap), getString(R.string.camera_tap_off), button(getString(R.string.turn_on), false) { Access.openSettings(this) }, Icon.Camera)
            row(g, getString(R.string.lockscreen), getString(R.string.lockscreen_off), button(getString(R.string.turn_on), false) { Access.openSettings(this) }, Icon.Shield)
        }
        choice(g, getString(R.string.anchor), listOf("camera" to getString(R.string.anchor_camera), "center" to getString(R.string.anchor_center)), prefs.anchor, Icon.Pin) {
            prefs.anchor = it; changed()
        }
        // Saver: auto from RAM and battery saver
        choice(g, getString(if (Power.low(prefs)) R.string.power_low_on else R.string.power_low), listOf(
            Power.AUTO to getString(R.string.power_auto), Power.ON to getString(R.string.power_on), Power.OFF to getString(R.string.power_off),
        ), prefs.lowPower, Icon.Battery) { prefs.lowPower = it; changed() }
        row(g, getString(R.string.calibrate), getString(R.string.calibrate_sub), icon = Icon.Camera) {
            startActivity(Intent(this, Pane::class.java).putExtra(MODE, Pane.CALIBRATE))
        }
        toggle(g, getString(R.string.hide_landscape), getString(R.string.hide_landscape_sub), prefs.hideLandscape, icon = Icon.Layers) { prefs.hideLandscape = it; changed() }
        // Accessibility window alone cannot see the status bar
        val sees = !a11y() || Settings.canDrawOverlays(this)
        if (sees) toggle(g, getString(R.string.hide_fullscreen), getString(R.string.hide_fullscreen_sub), prefs.hideFullscreen, icon = Icon.Hide) { prefs.hideFullscreen = it; changed() }
        else row(g, getString(R.string.hide_fullscreen), getString(R.string.hide_fullscreen_locked), button(getString(R.string.grant), false) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }, Icon.Hide)
        label(getString(R.string.gestures))
        val h = group()
        for ((t, d, i) in listOf(
            Triple(R.string.g_tap, R.string.g_tap_sub, Icon.Hand),
            Triple(R.string.g_down, R.string.g_down_sub, Icon.Download),
            Triple(R.string.g_up, R.string.g_up_sub, Icon.Close),
            Triple(R.string.g_hold, R.string.g_hold_sub, Icon.Spark),
            Triple(R.string.g_side, R.string.g_side_sub, Icon.Chevron),
            Triple(R.string.triggers, R.string.triggers_sub, Icon.Info),
        )) row(h, getString(t), getString(d), icon = i)
        addButton(button(getString(R.string.test), icon = Icon.Play) { Listener.instance?.test() }, 12f)
    }

    private fun activities() {
        header(getString(R.string.section_activities))
        val g = group()
        toggle(g, getString(R.string.music), getString(R.string.music_sub), prefs.music, icon = Icon.Music) { prefs.music = it; changed() }
        choice(g, getString(R.string.bars), listOf("short" to getString(R.string.bars_short), "always" to getString(R.string.bars_always), "still" to getString(R.string.bars_still)),
            prefs.musicBars, Icon.Stretch, getString(R.string.bars_sub).takeIf { prefs.musicBars == "always" }) { prefs.musicBars = it; changed() }
        toggle(g, getString(R.string.lyrics), getString(R.string.lyrics_sub), prefs.lyrics, icon = Icon.Lyrics) { prefs.lyrics = it; changed() }
        row(g, getString(R.string.lock_lyrics), null, text(getString(if (prefs.lockLyrics && (a11y() || UpdateCheck.canNotify(this))) R.string.on else R.string.off), 13f, sub), Icon.Shield) {
            startActivity(Intent(this, Section::class.java).putExtra(MODE, LYRICS))
        }
        toggle(g, getString(R.string.lyrics_online), getString(R.string.lyrics_online_sub), prefs.lyricsOnline, icon = Icon.Globe) { prefs.lyricsOnline = it; changed() }
        label(getString(R.string.messages))
        val m = group()
        row(m, getString(R.string.apps), getString(R.string.apps_row_sub), icon = Icon.Layers) { startActivity(Intent(this, Apps::class.java)) }
        toggle(m, getString(R.string.notifs), getString(R.string.notifs_sub), prefs.notifs, icon = Icon.Chat) { prefs.notifs = it }
        toggle(m, getString(R.string.notif_content), getString(R.string.notif_content_sub), prefs.notifContent, icon = Icon.Eye) { prefs.notifContent = it }
        toggle(m, getString(R.string.otp_island), getString(R.string.otp_island_sub), prefs.bool("otp.island", true), icon = Icon.Copy) { prefs.set("otp.island", it) }
        // One pop-up per message
        choice(m, getString(R.string.banner_owner), listOf(Banners.SYSTEM to getString(R.string.banner_from_android), Banners.TEPI to getString(R.string.banner_from_tepi)),
            Banners.owner(prefs), Icon.Bell) { prefs.set("banner.owner", it) }
        if (!Banners.systemOwns(prefs)) row(m, getString(R.string.banner_apps), getString(R.string.banner_apps_sub, Banners.switchName(this)), icon = Icon.Layers) {
            startActivity(Intent(this, BannerApps::class.java))
        }
        label(getString(R.string.system))
        val s = group()
        for ((key, title, detail, icon) in listOf(
            Quad("act.charge", R.string.act_charge, R.string.act_charge_sub, Icon.Bolt),
            Quad("act.call", R.string.act_call, R.string.act_call_sub, Icon.Phone),
            Quad("act.progress", R.string.act_progress, R.string.act_progress_sub, Icon.Download),
            Quad("act.nav", R.string.act_nav, R.string.act_nav_sub, Icon.Nav),
            Quad("act.live", R.string.act_live, R.string.act_live_sub, Icon.Spark),
            Quad("act.ringer", R.string.act_ringer, R.string.act_ringer_sub, Icon.Bell),
            Quad("act.audio", R.string.act_audio, R.string.act_audio_sub, Icon.Headphones),
            Quad("act.privacy", R.string.act_privacy, R.string.act_privacy_sub, Icon.Shield),
        )) toggle(s, getString(title), getString(detail), prefs.bool(key, true), icon = icon) { prefs.set(key, it); changed(); Listener.instance?.recount() }
    }

    // Lock lyrics: drawn, or a notification
    private fun lyrics() {
        val over = a11y()
        val note = UpdateCheck.canNotify(this)
        if (over || note) { if (want) { want = false; prefs.lockLyrics = true; changed() } }
        else if (prefs.lockLyrics) want = true
        header(getString(R.string.lock_lyrics))
        val g = group()
        toggle(g, getString(R.string.lock_lyrics), getString(R.string.lock_lyrics_sub), prefs.lockLyrics && (over || note), icon = Icon.Lyrics) {
            want = it && !over && !note
            prefs.lockLyrics = it && !want
            changed()
            soon()
        }
        if (want) {
            label(getString(R.string.lock_need))
            val n = group()
            row(n, getString(R.string.perm_access), getString(R.string.lock_access_sub), button(getString(R.string.turn_on)) { Access.openSettings(this) }, Icon.Hand)
            row(n, getString(R.string.lock_note), getString(R.string.lock_note_sub), button(getString(R.string.grant)) { askNotes() }, Icon.Bell)
        }
        if (!prefs.lockLyrics || (!over && !note)) return
        if (!prefs.lyrics || !prefs.music) row(g, getString(R.string.lock_lyrics_off), null, button(getString(R.string.turn_on)) {
            prefs.lyrics = true; prefs.music = true; changed(); rebuild()
        }, Icon.Music)
        else if (Power.low(prefs)) note(getString(R.string.lock_low))
        // No accessibility, no mode to choose
        if (over) choice(g, getString(R.string.lock_mode), listOf("auto" to getString(R.string.lock_mode_auto), "note" to getString(R.string.lock_note)), prefs.lockMode, Icon.Layers,
            getString(R.string.lock_mode_sub)) { prefs.lockMode = it; changed() }
        else row(g, getString(R.string.perm_access), getString(R.string.lock_access_better), button(getString(R.string.turn_on), false) { Access.openSettings(this) }, Icon.Hand)
        if (over && prefs.lockMode != "note") drawn() else noted(note)
    }

    private fun drawn() {
        val wide = resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels
        val view = LockPreview(this, prefs, Listener.instance?.verse?.art)
        col.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dpi(20f); bottomMargin = dpi(20f)
        })
        val g = group()
        slider(g, getString(if (wide) R.string.lock_y_wide else R.string.lock_y), 0, 100, prefs.lockY(wide), {
            when (it) { 0 -> getString(R.string.lock_y_top); 100 -> getString(R.string.lock_y_low); else -> "$it%" }
        }, Icon.Pin) { prefs.setLockY(wide, it); view.fit(); Listener.instance?.lockChanged() }
        choice(g, getString(R.string.lock_size), listOf(R.string.size_small, R.string.size_medium, R.string.size_large).mapIndexed { i, s -> i to getString(s) }, prefs.lockSize, Icon.Note) { prefs.lockSize = it; changed() }
        choice(g, getString(R.string.lock_align), listOf("left" to getString(R.string.align_left), "center" to getString(R.string.align_center)), prefs.lockAlign, Icon.Lyrics) { prefs.lockAlign = it; changed() }
        toggle(g, getString(R.string.lock_cover), getString(R.string.lock_cover_sub), prefs.lockCover, icon = Icon.Drop) { prefs.lockCover = it; view.fit(); changed() }
        choice(g, getString(R.string.lock_awake), listOf("off" to getString(R.string.off), "charge" to getString(R.string.lock_awake_charge)), prefs.lockAwake, Icon.Bolt,
            getString(R.string.lock_awake_sub).takeIf { prefs.lockAwake == "charge" }) { prefs.lockAwake = it; changed() }
    }

    private fun noted(allowed: Boolean) {
        val g = group().also { (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpi(12f) }
        if (!allowed) { row(g, getString(R.string.lock_note), getString(R.string.lock_note_sub), button(getString(R.string.grant)) { askNotes() }, Icon.Bell); return }
        if (Build.VERSION.SDK_INT < 36) { row(g, getString(R.string.lock_note), getString(R.string.lock_note_sub), icon = Icon.Bell); return }
        val ok = try { getSystemService(NotificationManager::class.java).canPostPromotedNotifications() } catch (_: Throwable) { false }
        if (ok) toggle(g, getString(R.string.lock_live), getString(R.string.lock_live_sub), prefs.lockLive, icon = Icon.Pin) { prefs.lockLive = it; changed() }
        else row(g, getString(R.string.lock_live), getString(R.string.lock_live_off), button(getString(R.string.grant), false) {
            settings("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
        }, Icon.Pin)
    }

    private fun askNotes() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 44) else settings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }

    // Android stops asking after two refusals
    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, got: IntArray) {
        super.onRequestPermissionsResult(code, names, got)
        if (Build.VERSION.SDK_INT < 33 || code != 44) return
        if (UpdateCheck.canNotify(this)) { changed(); rebuild() }
        else if (!shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) settings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }

    private fun settings(action: String) {
        for (a in listOf(action, Settings.ACTION_APP_NOTIFICATION_SETTINGS)) {
            try { startActivity(Intent(a).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)); return } catch (_: Exception) { }
        }
    }

    private fun productivity() {
        header(getString(R.string.section_productivity))
        val g = group()
        choice(g, getString(R.string.focus_break), listOf(5, 10, 15, 20).map { it to getString(R.string.t_min_n, it) }, prefs.int("focus.break", 5), Icon.Timer) { prefs.set("focus.break", it) }
        row(g, getString(R.string.notes), getString(R.string.notes_sub), icon = Icon.Note) { startActivity(Intent(this, Items::class.java).putExtra(Items.MODE, Items.NOTES)) }
        row(g, getString(R.string.shelf), getString(R.string.shelf_sub), icon = Icon.Shelf) { startActivity(Intent(this, Items::class.java).putExtra(Items.MODE, Items.SHELF)) }
    }

    private fun replan() { Listener.instance?.reminders?.replan() }

    private fun reminders() {
        header(getString(R.string.section_reminders))
        val r = group()
        toggle(r, getString(R.string.pray), getString(R.string.pray_sub), prefs.bool("pray", false), icon = Icon.Moon) { prefs.set("pray", it); replan(); soon() }
        if (prefs.bool("pray", false)) {
            choice(r, getString(R.string.pray_city), Prayer.cities.map { it.name to it.name }, prefs.str("pray.city", ""), Icon.Pin) { prefs.set("pray.city", it); replan() }
            choice(r, getString(R.string.pray_before), listOf(0, 5, 10, 15).map { it to if (it == 0) getString(R.string.off) else getString(R.string.t_min_n, it) },
                prefs.int("pray.before", 10), Icon.Bell) { prefs.set("pray.before", it); replan() }
        }
        val w = group().also { (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpi(12f) }
        toggle(w, getString(R.string.drink), getString(R.string.drink_sub), prefs.bool("drink", false), icon = Icon.Drop) { prefs.set("drink", it); replan(); soon() }
        if (prefs.bool("drink", false)) {
            choice(w, getString(R.string.every), listOf(30, 45, 60, 90).map { it to getString(R.string.t_min_n, it) }, prefs.int("drink.every", 60), Icon.Timer) { prefs.set("drink.every", it) }
            choice(w, getString(R.string.drink_goal), listOf(6, 8, 10, 12).map { it to getString(R.string.glasses, it) }, prefs.int("drink.goal", 8), Icon.Check) { prefs.set("drink.goal", it) }
        }
        toggle(w, getString(R.string.eyes), getString(R.string.eyes_sub), prefs.bool("eyes", false), icon = Icon.Eye) { prefs.set("eyes", it); replan() }
        toggle(w, getString(R.string.stretch), getString(R.string.stretch_sub), prefs.bool("stretch", false), icon = Icon.Stretch) { prefs.set("stretch", it); replan(); soon() }
        if (prefs.bool("stretch", false)) {
            choice(w, getString(R.string.every), listOf(30, 60, 90).map { it to getString(R.string.t_min_n, it) }, prefs.int("stretch.every", 60), Icon.Timer) { prefs.set("stretch.every", it) }
        }
        val c = group().also { (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpi(12f) }
        toggle(c, getString(R.string.class_remind), getString(R.string.class_remind_sub), prefs.bool("class.remind", true), icon = Icon.Book) { prefs.set("class.remind", it) }
    }

    private fun connect() {
        header(getString(R.string.section_connect))
        val ag = agenda
        if (ag == null) { note(getString(R.string.need_running)); return }
        note(getString(R.string.connect_intro))

        // Kulia: sign in on kulia.live, back via tepi://kulia
        label("Kulia")
        val k = group()
        intent.getStringExtra(LINK)?.takeIf { it.startsWith("tepi://kulia") }?.let { raw ->
            intent.removeExtra(LINK)
            val uri = Uri.parse(raw)
            val hash = uri.getQueryParameter("token_hash")
            val want = prefs.str("kulia.state", "")
            prefs.set("kulia.state", "")
            if (hash == null || want.isEmpty() || uri.getQueryParameter("state") != want) toast(getString(R.string.k_link_bad))
            else work({ ag.kulia.redeem(hash) }) { err -> if (err != null) toast(getString(err)) else { ag.refresh(); rebuild() } }
        }
        if (ag.kulia.signedIn) {
            row(k, ag.kulia.email ?: "Kulia", getString(R.string.kulia_in), button(getString(R.string.sign_out), false) {
                work({ ag.kulia.signOut() }) { ag.refresh(); rebuild() }
            }, Icon.Book)
        } else {
            row(k, getString(R.string.kulia_title), getString(R.string.kulia_sub), icon = Icon.Book)
            form(k, button(getString(R.string.kulia_open)) {
                val state = java.util.UUID.randomUUID().toString().replace("-", "")
                prefs.set("kulia.state", state)
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://kulia.live/tepi?app=android&state=$state")))
            })
        }

        // Todoist token
        label("Todoist")
        val t = group()
        if (ag.todoistToken != null) row(t, getString(R.string.connected), getString(R.string.todoist_sub), button(getString(R.string.disconnect), false) {
            ag.vault.put("todoist", null); ag.refresh(); rebuild()
        }, Icon.Tasks)
        else {
            row(t, getString(R.string.todoist_title), getString(R.string.todoist_how), icon = Icon.Tasks)
            val f = field(getString(R.string.token), secret = true)
            form(t, f, button(getString(R.string.save)) {
                val tok = f.text.toString().trim()
                if (tok.isEmpty()) return@button
                work({ Todoist(tok).tasks() != null }) { ok -> if (ok) { ag.vault.put("todoist", tok); ag.refresh(); rebuild() } else toast(getString(R.string.token_bad)) }
            })
        }

        // Notion token and data source
        label("Notion")
        val n = group()
        val ntok = ag.notionToken
        if (ntok != null) {
            val src = prefs.str("notion.source.name", "")
            row(n, if (src.isNotEmpty()) src else getString(R.string.notion_pick), getString(R.string.notion_sub), button(getString(R.string.choose), false) {
                work({ Notion(ntok).sources() }) { list ->
                    if (list.isNullOrEmpty()) { toast(getString(R.string.notion_none)); return@work }
                    AlertDialog.Builder(this).setTitle(R.string.notion_pick).setItems(list.map { it.second }.toTypedArray()) { _, i ->
                        prefs.set("notion.source", list[i].first); prefs.set("notion.source.name", list[i].second); ag.refresh(); rebuild()
                    }.show()
                }
            }, Icon.Note)
            row(n, getString(R.string.disconnect), null, icon = Icon.Close) {
                ag.vault.put("notion", null); prefs.set("notion.source", ""); prefs.set("notion.source.name", ""); ag.refresh(); rebuild()
            }
        } else {
            row(n, getString(R.string.notion_title), getString(R.string.notion_how), icon = Icon.Note)
            val f = field(getString(R.string.token), secret = true)
            form(n, f, button(getString(R.string.save)) {
                val tok = f.text.toString().trim()
                if (tok.isEmpty()) return@button
                work({ Notion(tok).sources() }) { list -> if (list != null) { ag.vault.put("notion", tok); rebuild() } else toast(getString(R.string.token_bad)) }
            })
        }

        // iCal feeds
        label(getString(R.string.calendar))
        val c = group()
        for (u in ag.icsUrls) row(c, u.substringAfter("://").take(40), null, button(getString(R.string.delete), false) {
            ag.vault.put("ics", ag.icsUrls.filter { it != u }.joinToString("\n")); ag.refresh(); rebuild()
        }, Icon.Globe)
        if (ag.icsUrls.size < 12) {
            val f = field(getString(R.string.ics_hint))
            form(c, f, button(getString(R.string.add)) {
                val u = f.text.toString().trim()
                if (!u.startsWith("https://") && !u.startsWith("webcal://")) { toast(getString(R.string.ics_bad)); return@button }
                work({ Ical.fetch(u) != null }) { ok -> if (ok) { ag.vault.put("ics", (ag.icsUrls + u).joinToString("\n")); ag.refresh(); rebuild() } else toast(getString(R.string.ics_bad)) }
            })
        }
        laptop()
        note(getString(R.string.connect_privacy))
    }

    // Tepi on Windows: approve agents from here
    private fun laptop() {
        val pc = Listener.instance?.pc ?: return
        label(getString(R.string.laptop))
        val g = group()
        if (pc.paired) {
            row(g, getString(R.string.pc_connected, pc.name.ifEmpty { pc.host }), getString(if (pc.online) R.string.pc_online else R.string.pc_offline, pc.host),
                button(getString(R.string.disconnect), false) { pc.forget(); rebuild() }, Icon.Laptop)
            row(g, getString(R.string.pc_send_files), getString(R.string.pc_send_files_sub),
                button(getString(R.string.pick_files), false) { startActivity(Intent(this, PickSendActivity::class.java)) }, Icon.Share)
            toggle(g, getString(R.string.pc_notifs), getString(R.string.pc_notifs_sub), pc.sendNotifs, icon = Icon.Chat) { pc.sendNotifs = it }
            toggle(g, getString(R.string.pc_otp), getString(R.string.pc_otp_sub), pc.sendOtp, icon = Icon.Shield) { pc.sendOtp = it }
            return
        }
        row(g, getString(R.string.pc_title), getString(R.string.pc_how), icon = Icon.Laptop)
        val host = field(getString(R.string.pc_address))
        val code = field(getString(R.string.pc_code))
        code.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        // Opened from a tepi://pair link: fill, never connect alone
        val fill = { raw: String? ->
            val link = pc.parseLink(raw)
            if (link == null) toast(getString(R.string.qr_bad))
            else { host.setText(link.first[0]); code.setText(link.second); qrHosts = link.first }
        }
        intent.getStringExtra(LINK)?.let { intent.removeExtra(LINK); fill(it) }
        val pairBtn = button(getString(R.string.pc_pair)) {
            val h = host.text.toString().trim()
            val c = code.text.toString().trim()
            if (!h.contains(':') || c.replace("-", "").length != 12) { toast(getString(R.string.pc_bad)); return@button }
            val hosts = if (qrHosts.firstOrNull() == h) qrHosts else listOf(h)
            work({ pc.pairAny(hosts, c) }) { ok -> if (ok) rebuild() else toast(getString(R.string.pc_failed)) }
        }
        if (Scan.available(this)) form(g, button(getString(R.string.scan_qr), false, Icon.Camera) { Scan.qr(this, fill) }, host, code, pairBtn)
        else form(g, host, code, pairBtn)
    }

    // Laptop addresses from the last QR
    private var qrHosts: List<String> = emptyList()

    private fun about() {
        header(getString(R.string.section_about))
        val g = group()
        row(g, getString(R.string.reads), getString(R.string.reads_sub), icon = Icon.Shield) { startActivity(Intent(this, Reads::class.java)) }
        row(g, getString(R.string.publisher), getString(R.string.publisher_name), icon = Icon.User)
        row(g, getString(R.string.version), BuildConfig.VERSION_NAME, button(getString(R.string.check_update), false) {
            work({ Update.latest() }) { rel ->
                when {
                    rel == null -> toast(getString(R.string.update_none))
                    Update.newer(rel.version, BuildConfig.VERSION_NAME) -> AlertDialog.Builder(this)
                        .setTitle(getString(R.string.update_found, rel.version))
                        .setMessage(R.string.update_sub)
                        .setPositiveButton(R.string.download) { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.apk))) }
                        .setNegativeButton(R.string.cancel, null).show()
                    else -> toast(getString(R.string.update_latest))
                }
            }
        }, Icon.Info)
        row(g, getString(R.string.source), "github.com/odlaver/tepi-android", icon = Icon.Code) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/odlaver/tepi-android")))
        }
        row(g, getString(R.string.coffee), getString(R.string.coffee_sub), icon = Icon.Coffee) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MainActivity.COFFEE)))
        }
    }

    companion object {
        const val MODE = "mode"
        const val LINK = "link"
        const val ISLAND = "island"
        const val ACTIVITIES = "activities"
        const val LYRICS = "lyrics"
        const val WANT = "want"
        const val PRODUCTIVITY = "productivity"
        const val REMINDERS = "reminders"
        const val CONNECT = "connect"
        const val ABOUT = "about"

        // Pages without text fields
        private val LIVE = setOf(ISLAND, ACTIVITIES, LYRICS)
    }
}
