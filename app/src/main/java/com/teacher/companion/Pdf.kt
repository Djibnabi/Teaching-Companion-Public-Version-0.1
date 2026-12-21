package com.teacher.companion

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import java.io.ByteArrayOutputStream

private fun finish(doc: PdfDocument): ByteArray {
    val bos = ByteArrayOutputStream()
    doc.writeTo(bos); doc.close()
    return bos.toByteArray()
}

/** Assessment grid, one set of pages per term in [terms]. */
fun exportPdf(ctx: Context, s: Store, level: String, group: String, terms: List<Int>): String {
    val list = s.classLearners(level, group)
    val doc = PdfDocument()
    val pages = maxOf(1, (list.size + 24) / 25)
    var no = 1
    for (term in terms) for (si in skillsFor(level).indices) for (p in 0 until pages) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, no++).create())
        drawGrid(page.canvas, s, list, si, p, level, group, term)
        doc.finishPage(page)
    }
    val tag = if (terms.size == 1) "_Term${terms[0]}" else "_AllTerms"
    return saveToDownloads(ctx, "Grids_${level}_Group${group}$tag.pdf", "application/pdf", finish(doc))
}

fun exportNotebookPdf(ctx: Context, s: Store, level: String, group: String, term: Int): String {
    val list = s.classLearners(level, group)
    val doc = PdfDocument()
    val pages = maxOf(1, (list.size + 31) / 32)
    for (p in 0 until pages) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, p + 1).create())
        drawNotebook(page.canvas, s, list, p, level, group, term)
        doc.finishPage(page)
    }
    return saveToDownloads(ctx, "MarksNotebook_${level}_Group${group}_Term$term.pdf", "application/pdf", finish(doc))
}

/** Marks notebook of every class of the current school in one PDF. */
fun exportNotebookPdfAll(ctx: Context, s: Store, term: Int): String {
    val doc = PdfDocument(); var no = 1
    allClasses(s).forEach { (lv, g) ->
        val list = s.classLearners(lv, g)
        for (p in 0 until maxOf(1, (list.size + 31) / 32)) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, no++).create())
            drawNotebook(page.canvas, s, list, p, lv, g, term); doc.finishPage(page)
        }
    }
    return saveToDownloads(ctx, "MarksNotebook_AllClasses_Term$term.pdf", "application/pdf", finish(doc))
}

/** Assessment grids of every class of the current school in one PDF. */
fun exportPdfAll(ctx: Context, s: Store, term: Int): String {
    val doc = PdfDocument(); var no = 1
    allClasses(s).forEach { (lv, g) ->
        val list = s.classLearners(lv, g)
        for (si in skillsFor(lv).indices) for (p in 0 until maxOf(1, (list.size + 24) / 25)) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, no++).create())
            drawGrid(page.canvas, s, list, si, p, lv, g, term); doc.finishPage(page)
        }
    }
    return saveToDownloads(ctx, "Grids_AllClasses_Term$term.pdf", "application/pdf", finish(doc))
}

/** End-of-year card(s): one page per learner, all three terms combined. [only] = a single learner. */
fun exportYearCards(ctx: Context, s: Store, level: String, group: String, only: Learner? = null): String {
    val list = if (only != null) listOf(only) else s.classLearners(level, group)
    if (list.isEmpty()) throw IllegalStateException("No learners in this class")
    val doc = PdfDocument()
    list.forEachIndexed { i, l ->
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
        drawYearCard(page.canvas, s, l)
        doc.finishPage(page)
    }
    val name = if (only != null) "EndOfYearCard_" + only.name.replace(Regex("[^A-Za-z0-9]+"), "_") else "EndOfYearCards_${level}_Group$group"
    return saveToDownloads(ctx, "$name.pdf", "application/pdf", finish(doc))
}

fun drawWrapped(c: android.graphics.Canvas, text: String, x: Float, y: Float, w: Float, p: Paint, lh: Float, maxLines: Int) {
    var line = ""; var yy = y; var n = 0
    for (word in text.split(" ")) {
        val test = if (line.isEmpty()) word else "$line $word"
        if (line.isEmpty() || p.measureText(test) <= w) line = test
        else { c.drawText(line, x, yy, p); yy += lh; line = word; n++; if (n >= maxLines) return }
    }
    if (line.isNotEmpty() && n < maxLines) c.drawText(line, x, yy, p)
}

