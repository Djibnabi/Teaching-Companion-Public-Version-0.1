@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Locale
import java.util.UUID

/*
 * The teacher's weekly timetable (Sunday - Thursday), with
 *  - one-week changes (moved / cancelled / extra lesson), shown in TtAmber
 *  - the school calendar: national + religious holidays, school holidays, exam weeks, his own days (green)
 *  - a Ramadan layer (purple, crescent): school hours shortened by the Ministry rule, lessons shrunk to fit
 * Everything is stored in Store.tt (synced with the PC, tag "T"):
 *   slot|id  school, day(1=Sun..5=Thu), level, group, start, end         (minutes after midnight)
 *   ch|id    date, slotId ("" = extra lesson), newDate ("" = no lesson), start, end, level, group, school, note
 *   rt|slotId  start, end      his own Ramadan time for a weekly lesson
 *   hrs|school system(single/double), periods, Tuesday periods         ("480-690,780-900")
 *   rr       Ramadan rule (start, cuts, break...)
 *   ev|id    from, to, title, kind (off/event/exam)                     his own days
 *   evx|id   "" = built-in day hidden, or from, to = moved / confirmed
 *   remind|key  a reminder he has dealt with
 */

private val TS = SYNC_SEP
private fun tsplit(v: String) = v.split(TS)
private fun tjoin(vararg a: Any?) = a.joinToString(TS) { it?.toString() ?: "" }
fun hm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
private fun r5(m: Double) = (Math.round(m / 5.0) * 5).toInt()
private fun pd(t: String): LocalDate? = try { LocalDate.parse(t) } catch (e: Exception) { null }
val TtDays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday")
fun ttDay(d: LocalDate) = d.dayOfWeek.value % 7 + 1          // Sunday = 1 ... Thursday = 5, Friday 6, Saturday 7
fun weekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value % 7).toLong())
private val fDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val fLong = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
private val fMonth = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

private val GreenOff = Color(0xFF2E7D32)
private val GreenEvent = Color(0xFF7CB342)
private val ExamBlue = Color(0xFF1565C0)
private val RamPurple = Color(0xFF5E35B1)
private val RamDeep = Color(0xFF311B92)
private val TtAmber = Color(0xFFFF8F00)
private val Ink = Color(0xFF1B1B1F)
fun ttLevelColor(l: String) = when (l) { "3PS" -> Color(0xFF00838F); "4PS" -> Color(0xFF3949AB); else -> Color(0xFFC2185B) }

class TtSlot(val id: String, val school: String, val day: Int, val level: String, val group: String, val start: Int, val end: Int)
class TtChange(val id: String, val date: LocalDate?, val slot: String, val newDate: LocalDate?, val start: Int, val end: Int,
               val level: String, val group: String, val school: String, val note: String, val fixed: Boolean = false)   // fixed = times set in the Ramadan view, not shrunk again
class Period(val start: Int, val end: Int) { val len get() = end - start }
class SchoolHours(val system: String, val week: List<Period>, val tue: List<Period>)
data class RamadanRule(val start: Int = 510, val amCut: Int = 45, val pmCut: Int = 30, val brk: Int = 75, val tueLen: Int = 195, val dblAm: Int = 105, val dblPm: Int = 90)
class DayMark(val id: String, val from: LocalDate, val to: LocalDate, val title: String, val kind: String,
              val expected: Boolean = false, val own: Boolean = false, val changed: Boolean = false)
operator fun DayMark.contains(d: LocalDate) = !d.isBefore(from) && !d.isAfter(to)

// ---------------- stored data ----------------
fun Store.ttSlots(): List<TtSlot> = tt.entries.filter { it.key.startsWith("slot|") }.mapNotNull { e ->
    val p = tsplit(e.value); if (p.size < 6) null
    else TtSlot(e.key.substring(5), p[0], p[1].toIntOrNull() ?: 1, p[2], p[3], p[4].toIntOrNull() ?: 0, p[5].toIntOrNull() ?: 0)
}
fun Store.putSlot(x: TtSlot) { tt["slot|${x.id}"] = tjoin(x.school, x.day, x.level, x.group, x.start, x.end); save() }
fun Store.ttChanges(): List<TtChange> = tt.entries.filter { it.key.startsWith("ch|") }.map { e ->
    val p = tsplit(e.value)
    TtChange(e.key.substring(3), pd(p.getOrElse(0) { "" }), p.getOrElse(1) { "" }, pd(p.getOrElse(2) { "" }), p.getOrElse(3) { "0" }.toIntOrNull() ?: 0,
        p.getOrElse(4) { "0" }.toIntOrNull() ?: 0, p.getOrElse(5) { "" }, p.getOrElse(6) { "" }, p.getOrElse(7) { "" }, p.getOrElse(8) { "" }, p.getOrElse(9) { "" } == "1")
}
fun Store.putChange(c: TtChange) { tt["ch|${c.id}"] = tjoin(c.date, c.slot, c.newDate, c.start, c.end, c.level, c.group, c.school, c.note, if (c.fixed) "1" else ""); save() }

private fun periodsText(l: List<Period>) = l.joinToString(",") { "${it.start}-${it.end}" }
private fun parsePeriods(t: String) = t.split(",").mapNotNull {
    val a = it.split("-"); val st = a.getOrNull(0)?.trim()?.toIntOrNull(); val en = a.getOrNull(1)?.trim()?.toIntOrNull()
    if (st != null && en != null && en > st) Period(st, en) else null
}.sortedBy { it.start }
fun presetHours(system: String) =
    if (system == "double") SchoolHours("double", listOf(Period(480, 630), Period(630, 780), Period(780, 900), Period(900, 1020)), listOf(Period(480, 630), Period(630, 780)))
    else SchoolHours("single", listOf(Period(480, 690), Period(780, 900)), listOf(Period(480, 750)))
fun Store.hoursOf(school: String): SchoolHours =
    tt["hrs|$school"]?.let { val p = tsplit(it); SchoolHours(p[0], parsePeriods(p.getOrElse(1) { "" }), parsePeriods(p.getOrElse(2) { "" })) }
        ?.takeIf { it.week.isNotEmpty() } ?: presetHours("single")
fun Store.putHours(school: String, h: SchoolHours) { tt["hrs|$school"] = tjoin(h.system, periodsText(h.week), periodsText(h.tue)); save() }
fun Store.rule(): RamadanRule = tt["rr"]?.let { v ->
    val p = tsplit(v).map { it.toIntOrNull() }; val d = RamadanRule()
    RamadanRule(p.getOrNull(0) ?: d.start, p.getOrNull(1) ?: d.amCut, p.getOrNull(2) ?: d.pmCut, p.getOrNull(3) ?: d.brk, p.getOrNull(4) ?: d.tueLen, p.getOrNull(5) ?: d.dblAm, p.getOrNull(6) ?: d.dblPm)
} ?: RamadanRule()
fun Store.putRule(r: RamadanRule) { tt["rr"] = tjoin(r.start, r.amCut, r.pmCut, r.brk, r.tueLen, r.dblAm, r.dblPm); save() }

// ---------------- Ramadan hours ----------------
/** School periods in Ramadan, by the Ministry rule (communique of 16 Feb 2026): from 8:30; single shift: morning -45 min, 1 h 15 break,
 *  afternoon -30 min, Tuesday 4 h 30 -> 3 h 15; double shift: morning periods 2 h 30 -> 1 h 45, afternoon 2 h -> 1 h 30, one after the other. */
