@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// column widths of the marks table (the table scrolls sideways on small screens)
private val WN = 34.dp
private val WName = 250.dp
private val WStars = 112.dp
private val WBonus = 150.dp
private val WMark = 70.dp
private val WResult = 70.dp
private val WTable = 1110.dp

@Composable
fun NbField(s: Store, lid: String, term: Int, f: String, modifier: Modifier, hint: String? = null) {
    val stored = s.nget(lid, term, f)
    var t by remember(lid, term, f) { mutableStateOf(stored) }
    // a value changed from outside (sync, undo, suggested marks) shows at once (10 Dec 2026: synced exam marks stayed hidden)
    LaunchedEffect(stored) { if (stored != t) t = stored }
    val fg = MaterialTheme.colorScheme.onSurface
    // exam box: "j" = justified absence, "u" = unjustified absence (written in the box in English and Arabic); a mark or Delete removes it
    val absent = if (f == "3") s.examAbsence(lid, term) else ""
    BasicTextField(
        value = t,
        onValueChange = { v ->
            val low = v.trim().lowercase()
            if (f == "3" && (low == "j" || low == "u")) { t = ""; s.setExamAbsence(lid, term, low); return@BasicTextField }
            val x = v.replace(',', '.')
            val d = x.toDoubleOrNull()
            if (x.isEmpty() || (d != null && d in 0.0..10.0 && x.length <= 5)) {
                t = x; s.nset(lid, term, f, x)
                if (absent.isNotEmpty() && x.isNotEmpty()) s.nset(lid, term, "xa", "")
            }
        },
        singleLine = true,
        textStyle = TextStyle(color = fg, fontSize = 14.sp, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(fg),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (t.isEmpty() && absent.isNotEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val col = if (absent == "u") Color(0xFFC62828) else Color(0xFFE65100)
                    Text(absenceEn(absent), color = col, fontSize = 8.sp, lineHeight = 9.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
                else if (t.isEmpty() && hint != null) Text(hint, color = fg.copy(alpha = 0.3f), fontSize = 14.sp)
                inner()
            }
        },
        modifier = modifier.padding(2.dp).border(1.dp, MaterialTheme.colorScheme.outline)
            .onPreviewKeyEvent { e ->
                if (absent.isNotEmpty() && t.isEmpty() && e.type == KeyEventType.KeyDown && (e.key == Key.Backspace || e.key == Key.Delete)) { s.nset(lid, term, "xa", ""); true } else false
            }
            .padding(if (absent.isNotEmpty() && t.isEmpty()) 2.dp else 8.dp)
    )
}

@Composable
fun BonusButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(color).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
}

