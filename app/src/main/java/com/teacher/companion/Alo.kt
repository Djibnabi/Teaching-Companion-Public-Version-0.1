package com.teacher.companion

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * A.L.O exam assessment (5PS only, asked for by the teacher on 5 Dec 2026).
 * Same criteria as the 5PS evaluation grid, but a separate test: letters A/B/C/D only, no score,
 * and it feeds nothing (not the grid, not the exam mark, not any notebook mark).
 * Stored in the notebook map as field "alo-<skill>-<criterion>" so it syncs like every other value.
 */
fun aloField(si: Int, ci: Int) = "alo-$si-$ci"
fun Store.alo(lid: String, term: Int, si: Int, ci: Int): String? = nget(lid, term, aloField(si, ci)).ifEmpty { null }
fun Store.cycleAlo(lid: String, term: Int, si: Int, ci: Int) {
    val next = when (alo(lid, term, si, ci)) { null -> "A"; "A" -> "B"; "B" -> "C"; "C" -> "D"; else -> "" }
    nset(lid, term, aloField(si, ci), next)
}

/** The A.L.O screen: pick a skill, then tap a box to cycle A → B → C → D → empty. */
@Composable
fun AloView(s: Store, list: List<Learner>, term: Int) {
    var si by remember { mutableStateOf(0) }
    val skills = Skills5
    val sk = skills[si.coerceIn(0, skills.lastIndex)]
    val small = sk.criteria.size >= 7
    if (list.isEmpty()) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in this class yet.") }; return }
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            skills.forEachIndexed { i, x -> FilterChip(si == i, { si = i }, { Text(x.name) }, modifier = Modifier.padding(end = 6.dp)) }
            Spacer(Modifier.width(10.dp))
            Text("A.L.O exam · letters only, no score · does not change the grid or any mark", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text("N°", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
            Text("Learner’s Full Name", Modifier.width(240.dp), fontWeight = FontWeight.Bold)
            sk.criteria.forEach {
                Text(it, Modifier.weight(1f).padding(horizontal = 3.dp), fontSize = if (small) 9.sp else 11.sp, lineHeight = if (small) 11.sp else 13.sp,
                    maxLines = if (small) 8 else 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        // class summary: how many A / B / C / D in each criterion
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Class", Modifier.width(280.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            sk.criteria.indices.forEach { c ->
                val counts = list.mapNotNull { s.alo(it.id, term, si, c) }.groupingBy { it }.eachCount()
                Text(listOf("A", "B", "C", "D").filter { (counts[it] ?: 0) > 0 }.joinToString(" ") { "$it${counts[it]}" }.ifEmpty { "–" },
                    Modifier.weight(1f).padding(horizontal = 3.dp), fontSize = 11.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        LazyColumn {
            itemsIndexed(list, key = { _, l -> l.id }) { _, l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(40.dp))
                    Text(l.name, Modifier.width(240.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    sk.criteria.indices.forEach { c ->
                        val m = s.alo(l.id, term, si, c)
                        Button(onClick = { s.cycleAlo(l.id, term, si, c) }, modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (m == null) MaterialTheme.colorScheme.surfaceVariant else letterColor(m),
                                contentColor = if (m == null) MaterialTheme.colorScheme.onSurfaceVariant else Color.White)) {
                            Text(m ?: "–", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