fun ramadanPeriods(h: SchoolHours, tuesday: Boolean, r: RamadanRule): List<Period> {
    val src = (if (tuesday && h.tue.isNotEmpty()) h.tue else h.week).sortedBy { it.start }
    val out = ArrayList<Period>(); var t = r.start
    if (h.system == "double") {
        src.forEach { p -> val len = if (p.start < 720) r.dblAm else r.dblPm; out.add(Period(t, t + len)); t += len }
        return out
    }
    var prevMorning: Boolean? = null
    src.forEach { p ->
        val morning = p.start < 720
        if (prevMorning == true && !morning) t += r.brk
        val len = when {
            tuesday && src.size == 1 -> p.len - (270 - r.tueLen)
            morning -> p.len - r.amCut
            else -> p.len - r.pmCut
        }.coerceAtLeast(30)
        out.add(Period(t, t + len)); t += len; prevMorning = morning
    }
    return out
}
private fun mapTime(t: Int, normal: List<Period>, ram: List<Period>, isEnd: Boolean): Int? {
    val ns = normal.sortedBy { it.start }
    val i = ns.indexOfFirst { if (isEnd) t > it.start && t <= it.end else t >= it.start && t < it.end }
    if (i < 0 || i >= ram.size) return null
    val p = ns[i]; val q = ram[i]
    return r5(q.start + (t - p.start) * q.len.toDouble() / p.len)
}
/** The time a lesson takes place. In Ramadan: his own Ramadan time, else shrunk to fit the shorter period. null = outside the school hours. */
fun Store.lessonTime(start: Int, end: Int, school: String, day: Int, ram: Boolean, slotId: String = ""): Pair<Int, Int>? {
    if (!ram) return start to end
    if (slotId.isNotEmpty()) tt["rt|$slotId"]?.let { v -> val p = tsplit(v); val a = p[0].toIntOrNull(); val b = p.getOrNull(1)?.toIntOrNull(); if (a != null && b != null) return a to b }
    val h = hoursOf(school); val tue = day == 3
    val normal = if (tue && h.tue.isNotEmpty()) h.tue else h.week
    val rp = ramadanPeriods(h, tue, rule())
    val a = mapTime(start, normal, rp, false) ?: return null
    val b = mapTime(end, normal, rp, true) ?: return null
    return a to maxOf(b, a + 5)
}

// ---------------- the school calendar ----------------
private fun d(y: Int, m: Int, dd: Int) = LocalDate.of(y, m, dd)
private fun hij(y: Int, m: Int, dd: Int): LocalDate? = try { LocalDate.from(HijrahDate.of(y, m, dd)) } catch (e: Exception) { null }

/** School years whose official Ministry calendar is built into the app (the year it starts). */
val OfficialYears = setOf(2026)
/** 2026/2027: Ministry communique of 5 Oct 2026 (holidays run from the evening before to the morning after). */
private val OfficialDays = listOf(
    DayMark("y26-start", d(2026, 9, 21), d(2026, 9, 21), "First school day for pupils", "event"),
    DayMark("y26-autumn", d(2026, 10, 28), d(2026, 11, 1), "Autumn holiday", "off"),
    DayMark("y26-elect", d(2026, 11, 28), d(2026, 11, 28), "Local elections (APC / APW)", "event"),
    DayMark("y26-ex1", d(2026, 12, 6), d(2026, 12, 10), "Term 1 exams", "exam"),
    DayMark("y26-winter", d(2026, 12, 18), d(2027, 1, 2), "Winter holiday", "off"),
    DayMark("y26-ex2a", d(2027, 3, 2), d(2027, 3, 4), "Term 2 exams", "exam"),
    DayMark("y26-ex2b", d(2027, 3, 7), d(2027, 3, 8), "Term 2 exams", "exam"),
    DayMark("y26-spring", d(2027, 3, 19), d(2027, 4, 3), "Spring holiday", "off"),
    DayMark("y26-ex3", d(2027, 5, 23), d(2027, 5, 27), "Term 3 exams", "exam"),
    DayMark("y26-teach", d(2027, 7, 9), d(2027, 7, 9), "Teachers' summer holiday starts", "event"),
)

private fun builtInMarks(from: LocalDate, to: LocalDate): List<DayMark> {
    val out = ArrayList<DayMark>()
    for (y in from.year..to.year) {
        out += DayMark("ny$y", d(y, 1, 1), d(y, 1, 1), "New Year's Day", "off")
        out += DayMark("yen$y", d(y, 1, 12), d(y, 1, 12), "Yennayer (Amazigh New Year)", "off")
        out += DayMark("may$y", d(y, 5, 1), d(y, 5, 1), "Labour Day", "off")
        out += DayMark("ind$y", d(y, 7, 5), d(y, 7, 5), "Independence Day", "off")
        out += DayMark("rev$y", d(y, 11, 1), d(y, 11, 1), "Revolution Day", "off")
    }
    val h0 = try { HijrahDate.from(from).get(ChronoField.YEAR) } catch (e: Exception) { 0 }
    val h1 = try { HijrahDate.from(to).get(ChronoField.YEAR) } catch (e: Exception) { -1 }
    for (h in h0..h1) {
        fun add(id: String, a: LocalDate?, b: LocalDate?, title: String, kind: String) { if (a != null && b != null) out += DayMark("h$h-$id", a, b, title, kind, expected = true) }
        add("new", hij(h, 1, 1), hij(h, 1, 1), "Islamic New Year $h", "off")
        add("ashura", hij(h, 1, 10), hij(h, 1, 10), "Achoura", "off")
        add("mawlid", hij(h, 3, 12), hij(h, 3, 12), "Mawlid (the Prophet's birthday)", "off")
        add("ram", hij(h, 9, 1), hij(h, 9, 1), "Ramadan", "ramadan")
        add("fitr", hij(h, 10, 1), hij(h, 10, 2), "Eid El Fitr", "off")
        add("adha", hij(h, 12, 10), hij(h, 12, 11), "Eid El Adha", "off")
    }
    out += OfficialDays
    return out
}

/** All marked days around [from, to] with his changes applied: moved / confirmed / hidden built-in days and his own days. */
fun Store.dayMarks(from: LocalDate, to: LocalDate): List<DayMark> {
    val list = builtInMarks(from.minusDays(60), to.plusDays(60)).mapNotNull { m ->
        val x = tt["evx|${m.id}"] ?: return@mapNotNull m
        if (x.isEmpty()) null
        else { val p = tsplit(x); val a = pd(p[0]) ?: m.from; val b = pd(p.getOrElse(1) { "" }) ?: a; DayMark(m.id, a, b, m.title, m.kind, expected = false, changed = true) }
    }.toMutableList()
    // Ramadan lasts until the day before Eid El Fitr (moving either one moves the end of Ramadan)
    for (i in list.indices) {
        val m = list[i]
        if (m.kind == "ramadan") {
            val h = m.id.removePrefix("h").substringBefore("-")
            val fitr = list.firstOrNull { it.id == "h$h-fitr" }
            val end = fitr?.from?.minusDays(1) ?: m.from.plusDays(29)
            list[i] = DayMark(m.id, m.from, end, m.title, m.kind, m.expected, m.own, m.changed)
        }
    }
    tt.entries.filter { it.key.startsWith("ev|") }.forEach { e ->
        val p = tsplit(e.value); val a = pd(p.getOrElse(0) { "" }); val b = pd(p.getOrElse(1) { "" }) ?: a
        if (a != null && b != null) list += DayMark(e.key.substring(3), a, b, p.getOrElse(2) { "My day" }, p.getOrElse(3) { "event" }, own = true)
    }
    return list.filter { !it.to.isBefore(from) && !it.from.isAfter(to) }.sortedBy { it.from }
}
fun Store.moveMark(m: DayMark, days: Long) { tt["evx|${m.id}"] = tjoin(m.from.plusDays(days), m.to.plusDays(days)); save() }
fun Store.confirmMark(m: DayMark) { tt["evx|${m.id}"] = tjoin(m.from, m.to); save() }

