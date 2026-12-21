package com.teacher.companion

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Tablet only. The sync file and the backup file (normally in Google Drive) are picked ONCE;
 * the app keeps the permission to them, so after that Sync and Backup are one press.
 * Kept in this device's own preferences (not in data, not in backups, not synced).
 */
object DriveFiles {
    const val SYNC = "sync"
    const val BACKUP = "backup"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("drive", 0)

    fun get(ctx: Context, key: String): Uri? = prefs(ctx).getString(key, null)?.let(Uri::parse)

    fun remember(ctx: Context, key: String, uri: Uri) {
        try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        catch (e: Exception) { try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { } }
        prefs(ctx).edit().putString(key, uri.toString()).apply()
    }

    fun forget(ctx: Context, key: String) { prefs(ctx).edit().remove(key).apply() }

    fun stamp(ctx: Context, key: String) { prefs(ctx).edit().putLong("$key-at", System.currentTimeMillis()).apply() }
    fun at(ctx: Context, key: String): Long = prefs(ctx).getLong("$key-at", 0L)
    fun lastTime(ctx: Context, key: String): String {
        val t = prefs(ctx).getLong("$key-at", 0L)
        if (t == 0L) return ""
        return java.text.SimpleDateFormat("EEE d MMM, HH:mm", java.util.Locale.UK).format(java.util.Date(t))
    }

    /** The file's name as Drive shows it (for messages). */
    fun name(ctx: Context, uri: Uri): String = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "the chosen file"
    } catch (e: Exception) { "the chosen file" }

    fun read(ctx: Context, uri: Uri): String {
        // ask Drive to fetch the newest copy first (Drive may ignore it; it never hurts)
        try { ctx.contentResolver.refresh(uri, null, null) } catch (e: Exception) { }
        return ctx.contentResolver.openInputStream(uri)!!.use { String(it.readBytes(), Charsets.UTF_8) }
    }

    fun write(ctx: Context, uri: Uri, text: String) {
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** True when the tablet has a working internet connection (Drive can fetch the newest copy). */
    fun online(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) { true }

    /** Writes the whole app data into the remembered Drive backup file. Returns the file name, or null when none was chosen yet. Throws when it cannot write. */
    fun backupToDrive(ctx: Context, s: Store): String? {
        val u = get(ctx, BACKUP) ?: return null
        s.save()
        write(ctx, u, s.json())
        stamp(ctx, BACKUP)
        return name(ctx, u)
    }
}

/** A menu line with a small grey second line under it. */
@Composable
fun MenuTwoLines(title: String, sub: String) {
    Column {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The automatic sync when the app opens runs once per start of the app. The leaving reminder shows at most once a day. */
object AutoSyncOnce { var done = false; var leaveAsked = "" }

/** A short alarm sound (class timer). */
fun beepOnce() {
    try {
        val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_ALARM, 100)
        tg.startTone(android.media.ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 350)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, 600)
    } catch (e: Exception) { }
}
