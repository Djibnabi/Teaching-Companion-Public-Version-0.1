package android.graphics.pdf

import android.graphics.Canvas
import android.graphics.DocFonts
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import java.io.OutputStream

/** Same shape as Android's PdfDocument, backed by Apache PDFBox. */
class PdfDocument {
    class PageInfo private constructor(val pageWidth: Int, val pageHeight: Int, val pageNumber: Int) {
        class Builder(private val w: Int, private val h: Int, private val n: Int) {
            fun create(): PageInfo = PageInfo(w, h, n)
        }
    }

    class Page internal constructor(val info: PageInfo, internal val stream: PDPageContentStream, val canvas: Canvas)

    private val doc = PDDocument()
    private val fonts = DocFonts(doc)

    fun startPage(info: PageInfo): Page {
        val page = PDPage(PDRectangle(info.pageWidth.toFloat(), info.pageHeight.toFloat()))
        doc.addPage(page)
        val cs = PDPageContentStream(doc, page)
        return Page(info, cs, Canvas(cs, info.pageHeight.toFloat(), fonts))
    }

    fun finishPage(page: Page) { page.stream.close() }
    fun writeTo(out: OutputStream) { doc.save(out) }
    fun close() { doc.close() }
}