fun drawGrid(c: android.graphics.Canvas, s: Store, list: List<Learner>, si: Int, page: Int, level: String, group: String, term: Int) {
    val sk = skillsFor(level)[si]
    val W = 842f; val mx = 24f
    val ln = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.7f }
    val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 8f }
    val bd = Paint(tx).apply { typeface = Typeface.DEFAULT_BOLD }
    val ctr = Paint(bd).apply { textAlign = Paint.Align.CENTER }
    val rgt = Paint(bd).apply { textAlign = Paint.Align.RIGHT }
    fun rect(x: Float, y: Float, w: Float, h: Float) = c.drawRect(x, y, x + w, y + h, ln)

    c.drawText("People’s Democratic Republic of Algeria", W / 2, 30f, ctr.apply { textSize = 10f })
    c.drawText("Ministry of National Education", W / 2, 43f, ctr)
    c.drawText("Education Directorate of: ${s.directorate}", mx, 58f, bd.apply { textSize = 9f })
    c.drawText("$level: Group $group.", W - mx, 58f, rgt.apply { textSize = 9f })
    c.drawText("School: ${s.school}", mx, 71f, bd)
    c.drawText("Academic Year: ${s.year}", W - mx, 71f, rgt)
    c.drawText("Assessment of the Learning Outcomes Grid — ${TermNames[term - 1].trimEnd('.')}", W / 2, 86f, ctr)

    val tw = W - 2 * mx; val nW = 28f; val nameW = 170f
    val cols = sk.criteria.size * 4
    val cw = (tw - nW - nameW) / cols
    val hdrH = if (sk.criteria.size > 7) 92f else 52f
    val xr = mx + nW + nameW
    var y = 94f
    bd.textSize = 8f; ctr.textSize = 8f

    rect(mx, y, tw, 16f); c.drawText("0${si + 1}: ${sk.name}", mx + 4, y + 11, bd); y += 16f

    Keys.forEachIndexed { k, (letter, desc) ->
        rect(mx, y + 13 * k, nW, 13f); c.drawText(letter, mx + nW / 2, y + 13 * k + 10, ctr)
        rect(mx + nW, y + 13 * k, nameW, 13f); c.drawText(desc, mx + nW + 4, y + 13 * k + 10, bd)
    }
    sk.criteria.forEachIndexed { i, crit ->
        val x = xr + i * 4 * cw
        rect(x, y, 4 * cw, hdrH)
        drawWrapped(c, crit, x + 3, y + 10, 4 * cw - 6, bd.apply { textSize = if (sk.criteria.size > 7) 6f else 7.5f }, if (sk.criteria.size > 7) 7.2f else 9.5f, if (sk.criteria.size > 7) 12 else 5)
    }
    bd.textSize = 8f
    y += hdrH

    rect(mx, y, nW, 15f); c.drawText("N°", mx + nW / 2, y + 11, ctr)
    rect(mx + nW, y, nameW, 15f); c.drawText("Learner’s Full Name", mx + nW + nameW / 2, y + 11, ctr)
    for (i in 0 until cols) {
        rect(xr + i * cw, y, cw, 15f); c.drawText("ABCD"[i % 4].toString(), xr + i * cw + cw / 2, y + 11, ctr)
    }
    y += 15f

    for (r in 0 until 25) {
        val idx = page * 25 + r
        val ry = y + r * 14f
        rect(mx, ry, nW, 14f); c.drawText("%02d".format(idx + 1), mx + nW / 2, ry + 10, ctr)
        rect(mx + nW, ry, nameW, 14f)
        val l = list.getOrNull(idx)
        if (l != null) {
            var nm = l.name
            while (nm.length > 1 && tx.measureText(nm) > nameW - 6) nm = nm.dropLast(1)
            c.drawText(nm, mx + nW + 3, ry + 10, tx)
        }
        for (i in 0 until cols) {
            rect(xr + i * cw, ry, cw, 14f)
            if (l != null) {
                val m = s.marks[s.key(l.id, term, si, i / 4)]
                if (m != null && m == "ABCD"[i % 4].toString()) c.drawText("X", xr + i * cw + cw / 2, ry + 10, ctr)
            }
        }
    }
    val fy = y + 25 * 14f + 18f
    c.drawText("The Teacher: ${s.teacher}", mx, fy, bd)
    c.drawText("The Headmaster:", W / 2 - 50, fy, bd)
    c.drawText("The Inspector:", W - mx, fy, rgt)
}

