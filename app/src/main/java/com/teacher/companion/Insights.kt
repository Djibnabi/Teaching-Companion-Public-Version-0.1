package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Panel(title: String, accent: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp, 22.dp).background(accent, RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun Stat(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(value, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Class insights for one term (asked for on 13 Dec 2026): the whole class first – exam and final result (المعدل) side by side,
 *  each with a pie chart of the marks, success / failure names, absences and the teacher's remark; girls and boys and the other
 *  classes come last, folded. [extra] = more panels at the end (the PC adds its year table). */
@Composable
fun InsightsView(s: Store, list: List<Learner>, level: String, group: String, term: Int, learnerList: Boolean = false, extra: (@Composable () -> Unit)? = null) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet.") }
        return
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val girls = list.count { it.gender == "F" }
    val boys = list.count { it.gender == "M" }
    val exams = list.mapNotNull { s.mark(it.id, term, "3") }
    val results = list.mapNotNull { s.result(it.id, term) }
    val absent = list.count { s.examAbsence(it.id, term).isNotEmpty() }
    var more by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 1000.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val narrow = this@BoxWithConstraints.maxWidth < 600.dp
            if (narrow) Text("$level $group  ·  ${TermNames[term - 1].trimEnd('.')}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!narrow) Text("$level $group  ·  ${TermNames[term - 1].trimEnd('.')}", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                // each saves two files: English + Arabic
                androidx.compose.material3.OutlinedButton(onClick = {
                    said = try { "Saved: " + exportInsightsWorkbook(ctx, s, level, group, term) } catch (e: Exception) { "Export failed: " + e.message }
                }) { Text("📊 Excel – this class") }
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.Button(onClick = {
                    said = try { "Saved: " + exportInsightsAllClasses(ctx, s, term) } catch (e: Exception) { "Export failed: " + e.message }
                }) { Text("📊 Excel – all classes") }
            }
            Text("Each button saves two Excel files: one in English, one in Arabic.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (said.isNotEmpty()) Text(said, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val stat1: @Composable (Modifier) -> Unit = { Stat("${list.size}", "learners" + if (girls + boys > 0) "  ·  $girls girls, $boys boys" else "", Indigo, it) }
            val stat2: @Composable (Modifier) -> Unit = { Stat(if (exams.isEmpty()) "–" else fmt2(exams.average()), "exam average /10" + if (absent > 0) "  ·  $absent absent" else "", PassGreen, it) }
            val stat3: @Composable (Modifier) -> Unit = { Stat(if (results.isEmpty()) "–" else fmt2(results.average()), "final result average /10", Teal, it) }
            val stat4: @Composable (Modifier) -> Unit = { Stat(if (results.isEmpty()) "–" else "${Math.round(results.count { it >= 5.0 } * 100.0 / results.size)}%", "success in the final result", Color(0xFF2E9E3A), it) }
            val gap = Arrangement.spacedBy(12.dp)
            if (narrow) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) { stat1(Modifier.weight(1f)); stat2(Modifier.weight(1f)) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) { stat3(Modifier.weight(1f)); stat4(Modifier.weight(1f)) }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) { stat1(Modifier.weight(1f)); stat2(Modifier.weight(1f)); stat3(Modifier.weight(1f)); stat4(Modifier.weight(1f)) }
            if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                ScorePanel(s, list, level, group, term, false, Modifier.weight(1f))
                ScorePanel(s, list, level, group, term, true, Modifier.weight(1f))
            } else {
                ScorePanel(s, list, level, group, term, false, Modifier.fillMaxWidth())
                ScorePanel(s, list, level, group, term, true, Modifier.fillMaxWidth())
            }
            Text(if (more) "▲ Hide girls and boys, other classes" else "▼ Girls and boys, other classes and levels",
                Modifier.clickable { more = !more }.padding(vertical = 6.dp), color = Teal, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (more) {
                ExamStats(s, level, group, term)
                ExamStats(s, level, group, term, final = true)
                if (learnerList) LearnerResultsPanel(s, list, term)
                extra?.invoke()
            }
        }
    }
}

/** Quick participation tracker: tap +1 each time a learner takes part in the lesson. Kept per learner and term. */
@Composable
fun ParticipationView(s: Store, list: List<Learner>, level: String, group: String, term: Int) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet.") }
        return
    }
    fun pts(l: Learner) = s.nget(l.id, term, "pt").toIntOrNull() ?: 0
    val most = list.maxOfOrNull { pts(it) } ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tap +1 every time a learner takes part (answers, reads, comes to the board). Badges: 🥉 5, 🥈 10, 🥇 20. For your own follow-up; it never changes marks.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        list.forEach { l ->
            val p = pts(l)
            BoxWithConstraints { val narrow = maxWidth < 500.dp
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(s.numberOf(l)), Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(l.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(if (p >= 20) "🥇" else if (p >= 10) "🥈" else if (p >= 5) "🥉" else "", Modifier.width(if (narrow) 24.dp else 34.dp), fontSize = if (narrow) 17.sp else 22.sp)
                if (!narrow) Box(Modifier.width(120.dp).height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                    if (most > 0) Box(Modifier.fillMaxWidth(p / most.toFloat()).height(10.dp).background(Teal, RoundedCornerShape(5.dp)))
                }
                Text("$p", Modifier.width(if (narrow) 40.dp else 56.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Teal, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).clickable { if (p > 0) s.nset(l.id, term, "pt", if (p - 1 <= 0) "" else (p - 1).toString()) }, contentAlignment = Alignment.Center) { Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(52.dp).background(Teal, CircleShape).clickable { s.nset(l.id, term, "pt", (p + 1).toString()) }, contentAlignment = Alignment.Center) { Text("+1", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
                }
            }
        }
    }
}

// ---------------- Attendance ----------------
// Stored per learner and term in the notebook (synced like the rest):
//   "ab" / "la" = number of absences / lates (older counts may have no date),
//   "ad" = dates absent ("2026-12-06,..."), "ld" = late arrivals ("2026-12-06 08:12,..."),
//   "ac" = dates whose absence was double-checked at the end of the lesson. Never changes marks.
private fun attList(v: String) = v.split(",").map { it.trim() }.filter { it.isNotEmpty() }
private val attDay = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.ENGLISH)
private val attShort = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)

