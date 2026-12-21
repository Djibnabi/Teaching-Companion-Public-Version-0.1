package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Class insights on the PC: the shared view (exam + final result side by side); the year table is folded at the end. */
@Composable
fun PcInsights(s: Store, list: List<Learner>, level: String, group: String, term: Int) {
    InsightsView(s, list, level, group, term, extra = { Box(Modifier.fillMaxWidth()) { YearTable(s, list, term) } })
}

private enum class SortBy { Number, Name, Year, Trend }

@Composable
private fun YearTable(s: Store, list: List<Learner>, term: Int) {
    var sort by remember { mutableStateOf(SortBy.Number) }
    // rows painted green (5 or more) / red (under 5) by this term's exam mark or final result
    var byFinal by remember { mutableStateOf(false) }
    fun paintValue(l: Learner): Double? = if (byFinal) s.result(l.id, term) else s.mark(l.id, term, "3")
    fun r(l: Learner, t: Int) = s.result(l.id, t)
    /** Change from the first to the last term that has a result. */
    fun trend(l: Learner): Double? {
        val v = (1..3).mapNotNull { r(l, it) }
        return if (v.size < 2) null else v.last() - v.first()
    }
    val rows = when (sort) {
        SortBy.Number -> list
        SortBy.Name -> list.sortedBy { s.norm(it.name) }
        SortBy.Year -> list.sortedByDescending { s.yearResult(it.id) ?: -1.0 }
        SortBy.Trend -> list.sortedBy { trend(it) ?: 99.0 }      // biggest drops first
    }
    fun cell(d: Double?) = d?.let { fmtMark(Math.round(it * 100) / 100.0) } ?: "–"
    fun col(d: Double?) = when { d == null -> Color.Unspecified; d < 5.0 -> Color(0xFFC62828); d >= 8.0 -> Color(0xFF2E7D32); else -> Color.Unspecified }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp)).padding(16.dp)) {
        Text("Results over the year", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Click a column title to sort. Trend = last term minus first term (red = going down).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Colour the rows by Term $term:  ", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            listOf(false to "Exam", true to "Final result").forEach { (f, t) ->
                val on = byFinal == f
                Text(t, Modifier.padding(end = 8.dp).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { byFinal = f }.padding(horizontal = 12.dp, vertical = 5.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(12.dp).background(Color(0xFF2E9E3A), RoundedCornerShape(3.dp))); Text(" 5 or more   ", fontSize = 12.sp)
            Box(Modifier.size(12.dp).background(Color(0xFFD84343), RoundedCornerShape(3.dp))); Text(" under 5", fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun H(t: String, w: Modifier, by: SortBy?) =
                Text(t + if (by != null && sort == by) " ▾" else "", w.then(if (by != null) Modifier.clickable { sort = by } else Modifier),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center, color = if (by != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
            H("N°", Modifier.width(36.dp), SortBy.Number)
            H("Learner", Modifier.weight(1f), SortBy.Name)
            H("Exam T$term", Modifier.width(76.dp), null)
            H("Term 1", Modifier.width(64.dp), null); H("Term 2", Modifier.width(64.dp), null); H("Term 3", Modifier.width(64.dp), null)
            H("Year", Modifier.width(64.dp), SortBy.Year)
            H("Trend", Modifier.width(72.dp), SortBy.Trend)
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Column {
            rows.forEach { l ->
                val tr = trend(l)
                val pv = paintValue(l)
                val paint = when { pv == null -> Color.Transparent; pv >= 5.0 -> Color(0xFF2E9E3A).copy(alpha = 0.22f); else -> Color(0xFFD84343).copy(alpha = 0.25f) }
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp).background(paint, RoundedCornerShape(8.dp)).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Text(l.name, Modifier.weight(1f), maxLines = 1, fontWeight = if (pv != null) FontWeight.SemiBold else FontWeight.Normal)
                    val ex = s.mark(l.id, term, "3")
                    Text(cell(ex), Modifier.width(76.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = when { ex == null -> Color.Unspecified; ex < 5.0 -> Color(0xFFC62828); else -> Color(0xFF2E7D32) })
                    (1..3).forEach { t -> val v = r(l, t); Text(cell(v), Modifier.width(64.dp), textAlign = TextAlign.Center, color = col(v)) }
                    val y = s.yearResult(l.id)
                    Text(cell(y), Modifier.width(64.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = col(y))
                    Text(tr?.let { (if (it > 0) "▲ +" else if (it < 0) "▼ " else "= ") + fmtMark(Math.round(it * 10) / 10.0) } ?: "–", Modifier.width(72.dp), textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold, color = when { tr == null -> Color.Unspecified; tr < -0.4 -> Color(0xFFC62828); tr > 0.4 -> Color(0xFF2E7D32); else -> MaterialTheme.colorScheme.onSurfaceVariant })
                }
            }
        }
    }
}
