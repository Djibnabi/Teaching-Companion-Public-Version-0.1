@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** PC view of the games learners played on the tablet (they arrive through the shared-folder sync). */
@Composable
fun PcGameResultsDialog(s: Store, onClose: () -> Unit) {
    var term by remember { mutableStateOf(1) }
    var tab by remember { mutableStateOf(0) }     // 0 = marks suggestions, 1 = every game played
    var rev by remember { mutableStateOf(0) }
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }
    val who = remember(term, rev, s.results.size) {
        s.learners.filter { s.schoolOf(it) == s.curSchool && (s.gameScore(it.id, term, "rc") != null || s.gameScore(it.id, term, "wp") != null) }
            .sortedWith(compareBy({ it.level }, { it.group }, { it.name }))
    }
    fun filled(lid: String, si: Int) = (s.skillsOf(lid).getOrNull(si)?.criteria?.indices ?: IntRange.EMPTY).count { s.marks[s.key(lid, term, si, it)] != null }
    fun line(l: Learner, feeds: String, si: Int, label: String): String? {
        val p = s.gameScore(l.id, term, feeds) ?: return null
        val f = filled(l.id, si)
        return "$label $p% → ${s.letterFor(p)}" + (s.critDetail(l.id, term, si).let { d -> if (d.isNotEmpty() && d.contains("   ")) "\n   by criterion: $d" else "" }) + if (f > 0) " (grid has $f typed, kept)" else ""
    }
    AlertDialog(onDismissRequest = onClose, modifier = Modifier.widthIn(min = 640.dp), title = { Text("Learner games (${s.resultsHere().size} played) · ${s.school}") },
        text = {
            Column {
                Row {
                    FilterChip(tab == 0, { tab = 0 }, { Text("Marks from games") }, modifier = Modifier.padding(end = 6.dp))
                    FilterChip(tab == 1, { tab = 1 }, { Text("All games played") })
                }
                if (tab == 0) {
                    TermChips(term) { term = it }
                    Text("Suggestions only (Reading Comprehension and Written Production). A from $GradeA%, B from $GradeB%, C from $GradeC%, otherwise D. " +
                        "“Fill empty boxes” never changes a mark you typed.", fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                    if (who.isEmpty()) Text("No game results for this term yet.")
                    else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(who) { l ->
                            ListItem(headlineContent = { Text("${l.name}  (${l.level} ${l.group})") },
                                supportingContent = { Text(listOfNotNull(line(l, "rc", s.feedSkill(l.id, "rc"), "Reading Comp."), line(l, "wp", s.feedSkill(l.id, "wp"), "Writing")).joinToString("\n")) })
                        }
                    }
                } else {
                    val here = s.resultsHere()
                    if (here.isEmpty()) Text("No games played yet at this school.")
                    else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(here.sortedByDescending { it.time }) { r ->
                            ListItem(headlineContent = { Text("${r.learnerName}  ·  ${r.correct} / ${r.total}") },
                                supportingContent = { Text("${r.lesson} · ${r.game} · ${r.mode} · ${r.level} ${r.group}" + (if (r.term > 0) " · T${r.term}" else "") + " · " + fmt.format(Date(r.time))) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (tab == 0) TextButton(enabled = who.isNotEmpty(), onClick = {
                var n = 0
                who.forEach { l ->
                    s.feedSkill(l.id, "rc").let { if (it >= 0) n += s.applyGameSkill(l.id, term, it) }
                    s.feedSkill(l.id, "wp").let { if (it >= 0) n += s.applyGameSkill(l.id, term, it) }
                }
                rev++
                ToastBus.post(if (n == 0) "Nothing to fill: those boxes already have marks." else "$n empty box(es) filled in the grid. Re-open the learner to see them.")
            }) { Text("Fill empty boxes") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Close") } })
}
