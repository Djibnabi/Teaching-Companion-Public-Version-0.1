package com.teacher.companion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The Ministry's marks file (الرقمنة, "وثيقة حجز النقاط"): one sheet per class, pupils in Arabic.
 * We fill an exact copy with the marks and remarks of the app: every byte of the file stays the same
 * except the empty mark / remark cells we fill. Pupils are matched by the sound of their names
 * (Arabic letters vs the app's Latin spelling); doubtful matches are shown to the teacher first.
 * The original file is never changed: the copy goes to the exports folder.
 */
object Raqmana {
    class Row(val r: Int, val matricule: String, val arName: String, val dob: String = "") {
        var learner: Learner? = null; var score = 0.0; var second = 0.0
        val doubtful get() = learner == null || score < 0.6 || score - second < 0.1
    }
    class Sheet(val path: String, val title: String, val level: String, val group: String, val term: Int,
                val cols: Map<String, String>, val rows: List<Row>, val appCount: Int)
    class Book(val file: File, val entries: LinkedHashMap<String, ByteArray>, val sheets: List<Sheet>)

    // ---------- reading ----------
    private fun unesc(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    private val cellRe = Regex("""<c r="([A-Z]+)(\d+)"([^>]*?)(?:/>|>(.*?)</c>)""", RegexOption.DOT_MATCHES_ALL)

    fun read(f: File, s: Store, idsFile: File): Book {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(f.inputStream()).use { z -> generateSequence { z.nextEntry }.forEach { e -> if (!e.isDirectory) entries[e.name] = z.readBytes() } }
        fun text(n: String) = entries[n]?.toString(Charsets.UTF_8) ?: ""
        val shared = Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(text("xl/sharedStrings.xml"))
            .map { m -> unesc(Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).findAll(m.groupValues[1]).joinToString("") { it.groupValues[1] }) }.toList()
        val rels = Regex("""<Relationship [^>]*Id="([^"]+)"[^>]*Target="([^"]+)"""").findAll(text("xl/_rels/workbook.xml.rels"))
            .associate { it.groupValues[1] to it.groupValues[2] } +
            Regex("""<Relationship [^>]*Target="([^"]+)"[^>]*Id="([^"]+)"""").findAll(text("xl/_rels/workbook.xml.rels")).associate { it.groupValues[2] to it.groupValues[1] }
        val ids = try { JSONObject(idsFile.readText()) } catch (e: Exception) { JSONObject() }
        val raw = mutableListOf<Triple<String, Map<String, String>, String>>()   // path, cells, sheet xml
        Regex("""<sheet [^>]*name="([^"]*)"[^>]*r:id="([^"]+)"""").findAll(text("xl/workbook.xml")).forEach { m ->
            val target = rels[m.groupValues[2]] ?: return@forEach
            val path = if (target.startsWith("/")) target.drop(1) else "xl/" + target.removePrefix("./")
            val xml = text(path)
            val cells = HashMap<String, String>()
            cellRe.findAll(xml).forEach { c ->
                val inner = c.groupValues[4]
                val v = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL).find(inner)?.groupValues?.get(1)
                val isStr = Regex("""<t[^>]*>(.*?)</t>""", RegexOption.DOT_MATCHES_ALL).find(inner)?.groupValues?.get(1)
                cells[c.groupValues[1] + c.groupValues[2]] = when {
                    c.groupValues[3].contains("t=\"s\"") && v != null -> shared.getOrElse(v.toInt()) { "" }
                    isStr != null -> unesc(isStr)
                    else -> v?.let { unesc(it) } ?: ""
                }
            }
            raw.add(Triple(path, cells, xml))
        }
        // class sheets: row 7 has the column codes (matricule ... obs)
        data class Pre(val path: String, val cells: Map<String, String>, val lvDigit: Char, val grpNo: Int, val title: String, val term: Int, val cols: Map<String, String>)
        val pre = raw.mapNotNull { (path, cells, _) ->
            val codeRow = (1..15).firstOrNull { r -> cells["A$r"] == "matricule" } ?: return@mapNotNull null
            val cols = HashMap<String, String>()
            for (col in "BCDEFGHIJKLMN") {
                when (cells["$col$codeRow"]) { "01" -> cols["0"] = "$col"; "02" -> cols["1"] = "$col"; "04" -> cols["2"] = "$col"; "09" -> cols["3"] = "$col"; "obs" -> cols["r"] = "$col"; "nom" -> cols["nom"] = "$col"; "prenom" -> cols["prenom"] = "$col"; "date_n" -> cols["dob"] = "$col" }
            }
            cols["row"] = (codeRow + 2).toString()
            val title = (1 until codeRow).map { cells["A$it"] ?: "" }.firstOrNull { it.contains("الفوج") } ?: ""
            val code = (1 until codeRow).map { cells["A$it"] ?: "" }.firstOrNull { it.matches(Regex("""1[345]\d{5}""")) }
            val lv = code?.get(1) ?: when { title.contains("ثالثة") -> '3'; title.contains("رابعة") -> '4'; title.contains("خامسة") -> '5'; else -> return@mapNotNull null }
            val gno = code?.drop(2)?.toIntOrNull() ?: Regex("""إبتدائي\s+(\d+)""").find(title)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val term = when { title.contains("الفصل الأول") -> 1; title.contains("الفصل الثاني") -> 2; title.contains("الفصل الثالث") -> 3; else -> 0 }
            Pre(path, cells, lv, gno, title, term, cols)
        }
        // group numbers per level, smallest first = A, then B ...
        val gmap = pre.groupBy { it.lvDigit }.mapValues { (_, v) -> v.map { it.grpNo }.distinct().sorted() }
        val sheets = pre.map { p ->
            val level = "${p.lvDigit}PS"
            val group = Groups.getOrElse(gmap[p.lvDigit]!!.indexOf(p.grpNo)) { "?" }
            val list = s.classLearners(level, group)
            val first = p.cols["row"]!!.toInt()
            val rows = (first until first + 80).mapNotNull { r ->
                val mat = p.cells["A$r"]?.trim().orEmpty(); if (mat.isEmpty()) null
                else Row(r, mat, (p.cells["${p.cols["nom"] ?: "B"}$r"].orEmpty() + " " + p.cells["${p.cols["prenom"] ?: "C"}$r"].orEmpty()).trim(),
                    p.cols["dob"]?.let { p.cells["$it$r"]?.trim() }.orEmpty())
            }
            match(rows, list, ids)
            Sheet(p.path, p.title, level, group, p.term, p.cols, rows, list.size)
        }
        return Book(f, entries, sheets)
    }

    // ---------- matching Arabic names to the app's Latin names, by sound ----------
    private val AR = mapOf('ب' to "b", 'ت' to "t", 'ث' to "t", 'ط' to "t", 'ج' to "j", 'ح' to "h", 'ه' to "h", 'خ' to "K", 'د' to "d", 'ذ' to "d", 'ض' to "d", 'ظ' to "d",
        'ر' to "r", 'ز' to "z", 'س' to "s", 'ص' to "s", 'ش' to "S", 'غ' to "G", 'ف' to "f", 'ق' to "q", 'ك' to "q", 'ل' to "l", 'م' to "m", 'ن' to "n")
    private val LA = mapOf('b' to "b", 't' to "t", 'j' to "j", 'h' to "h", 'K' to "K", 'd' to "d", 'r' to "r", 'z' to "z", 's' to "s", 'c' to "s", 'S' to "S", 'G' to "G",
        'f' to "f", 'q' to "q", 'k' to "q", 'g' to "q", 'l' to "l", 'm' to "m", 'n' to "n", 'x' to "qs", 'p' to "b", 'v' to "f")
    private fun squeeze(x: String) = x.replace(Regex("(.)\\1+"), "$1")
    fun skAr(w: String) = squeeze(w.mapNotNull { AR[it] }.joinToString(""))
    fun skLa(w: String): String {
        var x = w.lowercase()
        listOf("dj" to "j", "sh" to "S", "ch" to "S", "kh" to "K", "gh" to "G", "th" to "t", "ph" to "f", "ou" to "w").forEach { (a, b) -> x = x.replace(a, b) }
        return squeeze(x.mapNotNull { LA[it] }.joinToString(""))
    }
    /** like Python's difflib ratio: 2 * common letters in order / total length */
    fun similar(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 1..a.length) for (j in 1..b.length) d[i][j] = if (a[i - 1] == b[j - 1]) d[i - 1][j - 1] + 1 else maxOf(d[i - 1][j], d[i][j - 1])
        return 2.0 * d[a.length][b.length] / (a.length + b.length)
    }
    private fun match(rows: List<Row>, list: List<Learner>, ids: JSONObject) {
        val taken = HashSet<String>()
        rows.forEach { r -> ids.optString(r.matricule).takeIf { it.isNotEmpty() }?.let { id -> list.find { it.id == id }?.let { r.learner = it; r.score = 1.0; r.second = 0.0; taken.add(id) } } }
        val free = rows.filter { it.learner == null }
        val cand = list.filter { it.id !in taken }
        val sc = free.associateWith { r -> val a = skAr(r.arName); cand.associateWith { similar(a, skLa(it.name)) } }
        val pairs = free.flatMap { r -> cand.map { l -> Triple(sc[r]!![l]!!, r, l) } }.sortedByDescending { it.first }
        val usedR = HashSet<Row>(); val usedL = HashSet<String>()
        pairs.forEach { (v, r, l) ->
            if (r in usedR || l.id in usedL) return@forEach
            r.learner = l; r.score = v; r.second = sc[r]!!.filterKeys { it.id != l.id }.values.maxOrNull() ?: 0.0
            usedR.add(r); usedL.add(l.id)
        }
    }

    // ---------- writing the copy ----------
    private fun fmt(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else Math.round(v * 100).div(100.0).toString()

    /** Values to put in each row: column letter -> value (Double or String). */
    fun values(s: Store, sh: Sheet, term: Int, r: Row): Map<String, Any> {
        val l = r.learner ?: return emptyMap()
        val out = LinkedHashMap<String, Any>()
        listOf("0", "1", "2").forEach { f -> sh.cols[f]?.let { c -> s.adjusted(l.id, term, f)?.let { out[c] = it } } }
        sh.cols["3"]?.let { c -> s.mark(l.id, term, "3")?.let { out[c] = it } }
        sh.cols["r"]?.let { c -> s.remark(l.id, term).takeIf { it.isNotEmpty() }?.let { out[c] = remarkText(it, l.gender) } }
        return out
    }

    /** Writes the filled copy; returns (file, number of cells filled). */
    fun write(s: Store, b: Book, outDir: File, termFallback: Int, ids: JSONObject, idsFile: File): Pair<File, Int> {
        var filled = 0
        val changed = HashMap<String, ByteArray>()
        b.sheets.forEach { sh ->
            val term = if (sh.term in 1..3) sh.term else termFallback
            var xml = b.entries[sh.path]!!.toString(Charsets.UTF_8)
            sh.rows.forEach { r ->
                r.learner?.let { ids.put(r.matricule, it.id); s.setBirthDate(it.id, r.dob); s.setArName(it.id, r.arName) }   // the birth date from the Ministry file (13 Dec 2026: age in Class insights)
                values(s, sh, term, r).forEach { (col, v) ->
                    val ref = "$col${r.r}"
                    val m = Regex("""<c r="$ref"([^>]*?)(/>|>(.*?)</c>)""", RegexOption.DOT_MATCHES_ALL).find(xml) ?: return@forEach
                    val attrs = m.groupValues[1].replace(Regex("""\s+t="[^"]*""""), "")
                    val inner = m.groupValues[3]
                    if (inner.contains("<v>") || inner.contains("<is>")) return@forEach   // never replace something already in the file
                    val cell = if (v is Double) """<c r="$ref"$attrs><v>${fmt(v)}</v></c>"""
                               else """<c r="$ref"$attrs t="inlineStr"><is><t xml:space="preserve">${esc(v.toString())}</t></is></c>"""
                    xml = xml.replaceRange(m.range, cell); filled++
                }
            }
            changed[sh.path] = xml.toByteArray(Charsets.UTF_8)
        }
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z -> b.entries.forEach { (n, bytes) -> z.putNextEntry(ZipEntry(n)); z.write(changed[n] ?: bytes); z.closeEntry() } }
        outDir.mkdirs()
        val out = File(outDir, b.file.name)   // same name as the Ministry file, in the exports folder
        out.writeBytes(bos.toByteArray())
        try { writeAtomic(idsFile, ids.toString(1)) } catch (e: Exception) { }
        return out to filled
    }
}

/** Review dialog: summary per class, doubtful matches with a choice, then save the filled copy. */
@Composable
fun RaqmanaDialog(s: Store, book: Raqmana.Book, term: Int, outDir: File, idsFile: File, onDone: (String) -> Unit) {
    var tick by remember { mutableStateOf(0) }
    val doubtful = remember { book.sheets.flatMap { sh -> sh.rows.filter { it.doubtful }.map { sh to it } } }   // stays listed after a choice
    AlertDialog(onDismissRequest = { onDone("") },
        title = { Text("📄 Fill the Ministry marks file") },
        text = {
            key(tick) {
            LazyColumn(Modifier.heightIn(max = 520.dp).widthIn(min = 640.dp)) {
                item {
                    Text(book.file.name, fontWeight = FontWeight.SemiBold)
                    Text("A filled copy is saved in the exports folder; your file is not changed. Oral, Reading and Writing include the bonus. Only empty cells are filled.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                items(book.sheets) { sh ->
                    val t = if (sh.term in 1..3) sh.term else term
                    val n = sh.rows.sumOf { Raqmana.values(s, sh, t, it).size }
                    val countNote = if (sh.rows.size != sh.appCount) "  ⚠ file ${sh.rows.size} pupils, app ${sh.appCount}" else ""
                    Text("${sh.level} ${sh.group} · ${TermNames.getOrElse(t - 1) { "" }.trimEnd('.')}: ${sh.rows.count { it.learner != null }}/${sh.rows.size} pupils matched, $n cells to fill$countNote",
                        fontSize = 14.sp, color = if (countNote.isEmpty()) MaterialTheme.colorScheme.onSurface else Color(0xFFE65100))
                }
                if (doubtful.isNotEmpty()) item {
                    Spacer(Modifier.height(10.dp))
                    Text("Please check these names (not sure of the match):", fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                }
                items(doubtful) { (sh, r) ->
                    var open by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${sh.level} ${sh.group}   ${r.arName}", Modifier.weight(1f), fontSize = 14.sp)
                        Text("→ ", fontSize = 14.sp)
                        Box {
                            OutlinedButton(onClick = { open = true }) { Text(r.learner?.name ?: "(leave empty)") }
                            DropdownMenu(open, { open = false }) {
                                DropdownMenuItem(text = { Text("(leave empty)") }, onClick = { r.learner = null; r.score = 1.0; r.second = 0.0; open = false; tick++ })
                                s.classLearners(sh.level, sh.group).forEach { l ->
                                    DropdownMenuItem(text = { Text(l.name) }, onClick = {
                                        sh.rows.filter { it !== r && it.learner?.id == l.id }.forEach { it.learner = null }
                                        r.learner = l; r.score = 1.0; r.second = 0.0; open = false; tick++
                                    })
                                }
                            }
                        }
                    }
                }
            }
            }
        },
        confirmButton = {
            Button(onClick = {
                onDone(try {
                    val ids = try { JSONObject(idsFile.readText()) } catch (e: Exception) { JSONObject() }
                    val (f, n) = Raqmana.write(s, book, outDir, term, ids, idsFile)
                    "Saved ($n cells filled): " + f.absolutePath
                } catch (e: Exception) { "Could not fill the file: " + e.message })
            }) { Text("Save the filled copy") }
        },
        dismissButton = { TextButton(onClick = { onDone("") }) { Text("Cancel") } })
}
