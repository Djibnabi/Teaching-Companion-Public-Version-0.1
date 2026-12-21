package com.teacher.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

private const val SeatRowsDefault = 5
private const val SeatRowsMax = 15
private const val SeatCols = 6        // desks in a new row
private const val SeatColsMax = 8
val NotSetColor = Color(0xFF78909C)
fun genderColor(l: Learner) = when (l.gender) { "F" -> GirlColor; "M" -> BoyColor; else -> NotSetColor }

/** A name being dragged: who, from which desk ("" = from a side list), and where the finger is (root coordinates). */
private class SeatDrag(val id: String, val fromDesk: String)

/** A name that can be picked up with press-and-hold and dragged. */
@Composable
private fun Draggable(key: String, onStart: (Offset) -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit, content: @Composable () -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val s1 by rememberUpdatedState(onStart); val s2 by rememberUpdatedState(onMove); val s3 by rememberUpdatedState(onEnd)
    Box(Modifier.onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(key) {
        detectDragGesturesAfterLongPress(onDragStart = { p -> s1(origin + p) }, onDragEnd = { s3() }, onDragCancel = { s3() }) { ch, amount -> ch.consume(); s2(amount) }
    }) { content() }
}

/**
 * The classroom as a grid of desks. Girls not yet seated are listed on the left (pink), boys on the right (blue).
 * Press and hold a name, drag it onto a desk. Drag a seated learner to another desk (the two swap) or back to a side list.
 * Tapping a desk still opens the list. The plan is kept per level and group.
 */
