@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Upright phone screens (smallest width under 600 dp). The tablet keeps its own wide layout.
// Tab numbers are the same as in App; -1 = the Today screen.

private val Good = Color(0xFF2E7D32)
private val Bad = Color(0xFFC62828)

/** What the phone screens need from App (sync, backup and the menu stay in App: one copy only). */
class PhoneActions(
    val menu: @Composable ColumnScope.(() -> Unit) -> Unit,
    val sync: () -> Unit, val timetable: () -> Unit, val pick: () -> Unit, val timer: () -> Unit,
    val importList: () -> Unit, val addLearners: () -> Unit, val importMinistry: () -> Unit)

@Composable
fun PhoneShell(s: Store, level: String, group: String, term: Int, tab: Int, sel: String?, syncColor: Color,
               onClass: (String, String, Int) -> Unit, onTab: (Int) -> Unit, onSel: (String?) -> Unit, a: PhoneActions) {
    val list = s.classLearners(level, group)
    var sheet by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val onBar = MaterialTheme.colorScheme.onPrimary
                TextButton({ sheet = true }, colors = ButtonDefaults.textButtonColors(containerColor = onBar.copy(alpha = 0.18f), contentColor = onBar)) {
                    Text("$level $group · Term $term ▾", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                IconButton({ search = true }) { Text("🔍", fontSize = 20.sp) }
                Box {
                    IconButton(a.sync) { Text("🔄", fontSize = 20.sp) }
                    Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(10.dp).background(syncColor, RoundedCornerShape(5.dp)))
                }
                Box {
                    IconButton({ menu = true }) { Text("⋮", fontSize = 24.sp, color = onBar, fontWeight = FontWeight.Bold) }
                    DropdownMenu(menu, { menu = false }) {
                        val items = listOf<Pair<String, () -> Unit>>(
                            "📥 Import classes (Arabic file)…" to a.importMinistry,
                            "Import a list…" to a.importList,
                            "+ Add learners" to a.addLearners,
                            "🙋 Participation" to { onSel(null); onTab(4) },
                            "🪑 Seating" to { onSel(null); onTab(7) },
                            "🗓 Timetable" to a.timetable)
                        items.forEach { (t, act) -> DropdownMenuItem(text = { Text(t) }, onClick = { menu = false; act() }) }
                        HorizontalDivider()
                        a.menu(this) { menu = false }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                listOf(Triple(-1, "🏠", "Today"), Triple(5, "📅", "Attendance"), Triple(2, "✏️", "Marks"), Triple(3, "📊", "Insights")).forEach { (t, icon, label) ->
                    val on = tab == t || (t == 2 && (tab == 0 || tab == 6))
                    NavigationBarItem(on, { onSel(null); onTab(t) }, icon = { Text(icon, fontSize = 20.sp) }, label = { Text(label) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val learner = s.learners.firstOrNull { it.id == sel }
            if (learner != null) PhoneCard(s, learner, term, { onClass(level, group, it) }, level, group) { onSel(null) }
            else Column(Modifier.fillMaxSize()) {
                if (tab == 0 || tab == 2 || tab == 6) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2 to "Notebook", 0 to "Grid entry", 6 to "Quick oral").forEach { (v, label) -> Pill(label, tab == v, Modifier.weight(1f), 40) { onTab(v) } }
                }
                when (tab) {
                    0 -> PhoneGrid(s, list, level, term) { onSel(it) }
                    1, 2 -> PhoneNotebook(s, list, term) { onSel(it) }
                    3 -> InsightsView(s, list, level, group, term, learnerList = false)
                    4 -> ParticipationView(s, list, level, group, term)
                    7 -> SeatingView(s, list, level, group)
                    5 -> AttendanceView(s, list, level, group, term) { lv, gr -> onClass(lv, gr, term) }
                    6 -> QuickOralView(s, list, level, group, term)
                    else -> PhoneToday(s, a) { lv, gr -> onClass(lv, gr, term); onTab(5) }
                }
            }
            UndoBar(s, Modifier.align(Alignment.TopCenter))   // the bottom belongs to the number pad and Next
        }
    }
    if (sheet) ClassSheet(s, level, group, term, { lv, gr, t -> onSel(null); onClass(lv, gr, t) }) { sheet = false }
    if (search) SearchDialog(s, { l -> search = false; onClass(l.level, l.group, term); s.openedLearner(l.id); onSel(l.id) }) { search = false }
}

@Composable
private fun Pill(text: String, on: Boolean, modifier: Modifier, height: Int = 48, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(modifier.height(height.dp).background(if (on) c.primary else c.surfaceVariant, RoundedCornerShape(12.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = if (on) c.onPrimary else c.onSurfaceVariant, fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 14.sp)
    }
}

@Composable
private fun ClassSheet(s: Store, level: String, group: String, term: Int, onPick: (String, String, Int) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Choose class", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Row(Modifier.horizontalScroll(rememberScrollState())) { SchoolSwitcher(s) {} }
            Text("Level")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Levels.forEach { Pill(it, level == it, Modifier.weight(1f)) { onPick(it, group, term) } } }
            Text("Group")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Groups.forEach { Pill(it, group == it, Modifier.weight(1f)) { onPick(level, it, term) } }; if (groupsShown < AllGroups.size) Pill("＋", false, Modifier.weight(1f)) { groupsShown++; s.save(); onPick(level, Groups.last(), term) } }
            Text("Term")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..3).forEach { t -> Pill(TermNames[t - 1].trimEnd('.'), term == t, Modifier.weight(1f)) { onPick(level, group, t) } } }
            Button(onClose, Modifier.fillMaxWidth().height(50.dp)) { Text("Show $level $group") }
        }
    }
}