/** Reminders: check the new school year's calendar; confirm Ramadan and Eid El Fitr once the moon has been seen. */
class TtReminder(val key: String, val text: String, val mark: DayMark? = null)
fun Store.ttReminders(today: LocalDate): List<TtReminder> {
    val out = ArrayList<TtReminder>()
    val sy = if (today.monthValue >= 8) today.year else today.year - 1
    val inStart = (today.monthValue == 7 && today.dayOfMonth >= 20) || today.monthValue == 8 || today.monthValue == 9 || (today.monthValue == 10 && today.dayOfMonth <= 10)
    if (inStart && sy !in OfficialYears && tt["remind|year$sy"] == null)
        out += TtReminder("year$sy", "New school year $sy/${sy + 1}: the official calendar (school holidays, exam weeks) is not in the app yet. Add the dates with “+ Add a day” in the Calendar, or ask for an app update.")
    dayMarks(today.minusDays(5), today.plusDays(5)).forEach { m ->
        val isRam = m.kind == "ramadan"; val isFitr = m.id.endsWith("-fitr")
        if ((isRam || isFitr) && m.expected && tt["remind|${m.id}"] == null && !today.isBefore(m.from.minusDays(3)) && !today.isAfter(m.from.plusDays(1))) {
            val what = if (isRam) "Ramadan is expected to start on ${m.from.format(fLong)}." else "Eid El Fitr (the end of Ramadan) is expected on ${m.from.format(fLong)}."
            out += TtReminder(m.id, "$what The date depends on the moon: when it is announced, confirm it or move it by one day.", m)
        }
    }
    return out
}


// ---------------- the clock time picker (hour dial, then minute dial; 24 h, no AM/PM) ----------------
private val ClockAccent = Color(0xFF6200EE)
private val ClockFace = Color(0xFFE4E1EA)
private val ClockSoft = Color(0xFFEADDFF)
/** true when the screen is tall enough to put the minute dial under the hour dial (else beside it). */
private val LocalTtTall = staticCompositionLocalOf { false }

private fun angleOf(p: Offset, c: Offset): Double = (Math.toDegrees(atan2((p.x - c.x).toDouble(), (c.y - p.y).toDouble())) + 360.0) % 360.0

@Composable
private fun Dial(size: Dp, hand: Double, handRatio: Float, selLabel: String, labels: List<Triple<String, Double, Float>>, onPoint: (Offset, Offset, Float) -> Unit) {
    val px = with(LocalDensity.current) { size.toPx() }
    val c = Offset(px / 2, px / 2); val radius = px / 2
    val point by rememberUpdatedState(onPoint)
    Box(Modifier.size(size).background(ClockFace, CircleShape)
        .pointerInput(Unit) { detectTapGestures { point(it, c, radius) } }
        .pointerInput(Unit) { detectDragGestures(onDragStart = { point(it, c, radius) }) { ch, _ -> ch.consume(); point(ch.position, c, radius) } }) {
        val a = Math.toRadians(hand)
        Canvas(Modifier.fillMaxSize()) {
            val r = radius * handRatio
            drawLine(ClockAccent, c, Offset(c.x + (r * sin(a)).toFloat(), c.y - (r * cos(a)).toFloat()), strokeWidth = 2.dp.toPx())
            drawCircle(ClockAccent, 4.dp.toPx(), c)
        }
        labels.forEach { (t, ang, rr) ->
            val b = Math.toRadians(ang)
            Box(Modifier.offset(size / 2 + size / 2 * rr * sin(b).toFloat() - 18.dp, size / 2 - size / 2 * rr * cos(b).toFloat() - 18.dp).size(36.dp), contentAlignment = Alignment.Center) {
                Text(t, color = Ink, fontSize = if (rr < 0.7f) 13.sp else 16.sp)
            }
        }
        Box(Modifier.offset(size / 2 + size / 2 * handRatio * sin(a).toFloat() - 21.dp, size / 2 - size / 2 * handRatio * cos(a).toFloat() - 21.dp)
            .size(42.dp).background(ClockAccent, CircleShape), contentAlignment = Alignment.Center) {
            Text(selLabel, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ClockPickerDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var h by remember { mutableStateOf((initial / 60) % 24) }
    var m by remember { mutableStateOf(initial % 60) }
    var onMin by remember { mutableStateOf(false) }
    val tall = LocalTtTall.current
    val dial = if (tall) 220.dp else 210.dp
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color.White, titleContentColor = Ink, textContentColor = Ink,
        confirmButton = { TextButton({ onPick(h * 60 + m) }) { Text("OK", color = ClockAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp) } },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL", color = ClockAccent, fontSize = 16.sp) } },
        title = { Text(title.uppercase(Locale.ENGLISH), fontSize = 13.sp, color = Color(0xFF616161)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClockDigits("%02d".format(h), !onMin) { onMin = false }
                    Text(" : ", fontSize = 44.sp, color = Ink, fontWeight = FontWeight.Bold)
                    ClockDigits("%02d".format(m), onMin) { onMin = true }
                }
                Spacer(Modifier.height(10.dp))
                val hourDial: @Composable () -> Unit = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Hour", fontSize = 13.sp, color = Color(0xFF616161))
                        val outer = (1..12).map { Triple("$it", (it % 12) * 30.0, 0.80f) }
                        val inner = (13..24).map { Triple(if (it == 24) "00" else "$it", (it % 12) * 30.0, 0.52f) }
                        Dial(dial, (h % 12) * 30.0, if (h in 1..12) 0.80f else 0.52f, if (h == 0) "00" else "$h", outer + inner) { p, c, r ->
                            val idx = ((angleOf(p, c) / 30.0).roundToInt()) % 12
                            val inside = (p - c).getDistance() < r * 0.66f
                            h = if (inside) (if (idx == 0) 0 else idx + 12) else (if (idx == 0) 12 else idx)
                            onMin = false
                        }
                    }
                }
                val minuteDial: @Composable () -> Unit = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Minutes", fontSize = 13.sp, color = Color(0xFF616161))
                        Dial(dial, m * 6.0, 0.80f, "%02d".format(m), (0..11).map { Triple("%02d".format(it * 5), it * 30.0, 0.80f) }) { p, c, _ ->
                            m = ((angleOf(p, c) / 6.0).roundToInt()) % 60
                            onMin = true
                        }
                    }
                }
                if (tall) { hourDial(); Spacer(Modifier.height(10.dp)); minuteDial() }
                else Row { hourDial(); Spacer(Modifier.width(16.dp)); minuteDial() }
            }
        })
}

@Composable
private fun ClockDigits(t: String, on: Boolean, click: () -> Unit) {
    Box(Modifier.background(if (on) ClockSoft else Color(0xFFE6E6E6), RoundedCornerShape(8.dp)).clickable(onClick = click).padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text(t, fontSize = 52.sp, color = if (on) ClockAccent else Ink)
    }
}

@Composable
private fun TimeField(label: String, m: Int, labelWidth: Dp = 96.dp, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        if (label.isNotEmpty()) Text(label, Modifier.width(labelWidth), fontSize = 14.sp)
        OutlinedButton({ open = true }) { Text("🕗 " + hm(m), fontSize = 19.sp, fontWeight = FontWeight.Bold) }
    }
    if (open) ClockPickerDialog(label.ifEmpty { "Time" }, m, { open = false }) { onChange(it); open = false }
}

