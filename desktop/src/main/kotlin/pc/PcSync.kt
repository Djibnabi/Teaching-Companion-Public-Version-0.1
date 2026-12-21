package com.teacher.companion

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Sync with the tablet through the shared Google Drive folder.
 * Both devices use the same file and the same three-way merge (Sync.kt):
 *   changed on one side only -> taken automatically
 *   changed on both sides, differently -> CONFLICT: nothing is overwritten, an Excel report is written
 *   next to the sync file (Conflict-reports folder) and you decide in the app.
 */
const val SYNC_FILE_NAME = "TeachingCompanion-sync.json"

/** Writes to a temporary file first, then swaps it in, so a crash or power cut never leaves a half-written file. */
fun writeAtomic(file: File, text: String) {
    val tmp = File(file.parentFile, file.name + ".tmp")
    tmp.writeText(text, Charsets.UTF_8)
    try { java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE) }
    catch (e: Exception) { java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
}

class PcSyncResult(val message: String, val session: SyncSession?, val changed: Boolean)

fun pcSync(ctx: Context, s: Store, folder: File, device: String, writeReport: Boolean): PcSyncResult {
    val file = File(folder, SYNC_FILE_NAME)

    // first time: this PC creates the shared file from its own data
    if (!file.exists()) {
        val flat = flattenState(s.json())
        saveBase(ctx, flat)
        writeAtomic(file, flatToJson(flat, device))
        return PcSyncResult("Created $SYNC_FILE_NAME in the shared folder. On the tablet use “Sync with shared file…” and pick it.", null, false)
    }

    val text = file.readText(Charsets.UTF_8).trimStart('\uFEFF')
    val out = runSync(ctx, s, text, device)
    var note = ""
    if (out.remoteIsSyncFile) {
        // only touch the shared file when something really changed, so Drive is not uploading all day
        if (out.writeFile) writeAtomic(file, out.fileText)
    } else {
        note = "  (That file was a backup, not a sync file, so it was left unchanged.)"
    }
    val changed = out.received > 0
    if (out.keptNewer > 0) note += "  ${out.keptNewer} older value(s) in the file were not taken: this PC has newer ones."
    note += out.clockNote
    if (out.keptMissing > 0) note += "  The shared file was missing ${out.keptMissing} marks/values this device has (probably an old copy from Drive), so they were kept and sent back."

    if (out.conflicts.isEmpty()) {
        return PcSyncResult("Synced with ${out.remoteDevice}: ${out.received} received, ${out.sent} sent.$note", null, changed)
    }

    val views = describeConflicts(out)
    var where = ""
    if (writeReport) {
        where = try {
            val dir = File(folder, "Conflict-reports").also { it.mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
            val f = File(dir, "sync-conflicts-$stamp.xlsx")
            f.writeBytes(buildConflictReport(views, device, out.remoteDevice))
            "  Report saved: " + f.absolutePath
        } catch (e: Exception) { "  (The report could not be saved: ${e.message})" }
    }
    return PcSyncResult("${out.conflicts.size} conflict(s) between this PC and ${out.remoteDevice}. Nothing was overwritten.$where$note",
        SyncSession(null, text, out, views), changed)
}
