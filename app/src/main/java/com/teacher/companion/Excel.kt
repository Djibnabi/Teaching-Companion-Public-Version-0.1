package com.teacher.companion

import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.floor

// =====================  tiny .xlsx writer  =====================
class XCell(val text: String? = null, val num: Double? = null, val formula: String? = null, val style: Int = 0, val cached: Double? = null)
class XSheet(val name: String, val rows: List<List<XCell?>>, val widths: List<Double>, val freezeCols: Int, val extra: String, val chart: XChart? = null, val fitWide: Boolean = false, val rtl: Boolean = false)
/** A pie chart drawn by Excel: labels and values are cell ranges like "A5:A9" on the same sheet, one colour (RRGGBB) per slice. */
class XChart(val title: String, val labels: String, val values: String, val colors: List<String>, val col: Int, val row: Int, val toCol: Int, val toRow: Int)

private fun colName(i0: Int): String {
    var i = i0 + 1
    val sb = StringBuilder()
    while (i > 0) { val r = (i - 1) % 26; sb.insert(0, 'A' + r); i = (i - 1) / 26 }
    return sb.toString()
}

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun numStr(d: Double) = if (d == floor(d) && Math.abs(d) < 1e9) d.toLong().toString() else d.toString()

private fun sheetXml(sh: XSheet): String {
    val o = StringBuilder()
    o.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
    if (sh.fitWide) o.append("""<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>""")
    o.append("""<sheetViews><sheetView workbookViewId="0"${if (sh.rtl) " rightToLeft=\"1\"" else ""}>""")
    if (sh.freezeCols > 0) {
        o.append("""<pane xSplit="${sh.freezeCols}" ySplit="1" topLeftCell="${colName(sh.freezeCols)}2" activePane="bottomRight" state="frozen"/>""")
    }
    o.append("""</sheetView></sheetViews><sheetFormatPr defaultRowHeight="15"/><cols>""")
    sh.widths.forEachIndexed { i, w -> o.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
    o.append("</cols><sheetData>")
    sh.rows.forEachIndexed { r0, row ->
        val r = r0 + 1
        o.append("""<row r="$r">""")
        row.forEachIndexed { c, cell ->
            if (cell != null) {
                val ref = colName(c) + r
                when {
                    cell.formula != null -> {
                        if (cell.cached == null) o.append("""<c r="$ref" s="${cell.style}" t="str"><f>${esc(cell.formula)}</f><v></v></c>""")
                        else o.append("""<c r="$ref" s="${cell.style}"><f>${esc(cell.formula)}</f><v>${numStr(cell.cached)}</v></c>""")
                    }
                    cell.num != null -> o.append("""<c r="$ref" s="${cell.style}"><v>${numStr(cell.num)}</v></c>""")
                    cell.text != null -> o.append("""<c r="$ref" s="${cell.style}" t="inlineStr"><is><t xml:space="preserve">${esc(cell.text)}</t></is></c>""")
                    else -> o.append("""<c r="$ref" s="${cell.style}"/>""")
                }
            }
        }
        o.append("</row>")
    }
    o.append("</sheetData>").append(sh.extra)
    if (sh.fitWide) o.append("""<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/><pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>""")
    if (sh.chart != null) o.append("""<drawing r:id="rId1"/>""")
    o.append("</worksheet>")
    return o.toString()
}

private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font><font><sz val="9"/><color rgb="FF808080"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFD9E1F2"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFBFBFBF"/></left><right style="thin"><color rgb="FFBFBFBF"/></right><top style="thin"><color rgb="FFBFBFBF"/></top><bottom style="thin"><color rgb="FFBFBFBF"/></bottom><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/><xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles><dxfs count="5"><dxf><font><color rgb="FF9C0006"/></font><fill><patternFill><bgColor rgb="FFFFC7CE"/></patternFill></fill></dxf><dxf><font><color rgb="FF1B5E20"/></font><fill><patternFill><bgColor rgb="FFC8E6C9"/></patternFill></fill></dxf><dxf><font><color rgb="FF0D47A1"/></font><fill><patternFill><bgColor rgb="FFBBDEFB"/></patternFill></fill></dxf><dxf><font><color rgb="FFE65100"/></font><fill><patternFill><bgColor rgb="FFFFE0B2"/></patternFill></fill></dxf><dxf><font><color rgb="FFB71C1C"/></font><fill><patternFill><bgColor rgb="FFFFCDD2"/></patternFill></fill></dxf></dxfs></styleSheet>"""

fun writeXlsx(sheets: List<XSheet>): ByteArray {
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { z ->
        fun put(name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray(Charsets.UTF_8)); z.closeEntry() }
        val ct = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        sheets.indices.forEach { i -> ct.append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""") }
        sheets.forEachIndexed { i, sh -> if (sh.chart != null) ct.append("""<Override PartName="/xl/drawings/drawing${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/><Override PartName="/xl/charts/chart${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>""") }
        ct.append("</Types>")
        put("[Content_Types].xml", ct.toString())
        put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        val wb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        val rel = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        sheets.forEachIndexed { i, sh ->
            wb.append("""<sheet name="${esc(sh.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
            rel.append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
        }
        rel.append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
        wb.append("""</sheets><calcPr fullCalcOnLoad="1"/></workbook>""")
        put("xl/workbook.xml", wb.toString())
        put("xl/_rels/workbook.xml.rels", rel.toString())
        put("xl/styles.xml", STYLES)
        sheets.forEachIndexed { i, sh ->
            put("xl/worksheets/sheet${i + 1}.xml", sheetXml(sh))
            val ch = sh.chart ?: return@forEachIndexed
            val n = i + 1
            put("xl/worksheets/_rels/sheet$n.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing$n.xml"/></Relationships>""")
            put("xl/drawings/drawing$n.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><xdr:twoCellAnchor><xdr:from><xdr:col>${ch.col}</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>${ch.row}</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:to><xdr:col>${ch.toCol}</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>${ch.toRow}</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:to><xdr:graphicFrame macro=""><xdr:nvGraphicFramePr><xdr:cNvPr id="2" name="Chart $n"/><xdr:cNvGraphicFramePr/></xdr:nvGraphicFramePr><xdr:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/></xdr:xfrm><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/chart"><c:chart xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" r:id="rId1"/></a:graphicData></a:graphic></xdr:graphicFrame><xdr:clientData/></xdr:twoCellAnchor></xdr:wsDr>""")
            put("xl/drawings/_rels/drawing$n.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/chart" Target="../charts/chart$n.xml"/></Relationships>""")
            put("xl/charts/chart$n.xml", pieChartXml(sh.name, ch))
        }
    }
    return bos.toByteArray()
}

private fun pieChartXml(sheet: String, ch: XChart): String {
    val q = "'" + sheet.replace("'", "''") + "'!"
    fun abs(r: String) = r.split(":").joinToString(":") { Regex("([A-Z]+)(\\d+)").replace(it) { m -> "\$" + m.groupValues[1] + "\$" + m.groupValues[2] } }
    val pts = ch.colors.mapIndexed { i, c -> """<c:dPt><c:idx val="$i"/><c:bubble3D val="0"/><c:spPr><a:solidFill><a:srgbClr val="$c"/></a:solidFill><a:ln><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:ln></c:spPr></c:dPt>""" }.joinToString("")
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><c:chartSpace xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><c:chart><c:title><c:tx><c:rich><a:bodyPr/><a:p><a:pPr><a:defRPr sz="1200" b="1"/></a:pPr><a:r><a:rPr lang="en-US" sz="1200" b="1"/><a:t>${esc(ch.title)}</a:t></a:r></a:p></c:rich></c:tx><c:overlay val="0"/></c:title><c:autoTitleDeleted val="0"/><c:plotArea><c:layout/><c:pieChart><c:varyColors val="1"/><c:ser><c:idx val="0"/><c:order val="0"/>$pts<c:dLbls><c:numFmt formatCode="0%" sourceLinked="0"/><c:spPr><a:noFill/><a:ln><a:noFill/></a:ln></c:spPr><c:txPr><a:bodyPr/><a:p><a:pPr><a:defRPr sz="1000" b="1"><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:defRPr></a:pPr><a:endParaRPr lang="en-US"/></a:p></c:txPr><c:showLegendKey val="0"/><c:showVal val="0"/><c:showCatName val="0"/><c:showSerName val="0"/><c:showPercent val="1"/><c:showBubbleSize val="0"/><c:showLeaderLines val="0"/></c:dLbls><c:cat><c:strRef><c:f>${esc(q + abs(ch.labels))}</c:f></c:strRef></c:cat><c:val><c:numRef><c:f>${esc(q + abs(ch.values))}</c:f></c:numRef></c:val></c:ser><c:firstSliceAng val="0"/></c:pieChart></c:plotArea><c:legend><c:legendPos val="r"/><c:overlay val="0"/></c:legend><c:plotVisOnly val="1"/></c:chart></c:chartSpace>"""
}

// =====================  the class workbook  =====================
private fun shortSkill(name: String) = when (name) {
    "Oral Interaction" -> "Oral"; "Reading Performance" -> "Reading P."; "Reading Comprehension" -> "Reading C."
    "Written Comprehension" -> "Written C."; "Written Production" -> "Written"; else -> name
}
/** every grid criterion of a level, in the order of the sheet columns */
private fun flatCriteria(level: String) = skillsFor(level).flatMapIndexed { si, sk -> sk.criteria.indices.map { si to it } }
private fun MutableList<XCell?>.padTo(n: Int) { while (size < n) add(null) }
private fun tx(v: String, st: Int = 3) = XCell(text = v, style = st)
private fun dollar() = "$"

fun buildWorkbook(s: Store, level: String, group: String): List<XSheet> {
    val list = s.classLearners(level, group)
    val last = maxOf(list.size + 1, 60)
    val sheets = mutableListOf<XSheet>()

    // ---- Info ----
    val info: List<List<XCell?>> = listOf(
        listOf(tx("Teaching Companion workbook", 1), tx("v1", 1)),
        listOf(tx("Level"), tx(level)), listOf(tx("Group"), tx(group)), listOf(tx("Directorate"), tx(s.directorate)),
        listOf(tx("School"), tx(s.school)), listOf(tx("Academic year"), tx(s.year)), listOf(tx("Teacher"), tx(s.teacher)),
        listOf(), listOf(XCell(text = "Edit marks in the Grid and Notebook sheets and keep the ID column. Then import this file in the app (menu, Import list)."))
    )
    sheets.add(XSheet("Info", info, listOf(22.0, 40.0), 0, ""))

    // ---- Learners ----
    val lrows = mutableListOf<List<XCell?>>()
    lrows.add(listOf("N°", "Learner", "Gender (F/M)", "ID").map { tx(it, 1) })
    list.forEachIndexed { i, l -> lrows.add(listOf(XCell(num = (i + 1).toDouble(), style = 2), tx(l.name), XCell(text = l.gender, style = 2), XCell(text = l.id, style = 4))) }
    val lExtra = """<dataValidations count="1"><dataValidation type="list" allowBlank="1" showErrorMessage="1" error="Use F or M" sqref="C2:C$last"><formula1>"F,M"</formula1></dataValidation></dataValidations>"""
    sheets.add(XSheet("Learners", lrows, listOf(5.0, 30.0, 13.0, 40.0), 2, lExtra))

    // ---- Grid T1..T3 ----
    val flat = flatCriteria(level)
    val cEnd = colName(3 + flat.size - 1)
    for (t in 1..3) {
        val rows = mutableListOf<List<XCell?>>()
        val hdr = mutableListOf("N°", "Learner", "Stars (0-5)")
        flat.forEach { (si, ci) -> hdr.add(shortSkill(skillsFor(level)[si].name) + ": " + skillsFor(level)[si].criteria[ci]) }
        hdr.add("ID")
        rows.add(hdr.map { tx(it, 1) })
        list.forEachIndexed { i, l ->
            val row = mutableListOf<XCell?>(XCell(num = (i + 1).toDouble(), style = 2), tx(l.name))
            val st = s.stars(l.id, t)
            row.add(if (st > 0) XCell(num = st.toDouble(), style = 2) else XCell(style = 2))
            flat.forEach { (si, ci) -> row.add(XCell(text = s.marks[s.key(l.id, t, si, ci)] ?: "", style = 2)) }
            row.add(XCell(text = l.id, style = 4))
            rows.add(row)
        }
        val cf = StringBuilder("""<conditionalFormatting sqref="D2:$cEnd$last">""")
        listOf("A", "B", "C", "D").forEachIndexed { i, ltr ->
            cf.append("""<cfRule type="cellIs" dxfId="${i + 1}" priority="${i + 1}" operator="equal"><formula>"$ltr"</formula></cfRule>""")
        }
        cf.append("</conditionalFormatting>")
        cf.append("""<dataValidations count="2"><dataValidation type="list" allowBlank="1" showErrorMessage="1" error="Use A, B, C or D" sqref="D2:$cEnd$last"><formula1>"A,B,C,D"</formula1></dataValidation>""")
        cf.append("""<dataValidation type="whole" operator="between" allowBlank="1" showErrorMessage="1" error="Stars: 0 to 5" sqref="C2:C$last"><formula1>0</formula1><formula2>5</formula2></dataValidation></dataValidations>""")
        val widths = mutableListOf(5.0, 28.0, 9.0)
        flat.forEach { _ -> widths.add(14.0) }
        widths.add(12.0)
        sheets.add(XSheet("Grid T$t", rows, widths, 2, cf.toString()))
    }

    // ---- Notebook T1..T3 ----
    for (t in 1..3) {
        val rows = mutableListOf<MutableList<XCell?>>()
        rows.add(listOf("N°", "Learner", "Bonus (+/-)", "Bonus to (O/R/W)", "Oral (10)", "Reading (10)", "Writing (10)", "Exam (10)", "Result (10)", "Remark", "ID")
            .map { tx(it, 1) as XCell? }.toMutableList())
        list.forEachIndexed { i, l ->
            val r = i + 2
            val row = mutableListOf<XCell?>(XCell(num = (i + 1).toDouble(), style = 2), tx(l.name))
            val b = s.bonus(l.id, t)
            row.add(if (b != 0) XCell(num = b.toDouble(), style = 2) else XCell(style = 2))
            row.add(XCell(text = when (s.bonusTarget(l.id, t)) { "1" -> "R"; "2" -> "W"; else -> "O" }, style = 2))
            listOf("0", "1", "2", "3").forEach { f ->
                val m = s.mark(l.id, t, f)
                val ab = if (f == "3" && m == null) s.examAbsence(l.id, t) else ""
                row.add(if (m != null) XCell(num = m, style = 2) else if (ab.isNotEmpty()) XCell(text = absenceEn(ab), style = 2) else XCell(style = 2))
            }
            val formula = "IF(COUNT(E$r:H$r)<4,\"\",((MIN(10,MAX(0,E$r+IF(D$r=\"O\",C$r,0)))+MIN(10,MAX(0,F$r+IF(D$r=\"R\",C$r,0)))+MIN(10,MAX(0,G$r+IF(D$r=\"W\",C$r,0))))/3+H$r)/2)"
            row.add(XCell(formula = formula, style = 2, cached = s.result(l.id, t)))
            val code = s.remark(l.id, t)
            row.add(tx(if (code.isEmpty()) "" else remarkText(code, l.gender)))
            row.add(XCell(text = l.id, style = 4))
            rows.add(row)
        }
        while (rows.size < 4) rows.add(mutableListOf())
        rows[0].padTo(12); rows[0].add(tx("Class statistics", 1)); rows[0].add(XCell(style = 1))
        rows[1].padTo(12); rows[1].add(tx("Learners")); rows[1].add(XCell(formula = "COUNTA(B2:B$last)", style = 2))
        rows[2].padTo(12); rows[2].add(tx("With a result")); rows[2].add(XCell(formula = "COUNT(I2:I$last)", style = 2))
        rows[3].padTo(12); rows[3].add(tx("Success % (result 5 or more)"))
        rows[3].add(XCell(formula = "IF(COUNT(I2:I$last)=0,\"\",COUNTIF(I2:I$last,\">=5\")*100/COUNT(I2:I$last))", style = 2))

        val d = dollar()
        val extra = """<conditionalFormatting sqref="I2:I$last"><cfRule type="cellIs" dxfId="0" priority="1" operator="lessThan"><formula>5</formula></cfRule></conditionalFormatting>""" +
            """<conditionalFormatting sqref="A2:B$last"><cfRule type="expression" dxfId="0" priority="2"><formula>AND(ISNUMBER(${d}I2),${d}I2&lt;5)</formula></cfRule></conditionalFormatting>""" +
            """<dataValidations count="3"><dataValidation type="decimal" operator="between" allowBlank="1" showErrorMessage="1" error="Marks are between 0 and 10" sqref="E2:H$last"><formula1>0</formula1><formula2>10</formula2></dataValidation>""" +
            """<dataValidation type="whole" operator="between" allowBlank="1" showErrorMessage="1" error="Whole number from -10 to 10" sqref="C2:C$last"><formula1>-10</formula1><formula2>10</formula2></dataValidation>""" +
            """<dataValidation type="list" allowBlank="1" showErrorMessage="1" error="Use O, R or W" sqref="D2:D$last"><formula1>"O,R,W"</formula1></dataValidation></dataValidations>"""
        sheets.add(XSheet("Notebook T$t", rows, listOf(5.0, 28.0, 11.0, 13.0, 10.0, 11.0, 11.0, 10.0, 10.0, 38.0, 12.0, 3.0, 26.0, 10.0), 2, extra))
    }
    return sheets
}

fun exportWorkbook(ctx: Context, s: Store, level: String, group: String): String {
    val bytes = writeXlsx(buildWorkbook(s, level, group))
    return saveToDownloads(ctx, "TeachingCompanion_${level}_Group$group.xlsx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes)
}

/** Every class of the current school (with learners) in one workbook: a summary sheet + one marks sheet per class for [term]. */
fun allClasses(s: Store): List<Pair<String, String>> = Levels.flatMap { lv -> Groups.map { g -> lv to g } }.filter { (lv, g) -> s.classLearners(lv, g).isNotEmpty() }

fun buildAllClassesWorkbook(s: Store, term: Int): List<XSheet> {
    val classes = allClasses(s)
    val sheets = mutableListOf<XSheet>()
    val sum = mutableListOf<List<XCell?>>()
    sum.add(listOf("Class", "Learners", "With exam mark", "Exam success % (5+)", "With a result", "Result success % (5+)", "Class average (result)").map { tx(it, 1) })
    classes.forEach { (lv, g) ->
        val list = s.classLearners(lv, g)
        val ex = list.mapNotNull { s.mark(it.id, term, "3") }
        val rs = list.mapNotNull { s.result(it.id, term) }
        fun pct(v: List<Double>) = if (v.isEmpty()) XCell(style = 2) else XCell(num = Math.round(v.count { it >= 5.0 } * 1000.0 / v.size) / 10.0, style = 2)
        sum.add(listOf(tx("$lv $g"), XCell(num = list.size.toDouble(), style = 2), XCell(num = ex.size.toDouble(), style = 2), pct(ex),
            XCell(num = rs.size.toDouble(), style = 2), pct(rs), if (rs.isEmpty()) XCell(style = 2) else XCell(num = Math.round(rs.average() * 100) / 100.0, style = 2)))
    }
    sum.add(listOf()); sum.add(listOf(XCell(text = "${s.school} · ${s.year} · ${TermNames[term - 1].trimEnd('.')} · Oral, Reading and Writing include the bonus. Result = ((oral + reading + writing) / 3 + exam) / 2.", style = 4)))
    sheets.add(XSheet("Summary", sum, listOf(12.0, 10.0, 15.0, 18.0, 13.0, 19.0, 20.0), 1, ""))
    classes.forEach { (lv, g) ->
        val rows = mutableListOf<List<XCell?>>()
        rows.add(listOf("N°", "Learner", "Oral (10)", "Reading (10)", "Writing (10)", "Exam (10)", "Result (10)", "Remark").map { tx(it, 1) })
        s.classLearners(lv, g).forEachIndexed { i, l ->
            fun n(v: Double?) = if (v != null) XCell(num = v, style = 2) else XCell(style = 2)
            val code = s.remark(l.id, term)
            rows.add(listOf(XCell(num = (i + 1).toDouble(), style = 2), tx(l.name), n(s.adjusted(l.id, term, "0")), n(s.adjusted(l.id, term, "1")), n(s.adjusted(l.id, term, "2")),
                s.mark(l.id, term, "3")?.let { n(it) } ?: s.examAbsence(l.id, term).let { if (it.isEmpty()) n(null) else XCell(text = absenceEn(it), style = 2) }, n(s.result(l.id, term)?.let { Math.round(it * 100) / 100.0 }), tx(if (code.isEmpty()) "" else remarkText(code, l.gender))))
        }
        val last = rows.size
        val extra = """<conditionalFormatting sqref="G2:G$last"><cfRule type="cellIs" dxfId="0" priority="1" operator="lessThan"><formula>5</formula></cfRule></conditionalFormatting>"""
        sheets.add(XSheet("$lv $g", rows, listOf(5.0, 30.0, 10.0, 11.0, 11.0, 10.0, 11.0, 34.0), 1, extra))
    }
    return sheets
}

fun exportAllClassesWorkbook(ctx: Context, s: Store, term: Int): String =
    saveToDownloads(ctx, "TeachingCompanion_AllClasses_Term$term.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", writeXlsx(buildAllClassesWorkbook(s, term)))

// =====================  Class insights workbook (13 Dec 2026): exam + final result, pie charts, names, absences, remarks  =====================
/** The Class insights report (13 Dec 2026): two versions, one all in English and one all in Arabic (right to left, official Arabic names). */
fun buildInsightsWorkbook(s: Store, level: String, group: String, term: Int, ar: Boolean = false): List<XSheet> {
    val list = s.classLearners(level, group)
    fun L(en: String, a: String) = if (ar) a else en
    fun name(l: Learner) = if (ar) s.arName(l) else l.name
    fun age(l: Learner) = if (ar) s.ageTextAr(l.id) else s.ageText(l.id)
    fun absence(c: String) = if (ar) absenceAr(c) else absenceEn(c)
    return listOf(false, true).map { final ->
        val sm = s.scoreSummary(list, term, final)
        val rows = mutableListOf<MutableList<XCell?>>()
        fun row(vararg c: XCell?) { rows.add(c.toMutableList()) }
        fun num(d: Double?) = if (d == null) XCell(style = 2) else XCell(num = d, style = 2)
        val what = if (final) L("Final result", "المعدل") else L("Exam", "الامتحان")
        row(XCell(text = if (ar) "${levelAr(level)} – ${groupAr(group)} – ${termAr(term)} – $what"
            else "$level $group – ${TermNames[term - 1].trimEnd('.')} – $what", style = 0))
        row(XCell(text = schoolLine(s, ar) +
            (if (final) L("   Result = ((oral + reading + writing) / 3 + exam) / 2", "   المعدل = ((التعبير الشفهي + القراءة + الكتابة) ÷ 3 + الامتحان) ÷ 2") else ""), style = 4))
        row()
        row(tx(L("Mark", "العلامة"), 1), tx(L("Learners", "عدد التلاميذ"), 1), tx(L("%", "النسبة %"), 1))
        val first = rows.size + 1
        val used = sm.buckets.filter { it.value > 0 }.toSortedMap(compareByDescending { it })
        used.forEach { (b, c) -> row(tx(bucketLabel(b), 2), XCell(num = c.toDouble(), style = 2), XCell(num = sm.pct(c).toDouble(), style = 2)) }
        val last = rows.size
        row()
        row(null, tx("", 1), tx(L("Learners", "عدد التلاميذ"), 1), tx(L("%", "النسبة %"), 1))
        row(null, tx(L("Success (5 or more)", "الناجحون (5 فما فوق)")), XCell(num = sm.pass.size.toDouble(), style = 2), XCell(num = sm.pct(sm.pass.size).toDouble(), style = 2))
        row(null, tx(L("Failures (under 5)", "الراسبون (أقل من 5)")), XCell(num = sm.fail.size.toDouble(), style = 2), XCell(num = sm.pct(sm.fail.size).toDouble(), style = 2))
        row(null, tx(L("Class average", "معدل القسم")), num(sm.average?.let { Math.round(it * 100) / 100.0 }))
        row(null, tx(L("Justified absence", "غياب مبرر")), XCell(num = sm.absent.count { it.second == "j" }.toDouble(), style = 2))
        row(null, tx(L("Unjustified absence", "غياب غير مبرر")), XCell(num = sm.absent.count { it.second == "u" }.toDouble(), style = 2))
        if (sm.missing.isNotEmpty()) row(null, tx(L("No mark yet", "بدون علامة")), XCell(num = sm.missing.size.toDouble(), style = 2))
        while (rows.size < 23) row()    // the pie chart sits beside the figures above, the name lists start under it
        val chartTo = rows.size - 1
        val nH = L("N°", "الرقم"); val mH = L("Mark", "العلامة"); val aH = L("Age", "السن"); val dH = L("Date of birth", "تاريخ الميلاد")
        row(tx(nH, 1), tx(L("Success", "الناجحون"), 1), tx(mH, 1), tx(aH, 1), tx(dH, 1), null,
            tx(nH, 1), tx(L("Failures", "الراسبون"), 1), tx(mH, 1), tx(aH, 1), tx(dH, 1))
        val p = sm.pass; val f = sm.fail
        for (i in 0 until maxOf(p.size, f.size)) {
            val r = mutableListOf<XCell?>()
            fun add(lv: Pair<Learner, Double>?) {
                if (lv == null) { repeat(5) { r.add(null) }; return }
                val (l, v) = lv
                r.add(XCell(num = s.numberOf(l).toDouble(), style = 2)); r.add(tx(name(l))); r.add(XCell(num = Math.round(v * 100) / 100.0, style = 2))
                r.add(tx(age(l), 2)); r.add(tx(s.birthDate(l.id)?.toString() ?: "", 2))
            }
            add(p.getOrNull(i)); r.add(null); f.getOrNull(i)?.let { add(it) }
            rows.add(r)
        }
        if (sm.absent.isNotEmpty()) {
            row()
            row(tx(nH, 1), tx(L("Absent from the exam", "الغائبون عن الامتحان"), 1), tx("", 1), tx(aH, 1), tx(dH, 1), null, null, tx(L("Absence", "نوع الغياب"), 1))
            sm.absent.forEach { (l, c) -> row(XCell(num = s.numberOf(l).toDouble(), style = 2), tx(name(l)), tx(""), tx(age(l), 2), tx(s.birthDate(l.id)?.toString() ?: "", 2), null, null, tx(absence(c))) }
        }
        row()
        row(tx(L("Teacher's remark", "ملاحظة الأستاذ"), 1))
        // English: his own text. Arabic: the Arabic text saved with the draft, else a fresh Arabic draft from the figures.
        val remark = s.classRemark(level, group, term, final, if (ar) "ar" else "en").ifBlank { if (ar) s.draftClassRemark(list, term, final).second else "" }
        remark.split("\n").filter { it.isNotBlank() }.forEach { row(XCell(text = it.trim(), style = 0)) }
        if (f.isNotEmpty() && remark.isBlank()) row(XCell(text = L("Under 5: ", "التلاميذ المتحصلون على أقل من 5: ") + f.joinToString(L(", ", "، ")) { name(it.first) + " (" + fmt2(it.second) + ")" }, style = 0))
        val chart = if (used.isEmpty()) null else XChart(what, "A$first:A$last", "B$first:B$last",
            used.keys.map { BucketHex[it] }, 5, 1, 11, chartTo)
        XSheet(what, rows, listOf(18.0, 30.0, 9.0, if (ar) 19.0 else 10.0, 14.0, 3.0, 6.0, 30.0, 9.0, if (ar) 19.0 else 10.0, 14.0, 3.0, 34.0), 0, "", chart, fitWide = true, rtl = ar)
    }
}

/** All classes of the school in one report (asked for 13 Dec 2026): a summary sheet, then Exam + Final result sheets for every class. */
fun buildInsightsAllClasses(s: Store, term: Int, ar: Boolean = false): List<XSheet> {
    fun L(en: String, a: String) = if (ar) a else en
    val classes = allClasses(s)
    val rows = mutableListOf<MutableList<XCell?>>()
    fun row(vararg c: XCell?) { rows.add(c.toMutableList()) }
    fun n(d: Number?) = if (d == null) XCell(style = 2) else XCell(num = d.toDouble(), style = 2)
    fun avg(sm: ScoreSummary) = sm.average?.let { Math.round(it * 100) / 100.0 }
    row(XCell(text = L("All classes – ${TermNames[term - 1].trimEnd('.')}", "جميع الأقسام – ${termAr(term)}"), style = 0))
    row(XCell(text = schoolLine(s, ar), style = 4))
    row()
    row(tx(L("Class", "القسم"), 1), tx(L("Learners", "عدد التلاميذ"), 1),
        tx(L("Exam: marked", "الامتحان: الممتحنون"), 1), tx(L("Exam: success", "الامتحان: الناجحون"), 1), tx(L("Exam: failures", "الامتحان: الراسبون"), 1),
        tx(L("Exam: success %", "الامتحان: نسبة النجاح %"), 1), tx(L("Exam: average", "الامتحان: المعدل"), 1),
        tx(L("Justified absence", "غياب مبرر"), 1), tx(L("Unjustified absence", "غياب غير مبرر"), 1),
        tx(L("Final: with a result", "المعدل: عدد المعنيين"), 1), tx(L("Final: success", "المعدل: الناجحون"), 1), tx(L("Final: failures", "المعدل: الراسبون"), 1),
        tx(L("Final: success %", "المعدل: نسبة النجاح %"), 1), tx(L("Final: class average", "المعدل: معدل القسم"), 1))
    val all = mutableListOf<Learner>()
    fun line(name: String, list: List<Learner>) {
        val x = s.scoreSummary(list, term, false); val f = s.scoreSummary(list, term, true)
        row(tx(name), n(list.size), n(x.marked.size), n(x.pass.size), n(x.fail.size), n(if (x.marked.isEmpty()) null else x.pct(x.pass.size)), n(avg(x)),
            n(x.absent.count { it.second == "j" }), n(x.absent.count { it.second == "u" }),
            n(f.marked.size), n(f.pass.size), n(f.fail.size), n(if (f.marked.isEmpty()) null else f.pct(f.pass.size)), n(avg(f)))
    }
    Levels.forEach { lv ->
        val mine = classes.filter { it.first == lv }
        mine.forEach { (l, g) -> val list = s.classLearners(l, g); all += list; line(classLabel(l, g, ar), list) }
        if (mine.size > 1) line(L("$lv – all groups", "${levelAr(lv)} – جميع الأفواج"), mine.flatMap { (l, g) -> s.classLearners(l, g) })
    }
    if (classes.size > 1) line(L("All classes", "جميع الأقسام"), all)
    val summary = XSheet(L("Summary", "الخلاصة"), rows, listOf(if (ar) 36.0 else 22.0) + List(13) { 13.0 }, 0, "", fitWide = true, rtl = ar)
    return listOf(summary) + classes.flatMap { (lv, g) ->
        buildInsightsWorkbook(s, lv, g, term, ar).map { sh ->
            XSheet(classLabel(lv, g, ar) + " – " + sh.name, sh.rows, sh.widths, sh.freezeCols, sh.extra, sh.chart, sh.fitWide, sh.rtl)
        }
    }
}

private fun schoolLine(s: Store, ar: Boolean) = if (ar) listOfNotNull(s.school.takeIf { it.isNotBlank() }?.let { "المدرسة: $it" },
    s.year.takeIf { it.isNotBlank() }?.let { "السنة الدراسية: $it" }, s.teacher.takeIf { it.isNotBlank() }?.let { "الأستاذ: $it" }).joinToString(" · ")
    else listOf(s.school, s.year, s.teacher).filter { it.isNotBlank() }.joinToString(" · ")
/** "4PS A", or in Arabic "الرابعة أ" (short enough for a sheet name). */
private fun classLabel(level: String, group: String, ar: Boolean) = if (!ar) "$level $group" else
    levelAr(level).removePrefix("السنة ").removeSuffix(" ابتدائي") + " " + groupAr(group).removePrefix("الفوج ")

fun exportInsightsAllClasses(ctx: Context, s: Store, term: Int): String {
    val type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    val base = "TeachingCompanion_Insights_ALL-classes_Term$term"
    val en = saveToDownloads(ctx, "${base}_English.xlsx", type, writeXlsx(buildInsightsAllClasses(s, term, false)))
    val ar = saveToDownloads(ctx, "${base}_Arabic.xlsx", type, writeXlsx(buildInsightsAllClasses(s, term, true)))
    return "$en  +  $ar"
}

/** Saves both reports (English + Arabic) to Downloads; returns the two file names. */
fun exportInsightsWorkbook(ctx: Context, s: Store, level: String, group: String, term: Int): String {
    val type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    val base = "TeachingCompanion_Insights_${level}_Group${group}_Term$term"
    val en = saveToDownloads(ctx, "${base}_English.xlsx", type, writeXlsx(buildInsightsWorkbook(s, level, group, term, false)))
    val ar = saveToDownloads(ctx, "${base}_Arabic.xlsx", type, writeXlsx(buildInsightsWorkbook(s, level, group, term, true)))
    return "$en  +  $ar"
}

// =====================  .xlsx reader  =====================
/** sheet name -> row (1-based) -> column (0-based) -> text */
class WorkbookData(val sheets: Map<String, Map<Int, Map<Int, String>>>)

private fun xmlParser(b: ByteArray): XmlPullParser {
    val p = Xml.newPullParser()
    p.setInput(StringReader(String(b, Charsets.UTF_8).trimStart('\uFEFF')))
    return p
}

fun readXlsx(bytes: ByteArray): WorkbookData? {
    val files = HashMap<String, ByteArray>()
    ZipInputStream(bytes.inputStream()).use { z ->
        var e = z.nextEntry
        while (e != null) {
            if (e.name.startsWith("xl/") || e.name.endsWith(".rels")) files[e.name] = z.readBytes()
            e = z.nextEntry
        }
    }
    val wbXml = files["xl/workbook.xml"] ?: return null

    val rels = HashMap<String, String>()
    files["xl/_rels/workbook.xml.rels"]?.let { b ->
        val p = xmlParser(b)
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "Relationship") {
                val id = p.getAttributeValue(null, "Id")
                val target = p.getAttributeValue(null, "Target")
                if (id != null && target != null) rels[id] = if (target.startsWith("/")) target.drop(1) else "xl/$target"
            }
            ev = p.next()
        }
    }

    val sheetRefs = mutableListOf<Pair<String, String>>()
    run {
        val p = xmlParser(wbXml)
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "sheet") {
                val name = p.getAttributeValue(null, "name")
                // Android reads namespaces, so "r:id" is found as the "id" attribute that has a namespace
                val rid = (0 until p.attributeCount).firstOrNull { p.getAttributeName(it).substringAfter(':') == "id" && p.getAttributeName(it) != "sheetId" }?.let { p.getAttributeValue(it) }
                val path = rid?.let { rels[it] }
                if (name != null && path != null) sheetRefs.add(name to path)
            }
            ev = p.next()
        }
    }

    val shared = mutableListOf<String>()
    files["xl/sharedStrings.xml"]?.let { b ->
        val p = xmlParser(b)
        var sb = StringBuilder()
        var skip = 0
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (p.name.substringAfter(':')) {
                    "si" -> { sb = StringBuilder() }
                    "rPh" -> { skip++ }
                    "t" -> { val t = p.nextText(); if (skip == 0) sb.append(t) }
                }
            } else if (ev == XmlPullParser.END_TAG) {
                when (p.name.substringAfter(':')) {
                    "si" -> { shared.add(sb.toString()) }
                    "rPh" -> { skip-- }
                }
            }
            ev = p.next()
        }
    }

    val out = LinkedHashMap<String, Map<Int, Map<Int, String>>>()
    for ((name, path) in sheetRefs) {
        val b = files[path] ?: continue
        val rows = HashMap<Int, HashMap<Int, String>>()
        val p = xmlParser(b)
        var ref = ""
        var type = ""
        var v = ""
        var inl = StringBuilder()
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (p.name.substringAfter(':')) {
                    "c" -> { ref = p.getAttributeValue(null, "r") ?: ""; type = p.getAttributeValue(null, "t") ?: ""; v = ""; inl = StringBuilder() }
                    "v" -> { v = p.nextText() }
                    "t" -> { inl.append(p.nextText()) }
                }
            } else if (ev == XmlPullParser.END_TAG && p.name.substringAfter(':') == "c") {
                val txt = when (type) {
                    "s" -> v.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    "inlineStr" -> inl.toString()
                    else -> v
                }
                val m = Regex("([A-Z]+)(\\d+)").matchEntire(ref)
                if (txt.isNotEmpty() && m != null) {
                    val ci = m.groupValues[1].fold(0) { a, ch -> a * 26 + (ch - 'A' + 1) } - 1
                    val ri = m.groupValues[2].toInt()
                    rows.getOrPut(ri) { HashMap() }[ci] = txt
                }
            }
            ev = p.next()
        }
        out[name] = rows
    }
    return WorkbookData(out)
}