// ---------------- small controls ----------------
@Composable
private fun Stepper(label: String, text: String, onMinus: () -> Unit, onPlus: () -> Unit, bigMinus: (() -> Unit)? = null, bigPlus: (() -> Unit)? = null, bigLabel: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, Modifier.width(96.dp), fontSize = 14.sp)
        if (bigMinus != null) TextButton(bigMinus, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("−$bigLabel", fontSize = 13.sp) }
        OutlinedButton(onMinus, Modifier.size(46.dp, 40.dp), contentPadding = PaddingValues(0.dp)) { Text("−", fontSize = 20.sp) }
        Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 76.dp).padding(horizontal = 6.dp))
        OutlinedButton(onPlus, Modifier.size(46.dp, 40.dp), contentPadding = PaddingValues(0.dp)) { Text("+", fontSize = 20.sp) }
        if (bigPlus != null) TextButton(bigPlus, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("+$bigLabel", fontSize = 13.sp) }
    }
}
@Composable
private fun DateStepper(label: String, d: LocalDate, onChange: (LocalDate) -> Unit) =
    Stepper(label, d.format(fDay), { onChange(d.minusDays(1)) }, { onChange(d.plusDays(1)) }, { onChange(d.minusDays(7)) }, { onChange(d.plusDays(7)) }, "1 week")
@Composable
private fun NumStepper(label: String, v: Int, unit: String, step: Int = 5, onChange: (Int) -> Unit) =
    Stepper(label, "$v $unit", { onChange((v - step).coerceAtLeast(0)) }, { onChange(v + step) })
@Composable
private fun Chips(options: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp)) {
        options.forEach { (k, l) -> FilterChip(sel == k, { onSel(k) }, { Text(l) }, modifier = Modifier.padding(end = 6.dp)) }
    }
}
private fun newId() = UUID.randomUUID().toString().take(8)

/** One lesson on a given date: the weekly lessons (minus those moved away or cancelled that week) plus the moved and extra ones.
 *  Times follow the Ramadan timetable when the date is in Ramadan. Nothing on a no-school day. Used by Attendance. */
class DayLesson(val level: String, val group: String, val school: String, val start: Int, val end: Int, val changed: Boolean = false)
fun Store.lessonsOn(dd: LocalDate): List<DayLesson> {
    val marks = dayMarks(dd, dd)
    if (marks.any { it.kind == "off" }) return emptyList()
    val ram = marks.any { it.kind == "ramadan" }
    val changes = ttChanges()
    val out = ArrayList<DayLesson>()
    ttSlots().filter { it.day == ttDay(dd) }.forEach { sl ->
        if (changes.none { it.date == dd && it.slot == sl.id })
            lessonTime(sl.start, sl.end, sl.school, sl.day, ram, sl.id)?.let { (a, b) -> out += DayLesson(sl.level, sl.group, sl.school, a, b) }
    }
    changes.filter { it.newDate == dd }.forEach { c ->
        val t = if (c.fixed) c.start to c.end else lessonTime(c.start, c.end, c.school, ttDay(dd), ram)
        t?.let { (a, b) -> out += DayLesson(c.level, c.group, c.school, a, b, changed = true) }
    }
    return out.sortedBy { it.start }
}

// ---------------- the screen ----------------
private sealed class TtItem(val time: Pair<Int, Int>?, val level: String, val group: String, val school: String, val key: String) {
    class Weekly(val slot: TtSlot, time: Pair<Int, Int>?) : TtItem(time, slot.level, slot.group, slot.school, "w" + slot.id)
    class Changed(val ch: TtChange, time: Pair<Int, Int>?, val from: String) : TtItem(time, ch.level, ch.group, ch.school, "c" + ch.id)
    class Gone(val ch: TtChange, val slot: TtSlot?, val to: String) : TtItem(slot?.let { it.start to it.end }, ch.level, ch.group, ch.school, "g" + ch.id)
}
private class TtDrag(val item: TtItem, val from: LocalDate, val size: IntSize)

@Composable
fun TimetableScreen(s: Store, onClose: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTtTall provides (maxHeight >= 760.dp)) { TimetableBody(s, onClose) }
    }
}