fun drawNotebook(c: android.graphics.Canvas, s: Store, list: List<Learner>, page: Int, level: String, group: String, term: Int) {
    val W = 595f; val mx = 24f
    val ln = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.7f }
    val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 8f }
    val bd = Paint(tx).apply { typeface = Typeface.DEFAULT_BOLD }
    val ctr = Paint(tx).apply { textAlign = Paint.Align.CENTER }
    val ctrB = Paint(bd).apply { textAlign = Paint.Align.CENTER }
    val rgt = Paint(bd).apply { textAlign = Paint.Align.RIGHT }

    c.drawText("Marks Grid", mx, 36f, bd.apply { textSize = 11f })
    c.drawText("Term: ${TermNames[term - 1]}   Level: $level - Group $group   Academic year: ${s.year}", mx + 72, 36f, tx.apply { textSize = 9f })
    tx.textSize = 8f; ctr.textSize = 8f

    // N°, name, bonus, oral, reading, writing, exam, result, remark  (total 547)
    val w = floatArrayOf(24f, 146f, 48f, 42f, 40f, 40f, 40f, 45f, 122f)
    val heads = listOf("N°", "Learner’s full name", "Bonus", "Oral Comp. & Prod. (10)", "Reading (10)", "Writing (10)", "Exam (10)", "Result (10)", "Remark")
    var y = 46f
    var x = mx
    bd.textSize = 7.5f
    heads.forEachIndexed { i, h ->
        c.drawRect(x, y, x + w[i], y + 34f, ln)
        drawWrapped(c, h, x + 3, y + 12, w[i] - 6, bd, 9f, 3)
        x += w[i]
    }
    y += 34f
    val fields = listOf("0", "1", "2", "3")
    for (r in 0 until 32) {
        val idx = page * 32 + r
        val l = list.getOrNull(idx)
        val ry = y + r * 15.5f
        x = mx
        for (i in w.indices) { c.drawRect(x, ry, x + w[i], ry + 15.5f, ln); x += w[i] }
        c.drawText("%02d".format(idx + 1), mx + 3, ry + 11, tx)
        if (l != null) {
            var nx = mx + w[0] + 2
            if (l.gender == "M" || l.gender == "F") drawGenderPdf(c, l.gender == "F", nx, ry + 1.5f, 12f)
            nx += 14f
            var nm = l.name
            while (nm.length > 1 && tx.measureText(nm) > w[1] - 20 - 36f) nm = nm.dropLast(1)
            c.drawText(nm, nx, ry + 11, tx)
            drawStarsPdf(c, s.stars(l.id, term), mx + w[0] + w[1] - 37f, ry + 2.5f, 7f)

            var vx = mx + w[0] + w[1]
            val b = s.bonus(l.id, term)
            if (b != 0) {
                val tgt = when (s.bonusTarget(l.id, term)) { "1" -> "R"; "2" -> "W"; else -> "O" }
                c.drawText((if (b > 0) "+$b" else "$b") + " " + tgt, vx + w[2] / 2, ry + 11, ctr)
            }
            vx += w[2]
            fields.forEachIndexed { k, f ->
                val v = s.nget(l.id, term, f)
                if (v.isNotEmpty()) c.drawText(v, vx + w[3 + k] / 2, ry + 11, ctr)
                else if (f == "3" && s.examAbsence(l.id, term).isNotEmpty()) {
                    val ap = Paint(ctr); ap.textSize = 6f
                    c.drawText(if (s.examAbsence(l.id, term) == "j") "Justified abs." else "Unjustified abs.", vx + w[3 + k] / 2, ry + 10, ap)
                }
                vx += w[3 + k]
            }
            s.result(l.id, term)?.let { c.drawText("%.2f".format(it), vx + w[7] / 2, ry + 11, ctrB) }
            vx += w[7]
            val code = s.remark(l.id, term)
            if (code.isNotEmpty()) {
                val rp = Paint(tx)
                rp.textSize = 7f
                val rm = remarkText(code, l.gender)
                while (rp.textSize > 4.5f && rp.measureText(rm) > w[8] - 5) rp.textSize -= 0.25f
                c.drawText(rm, vx + 3, ry + 11, rp)
            }
        }
    }
    val fy = y + 32 * 15.5f + 24f
    val f = list.count { it.gender == "F" }
    val m = list.count { it.gender == "M" }
    val sp = s.successPct(list, term)?.let { "%.0f".format(it) } ?: "......"
    c.drawText("Class Statistics: Learners total number: ${list.size} - Females: $f - Males: $m - Success percentage: $sp %", mx, fy, tx)
    c.drawText("Bonus: O = oral, R = reading, W = writing.   Result = ((oral + reading + writing) / 3 + exam) / 2", mx, fy + 14, tx.apply { textSize = 7f })
    c.drawText("Headmaster’s Signature and Approval", W - mx, fy + 40, rgt.apply { textSize = 8f })
}