/** Red -1, the current bonus, blue +1, and which skill (O / R / W) receives it. Never the exam. */
@Composable
fun BonusCell(s: Store, lid: String, term: Int, modifier: Modifier) {
    val b = s.bonus(lid, term)
    val target = s.bonusTarget(lid, term)
    Column(modifier.padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BonusButton("−1", BonusMinus) { s.addBonus(lid, term, -1) }
            Text(
                if (b > 0) "+$b" else "$b", Modifier.width(36.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                color = when { b > 0 -> BonusPlus; b < 0 -> BonusMinus; else -> MaterialTheme.colorScheme.onSurface }
            )
            BonusButton("+1", BonusPlus) { s.addBonus(lid, term, 1) }
        }
        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("0" to "O", "1" to "R", "2" to "W").forEach { (f, lab) ->
                val on = target == f
                Box(
                    Modifier.padding(horizontal = 2.dp).size(24.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { s.nset(lid, term, "bt", if (f == "0") "" else f) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(lab, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Remark: filled by itself from the Result (shown with "auto"); tap to choose another one, or go back to automatic. */
@Composable
fun RemarkCell(s: Store, l: Learner, term: Int, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val chosen = s.nget(l.id, term, "r")
    val code = s.remark(l.id, term)
    val auto = chosen.isEmpty() && code.isNotEmpty()
    val fg = MaterialTheme.colorScheme.onSurface
    Box(modifier.padding(2.dp)) {
        Row(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline).clickable { open = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (code.isEmpty()) "Choose a remark…" else remarkText(code, l.gender),
                Modifier.weight(1f), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (code.isEmpty()) fg.copy(alpha = 0.4f) else fg
            )
            if (auto) Text("auto", Modifier.padding(start = 4.dp), fontSize = 10.sp, color = fg.copy(alpha = 0.45f))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            RemarkCodes.forEach { rc ->
                DropdownMenuItem(text = { Text(remarkText(rc, l.gender)) }, onClick = { s.nset(l.id, term, "r", if (rc == s.autoRemark(l.id, term)) "" else rc); open = false })   // the same as the automatic one = stays automatic
            }
            if (chosen.isNotEmpty()) DropdownMenuItem(text = { Text("↺ Back to the automatic remark") }, onClick = { s.nset(l.id, term, "r", ""); open = false })
        }
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun NbRow(s: Store, l: Learner, i: Int, term: Int, active: Boolean = false, focusField: String? = null, focusTick: Int = 0, onFocus: () -> Unit = {}) {
    val reqs = remember { listOf("0", "1", "2", "3").associateWith { FocusRequester() } }
    // Ctrl+O / R / W / E: jump to the Oral / Reading / Writing / Exam box of this row
    LaunchedEffect(focusTick, focusField) { if (focusField != null) try { reqs[focusField]?.requestFocus() } catch (e: Exception) { } }
    val res = s.result(l.id, term)
    val fail = res != null && res < 5.0   // failing learners are shown in red
    Row(Modifier.fillMaxWidth().background(if (active) Color(0x404CAF50) else if (fail) Color(0x33D32F2F) else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
        Text("%02d".format(s.numberOf(l)), Modifier.width(WN), color = if (fail) Color(0xFFC62828) else Color.Unspecified)
        Row(Modifier.width(WName), verticalAlignment = Alignment.CenterVertically) {
            GenderIcon(false, l.gender == "M") { s.setGender(l.id, if (l.gender == "M") "" else "M") }
            Spacer(Modifier.width(2.dp))
            GenderIcon(true, l.gender == "F") { s.setGender(l.id, if (l.gender == "F") "" else "F") }
            Spacer(Modifier.width(6.dp))
            Text(l.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                color = if (fail) Color(0xFFC62828) else Color.Unspecified, fontWeight = if (fail) FontWeight.Bold else null)
        }
        Box(Modifier.width(WStars), contentAlignment = Alignment.CenterStart) {
            StarRating(s.stars(l.id, term), 21.dp) { s.setStars(l.id, term, it) }
        }
        BonusCell(s, l.id, term, Modifier.width(WBonus))
        listOf("0", "1", "2", "3").forEach { f ->
            val hint = if (f == "3") null else s.suggested(l.id, term, f)?.let { fmtMark(it) }
            NbField(s, l.id, term, f, Modifier.width(WMark).focusRequester(reqs.getValue(f)).onFocusChanged { if (it.isFocused) onFocus() }, hint)
        }
        Text(
            res?.let { "%.2f".format(it) } ?: "–", Modifier.width(WResult), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
            color = when { res == null -> MaterialTheme.colorScheme.onSurface; res >= 5.0 -> Color(0xFF2E7D32); else -> Color(0xFFC62828) }
        )
        RemarkCell(s, l, term, Modifier.weight(1f))
    }
}

@Composable
fun NotebookView(s: Store, list: List<Learner>, level: String, group: String, term: Int, keyField: String? = null, keyTick: Int = 0) {
    val ctx = LocalContext.current
    var section by remember { mutableStateOf(0) }   // 0 = marks table, 1 = suggested marks
    var cur by remember { mutableStateOf(-1) }       // the row being edited is shown in green
    var jump by remember { mutableStateOf<Pair<Int, String>?>(null) }   // Ctrl+O/R/W/E: row + box to focus
    var jumpTick by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val areaFocus = remember { FocusRequester() }
    LaunchedEffect(jump, jumpTick) { jump?.let { (row, _) -> if (listState.firstVisibleIndex(row)) listState.scrollToItem(row) } }
    // Ctrl+O/R/W/E pressed anywhere in the app (e.g. right after searching a name): the found learner, or the current row
    val firstTick = remember { keyTick }   // only key presses made while this screen is open
    LaunchedEffect(keyTick) { if (keyTick != firstTick && keyField != null && list.isNotEmpty()) { section = 0; jump = (if (cur in list.indices) cur else 0) to keyField; jumpTick++ } }
    val fm = LocalFocusManager.current
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No learners in $level - Group $group yet. Use Import list or + Learners.") }
        return
    }
    LaunchedEffect(section) { if (section == 0) try { areaFocus.requestFocus() } catch (e: Exception) { } }
    Column(Modifier.fillMaxSize().padding(8.dp).focusRequester(areaFocus).focusable().onPreviewKeyEvent { e ->
        // Ctrl+O oral, Ctrl+R reading, Ctrl+W writing, Ctrl+E exam (same learner, or the first one)
        val f = when (e.key) { Key.O -> "0"; Key.R -> "1"; Key.W -> "2"; Key.E -> "3"; else -> null }
        if (section != 0 || f == null || !e.isCtrlPressed) false
        else { if (e.type == KeyEventType.KeyDown) { jump = (if (cur in list.indices) cur else 0) to f; jumpTick++ }; true }
    }) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(section == 0, { section = 0 }, { Text("Marks table") }, modifier = Modifier.padding(end = 6.dp))
            FilterChip(section == 1, { section = 1 }, { Text("Suggested marks") }, modifier = Modifier.padding(end = 6.dp))
            Spacer(Modifier.width(12.dp))
            Button(onClick = {
                val msg = try { "Saved: " + exportNotebookPdf(ctx, s, level, group, term) } catch (e: Exception) { "Export failed: " + e.message }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }) { Text("Export notebook PDF") }
        }
        if (section == 1) {
            SuggestionsView(s, list, term, Modifier.weight(1f))
        } else {
            val hs = rememberScrollState()
            BoxWithConstraints(Modifier.weight(1f)) {
              val tw = if (maxWidth > WTable) maxWidth else WTable   // fills a wide tablet screen, scrolls on a narrow one
              Box(Modifier.fillMaxSize().horizontalScroll(hs)) {
                Column(Modifier.width(tw).fillMaxHeight()) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Text("N°", Modifier.width(WN), fontWeight = FontWeight.Bold)
                        Text("Learner’s full name", Modifier.width(WName), fontWeight = FontWeight.Bold)
                        Text("Stars", Modifier.width(WStars), fontWeight = FontWeight.Bold)
                        Text("Bonus  (−1 / +1 → O R W)", Modifier.width(WBonus), fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        listOf("Oral Comp. & Prod. (10)", "Reading (10)", "Writing (10)", "Exam (10)").forEach {
                            Text(it, Modifier.width(WMark), fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        }
                        Text("Result (10)", Modifier.width(WResult), fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        Text("Remark", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    // keyboard: Tab / Shift+Tab next / previous field, Up / Down (or Enter) between learners
                    LazyColumn(state = listState, modifier = Modifier.weight(1f).onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) false
                        else when {
                            e.key == Key.DirectionDown || e.key == Key.Enter -> fm.moveFocus(FocusDirection.Down)
                            e.key == Key.DirectionUp -> fm.moveFocus(FocusDirection.Up)
                            e.key == Key.Tab -> fm.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
                            else -> false
                        }
                    }) {
                        itemsIndexed(list, key = { _, l -> l.id }) { i, l -> NbRow(s, l, i, term, cur == i, jump?.takeIf { it.first == i }?.second, jumpTick) { cur = i; jump = null } }
                    }
                }
              }
            }
            Text(
                "Exam absent: type j (justified) or u (unjustified) in the Exam box; Delete removes it.  Result = ((Oral + Reading + Writing) ÷ 3 + Exam) ÷ 2.  The bonus goes to one of O / R / W (never the exam); each mark stays between 0 and 10.  A result below 5 shows the learner in red.  Keyboard: Ctrl+O oral · Ctrl+R reading · Ctrl+W writing · Ctrl+E exam.",
                Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val whole = s.classLearners(level, group)   // statistics always cover the whole class, even while searching
            val f = whole.count { it.gender == "F" }
            val m = whole.count { it.gender == "M" }
            val sp = s.successPct(whole, term)?.let { "%.0f%%".format(it) } ?: "–"
            Text("Class statistics — Learners: ${whole.size} · Females: $f · Males: $m · Success: $sp",
                Modifier.padding(8.dp), fontWeight = FontWeight.Bold)
        }
    }
}

// ---------- Suggested marks (from the Assessment Grid) ----------
@Composable
fun SuggestionsView(s: Store, list: List<Learner>, term: Int, modifier: Modifier) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val ids = list.firstOrNull()?.let { f0 -> s.classLearners(f0.level, f0.group).map { it.id } } ?: emptyList()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("Suggested marks from the Assessment Grid — ${TermNames[term - 1].trimEnd('.')}", fontWeight = FontWeight.Bold)
        Text(
            "Oral ← Oral Interaction · Reading ← Written Comprehension (3PS / 4PS / 5PS grids) · Writing ← Written Production. " +
                "A = 10, B = 7.5, C = 5, D = 2.5, averaged per skill and rounded to the nearest 0.5. The exam is never suggested.",
            fontSize = 12.sp, color = muted, modifier = Modifier.padding(vertical = 4.dp)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
            Button(onClick = {
                val n = s.applySuggestions(ids, term, false)
                Toast.makeText(ctx, "$n empty marks filled", Toast.LENGTH_SHORT).show()
            }) { Text("Fill empty marks") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { confirm = true }) { Text("Overwrite all marks") }
        }
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            Column(Modifier.width(660.dp).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Text("N°", Modifier.width(WN), fontWeight = FontWeight.Bold)
                    Text("Learner", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    listOf("Oral", "Reading", "Writing").forEach {
                        Text(it, Modifier.width(90.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(90.dp))
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(list, key = { _, l -> l.id }) { _, l ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("%02d".format(s.numberOf(l)), Modifier.width(WN))
                            Text(l.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            listOf("0", "1", "2").forEach { f ->
                                val sg = s.suggested(l.id, term, f)
                                val cur = s.nget(l.id, term, f)
                                Column(Modifier.width(90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(sg?.let { fmtMark(it) } ?: "–", fontWeight = FontWeight.Bold, color = if (sg == null) muted else MaterialTheme.colorScheme.primary)
                                    Text("now: " + cur.ifEmpty { "–" }, fontSize = 10.sp, color = muted)
                                }
                            }
                            TextButton(onClick = { s.applySuggestions(listOf(l.id), term, true) }, modifier = Modifier.width(90.dp)) { Text("Apply") }
                        }
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false }, title = { Text("Overwrite marks?") },
        text = { Text("Oral, reading and writing marks of every learner in this class will be replaced by the suggestions for ${TermNames[term - 1].trimEnd('.')}. Learners with no grid marks are left unchanged.") },
        confirmButton = {
            TextButton(onClick = {
                val n = s.applySuggestions(ids, term, true)
                Toast.makeText(ctx, "$n marks written", Toast.LENGTH_SHORT).show(); confirm = false
            }) { Text("Overwrite") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

/** true when [row] is not fully on screen, so the list must scroll to it first */
private fun androidx.compose.foundation.lazy.LazyListState.firstVisibleIndex(row: Int): Boolean {
    val vis = layoutInfo.visibleItemsInfo
    if (vis.isEmpty()) return true
    return row < vis.first().index + 1 || row > vis.last().index - 1
}
