@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.UIManager

/** Messages that the tablet shows as toasts: shown in a bar at the bottom of the window. */
object ToastBus {
    var message by mutableStateOf<String?>(null)
    fun post(m: String) { message = m }
}

fun chooseFile(title: String): File? {
    val fc = JFileChooser()
    fc.dialogTitle = title
    return if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFile else null
}

fun chooseFolder(title: String, start: String): File? {
    val fc = JFileChooser()
    if (start.isNotBlank() && File(start).isDirectory) fc.currentDirectory = File(start)
    fc.dialogTitle = title
    fc.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    return if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFile else null
}

/** Kept for the whole run so the single-copy lock is never released early. */
private var appLock: java.nio.channels.FileLock? = null

fun main() {
    try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) } catch (e: Exception) { }
    val home = File(System.getProperty("user.home"))
    val appData = System.getenv("APPDATA")?.let { File(it) } ?: home
    val dataDir = File(appData, "TeachingCompanion").also { it.mkdirs() }
    // only ONE copy of the app at a time: two copies each keep their own data and overwrite each other's saves
    // (found 4 Dec 2026: an absence typed in one copy was wiped by the other). The lock goes away when the app closes.
    val lock = try { java.io.RandomAccessFile(File(dataDir, "app.lock"), "rw").channel.tryLock() } catch (e: Exception) { null }
    if (lock == null) {
        val pane = javax.swing.JOptionPane("Teaching Companion is already open.\nLook for its window on the taskbar.\n\n(Only one copy can be open, so nothing you type gets lost.)",
            javax.swing.JOptionPane.INFORMATION_MESSAGE)
        pane.createDialog(null, "Teaching Companion").apply { isAlwaysOnTop = true; isVisible = true; dispose() }
        kotlin.system.exitProcess(0)
    }
    appLock = lock
    val docs = File(home, "Documents").takeIf { it.isDirectory } ?: home
    val exportDir = File(docs, "TeachingCompanion")
    val ctx = Context(dataDir, exportDir)
    val store = Store(ctx).also { it.load() }
    val pc = PcSettings(dataDir)

    application {
        Window(
            onCloseRequest = {
                // one last quiet sync so the tablet gets everything entered on the PC
                val folder = pc.sharedFolder.takeIf { it.isNotBlank() }?.let { File(it) }
                if (folder != null && folder.isDirectory) {
                    try { pcSync(ctx, store, folder, pc.device, false) } catch (e: Exception) { }
                }
                SaveQueue.flush()
                exitApplication()
            },
            title = "Teaching Companion",
            state = rememberWindowState(size = DpSize(1400.dp, 860.dp))
        ) {
            val sys = isSystemInDarkTheme()
            val dark = when (store.themeMode) { "dark" -> true; "light" -> false; else -> sys }
            val dens = LocalDensity.current
            CompositionLocalProvider(LocalContext provides ctx, LocalDensity provides Density(dens.density, dens.fontScale * pc.textScale)) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                            DesktopApp(store, pc, ctx, dark)
                            ToastHost()
                            UpdateHost(dataDir)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BoxScope.ToastHost() {
    val m = ToastBus.message
    if (m != null) {
        LaunchedEffect(m) { delay(9000); if (ToastBus.message == m) ToastBus.message = null }
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(16.dp), shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp
        ) {
            Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m, color = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.widthIn(max = 760.dp))
                TextButton(onClick = { ToastBus.message = null }) { Text("OK") }
            }
        }
    }
}