fun drawYearCard(c: android.graphics.Canvas, s: Store, l: Learner) {
    val W = 595f; val mx = 36f
    val ln = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.7f }
    val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 9f }
    val bd = Paint(tx).apply { typeface = Typeface.DEFAULT_BOLD }
    val ctr = Paint(tx).apply { textAlign = Paint.Align.CENTER }
    val ctrB = Paint(bd).apply { textAlign = Paint.Align.CENTER }
    val rgt = Paint(bd).apply { textAlign = Paint.Align.RIGHT }
    val fill = Paint().apply { style = Paint.Style.FILL }
    val tc = TermColors.map { it.toArgb() }
    val goldC = Gold.toArgb()

    var y = 40f
    c.drawText("People’s Democratic Republic of Algeria", W / 2, y, ctrB.apply { textSize = 10f }); y += 13f
    c.drawText("Ministry of National Education", W / 2, y, ctrB); y += 18f
    c.drawText("Education Directorate of: ${s.directorate}", mx, y, bd)
    c.drawText("${l.level}: Group ${l.group}.", W - mx, y, rgt); y += 13f
    c.drawText("School: ${s.school}", mx, y, bd)
    c.drawText("Academic Year: ${s.year}", W - mx, y, rgt); y += 28f

    c.drawText("End-of-Year Learner Card", W / 2, y, ctrB.apply { textSize = 15f }); y += 28f
    var nx = mx
    if (l.gender == "M" || l.gender == "F") { drawGenderPdf(c, l.gender == "F", nx, y - 13f, 18f); nx += 24f }
    c.drawText(l.name, nx, y, bd.apply { textSize = 13f }); y += 26f
    bd.textSize = 9f; ctrB.textSize = 9f

    val labelW = 190f
    val colW = (W - 2 * mx - labelW) / 4f
    val heads = listOf("Term 1", "Term 2", "Term 3", "Year")

    fun table(title: String, rows: List<List<String>>, boldLast: Boolean) {
        c.drawText(title, mx, y, bd); y += 5f
        c.drawRect(mx, y, mx + labelW, y + 16f, ln)
        heads.forEachIndexed { i, h ->
            val x = mx + labelW + i * colW
            fill.color = if (i < 3) tc[i] else goldC
            c.drawRect(x, y, x + colW, y + 16f, fill)
            c.drawRect(x, y, x + colW, y + 16f, ln)
            c.drawText(h, x + colW / 2, y + 11.5f, ctrB)
        }
        y += 16f
        rows.forEachIndexed { r, row ->
            val bold = boldLast && r == rows.size - 1
            c.drawRect(mx, y, mx + labelW, y + 16f, ln)
            c.drawText(row[0], mx + 4, y + 11.5f, if (bold) bd else tx)
            for (i in 1..4) {
                val x = mx + labelW + (i - 1) * colW
                c.drawRect(x, y, x + colW, y + 16f, ln)
                c.drawText(row[i], x + colW / 2, y + 11.5f, if (bold) ctrB else ctr)
            }
            y += 16f
        }
        y += 16f
    }

    val gridRows = s.skillsOf(l.id).indices.map { si ->
        listOf(s.skillsOf(l.id)[si].name) + (1..3).map { s.skillRating(l.id, it, si)?.toString() ?: "–" } + (s.yearSkill(l.id, si)?.toString() ?: "–")
    } + listOf(listOf("Overall") + (1..3).map { s.overall(l.id, it)?.toString() ?: "–" } + (s.yearOverall(l.id)?.toString() ?: "–"))
    table("Assessment grid (out of 100)", gridRows, true)

    val noteRows = listOf("0" to "Oral", "1" to "Reading", "2" to "Writing", "3" to "Exam").map { (f, name) ->
        listOf(name) + (1..3).map { t -> (if (f == "3") s.mark(l.id, t, f) else s.adjusted(l.id, t, f))?.let { fmtMark(it) } ?: "–" } +
            (s.yearComponent(l.id, f)?.let { "%.2f".format(it) } ?: "–")
    } + listOf(listOf("Result") + (1..3).map { s.result(l.id, it)?.let { r -> "%.2f".format(r) } ?: "–" } + (s.yearResult(l.id)?.let { "%.2f".format(it) } ?: "–"))
    table("Marks notebook (out of 10)", noteRows, true)

    // coloured bars: one per term for every skill, the year average in gold
    c.drawText("Progress by skill", mx, y, bd); y += 8f
    val barMax = W - 2 * mx - labelW - 40f
    s.skillsOf(l.id).indices.forEach { si ->
        c.drawText(s.skillsOf(l.id)[si].name, mx + 4, y + 17f, tx)
        val vals = (1..3).map { s.skillRating(l.id, it, si) } + s.yearSkill(l.id, si)
        vals.forEachIndexed { i, v ->
            val by = y + i * 8.5f
            fill.color = if (i < 3) tc[i] else goldC
            val bw = (v ?: 0) / 100f * barMax
            if (bw > 0f) c.drawRect(mx + labelW, by, mx + labelW + bw, by + 6.5f, fill)
            c.drawText(v?.toString() ?: "–", mx + labelW + bw + 4f, by + 6.5f, Paint(tx).apply { textSize = 7f })
        }
        y += 4 * 8.5f + 6f
    }
    y += 10f

    c.drawText("Remarks", mx, y, bd); y += 14f
    (1..3).forEach { t ->
        fill.color = tc[t - 1]
        c.drawRect(mx, y - 8f, mx + 8f, y, fill)
        val code = s.remark(l.id, t)
        c.drawText(TermNames[t - 1].trimEnd('.') + ":  " + (if (code.isEmpty()) "–" else remarkText(code, l.gender)), mx + 14f, y, tx)
        y += 14f
    }

    val fy = 800f
    c.drawText("The Teacher: ${s.teacher}", mx, fy, bd)
    c.drawText("The Headmaster:", W / 2 - 40f, fy, bd)
}

