@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PC assessment grid with the keyboard:
 *   A B C D  set the mark and jump to the next box      Backspace / Delete  clear the box
 *   Tab / Shift+Tab  next / previous box                 Left Right Up Down  move around (Up / Down = other learner)
 * The learner you are on is shown as a green line.
 */
@Composable
fun PcGridView(s: Store, list: List<Learner>, si: Int, term: Int, level: String, group: String,
               row: Int, col: Int, onSel: (Int, Int) -> Unit, focus: FocusRequester, down: Boolean = false) {
    val sk = skillsFor(level)[si.coerceIn(0, skillsFor(level).lastIndex)]
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet. Use Import list or + Learners.") }
        return
    }
    val nC = sk.criteria.size
    val r = row.coerceIn(0, list.lastIndex)
    val c = col.coerceIn(0, nC - 1)
    val listState = rememberLazyListState()
    LaunchedEffect(r, list.size) {
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == r }) listState.scrollToItem((r - 3).coerceAtLeast(0))
    }
    fun next() { if (c + 1 < nC) onSel(r, c + 1) else if (r + 1 < list.size) onSel(r + 1, 0) }
    fun prev() { if (c > 0) onSel(r, c - 1) else if (r > 0) onSel(r - 1, nC - 1) }
    val keys = mapOf(Key.A to "A", Key.B to "B", Key.C to "C", Key.D to "D")

    Column(Modifier.fillMaxSize().padding(8.dp).focusRequester(focus).focusable().onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isAltPressed) return@onPreviewKeyEvent false
        val letter = keys[e.key]
        when {
            letter != null -> { s.setMark(list[r].id, term, si, c, letter); if (down) onSel((r + 1).coerceAtMost(list.lastIndex), c) else next(); true }
            e.key == Key.Backspace || e.key == Key.Delete -> { s.setMark(list[r].id, term, si, c, null); true }
            e.key == Key.DirectionDown || e.key == Key.Enter -> { onSel((r + 1).coerceAtMost(list.lastIndex), c); true }
            e.key == Key.DirectionUp -> { onSel((r - 1).coerceAtLeast(0), c); true }
            e.key == Key.DirectionRight -> { onSel(r, (c + 1).coerceAtMost(nC - 1)); true }
            e.key == Key.DirectionLeft -> { onSel(r, (c - 1).coerceAtLeast(0)); true }
            e.key == Key.Tab -> { if (e.isShiftPressed) prev() else next(); true }
            else -> false
        }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("N°", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
            Text("Learner’s Full Name", Modifier.width(240.dp), fontWeight = FontWeight.Bold)
            Text("Stars", Modifier.width(116.dp), fontWeight = FontWeight.Bold)
            sk.criteria.forEach {
                Text(it, Modifier.weight(1f).padding(horizontal = 3.dp), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 4,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        LazyColumn(state = listState) {
            itemsIndexed(list, key = { _, l -> l.id }) { i, l ->
                val here = i == r
                Row(Modifier.fillMaxWidth().background(if (here) Color(0x404CAF50) else Color.Transparent).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(s.numberOf(l)), Modifier.width(40.dp), fontWeight = if (here) FontWeight.Bold else null)
                    val away = s.absentToday(l)
                    Text(l.name + if (away) "  (absent)" else "", Modifier.width(240.dp).tapOrHold(null) { s.plusOne(l, term) }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (here) FontWeight.Bold else null,
                        color = if (away) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else Color.Unspecified)
                    Box(Modifier.width(116.dp)) { StarRating(s.stars(l.id, term), 21.dp) { s.setStars(l.id, term, it) } }
                    sk.criteria.indices.forEach { ci ->
                        val m = s.marks[s.key(l.id, term, si, ci)]
                        val cell = here && ci == c
                        Button(onClick = { onSel(i, ci); s.cycle(l.id, term, si, ci); try { focus.requestFocus() } catch (e: Exception) { } },
                            modifier = Modifier.weight(1f).padding(horizontal = 3.dp).then(if (cell) Modifier.border(3.dp, Color(0xFF2E7D32), androidx.compose.foundation.shape.RoundedCornerShape(20.dp)) else Modifier),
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