// =====================  importing an edited workbook  =====================
class WbPreview(val level: String, val group: String, val learners: Int)

private fun cellOf(sh: Map<Int, Map<Int, String>>?, r: Int, c: Int): String = sh?.get(r)?.get(c)?.trim() ?: ""

private fun infoValue(info: Map<Int, Map<Int, String>>?, label: String): String? =
    info?.values?.firstOrNull { it[0]?.trim().equals(label, true) }?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

fun previewWorkbook(wb: WorkbookData, defLevel: String, defGroup: String): WbPreview {
    val info = wb.sheets["Info"]
    val level = infoValue(info, "Level")?.uppercase()?.takeIf { it in Levels } ?: defLevel
    val group = infoValue(info, "Group")?.uppercase()?.takeIf { it in Groups } ?: defGroup
    val ls = wb.sheets["Learners"]
    val n = ls?.keys?.count { it >= 2 && cellOf(ls, it, 1).isNotEmpty() } ?: 0
    return WbPreview(level, group, n)
}

fun applyWorkbook(s: Store, wb: WorkbookData, defLevel: String, defGroup: String): String {
    val pv = previewWorkbook(wb, defLevel, defGroup)
    val level = pv.level
    val group = pv.group
    val info = wb.sheets["Info"]
    infoValue(info, "Directorate")?.let { s.directorate = it }
    infoValue(info, "School")?.let { if (s.schools.size <= 1) s.school = it }
    infoValue(info, "Academic year")?.let { s.year = it }
    infoValue(info, "Teacher")?.let { s.teacher = it }

    val ls = wb.sheets["Learners"] ?: throw IllegalArgumentException("This workbook has no “Learners” sheet")
    val ids = HashSet<String>()
    val byName = HashMap<String, String>()
    var added = 0
    var renamed = 0
    for (r in ls.keys.filter { it >= 2 }.sorted()) {
        val name = cellOf(ls, r, 1).replace(Regex("\\s+"), " ")
        if (name.isEmpty()) continue
        val idCell = cellOf(ls, r, 3)
        val gender = when (cellOf(ls, r, 2).uppercase().firstOrNull()) { 'F', 'G' -> "F"; 'M', 'B' -> "M"; else -> "" }
        val existing = s.learners.firstOrNull { idCell.isNotEmpty() && it.id == idCell }
            ?: s.classLearners(level, group).firstOrNull { s.norm(it.name) == s.norm(name) }
        val lid: String
        if (existing == null) {
            val nl = Learner(UUID.randomUUID().toString(), name, level, group, gender, s.curSchool)
            s.learners.add(nl); lid = nl.id; added++
        } else {
            val i = s.learners.indexOfFirst { it.id == existing.id }
            s.learners[i] = existing.copy(name = name, gender = gender)
            lid = existing.id
            if (existing.name != name) renamed++
        }
        ids.add(lid)
        byName[s.norm(name)] = lid
    }
    fun resolve(idCell: String, name: String): String? = if (idCell in ids) idCell else byName[s.norm(name)]

    var termsFound = 0
    val flat = flatCriteria(level)
    // assessment grids
    for (t in 1..3) {
        val sh = wb.sheets["Grid T$t"] ?: continue
        termsFound++
        for (r in sh.keys.filter { it >= 2 }.sorted()) {
            val lid = resolve(cellOf(sh, r, 3 + flat.size), cellOf(sh, r, 1)) ?: continue
            flat.forEachIndexed { k, (si, ci) ->
                val v = cellOf(sh, r, 3 + k).uppercase()
                val key = s.key(lid, t, si, ci)
                if (v == "A" || v == "B" || v == "C" || v == "D") s.marks[key] = v else s.marks.remove(key)
            }
            val st = cellOf(sh, r, 2).replace(',', '.').toDoubleOrNull()?.toInt()?.coerceIn(0, 5) ?: 0
            val sk = "$lid|$t|st"
            if (st <= 0) s.nb.remove(sk) else s.nb[sk] = st.toString()
        }
    }
    // marks notebooks
    for (t in 1..3) {
        val sh = wb.sheets["Notebook T$t"] ?: continue
        for (r in sh.keys.filter { it >= 2 }.sorted()) {
            val lid = resolve(cellOf(sh, r, 10), cellOf(sh, r, 1)) ?: continue
            fun put(f: String, v: String) { val k = "$lid|$t|$f"; if (v.isEmpty()) s.nb.remove(k) else s.nb[k] = v }
            listOf("0" to 4, "1" to 5, "2" to 6, "3" to 7).forEach { (f, c) ->
                val d = cellOf(sh, r, c).replace(',', '.').toDoubleOrNull()
                put(f, if (d == null) "" else d.coerceIn(0.0, 10.0).toString().removeSuffix(".0"))
                if (f == "3") put("xa", if (d == null) absenceCode(cellOf(sh, r, c)) else "")
            }
            val b = cellOf(sh, r, 2).replace(',', '.').toDoubleOrNull()?.toInt()?.coerceIn(-10, 10) ?: 0
            put("4", if (b == 0) "" else b.toString())
            put("bt", when (cellOf(sh, r, 3).uppercase()) { "R" -> "1"; "W" -> "2"; else -> "" })
            val rem = cellOf(sh, r, 9)
            put("r", if (rem.isEmpty()) "" else (RemarkCodes.firstOrNull { c -> listOf("F", "M", "").any { g -> remarkText(c, g).equals(rem, true) } } ?: rem))
        }
    }
    s.save()
    return "Imported $level Group $group: ${ids.size} learners ($added new, $renamed renamed), $termsFound term sheet(s) read"
}