// ---------------- monthly attendance sheet (for the school office) ----------------
/** One A4 landscape page per 30 learners: a column for every school day of the month (Sunday–Thursday, no holidays),
 *  "A" = absent, "L" = late (time underneath), and the totals of the month. */
fun exportAttendanceMonth(ctx: Context, s: Store, level: String, group: String, month: java.time.YearMonth): String {
    val list = s.classLearners(level, group)
    if (list.isEmpty()) throw IllegalStateException("No learners in this class")
    val first = month.atDay(1); val last = month.atEndOfMonth()
    val offs = s.dayMarks(first, last).filter { it.kind == "off" }
    val days = generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
        .filter { ttDay(it) <= 5 && offs.none { m -> it in m } }.toList()
    fun ad(l: Learner) = (1..3).flatMap { t -> s.nget(l.id, t, "ad").split(",").map { it.trim() } }.toSet()
    fun ld(l: Learner) = (1..3).flatMap { t -> s.nget(l.id, t, "ld").split(",").map { it.trim() } }.filter { it.length >= 16 }.associate { it.substring(0, 10) to it.substring(11) }
    val doc = PdfDocument()
    val per = 30
    val pages = maxOf(1, (list.size + per - 1) / per)
    for (p in 0 until pages) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, p + 1).create())
        val c = page.canvas
        val ln = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 8f }
        val bd = Paint(tx).apply { typeface = Typeface.DEFAULT_BOLD }
        val ctr = Paint(tx).apply { textAlign = Paint.Align.CENTER }
        val ctrB = Paint(bd).apply { textAlign = Paint.Align.CENTER }
        val shade = Paint().apply { color = androidx.compose.ui.graphics.Color(0xFFFFCDD2).toArgb(); style = Paint.Style.FILL }
        val shadeL = Paint().apply { color = androidx.compose.ui.graphics.Color(0xFFFFE0B2).toArgb(); style = Paint.Style.FILL }
        val mx = 24f
        val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + month.year
        c.drawText("Monthly attendance — $monthName", mx, 32f, Paint(bd).apply { textSize = 13f })
        c.drawText("${s.school}   ·   Level: $level - Group $group   ·   Academic year: ${s.year}   ·   Teacher: ${s.teacher}", mx, 47f, Paint(tx).apply { textSize = 9f })
        val wNo = 20f; val wName = 150f; val wTot = 30f
        val dayW = ((842f - 2 * mx - wNo - wName - 2 * wTot) / maxOf(1, days.size)).coerceAtMost(26f)
        var y = 58f
        val hh = 24f
        var x = mx
        c.drawRect(x, y, x + wNo, y + hh, ln); c.drawText("N°", x + 4, y + 15, bd); x += wNo
        c.drawRect(x, y, x + wName, y + hh, ln); c.drawText("Learner’s full name", x + 4, y + 15, bd); x += wName
        days.forEach { d ->
            c.drawRect(x, y, x + dayW, y + hh, ln)
            c.drawText(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH).take(2), x + dayW / 2, y + 10, Paint(ctr).apply { textSize = 6.5f })
            c.drawText("${d.dayOfMonth}", x + dayW / 2, y + 20, ctrB)
            x += dayW
        }
        c.drawRect(x, y, x + wTot, y + hh, ln); c.drawText("Abs.", x + wTot / 2, y + 15, ctrB); x += wTot
        c.drawRect(x, y, x + wTot, y + hh, ln); c.drawText("Late", x + wTot / 2, y + 15, ctrB)
        y += hh
        val rh = 15.5f
        for (r in 0 until per) {
            val idx = p * per + r
            val l = list.getOrNull(idx) ?: break
            val a = ad(l); val late = ld(l)
            x = mx
            c.drawRect(x, y, x + wNo, y + rh, ln); c.drawText("%02d".format(idx + 1), x + 4, y + 11, tx); x += wNo
            c.drawRect(x, y, x + wName, y + rh, ln)
            var nm = l.name; while (nm.length > 1 && tx.measureText(nm) > wName - 8) nm = nm.dropLast(1)
            c.drawText(nm, x + 4, y + 11, tx); x += wName
            var na = 0; var nl = 0
            days.forEach { d ->
                val k = d.toString()
                when {
                    k in a -> { c.drawRect(x, y, x + dayW, y + rh, shade); c.drawText("A", x + dayW / 2, y + 11, ctrB); na++ }
                    late[k] != null -> { c.drawRect(x, y, x + dayW, y + rh, shadeL); c.drawText("L", x + dayW / 2, y + 7.5f, Paint(ctrB).apply { textSize = 6.5f }); c.drawText(late[k]!!, x + dayW / 2, y + 13.5f, Paint(ctr).apply { textSize = 5f }); nl++ }
                }
                c.drawRect(x, y, x + dayW, y + rh, ln)
                x += dayW
            }
            c.drawRect(x, y, x + wTot, y + rh, ln); if (na > 0) c.drawText("$na", x + wTot / 2, y + 11, ctrB); x += wTot
            c.drawRect(x, y, x + wTot, y + rh, ln); if (nl > 0) c.drawText("$nl", x + wTot / 2, y + 11, ctrB)
            y += rh
        }
        c.drawText("A = absent   ·   L = late (arrival time underneath)   ·   Only school days (Sunday to Thursday, holidays left out).", mx, y + 16, Paint(tx).apply { textSize = 7.5f })
        c.drawText("Teacher’s signature", 842f - mx, y + 40, Paint(bd).apply { textAlign = Paint.Align.RIGHT; textSize = 9f })
        doc.finishPage(page)
    }
    return saveToDownloads(ctx, "Attendance_${level}_Group${group}_${month}.pdf", "application/pdf", finish(doc))
}

