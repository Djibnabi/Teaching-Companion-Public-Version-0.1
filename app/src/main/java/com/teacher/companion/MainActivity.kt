@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onStop() { SaveQueue.flush(); super.onStop() }      // the app may be closed after this: everything is on disk first
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext).also { it.load() }
        store.onEdit = { DriveFiles.stamp(applicationContext, "edit") }      // for the "not synced yet" dot and the leaving reminder
        setContent {
            val sys = isSystemInDarkTheme()
            val dark = when (store.themeMode) { "dark" -> true; "light" -> false; else -> sys }
            val view = LocalView.current
            SideEffect {
                // keep the status / navigation bars in step with the chosen theme
                val bg = if (dark) 0xFF0F1226 else 0xFFF6F7FD
                window.statusBarColor = bg.toInt()
                window.navigationBarColor = bg.toInt()
                val ic = WindowCompat.getInsetsController(window, view)
                ic.isAppearanceLightStatusBars = !dark
                ic.isAppearanceLightNavigationBars = !dark
            }
            AppTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Root(store) }
            }
        }
    }
}

@Composable
fun TermChips(term: Int, onTerm: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Term:  ", fontWeight = FontWeight.Bold)
        (1..3).forEach { t ->
            FilterChip(term == t, { onTerm(t) }, { Text(TermNames[t - 1].trimEnd('.')) },
                leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(TermColors[t - 1])) },
                modifier = Modifier.padding(end = 6.dp))
        }
    }
}

/** The three terms, always in the top bar (between the title and the Timetable button). The chosen term is filled with its colour. */
@Composable
fun TopTermChips(term: Int, onTerm: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        (1..3).forEach { t ->
            val on = term == t
            FilterChip(on, { onTerm(t) }, { Text(TermNames[t - 1].trimEnd('.'), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) Color.White else TermColors[t - 1])) },
                colors = FilterChipDefaults.filterChipColors(labelColor = LocalContentColor.current, selectedContainerColor = TermColors[t - 1], selectedLabelColor = Color.White),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = on, borderColor = LocalContentColor.current.copy(alpha = 0.5f)),
                modifier = Modifier.padding(end = 6.dp))
        }
    }
}

// ---------- UI ----------
/** Weekly safety copy of all marks and learners (both editions). */
@Composable
fun WeeklyBackup(s: Store) {
    val uctx = LocalContext.current
    var autoSaved by remember { mutableStateOf<String?>(null) }
    var autoDrive by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {   // weekly safety copy of all marks and learners (also into the Drive backup file once one was chosen)
        autoSaved = s.autoBackupIfDue()
        if (autoSaved != null) autoDrive = try { DriveFiles.backupToDrive(uctx, s) } catch (e: Exception) { null }
    }
    autoSaved?.let { where ->
        val inDrive = autoDrive
        AlertDialog(onDismissRequest = { autoSaved = null }, title = { Text("Weekly backup saved") },
            text = { Text(if (inDrive != null) "A safety copy of all your learners and marks was saved on the tablet ($where) and in your Google Drive ($inDrive)."
                else "A safety copy of all your learners and marks was saved in $where.\n\nIf the tablet is lost or broken, this file brings everything back. Keep a copy on Google Drive: tap “Send to Drive” and choose Drive. (Tip: menu ⋮ › Backup now: choose a Drive file once, then the weekly copy goes there by itself.)") },
            confirmButton = { if (inDrive != null) TextButton(onClick = { autoSaved = null }) { Text("OK") } else TextButton(onClick = { autoSaved = null; shareBackup(uctx, s) }) { Text("Send to Drive") } },
            dismissButton = { if (inDrive == null) TextButton(onClick = { autoSaved = null }) { Text("Later") } })
    }
}

