@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.zip.ZipInputStream

// ---------- Import (docx / txt / csv / backup json) ----------
class ImportSection(val label: String, val names: List<String>, val level: String?, val group: String?)
class ImportResult(val sections: List<ImportSection>, val teacher: String?, val school: String?, val year: String?, val backup: String? = null, val workbook: WorkbookData? = null)

fun readImport(ctx: Context, uri: Uri): ImportResult {
    val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    if (bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
        val wb = readXlsx(bytes)
        if (wb != null) return ImportResult(emptyList(), null, null, null, null, wb)
        return readDocx(bytes)
    }
    val text = String(bytes, Charsets.UTF_8).trimStart('\uFEFF')
    if (text.trimStart().startsWith("{") && text.contains("\"learners\"")) return ImportResult(emptyList(), null, null, null, text)
    val names = text.lines().map { it.replace(Regex("^\\s*\\d+\\s*[.,;:)\\t-]*\\s*"), "").trim().trim(',', ';') }.filter { it.length > 1 }
    return ImportResult(listOf(ImportSection("Text list", names, null, null)), null, null, null)
}

fun readDocx(bytes: ByteArray): ImportResult {
    var xml: String? = null
    ZipInputStream(bytes.inputStream()).use { z ->
        var e = z.nextEntry
        while (e != null) {
            if (e.name == "word/document.xml") { xml = String(z.readBytes(), Charsets.UTF_8); break }
            e = z.nextEntry
        }
    }
    val x = xml ?: throw IllegalArgumentException("Please choose an Excel (.xlsx), Word (.docx), .txt or .csv file")
    val paragraphs = mutableListOf<String>()
    val tables = mutableListOf<List<List<String>>>()
    val p = Xml.newPullParser()
    p.setInput(StringReader(x))
    var depth = 0
    var tbl = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    var cell = StringBuilder()
    var para = StringBuilder()
    var ev = p.eventType
    while (ev != XmlPullParser.END_DOCUMENT) {
        if (ev == XmlPullParser.START_TAG) {
            when (p.name.substringAfter(':')) {
                "tbl" -> { depth++; if (depth == 1) tbl = mutableListOf() }
                "tr" -> { if (depth == 1) row = mutableListOf() }
                "tc" -> { if (depth == 1) cell = StringBuilder() }
                "p" -> { para = StringBuilder() }
                "t" -> { para.append(p.nextText()) }
                "br", "tab" -> { para.append(" ") }
            }
        } else if (ev == XmlPullParser.END_TAG) {
            when (p.name.substringAfter(':')) {
                "p" -> {
                    val t = para.toString().trim()
                    if (depth == 0) paragraphs.add(t)
                    else if (depth == 1 && t.isNotEmpty()) { if (cell.isNotEmpty()) cell.append(" "); cell.append(t) }
                }
                "tc" -> { if (depth == 1) row.add(cell.toString().trim()) }
                "tr" -> { if (depth == 1) tbl.add(row) }
                "tbl" -> { if (depth == 1) tables.add(tbl); depth-- }
            }
        }
        ev = p.next()
    }
    val head = (paragraphs + tables.flatMap { it.take(1).flatten() }).joinToString("\n")
    fun grab(re: String) = Regex(re, RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    val teacher = grab("Teacher\\s*:\\s*(.+)")
    val school = grab("School\\s*:\\s*(.+)")
    val year = grab("School year\\s*:\\s*(.+)")?.replace(Regex("\\s"), "")
    val lm = Regex("Level\\s*:\\s*(\\d)\\s*PS\\s*([AB])?", RegexOption.IGNORE_CASE).find(head)
    var level: String? = lm?.groupValues?.get(1)?.let { it + "PS" }
    val group = lm?.groupValues?.get(2)?.uppercase()?.takeIf { it.isNotEmpty() }
    if (level == null) level = Regex("(\\d)(?:st|nd|rd|th)\\s+Grade", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)?.let { it + "PS" }
    if (level !in Levels) level = null
    val sections = tables.mapIndexedNotNull { i, t ->
        val names = t.mapNotNull { r ->
            if (r.size >= 2 && r[0].trim().toIntOrNull() != null && r[1].isNotBlank()) r[1].replace(Regex("\\s+"), " ").trim() else null
        }
        if (names.isEmpty()) null else {
            val cn = Regex("Class N°\\s*:\\s*\\D*(\\d+)", RegexOption.IGNORE_CASE).find(t.firstOrNull()?.joinToString(" ") ?: "")?.groupValues?.get(1)
            val label = if (cn != null) "Class N° $cn" else if (level != null) level + (if (group != null) " $group" else "") else "Table ${i + 1}"
            ImportSection(label, names, level, group)
        }
    }
    return ImportResult(sections, teacher, school, year)
}

@Composable
fun ImportDialog(res: ImportResult, defLevel: String, defGroup: String,
                 onConfirm: (List<Triple<List<String>, String, String>>, Boolean) -> Unit, onClose: () -> Unit) {
    val sel = remember { mutableStateListOf<Boolean>().apply { res.sections.forEach { add(true) } } }
    val lv = remember { mutableStateListOf<String>().apply { res.sections.forEach { add(it.level ?: defLevel) } } }
    val gr = remember {
        mutableStateListOf<String>().apply {
            res.sections.forEachIndexed { i, s -> add(s.group ?: if (res.sections.size > 1) Groups.getOrElse(i) { defGroup } else defGroup) }
        }
    }
    var header by remember { mutableStateOf(true) }
    val hasHeader = res.teacher != null || res.school != null || res.year != null
    AlertDialog(onDismissRequest = onClose, title = { Text("Import learners") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                res.sections.forEachIndexed { i, sec ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(sel[i], { sel[i] = it })
                        Text("${sec.label} — ${sec.names.size} names", fontWeight = FontWeight.Bold)
                    }
                    Row {
                        Levels.forEach { FilterChip(lv[i] == it, { lv[i] = it }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Groups.forEach { FilterChip(gr[i] == it, { gr[i] = it }, { Text("Group $it") }, modifier = Modifier.padding(end = 6.dp)) }
                    }
                    Text(sec.names.take(3).joinToString(", ") + (if (sec.names.size > 3) ", …" else ""), fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                }
                if (hasHeader) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(header, { header = it })
                    Text("Also set header: " + listOfNotNull(res.teacher, res.school, res.year).joinToString(" · "))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(res.sections.indices.filter { sel[it] }.map { Triple(res.sections[it].names, lv[it], gr[it]) }, header && hasHeader)
            }) { Text("Import") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

