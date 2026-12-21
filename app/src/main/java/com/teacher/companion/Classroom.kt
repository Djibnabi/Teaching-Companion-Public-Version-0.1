@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.teacher.companion

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/*
 * Small classroom helpers shared by the tablet and the PC (build 1024):
 * undo bar, absent-today check, hold-a-name for +1 participation, random learner, class timer,
 * next lesson chip, missing marks check, "what's new" after an update.
 */

// ---------------- absent today ----------------
/** True when the learner is marked absent today (in any term). Used to grey the name out for the rest of the day. */
fun Store.absentToday(l: Learner): Boolean {
    val today = LocalDate.now().toString()
    return (1..3).any { t -> nget(l.id, t, "ad").split(",").any { it.trim() == today } }
}

// ---------------- hold a name: +1 participation ----------------
fun Store.plusOne(l: Learner, term: Int) {
    val p = nget(l.id, term, "pt").toIntOrNull() ?: 0
    nset(l.id, term, "pt", (p + 1).toString())
}

/** Tap does [onTap] (if any); press and hold does [onHold]. */
fun Modifier.tapOrHold(onTap: (() -> Unit)?, onHold: () -> Unit): Modifier = combinedClickable(onClick = { onTap?.invoke() }, onLongClick = onHold)

// ---------------- undo bar ----------------
/** Shows the last change for a few seconds with an Undo button (also the feedback for "hold a name = +1"). */
@Composable
fun UndoBar(s: Store, modifier: Modifier = Modifier, onUndone: () -> Unit = {}) {
    val last = s.undoSteps.lastOrNull()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(last?.at) {
        now = System.currentTimeMillis()
        while (last != null && System.currentTimeMillis() - last.at < 9000) { delay(500); now = System.currentTimeMillis() }
    }
    if (last == null || now - last.at >= 8000) return
    Row(modifier.padding(12.dp).widthIn(max = 700.dp).background(Color(0xFF263238), RoundedCornerShape(16.dp)).padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(last.label + if (last.changes.size > 1 && !last.label.contains("absence") && !last.label.contains("late")) "  (+${last.changes.size - 1} more)" else "",
            color = Color.White, fontSize = 15.sp, maxLines = 2, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(10.dp))
        TextButton({ if (s.undo() != null) onUndone() }) { Text("↶ Undo", color = Color(0xFF80DEEA), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
    }
}

// ---------------- random learner ----------------
private object PickMemory { val drawn = HashMap<String, Set<String>>() }

/** Picks a learner at random from the learners present today; nobody twice until everyone has had a turn. */
@Composable
fun RandomPickDialog(s: Store, list: List<Learner>, term: Int, onClose: () -> Unit) {
    val key = list.firstOrNull()?.let { "${it.level}|${it.group}" } ?: ""
    val present = list.filter { !s.absentToday(it) }
    var shown by remember { mutableStateOf<Learner?>(null) }
    var rolling by remember { mutableStateOf(0) }
    var plus by remember { mutableStateOf(false) }
    fun draw(): Learner? {
        if (present.isEmpty()) return null
        var seen = PickMemory.drawn[key].orEmpty().filter { id -> present.any { it.id == id } }.toSet()
        var pool = present.filter { it.id !in seen }
        if (pool.isEmpty()) { seen = emptySet(); pool = present.filter { it.id != shown?.id }.ifEmpty { present } }
        val l = pool.random()
        PickMemory.drawn[key] = seen + l.id
        return l
    }
    LaunchedEffect(rolling) {
        if (present.isEmpty()) return@LaunchedEffect
        plus = false
        repeat(12) { shown = present.random(); delay(60L + it * 12L) }   // a short shuffle on screen
        shown = draw()
    }
    AlertDialog(onDismissRequest = onClose, title = { Text("🎲 Who answers?") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (present.isEmpty()) Text("Nobody present in this class today.", fontSize = 16.sp)
                else {
                    val l = shown
                    Text(l?.name ?: "", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                        color = if (l?.gender == "F") Color(0xFFE91E63) else Color(0xFF1E88E5), modifier = Modifier.padding(vertical = 18.dp))
                    val absent = list.size - present.size
                    Text("${present.size} present" + (if (absent > 0) " · $absent absent today (never picked)" else "") +
                        " · nobody is picked twice until everyone has had a turn", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    if (l != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton({ if (!plus) { s.plusOne(l, term); plus = true } }, enabled = !plus) { Text(if (plus) "🙋 +1 given" else "🙋 +1 participation") }
                    }
                }
            }
        },
        confirmButton = { if (present.isNotEmpty()) Button({ rolling++ }) { Text("🎲 Pick again", fontSize = 17.sp) } },
        dismissButton = { TextButton(onClose) { Text("Close") } })
}

// ---------------- class timer ----------------
/** Full-screen countdown for pair work or a quick test. [beep] sounds when the time is up. */
@Composable
fun ClassTimer(onClose: () -> Unit, beep: () -> Unit) {
    var total by remember { mutableStateOf(120) }
    var left by remember { mutableStateOf(120) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        while (running && left > 0) {
            delay(1000); left--
            if (left == 0) { running = false; repeat(3) { beep(); delay(450) } }
        }
    }
    val done = left == 0
    val bg = when { done -> Color(0xFFC62828); left <= 10 && running -> Color(0xFFEF6C00); else -> Color(0xFF0B6B57) }
    Box(Modifier.fillMaxSize().background(bg)) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(if (done) "Time's up!" else "⏱ Timer", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("%d:%02d".format(left / 60, left % 60), color = Color.White, fontSize = 170.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(1, 2, 3, 5).forEach { m ->
                    Box(Modifier.size(84.dp).background(if (total == m * 60) Color.White else Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable { total = m * 60; left = m * 60; running = false }, contentAlignment = Alignment.Center) {
                        Text("$m min", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = if (total == m * 60) bg else Color.White)
                    }
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton({ left = (left - 30).coerceAtLeast(0) }) { Text("−30 s", color = Color.White, fontSize = 18.sp) }
                OutlinedButton({ left += 30 }) { Text("+30 s", color = Color.White, fontSize = 18.sp) }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button({ if (done) { left = total; running = true } else running = !running }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = bg),
                    modifier = Modifier.height(64.dp).width(220.dp)) { Text(if (running) "⏸ Pause" else if (done) "↻ Again" else "▶ Start", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold) }
                OutlinedButton({ running = false; left = total }, modifier = Modifier.height(64.dp)) { Text("Reset", color = Color.White, fontSize = 22.sp) }
            }
        }
        TextButton(onClose, Modifier.align(Alignment.TopStart).padding(8.dp)) { Text("‹ Back", color = Color.White, fontSize = 20.sp) }
    }
}

// ---------------- next lesson ----------------
class NextLesson(val date: LocalDate, val lesson: DayLesson, val now: Boolean)

/** The lesson going on now, or the next one in the coming 7 days (from the timetable). */
fun Store.nextLesson(): NextLesson? {
    val today = LocalDate.now()
    val mins = LocalTime.now().let { it.hour * 60 + it.minute }
    for (d in 0..7) {
        val dd = today.plusDays(d.toLong())
        val ls = lessonsOn(dd).filter { curSchool.isEmpty() || it.school.isEmpty() || it.school == curSchool }
        val l = if (d == 0) ls.firstOrNull { it.end > mins } else ls.firstOrNull()
        if (l != null) return NextLesson(dd, l, d == 0 && l.start - 10 <= mins)
    }
    return null
}

fun nextLessonText(n: NextLesson): String {
    val d = LocalDate.now()
    val day = when (n.date) { d -> ""; d.plusDays(1) -> "tomorrow "; else -> n.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " }
    return (if (n.now) "Now: " else "Next: ") + "${n.lesson.level} ${n.lesson.group} · $day${hm(n.lesson.start)}–${hm(n.lesson.end)}"
}

/** A small chip for the top bar: tap = open that class on Attendance. */
@Composable
fun NextLessonChip(s: Store, onGo: (String, String) -> Unit) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    val n = remember(tick, s.tt.size) { s.nextLesson() } ?: return
    AssistChip(onClick = { onGo(n.lesson.level, n.lesson.group) }, label = { Text(nextLessonText(n) + "  ›", fontWeight = FontWeight.Bold, maxLines = 1) },
        colors = AssistChipDefaults.assistChipColors(containerColor = if (n.now) Color(0xFFFFE082) else MaterialTheme.colorScheme.surface, labelColor = if (n.now) Color(0xFF1B1B1F) else MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.padding(end = 8.dp))
}

// ---------------- missing marks ----------------
class MissingLine(val learner: Learner, val grid: String, val notebook: String)

fun Store.missingMarks(level: String, group: String, term: Int): List<MissingLine> {
    val skills = skillsFor(level)
    val nbNames = listOf("0" to "oral", "1" to "reading", "2" to "writing", "3" to "exam")
    return classLearners(level, group).mapNotNull { l ->
        val g = skills.mapIndexedNotNull { si, sk ->
            val empty = sk.criteria.indices.count { ci -> marks[key(l.id, term, si, ci)].isNullOrEmpty() }
            when (empty) { 0 -> null; sk.criteria.size -> "${sk.name}: all empty"; else -> "${sk.name}: $empty empty" }
        }.joinToString("; ")
        val n = nbNames.filter { nget(l.id, term, it.first).isBlank() }.joinToString(", ") { it.second }
        if (g.isEmpty() && n.isEmpty()) null else MissingLine(l, g, n)
    }
}

/** Before printing the grids: which learners still have empty boxes, class by class. */
@Composable
fun MissingMarksDialog(s: Store, term: Int, onClose: () -> Unit, onGo: (String, String) -> Unit) {
    val classes = Levels.flatMap { lv -> Groups.map { gr -> lv to gr } }.filter { (lv, gr) -> s.classLearners(lv, gr).isNotEmpty() }
    var open by remember { mutableStateOf<Pair<String, String>?>(null) }
    AlertDialog(onDismissRequest = onClose, title = { Text("✅ Missing marks · " + TermNames[term - 1].trimEnd('.')) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (classes.isEmpty()) Text("No learners yet.")
                classes.forEach { (lv, gr) ->
                    val miss = s.missingMarks(lv, gr, term)
                    val total = s.classLearners(lv, gr).size
                    val ok = miss.isEmpty()
                    Row(Modifier.fillMaxWidth().background(if (ok) Color(0xFFE8F5E9) else Color(0xFFFFF3E0), RoundedCornerShape(12.dp))
                        .clickable { open = if (open == lv to gr) null else lv to gr }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$lv $gr", fontWeight = FontWeight.ExtraBold, color = Color(0xFF1B1B1F), modifier = Modifier.width(90.dp))
                        Text(if (ok) "✓ everything filled" else "${miss.size} of $total learners have empty boxes", color = if (ok) Color(0xFF2E7D32) else Color(0xFFBF360C), modifier = Modifier.weight(1f))
                        if (!ok) Text(if (open == lv to gr) "▲" else "▼", color = Color(0xFF1B1B1F))
                    }
                    if (open == lv to gr) {
                        miss.forEach { m ->
                            Column(Modifier.padding(start = 12.dp, bottom = 4.dp)) {
                                Text(m.learner.name, fontWeight = FontWeight.SemiBold)
                                if (m.grid.isNotEmpty()) Text("Grid · " + m.grid, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (m.notebook.isNotEmpty()) Text("Notebook · no " + m.notebook + " mark", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        TextButton({ onGo(lv, gr) }) { Text("Open $lv $gr ›") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Close") } })
}

// ---------------- what's new ----------------
/** Shown once after an update: the changes of every build newer than the one used before. Newest first. */
val WhatsNew: List<Pair<Int, List<String>>> = listOf(
    1062 to listOf(
        "Class insights: \"📊 Excel – all classes\" saves every class of your school in one report (a summary of all classes and levels first, then each class's Exam and Final result with pie charts) - in English and in Arabic. \"📊 Excel – this class\" still saves only the class on screen.",
    ),
    1061 to listOf(
        "Class insights is in English only now. \"📊 Export to Excel\" saves TWO reports: one all in English, one all in Arabic (right to left, pupils' official Arabic names, Arabic remark).",
    ),
    1058 to listOf(
        "Class insights is new: the whole class first, Exam and Final result (المعدل) side by side, each with a pie chart of the marks, Success / Failures buttons that show the names (with age), absences and your remark in English and Arabic (\"Write a draft for me\"). Girls and boys and the other classes are folded at the bottom. \"📊 Export to Excel\" saves it all with the pie charts.",
        "Marks notebook: type j (justified) or u (unjustified) in the Exam box when a pupil missed the exam - it shows \"Justified absence – غياب مبرر\". On the tablet, mark absences in Class insights.",
        "Pupils' ages come from their birth dates in the Ministry marks file.",
    ),
    1048 to listOf(
        "PC - Check tests: each sheet's Class box now chooses the names (Class 2 = Group A, Class 3 = Group B), so a mixed pile is fine. If the box is not clear it says so in yellow and uses the class you chose. Pupils' names are now matched with their official Arabic names.",
    ),
    1047 to listOf(
        "5PS: the A.L.O exam assessment. In Grid entry press \"🅰 A.L.O exam\": the same criteria as the 5PS grid, letters A/B/C/D only, no score. It changes nothing else (not the grid, not the exam mark).",
        "Faster: saving now happens in the background, so tapping letters and typing marks no longer waits for the whole file to be written.",
    ),
    1046 to listOf(
        "Menu: export ALL classes at once - one Excel file (a summary + one sheet per class) and one marks notebook PDF / grid PDF for every class.",
        "PC menu: \"Fill the Ministry marks file\" - choose the Arabic marks file (وثيقة حجز النقاط) and the app puts the marks and remarks into an exact copy in the exports folder. Names are matched by sound; doubtful ones are shown for you to check first.",
    ),
    1045 to listOf(
        "Remarks: the old \"Suggest remarks\" button in Class insights is gone - it saved remarks that then did not change with the marks. Remarks now always follow the Result unless you choose a different one yourself.",
    ),
    1044 to listOf(
        "Remark wording: 5 to 6.4 is now \"Average.\" and under 5 is \"Not enough.\"",
    ),
    1043 to listOf(
        "Marks notebook: the Remark now fills itself from the Result (marked \"auto\") and changes when the marks change. Tap it to choose another remark; \"Back to the automatic remark\" undoes your choice. It is also used in the PDF, Excel and learner card.",
    ),
    1042 to listOf(
        "Marks notebook (PC): press Ctrl+S, type a name, press Enter, then Ctrl+O, Ctrl+R, Ctrl+W or Ctrl+E to jump straight to that pupil's Oral, Reading, Writing or Exam box. No need to click a box first.",
    ),
    1041 to listOf(
        "PC app: new 📝 Check tests tab. Scan the paper tests (2 pupils per page), and the reading AI on this PC marks them and reads the names. Check the yellow parts, then put the letters in the grid (Written Comprehension 5) or save to Excel.",
    ),
    1040 to listOf(
        "Sync is now much safer: every mark remembers WHEN it was typed, and the newest one always wins. An old copy from Google Drive can no longer delete marks or bring back an older score; a mark disappears only when you delete it yourself.",
        "Before every sync that changes something, a safety copy of your data is kept (the last 60), with a log of every exam mark a sync changed.",
        "If the data file is ever damaged, the app brings it back from the newest safety copy and never syncs an empty state.",
        "Marks notebook keyboard shortcuts: Ctrl+O oral, Ctrl+R reading, Ctrl+W writing, Ctrl+E exam (same learner, or the first one).",
    ),
    1039 to listOf(
        "Fixed: marks that arrive by sync (or undo) now show in the Marks notebook boxes at once – before, a box kept showing its old value until you left the screen.",
        "Tablet sync is safer: it only writes to the sync file when it has something new, and if Google Drive hands it an older copy than one it has already seen, it stops and tells you instead of writing the old copy back.",
    ),
    1037 to listOf(
        "Tablet: Class insights now shows the learner list painted green (5 or more) / red (under 5) with each learner's exam mark and result – on the right when the tablet is sideways, under the charts when it is upright.",
    ),
    1036 to listOf(
        "Tablet: the app is now the fast build – scrolling in Grid entry and the Marks notebook is smooth (it gets even smoother a day after an update, once Android has tuned it).",
    ),
    1034 to listOf(
        "Class insights: new \"Final results\" chart (exam + evaluation together), success / fail in %, per class, level and all levels, girls and boys.",
        "PC: in \"Results over the year\" each learner's row is painted green (5 or more) or red (under 5), by the exam or the final result of the term; the exam mark is shown next to the name.",
    ),
    1032 to listOf(
        "Class insights: new \"Exam results\" chart – success (exam 5 or more) and fail (under 5) in %, for this class, each level (A + B together), each class and all levels, with girls and boys.",
    ),
    1031 to listOf(
        "Sync is safer: if the shared file is suddenly missing many marks this device has (an old copy from Drive), they are kept and sent back instead of being deleted.",
    ),
    1030 to listOf(
        "Quick oral: the remark under each score is now: below 5 Not enough · 5–5.5 Average · 6–7.5 A good pupil · 8–9 A very good pupil · 9.5–10 An excellent pupil.",
    ),
    1028 to listOf(
        "Seating (tablet): each row of desks has its own ＋ / － (one desk more or less, 1 to 8 desks, so a learner can sit alone) and 🗑 (remove that row); ＋ Add a row at the back adds one more row behind the last one. Rows are numbered from the board. Saved for each class. A big class starts with enough rows for everyone.",
    ),
    1026 to listOf(
        "Tablet: if the backup file was chosen as the sync file by mistake, the app now says so and asks for TeachingCompanion-sync.json the next time you press 🔄 Sync now.",
        "The 'Next lesson' button in the top bar can be read in dark mode.",
    ),
    1024 to listOf(
        "↶ Undo: after any mark, absence or star, an Undo button shows for a few seconds (PC: Ctrl+Z too).",
        "Learners absent today are greyed out in Grid entry, Quick oral and the games, and never picked at random.",
        "🎲 button: picks a learner at random from those present. ⏱ button: big timer (1, 2, 3, 5 min).",
        "Press and hold a learner's name (Grid entry, Attendance, Quick oral, Learner card) = 🙋 +1 participation.",
        "Next lesson from your timetable in the top bar: tap it to open that class on Attendance.",
        "Last 5 learners you opened are shown under the search box.",
        "Menu: ✅ Missing marks (empty boxes, class by class) and 🖨 Monthly attendance sheet (PDF for the school office).",
        "Class insights: a 'Keep an eye on' list (marks going down, or a weak skill). Timetable: 🖨 Print this week.",
        "Tablet: syncs by itself when the app opens with internet; the 🔄 dot is orange while changes are not sent; a reminder when you leave with changes not synced.",
        "PC: A− / A+ text size, and in Grid entry choose where the cursor goes after a letter (next criterion or next learner).",
    ),
    1023 to listOf("Tablet: Sync now and Backup now work with one press (the Drive file is picked only once)."),
    1022 to listOf("Seating: girls on the left, boys on the right, drag names onto desks. Attendance follows your timetable, with Report and Done."),
)

@Composable
fun DataProblemDialog(s: Store) {
    var open by remember { mutableStateOf(s.loadNote.isNotEmpty()) }
    if (!open) return
    AlertDialog(onDismissRequest = { }, title = { Text("⚠ Your data file") }, text = { Text(s.loadNote, fontSize = 16.sp) },
        confirmButton = { Button({ open = false }) { Text("OK") } })
}

@Composable
fun WhatsNewDialog(seen: Int, onClose: () -> Unit) {
    val items = WhatsNew.filter { it.first > seen }
    if (items.isEmpty()) { LaunchedEffect(Unit) { onClose() }; return }
    AlertDialog(onDismissRequest = onClose, title = { Text("✨ What's new") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { (b, lines) ->
                    Text("Build $b", fontWeight = FontWeight.ExtraBold, color = Teal)
                    lines.forEach { Text("•  $it", fontSize = 15.sp) }
                }
            }
        },
        confirmButton = { Button(onClose) { Text("OK") } })
}

// ---------------- recent learners ----------------
@Composable
fun RecentLearners(s: Store, onPick: (Learner) -> Unit) {
    val ls = s.recent.mapNotNull { id -> s.learners.firstOrNull { it.id == id && s.schoolOf(it) == s.curSchool } }
    if (ls.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Recent:  ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ls.forEach { l ->
            AssistChip(onClick = { onPick(l) }, label = { Text(l.name.split(" ").take(2).joinToString(" ") + " · ${l.level} ${l.group}", maxLines = 1) }, modifier = Modifier.padding(end = 6.dp))
        }
    }
}

// ---------------- month chooser (monthly attendance sheet) ----------------
@Composable
fun MonthPickDialog(title: String, onPick: (java.time.YearMonth) -> Unit, onClose: () -> Unit) {
    var ym by remember { mutableStateOf(java.time.YearMonth.now()) }
    AlertDialog(onDismissRequest = onClose, title = { Text(title) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ ym = ym.minusMonths(1) }) { Text("‹") }
                Text("  " + ym.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + ym.year + "  ", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedButton({ ym = ym.plusMonths(1) }) { Text("›") }
            }
        },
        confirmButton = { Button({ onPick(ym) }) { Text("🖨 Make the PDF") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } })
}