@Composable
fun SeatingView(s: Store, list: List<Learner>, level: String, group: String) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet.") }
        return
    }
    var pick by remember { mutableStateOf<String?>(null) }
    val narrow = LocalConfiguration.current.screenWidthDp < 600      // phone: desks on top, the two lists under them
    var editRows by remember { mutableStateOf(false) }                // phone: the row buttons take room, shown on demand
    var drag by remember { mutableStateOf<SeatDrag?>(null) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    val desks = remember { mutableStateMapOf<String, Rect>() }
    var leftBox by remember { mutableStateOf(Rect.Zero) }
    var rightBox by remember { mutableStateOf(Rect.Zero) }
    fun k(r: Int, c: Int) = "$level|$group|$r,$c"
    // classroom layout: desks in each row, saved in the plan as "level|group|layout" = "6,6,6,6,6,1".
    // At first: rows of 6, enough rows for everyone (at least 5).
    val layoutKey = "$level|$group|layout"
    val rows: List<Int> = s.seats[layoutKey]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.isNotEmpty() }
        ?: List(maxOf(SeatRowsDefault, (list.size + SeatCols - 1) / SeatCols)) { SeatCols }
    fun allDesks() = rows.flatMapIndexed { r, n -> (0 until n).map { c -> k(r, c) } }
    fun saveLayout(new: List<Int>) { s.seats[layoutKey] = new.joinToString(","); s.save() }
    fun setDesks(r: Int, n: Int) {        // learners on removed desks go back to the side lists
        (n until rows[r]).forEach { c -> s.seats.remove(k(r, c)) }
        saveLayout(rows.toMutableList().also { it[r] = n })
    }
    fun removeRow(r: Int) {               // the rows behind move one row forward, with their learners
        (0 until SeatColsMax).forEach { c -> s.seats.remove(k(r, c)) }
        (r + 1 until rows.size).forEach { rr -> (0 until SeatColsMax).forEach { c ->
            val id = s.seats.remove(k(rr, c)); if (id != null) s.seats[k(rr - 1, c)] = id } }
        saveLayout(rows.toMutableList().also { it.removeAt(r) })
    }
    val byId = list.associateBy { it.id }
    val seated = allDesks().mapNotNull { s.seats[it] }.toSet()
    val girls = list.filter { it.gender == "F" && it.id !in seated }
    val boys = list.filter { it.gender != "F" && it.id !in seated }
    val live = allDesks().toSet()
    val target = drag?.let { desks.entries.firstOrNull { e -> e.key in live && e.value.contains(pos) }?.key }

    fun drop() {
        val d = drag ?: return
        drag = null
        val to = desks.entries.firstOrNull { it.key in live && it.value.contains(pos) }?.key
        when {
            to != null && to != d.fromDesk -> {
                val there = s.seats[to]
                s.seats[to] = d.id
                if (d.fromDesk.isNotEmpty()) { if (there != null) s.seats[d.fromDesk] = there else s.seats.remove(d.fromDesk) }   // swap desks
                s.save()
            }
            to == null && d.fromDesk.isNotEmpty() && (leftBox.contains(pos) || rightBox.contains(pos)) -> { s.seats.remove(d.fromDesk); s.save() }   // back to the side list
        }
    }
    val start = { id: String, from: String -> { p: Offset -> drag = SeatDrag(id, from); pos = p } }
    val move = { o: Offset -> pos += o }

    @Composable
    fun Side(title: String, people: List<Learner>, col: Color, mod: Modifier) {
        Column(mod.fillMaxHeight().background(col.copy(alpha = 0.08f), RoundedCornerShape(16.dp)).border(1.dp, col.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(8.dp).verticalScroll(rememberScrollState())) {
            Text("$title (${people.size})", color = col, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text("hold and drag to a desk", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            people.forEach { l ->
                Draggable(l.id, start(l.id, ""), move, ::drop) {
                    Text(l.name, color = genderColor(l), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).alpha(if (drag?.id == l.id) 0.3f else 1f)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
            if (people.isEmpty()) Text("Nobody left to seat here.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootPos = it.positionInRoot() }) {
        val plan: @Composable (Modifier) -> Unit = { mod ->
            Column(mod.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(260.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)).padding(6.dp), contentAlignment = Alignment.Center) {
                    Text("Board", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(8.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val full = maxWidth
                    val ctl = if (narrow && !editRows) 0.dp else 122.dp                                     // the row buttons on the right
                    val lab = if (narrow) 16.dp else 34.dp                                      // the row number on the left
                    val gap = if (narrow) 3.dp else 6.dp
                    val deskW = (full - ctl - lab - gap * SeatCols) / SeatCols
                    Column {
                        rows.forEachIndexed { r, n ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                val w = if (n > SeatCols) (full - ctl - lab - gap * n) / n else deskW
                                Text("${r + 1}", Modifier.width(lab), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                                    if (n == 0) Text("empty row", Modifier.height(66.dp).wrapContentHeight(), fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                                    (0 until n).forEach { c ->
                                        val key = k(r, c)
                                        val l = s.seats[key]?.let { byId[it] }
                                        val col = l?.let { genderColor(it) }
                                        val hot = target == key
                                        Box(Modifier.width(w).height(66.dp).onGloballyPositioned { desks[key] = it.boundsInRoot() }
                                            .background(when { hot -> MaterialTheme.colorScheme.tertiaryContainer; col != null -> col.copy(alpha = 0.15f); else -> MaterialTheme.colorScheme.surfaceVariant }, RoundedCornerShape(14.dp))
                                            .border(if (hot) 3.dp else 2.dp, when { hot -> MaterialTheme.colorScheme.tertiary; col != null -> col; else -> MaterialTheme.colorScheme.outlineVariant }, RoundedCornerShape(14.dp))
                                            .clickable { pick = key }, contentAlignment = Alignment.Center) {
                                            if (l != null) Draggable(l.id + key, start(l.id, key), move, ::drop) {
                                                Text(l.name, fontSize = if (narrow) 9.sp else 12.sp, lineHeight = if (narrow) 11.sp else 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3, color = col!!,
                                                    modifier = Modifier.fillMaxSize().padding(if (narrow) 1.dp else 4.dp).alpha(if (drag?.id == l.id) 0.3f else 1f).wrapContentHeight())
                                            } else Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                                        }
                                    }
                                }
                                // this row: one desk less / one desk more / remove the row
                                if (ctl > 0.dp) Row(Modifier.width(ctl).padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    RowBtn("－", n > 0) { setDesks(r, n - 1) }
                                    RowBtn("＋", n < SeatColsMax) { setDesks(r, n + 1) }
                                    RowBtn("🗑", rows.size > 1) { removeRow(r) }
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 4.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(4.dp), contentAlignment = Alignment.Center) {
                            Text("Back of the classroom", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (narrow) TextButton({ editRows = !editRows }) { Text(if (editRows) "✓ Desks done" else "Change the desks in a row") }
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { saveLayout(rows + SeatCols) }, enabled = rows.size < SeatRowsMax) { Text("＋ Add a row at the back", fontWeight = FontWeight.Bold) }
                    if (!narrow) Text("${rows.size} rows · ${rows.sum()} desks · ＋/－ on a row adds or removes one desk", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GameButton("🔀 Random seating", {
                        allDesks().forEach { s.seats.remove(it) }
                        val spots = allDesks().shuffled()
                        list.shuffled().take(spots.size).forEachIndexed { i, l -> s.seats[spots[i]] = l.id }
                        s.save()
                    }, textSize = 16, height = 46.dp)
                    GameButton("Clear plan", {
                        allDesks().forEach { s.seats.remove(it) }; s.save()
                    }, textSize = 16, height = 46.dp)
                }
                Text("${seated.size} of ${list.size} learners seated · press and hold a name to drag it; drag a seated learner onto another desk to swap",
                    Modifier.padding(top = 6.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        if (narrow) Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            plan(Modifier.weight(1.4f).fillMaxWidth())
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Side("👧 Girls", girls, GirlColor, Modifier.weight(1f).onGloballyPositioned { leftBox = it.boundsInRoot() })
                Side("👦 Boys / not set", boys, BoyColor, Modifier.weight(1f).onGloballyPositioned { rightBox = it.boundsInRoot() })
            }
        } else Row(Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Side("👧 Girls", girls, GirlColor, Modifier.width(170.dp).onGloballyPositioned { leftBox = it.boundsInRoot() })
            plan(Modifier.weight(1f).fillMaxHeight())
            Side("👦 Boys / not set", boys, BoyColor, Modifier.width(170.dp).onGloballyPositioned { rightBox = it.boundsInRoot() })
        }
        // the name under the finger while dragging
        drag?.let { d ->
            byId[d.id]?.let { l ->
                Text(l.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1,
                    modifier = Modifier.zIndex(10f).offset { IntOffset((pos.x - rootPos.x).roundToInt() - 60, (pos.y - rootPos.y).roundToInt() - 50) }
                        .background(genderColor(l), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
    pick?.let { desk ->
        AlertDialog(onDismissRequest = { pick = null }, title = { Text("Who sits here?") },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { s.seats.remove(desk); s.save(); pick = null }) { Text("Empty desk") }
                    list.filter { it.id !in seated || s.seats[desk] == it.id }.forEach { l ->
                        TextButton(onClick = { s.seats[desk] = l.id; s.save(); pick = null }) { Text("%02d  ".format(s.numberOf(l)) + l.name, color = genderColor(l)) }
                    }
                }
            }, confirmButton = {}, dismissButton = { TextButton(onClick = { pick = null }) { Text("Cancel") } })
    }
}

/** Learners the teacher deleted. They can be restored with all their marks, or removed for good. */
@Composable
fun TrashDialog(s: Store, onClose: () -> Unit) {
    var confirmId by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Trash (deleted learners)") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (s.trash.isEmpty()) Text("The trash is empty.")
                s.trash.toList().forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${l.name}\n${l.level} - Group ${l.group}", Modifier.weight(1f), fontSize = 14.sp)
                        TextButton(onClick = { s.restoreLearner(l.id) }) { Text("Restore") }
                        TextButton(onClick = { confirmId = l.id }) { Text("Delete for good", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
    confirmId?.let { id ->
        AlertDialog(onDismissRequest = { confirmId = null }, title = { Text("Delete for good?") },
            text = { Text("This learner and all their marks will be removed. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { s.purgeLearner(id); confirmId = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmId = null }) { Text("Cancel") } })
    }
}

@Composable
fun NewYearDialog(s: Store, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var label by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onCancel, title = { Text("Start a new school year") },
        text = {
            Column {
                Text("A backup of everything is saved first. Then all marks, notes, notebook entries and game results are cleared. Learners and the seating plan stay.", fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(label, { label = it }, singleLine = true, label = { Text("New school year, e.g. 2027/2028") })
            }
        },
        confirmButton = { TextButton(enabled = label.isNotBlank(), onClick = { onDone(s.newYear(label)) }) { Text("Start new year", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } })
}

/** A small square button beside a row of desks. */
@Composable
private fun RowBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).alpha(if (enabled) 1f else 0.3f).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
