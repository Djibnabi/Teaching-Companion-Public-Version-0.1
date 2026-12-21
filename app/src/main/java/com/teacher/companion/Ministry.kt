package com.teacher.companion

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject
import java.util.UUID

// "Import your classes" from the official Arabic marks file of the Ministry: class, ID number, Arabic name, birth date.

class MinistryPupil(val level: String, val group: String, val matricule: String, val family: String, val given: String, val dob: String) {
    val arabic get() = (family + " " + given).trim()
    var latin by mutableStateOf("")
    var doubtful by mutableStateOf(false)
}

fun parseMinistry(wb: WorkbookData): List<MinistryPupil> {
    class Sheet(val level: String, val groupNo: Int, val rows: Map<Int, Map<Int, String>>, val codes: Map<String, Int>, val codeRow: Int, val idCol: Int)
    val sheets = wb.sheets.values.mapNotNull { rows ->
        val codeRow = rows.keys.sorted().firstOrNull { r -> r <= 16 && rows.getValue(r).values.any { it.trim() == "matricule" } } ?: return@mapNotNull null
        val codes = rows.getValue(codeRow).entries.associate { it.value.trim() to it.key }
        val above = rows.filterKeys { it < codeRow }.values.flatMap { it.values }.map { it.trim() }
        val title = above.firstOrNull { it.contains("الفوج") } ?: ""
        val code = above.firstOrNull { it.matches(Regex("1[345]\\d{5}")) }
        val lv = code?.get(1) ?: when { title.contains("ثالثة") -> '3'; title.contains("رابعة") -> '4'; title.contains("خامسة") -> '5'; else -> return@mapNotNull null }
        val no = code?.drop(2)?.toIntOrNull() ?: Regex("إبتدائي\\s+(\\d+)").find(title)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        Sheet("${lv}PS", no, rows, codes, codeRow, codes.getValue("matricule"))
    }
    // smallest group number of a level = A, the next = B
    val numbers = sheets.groupBy { it.level }.mapValues { (_, v) -> v.map { it.groupNo }.distinct().sorted() }
    return sheets.flatMap { sh ->
        val group = Groups.getOrNull(numbers.getValue(sh.level).indexOf(sh.groupNo)) ?: return@flatMap emptyList<MinistryPupil>()
        sh.rows.keys.filter { it >= sh.codeRow + 2 }.sorted().mapNotNull { r ->
            val row = sh.rows.getValue(r)
            fun cell(code: String) = sh.codes[code]?.let { row[it]?.trim() }.orEmpty()
            val mat = row[sh.idCol]?.trim().orEmpty()
            if (mat.isEmpty() || (cell("nom") + cell("prenom")).isBlank()) null
            else MinistryPupil(sh.level, group, mat, cell("nom"), cell("prenom"), cell("date_n"))
        }
    }.sortedWith(compareBy({ it.level }, { it.group }))
}

private fun corrections(ctx: Context): MutableMap<String, String> {
    val o = try { JSONObject(ctx.getSharedPreferences("names", 0).getString("mine", "{}")!!) } catch (e: Exception) { JSONObject() }
    return o.keys().asSequence().associateWith { o.getString(it) }.toMutableMap()
}

private fun spell(p: MinistryPupil, mine: Map<String, String>) {
    val given = arabicWords(p.given).map { spellWord(it, false, mine) }
    p.latin = (arabicWords(p.family).map { spellWord(it, true, mine) } + given).joinToString(" ") { it.first }
    p.doubtful = given.any { !it.second }      // family names are always spelt by the letter rules, so they are not flagged
}

/** Reads the file and writes every name in Latin letters. Throws with a plain message if it is not a marks file. */
fun readMinistry(ctx: Context, uri: Uri): List<MinistryPupil> {
    val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    val wb = readXlsx(bytes) ?: error("This is not an Excel (.xlsx) file.")
    val list = parseMinistry(wb)
    if (list.isEmpty()) error("No class list found. Choose the Ministry marks file (the Arabic one).")
    val mine = corrections(ctx)
    list.forEach { spell(it, mine) }
    return list
}