private fun Store.attCount(l: Learner, t: Int, f: String) = nget(l.id, t, f).toIntOrNull() ?: 0
private fun Store.attBump(l: Learner, t: Int, f: String, d: Int) { val v = attCount(l, t, f) + d; nset(l.id, t, f, if (v <= 0) "" else v.toString()) }
fun Store.absentOn(l: Learner, t: Int, day: String) = day in attList(nget(l.id, t, "ad"))
fun Store.lateOn(l: Learner, t: Int, day: String): String? = attList(nget(l.id, t, "ld")).firstOrNull { it.startsWith("$day ") }?.substringAfter(" ")
fun Store.setAbsent(l: Learner, t: Int, day: String, on: Boolean) {
    val a = attList(nget(l.id, t, "ad"))
    if (on && day !in a) { nset(l.id, t, "ad", (a + day).joinToString(",")); attBump(l, t, "ab", 1) }
    if (!on && day in a) {
        nset(l.id, t, "ad", (a - day).joinToString(",")); attBump(l, t, "ab", -1)
        nset(l.id, t, "ac", (attList(nget(l.id, t, "ac")) - day).joinToString(","))
    }
}
/** time = "08:12" records the late arrival (and removes the absence of that day); null removes it. */
fun Store.setLate(l: Learner, t: Int, day: String, time: String?) {
    val all = attList(nget(l.id, t, "ld")); val other = all.filterNot { it.startsWith("$day ") }
    if (all.size != other.size) attBump(l, t, "la", -1)
    if (time != null) { setAbsent(l, t, day, false); nset(l.id, t, "ld", (other + "$day $time").joinToString(",")); attBump(l, t, "la", 1) }
    else nset(l.id, t, "ld", other.joinToString(","))
}

/**
 * Attendance follows the timetable: today's date and the time are taken by themselves, and when the tab is opened during a
 * lesson the class of that lesson is shown. Tap a name = absent today. "Done" keeps only the missing and late learners:
 * tap a missing learner when he or she arrives and the exact time is recorded as late. Near the end of the lesson the app
 * asks to double-check the absences. "Report" lists every absence and late arrival of the term by date.
 */
