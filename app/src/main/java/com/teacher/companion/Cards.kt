@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// card views: 0 = all three terms layered, 1..3 = a single term, 4 = end of year (combined)
private val ViewNames = listOf("All terms", "Term 1", "Term 2", "Term 3", "End of year")

@Composable
fun LearnerDetail(s: Store, l: Learner, term: Int, onTerm: (Int) -> Unit, level: String, group: String, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(0) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ViewNames.forEachIndexed { i, name ->
                    FilterChip(
                        selected = view == i,
                        onClick = { view = i; if (i in 1..3) onTerm(i) },
                        label = { Text(name) },
                        leadingIcon = {
                            if (i in 1..3) Box(Modifier.size(12.dp).clip(CircleShape).background(TermColors[i - 1]))
                            else if (i == 4) Box(Modifier.size(12.dp).clip(CircleShape).background(Gold))
                        },
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }
        item { PlayerCard(s, l, view) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                Text("Gender:  ")
                FilterChip(l.gender == "F", { s.setGender(l.id, if (l.gender == "F") "" else "F") }, { Text("Girl") },
                    leadingIcon = { GenderIcon(true, true, 20.dp) }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(l.gender == "M", { s.setGender(l.id, if (l.gender == "M") "" else "M") }, { Text("Boy") },
                    leadingIcon = { GenderIcon(false, true, 20.dp) })
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                Text("Stars (${TermNames[term - 1].trimEnd('.')}):  ")
                StarRating(s.stars(l.id, term), 28.dp) { s.setStars(l.id, term, it) }
            }
        }
        if (view == 4) item { YearSummary(s, l) }
        if (view == 4) item {
            Button(onClick = {
                val msg = try { "Saved: " + exportYearCards(ctx, s, level, group, l) } catch (e: Exception) { "Export failed: " + e.message }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }, modifier = Modifier.padding(vertical = 6.dp)) { Text("Export end-of-year card (PDF)") }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Marks entry — ", fontWeight = FontWeight.Bold)
                (1..3).forEach { t ->
                    FilterChip(term == t, { onTerm(t) }, { Text(TermNames[t - 1].trimEnd('.')) },
                        leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(TermColors[t - 1])) },
                        modifier = Modifier.padding(end = 6.dp))
                }
            }
        }
        s.skillsOf(l.id).indices.forEach { si -> item(key = "skill$si-$term") { SkillCard(s, l, term, si) } }
        item {
            Row {
                TextButton(onClick = { renaming = true }) { Text("Rename learner") }
                TextButton(onClick = { confirm = true }) { Text("Delete learner", color = Color(0xFFC62828)) }
            }
        }
    }
    if (renaming) RenameDialog(l.name, { s.renameLearner(l.id, it); renaming = false }, { renaming = false })
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Delete ${l.name}?") },
        text = { Text("The learner goes to the Trash (menu → Trash). You can restore them with all their marks.") },
        confirmButton = { TextButton(onClick = { s.deleteLearner(l.id); confirm = false; onDeleted() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}

@Composable
fun RenameDialog(current: String, onDone: (String) -> Unit, onClose: () -> Unit) {
    var n by remember(current) { mutableStateOf(current) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Rename learner") },
        text = { OutlinedTextField(n, { n = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { if (n.isNotBlank()) onDone(n) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

@Composable
fun SkillCard(s: Store, l: Learner, term: Int, si: Int) {
    val sk = s.skillsOf(l.id)[si]
    val storedNote = s.notes[s.nkey(l.id, term, si)] ?: ""
    var note by remember(l.id, term, si) { mutableStateOf(storedNote) }
    LaunchedEffect(storedNote) { if (storedNote != note) note = storedNote }   // follows sync / undo
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(TermColors[term - 1]))
                Text("  0${si + 1}: ${sk.name}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            sk.criteria.forEachIndexed { ci, c ->
                val cur = s.marks[s.key(l.id, term, si, ci)]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c, Modifier.weight(1f))
                    Keys.forEach { (letter, _) ->
                        FilterChip(cur == letter, { s.setMark(l.id, term, si, ci, if (cur == letter) null else letter) }, { Text(letter) },
                            modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
            OutlinedTextField(note, { note = it; s.setNote(l.id, term, si, it) }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

// ---------- The layered player card ----------
@Composable
fun PlayerCard(s: Store, l: Learner, view: Int) {
    val ovr: Int? = when (view) { 0, 4 -> s.yearOverall(l.id); else -> s.overall(l.id, view) }
    val tag = when (view) { 0 -> "YEAR"; 4 -> "YEAR"; else -> "T$view" }
    val shown = if (view in 1..3) listOf(view) else listOf(1, 2, 3)   // Term 1 first, Term 3 on top

    // radar layers: Term 1 is drawn first, Term 2 over it, Term 3 over both
    val layers = ArrayList<RadarLayer>()
    shown.forEach { t ->
        layers.add(RadarLayer(s.skillsOf(l.id).indices.map { (s.skillRating(l.id, t, it) ?: 0) / 100f }, TermColors[t - 1], if (view == 4) 0.04f else 0.25f, if (view == 4) 3f else 5f))
    }
    if (view == 4) layers.add(RadarLayer(s.skillsOf(l.id).indices.map { (s.yearSkill(l.id, it) ?: 0) / 100f }, Gold, 0.3f, 6f))
    val labels = s.skillsOf(l.id).map { it.name.substringBefore(' ').take(10) + " " + it.name.substringAfter(' ').take(6) }

    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        val wide = maxWidth >= 640.dp
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2A41))) {
            if (wide) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    CardHeader(s, l, ovr, tag, view)
                    CardBars(s, l, view, Modifier.weight(1f).padding(horizontal = 16.dp))
                    Radar(layers, labels, Modifier.size(280.dp))
                }
            } else {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CardHeader(s, l, ovr, tag, view)
                    CardBars(s, l, view, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    Radar(layers, labels, Modifier.size(260.dp))
                }
            }
        }
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
private fun CardHeader(s: Store, l: Learner, ovr: Int?, tag: String, view: Int) {
    Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(ovr?.toString() ?: "--", fontSize = 64.sp, fontWeight = FontWeight.Bold, color = if (view in 1..3) TermColors[view - 1] else Gold)
        Text("OVR · $tag", color = Gold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (l.gender == "M" || l.gender == "F") { GenderIcon(l.gender == "F", true, 22.dp); Spacer(Modifier.width(4.dp)) }
            Text(l.name, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Text("${l.level} - ${l.group}", color = Color.LightGray)
    }
}

@Composable
private fun BarRow(r: Int?, col: Color, label: String) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp))
        LinearProgressIndicator(progress = { (r ?: 0) / 100f }, modifier = Modifier.weight(1f).height(7.dp), color = col, trackColor = Color(0x33FFFFFF))
        Text(r?.toString() ?: "--", color = col, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}

@Composable
private fun CardBars(s: Store, l: Learner, view: Int, modifier: Modifier) {
    Column(modifier) {
        s.skillsOf(l.id).forEachIndexed { si, sk ->
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(sk.name, color = Color.White, fontSize = 13.sp)
                when (view) {
                    0 -> (1..3).forEach { t -> BarRow(s.skillRating(l.id, t, si), TermColors[t - 1], "T$t") }
                    4 -> BarRow(s.yearSkill(l.id, si), Gold, "Year")
                    else -> BarRow(s.skillRating(l.id, view, si), TermColors[view - 1], "T$view")
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val legend = if (view in 1..3) listOf(view) else listOf(1, 2, 3)
            legend.forEach { t ->
                Box(Modifier.size(10.dp).clip(CircleShape).background(TermColors[t - 1]))
                Text(" " + TermNames[t - 1].trimEnd('.') + "    ", color = Color.LightGray, fontSize = 11.sp)
            }
            if (view == 4) { Box(Modifier.size(10.dp).clip(CircleShape).background(Gold)); Text(" Year", color = Color.LightGray, fontSize = 11.sp) }
        }
    }
}

class RadarLayer(val values: List<Float>, val color: Color, val fill: Float, val stroke: Float)

@Composable
fun Radar(layers: List<RadarLayer>, labels: List<String>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2 * 0.68f
        val n = labels.size
        fun pt(i: Int, f: Float): Offset {
            val a = 2 * PI * i / n - PI / 2
            return Offset(c.x + r * f * cos(a).toFloat(), c.y + r * f * sin(a).toFloat())
        }
        for (ring in 1..4) {
            val p = Path()
            for (i in 0 until n) { val q = pt(i, ring / 4f); if (i == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
            p.close()
            drawPath(p, Color.Gray, style = Stroke(1.5f))
        }
        layers.forEach { layer ->   // first layer at the bottom, last layer on top
            val poly = Path()
            for (i in 0 until n) { val q = pt(i, layer.values[i]); if (i == 0) poly.moveTo(q.x, q.y) else poly.lineTo(q.x, q.y) }
            poly.close()
            drawPath(poly, layer.color.copy(alpha = layer.fill))
            drawPath(poly, layer.color, style = Stroke(layer.stroke))
        }
        val paint = Paint().apply { color = android.graphics.Color.WHITE; textSize = 26f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
        for (i in 0 until n) { val q = pt(i, 1.25f); drawContext.canvas.nativeCanvas.drawText(labels[i], q.x, q.y, paint) }
    }
}

// ---------- End-of-year summary (all three terms combined) ----------
@Composable
private fun TRow(label: String, vals: List<String>, bold: Boolean = false, colors: List<Color?> = emptyList()) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.6f), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
        vals.forEachIndexed { i, v ->
            Text(v, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = colors.getOrNull(i) ?: Color.Unspecified)
        }
    }
}

@Composable
fun YearSummary(s: Store, l: Learner) {
    val heads = listOf("Term 1", "Term 2", "Term 3", "Year")
    val headColors = listOf<Color?>(TermColors[0], TermColors[1], TermColors[2], null)
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text("End-of-year card — ${s.year}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("${l.name} · ${l.level} - Group ${l.group}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("Assessment grid (out of 100)", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
            TRow("", heads, true, headColors)
            s.skillsOf(l.id).indices.forEach { si ->
                TRow(s.skillsOf(l.id)[si].name, (1..3).map { s.skillRating(l.id, it, si)?.toString() ?: "–" } + (s.yearSkill(l.id, si)?.toString() ?: "–"))
            }
            TRow("Overall", (1..3).map { s.overall(l.id, it)?.toString() ?: "–" } + (s.yearOverall(l.id)?.toString() ?: "–"), true)

            Text("Marks notebook (out of 10)", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
            TRow("", heads, true, headColors)
            listOf("0" to "Oral", "1" to "Reading", "2" to "Writing", "3" to "Exam").forEach { (f, name) ->
                TRow(name,
                    (1..3).map { t -> (if (f == "3") s.mark(l.id, t, f) else s.adjusted(l.id, t, f))?.let { fmtMark(it) } ?: "–" } +
                        (s.yearComponent(l.id, f)?.let { "%.2f".format(it) } ?: "–"))
            }
            TRow("Result", (1..3).map { s.result(l.id, it)?.let { r -> "%.2f".format(r) } ?: "–" } + (s.yearResult(l.id)?.let { "%.2f".format(it) } ?: "–"), true)

            Text("Progress across the terms (Result /10)", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
            ProgressLine(s, l)

            Text("Remarks", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold)
            (1..3).forEach { t ->
                val code = s.remark(l.id, t)
                Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(TermColors[t - 1]))
                    Text("  " + (if (code.isEmpty()) "–" else remarkText(code, l.gender)), fontSize = 13.sp)
                }
            }
        }
    }
}


/** Three dots joined by a line: the learner's Result in each term. */
@Composable
fun ProgressLine(s: Store, l: Learner) {
    val vals = (1..3).map { s.result(l.id, it) }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val w = size.width; val h = size.height
            listOf(0.0, 5.0, 10.0).forEach { v -> val y = h - (v / 10.0).toFloat() * h; drawLine(grid, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), 1f) }
            val pts = vals.mapIndexedNotNull { i, v -> v?.let { androidx.compose.ui.geometry.Offset(w * (0.17f + 0.33f * i), h - (it / 10.0).toFloat().coerceIn(0f, 1f) * h) } }
            for (k in 1 until pts.size) drawLine(line, pts[k - 1], pts[k], 6f)
            pts.forEach { drawCircle(line, 11f, it) }
        }
        Row(Modifier.fillMaxWidth()) {
            vals.forEachIndexed { i, v ->
                Text("T${i + 1}: " + (v?.let { "%.1f".format(it) } ?: "–"), Modifier.weight(1f), fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
