package android.graphics

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.font.PDType1Font
import java.io.File

/*
 * The shared PDF code was written for Android's Canvas / Paint. These classes have the same names
 * and the same calls, but they draw into a real PDF file (through Apache PDFBox).
 */

object Color {
    val BLACK: Int = 0xFF000000.toInt()
    val WHITE: Int = 0xFFFFFFFF.toInt()
}

class Typeface private constructor(val bold: Boolean) {
    companion object {
        val DEFAULT = Typeface(false)
        val DEFAULT_BOLD = Typeface(true)
    }
}

class Paint(flags: Int = 0) {
    enum class Style { FILL, STROKE, FILL_AND_STROKE }
    enum class Align { LEFT, CENTER, RIGHT }

    var color: Int = Color.BLACK
    var style: Style = Style.FILL
    var strokeWidth: Float = 1f
    var textSize: Float = 12f
    var typeface: Typeface = Typeface.DEFAULT
    var textAlign: Align = Align.LEFT
    var isAntiAlias: Boolean = flags != 0

    constructor(other: Paint) : this(0) {
        color = other.color; style = other.style; strokeWidth = other.strokeWidth; textSize = other.textSize
        typeface = other.typeface; textAlign = other.textAlign; isAntiAlias = other.isAntiAlias
    }

    fun measureText(text: String): Float = PdfText.width(text, typeface.bold, textSize)

    companion object {
        const val ANTI_ALIAS_FLAG = 1
    }
}

class Path {
    internal val ops = ArrayList<FloatArray>()   // [0,x,y] move   [1,x,y] line   [2,0,0] close
    fun moveTo(x: Float, y: Float) { ops.add(floatArrayOf(0f, x, y)) }
    fun lineTo(x: Float, y: Float) { ops.add(floatArrayOf(1f, x, y)) }
    fun close() { ops.add(floatArrayOf(2f, 0f, 0f)) }
}

/** Text measuring (Helvetica metrics = Arial metrics) and removal of characters a font cannot show. */
object PdfText {
    private val stdRegular: PDFont = PDType1Font.HELVETICA
    private val stdBold: PDFont = PDType1Font.HELVETICA_BOLD

    fun sanitize(font: PDFont, t: String): String {
        val sb = StringBuilder(t.length)
        for (ch in t) {
            try { font.getStringWidth(ch.toString()); sb.append(ch) } catch (e: Exception) { sb.append('?') }
        }
        return sb.toString()
    }

    fun width(text: String, bold: Boolean, size: Float): Float {
        val f = if (bold) stdBold else stdRegular
        val t = sanitize(f, text)
        return try { f.getStringWidth(t) / 1000f * size } catch (e: Exception) { t.length * size * 0.5f }
    }
}

/** Fonts embedded in one PDF. Uses Arial (or a similar installed font) so accents show correctly. */
class DocFonts(private val doc: PDDocument) {
    private val fRegular: PDFont by lazy { load(false) }
    private val fBold: PDFont by lazy { load(true) }

    fun pick(bold: Boolean): PDFont = if (bold) fBold else fRegular

    private fun load(bold: Boolean): PDFont {
        val names = if (bold) listOf("arialbd.ttf", "calibrib.ttf", "segoeuib.ttf", "DejaVuSans-Bold.ttf")
                    else listOf("arial.ttf", "calibri.ttf", "segoeui.ttf", "DejaVuSans.ttf")
        val dirs = listOfNotNull(
            System.getenv("WINDIR")?.let { File(it, "Fonts") }, File("C:\\Windows\\Fonts"),
            File("/usr/share/fonts/truetype/dejavu"), File("/Library/Fonts")
        )
        for (d in dirs) for (n in names) {
            val f = File(d, n)
            if (f.isFile) {
                try { return PDType0Font.load(doc, f) } catch (e: Exception) { }
            }
        }
        return if (bold) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
    }
}

class Canvas internal constructor(private val cs: PDPageContentStream, private val pageH: Float, private val fonts: DocFonts) {

    private fun rgb(c: Int): Triple<Float, Float, Float> =
        Triple(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)

    private fun setFill(c: Int) { val (r, g, b) = rgb(c); cs.setNonStrokingColor(r, g, b) }

    // colours and line width are set before the shape is built, as the PDF format requires
    private fun preparePaint(p: Paint) {
        if (p.style == Paint.Style.STROKE) {
            val (r, g, b) = rgb(p.color); cs.setStrokingColor(r, g, b); cs.setLineWidth(p.strokeWidth)
        } else setFill(p.color)
    }

    private fun paintShape(p: Paint) { if (p.style == Paint.Style.STROKE) cs.stroke() else cs.fill() }

    fun drawText(text: String, x: Float, y: Float, p: Paint) {
        if (text.isEmpty()) return
        val font = fonts.pick(p.typeface.bold)
        val t = PdfText.sanitize(font, text)
        val w = try { font.getStringWidth(t) / 1000f * p.textSize } catch (e: Exception) { 0f }
        val xx = when (p.textAlign) { Paint.Align.CENTER -> x - w / 2f; Paint.Align.RIGHT -> x - w; else -> x }
        setFill(p.color)
        cs.beginText()
        cs.setFont(font, p.textSize)
        cs.newLineAtOffset(xx, pageH - y)
        cs.showText(t)
        cs.endText()
    }

    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) {
        preparePaint(p)
        cs.addRect(l, pageH - b, r - l, b - t)
        paintShape(p)
    }

    fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, p: Paint) = drawRect(l, t, r, b, p)

    fun drawCircle(cx: Float, cy: Float, radius: Float, p: Paint) {
        preparePaint(p)
        val y = pageH - cy
        val k = 0.5522847f * radius
        cs.moveTo(cx + radius, y)
        cs.curveTo(cx + radius, y + k, cx + k, y + radius, cx, y + radius)
        cs.curveTo(cx - k, y + radius, cx - radius, y + k, cx - radius, y)
        cs.curveTo(cx - radius, y - k, cx - k, y - radius, cx, y - radius)
        cs.curveTo(cx + k, y - radius, cx + radius, y - k, cx + radius, y)
        cs.closePath()
        paintShape(p)
    }

    fun drawPath(path: Path, p: Paint) {
        preparePaint(p)
        for (op in path.ops) {
            when (op[0].toInt()) {
                0 -> cs.moveTo(op[1], pageH - op[2])
                1 -> cs.lineTo(op[1], pageH - op[2])
                else -> cs.closePath()
            }
        }
        paintShape(p)
    }
}