@Composable
fun AttendanceView(s: Store, list: List<Learner>, level: String, group: String, term: Int, onGo: (String, String) -> Unit = { _, _ -> }) {
    var narrow by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    var now by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(20_000); now = java.time.LocalDateTime.now() } }
    val today = now.toLocalDate(); val day = today.toString()
    val mins = now.hour * 60 + now.minute
    val lessons = s.lessonsOn(today).filter { s.schools.size <= 1 || it.school.isEmpty() || it.school == s.curSchool }
    val mine = lessons.firstOrNull { it.level == level && it.group == group }
    val current = lessons.firstOrNull { mins >= it.start - 10 && mins < it.end }
    var jumped by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {   // opening the tab during a lesson shows that lesson's class
        val c = current
        if (c != null && (c.level != level || c.group != group)) { jumped = "${c.level} ${c.group}"; onGo(c.level, c.group) }
    }
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet.") }
        return
    }
    var onlyMissing by remember(level, group) { mutableStateOf(false) }
    var report by remember { mutableStateOf(false) }
    var check by remember { mutableStateOf(false) }
    var asked by remember(level, group, day) { mutableStateOf(false) }
    val abs = list.sumOf { s.attCount(it, term, "ab") }
    val late = list.sumOf { s.attCount(it, term, "la") }
    val absToday = list.filter { s.absentOn(it, term, day) }
    val lateToday = list.filter { s.lateOn(it, term, day) != null }
    val unchecked = absToday.filter { day !in attList(s.nget(it.id, term, "ac")) }
    // end of the lesson: ask once to double-check who is still absent
    LaunchedEffect(mins, unchecked.size, mine?.end) {
        val m = mine
        if (!asked && m != null && mins >= m.end - 5 && mins <= m.end + 90 && unchecked.isNotEmpty()) { asked = true; check = true }
    }
    val clock = "%02d:%02d".format(now.hour, now.minute)

    Column(Modifier.fillMaxSize().onSizeChanged { narrow = with(density) { it.width.toDp() } < 500.dp }.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // today, from the clock and the timetable
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("📅 ${today.format(attDay)} · $clock", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Text(mine?.let { "$level $group: lesson ${hm(it.start)}–${hm(it.end)} today (from your timetable)" }
                ?: "No $level $group lesson today in your timetable – attendance is still saved for today.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (jumped.isNotEmpty() && jumped == "$level $group") Text("Opened $jumped: it is in your timetable now.", fontSize = 13.sp, color = Teal, fontWeight = FontWeight.SemiBold)
            current?.let { c ->
                if (c.level != level || c.group != group)
                    Text("Now in your timetable: ${c.level} ${c.group} (${hm(c.start)}–${hm(c.end)})  ›  open it", fontSize = 13.sp, color = Teal, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onGo(c.level, c.group) }.padding(vertical = 4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Stat("$abs", "absences this term", Coral, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GameButton("📋 Report", { report = true }, textSize = 16, height = 44.dp)
                GameButton(if (onlyMissing) "☰ Show all" else "✓ Done", { onlyMissing = !onlyMissing }, green = !onlyMissing, textSize = 16, height = 44.dp)
            }
            Stat("$late", "late arrivals this term", Amber, Modifier.weight(1f))
        }
        Text(if (onlyMissing) "Only the missing and late learners. Tap a name when the learner arrives: the time is recorded as late. Tap a late learner to undo."
             else "Tap a name to mark the learner absent today (tap again to undo). ⏰ = arrived late now. Then press ✓ Done.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Today: ${absToday.size} absent · ${lateToday.size} late", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        val shown = if (onlyMissing) list.filter { s.absentOn(it, term, day) || s.lateOn(it, term, day) != null } else list
        if (onlyMissing && shown.isEmpty()) Text("Everyone is here today. 🎉", fontSize = 16.sp, modifier = Modifier.padding(8.dp))
        shown.forEach { l ->
            val a = s.absentOn(l, term, day)
            val lt = s.lateOn(l, term, day)
            val col = when { a -> Coral; lt != null -> Amber; else -> MaterialTheme.colorScheme.surface }
            Row(Modifier.fillMaxWidth().background(if (a || lt != null) col.copy(alpha = 0.18f) else col, RoundedCornerShape(20.dp))
                .border(if (a || lt != null) 2.dp else 0.dp, if (a || lt != null) col else Color.Transparent, RoundedCornerShape(20.dp))
                .tapOrHold({
                    if (onlyMissing) { if (a) s.setLate(l, term, day, hhmm()) else if (lt != null) { s.setLate(l, term, day, null); s.setAbsent(l, term, day, true) } }
                    else when { lt != null -> s.setLate(l, term, day, null); else -> s.setAbsent(l, term, day, !a) }
                }) { if (!a) s.plusOne(l, term) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(s.numberOf(l)), Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val counts = "${s.attCount(l, term, "ab")} abs · ${s.attCount(l, term, "la")} late"
                if (narrow) Column(Modifier.weight(1f)) {
                    Text(l.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(counts, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(l.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text(counts, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                val statusWidth = if (narrow) 76.dp else 110.dp
                when {
                    a -> Text("Absent", color = Coral, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.width(statusWidth))
                    lt != null -> Text("Late $lt", color = Amber, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.width(statusWidth))
                    else -> Spacer(Modifier.width(if (narrow) 0.dp else statusWidth))
                }
                if (!onlyMissing && lt == null)
                    Box(Modifier.size(44.dp).background(Amber, CircleShape).clickable { s.setLate(l, term, day, hhmm()) }, contentAlignment = Alignment.Center) { Text("⏰", fontSize = 20.sp) }
                else Spacer(Modifier.width(44.dp))
            }
        }
    }

    if (check) {
        val keep = remember { mutableStateMapOf<String, Boolean>().apply { unchecked.forEach { put(it.id, true) } } }
        androidx.compose.material3.AlertDialog(onDismissRequest = { check = false },
            title = { Text("🔔 End of the lesson: check the absences") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$level $group · ${today.format(attShort)}${mine?.let { " · lesson ended ${hm(it.end)}" } ?: ""}. Are these learners really absent?", fontSize = 14.sp)
                    unchecked.forEach { l ->
                        val k = keep[l.id] != false
                        Row(Modifier.fillMaxWidth().background(if (k) Coral.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                            .clickable { keep[l.id] = !k }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(l.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(if (k) "✓ absent" else "was here", color = if (k) Coral else Teal, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Tap a name to change it.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({
                unchecked.forEach { l ->
                    if (keep[l.id] != false) s.nset(l.id, term, "ac", (attList(s.nget(l.id, term, "ac")) + day).distinct().joinToString(","))
                    else s.setAbsent(l, term, day, false)
                }
                check = false
            }) { Text("Confirm") } },
            dismissButton = { androidx.compose.material3.TextButton({ check = false }) { Text("Later") } })
    }

    if (report) {
        class Ev(val date: java.time.LocalDate, val l: Learner, val time: String?)
        val evs = list.flatMap { l ->
            attList(s.nget(l.id, term, "ad")).mapNotNull { d -> runCatching { Ev(java.time.LocalDate.parse(d), l, null) }.getOrNull() } +
            attList(s.nget(l.id, term, "ld")).mapNotNull { e -> runCatching { Ev(java.time.LocalDate.parse(e.substringBefore(" ")), l, e.substringAfter(" ")) }.getOrNull() }
        }
        val undatedAbs = list.sumOf { maxOf(0, s.attCount(it, term, "ab") - attList(s.nget(it.id, term, "ad")).size) }
        val undatedLate = list.sumOf { maxOf(0, s.attCount(it, term, "la") - attList(s.nget(it.id, term, "ld")).size) }
        androidx.compose.material3.AlertDialog(onDismissRequest = { report = false },
            title = { Text("📋 Attendance report · $level $group · ${TermNames[term - 1].trimEnd('.')}") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (evs.isEmpty()) Text("No absence or late arrival with a date yet this term.")
                    evs.groupBy { it.date }.toSortedMap(compareByDescending { it }).forEach { (d, e) ->
                        Column {
                            Text(d.format(attDay), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            val ab = e.filter { it.time == null }; val la = e.filter { it.time != null }.sortedBy { it.time }
                            if (ab.isNotEmpty()) Text("Absent: " + ab.joinToString(", ") { it.l.name }, color = Coral, fontSize = 14.sp)
                            if (la.isNotEmpty()) Text("Late: " + la.joinToString(", ") { "${it.l.name} (${it.time})" }, color = Color(0xFFB7791F), fontSize = 14.sp)
                        }
                    }
                    if (undatedAbs + undatedLate > 0) Text("Counted earlier without a date: $undatedAbs absence(s), $undatedLate late arrival(s).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ report = false }) { Text("Close") } })
    }
}

private fun hhmm(): String = java.time.LocalTime.now().let { "%02d:%02d".format(it.hour, it.minute) }

// ---------------- Quick oral mode ----------------
/** A skill's score out of 10 for one learner: average of the criteria marked so far (A=10, B=7.5, C=5, D=2.5), to the nearest 0.5. */
fun skillScore10(s: Store, lid: String, term: Int, si: Int): Double? = s.skillRating(lid, term, si)?.let { Math.round(it / 10.0 * 2) / 2.0 }

/** Teacher-only remark for a score out of 10 (quick checks, copybook correction). */
// his bands (8 Dec 2026); scores go in steps of 0.5, so 7.5 counts as "a good pupil" and 9 as "a very good pupil"
fun scoreRemark(x: Double): String = when { x >= 9.5 -> "An excellent pupil"; x >= 8.0 -> "A very good pupil"; x >= 6.0 -> "A good pupil"; x >= 5.0 -> "Average"; else -> "Not enough" }

fun scoreColor(x: Double): Color = when { x >= 9.0 -> Color(0xFF2E7D32); x >= 7.0 -> Color(0xFF1E88E5); x >= 6.0 -> Color(0xFF00897B); x >= 5.0 -> Color(0xFFEF6C00); else -> Color(0xFFC62828) }
/** One learner at a time, big A-D buttons for every criterion of a skill: two taps per mark while you stand in front of the class. */
@Composable
fun QuickOralView(s: Store, list: List<Learner>, level: String, group: String, term: Int) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet.") }
        return
    }
    val skills = skillsFor(level)
    var si by remember { mutableStateOf(0) }
    var li by remember { mutableStateOf(0) }
    if (li >= list.size) li = 0
    val l = list[li]
    val sk = skills[si.coerceIn(0, skills.lastIndex)]
    var narrow by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Compact: the criteria with their A-D buttons on the same line, so the whole skill fits without scrolling
    Column(Modifier.fillMaxSize().onSizeChanged { narrow = with(density) { it.width.toDp() } < 500.dp }.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // one tile per skill: tap to mark it; shows its score out of 10 and a remark while you fill it
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            skills.forEachIndexed { k, x ->
                val sc = skillScore10(s, l.id, term, k)
                val done = x.criteria.indices.count { s.marks[s.key(l.id, term, k, it)] != null }
                val on = si == k
                val col = sc?.let { scoreColor(it) } ?: MaterialTheme.colorScheme.outline
                Column(Modifier.weight(1f).background(if (on) col.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                    .border(if (on) 2.dp else 1.dp, if (on) col else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable { si = k }.padding(horizontal = if (narrow) 8.dp else 12.dp, vertical = 5.dp)) {
                    Text(x.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (narrow) {
                        Text(if (sc == null) "– /10" else "${fmtMark(sc)}/10", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = if (sc == null) MaterialTheme.colorScheme.onSurfaceVariant else col)
                        Text((sc?.let { scoreRemark(it) } ?: "not marked") + if (sc != null && done < x.criteria.size) " ($done/${x.criteria.size})" else "", fontSize = 11.sp, lineHeight = 13.sp, minLines = 2, maxLines = 2, color = if (sc == null) MaterialTheme.colorScheme.onSurfaceVariant else col)
                    } else
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (sc == null) "– /10" else "${fmtMark(sc)}/10", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = if (sc == null) MaterialTheme.colorScheme.onSurfaceVariant else col)
                        Spacer(Modifier.width(8.dp))
                        Text(sc?.let { scoreRemark(it) } ?: "not marked", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sc == null) MaterialTheme.colorScheme.onSurfaceVariant else col)
                        if (sc != null && done < x.criteria.size) Text("  ($done/${x.criteria.size})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            // learners absent today are skipped by ◀ / ▶ (unless everyone is absent)
            fun step(d: Int) { var k = li; repeat(list.size) { k = (k + d + list.size) % list.size; if (!s.absentToday(list[k])) { li = k; return } }; li = (li + d + list.size) % list.size }
            val away = s.absentToday(l)
            GameButton("◀", { step(-1) }, textSize = 20, height = 40.dp)
            Column(Modifier.weight(1f).tapOrHold(null) { s.plusOne(l, term) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${li + 1} / ${list.size}" + if (away) "  ·  absent today" else "", fontSize = 11.sp, color = if (away) Coral else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(l.name, fontSize = if (narrow) 17.sp else 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = if (narrow) 2 else 1,
                    color = if (away) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else Color.Unspecified)
            }
            GameButton(if (narrow) "Next ▶" else "Next learner ▶", { step(1) }, green = true, textSize = 18, height = 40.dp)
        }
        sk.criteria.forEachIndexed { ci, c ->
            val cur = s.marks[s.key(l.id, term, si, ci)]
            val choice: @Composable (String, Modifier) -> Unit = { letter, size ->
                val on = cur == letter
                Box(size.height(if (narrow) 44.dp else 38.dp).background(if (on) letterColor(letter) else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .clickable { s.setMark(l.id, term, si, ci, if (on) null else letter) }, contentAlignment = Alignment.Center) {
                    Text(letter, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
                }
            }
            val card = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 3.dp)
            if (narrow) Column(card, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("A", "B", "C", "D").forEach { choice(it, Modifier.weight(1f)) } }
            } else Row(card, verticalAlignment = Alignment.CenterVertically) {
                Text(c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 10.dp), lineHeight = 17.sp)
                listOf("A", "B", "C", "D").forEach { choice(it, Modifier.padding(start = 6.dp).width(56.dp)) }
            }
        }
    }
}

// ---------------- Extra panels used by Class insights ----------------
@Composable
fun TermAverages(s: Store, list: List<Learner>) {
    val avgs = (1..3).map { t -> list.mapNotNull { s.result(it.id, t) }.let { r -> if (r.isEmpty()) null else r.average() } }
    Panel("Class average by term", Indigo) {
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            avgs.forEachIndexed { k, a ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text(a?.let { fmtMark(Math.round(it * 10) / 10.0) } ?: "–", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Box(Modifier.width(70.dp).height(((a ?: 0.0) * 10).dp.coerceAtLeast(4.dp)).background(listOf(Indigo, Teal, Amber)[k], RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)))
                    Text("Term ${k + 1}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---------------- Exam only: success (exam mark 5 or more) and fail (under 5) ----------------

private val PassGreen = Color(0xFF2E9E3A)
private val FailRed = Color(0xFFD84343)

private class ExamCount(val pass: Int, val fail: Int) {
    val n get() = pass + fail
    val passPct get() = if (n == 0) 0 else Math.round(pass * 100.0 / n).toInt()
    val failPct get() = if (n == 0) 0 else 100 - passPct
}

private fun countBy(list: List<Learner>, value: (Learner) -> Double?): ExamCount {
    val m = list.mapNotNull(value)
    return ExamCount(m.count { it >= 5.0 }, m.count { it < 5.0 })
}

/** One stacked bar: green = success, red = fail, percentages written on it. */
@Composable
private fun PassFailBar(c: ExamCount, height: Int = 30, empty: String = "no exam marks") {
    val shape = RoundedCornerShape(8.dp)
    if (c.n == 0) {
        Box(Modifier.fillMaxWidth().height(height.dp).background(MaterialTheme.colorScheme.surfaceVariant, shape), contentAlignment = Alignment.Center) {
            Text(empty, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(Modifier.fillMaxWidth().height(height.dp).background(MaterialTheme.colorScheme.surfaceVariant, shape)) {
        if (c.pass > 0) Box(Modifier.weight(c.pass.toFloat()).fillMaxHeight().background(PassGreen, if (c.fail == 0) shape else RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)), contentAlignment = Alignment.Center) {
            if (c.passPct >= 12) Text("${c.passPct}%", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (height * 0.45).sp)
        }
        if (c.fail > 0) Box(Modifier.weight(c.fail.toFloat()).fillMaxHeight().background(FailRed, if (c.pass == 0) shape else RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)), contentAlignment = Alignment.Center) {
            if (c.failPct >= 12) Text("${c.failPct}%", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (height * 0.45).sp)
        }
    }
}

/** A row: name, the bar, the numbers, then girls and boys under it. */
@Composable
private fun ExamRow(label: String, list: List<Learner>, term: Int, final: Boolean, value: (Learner) -> Double?, big: Boolean = false) {
    val empty = if (term == 1 && list.isNotEmpty() && list.all { it.level == "3PS" }) "no " + (if (final) "results" else "exam marks") + " (3PS first term: assessment with remarks)"
        else if (final) "no final results yet (needs oral, reading, writing and exam)" else "no exam marks"
    val all = countBy(list, value)
    val girls = countBy(list.filter { it.gender == "F" }, value)
    val boys = countBy(list.filter { it.gender == "M" }, value)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(vertical = if (big) 4.dp else 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, fontSize = if (big) 17.sp else 15.sp)
            if (all.n > 0) {
                Text("${all.passPct}% success", color = PassGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text("  ·  ", color = dim)
                Text("${all.failPct}% fail", color = FailRed, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text("   (${all.pass} / ${all.n})", color = dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
        PassFailBar(all, if (big) 36 else 26, empty)
        if (all.n > 0) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Triple("Girls", girls, GirlColor), Triple("Boys", boys, BoyColor)).forEach { (who, c, col) ->
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(col, CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text(who, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.weight(1f))
                            Text(if (c.n == 0) "–" else "${c.passPct}% / ${c.failPct}%  (${c.pass}/${c.n})", fontSize = 12.sp, color = dim)
                        }
                        Spacer(Modifier.height(3.dp))
                        PassFailBar(c, 22, if (final) "no results" else "no exam marks")
                    }
                }
            }
        }
    }
}

/** Success / fail statistics: this class, each level (groups together), each class, and all levels.
 *  final = false: exam mark only; final = true: the term Result ((oral + reading + writing) / 3 + exam) / 2. */
@Composable
fun ExamStats(s: Store, level: String, group: String, term: Int, final: Boolean = false) {
    val value: (Learner) -> Double? = if (final) { l -> s.result(l.id, term) } else { l -> s.mark(l.id, term, "3") }
    val here = s.learners.filter { s.schoolOf(it) == s.curSchool }
    val levels = listOf("3PS", "4PS", "5PS").filter { l -> here.any { it.level == l } }
    val classes = levels.flatMap { l -> here.filter { it.level == l }.map { it.group }.distinct().sorted().map { l to it } }
    var open by remember { mutableStateOf(true) }
    Panel(if (final) "Final results – Term $term (exam + evaluation)" else "Exam results – Term $term (exam mark only)", if (final) Teal else PassGreen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(PassGreen, RoundedCornerShape(3.dp))); Text("  success: 5 or more     ", fontSize = 12.sp)
            Box(Modifier.size(12.dp).background(FailRed, RoundedCornerShape(3.dp))); Text("  fail: under 5", fontSize = 12.sp)
        }
        Text((if (final) "Result = ((oral + reading + writing) ÷ 3 + exam) ÷ 2. Only learners with a result are counted." else "Only learners with an exam mark are counted.") + if (level == "3PS" && term == 1) " 3PS first term is usually an assessment with remarks, not an exam." else "",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        ExamRow("This class: $level $group", here.filter { it.level == level && it.group == group }, term, final, value, big = true)
        Spacer(Modifier.height(6.dp))
        Text(if (open) "▲ Hide the other classes and levels" else "▼ Show each level, each class and all levels together",
            Modifier.clickable { open = !open }.padding(vertical = 6.dp), color = Teal, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (open) {
            Text("Each level (groups together)", Modifier.padding(top = 6.dp), fontWeight = FontWeight.ExtraBold, color = Indigo)
            levels.forEach { l -> ExamRow("$l (" + classes.filter { it.first == l }.joinToString(" + ") { it.second } + ")", here.filter { it.level == l }, term, final, value) }
            Text("Each class", Modifier.padding(top = 10.dp), fontWeight = FontWeight.ExtraBold, color = Indigo)
            classes.forEach { (l, g) -> ExamRow("$l $g", here.filter { it.level == l && it.group == g }, term, final, value) }
            Text("All levels together", Modifier.padding(top = 10.dp), fontWeight = FontWeight.ExtraBold, color = Indigo)
            ExamRow("3PS + 4PS + 5PS", here.filter { it.level in levels }, term, final, value)
        }
    }
}

// ---------------- Learner list painted green (5 or more) / red (under 5) ----------------

/** Every learner of the class with this term's exam mark and final result; the row is painted by the exam or the final result.
 *  Plain rows (not lazy), so it can sit inside a scrolling page. Used by the tablet (the PC has its own year table). */
@Composable
fun LearnerResultsPanel(s: Store, list: List<Learner>, term: Int, modifier: Modifier = Modifier) {
    var byFinal by remember { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    fun cell(d: Double?) = d?.let { fmtMark(Math.round(it * 100) / 100.0) } ?: "–"
    fun col(d: Double?) = when { d == null -> dim; d < 5.0 -> Color(0xFFC62828); else -> Color(0xFF2E7D32) }
    Panel("Learners – Term $term", Indigo, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Colour by:  ", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            listOf(false to "Exam", true to "Final result").forEach { (f, t) ->
                val on = byFinal == f
                Text(t, Modifier.padding(end = 8.dp).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { byFinal = f }.padding(horizontal = 14.dp, vertical = 7.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(PassGreen, RoundedCornerShape(3.dp))); Text("  5 or more     ", fontSize = 12.sp)
            Box(Modifier.size(12.dp).background(FailRed, RoundedCornerShape(3.dp))); Text("  under 5     ", fontSize = 12.sp)
            Text("no colour = no mark yet", fontSize = 12.sp, color = dim)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("N°", Modifier.width(36.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Learner", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Exam", Modifier.width(64.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("Result", Modifier.width(64.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        list.forEach { l ->
            val ex = s.mark(l.id, term, "3")
            val res = s.result(l.id, term)
            val pv = if (byFinal) res else ex
            val paint = when { pv == null -> Color.Transparent; pv >= 5.0 -> PassGreen.copy(alpha = 0.24f); else -> FailRed.copy(alpha = 0.28f) }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(paint, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(s.numberOf(l)), Modifier.width(36.dp), color = dim)
                Text(l.name, Modifier.weight(1f), maxLines = 1, fontWeight = if (pv != null) FontWeight.SemiBold else FontWeight.Normal)
                Text(cell(ex), Modifier.width(64.dp), fontWeight = FontWeight.Bold, color = col(ex), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(cell(res), Modifier.width(64.dp), fontWeight = FontWeight.Bold, color = col(res), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

// ---------------- Exam absence (13 Dec 2026): field "xa" = "j" justified / "u" unjustified; the exam mark stays empty ----------------

fun Store.examAbsence(lid: String, term: Int): String = nget(lid, term, "xa").takeIf { it == "j" || it == "u" } ?: ""
fun Store.setExamAbsence(lid: String, term: Int, code: String) {
    if (code.isNotEmpty() && nget(lid, term, "3").isNotEmpty()) nset(lid, term, "3", "")
    nset(lid, term, "xa", code)
}
fun absenceEn(code: String) = when (code) { "j" -> "Justified absence"; "u" -> "Unjustified absence"; else -> "" }
fun absenceAr(code: String) = when (code) { "j" -> "غياب مبرر"; "u" -> "غياب غير مبرر"; else -> "" }
/** A text from a workbook cell or the like back to the code ("" = not an absence). */
fun absenceCode(text: String): String {
    val t = text.trim().lowercase()
    return when {
        t.isEmpty() -> ""
        "unjustified" in t || "غير مبرر" in t || t == "u" || t == "abs u" -> "u"
        "justified" in t || "مبرر" in t || t == "j" || t == "abs j" -> "j"
        else -> ""
    }
}

// ---------------- The teacher's remark on the class results (per class and term, synced like the notebook) ----------------

/** Remarks are kept in the notebook under a class key (no learner has this id): "class~4PS~A|term|ir-x-en" etc. */
fun classKey(level: String, group: String) = "class~$level~$group"
fun Store.classRemark(level: String, group: String, term: Int, final: Boolean, lang: String) = nget(classKey(level, group), term, "ir-" + (if (final) "f" else "x") + "-" + lang)
fun Store.setClassRemark(level: String, group: String, term: Int, final: Boolean, lang: String, v: String) = nset(classKey(level, group), term, "ir-" + (if (final) "f" else "x") + "-" + lang, v)

fun fmt2(d: Double): String { val r = Math.round(d * 100) / 100.0; return if (r == Math.floor(r)) r.toLong().toString() else java.math.BigDecimal(r).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() }

/** Marks grouped for the pie: 0 = from 0 to under 1, ..., 9 = from 9 to under 10, 10 = exactly 10. */
fun scoreBucket(v: Double): Int = Math.floor(v).toInt().coerceIn(0, 10)
fun bucketLabel(b: Int) = if (b == 10) "10" else "$b – $b.99"
val BucketColors = listOf(0xFF7F0000, 0xFFB71C1C, 0xFFD32F2F, 0xFFE64A19, 0xFFF57C00, 0xFFFBC02D, 0xFF9CCC65, 0xFF43A047, 0xFF00897B, 0xFF1E88E5, 0xFF3949AB).map { Color(it) }
val BucketHex = listOf("7F0000", "B71C1C", "D32F2F", "E64A19", "F57C00", "FBC02D", "9CCC65", "43A047", "00897B", "1E88E5", "3949AB")

/** Everything one side (exam or final result) shows and exports. */
class ScoreSummary(val final: Boolean, val marked: List<Pair<Learner, Double>>, val absent: List<Pair<Learner, String>>, val missing: List<Learner>) {
    val pass get() = marked.filter { it.second >= 5.0 }.sortedByDescending { it.second }
    val fail get() = marked.filter { it.second < 5.0 }.sortedBy { it.second }
    val buckets get() = (0..10).associateWith { b -> marked.count { scoreBucket(it.second) == b } }
    val average get() = if (marked.isEmpty()) null else marked.map { it.second }.average()
    fun pct(n: Int) = if (marked.isEmpty()) 0 else Math.round(n * 100.0 / marked.size).toInt()
}
fun Store.scoreSummary(list: List<Learner>, term: Int, final: Boolean): ScoreSummary {
    val marked = list.mapNotNull { l -> (if (final) result(l.id, term) else mark(l.id, term, "3"))?.let { l to it } }
    val absent = list.filter { l -> marked.none { it.first.id == l.id } }.mapNotNull { l -> examAbsence(l.id, term).takeIf { it.isNotEmpty() }?.let { l to it } }
    val missing = list.filter { l -> marked.none { it.first.id == l.id } && absent.none { it.first.id == l.id } }
    return ScoreSummary(final, marked, absent, missing)
}

private val TermAr = listOf("الفصل الأول", "الفصل الثاني", "الفصل الثالث")

/** A first draft of the teacher's remark, in English and Arabic, from the class's own figures; he changes it as he likes. */
fun Store.draftClassRemark(list: List<Learner>, term: Int, final: Boolean): Pair<String, String> {
    val sm = scoreSummary(list, term, final)
    val n = sm.marked.size; val f = sm.fail.size
    val avg = sm.average?.let { fmt2(it) } ?: "–"
    val en = StringBuilder(); val ar = StringBuilder()
    val what = if (final) "Final result" else "Exam"; val whatAr = if (final) "المعدل" else "الامتحان"
    en.append("$what, ${TermNames[term - 1].trimEnd('.')}: ")
    ar.append("$whatAr، ${TermAr[term - 1]}: ")
    if (n == 0) { en.append("no marks yet."); ar.append("لا توجد علامات بعد.") }
    else if (f == 0) {
        en.append("all $n learners got 5 or more; the class average is $avg/10.")
        ar.append("تحصّل جميع التلاميذ ($n) على 5 أو أكثر، ومعدل القسم $avg من 10.")
    } else {
        en.append("$f of $n learners (${sm.pct(f)}%) got under 5; the class average is $avg/10.")
        ar.append("تحصّل $f من أصل $n تلميذا (${sm.pct(f)}%) على أقل من 5، ومعدل القسم $avg من 10.")
    }
    val j = sm.absent.count { it.second == "j" }; val u = sm.absent.count { it.second == "u" }
    if (j + u > 0) {
        en.append(" Absent from the exam: ${j + u} ($j justified, $u unjustified).")
        ar.append(" الغائبون عن الامتحان: ${j + u} (مبرر: $j، غير مبرر: $u).")
    }
    if (final) {   // the weakest part of the result
        val parts = listOf("0" to ("Oral" to "التعبير الشفهي"), "1" to ("Reading" to "القراءة"), "2" to ("Writing" to "الكتابة"), "3" to ("the exam" to "الامتحان"))
            .mapNotNull { (fld, nm) -> list.mapNotNull { if (fld == "3") mark(it.id, term, fld) else adjusted(it.id, term, fld) }.takeIf { it.isNotEmpty() }?.let { nm to it.average() } }
        parts.minByOrNull { it.second }?.let { (nm, a) ->
            if (a < 6.5) { en.append(" The weakest part is ${nm.first} (class average ${fmt2(a)}/10)."); ar.append(" أضعف جانب هو ${nm.second} (معدل القسم ${fmt2(a)} من 10).") }
        }
    }
    if (n > 0 && f > 0) {
        en.append("\nPossible reasons: difficulty reading and understanding the instructions, weak spelling and vocabulary, not enough revision at home" + (if (j + u > 0) ", and absences." else "."))
        ar.append("\nالأسباب المحتملة: صعوبة في قراءة التعليمات وفهمها، ضعف في الإملاء والمفردات، قلة المراجعة في البيت" + (if (j + u > 0) "، والغيابات." else "."))
        en.append("\nSuggested solutions: remedial sessions for the learners who failed, more reading and writing practice in class, short regular quizzes and revision games, and pair work with stronger classmates.")
        ar.append("\nالحلول المقترحة: حصص معالجة للتلاميذ المتعثرين، مزيد من التدرب على القراءة والكتابة في القسم، اختبارات قصيرة منتظمة وألعاب مراجعة، والعمل الثنائي مع زملاء متمكنين.")
        en.append("\nLearners under 5: " + sm.fail.joinToString(", ") { "${it.first.name} (${fmt2(it.second)})" } + ".")
        ar.append("\nالتلاميذ المتحصلون على أقل من 5: " + sm.fail.joinToString("، ") { "${arName(it.first)} (${fmt2(it.second)})" } + ".")
    } else if (n > 0) {
        en.append("\nSuggested: keep the same pace, with enrichment activities for the best learners and regular revision.")
        ar.append("\nالمقترح: مواصلة نفس الوتيرة مع أنشطة إثرائية للمتفوقين ومراجعة منتظمة.")
    }
    return en.toString() to ar.toString()
}

// ---------------- One side of Class insights: the pie, success / failure names, absences, the remark ----------------

@Composable
private fun PieChart(counts: Map<Int, Int>, size: androidx.compose.ui.unit.Dp) {
    val total = counts.values.sum()
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val bg = MaterialTheme.colorScheme.surface
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        if (total == 0) { drawCircle(empty); return@Canvas }
        var a = -90f
        counts.filter { it.value > 0 }.forEach { (b, c) ->
            val sweep = 360f * c / total
            drawArc(BucketColors[b], a, sweep, useCenter = true)
            if (sweep < 360f) drawArc(bg, a, sweep, useCenter = true, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
            a += sweep
        }
    }
}

@Composable
private fun ScorePanel(s: Store, list: List<Learner>, level: String, group: String, term: Int, final: Boolean, modifier: Modifier) {
    val sm = s.scoreSummary(list, term, final)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    var show by remember(final) { mutableStateOf(0) }    // 0 nothing, 1 success, 2 failures
    Panel(if (final) "Final result" else "Exam", if (final) Teal else PassGreen, modifier) {
        Text(if (final) "Result = ((oral + reading + writing) ÷ 3 + exam) ÷ 2" else "The exam mark only", fontSize = 12.sp, color = dim)
        Spacer(Modifier.height(10.dp))
        if (sm.marked.isEmpty()) Text(if (final) "No final results yet (they need oral, reading, writing and exam)." else "No exam marks yet.", color = dim)
        else BoxWithConstraints(Modifier.fillMaxWidth()) {
            val legend: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                Text("Marks out of 10", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                sm.buckets.filter { it.value > 0 }.toSortedMap(compareByDescending { it }).forEach { (b, c) ->
                    Row(Modifier.padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(BucketColors[b], RoundedCornerShape(3.dp)))
                        Text("  " + bucketLabel(b), Modifier.width(78.dp), fontSize = 13.sp)
                        Text("$c learner" + (if (c > 1) "s" else "") + "  (${sm.pct(c)}%)", fontSize = 13.sp, color = dim)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Average: " + (sm.average?.let { fmt2(it) } ?: "–") + " / 10", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            }
            // on a phone the pie sits above its key
            if (maxWidth < 420.dp) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PieChart(sm.buckets, 190.dp); Spacer(Modifier.height(10.dp)); legend(Modifier.fillMaxWidth())
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                PieChart(sm.buckets, 170.dp); Spacer(Modifier.width(16.dp)); legend(Modifier.weight(1f))
            }
        }
        // the green / red percentage bar of the whole class
        if (sm.marked.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            PassFailBar(ExamCount(sm.pass.size, sm.fail.size), 34)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple(1, "✓ Success  ${sm.pass.size}  (${sm.pct(sm.pass.size)}%)", PassGreen), Triple(2, "✗ Failures  ${sm.fail.size}  (${sm.pct(sm.fail.size)}%)", FailRed)).forEach { (k, label, col) ->
                val on = show == k
                Column(Modifier.weight(1f).background(if (on) col else col.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).clickable { show = if (on) 0 else k }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = if (on) Color.White else col)
                    Text(if (k == 1) "5 or more" else "under 5", fontSize = 12.sp, color = if (on) Color.White else dim)
                }
            }
        }
        if (show != 0) Row(Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp)) {
            Text("N°", Modifier.width(34.dp), fontSize = 12.sp, color = dim); Text("Learner", Modifier.weight(1f), fontSize = 12.sp, color = dim)
            Text("Age", Modifier.width(76.dp), fontSize = 12.sp, color = dim); Text("Mark", fontSize = 12.sp, color = dim)
        }
        if (show == 0 && sm.marked.isNotEmpty()) Text("Click Success or Failures to see the names.", Modifier.padding(top = 6.dp), fontSize = 12.sp, color = dim)
        if (show != 0) {
            val rows = if (show == 1) sm.pass else sm.fail
            if (rows.isEmpty()) Text(if (show == 1) "Nobody yet." else "Nobody under 5. 🎉", Modifier.padding(top = 8.dp), color = dim)
            Column(Modifier.padding(top = 6.dp)) {
                rows.forEach { (l, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp).background((if (v >= 5.0) PassGreen else FailRed).copy(alpha = 0.12f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(s.numberOf(l)), Modifier.width(34.dp), color = dim)
                        Text(l.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(s.ageText(l.id), Modifier.width(76.dp), fontSize = 12.sp, color = dim)
                        Text(fmt2(v), fontWeight = FontWeight.ExtraBold, color = if (v >= 5.0) Color(0xFF2E7D32) else Color(0xFFC62828))
                    }
                }
            }
        }
        // absences and learners still without a mark
        // the Justified / Unjustified buttons only once the class has exam marks (3PS first term has no exam: no list of 28 buttons)
        val askAbsent = !final && sm.missing.isNotEmpty() && sm.marked.isNotEmpty()
        if (sm.absent.isNotEmpty() || askAbsent) {
            Spacer(Modifier.height(12.dp))
            Text(if (final) "No result: absent from the exam" else "Absent from the exam", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            sm.absent.forEach { (l, code) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(34.dp), color = dim)
                    Text(l.name, Modifier.weight(1f), maxLines = 1)
                    Text(s.ageText(l.id) + "   ", fontSize = 12.sp, color = dim)
                    Text(absenceEn(code), fontSize = 12.sp, color = if (code == "u") Color(0xFFC62828) else Color(0xFFE65100), fontWeight = FontWeight.Bold)
                    if (!final) Text("  ✕", Modifier.clickable { s.setExamAbsence(l.id, term, "") }.padding(4.dp), color = dim)
                }
            }
            if (askAbsent) {
                Text("No exam mark yet – mark the absent ones:", Modifier.padding(top = 6.dp), fontSize = 12.sp, color = dim)
                sm.missing.forEach { l ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(s.numberOf(l)), Modifier.width(34.dp), color = dim)
                        Text(l.name, Modifier.weight(1f), maxLines = 1)
                        listOf("j" to "Justified", "u" to "Unjustified").forEach { (c, t) ->
                            Text(t, Modifier.padding(start = 6.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                .clickable { s.setExamAbsence(l.id, term, c) }.padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        // the teacher's remark
        Spacer(Modifier.height(14.dp))
        Text("Teacher's remark", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Text("Why these results, and what to do. It goes into the English Excel report; the Arabic report gets the Arabic version of the draft.", fontSize = 12.sp, color = dim)
        var ask by remember(final) { mutableStateOf(false) }
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ask) "✍ Replace my text with a new draft?  Yes" else "✍ Write a draft for me",
                Modifier.background(Teal.copy(alpha = 0.16f), RoundedCornerShape(14.dp)).clickable {
                    val hasText = s.classRemark(level, group, term, final, "en").isNotBlank()
                    if (hasText && !ask) ask = true
                    else { val (en, ar) = s.draftClassRemark(list, term, final); s.setClassRemark(level, group, term, final, "en", en); s.setClassRemark(level, group, term, final, "ar", ar); ask = false }
                }.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0E7C6F))
            if (ask) Text("   No", Modifier.clickable { ask = false }.padding(6.dp), fontSize = 13.sp, color = dim)
        }
        RemarkBox(s, level, group, term, final, "en")
        if (sm.fail.isNotEmpty()) Text("Under 5: " + sm.fail.joinToString(", ") { it.first.name + " (" + fmt2(it.second) + ")" }, Modifier.padding(top = 6.dp), fontSize = 12.sp, color = Color(0xFFC62828))
    }
}

@Composable
private fun RemarkBox(s: Store, level: String, group: String, term: Int, final: Boolean, lang: String) {
    val stored = s.classRemark(level, group, term, final, lang)
    var t by remember(level, group, term, final, lang) { mutableStateOf(stored) }
    LaunchedEffect(stored) { if (stored != t) t = stored }
    val ar = lang == "ar"
    androidx.compose.material3.OutlinedTextField(t, { t = it; s.setClassRemark(level, group, term, final, lang, it) }, Modifier.fillMaxWidth(),
        label = { Text(if (ar) "بالعربية" else "In English") }, minLines = 3,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, textDirection = if (ar) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr))
}

// ---------------- Birth date and age (13 Dec 2026): from the Ministry marks file, kept as "<id>|0|dob" = yyyy-MM-dd ----------------

fun Store.birthDate(lid: String): java.time.LocalDate? = try { java.time.LocalDate.parse(nget(lid, 0, "dob")) } catch (e: Exception) { null }
fun Store.setBirthDate(lid: String, iso: String) {
    val d = try { java.time.LocalDate.parse(iso.trim().take(10)) } catch (e: Exception) { null } ?: return
    if (nget(lid, 0, "dob") != d.toString()) nset(lid, 0, "dob", d.toString())
}
/** The official Arabic name (family name first, as in the Ministry file), kept as "<id>|0|nar"; the app's name when unknown. */
fun Store.arName(l: Learner): String = nget(l.id, 0, "nar").ifBlank { l.name }
fun Store.setArName(lid: String, name: String) { val n = name.trim().replace(Regex("\\s+"), " "); if (n.isNotEmpty() && nget(lid, 0, "nar") != n) nset(lid, 0, "nar", n) }
/** "9 سنوات و3 أشهر" (for the Arabic report). */
fun Store.ageTextAr(lid: String): String {
    val b = birthDate(lid) ?: return ""
    val p = java.time.Period.between(b, java.time.LocalDate.now())
    val y = p.years; val m = p.months
    val ys = when { y == 1 -> "سنة"; y == 2 -> "سنتان"; y in 3..10 -> "$y سنوات"; else -> "$y سنة" }
    val ms = when { m == 0 -> ""; m == 1 -> " وشهر"; m == 2 -> " وشهران"; m in 3..10 -> " و$m أشهر"; else -> " و$m شهرا" }
    return ys + ms
}
fun levelAr(level: String) = when (level) { "3PS" -> "السنة الثالثة ابتدائي"; "4PS" -> "السنة الرابعة ابتدائي"; "5PS" -> "السنة الخامسة ابتدائي"; else -> level }
fun groupAr(group: String) = "الفوج " + when (group) { "A" -> "أ"; "B" -> "ب"; "C" -> "ج"; "D" -> "د"; "E" -> "هـ"; "F" -> "و"; else -> group }
fun termAr(term: Int) = TermAr.getOrElse(term - 1) { "" }

/** "8 y 4 m" today, or "" when the birth date is not known. */
fun Store.ageText(lid: String): String {
    val b = birthDate(lid) ?: return ""
    val p = java.time.Period.between(b, java.time.LocalDate.now())
    return "${p.years} y ${p.months} m"
}
