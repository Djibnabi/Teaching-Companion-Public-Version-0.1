package android.content

import android.net.Uri
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** Stand-in for Android's ContentResolver: a "Uri" on the PC is just a file. */
class ContentResolver {
    fun openInputStream(uri: Uri): InputStream? = uri.file.inputStream()
    fun openOutputStream(uri: Uri, mode: String = "w"): OutputStream? = uri.file.outputStream()
}

/** Stand-in for Android's Context. filesDir = where the app keeps its data, exportDir = where PDF / Excel files go. */
class Context(val filesDir: File, val exportDir: File) {
    val contentResolver = ContentResolver()
}
