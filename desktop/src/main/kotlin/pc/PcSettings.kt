package com.teacher.companion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Properties

/** Settings that belong to this PC only (they are not part of backups or sync). */
class PcSettings(dir: File) {
    private val file = File(dir, "pc-settings.properties")

    var sharedFolder by mutableStateOf("")     // the Google Drive folder that both devices use
    var autoSync by mutableStateOf(true)       // sync at start-up and every 2 minutes
    var device by mutableStateOf("PC")         // name shown to the other device in conflict reports
    var textScale by mutableStateOf(1f)        // A- / A+ in the top bar (0.85 .. 1.5)
    var gridDown by mutableStateOf(false)      // Grid entry: after a letter go to the next learner (true) or the next criterion (false)
    var seen by mutableStateOf(1021)           // last build whose "what's new" was shown

    init {
        try {
            if (file.exists()) {
                val p = Properties()
                file.inputStream().use { p.load(it) }
                sharedFolder = p.getProperty("sharedFolder", "")
                autoSync = p.getProperty("autoSync", "true") == "true"
                device = p.getProperty("device", "PC").ifBlank { "PC" }
                textScale = p.getProperty("textScale", "1")?.toFloatOrNull()?.coerceIn(0.85f, 1.5f) ?: 1f
                gridDown = p.getProperty("gridDown", "false") == "true"
                seen = p.getProperty("seen", "1021")?.toIntOrNull() ?: 1021
            }
        } catch (e: Exception) { }
    }

    fun save() {
        try {
            val p = Properties()
            p.setProperty("sharedFolder", sharedFolder)
            p.setProperty("autoSync", autoSync.toString())
            p.setProperty("device", device)
            p.setProperty("textScale", textScale.toString())
            p.setProperty("gridDown", gridDown.toString())
            p.setProperty("seen", seen.toString())
            file.outputStream().use { p.store(it, "Teaching Companion PC settings") }
        } catch (e: Exception) { }
    }
}