@Composable
private fun TimetableBody(s: Store, onClose: () -> Unit) {
    val today = remember { LocalDate.now() }
    val thisWeek = remember { weekStart(today).let { if (ttDay(today) >= 6) it.plusDays(7) else it } }   // Friday / Saturday: the coming week
    var week by remember { mutableStateOf(thisWeek) }
    var view by remember { mutableStateOf(if (s.ttSlots().isEmpty()) "main" else "week") }
    var schoolF by remember { mutableStateOf("") }
    var ramChoice by remember { mutableStateOf<Boolean?>(null) }
    var lessonFor by remember { mutableStateOf<Pair<TtItem, LocalDate>?>(null) }
    var slotEdit by remember { mutableStateOf<TtSlot?>(null) }
    var newMain by remember { mutableStateOf(0) }                      // day 1..5 = new lesson in the main timetable
    var newExtra by remember { mutableStateOf<LocalDate?>(null) }      // extra lesson on one date
    var changeEdit by remember { mutableStateOf<TtChange?>(null) }
    var ramTimeFor by remember { mutableStateOf<TtSlot?>(null) }
    var hoursOpen by remember { mutableStateOf(false) }
    var ruleOpen by remember { mutableStateOf(false) }
    var calOpen by remember { mutableStateOf(false) }
    var dayOpen by remember { mutableStateOf<LocalDate?>(null) }
    var drag by remember { mutableStateOf<TtDrag?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    val cols = remember { mutableStateMapOf<LocalDate, Rect>() }
    var moveTo by remember { mutableStateOf<Triple<TtItem, LocalDate, LocalDate>?>(null) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val ttCtx = LocalContext.current

    val days = (0..4).map { week.plusDays(it.toLong()) }
    val marks = s.dayMarks(week, week.plusDays(4))
    val autoRam = view == "week" && days.any { dd -> marks.any { it.kind == "ramadan" && dd in it } }
    LaunchedEffect(week, view) { ramChoice = null }
    val ram = ramChoice ?: autoRam
    val slots = s.ttSlots().filter { schoolF.isEmpty() || it.school == schoolF }
    val changes = s.ttChanges()
    val schoolName = { id: String -> s.schools.firstOrNull { it.id == id }?.name ?: "" }
    val multiSchool = s.schools.size > 1
    val bg = if (ram) (if (dark) Color(0xFF1E1530) else Color(0xFFF3EEFB)) else MaterialTheme.colorScheme.background
    val head = if (ram) RamDeep else Color(0xFF0B6B57)
    fun chTime(c: TtChange, dd: LocalDate) = if (c.fixed) c.start to c.end else s.lessonTime(c.start, c.end, c.school, ttDay(dd), ram)

    fun itemsOn(dd: LocalDate): List<TtItem> {
        val out = ArrayList<TtItem>()
        val chHere = changes.filter { it.date == dd }
        slots.filter { it.day == ttDay(dd) }.forEach { sl ->
            val c = chHere.firstOrNull { it.slot == sl.id }
            if (c == null) out += TtItem.Weekly(sl, s.lessonTime(sl.start, sl.end, sl.school, sl.day, ram, sl.id))
            else if (c.newDate != dd || c.start != sl.start)
                out += TtItem.Gone(c, sl, if (c.newDate == null) "no lesson this week" else "moved to ${c.newDate.format(fDay)} ${hm(c.start)}")
        }
        changes.filter { it.newDate == dd && (schoolF.isEmpty() || it.school == schoolF) }.forEach { c ->
            val orig = slots.firstOrNull { it.id == c.slot }
            val from = when { c.slot.isEmpty() -> "extra lesson"; orig != null && c.date == dd -> "time changed (was ${hm(orig.start)})"; c.date != null -> "moved from ${c.date.format(fDay)}"; else -> "" }
            out += TtItem.Changed(c, chTime(c, dd), from)
        }
        return out.sortedBy { it.time?.first ?: 9999 }
    }

    Box(Modifier.fillMaxSize().background(bg).onGloballyPositioned { rootPos = it.positionInRoot() }) {
        if (ram) Text("☾", fontSize = 260.sp, color = RamPurple.copy(alpha = 0.10f), modifier = Modifier.align(Alignment.BottomEnd).padding(end = 30.dp))
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints {
            val phoneBar = maxWidth < 500.dp
            Row(Modifier.fillMaxWidth().background(head).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClose) { Text("‹ Back", color = Color.White, fontSize = 17.sp) }
                Text(if (phoneBar) (if (ram) "☾ Ramadan" else "Timetable") else if (ram) "☾ Ramadan timetable" else "🗓 My timetable", color = Color.White, fontSize = if (phoneBar) 18.sp else 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Button({ ramChoice = !ram }, colors = ButtonDefaults.buttonColors(containerColor = if (ram) Color.White else RamPurple, contentColor = if (ram) RamDeep else Color.White)) {
                    Text(if (phoneBar) (if (ram) "Normal" else "☾ Ramadan") else if (ram) "Normal timetable" else "☾ Ramadan timetable", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(view == "main", { view = "main" }, { Text("📋 Main timetable", fontWeight = FontWeight.Bold) }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(view == "week", { view = "week" }, { Text("🗓 Week by week", fontWeight = FontWeight.Bold) }, modifier = Modifier.padding(end = 12.dp))
                if (view == "week") {
                    OutlinedButton({ week = week.minusDays(7) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("‹") }
                    Text("  ${week.format(fDay)} – ${week.plusDays(4).format(fDay)} ${week.plusDays(4).year}  ", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedButton({ week = week.plusDays(7) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("›") }
                    TextButton({ week = thisWeek }) { Text(if (thisWeek == weekStart(today)) "This week" else "Next week") }
                    OutlinedButton({
                        val msg = try { "Saved: " + exportWeekPdf(ttCtx, s, week) } catch (e: Exception) { "Could not print: " + e.message }
                        android.widget.Toast.makeText(ttCtx, msg, android.widget.Toast.LENGTH_LONG).show()
                    }) { Text("🖨 Print this week") }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton({ calOpen = true }) { Text("📅 Calendar") }
                Spacer(Modifier.width(6.dp))
                OutlinedButton({ hoursOpen = true }) { Text("🕗 School hours") }
                Spacer(Modifier.width(6.dp))
                OutlinedButton({ ruleOpen = true }) { Text("☾ Ramadan rules") }
            }
            if (multiSchool) Box(Modifier.padding(horizontal = 8.dp)) { Chips(listOf("" to "All schools") + s.schools.map { it.id to it.name }, schoolF) { schoolF = it } }
            s.ttReminders(today).forEach { r ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp).background(Color(0xFFFFF3E0), RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔔 " + r.text, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    val m = r.mark
                    if (m != null) {
                        TextButton({ s.moveMark(m, -1) }) { Text("1 day earlier", color = Color(0xFF6D4C41)) }
                        TextButton({ s.moveMark(m, 1) }) { Text("1 day later", color = Color(0xFF6D4C41)) }
                        Button({ s.confirmMark(m); s.tt["remind|${r.key}"] = "1"; s.save() }) { Text("Confirmed ✓") }
                    } else Button({ s.tt["remind|${r.key}"] = "1"; s.save() }) { Text("OK") }
                }
            }
            val note = (if (view == "main") "📋 Your main timetable: enter it once, it repeats every week. Tap a lesson to change or delete it."
                else "Press and hold a lesson, then drag it to another day to move it for this week only (amber). Tap a lesson for more.") +
                if (ram) "  ☾ Ramadan hours: school from ${hm(s.rule().start)}, every lesson shrunk to fit the shorter periods." else ""
            Text(note, color = if (ram) (if (dark) Color(0xFFD1C4E9) else RamDeep) else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val shortDays = maxWidth < 500.dp   // five columns on a phone
            Row(Modifier.fillMaxSize().padding(6.dp)) {
                if (view == "main") (1..5).forEach { day ->
                    Column(Modifier.weight(1f).fillMaxHeight().padding(3.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = if (ram) 0.85f else 1f), RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState()).padding(6.dp)) {
                        Text(TtDays[day - 1].let { if (shortDays) it.take(3) else it }, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        slots.filter { it.day == day }.map { TtItem.Weekly(it, s.lessonTime(it.start, it.end, it.school, day, ram, it.id)) }.sortedBy { it.time?.first ?: 9999 }.forEach { it ->
                            LessonCard(it, ram, false, if (multiSchool) schoolName(it.school) else "", onClick = { slotEdit = it.slot })
                        }
                        TextButton({ newMain = day }, contentPadding = PaddingValues(4.dp)) { Text("+ add a lesson", fontSize = 13.sp) }
                    }
                } else days.forEach { dd ->
                    val dm = marks.filter { dd in it && it.kind != "ramadan" }
                    val off = dm.firstOrNull { it.kind == "off" }
                    val isToday = dd == today
                    val dg = drag
                    val target = dg != null && cols[dd]?.let { r -> (dragPos.x + dg.size.width / 2f) in r.left..r.right } == true
                    Column(Modifier.weight(1f).fillMaxHeight().padding(3.dp)
                        .onGloballyPositioned { cols[dd] = it.boundsInRoot() }
                        .background(if (target) TtAmber.copy(alpha = 0.25f) else if (off != null) GreenOff.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface.copy(alpha = if (ram) 0.85f else 1f), RoundedCornerShape(14.dp))
                        .then(if (isToday) Modifier.border(2.dp, if (ram) RamPurple else MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                        .verticalScroll(rememberScrollState()).padding(6.dp)) {
                        Text(TtDays[ttDay(dd) - 1].let { if (shortDays) it.take(3) else it }, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1, modifier = Modifier.clickable { dayOpen = dd })
                        Text(dd.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)) + if (isToday) " · today" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        dm.forEach { m ->
                            val c = when (m.kind) { "off" -> GreenOff; "exam" -> ExamBlue; else -> GreenEvent }
                            Text((if (m.kind == "off") "No school · " else "") + m.title + if (m.expected) " (expected)" else "", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).background(c, RoundedCornerShape(8.dp)).clickable { dayOpen = dd }.padding(6.dp))
                        }
                        itemsOn(dd).forEach { it ->
                            LessonCard(it, ram, off != null, if (multiSchool) schoolName(it.school) else "", dragging = drag?.item?.key == it.key,
                                onClick = { lessonFor = it to dd },
                                onDragStart = if (it is TtItem.Gone) null else { b -> drag = TtDrag(it, dd, IntSize(b.width.roundToInt(), b.height.roundToInt())); dragPos = b.topLeft },
                                onDragBy = { o -> dragPos += o },
                                onDragEnd = {
                                    val d = drag
                                    if (d != null) {
                                        val cx = dragPos.x + d.size.width / 2f
                                        val to = cols.entries.firstOrNull { e -> e.key in days && cx in e.value.left..e.value.right }?.key
                                        if (to != null) moveTo = Triple(d.item, d.from, to)
                                    }
                                    drag = null
                                })
                        }
                        TextButton({ newExtra = dd }, contentPadding = PaddingValues(4.dp)) { Text("+ extra lesson", fontSize = 13.sp) }
                    }
                }
            }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(GreenOff, "No school"); Legend(GreenEvent, "Event"); Legend(ExamBlue, "Exams"); Legend(TtAmber, "Changed this week only"); Legend(RamPurple, "Ramadan")
                Levels.forEach { Legend(ttLevelColor(it), it) }
            }
        }
        drag?.let { d ->
            val dens = LocalDensity.current
            Box(Modifier.offset { IntOffset((dragPos.x - rootPos.x).roundToInt(), (dragPos.y - rootPos.y).roundToInt()) }
                .size(with(dens) { d.size.width.toDp() }, with(dens) { d.size.height.toDp() }).zIndex(10f)) {
                CardBody(d.item, ram, false, "", lifted = true)
            }
        }
    }

    // ---------- dialogs ----------
    moveTo?.let { (it, from, to) ->
        val cur = it.time ?: (480 to 525)
        val len = cur.second - cur.first
        ClockPickerDialog("${it.level} ${it.group} · new time on ${to.format(fDay)}", cur.first, { moveTo = null }) { st ->
            when (it) {
                is TtItem.Weekly -> s.putChange(TtChange(newId(), from, it.slot.id, to, st, st + len, it.level, it.group, it.school, "", fixed = ram))
                is TtItem.Changed -> { val c = it.ch; s.putChange(TtChange(c.id, c.date, c.slot, to, st, st + len, c.level, c.group, c.school, c.note, fixed = ram)) }
                else -> {}
            }
            moveTo = null
        }
    }
    lessonFor?.let { (it, dd) ->
        val close = { lessonFor = null }
        val title = "${it.level} ${it.group} · ${dd.format(fDay)}" + (it.time?.let { t -> " · ${hm(t.first)}–${hm(t.second)}" } ?: "")
        AlertDialog(onDismissRequest = close, confirmButton = { TextButton(close) { Text("Close") } }, title = { Text(title) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (it) {
                    is TtItem.Weekly -> {
                        val sl = it.slot
                        Text("Main timetable: every ${TtDays[sl.day - 1]}, ${hm(sl.start)}–${hm(sl.end)}" + if (multiSchool) " · ${schoolName(sl.school)}" else "", fontSize = 14.sp)
                        Text("Tip: press and hold the lesson, then drag it to another day.", fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Button({ close(); changeEdit = TtChange(newId(), dd, sl.id, dd, sl.start, sl.end, sl.level, sl.group, sl.school, "") }, Modifier.fillMaxWidth()) {
                            Text("Move it this week only…") }
                        OutlinedButton({ close(); s.putChange(TtChange(newId(), dd, sl.id, null, sl.start, sl.end, sl.level, sl.group, sl.school, "")) }, Modifier.fillMaxWidth()) {
                            Text("No lesson this week") }
                        if (ram) OutlinedButton({ close(); ramTimeFor = sl }, Modifier.fillMaxWidth()) { Text("☾ Set its Ramadan time…") }
                        OutlinedButton({ close(); slotEdit = sl }, Modifier.fillMaxWidth()) { Text("Change it in the main timetable…") }
                    }
                    is TtItem.Changed -> {
                        Text("This week only (${it.from}).", fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Button({ close(); changeEdit = it.ch }, Modifier.fillMaxWidth()) { Text("Change the day or time…") }
                        OutlinedButton({ close(); s.tt.remove("ch|${it.ch.id}"); s.save() }, Modifier.fillMaxWidth()) {
                            Text(if (it.ch.slot.isEmpty()) "Delete this extra lesson" else "Undo (back to the main timetable)") }
                    }
                    is TtItem.Gone -> {
                        Text("This week: ${it.to}.", fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        if (it.ch.newDate != null) Button({ close(); changeEdit = it.ch }, Modifier.fillMaxWidth()) { Text("Change the day or time…") }
                        OutlinedButton({ close(); s.tt.remove("ch|${it.ch.id}"); s.save() }, Modifier.fillMaxWidth()) { Text("Undo (back to the main timetable)") }
                    }
                }
            }
        })
    }
    if (slotEdit != null || newMain > 0 || newExtra != null) {
        SlotDialog(s, slotEdit, if (newMain > 0) newMain else slotEdit?.day ?: 1, newExtra, if (schoolF.isNotEmpty()) schoolF else s.curSchool) { slotEdit = null; newMain = 0; newExtra = null }
    }
    changeEdit?.let { c -> ChangeDialog(s, c, ram) { changeEdit = null } }
    ramTimeFor?.let { sl ->
        val auto = s.lessonTime(sl.start, sl.end, sl.school, sl.day, true, "") ?: (sl.start to sl.end)
        val cur = s.tt["rt|${sl.id}"]?.let { v -> tsplit(v).let { p -> (p[0].toIntOrNull() ?: auto.first) to (p.getOrNull(1)?.toIntOrNull() ?: auto.second) } } ?: auto
        var a by remember(sl.id) { mutableStateOf(cur.first) }
        var b by remember(sl.id) { mutableStateOf(cur.second) }
        AlertDialog(onDismissRequest = { ramTimeFor = null },
            confirmButton = { Button({ s.tt["rt|${sl.id}"] = tjoin(a, maxOf(b, a + 5)); s.save(); ramTimeFor = null }) { Text("Save") } },
            dismissButton = { Row {
                TextButton({ s.tt.remove("rt|${sl.id}"); s.save(); ramTimeFor = null }) { Text("Use the automatic time") }
                TextButton({ ramTimeFor = null }) { Text("Cancel") } } },
            title = { Text("☾ Ramadan time · ${sl.level} ${sl.group}, ${TtDays[sl.day - 1]}") },
            text = { Column {
                Text("Normal time ${hm(sl.start)}–${hm(sl.end)}. Automatic Ramadan time ${hm(auto.first)}–${hm(auto.second)}.", fontSize = 14.sp)
                TimeField("Starts", a) { v -> b += v - a; a = v }
                TimeField("Ends", b) { b = it }
            } })
    }
    if (hoursOpen) HoursDialog(s, if (schoolF.isNotEmpty()) schoolF else s.curSchool) { hoursOpen = false }
    if (ruleOpen) RuleDialog(s) { ruleOpen = false }
    if (calOpen) CalendarDialog(s, today, { calOpen = false }) { dayOpen = it }
    dayOpen?.let { DayDialog(s, it) { dayOpen = null } }
}

@Composable
private fun Legend(c: Color, label: String) {
    Box(Modifier.size(12.dp).background(c, RoundedCornerShape(3.dp)))
    Text(" $label   ", fontSize = 12.sp)
}

@Composable
private fun CardBody(it: TtItem, ram: Boolean, off: Boolean, school: String, lifted: Boolean = false) {
    val gone = it is TtItem.Gone
    val changed = it is TtItem.Changed || lifted
    val lc = ttLevelColor(it.level)
    val fill = when { gone -> Color(0xFFFFF3E0); changed -> TtAmber; ram -> RamPurple; else -> lc }
    val txt = if (gone) Color(0xFF8D6E63) else Color.White
    Column(Modifier.fillMaxWidth().background(fill.copy(alpha = if (off && !gone) 0.45f else 1f), RoundedCornerShape(10.dp))
        .then(if (ram && !gone && !changed) Modifier.border(3.dp, lc, RoundedCornerShape(10.dp)) else Modifier)
        .then(if (lifted) Modifier.border(2.dp, Color.White, RoundedCornerShape(10.dp)) else Modifier)
        .padding(horizontal = 8.dp, vertical = 6.dp)) {
        val t = it.time
        Text(if (t != null) "${hm(t.first)}–${hm(t.second)}" else "⚠ outside the school hours", color = txt, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            textDecoration = if (gone) TextDecoration.LineThrough else null)
        Text("${it.level}  ${it.group}", color = txt, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textDecoration = if (gone) TextDecoration.LineThrough else null)
        if (school.isNotEmpty()) Text(school, color = txt, fontSize = 11.sp, maxLines = 1)
        when (it) {
            is TtItem.Changed -> Text("✎ " + it.from + if (it.ch.note.isNotBlank()) " · ${it.ch.note}" else "", color = txt, fontSize = 11.sp)
            is TtItem.Gone -> Text(it.to, color = txt, fontSize = 11.sp)
            else -> if (off) Text("no school", color = txt, fontSize = 11.sp)
        }
    }
}

@Composable
private fun LessonCard(it: TtItem, ram: Boolean, off: Boolean, school: String, dragging: Boolean = false, onClick: () -> Unit,
                       onDragStart: ((Rect) -> Unit)? = null, onDragBy: (Offset) -> Unit = {}, onDragEnd: () -> Unit = {}) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val startCb by rememberUpdatedState(onDragStart)
    val byCb by rememberUpdatedState(onDragBy)
    val endCb by rememberUpdatedState(onDragEnd)
    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).alpha(if (dragging) 0.3f else 1f)
        .onGloballyPositioned { c -> bounds = c.boundsInRoot() }
        .then(if (onDragStart != null) Modifier.pointerInput(it.key) {
            detectDragGesturesAfterLongPress(onDragStart = { startCb?.invoke(bounds) }, onDragEnd = { endCb() }, onDragCancel = { endCb() }) { ch, amount -> ch.consume(); byCb(amount) }
        } else Modifier)
        .clickable(onClick = onClick)) {
        CardBody(it, ram, off, school)
    }
}

@Composable
private fun SlotDialog(s: Store, edit: TtSlot?, day: Int, extraDate: LocalDate?, defSchool: String, onClose: () -> Unit) {
    var dd by remember { mutableStateOf(edit?.day ?: day.coerceIn(1, 5)) }
    var level by remember { mutableStateOf(edit?.level ?: Levels[0]) }
    var group by remember { mutableStateOf(edit?.group ?: Groups[0]) }
    var school by remember { mutableStateOf(edit?.school ?: defSchool.ifEmpty { s.schools.firstOrNull()?.id ?: "" }) }
    var start by remember { mutableStateOf(edit?.start ?: 480) }
    var end by remember { mutableStateOf(edit?.end ?: 525) }
    var sure by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onClose,
        confirmButton = { Button({
            val e = maxOf(end, start + 5)
            if (extraDate != null) s.putChange(TtChange(newId(), null, "", extraDate, start, e, level, group, school, ""))
            else s.putSlot(TtSlot(edit?.id ?: newId(), school, dd, level, group, start, e))
            onClose()
        }) { Text("Save") } },
        dismissButton = { Row {
            if (edit != null) TextButton({ if (sure) { s.tt.remove("slot|${edit.id}"); s.tt.remove("rt|${edit.id}"); s.save(); onClose() } else sure = true }) {
                Text(if (sure) "Tap again to delete" else "Delete", color = Color(0xFFC62828)) }
            TextButton(onClose) { Text("Cancel") } } },
        title = { Text(when { extraDate != null -> "Extra lesson · ${extraDate.format(fDay)}"; edit != null -> "Main timetable · change the lesson"; else -> "Main timetable · new lesson" }) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (extraDate != null) Text("Only on this date (shown in amber).", fontSize = 13.sp)
            else Chips(TtDays.mapIndexed { i, n -> "${i + 1}" to n }, "$dd") { dd = it.toInt() }
            Chips(Levels.map { it to it }, level) { level = it }
            Chips(Groups.map { it to "Class $it" }, group) { group = it }
            if (s.schools.size > 1) Chips(s.schools.map { it.id to it.name }, school) { school = it }
            TimeField("Starts", start) { v -> end += v - start; start = v }
            TimeField("Ends", end) { end = it }
            Chips(listOf("45" to "45 min", "60" to "1 h", "90" to "1 h 30"), "${end - start}") { end = start + it.toInt() }
        } })
}

@Composable
private fun ChangeDialog(s: Store, c: TtChange, ram: Boolean, onClose: () -> Unit) {
    var date by remember { mutableStateOf(c.newDate ?: c.date ?: LocalDate.now()) }
    var start by remember { mutableStateOf(c.start) }
    var end by remember { mutableStateOf(c.end) }
    var note by remember { mutableStateOf(c.note) }
    AlertDialog(onDismissRequest = onClose,
        confirmButton = { Button({ s.putChange(TtChange(c.id, c.date, c.slot, date, start, maxOf(end, start + 5), c.level, c.group, c.school, note.trim(), fixed = c.fixed || ram)); onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
        title = { Text("${c.level} ${c.group} · this week only") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (c.date != null && c.slot.isNotEmpty()) Text("Normally ${c.date.format(fDay)}. Choose the new day and time; it is shown in amber, and next week is normal again.", fontSize = 14.sp)
            DateStepper("Day", date) { date = it }
            TimeField("Starts", start) { v -> end += v - start; start = v }
            TimeField("Ends", end) { end = it }
            OutlinedTextField(note, { note = it }, label = { Text("Note (optional), e.g. exam, sports day") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        } })
}

@Composable
private fun HoursDialog(s: Store, defSchool: String, onClose: () -> Unit) {
    var school by remember { mutableStateOf(defSchool.ifEmpty { s.schools.firstOrNull()?.id ?: "" }) }
    var h by remember(school) { mutableStateOf(s.hoursOf(school)) }
    val r = s.rule()
    @Composable
    fun PeriodList(title: String, list: List<Period>, onList: (List<Period>) -> Unit) {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        list.forEachIndexed { i, p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeField("From", p.start, 48.dp) { v -> onList(list.toMutableList().also { it[i] = Period(v, maxOf(p.end, v + 5)) }) }
                Spacer(Modifier.width(10.dp))
                TimeField("to", p.end, 24.dp) { v -> onList(list.toMutableList().also { it[i] = Period(p.start, maxOf(v, p.start + 5)) }) }
                TextButton({ onList(list.filterIndexed { j, _ -> j != i }) }) { Text("✕") }
            }
        }
        TextButton({ val last = list.maxOfOrNull { it.end } ?: 480; onList(list + Period(last, last + 60)) }) { Text("+ Add a period") }
    }
    AlertDialog(onDismissRequest = onClose,
        confirmButton = { Button({ s.putHours(school, SchoolHours(h.system, h.week.sortedBy { it.start }, h.tue.sortedBy { it.start })); onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
        title = { Text("🕗 School hours") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (s.schools.size > 1) Chips(s.schools.map { it.id to it.name }, school) { school = it }
            Chips(listOf("single" to "Single shift (8:00–15:00)", "double" to "Double shift (8:00–17:00)"), h.system) { h = presetHours(it) }
            Text("Choosing one fills in the usual times; tap any time to change it.", fontSize = 12.sp)
            PeriodList("Sunday, Monday, Wednesday, Thursday", h.week) { h = SchoolHours(h.system, it, h.tue) }
            PeriodList("Tuesday", h.tue) { h = SchoolHours(h.system, h.week, it) }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().background(RamPurple.copy(alpha = 0.12f), RoundedCornerShape(12.dp)).padding(10.dp)) {
                Text("☾ In Ramadan (worked out by the Ministry rule)", fontWeight = FontWeight.Bold)
                Text("Usual days: " + ramadanPeriods(h, false, r).joinToString("  ·  ") { "${hm(it.start)}–${hm(it.end)}" }, fontSize = 14.sp)
                if (h.tue.isNotEmpty()) Text("Tuesday: " + ramadanPeriods(h, true, r).joinToString("  ·  ") { "${hm(it.start)}–${hm(it.end)}" }, fontSize = 14.sp)
            }
        } })
}

@Composable
private fun RuleDialog(s: Store, onClose: () -> Unit) {
    var r by remember { mutableStateOf(s.rule()) }
    AlertDialog(onDismissRequest = onClose,
        confirmButton = { Button({ s.putRule(r); onClose() }) { Text("Save") } },
        dismissButton = { Row { TextButton({ r = RamadanRule() }) { Text("Ministry rule (2026)") }; TextButton(onClose) { Text("Cancel") } } },
        title = { Text("☾ Ramadan rules") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("From the Ministry's Ramadan note (16 Feb 2026). If next year's note is different, change the numbers here.", fontSize = 13.sp)
            TimeField("School starts", r.start, 120.dp) { r = r.copy(start = it) }
            Text("Single shift", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            NumStepper("Morning shorter by", r.amCut, "min") { r = r.copy(amCut = it) }
            NumStepper("Break", r.brk, "min") { r = r.copy(brk = it) }
            NumStepper("Afternoon shorter by", r.pmCut, "min") { r = r.copy(pmCut = it) }
            NumStepper("Tuesday lasts", r.tueLen, "min") { r = r.copy(tueLen = it) }
            Text("Double shift", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            NumStepper("Morning period", r.dblAm, "min") { r = r.copy(dblAm = it) }
            NumStepper("Afternoon period", r.dblPm, "min") { r = r.copy(dblPm = it) }
        } })
}

@Composable
private fun CalendarDialog(s: Store, today: LocalDate, onClose: () -> Unit, onDay: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(today.withDayOfMonth(1)) }
    val first = month; val last = month.plusMonths(1).minusDays(1)
    val marks = s.dayMarks(first, last)
    val hidden = s.tt.entries.filter { it.key.startsWith("evx|") && it.value.isEmpty() }.map { it.key }
    AlertDialog(onDismissRequest = onClose, confirmButton = { TextButton(onClose) { Text("Close") } },
        title = { Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ month = month.minusMonths(1) }) { Text("‹", fontSize = 22.sp) }
            Text(month.format(fMonth), Modifier.weight(1f), textAlign = TextAlign.Center)
            TextButton({ month = month.plusMonths(1) }) { Text("›", fontSize = 22.sp) } } },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Row { listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold) } }
            val lead = month.dayOfWeek.value % 7
            val cells = List(lead) { null } + (1..last.dayOfMonth).map { month.withDayOfMonth(it) }
            cells.chunked(7).forEach { row ->
                Row {
                    (0 until 7).forEach { i ->
                        val dd = row.getOrNull(i)
                        val m = dd?.let { x -> marks.filter { x in it } } ?: emptyList()
                        val c = when {
                            m.any { it.kind == "off" } -> GreenOff
                            m.any { it.kind == "exam" } -> ExamBlue
                            m.any { it.kind == "event" } -> GreenEvent
                            m.any { it.kind == "ramadan" } -> RamPurple
                            else -> null
                        }
                        Box(Modifier.weight(1f).height(40.dp).padding(2.dp)
                            .background(c ?: if (i >= 5) Color.Gray.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(8.dp))
                            .then(if (dd == today) Modifier.border(2.dp, TtAmber, RoundedCornerShape(8.dp)) else Modifier)
                            .then(if (dd != null) Modifier.clickable { onDay(dd) } else Modifier), contentAlignment = Alignment.Center) {
                            if (dd != null) Text("${dd.dayOfMonth}" + if (m.any { it.expected && it.from == dd }) "?" else "", color = if (c != null) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            marks.filter { it.kind != "ramadan" || !it.from.isBefore(first) }.forEach { m ->
                Text("• ${m.from.format(fDay)}" + (if (m.to != m.from) " – ${m.to.format(fDay)}" else "") + ": ${m.title}" + (if (m.expected) " (expected)" else "") +
                    (if (m.kind == "off") " · no school" else ""), fontSize = 13.sp, modifier = Modifier.clickable { onDay(m.from) }.padding(vertical = 2.dp))
            }
            Text("? = expected date (it depends on the moon). Tap a day to move, confirm, hide or add a day.", fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            if (hidden.isNotEmpty()) TextButton({ hidden.forEach { s.tt.remove(it) }; s.save() }) { Text("Show the ${hidden.size} hidden day(s) again") }
        } })
}

@Composable
private fun DayDialog(s: Store, dd: LocalDate, onClose: () -> Unit) {
    val marks = s.dayMarks(dd, dd).filter { dd in it }
    var adding by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("off") }
    var n by remember { mutableStateOf(1) }
    AlertDialog(onDismissRequest = onClose,
        confirmButton = {
            if (adding) Button({ if (title.isNotBlank()) { s.tt["ev|" + newId()] = tjoin(dd, dd.plusDays((n - 1).toLong()), title.trim(), kind); s.save(); onClose() } }) { Text("Save") }
            else TextButton(onClose) { Text("Close") } },
        dismissButton = { if (adding) TextButton({ adding = false }) { Text("Back") } },
        title = { Text(dd.format(fLong)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (!adding) {
                if (marks.isEmpty()) Text("Nothing special on this day.", fontSize = 14.sp)
                marks.forEach { m ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(8.dp)) {
                        Text(m.title + if (m.expected) " (expected)" else if (m.changed) " (changed by you)" else "", fontWeight = FontWeight.Bold)
                        Text(m.from.format(fDay) + (if (m.to != m.from) " – ${m.to.format(fDay)}" else "") + " · " +
                            when (m.kind) { "off" -> "no school"; "exam" -> "exams"; "ramadan" -> "Ramadan (ends the day before Eid El Fitr)"; else -> "event" }, fontSize = 13.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            if (m.own) TextButton({ s.tt.remove("ev|${m.id}"); s.save() }) { Text("Delete", color = Color(0xFFC62828)) }
                            else {
                                TextButton({ s.moveMark(m, -1) }) { Text("1 day earlier") }
                                TextButton({ s.moveMark(m, 1) }) { Text("1 day later") }
                                if (m.expected) TextButton({ s.confirmMark(m) }) { Text("Confirm ✓") }
                                if (m.changed) TextButton({ s.tt.remove("evx|${m.id}"); s.save() }) { Text("Back to the app's date") }
                                if (m.kind != "ramadan") TextButton({ s.tt["evx|${m.id}"] = ""; s.save() }) { Text("Hide", color = Color(0xFFC62828)) }
                            }
                        }
                    }
                }
                Button({ adding = true }, Modifier.padding(top = 8.dp)) { Text("+ Add a day here") }
            } else {
                OutlinedTextField(title, { title = it }, label = { Text("What is it? (e.g. Elections, School trip)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Chips(listOf("off" to "No school (green)", "event" to "Event, school is open", "exam" to "Exams"), kind) { kind = it }
                NumStepper("How many days", n, if (n == 1) "day" else "days", 1) { n = it.coerceAtLeast(1) }
            }
        } })
}