// ---------- the app: same screens as the tablet, with Google Drive folder sync ----------
@Composable
fun DesktopApp(s: Store, pc: PcSettings, ctx: Context, dark: Boolean) {
    var level by remember { mutableStateOf(Levels[0]) }
    var group by remember { mutableStateOf(Groups[0]) }
    var tab by remember { mutableStateOf(0) }
    var nbField by remember { mutableStateOf<String?>(null) }   // Ctrl+O/R/W/E for the Marks notebook
    var nbTick by remember { mutableStateOf(0) }
    var skillIdx by remember { mutableStateOf(0) }
    var term by remember { mutableStateOf(1) }
    var sel by remember { mutableStateOf<String?>(null) }
    var addL by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var imp by remember { mutableStateOf<ImportResult?>(null) }
    var query by remember { mutableStateOf("") }
    var session by remember { mutableStateOf<SyncSession?>(null) }     // unresolved conflicts, if any
    var conflictOpen by remember { mutableStateOf(false) }
    var showGames by remember { mutableStateOf(false) }
    var showTT by remember { mutableStateOf(false) }
    var showPick by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showMissing by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var aloOn by remember { mutableStateOf(false) }   // 5PS A.L.O exam instead of the grid
    var raqBook by remember { mutableStateOf<Raqmana.Book?>(null) }   // Ministry marks file being filled
    val build = remember { PcUpdater.myBuild() }
    // keyboard: Ctrl+S = search, Enter = go to the learner, grid row / box
    val searchFocus = remember { FocusRequester() }
    val gridFocus = remember { FocusRequester() }
    var gridRow by remember { mutableStateOf(0) }
    var gridCol by remember { mutableStateOf(0) }
    var focusTick by remember { mutableStateOf(0) }
    var pickList by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }   // classes that contain the search text
    var pickIdx by remember { mutableStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf(if (pc.sharedFolder.isBlank()) "No shared folder yet" else "Not synced yet") }
    var rev by remember { mutableStateOf(0) }                          // bumped when the sync brought in new data
    val nq = s.norm(query)
    val all = s.classLearners(level, group)
    val list = if (nq.isEmpty()) all else all.filter { s.norm(it.name).contains(nq) }

    fun grabGrid() { focusTick++ }
    fun startPick() {
        val q = s.norm(query)
        if (q.isEmpty()) return
        val classes = Levels.flatMap { lv -> Groups.map { gr -> lv to gr } }.filter { (lv, gr) -> s.classLearners(lv, gr).any { s.norm(it.name).contains(q) } }
        if (classes.isEmpty()) return
        if (classes.size == 1) { level = classes[0].first; group = classes[0].second; sel = null; grabGrid() }
        else {
            pickList = classes; pickIdx = classes.indexOf(level to group).coerceAtLeast(0)
            level = classes[pickIdx].first; group = classes[pickIdx].second; sel = null; choosing = true
        }
    }

    fun say(m: String) = ToastBus.post(m)
    fun folderOrNull(): File? = pc.sharedFolder.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isDirectory }
    fun openFolder(f: File) { try { Desktop.getDesktop().open(f) } catch (e: Exception) { say("Could not open " + f.absolutePath) } }
    fun nowLabel() = SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun doSync(manual: Boolean) {
        val folder = folderOrNull()
        if (folder == null) {
            if (manual) say("Choose the shared Google Drive folder first: ⋮ menu → Shared folder…")
            return
        }
        try {
            val r = pcSync(ctx, s, folder, pc.device, manual || session == null)
            if (r.changed) rev++
            if (r.session != null) {
                session = r.session
                if (manual) conflictOpen = true
                syncStatus = "⚠ conflicts (${nowLabel()})"
                say(r.message)
            } else {
                session = null; conflictOpen = false
                syncStatus = "Synced ${nowLabel()}"
                if (manual || r.changed) say(r.message)
            }
        } catch (e: Exception) {
            syncStatus = "Sync error"
            if (manual) say("Sync failed: " + e.message + ". Is Google Drive for desktop running and the folder available?")
        }
    }

    // sync when the app opens, then every 2 minutes (paused while conflicts wait for a decision)
    LaunchedEffect(pc.sharedFolder, pc.autoSync) {
        if (pc.autoSync && pc.sharedFolder.isNotBlank()) {
            doSync(false)
            while (true) {
                delay(120_000)
                if (session == null) doSync(false)
            }
        }
    }

    fun backupNow() {
        val folder = folderOrNull()
        s.save()
        if (folder == null) { say("Saved: " + s.backup()); return }
        val dir = File(folder, "Backups").also { it.mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val f = File(dir, "backup-$stamp.json")
        f.writeText(s.json(), Charsets.UTF_8)
        say("Backup saved: " + f.absolutePath)
    }

    // weekly automatic backup (to the shared Google Drive folder when one is set, otherwise to Documents\TeachingCompanion)
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        if (s.learners.isNotEmpty() && now - s.lastAutoBackup >= 7L * 24 * 60 * 60 * 1000) {
            s.lastAutoBackup = now
            try { backupNow() } catch (e: Exception) { }
        }
    }

    // after a jump (search, skill) the keyboard goes to the first learner of the list
    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            gridRow = 0; gridCol = 0
            if (tab == 1) sel = list.firstOrNull()?.id
            if (tab == 0) try { gridFocus.requestFocus() } catch (e: Exception) { }
        }
    }
    LaunchedEffect(Unit) { try { gridFocus.requestFocus() } catch (e: Exception) { } }

    if (showTT) { TimetableScreen(s) { showTT = false }; return }
    if (showTimer) { ClassTimer({ showTimer = false }) { java.awt.Toolkit.getDefaultToolkit().beep() }; return }
    Scaffold(topBar = {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Teaching Companion", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(20.dp))
                    TopTermChips(term) { term = it }
                }
            },
            actions = {
                session?.let { ss ->
                    TextButton(onClick = { conflictOpen = true }) {
                        Text("⚠ ${ss.views.size} conflict(s): decide", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                // text size for the whole app
                OutlinedButton({ pc.textScale = (pc.textScale - 0.1f).coerceAtLeast(0.85f); pc.save() }, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.padding(end = 4.dp)) { Text("A−") }
                OutlinedButton({ pc.textScale = (pc.textScale + 0.1f).coerceAtMost(1.5f); pc.save() }, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.padding(end = 8.dp)) { Text("A+", fontWeight = FontWeight.Bold) }
                Text(syncStatus, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp))
                FilledTonalButton(onClick = { doSync(true) }) { Text("Sync now") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = { showTT = true }, modifier = Modifier.padding(end = 6.dp)) { Text("🗓 Timetable", fontWeight = FontWeight.Bold) }
                FilledTonalIconButton(onClick = { s.themeMode = if (dark) "light" else "dark"; s.save() }) {
                    ThemeIcon(dark, LocalContentColor.current)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Shared folder (Google Drive)…") }, onClick = {
                            menu = false
                            chooseFolder("Choose the shared Google Drive folder", pc.sharedFolder)?.let {
                                pc.sharedFolder = it.absolutePath; pc.save()
                                say("Shared folder set: " + it.absolutePath)
                                doSync(true)
                            }
                        })
                        DropdownMenuItem(text = { Text("Auto-sync every 2 min: " + if (pc.autoSync) "ON  ✓" else "OFF") }, onClick = {
                            menu = false; pc.autoSync = !pc.autoSync; pc.save()
                        })
                        DropdownMenuItem(text = { Text("Open shared folder") }, onClick = {
                            menu = false
                            val f = folderOrNull()
                            if (f == null) say("No shared folder chosen yet") else openFolder(f)
                        })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Learner games and marks…") }, onClick = { menu = false; showGames = true })
                        DropdownMenuItem(text = { Text("Header") }, onClick = { menu = false; settings = true })
                        DropdownMenuItem(text = { Text("Backup now (to the shared folder)") }, onClick = { menu = false; backupNow() })
                        DropdownMenuItem(text = { Text("✅ Missing marks (all classes)…") }, onClick = { menu = false; showMissing = true })
                        DropdownMenuItem(text = { Text("🖨 Monthly attendance sheet (this class)…") }, onClick = { menu = false; showSheet = true })
                        DropdownMenuItem(
                            text = { Text("Theme: follow system" + if (s.themeMode == "system") "  ✓" else "") },
                            onClick = { menu = false; s.themeMode = "system"; s.save() })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Export Excel workbook (this class)") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportWorkbook(ctx, s, level, group) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — " + TermNames[term - 1].trimEnd('.')) }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportPdf(ctx, s, level, group, listOf(term)) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — all 3 terms") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportPdf(ctx, s, level, group, listOf(1, 2, 3)) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export end-of-year cards (this class)") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportYearCards(ctx, s, level, group) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Export Excel — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportAllClassesWorkbook(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export marks notebook PDF — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportNotebookPdfAll(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("Export grid PDF — ALL classes (" + TermNames[term - 1].trimEnd('.') + ")") }, onClick = {
                            menu = false
                            say(try { "Saved: " + exportPdfAll(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message })
                        })
                        DropdownMenuItem(text = { Text("📄 Fill the Ministry marks file (Arabic Excel)…") }, onClick = {
                            menu = false
                            val fc = JFileChooser(File(System.getProperty("user.home"), "Downloads").takeIf { it.isDirectory })
                            fc.dialogTitle = "Choose the Ministry marks file (وثيقة حجز النقاط)"
                            fc.fileFilter = javax.swing.filechooser.FileNameExtensionFilter("Excel (xlsx)", "xlsx")
                            if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                try {
                                    val b = Raqmana.read(fc.selectedFile, s, File(ctx.filesDir, "raqmana-ids.json"))
                                    if (b.sheets.isEmpty()) say("No class sheet found in this file (it should be the Ministry marks file).") else raqBook = b
                                } catch (e: Exception) { say("Could not read the file: " + e.message) }
                            }
                        })
                        DropdownMenuItem(text = { Text("Open exports folder") }, onClick = {
                            menu = false; ctx.exportDir.mkdirs(); openFolder(ctx.exportDir)
                        })
                        DropdownMenuItem(text = { Text("ⓘ About / get the latest version") }, onClick = { menu = false; PcUpdater.showAbout = true })
                    }
                }
            }
        )
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
        Column(Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) false
            else if (e.isCtrlPressed && e.key == Key.S) { try { searchFocus.requestFocus() } catch (x: Exception) { }; true }
            else if (e.isCtrlPressed && e.key == Key.Z) { if (s.undo() != null) rev++; true }
            else if (e.isCtrlPressed && tab == 2 && e.key in listOf(Key.O, Key.R, Key.W, Key.E)) {
                choosing = false; nbField = when (e.key) { Key.O -> "0"; Key.R -> "1"; Key.W -> "2"; else -> "3" }; nbTick++; true }
            else if (choosing) when (e.key) {
                Key.DirectionRight -> { pickIdx = (pickIdx + 1) % pickList.size; level = pickList[pickIdx].first; group = pickList[pickIdx].second; sel = null; true }
                Key.DirectionLeft -> { pickIdx = (pickIdx - 1 + pickList.size) % pickList.size; level = pickList[pickIdx].first; group = pickList[pickIdx].second; sel = null; true }
                Key.Enter -> { choosing = false; grabGrid(); true }
                Key.Escape -> { choosing = false; true }
                else -> false
            } else false
        }) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SchoolSwitcher(s) { sel = null; rev++ }
                Levels.forEach { FilterChip(level == it, { level = it; sel = null }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) }
                Spacer(Modifier.width(12.dp))
                Groups.forEach { FilterChip(group == it, { group = it; sel = null }, { Text("Group $it") }, modifier = Modifier.padding(end = 6.dp)) }
                if (groupsShown < AllGroups.size) AssistChip(onClick = { groupsShown++; s.save(); group = Groups.last(); sel = null }, label = { Text("＋ Class") })
                Spacer(Modifier.width(16.dp))
                NextLessonChip(s) { lv, gr -> level = lv; group = gr; tab = 5; query = ""; sel = null }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(tab == 0, { tab = 0 }, { Text("Grid entry") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 1, { tab = 1 }, { Text("Learner card") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 2, { tab = 2 }, { Text("Marks notebook") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 3, { tab = 3 }, { Text("📊 Class insights") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 4, { tab = 4 }, { Text("🙋 Participation") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 5, { tab = 5 }, { Text("📅 Attendance") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(tab == 6, { tab = 6 }, { Text("⚡ Quick oral") }, modifier = Modifier.padding(end = 6.dp))
                Spacer(Modifier.width(16.dp))
                OutlinedButton(onClick = {
                    chooseFile("Choose a class list, Excel workbook or backup file")?.let { f ->
                        try {
                            val r = readImport(ctx, Uri(f))
                            if (r.backup == null && r.workbook == null && r.sections.isEmpty()) say("No learner names found in this file")
                            else imp = r
                        } catch (e: Exception) { say("Import failed: " + e.message) }
                    }
                }) { Text("Import list") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { addL = true }) { Text("+ Learners") }
                Spacer(Modifier.width(16.dp))
                OutlinedButton(onClick = { showPick = true }) { Text("🎲 Pick a learner") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { showTimer = true }) { Text("⏱ Timer") }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it; choosing = false; gridRow = 0 }, singleLine = true,
                placeholder = { Text("Search a learner by name…   (Ctrl+S)") },
                trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("✕") } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).focusRequester(searchFocus)
                    .onPreviewKeyEvent { e -> if (!choosing && e.type == KeyEventType.KeyDown && e.key == Key.Enter) { startPick(); true } else false }
            )
            if (nq.isEmpty()) RecentLearners(s) { l -> level = l.level; group = l.group; query = l.name; sel = null; grabGrid() }
            if (choosing) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Several classes match. ◀ ▶ to choose, Enter to open, Esc to cancel:  ", fontSize = 12.sp)
                pickList.forEachIndexed { i, (lv, gr) ->
                    FilterChip(i == pickIdx, { pickIdx = i; level = lv; group = gr; sel = null }, { Text("$lv $gr · ${s.classLearners(lv, gr).count { s.norm(it.name).contains(nq) }}") }, modifier = Modifier.padding(end = 6.dp))
                }
            }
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
            // the key makes every field reload when the sync brought in new values
            key(rev) {
                if (list.isEmpty() && all.isNotEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learner matches “$query” in $level - Group $group") }
                else when (tab) {
                    0 -> {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                            val alo = aloOn && level == "5PS"
                            if (!alo) {
                                skillsFor(level).forEachIndexed { i, sk -> FilterChip(skillIdx.coerceIn(0, skillsFor(level).lastIndex) == i, { skillIdx = i; grabGrid() }, { Text(sk.name) }, modifier = Modifier.padding(end = 6.dp)) }
                                Spacer(Modifier.width(16.dp))
                                Text("After a letter:  ", fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
                                FilterChip(!pc.gridDown, { pc.gridDown = false; pc.save(); grabGrid() }, { Text("→ next criterion") }, modifier = Modifier.padding(end = 6.dp))
                                FilterChip(pc.gridDown, { pc.gridDown = true; pc.save(); grabGrid() }, { Text("↓ next learner") })
                            }
                            if (level == "5PS") { Spacer(Modifier.width(16.dp)); FilterChip(aloOn, { aloOn = !aloOn }, { Text(if (aloOn) "✕ Back to the grid" else "🅰 A.L.O exam") }) }
                        }
                        if (aloOn && level == "5PS") AloView(s, list, term) else PcGridView(s, list, skillIdx.coerceIn(0, skillsFor(level).lastIndex), term, level, group, gridRow, gridCol, { r, c -> gridRow = r; gridCol = c }, gridFocus, pc.gridDown)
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
                    3 -> PcInsights(s, list, level, group, term)
                    4 -> ParticipationView(s, list, level, group, term)
                    5 -> AttendanceView(s, list, level, group, term) { lv, gr -> level = lv; group = gr; query = ""; sel = null }
                    6 -> QuickOralView(s, list, level, group, term)
                    else -> NotebookView(s, list, level, group, term, nbField, nbTick)
                }
            }
        }
        // Undo bar: after a sync or an undo the fields reload (rev)
        UndoBar(s, Modifier.align(Alignment.BottomCenter)) { rev++ }
        }
    }
    if (showPick) RandomPickDialog(s, all, term) { showPick = false }
    if (showMissing) MissingMarksDialog(s, term, { showMissing = false }) { lv, gr -> level = lv; group = gr; tab = 0; query = ""; sel = null; showMissing = false }
    if (showSheet) MonthPickDialog("🖨 Monthly attendance · $level $group", { ym ->
        showSheet = false
        say(try { "Saved: " + exportAttendanceMonth(ctx, s, level, group, ym) } catch (e: Exception) { "Could not make the sheet: " + e.message })
    }) { showSheet = false }
    raqBook?.let { b -> RaqmanaDialog(s, b, term, ctx.exportDir, File(ctx.filesDir, "raqmana-ids.json")) { msg ->
        raqBook = null; if (msg.isNotEmpty()) { say(msg); if (msg.startsWith("Saved")) openFolder(ctx.exportDir) } } }
    DataProblemDialog(s)
    if (build > pc.seen) WhatsNewDialog(pc.seen) { pc.seen = build; pc.save() }

    if (addL) LearnersDialog("Add learners to $level - Group $group", { names -> s.importNames(names, level, group); addL = false }, { addL = false })
    if (settings) SettingsDialog(s) { settings = false }
    if (showGames) PcGameResultsDialog(s) { showGames = false; rev++ }

    // conflicts found by the sync: the Excel report is already saved next to the sync file; decide here
    session?.let { ss ->
        if (conflictOpen) ConflictDialog(ss.views, pc.device, ss.out.remoteDevice, { choices ->
            applyChoices(ctx, s, ss.out, choices)
            conflictOpen = false
            session = null
            rev++
            doSync(true)
        }, { conflictOpen = false })
    }

    imp?.let { r ->
        if (r.workbook != null) {
            WorkbookImportDialog(previewWorkbook(r.workbook, level, group), {
                say(try { applyWorkbook(s, r.workbook, level, group) } catch (e: Exception) { "Import failed: " + e.message })
                rev++
                imp = null
            }, { imp = null })
        } else if (r.backup != null) {
            AlertDialog(onDismissRequest = { imp = null }, title = { Text("Restore backup?") },
                text = { Text("This replaces all data currently in the app with the contents of this backup file. A safety copy of the current data is saved first.") },
                confirmButton = {
                    TextButton(onClick = {
                        try {
                            val safety = s.backup()
                            s.restore(r.backup)
                            rev++
                            say("Backup restored. Your previous data was saved as $safety")
                        } catch (e: Exception) { say("Restore failed: " + e.message) }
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