@Composable
fun App(s: Store, goTo: Pair<String, String>? = null, onHome: () -> Unit = {}) {
    val ctx = LocalContext.current
    var level by remember { mutableStateOf(Levels[0]) }
    var group by remember { mutableStateOf(Groups[0]) }
    val phone = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp < 600
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (phone) -1 else 0) }   // -1 = the phone's Today screen
    var ministry by remember { mutableStateOf<List<MinistryPupil>?>(null) }
    var skillIdx by remember { mutableStateOf(0) }
    var aloOn by remember { mutableStateOf(false) }   // 5PS A.L.O exam instead of the grid
    var term by remember { mutableStateOf(1) }
    var sel by remember { mutableStateOf<String?>(null) }
    var addL by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var imp by remember { mutableStateOf<ImportResult?>(null) }
    var query by remember { mutableStateOf("") }
    var sync by remember { mutableStateOf<SyncSession?>(null) }
    val tools = remember { LearnerTools() }
    var showTrash by remember { mutableStateOf(false) }
    var showYear by remember { mutableStateOf(false) }
    var showTT by remember { mutableStateOf(false) }
    var showPick by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showMissing by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    // opened from the start screen's lesson card (or the top-bar chip): that class, on Attendance
    LaunchedEffect(goTo) { goTo?.let { (lv, gr) -> level = lv; group = gr; tab = 5; query = ""; sel = null } }
    val nq = s.norm(query)
    val all = s.classLearners(level, group)
    val list = if (nq.isEmpty()) all else all.filter { s.norm(it.name).contains(nq) }
    val sysDark = isSystemInDarkTheme()
    val dark = when (s.themeMode) { "dark" -> true; "light" -> false; else -> sysDark }

    fun say(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()

    val deviceName = "Tablet"
    // time stamp written inside the sync file by the device that saved it last
    fun fileTime(text: String): Long = try { org.json.JSONObject(text).optJSONObject("sync")?.optLong("time", 0L) ?: 0L } catch (e: Exception) { 0L }
    val drivePrefs = ctx.getSharedPreferences("drive", android.content.Context.MODE_PRIVATE)
    var lastStale = false
    fun finishSync(uri: Uri?, remoteText: String): Boolean {
        lastStale = false
        // 10 Dec 2026: Drive on the tablet sometimes hands over an OLDER copy of the sync file than one this tablet
        // has already seen. Merging it and writing it back would wipe the PC's newer marks from the file: stop instead.
        val rt = fileTime(remoteText); val seen = drivePrefs.getLong("file-time", 0L)
        if (uri != null && rt > 0 && rt < seen) {
            lastStale = true
            val f = SimpleDateFormat("EEE d MMM, HH:mm", Locale.UK)
            say("Google Drive gave this tablet an OLDER copy of the sync file (saved ${f.format(Date(rt))}; a newer one from ${f.format(Date(seen))} exists). Nothing was changed. Keep the internet on, wait a minute (or open the file once in the Drive app), then press 🔄 Sync again.")
            return true
        }
        val out = runSync(ctx, s, remoteText, deviceName)
        val bytes = out.fileText.toByteArray(Charsets.UTF_8)
        var note = ""
        if (uri != null && out.remoteIsSyncFile && !out.writeFile) {
            // nothing new from this tablet: leave the file alone (so an old copy can never be written back over the PC's)
            if (rt > seen) drivePrefs.edit().putLong("file-time", rt).apply()
        } else if (uri != null && out.remoteIsSyncFile) {
            try { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }; drivePrefs.edit().putLong("file-time", fileTime(out.fileText)).apply() }
            catch (e: Exception) {
                note = "  Could not write to that file: a merged copy was saved in " +
                    saveToDownloads(ctx, "TeachingCompanion-sync.json", "application/json", bytes) + ". Copy it into the shared folder."
            }
        } else if (!out.remoteIsSyncFile) note = "  (That file was a backup, so it was left unchanged.)"
        if (out.keptMissing > 0) note += "  The shared file was missing ${out.keptMissing} marks/values this device has (probably an old copy from Drive), so they were kept and sent back."
        if (out.keptNewer > 0) note += "  ${out.keptNewer} older value(s) in the file were not taken: this tablet has newer ones."
        note += out.clockNote
        if (out.conflicts.isEmpty()) {
            sync = null
            say("Synced with ${out.remoteDevice}: ${out.received} received, ${out.sent} sent.$note")
        } else {
            val views = describeConflicts(out)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
            val where = try { saveToDownloads(ctx, "sync-conflicts-$stamp.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", buildConflictReport(views, deviceName, out.remoteDevice)) } catch (e: Exception) { "(report failed)" }
            sync = SyncSession(uri, remoteText, out, views)
            say("${out.conflicts.size} conflict(s). Report saved: $where$note")
        }
        return out.remoteIsSyncFile
    }
    // the remembered sync file turned out to be a backup file: forget it, so the next "Sync now" asks for the right file
    fun wrongSyncFile(uri: Uri) {
        DriveFiles.forget(ctx, DriveFiles.SYNC)
        say("“" + DriveFiles.name(ctx, uri) + "” is a backup file, not the sync file, so nothing was sent to the PC. Press 🔄 Sync now and choose TeachingCompanion-sync.json.")
    }
    var syncAt by remember { mutableStateOf(DriveFiles.at(ctx, DriveFiles.SYNC)) }
    fun offlineNote() = if (DriveFiles.online(ctx)) "" else "\nNo internet now: Google Drive may have given an older copy. Sync again when the tablet is online."
    fun syncWith(uri: Uri) {
        val text = DriveFiles.read(ctx, uri)
        if (!finishSync(uri, text)) { wrongSyncFile(uri); return }
        if (lastStale) return
        DriveFiles.stamp(ctx, DriveFiles.SYNC); syncAt = DriveFiles.at(ctx, DriveFiles.SYNC)
        offlineNote().takeIf { it.isNotEmpty() }?.let { say(it.trim()) }
    }
    val syncPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            DriveFiles.remember(ctx, DriveFiles.SYNC, uri)      // from now on "Sync now" uses this file with one press
            try { syncWith(uri) } catch (e: Exception) { say("Sync failed: " + e.message) }
        }
    }
    fun syncNow() {
        val u = DriveFiles.get(ctx, DriveFiles.SYNC)
        if (u == null) { say("Choose your sync file once (TeachingCompanion-sync.json in your Drive folder). After that, Sync is one press."); syncPicker.launch(arrayOf("*/*")); return }
        try { syncWith(u) }
        catch (e: Exception) {
            say("Could not open the sync file (" + (if (DriveFiles.online(ctx)) "it may have been moved or deleted" else "no internet, and Drive has no copy on the tablet") + "). Choose it again.")
            syncPicker.launch(arrayOf("*/*"))
        }
    }
    val syncCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val flat = flattenState(s.json())
                saveBase(ctx, flat)
                ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(flatToJson(flat, deviceName).toByteArray(Charsets.UTF_8)) }
                DriveFiles.remember(ctx, DriveFiles.SYNC, uri)
                say("Sync file saved. From now on just press “Sync now”.")
            } catch (e: Exception) { say("Could not save the sync file: " + e.message) }
        }
    }
    val backupCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            DriveFiles.remember(ctx, DriveFiles.BACKUP, uri)
            say(try { "Backup saved in Drive: " + DriveFiles.backupToDrive(ctx, s) + ". From now on “Backup now” is one press." } catch (e: Exception) { "Could not write the Drive backup: " + e.message })
        }
    }
    // sync by itself when the app opens (once per start), if a sync file was chosen and there is internet
    LaunchedEffect(Unit) {
        if (!AutoSyncOnce.done) {
            AutoSyncOnce.done = true
            val u = DriveFiles.get(ctx, DriveFiles.SYNC)
            if (u != null && DriveFiles.online(ctx)) try {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DriveFiles.read(ctx, u) }
                if (finishSync(u, text)) { if (!lastStale) { DriveFiles.stamp(ctx, DriveFiles.SYNC); syncAt = DriveFiles.at(ctx, DriveFiles.SYNC) } }
                else wrongSyncFile(u)
            } catch (e: Exception) { }
        }
    }
    val editAt = remember(s.editTick, syncAt) { DriveFiles.at(ctx, "edit") }
    val hasSync = DriveFiles.get(ctx, DriveFiles.SYNC) != null
    val unsent = editAt > syncAt
    // leaving the Teacher area with changes of today that are not on the PC yet: remind once a day
    fun leave() {
        val today = java.time.LocalDate.now()
        val todayStart = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (unsent && editAt >= todayStart && AutoSyncOnce.leaveAsked != today.toString()) { AutoSyncOnce.leaveAsked = today.toString(); askLeave = true }
        else onHome()
    }
    BackHandler { when { showTimer -> showTimer = false; showTT -> showTT = false; phone && sel != null -> sel = null; phone && tab != -1 -> tab = -1; else -> leave() } }
    fun backupNow() {
        val local = try { s.backup() } catch (e: Exception) { "(tablet copy failed: ${e.message})" }
        if (DriveFiles.get(ctx, DriveFiles.BACKUP) == null) {
            say("Saved on the tablet: $local\nNow choose where to keep the Drive copy (only this once).")
            backupCreator.launch("TeachingCompanion-tablet-backup.json"); return
        }
        try {
            val name = DriveFiles.backupToDrive(ctx, s)
            say("Backup saved on the tablet and in Drive ($name)." + if (DriveFiles.online(ctx)) "" else "\nNo internet now: Drive uploads it when the tablet is online.")
        } catch (e: Exception) {
            say("Saved on the tablet: $local\nThe Drive copy failed (${e.message}). Choose the Drive file again.")
            backupCreator.launch("TeachingCompanion-tablet-backup.json")
        }
    }


    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val r = readImport(ctx, uri)
                if (r.backup == null && r.workbook == null && r.sections.isEmpty()) say("No learner names found in this file")
                else imp = r
            } catch (e: Exception) { say("Import failed: " + e.message) }
        }
    }

    val ministryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try { ministry = readMinistry(ctx, uri) } catch (e: Exception) { say("Import failed: " + e.message) }
    }
    val menuItems: @Composable ColumnScope.(() -> Unit) -> Unit = { close ->
                        LearnerMenuItems(tools, { close() }) { leave() }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Header") }, onClick = { close(); settings = true })
                        DropdownMenuItem(text = { MenuTwoLines("💾 Backup now", DriveFiles.lastTime(ctx, DriveFiles.BACKUP).let { if (it.isEmpty()) (if (phone) "phone" else "tablet") + " + Google Drive" else "last Drive copy: $it" }) },
                            onClick = { close(); backupNow() })
                        DropdownMenuItem(text = { Text("Change the Drive backup file…") }, onClick = { close(); backupCreator.launch("TeachingCompanion-tablet-backup.json") })
                        DropdownMenuItem(text = { Text("Share a backup…") }, onClick = { close(); shareBackup(ctx, s) })
                        DropdownMenuItem(text = { Text("Trash (deleted learners)…") }, onClick = { close(); showTrash = true })
                        LearnerLockItem(s, { close() }) { say(it) }
                        DropdownMenuItem(text = { Text("Start a new school year…") }, onClick = { close(); showYear = true })
                        DropdownMenuItem(text = { Text("ⓘ About / get the latest version") }, onClick = { close(); try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1/releases"))) } catch (e: Exception) { } })
                        DropdownMenuItem(text = { MenuTwoLines("🔄 Sync now", DriveFiles.lastTime(ctx, DriveFiles.SYNC).let { if (it.isEmpty()) "with the PC, through Google Drive" else "last sync: $it" }) },
                            onClick = { close(); syncNow() })
                        DropdownMenuItem(text = { Text("Change the sync file…") }, onClick = { close(); syncPicker.launch(arrayOf("*/*")) })
                        DropdownMenuItem(text = { Text("Save sync file (first time)…") }, onClick = { close(); syncCreator.launch("TeachingCompanion-sync.json") })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("✅ Missing marks (all classes)…") }, onClick = { close(); showMissing = true })
                        DropdownMenuItem(text = { Text("🖨 Monthly attendance sheet (this class)…") }, onClick = { close(); showSheet = true })
                        DropdownMenuItem(
                            text = { Text("Theme: follow system" + if (s.themeMode == "system") "  ✓" else "") },
                            onClick = { close(); s.themeMode = "system"; s.save() })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Export Excel workbook (this class)") }, onClick = {
                            close()
                            say(try { "Saved: " + exportWorkbook(ctx, s, level, group) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — " + TermNames[term - 1].trimEnd('.')) }, onClick = {
                            close()
                            say(try { "Saved: " + exportPdf(ctx, s, level, group, listOf(term)) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — all 3 terms") }, onClick = {
                            close()
                            say(try { "Saved: " + exportPdf(ctx, s, level, group, listOf(1, 2, 3)) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export end-of-year cards (this class)") }, onClick = {
                            close()
                            say(try { "Saved: " + exportYearCards(ctx, s, level, group) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Export Excel — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            close()
                            say(try { "Saved: " + exportAllClassesWorkbook(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export marks notebook PDF — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            close()
                            say(try { "Saved: " + exportNotebookPdfAll(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            close()
                            say(try { "Saved: " + exportPdfAll(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
    }

    if (showTT) { TimetableScreen(s) { showTT = false }; return }
    if (showTimer) { ClassTimer({ showTimer = false }) { beepOnce() }; return }
    if (phone) PhoneShell(s, level, group, term, tab, sel, when { !hasSync -> Color(0xFF9E9E9E); unsent -> Color(0xFFFF9800); else -> Color(0xFF43A047) },
        onClass = { lv, gr, t -> level = lv; group = gr; term = t }, onTab = { tab = it }, onSel = { sel = it },
        a = PhoneActions(menu = { close -> menuItems(close) }, sync = { syncNow() }, timetable = { showTT = true }, pick = { showPick = true }, timer = { showTimer = true },
            importList = { picker.launch(arrayOf("*/*")) }, addLearners = { addL = true }, importMinistry = { ministryPicker.launch(arrayOf("*/*")) }))
    else Scaffold(topBar = {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Teaching Companion", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(20.dp))
                    TopTermChips(term) { term = it }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = MaterialTheme.colorScheme.onPrimary,
                actionIconContentColor = MaterialTheme.colorScheme.onPrimary, navigationIconContentColor = MaterialTheme.colorScheme.onPrimary),
            navigationIcon = { IconButton(onClick = { leave() }) { Text("⌂", fontSize = 26.sp, fontWeight = FontWeight.Bold) } },
            actions = {
                // sync button with a dot: green = all sent to the PC, orange = changes not sent yet, grey = no sync file chosen
                Box(Modifier.padding(end = 6.dp)) {
                    FilledTonalIconButton(onClick = { syncNow() }) { Text("🔄", fontSize = 20.sp) }
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(12.dp).clip(CircleShape)
                        .background(when { !hasSync -> Color(0xFF9E9E9E); unsent -> Color(0xFFFF9800); else -> Color(0xFF43A047) }))
                }
                FilledTonalButton(onClick = { showTT = true }, modifier = Modifier.padding(end = 6.dp)) { Text("🗓 Timetable", fontWeight = FontWeight.Bold) }
                // Always visible: tap to switch light <-> dark whenever you like
                FilledTonalIconButton(onClick = { s.themeMode = if (dark) "light" else "dark"; s.save() }) {
                    ThemeIcon(dark, LocalContentColor.current)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuItems { menu = false } }
                }
            }
        )
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SchoolSwitcher(s) { sel = null }
                Levels.forEach { FilterChip(level == it, { level = it; sel = null }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) }
                Spacer(Modifier.width(12.dp))
                Groups.forEach { FilterChip(group == it, { group = it; sel = null }, { Text("Group $it") }, modifier = Modifier.padding(end = 6.dp)) }
                if (groupsShown < AllGroups.size) AssistChip(onClick = { groupsShown++; s.save(); group = Groups.last(); sel = null }, label = { Text("＋ Class") })
                Spacer(Modifier.width(16.dp))
                NextLessonChip(s) { lv, gr -> level = lv; group = gr; tab = 5; query = ""; sel = null }
            }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(tab == 0, { tab = 0 }, { Text("Grid entry") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 1, { tab = 1 }, { Text("Learner card") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 2, { tab = 2 }, { Text("Marks notebook") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 3, { tab = 3 }, { Text("📊 Class insights") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 4, { tab = 4 }, { Text("🙋 Participation") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 5, { tab = 5 }, { Text("📅 Attendance") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 6, { tab = 6 }, { Text("⚡ Quick oral") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 7, { tab = 7 }, { Text("🪑 Seating") })
                Spacer(Modifier.width(16.dp))
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import list") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { addL = true }) { Text("+ Learners") }
                Spacer(Modifier.width(16.dp))
                OutlinedButton(onClick = { showPick = true }) { Text("🎲 Pick a learner") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { showTimer = true }) { Text("⏱ Timer") }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search a learner by name…") },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("✕") }
                        VoiceSearchButton(s) { l -> level = l.level; group = l.group; query = l.name; sel = null; s.openedLearner(l.id) }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            )
            if (nq.isEmpty()) RecentLearners(s) { l -> level = l.level; group = l.group; query = l.name; sel = null }
            if (nq.isNotEmpty()) {
                val elsewhere = Levels.flatMap { lv -> Groups.map { gr -> lv to gr } }
                    .filter { it != (level to group) }
                    .map { (lv, gr) -> Triple(lv, gr, s.classLearners(lv, gr).count { s.norm(it.name).contains(nq) }) }
                    .filter { it.third > 0 }
                if (elsewhere.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Also found in:  ", fontSize = 12.sp)
                    elsewhere.forEach { (lv, gr, n) ->
                        AssistChip(onClick = { level = lv; group = gr; sel = null }, label = { Text("$lv $gr · $n") }, modifier = Modifier.padding(end = 6.dp))
                    }
                }
            }
            if (list.isEmpty() && all.isNotEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learner matches “$query” in $level - Group $group") }
            else when (tab) {
                0 -> {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                        if (!(aloOn && level == "5PS")) skillsFor(level).forEachIndexed { i, sk -> FilterChip(skillIdx.coerceIn(0, skillsFor(level).lastIndex) == i, { skillIdx = i }, { Text(sk.name) }, modifier = Modifier.padding(end = 6.dp)) }
                        if (level == "5PS") { Spacer(Modifier.width(10.dp)); FilterChip(aloOn, { aloOn = !aloOn }, { Text(if (aloOn) "✕ Back to the grid" else "🅰 A.L.O exam") }) }
                    }
                    if (aloOn && level == "5PS") AloView(s, list, term)
                    else GridView(s, list, skillIdx.coerceIn(0, skillsFor(level).lastIndex), term, level, group)
                }
                1 -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val listW = if (maxWidth < 600.dp) 150.dp else 280.dp
                    Row(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.width(listW).fillMaxHeight()) {
                            itemsIndexed(list, key = { _, l -> l.id }) { _, l ->
                                ListItem(
                                    headlineContent = { Text("%02d  ".format(s.numberOf(l)) + l.name) },
                                    supportingContent = { StarRating(s.stars(l.id, term), 15.dp) },
                                    trailingContent = { Text(s.yearOverall(l.id)?.toString() ?: "--", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.tapOrHold({ sel = l.id; s.openedLearner(l.id) }) { s.plusOne(l, term) }
                                )
                            }
                        }
                        VerticalDivider()
                        val cur = list.find { it.id == sel }
                        if (cur == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Select a learner") }
                        else LearnerDetail(s, cur, term, { term = it }, level, group) { sel = null }
                    }
                }
                // Class insights (13 Dec 2026): exam and final result side by side when wide, one under the other when upright
                3 -> InsightsView(s, list, level, group, term, learnerList = true)
                4 -> ParticipationView(s, list, level, group, term)
                5 -> AttendanceView(s, list, level, group, term) { lv, gr -> level = lv; group = gr; query = ""; sel = null }
                6 -> QuickOralView(s, list, level, group, term)
                7 -> SeatingView(s, all, level, group)
                else -> NotebookView(s, list, level, group, term)
            }
        }
        UndoBar(s, Modifier.align(Alignment.BottomCenter))
        }
    }
    ministry?.let { found -> MinistryReview(s, found, { msg -> ministry = null; say(msg) }) { ministry = null } }
    if (showPick) RandomPickDialog(s, all, term) { showPick = false }
    if (showMissing) MissingMarksDialog(s, term, { showMissing = false }) { lv, gr -> level = lv; group = gr; tab = 0; query = ""; sel = null; showMissing = false }
    if (showSheet) MonthPickDialog("🖨 Monthly attendance · $level $group", { ym ->
        showSheet = false
        say(try { "Saved: " + exportAttendanceMonth(ctx, s, level, group, ym) } catch (e: Exception) { "Could not make the sheet: " + e.message })
    }) { showSheet = false }
    if (askLeave) AlertDialog(onDismissRequest = { askLeave = false }, title = { Text("🔔 Changes not on the PC yet") },
        text = { Text(if (hasSync) "You changed marks today and they are not synced with the PC yet. Sync now?" else "You changed marks today. No sync file is chosen yet: make a backup, or press 🔄 and choose TeachingCompanion-sync.json once.") },
        confirmButton = { Button({ askLeave = false; if (hasSync) { syncNow(); onHome() } else syncNow() }) { Text("🔄 Sync now") } },
        dismissButton = {
            Row {
                TextButton({ askLeave = false; backupNow() }) { Text("💾 Backup now") }
                TextButton({ askLeave = false; onHome() }) { Text("Leave anyway") }
            }
        })
    if (addL) LearnersDialog("Add learners to $level - Group $group", { names -> s.importNames(names, level, group); addL = false }, { addL = false })
    if (settings) SettingsDialog(s) { settings = false }
    LearnerDialogs(s, tools)
    if (showTrash) TrashDialog(s) { showTrash = false }
    if (showYear) NewYearDialog(s, { where -> showYear = false; say("New year started. Backup saved: $where") }, { showYear = false })
    sync?.let { ss ->
        ConflictDialog(ss.views, deviceName, ss.out.remoteDevice, { choices ->
            applyChoices(ctx, s, ss.out, choices)
            sync = null
            try { finishSync(ss.uri, ss.remoteText) } catch (e: Exception) { say("Sync failed: " + e.message) }
        }, { sync = null })
    }
    imp?.let { r ->
        if (r.workbook != null) {
            WorkbookImportDialog(previewWorkbook(r.workbook, level, group), {
                say(try { applyWorkbook(s, r.workbook, level, group) } catch (e: Exception) { "Import failed: " + e.message })
                imp = null
            }, { imp = null })
        } else if (r.backup != null) {
            AlertDialog(onDismissRequest = { imp = null }, title = { Text("Restore backup?") },
                text = { Text("This replaces all data currently in the app with the contents of this backup file.") },
                confirmButton = {
                    TextButton(onClick = {
                        try { s.restore(r.backup); say("Backup restored") }
                        catch (e: Exception) { say("Restore failed: " + e.message) }
                        imp = null
                    }) { Text("Restore") }
                },
                dismissButton = { TextButton(onClick = { imp = null }) { Text("Cancel") } })
        } else {
            ImportDialog(r, level, group, { picks, applyHeader ->
                var added = 0
                picks.forEach { (names, lv, gr) -> added += s.importNames(names, lv, gr) }
                if (applyHeader) { r.teacher?.let { s.teacher = it }; r.school?.let { if (s.schools.size <= 1) s.school = it }; r.year?.let { s.year = it }; s.save() }
                say("$added learners imported")
                imp = null
            }, { imp = null })
        }
    }
}

@Composable
fun GridView(s: Store, list: List<Learner>, si: Int, term: Int, level: String, group: String) {
    val sk = skillsFor(level)[si.coerceIn(0, skillsFor(level).lastIndex)]
    val ctx = LocalContext.current
    val feed = if (learnerSide) feedOfSkill(sk) else null
    val small = sk.criteria.size >= 7
    var confirmAll by remember { mutableStateOf(false) }
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet. Use Import list or + Learners.") }
        return
    }
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        if (feed != null) {
            val withGames = list.count { s.gameScore(it.id, term, feed) != null }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Games (Test mode): $withGames of ${list.size} learners have a result", fontSize = 12.sp)
                Spacer(Modifier.width(10.dp))
                FilledTonalButton(enabled = withGames > 0, onClick = {
                    var n = 0
                    list.forEach { l -> n += s.applyGameSkill(l.id, term, si) }
                    Toast.makeText(ctx, if (n == 0) "Nothing to fill: those boxes already have marks." else "$n empty box(es) filled from games.", Toast.LENGTH_LONG).show()
                }) { Text("Fill empty boxes from games") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(enabled = withGames > 0, onClick = { confirmAll = true }) { Text("Replace all from games") }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("N°", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
            Text("Learner’s Full Name", Modifier.width(240.dp), fontWeight = FontWeight.Bold)
            Text("Stars", Modifier.width(116.dp), fontWeight = FontWeight.Bold)
            if (feed != null) Text("Games", Modifier.width(110.dp), fontWeight = FontWeight.Bold)
            sk.criteria.forEach {
                Text(it, Modifier.weight(1f).padding(horizontal = 3.dp), fontSize = if (small) 9.sp else 11.sp, lineHeight = if (small) 11.sp else 13.sp, maxLines = if (small) 8 else 4,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        LazyColumn {
            itemsIndexed(list, key = { _, l -> l.id }) { _, l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(40.dp))
                    val away = s.absentToday(l)
                    Text(l.name + if (away) "  (absent)" else "", Modifier.width(240.dp).tapOrHold(null) { s.plusOne(l, term) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (away) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else Color.Unspecified)
                    Box(Modifier.width(116.dp)) { StarRating(s.stars(l.id, term), 21.dp) { s.setStars(l.id, term, it) } }
                    if (feed != null) {
                        val p = s.gameScore(l.id, term, feed)
                        var open by remember(l.id, term) { mutableStateOf(false) }
                        Box(Modifier.width(110.dp)) {
                            if (p == null) Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else {
                                AssistChip(onClick = { open = true }, label = { Text("$p% · ${s.letterFor(p)}", fontWeight = FontWeight.Bold) })
                                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                    s.critDetail(l.id, term, si).let { d -> if (d.isNotEmpty()) DropdownMenuItem(text = { Text(d, fontSize = 12.sp) }, enabled = false, onClick = {}) }
                                    DropdownMenuItem(text = { Text("Fill empty boxes from games (per criterion)") }, onClick = {
                                        open = false
                                        val n = s.applyGameSkill(l.id, term, si)
                                        Toast.makeText(ctx, if (n == 0) "Nothing to fill: boxes already have marks." else "$n box(es) filled.", Toast.LENGTH_SHORT).show()
                                    })
                                    DropdownMenuItem(text = { Text("Replace the boxes that have game results") }, onClick = {
                                        open = false
                                        s.applyGameSkill(l.id, term, si, overwrite = true)
                                        Toast.makeText(ctx, "Boxes replaced.", Toast.LENGTH_SHORT).show()
                                    })
                                }
                            }
                        }
                    }
                    sk.criteria.indices.forEach { c ->
                        val m = s.marks[s.key(l.id, term, si, c)]
                        Button(onClick = { s.cycle(l.id, term, si, c) }, modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (m == null) MaterialTheme.colorScheme.surfaceVariant else letterColor(m),
                                contentColor = if (m == null) MaterialTheme.colorScheme.onSurfaceVariant else Color.White)) {
                            Text(m ?: "–", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (confirmAll && feed != null) AlertDialog(onDismissRequest = { confirmAll = false }, title = { Text("Replace all ${sk.name} marks?") },
            text = { Text("Every box (criterion) that has a game result gets its game letter, replacing the letter you typed. Boxes without a game result, and learners with none, are not touched.") },
            confirmButton = { TextButton(onClick = {
                var n = 0
                list.forEach { l -> n += s.applyGameSkill(l.id, term, si, overwrite = true) }
                confirmAll = false
                Toast.makeText(ctx, "$n box(es) replaced from games.", Toast.LENGTH_LONG).show()
            }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancel") } })
    }
}

@Composable
fun LearnersDialog(title: String, onDone: (List<String>) -> Unit, onClose: () -> Unit) {
    var t by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text(title) },
        text = { OutlinedTextField(t, { t = it }, label = { Text("One full name per line") }, modifier = Modifier.fillMaxWidth().height(280.dp)) },
        confirmButton = { TextButton(onClick = { val names = t.lines().map { it.trim() }.filter { it.isNotEmpty() }; if (names.isNotEmpty()) onDone(names) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

@Composable
fun SettingsDialog(s: Store, onClose: () -> Unit) {
    var d by remember { mutableStateOf(s.directorate) }
    var sc by remember { mutableStateOf(s.school) }
    var y by remember { mutableStateOf(s.year) }
    var t by remember { mutableStateOf(s.teacher) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Grid header") },
        text = {
            Column {
                OutlinedTextField(d, { d = it }, label = { Text("Education Directorate of") })
                OutlinedTextField(sc, { sc = it }, label = { Text("School") })
                OutlinedTextField(y, { y = it }, label = { Text("Academic year") })
                OutlinedTextField(t, { t = it }, label = { Text("Teacher name (optional)") })
            }
        },
        confirmButton = { TextButton(onClick = { s.directorate = d; s.school = sc; s.year = y; s.teacher = t; s.save(); onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

/** Chip that shows the current school; tap it to switch school or to add / rename / remove schools. */
@Composable
fun SchoolSwitcher(s: Store, onChanged: () -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }
    Box(Modifier.padding(end = 8.dp)) {
        AssistChip(onClick = { open = true }, label = { Text("🏫 " + s.school.ifBlank { "School" }, maxLines = 1, overflow = TextOverflow.Ellipsis) })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            s.schools.forEach { sc ->
                DropdownMenuItem(
                    text = { Text(sc.name + if (sc.id == s.curSchool) "  ✓" else "") },
                    onClick = { open = false; s.setCurrentSchool(sc.id); onChanged() })
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Add or manage schools…") }, onClick = { open = false; manage = true })
        }
    }
    if (manage) SchoolsDialog(s, onChanged) { manage = false }
}

@Composable
fun SchoolsDialog(s: Store, onChanged: () -> Unit, onClose: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<School?>(null) }
    var msg by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Schools") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                s.schools.forEach { sc ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(sc.name + if (sc.id == s.curSchool) "  (current)" else "", fontWeight = FontWeight.Bold)
                            Text("${s.schoolLearnerCount(sc.id)} learners", fontSize = 12.sp)
                        }
                        TextButton(onClick = { renaming = sc }) { Text("Rename") }
                        TextButton(onClick = {
                            if (s.deleteSchool(sc.id)) { msg = ""; onChanged() }
                            else msg = "A school can only be removed when it has no learners, and the last school stays."
                        }) { Text("Remove") }
                    }
                }
                if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                OutlinedTextField(newName, { newName = it }, label = { Text("New school name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = {
                    if (s.addSchool(newName)) { newName = ""; msg = ""; onChanged() } else msg = "Type a name that is not already in the list."
                }) { Text("Add this school and switch to it") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } })
    renaming?.let { sc ->
        var nm by remember(sc.id) { mutableStateOf(sc.name) }
        AlertDialog(onDismissRequest = { renaming = null }, title = { Text("Rename school") },
            text = { OutlinedTextField(nm, { nm = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { s.renameSchool(sc.id, nm); renaming = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } })
    }
}


/** Writes the backup into the cache and opens the Android share sheet (Drive, WhatsApp, email, Bluetooth...). */
fun shareBackup(ctx: android.content.Context, s: Store) {
    try {
        s.save()
        val dir = java.io.File(ctx.cacheDir, "share").also { it.mkdirs() }
        val f = java.io.File(dir, (if (learnerSide) "" else "teacher-") + "backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".json")
        f.writeText(s.json())
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"; putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(android.content.Intent.createChooser(send, "Share backup").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) { android.widget.Toast.makeText(ctx, "Could not share: " + e.message, android.widget.Toast.LENGTH_LONG).show() }
}