// ---------------- the timetable of one week ----------------
/** The week Sunday–Thursday on one A4 landscape page; changes of that week in amber, no-school days in green. */
fun exportWeekPdf(ctx: Context, s: Store, week: java.time.LocalDate): String {
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, 1).create())
    val c = page.canvas
    fun fill(col: Long) = Paint().apply { color = androidx.compose.ui.graphics.Color(col).toArgb(); style = Paint.Style.FILL }
    val ln = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 0.6f }
    val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 10f }
    val bd = Paint(tx).apply { typeface = Typeface.DEFAULT_BOLD }
    val mx = 24f
    val fd = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM", java.util.Locale.ENGLISH)
    val end = week.plusDays(4)
    c.drawText("My timetable — week of ${week.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH))}", mx, 34f, Paint(bd).apply { textSize = 15f })
    c.drawText("${s.teacher}   ·   ${s.year}", mx, 50f, Paint(tx).apply { textSize = 9f })
    val marks = s.dayMarks(week, end)
    val changes = s.ttChanges()
    val colW = (842f - 2 * mx) / 5f
    val top = 62f
    for (i in 0..4) {
        val dd = week.plusDays(i.toLong())
        val x = mx + i * colW
        c.drawRect(x, top, x + colW, top + 24f, fill(0xFF0B6B57))
        c.drawText(dd.format(fd), x + 6, top + 16, Paint(bd).apply { color = android.graphics.Color.WHITE; textSize = 11f })
        c.drawRect(x, top, x + colW, 560f, ln)
        var y = top + 34f
        val off = marks.firstOrNull { it.kind == "off" && dd in it }
        if (off != null) {
            c.drawRect(x + 4, y - 10, x + colW - 4, y + 14, fill(0xFFC8E6C9))
            c.drawText("No school: " + off.title.take(28), x + 8, y + 5, bd)
            continue
        }
        if (marks.any { it.kind == "ramadan" && dd in it }) { c.drawText("☾ Ramadan hours", x + 6, y, Paint(tx).apply { textSize = 8f }); y += 14f }
        s.lessonsOn(dd).forEach { l ->
            c.drawRect(x + 4, y - 10, x + colW - 4, y + 22, if (l.changed) fill(0xFFFFE0B2) else fill(0xFFE3F2FD))
            c.drawRect(x + 4, y - 10, x + colW - 4, y + 22, ln)
            c.drawText("${hm(l.start)}–${hm(l.end)}", x + 8, y + 3, bd)
            c.drawText("${l.level} Group ${l.group}" + (s.schools.firstOrNull { it.id == l.school }?.name?.let { if (s.schools.size > 1) " · " + it.take(16) else "" } ?: "") +
                if (l.changed) "  (this week)" else "", x + 8, y + 16, Paint(tx).apply { textSize = 9f })
            y += 38f
        }
        changes.filter { it.date == dd && it.newDate != dd }.forEach { ch ->
            c.drawText("✗ ${ch.level} ${ch.group}: " + (if (ch.newDate == null) "no lesson this week" else "moved to " + ch.newDate.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH))),
                x + 8, y, Paint(tx).apply { textSize = 8.5f; color = androidx.compose.ui.graphics.Color(0xFF8D6E63).toArgb() })
            y += 14f
        }
    }
    c.drawText("Blue = usual lesson   ·   Amber = changed for this week only   ·   Green = no school", mx, 578f, Paint(tx).apply { textSize = 8f })
    doc.finishPage(page)
    return saveToDownloads(ctx, "Timetable_week_${week}.pdf", "application/pdf", finish(doc))
}