/** Adds the pupils (or completes the ones already there, matched by ID number or name) and remembers the spellings. */
fun applyMinistry(ctx: Context, s: Store, pupils: List<MinistryPupil>): String {
    var added = 0
    var updated = 0
    val mine = corrections(ctx)
    for (p in pupils) {
        val name = p.latin.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) continue
        val inClass = s.classLearners(p.level, p.group)
        var l = inClass.firstOrNull { s.nget(it.id, 0, "mat") == p.matricule }
            ?: inClass.firstOrNull { s.nget(it.id, 0, "mat").isEmpty() && (s.nget(it.id, 0, "nar") == p.arabic || it.name.equals(name, true)) }
        if (l == null) {
            l = Learner(UUID.randomUUID().toString(), name, p.level, p.group, "", s.curSchool)
            s.learners.add(l); added++
        } else updated++
        s.nset(l.id, 0, "mat", p.matricule)
        s.setArName(l.id, p.arabic)
        s.setBirthDate(l.id, p.dob)
        // the spellings he accepted or typed are used first next time
        val ar = arabicWords(p.family) + arabicWords(p.given)
        val la = l.name.split(' ')      // the name the pupil really has, which may have been corrected since
        if (ar.size == la.size) ar.forEachIndexed { i, a -> mine[a] = la[i] }
    }
    val o = JSONObject()
    mine.forEach { (k, v) -> o.put(k, v) }
    ctx.getSharedPreferences("names", 0).edit().putString("mine", o.toString()).apply()
    s.save()
    s.undoSteps.clear()      // an import is not undone box by box
    return "$added pupils added" + if (updated > 0) ", $updated already there (ID, birth date and Arabic name filled in)" else ""
}

/** The review list: Arabic above Latin, yellow = not sure. Tap a name to correct it. */
@Composable
fun MinistryReview(s: Store, pupils: List<MinistryPupil>, onDone: (String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var edit by remember { mutableStateOf<MinistryPupil?>(null) }
    var everywhere by remember { mutableStateOf<Triple<String, String, List<MinistryPupil>>?>(null) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Check the names", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("${pupils.size} pupils · ${pupils.count { it.doubtful }} to check (yellow = a first name the app does not know). Read the family names too. Tap a name to correct it.", fontSize = 13.sp)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pupils.groupBy { it.level + " " + it.group }.forEach { (cls, list) ->
                        item { Text("$cls · ${list.size} pupils", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                        items(list) { p ->
                            Card(onClick = { edit = p }, colors = CardDefaults.cardColors(containerColor = if (p.doubtful) Color(0xFFFFE9A8) else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (p.doubtful) Color(0xFF1B1B1F) else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(p.arabic, fontSize = 15.sp)
                                    Text(p.latin, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClose) { Text("Cancel") }
                    Button({ onDone(applyMinistry(ctx, s, pupils)) }, Modifier.weight(1f).height(48.dp)) { Text("✓ Create the classes") }
                }
            }
        }
    }
    edit?.let { p ->
        var t by remember(p) { mutableStateOf(p.latin) }
        AlertDialog(onDismissRequest = { edit = null }, title = { Text(p.arabic) },
            text = { OutlinedTextField(t, { t = it }, singleLine = true, label = { Text("Name in Latin letters") }) },
            confirmButton = {
                TextButton({
                    val old = p.latin.split(' ')
                    val new = t.trim().split(' ')
                    p.latin = t.trim(); p.doubtful = false; edit = null
                    // one word changed: offer the same change on the other pupils who have it
                    val diff = if (old.size == new.size) old.indices.filter { old[it] != new[it] } else emptyList()
                    if (diff.size == 1) {
                        val a = old[diff[0]]
                        val others = pupils.filter { it !== p && a in it.latin.split(' ') }
                        if (others.isNotEmpty()) everywhere = Triple(a, new[diff[0]], others)
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel") } })
    }
    everywhere?.let { (a, b, others) ->
        AlertDialog(onDismissRequest = { everywhere = null }, title = { Text("Change everywhere?") },
            text = { Text("${others.size} other pupil(s) have “$a”. Write “$b” for them too?") },
            confirmButton = { TextButton({ others.forEach { o -> o.latin = o.latin.split(' ').joinToString(" ") { if (it == a) b else it } }; everywhere = null }) { Text("Change everywhere") } },
            dismissButton = { TextButton({ everywhere = null }) { Text("Only that one") } })
    }
}