@Composable
private fun SearchDialog(s: Store, onPick: (Learner) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Find a learner") }, confirmButton = { TextButton(onClose) { Text("Close") } },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Name…") }, trailingIcon = { VoiceSearchButton(s, onPick) })
                val n = s.norm(q)
                val found = if (n.isEmpty()) emptyList() else Levels.flatMap { lv -> Groups.flatMap { s.classLearners(lv, it) } }.filter { s.norm(it.name).contains(n) }.take(20)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(found) { _, l -> Text("${l.name}   ${l.level} ${l.group}", Modifier.fillMaxWidth().clickable { onPick(l) }.padding(vertical = 12.dp), fontSize = 16.sp) }
                }
            }
        })
}

@Composable
private fun PhoneToday(s: Store, a: PhoneActions, onClass: (String, String) -> Unit) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.learners.isEmpty()) {
            Text("Welcome", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("Start by bringing in your classes from the Ministry marks file (the Arabic Excel).")
            Button(a.importMinistry, Modifier.fillMaxWidth().height(52.dp)) { Text("📥 Import your classes") }
            OutlinedButton(a.addLearners, Modifier.fillMaxWidth().height(48.dp)) { Text("Or type the names") }
        }
        val next = remember(tick, s.tt.size) { s.nextLesson() }
        next?.let { n ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(nextLessonText(n), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Button({ onClass(n.lesson.level, n.lesson.group) }, Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)) { Text("📅 Take attendance") }
                }
            }
        }
        val lessons = remember(tick, s.tt.size) { s.lessonsOn(java.time.LocalDate.now()) }
        Text("TODAY", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (lessons.isEmpty()) Text("No lessons today.")
        lessons.forEach { l ->
            Card(onClick = { onClass(l.level, l.group) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Text(hm(l.start), Modifier.width(70.dp), fontWeight = FontWeight.ExtraBold)
                    Text("${l.level} ${l.group}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(hm(l.end), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("🗓 Timetable", false, Modifier.weight(1.3f)) { a.timetable() }
            Pill("🎲 Pick", false, Modifier.weight(1f)) { a.pick() }
            Pill("⏱ Timer", false, Modifier.weight(1f)) { a.timer() }
        }
    }
}

// ---------- Marks notebook: the class list with a number pad ----------
private val FieldNames = listOf("Oral", "Read", "Write", "Exam")

@Composable
private fun PhoneNotebook(s: Store, list: List<Learner>, term: Int, onOpen: (String) -> Unit) {
    if (list.isEmpty()) { Empty(); return }
    var row by rememberSaveable { mutableStateOf(-1) }      // -1: pad closed
    var field by rememberSaveable { mutableStateOf(0) }
    var down by rememberSaveable { mutableStateOf(false) }  // Next goes down the column instead of along the row
    val state = rememberLazyListState()
    if (row > list.lastIndex) row = -1
    LaunchedEffect(row) { if (row >= 0) state.animateScrollToItem(row) }
    fun value(i: Int, f: Int) = s.nget(list[i].id, term, "$f")
    /** Same rules as the tablet's boxes: a number from 0 to 10, and a mark removes an exam absence. */
    fun write(x: String) {
        val id = list[row].id
        val d = x.toDoubleOrNull()
        if (x.isEmpty() || (d != null && d in 0.0..10.0)) {
            s.nset(id, term, "$field", x)
            if (field == 3 && s.nget(id, term, "xa").isNotEmpty()) s.nset(id, term, "xa", "")
        }
    }
    fun move(step: Int) {
        if (down) { val r = row + step; row = if (r in list.indices) r else -1 }
        else {
            val k = row * 4 + field + step
            if (k in 0 until list.size * 4) { row = k / 4; field = k % 4 } else row = -1
        }
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), state = state, contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(list, key = { _, l -> l.id }) { i, l ->
                val res = s.result(l.id, term)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { s.openedLearner(l.id); onOpen(l.id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("%02d".format(s.numberOf(l)), Modifier.width(30.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Text(l.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (res != null) Text("%.2f".format(res), fontWeight = FontWeight.ExtraBold, color = if (res >= 5.0) Good else Bad)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (0..3).forEach { f ->
                                val on = row == i && field == f
                                val v = value(i, f)
                                val absent = if (f == 3) s.examAbsence(l.id, term) else ""
                                Column(Modifier.weight(1f).height(52.dp)
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable { row = i; field = f }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    if (absent.isNotEmpty() && v.isEmpty()) Text(if (absent == "j") "Abs. just." else "Abs. unj.", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Bad)
                                    else if (v.isNotEmpty()) Text(v, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(FieldNames[f], fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (row >= 0) Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${list[row].name} · ${FieldNames[field]}", Modifier.weight(1f).padding(start = 6.dp), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton({ down = !down }) { Text(if (down) "Next ↓ pupil" else "Next → box") }
                TextButton({ row = -1 }) { Text("Close") }
            }
            // .25 .5 .75 are added to the whole number already in the box
            fun part(p: Double) { val n = value(row, field).toDoubleOrNull() ?: return; write((n.toInt() + p).toString()) }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("7", "8", "9", "10").forEach { n -> Key(n) { write(n) } } }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("4", "5", "6").forEach { n -> Key(n) { write(n) } }; Key(".25") { part(0.25) } }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("1", "2", "3").forEach { n -> Key(n) { write(n) } }; Key(".5") { part(0.5) } }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Key("0") { write("0") }
                // exam only: justified -> unjustified -> none. Never a mark of 0.
                Key("Abs.", field == 3) {
                    val id = list[row].id
                    s.setExamAbsence(id, term, when (s.examAbsence(id, term)) { "" -> "j"; "j" -> "u"; else -> "" })
                }
                Key("⌫") { write("") }
                Key(".75") { part(0.75) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Pill("◀", false, Modifier.weight(1f)) { move(-1) }
                Pill("Next ▶", true, Modifier.weight(3f)) { move(1) }
            }
        }
    }
}

@Composable
private fun RowScope.Key(t: String, enabled: Boolean = true, act: () -> Unit) {
    Box(Modifier.weight(1f).height(44.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = act), contentAlignment = Alignment.Center) {
        Text(t, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant)
    }
}

// ---------- Grid entry: one criterion for the whole class ----------
@Composable
private fun PhoneGrid(s: Store, list: List<Learner>, level: String, term: Int, onOpen: (String) -> Unit) {
    var si by rememberSaveable(level) { mutableStateOf(0) }
    var ci by rememberSaveable(level) { mutableStateOf(0) }
    var alo by rememberSaveable(level) { mutableStateOf(false) }
    val skills = skillsFor(level)
    val k = si.coerceIn(0, skills.lastIndex)
    val sk = skills[k]
    val c = ci.coerceIn(0, sk.criteria.lastIndex)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        if (!alo) skills.forEachIndexed { i, x -> FilterChip(k == i, { si = i; ci = 0 }, { Text(x.name) }, modifier = Modifier.padding(end = 6.dp)) }
        if (level == "5PS") FilterChip(alo, { alo = !alo }, { Text(if (alo) "✕ Back to the grid" else "🅰 A.L.O exam") })
    }
    if (alo && level == "5PS") { AloView(s, list, term); return }
    if (list.isEmpty()) { Empty(); return }
    Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ ci = (c - 1 + sk.criteria.size) % sk.criteria.size }) { Text("◀", fontSize = 20.sp) }
            Column(Modifier.weight(1f).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val done = list.count { s.marks[s.key(it.id, term, k, c)] != null }
                Text("Criterion ${c + 1} of ${sk.criteria.size} · $done/${list.size} marked", fontSize = 12.sp)
                Text(sk.criteria[c], fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            IconButton({ ci = (c + 1) % sk.criteria.size }) { Text("▶", fontSize = 20.sp) }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        itemsIndexed(list, key = { _, l -> l.id }) { _, l ->
            val cur = s.marks[s.key(l.id, term, k, c)]
            val away = s.absentToday(l)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(26.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(l.name, Modifier.weight(1f).clickable { s.openedLearner(l.id); onOpen(l.id) }, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2,
                        color = if (away) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else Color.Unspecified)
                    listOf("A", "B", "C", "D").forEach { x ->
                        val on = cur == x
                        Box(Modifier.padding(start = 4.dp).size(44.dp).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                            .clickable { s.setMark(l.id, term, k, c, if (on) null else x) }, contentAlignment = Alignment.Center) {
                            Text(x, fontWeight = FontWeight.ExtraBold, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

// ---------- Pupil card ----------
@Composable
private fun PhoneCard(s: Store, l: Learner, term: Int, onTerm: (Int) -> Unit, level: String, group: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        val mat = s.nget(l.id, 0, "mat")
        val born = s.birthDate(l.id)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClose) { Text("◀ Back") }
            Column(Modifier.weight(1f)) {
                val ar = s.nget(l.id, 0, "nar")
                if (ar.isNotEmpty()) Text(ar, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (mat.isNotEmpty()) Text("ID $mat", fontSize = 12.sp)
                if (born != null) Text("Born " + born.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " · " + s.ageText(l.id), fontSize = 12.sp)
            }
        }
        Box(Modifier.weight(1f)) { LearnerDetail(s, l, term, onTerm, level, group) { onClose() } }
    }
}

@Composable
private fun Empty() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in this class yet.") }
