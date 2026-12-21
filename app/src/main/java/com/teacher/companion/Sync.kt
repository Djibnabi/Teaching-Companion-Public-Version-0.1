package com.teacher.companion

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Sync between devices (tablet <-> PC) through one shared file.
 * Every value in the app is flattened to  key -> text.
 *
 * Since 10 Dec 2026 (build 1040) every value also carries the TIME IT WAS TYPED on its device ("edit time",
 * kept in syncstamps.json next to the data, and in the shared file under "stamps"), and every deletion is
 * recorded with its time ("gone"). When the two sides differ, the value typed LAST wins. A value that is simply
 * missing from the file is NEVER taken as a deletion. So an old copy of the file (Google Drive not caught up,
 * two devices saving at once, an old backup) can never delete marks or put back an older score: everything
 * in it is older than what was typed after it.
 * Only when both sides have no edit time (values from before build 1040) the old three-way merge with the
 * state at the last sync ("base") decides; changed on both sides differently -> CONFLICT, you decide.
 */

const val SYNC_SEP = "\u001F"

fun flattenState(json: String): Map<String, String> {
    val o = JSONObject(json)
    val out = LinkedHashMap<String, String>()
    o.optJSONObject("settings")?.let { st ->
        listOf("directorate", "year", "teacher").forEach { k ->
            val v = st.optString(k, "")
            if (v.isNotEmpty()) out["S|$k"] = v
        }
    }
    o.optJSONArray("schools")?.let { a ->
        for (i in 0 until a.length()) { val j = a.getJSONObject(i); out["C|" + j.getString("id")] = j.getString("name") }
    }
    o.optJSONArray("learners")?.let { a ->
        for (i in 0 until a.length()) {
            val j = a.getJSONObject(i)
            out["L|" + j.getString("id")] = listOf(j.getString("name"), j.getString("level"), j.getString("group"), j.optString("gender", ""), j.optString("school", "")).joinToString(SYNC_SEP)
        }
    }
    o.optJSONArray("results")?.let { a ->
        for (i in 0 until a.length()) {
            val j = a.getJSONObject(i)
            out["R|" + j.getString("id")] = listOf(j.optLong("time").toString(), j.optString("lid"), j.optString("ln"), j.optString("level"), j.optString("group"),
                j.optString("lesson"), j.optString("game"), j.optString("type"), j.optString("mode"), j.optInt("c").toString(), j.optInt("t").toString(),
                j.optInt("term").toString(), j.optString("feeds")).joinToString(SYNC_SEP)
        }
    }
    listOf("marks" to "M", "notes" to "N", "nb" to "B", "tt" to "T").forEach { (field, tag) ->
        o.optJSONObject(field)?.let { m -> m.keys().forEach { k -> out["$tag|$k"] = m.getString(k) } }
    }
    return out
}

fun flatToJson(flat: Map<String, String>, device: String, times: Map<String, Long>? = null, gone: Map<String, Long>? = null, time: Long = System.currentTimeMillis()): String {
    val settings = JSONObject()
    val learners = JSONArray()
    val schools = JSONArray()
    val marks = JSONObject()
    val notes = JSONObject()
    val nb = JSONObject()
    val tt = JSONObject()
    val results = JSONArray()
    for ((k, v) in flat) {
        val rest = k.substringAfter('|')
        when (k.substringBefore('|')) {
            "S" -> { settings.put(rest, v) }
            "L" -> {
                val p = v.split(SYNC_SEP)
                learners.put(JSONObject().put("id", rest).put("name", p.getOrElse(0) { "" }).put("level", p.getOrElse(1) { "" })
                    .put("group", p.getOrElse(2) { "" }).put("gender", p.getOrElse(3) { "" }).put("school", p.getOrElse(4) { "" }))
            }
            "C" -> { schools.put(JSONObject().put("id", rest).put("name", v)) }
            "R" -> {
                val p = v.split(SYNC_SEP)
                results.put(JSONObject().put("id", rest).put("time", p.getOrElse(0) { "0" }.toLongOrNull() ?: 0L).put("lid", p.getOrElse(1) { "" }).put("ln", p.getOrElse(2) { "" })
                    .put("level", p.getOrElse(3) { "" }).put("group", p.getOrElse(4) { "" }).put("lesson", p.getOrElse(5) { "" }).put("game", p.getOrElse(6) { "" })
                    .put("type", p.getOrElse(7) { "" }).put("mode", p.getOrElse(8) { "" }).put("c", p.getOrElse(9) { "0" }.toIntOrNull() ?: 0)
                    .put("t", p.getOrElse(10) { "0" }.toIntOrNull() ?: 0).put("term", p.getOrElse(11) { "0" }.toIntOrNull() ?: 0).put("feeds", p.getOrElse(12) { "" }))
            }
            "M" -> { marks.put(rest, v) }
            "N" -> { notes.put(rest, v) }
            "B" -> { nb.put(rest, v) }
            "T" -> { tt.put(rest, v) }
            else -> { }
        }
    }
    val o = JSONObject().put("settings", settings).put("schools", schools).put("learners", learners).put("marks", marks).put("notes", notes).put("nb", nb).put("tt", tt).put("results", results)
        .put("sync", JSONObject().put("device", device).put("time", time).put("format", 2))
    if (times != null) o.put("stamps", JSONObject().apply { flat.keys.forEach { k -> put(k, times[k] ?: 0L) } })
    if (gone != null) o.put("gone", JSONObject().apply { gone.forEach { (k, t) -> if (k !in flat) put(k, t) } })
    return o.toString()
}

/** Replace this device's data by a flat state (existing learners keep their order). */
fun Store.applyFlat(flat: Map<String, String>) {
    val incoming = LinkedHashMap<String, Learner>()
    for ((k, v) in flat) {
        if (k.startsWith("L|")) {
            val id = k.substring(2)
            val p = v.split(SYNC_SEP)
            incoming[id] = Learner(id, p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "" }, p.getOrElse(3) { "" }, p.getOrElse(4) { "" })
        }
    }
    val oldIds = learners.map { it.id }.toSet()
    val ordered = learners.mapNotNull { incoming[it.id] } + incoming.values.filter { it.id !in oldIds }
    learners.clear(); learners.addAll(ordered)
    marks.clear(); notes.clear(); nb.clear(); tt.clear(); results.clear()
    val oldSchools = schools.map { it.id }
    val incomingSchools = flat.filterKeys { it.startsWith("C|") }.map { School(it.key.substring(2), it.value) }
    val keepOrder = oldSchools.mapNotNull { id -> incomingSchools.firstOrNull { it.id == id } } + incomingSchools.filter { it.id !in oldSchools }
    schools.clear(); schools.addAll(keepOrder)
    ensureSchools()
    for ((k, v) in flat) {
        when {
            k.startsWith("R|") -> {
                val p = v.split(SYNC_SEP)
                results.add(GameResult(k.substring(2), p.getOrElse(0) { "0" }.toLongOrNull() ?: 0L, p.getOrElse(1) { "" }, p.getOrElse(2) { "" }, p.getOrElse(3) { "" }, p.getOrElse(4) { "" },
                    p.getOrElse(5) { "" }, p.getOrElse(6) { "" }, p.getOrElse(7) { "" }, p.getOrElse(8) { "" }, p.getOrElse(9) { "0" }.toIntOrNull() ?: 0,
                    p.getOrElse(10) { "0" }.toIntOrNull() ?: 0, p.getOrElse(11) { "0" }.toIntOrNull() ?: 0, p.getOrElse(12) { "" }))
            }
            k.startsWith("M|") -> { marks[k.substring(2)] = v }
            k.startsWith("N|") -> { notes[k.substring(2)] = v }
            k.startsWith("B|") -> { nb[k.substring(2)] = v }
            k.startsWith("T|") -> { tt[k.substring(2)] = v }
            k == "S|directorate" -> { directorate = v }
            k == "S|year" -> { year = v }
            k == "S|teacher" -> { teacher = v }
        }
    }
    save()
}

private fun baseFile(ctx: Context) = File(ctx.filesDir, "syncbase.json")

fun loadBase(ctx: Context): Map<String, String> = try {
    val o = JSONObject(baseFile(ctx).readText())
    val m = LinkedHashMap<String, String>()
    o.keys().forEach { m[it] = o.getString(it) }
    m
} catch (e: Exception) { emptyMap() }

fun saveBase(ctx: Context, m: Map<String, String>) {
    val o = JSONObject()
    m.forEach { (k, v) -> o.put(k, v) }
    baseFile(ctx).writeText(o.toString())
}

// ---------- edit times: when was each value typed on this device ----------

/** What this device knows: last value of every key, the time it was typed, and deletions with their time. */
class EditStamps(val vals: MutableMap<String, String>, val times: MutableMap<String, Long>, val gone: MutableMap<String, Long>, var seen: Long = 0L)   // seen = newest sync-file time this device has merged

/**
 * Gives every change its edit time. Store.save() calls [noteSave] after every change (each typed mark);
 * the comparison runs in the background so typing stays smooth. Sync calls [flush] first, so nothing typed is missed.
 */
object EditClock {
    private val lock = Any()
    private val exec = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "edit-clock").apply { isDaemon = true } }
    private val pending = java.util.concurrent.atomic.AtomicReference<Pair<String, Long>?>(null)
    private var cache: EditStamps? = null
    private var cacheDir: File? = null

    private fun file(dir: File) = File(dir, "syncstamps.json")

    private fun readFile(dir: File): EditStamps? = try {
        val o = JSONObject(file(dir).readText())
        fun strs(j: JSONObject?) = LinkedHashMap<String, String>().also { m -> j?.keys()?.forEach { m[it] = j.getString(it) } }
        fun longs(j: JSONObject?) = LinkedHashMap<String, Long>().also { m -> j?.keys()?.forEach { m[it] = j.getLong(it) } }
        EditStamps(strs(o.optJSONObject("v")), longs(o.optJSONObject("t")), longs(o.optJSONObject("g")), o.optLong("s", 0L))
    } catch (e: Exception) { null }

    private fun writeFile(dir: File, st: EditStamps) {
        val o = JSONObject().put("v", JSONObject(st.vals as Map<*, *>)).put("t", JSONObject(st.times as Map<*, *>)).put("g", JSONObject(st.gone as Map<*, *>)).put("s", st.seen)
        val f = file(dir); val tmp = File(dir, "syncstamps.json.tmp")
        tmp.writeText(o.toString()); if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    /** First run after the update: values as they were at the last sync get "unknown time" (0); values changed since get "now". */
    private fun loaded(dir: File): EditStamps {
        cache?.let { if (cacheDir == dir) return it }
        val st = readFile(dir) ?: run {
            val base = try { val o = JSONObject(File(dir, "syncbase.json").readText()); LinkedHashMap<String, String>().also { m -> o.keys().forEach { m[it] = o.getString(it) } } } catch (e: Exception) { LinkedHashMap() }
            EditStamps(LinkedHashMap(base), LinkedHashMap(base.mapValues { 0L }), LinkedHashMap())
        }
        cache = st; cacheDir = dir
        return st
    }

    /** Compare the saved state with what was known: every new or changed value gets [now], every removed one a deletion time. */
    private fun stamp(dir: File, flat: Map<String, String>, now: Long) = synchronized(lock) {
        val st = loaded(dir)
        // an empty state where learners were known = damaged or unread data, never "everything deleted"
        if (flat.keys.none { it.startsWith("L|") } && st.vals.keys.any { it.startsWith("L|") }) return@synchronized
        var changed = !file(dir).exists()
        for ((k, v) in flat) if (st.vals[k] != v) { st.vals[k] = v; st.times[k] = now; st.gone.remove(k); changed = true }
        val removed = st.vals.keys.filter { it !in flat }
        for (k in removed) { st.vals.remove(k); st.times.remove(k); st.gone[k] = now; changed = true }
        if (changed) writeFile(dir, st)
    }

    private fun drain(dir: File) { pending.getAndSet(null)?.let { (json, t) -> try { stamp(dir, flattenState(json), t) } catch (e: Exception) { } } }

    /** Called after every save: the change is timed now, compared in the background. */
    fun noteSave(dir: File, json: String) {
        if (pending.getAndSet(json to System.currentTimeMillis()) == null) exec.execute { drain(dir) }
    }

    /** Before a sync: finish the background work and time anything not timed yet. */
    fun flush(dir: File, json: String) {
        try { exec.submit { drain(dir) }.get() } catch (e: Exception) { }
        stamp(dir, flattenState(json), System.currentTimeMillis())
    }

    fun snapshot(dir: File): EditStamps = synchronized(lock) { val st = loaded(dir); EditStamps(LinkedHashMap(st.vals), LinkedHashMap(st.times), LinkedHashMap(st.gone), st.seen) }

    /** After a sync: what this device now has, with the edit times that came with it (received values keep the OTHER device's time). */
    fun replace(dir: File, st: EditStamps) {
        try { exec.submit { drain(dir) }.get() } catch (e: Exception) { }   // outside the lock: drain needs it
        synchronized(lock) { cache = st; cacheDir = dir; writeFile(dir, st) }
    }

    /**
     * After restoring a backup: its values get "unknown time" (0), older than anything typed and synced since.
     * So a restored old backup can never overwrite newer marks on the other device; it only fills in what is missing.
     */
    fun adoptAsOld(dir: File, json: String) {
        try { exec.submit { drain(dir) }.get() } catch (e: Exception) { }   // outside the lock: drain needs it
        val flat = flattenState(json)
        synchronized(lock) {
            val st = EditStamps(LinkedHashMap(flat), LinkedHashMap(flat.mapValues { 0L }), LinkedHashMap(), cache?.seen ?: (readFile(dir)?.seen ?: 0L))
            cache = st; cacheDir = dir; writeFile(dir, st)
        }
    }
}

// ---------- safety copies and a log of every sync ----------

/** Before a sync changes anything here: a copy of this device's data (the last 60 are kept) and a line in sync-log.txt. */
fun syncSafetyCopy(dir: File, json: String, line: String, keep: Int = 60) {
    try {
        val h = File(dir, "sync-history").also { it.mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        File(h, "before-sync-$stamp.json").writeText(json)
        h.listFiles { f -> f.name.startsWith("before-sync-") }?.sortedByDescending { it.name }?.drop(keep)?.forEach { it.delete() }
        File(h, "sync-log.txt").appendText(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()) + "  " + line + "\n")
    } catch (e: Exception) { }
}

class Conflict(val key: String, val local: String?, val remote: String?, val base: String?)

class SyncOutcome(
    val conflicts: List<Conflict>,
    val fileText: String,          // what to write into the shared file
    val received: Int,             // values this device received from the file
    val sent: Int,                 // values this device sent to the file
    val remoteDevice: String,
    val remoteFlat: Map<String, String>,
    val localFlat: Map<String, String>,
    val remoteIsSyncFile: Boolean,
    val keptMissing: Int = 0,     // values the shared file had lost (old copy?) that were kept, not deleted
    val writeFile: Boolean = sent > 0,   // the shared file must be written (new values, deletions, or first time with edit times)
    val keptNewer: Int = 0,       // values in the file that were OLDER than this device's and were not taken
    val examReceived: Int = 0,    // how many exam marks changed here
    val clockNote: String = ""    // warning when the two devices' clocks disagree
)

/** More values than this missing from the shared file at once = it is an old copy, not real deletions (9 Dec 2026: lost evening of marks). */
const val SYNC_MAX_DELETIONS = 10

fun runSync(ctx: Context, s: Store, remoteText: String, localName: String): SyncOutcome {
    val dir = ctx.filesDir
    SaveQueue.flush()                                   // every change typed so far is saved and has its edit time
    if (s.loadFailed) throw Exception("this device's data file could not be read, so nothing was synced (restore a backup first)")
    if (s.learners.isEmpty() && EditClock.snapshot(dir).vals.keys.any { it.startsWith("L|") })
        throw Exception("this device has no learners now, but it had some at the last sync. Nothing was synced, so nothing is deleted on the other device. Restore a backup first")
    val remoteObj = JSONObject(remoteText)
    val meta = remoteObj.optJSONObject("sync")
    val remoteDevice = meta?.optString("device", "")?.ifEmpty { null } ?: "Other device"
    val fileTime = meta?.optLong("time", 0L) ?: 0L
    val remote = flattenState(remoteText)
    val localJson = s.json()
    EditClock.flush(dir, localJson)                 // everything typed here has its edit time now
    val mine = EditClock.snapshot(dir)
    val local = flattenState(localJson)
    val base = loadBase(ctx)

    // edit times in the file (format 2); an older file without them is read the old way, carefully
    val rStamps = remoteObj.optJSONObject("stamps")
    val rGone = remoteObj.optJSONObject("gone")
    val stampedFile = rStamps != null
    // an OLDER copy than one this device has already merged (Google Drive not caught up yet)
    val staleFile = fileTime > 0 && fileTime < mine.seen
    if (staleFile && !stampedFile)
        throw Exception("Google Drive gave an OLDER copy of the sync file (without edit times). Nothing was changed. Wait a minute with the internet on, then sync again")

    val keys = LinkedHashSet<String>()
    keys.addAll(local.keys); keys.addAll(remote.keys); keys.addAll(base.keys); keys.addAll(mine.gone.keys)
    if (rGone != null) rGone.keys().forEach { keys.add(it) }

    // old-format file: values the other device seems to have deleted; many at once = an old copy (guard of 9 Dec 2026)
    val goneRemote = keys.filter { local[it] != null && remote[it] == null && local[it] == base[it] }
    val newYearThere = remote["S|year"] != null && remote["S|year"] != base["S|year"]
    val goneLearners = goneRemote.filter { it.startsWith("L|") }.map { it.substring(2) }.toSet()
    fun ofGoneLearner(k: String) = (k[0] in "MNB" && k.substringAfter('|').substringBefore('|') in goneLearners)
    val keepMissing = !stampedFile && !newYearThere && goneRemote.count { !ofGoneLearner(it) } > SYNC_MAX_DELETIONS

    // -1 = this side knows nothing about the key; 0 = value from before edit times; >0 = time it was typed / deleted
    fun lt(k: String): Long = if (local[k] != null) (mine.times[k] ?: 0L) else (mine.gone[k] ?: -1L)
    fun rt(k: String): Long {
        val r = remote[k]
        if (stampedFile) return if (r != null) rStamps!!.optLong(k, 0L) else (rGone?.optLong(k, -1L) ?: -1L)
        // old format: a value that differs from the last sync was changed there at the latest when the file was saved
        val b = base[k]
        return when {
            r != null -> if (r == b) 0L else fileTime
            b != null && !keepMissing -> fileTime          // removed there since the last sync
            else -> -1L
        }
    }

    val merged = LinkedHashMap<String, String>()
    val mTimes = LinkedHashMap<String, Long>()
    val mGone = LinkedHashMap<String, Long>()
    val conflicts = mutableListOf<Conflict>()
    var keptNewer = 0
    for (k in keys) {
        val l = local[k]; val r = remote[k]; val b = base[k]
        val a = lt(k); val c = rt(k)
        var v: String?; var t: Long
        when {
            l == r -> { v = l; t = maxOf(a, c) }
            a > c -> { v = l; t = a; if (c > 0 || (r != null && c == 0L && stampedFile)) keptNewer++ }   // typed here later: keep
            c > a -> { v = r; t = c }                                    // typed there later: take
            // same time (both from before edit times): the old way, with the last synced state
            staleFile -> { v = l; t = a }                                // never take an untimed value from an old copy
            l == b -> { v = r; t = c }
            r == b -> { v = l; t = a }
            else -> { conflicts.add(Conflict(k, l, r, b)); v = l; t = a }   // keep this device's value until you decide
        }
        if (v != null) { merged[k] = v; mTimes[k] = maxOf(t, 0L) } else if (t > 0) mGone[k] = t
    }
    val fileFlat = LinkedHashMap<String, String>(merged)
    val fTimes = LinkedHashMap<String, Long>(mTimes)
    val fGone = LinkedHashMap<String, Long>(mGone)
    val newBase = LinkedHashMap<String, String>(merged)
    for (c in conflicts) {
        if (c.remote != null) { fileFlat[c.key] = c.remote; fTimes[c.key] = maxOf(rt(c.key), 0L) } else fileFlat.remove(c.key)   // the file keeps the other device's value
        if (c.base != null) newBase[c.key] = c.base else newBase.remove(c.key)         // so the conflict shows again until decided
    }
    val received = (merged.keys + local.keys).toSet().count { merged[it] != local[it] }
    val sent = (fileFlat.keys + remote.keys).toSet().count { fileFlat[it] != remote[it] }
    val goneChanged = stampedFile && (fGone.keys.any { rGone?.has(it) != true } || fileFlat.keys.any { k -> remote[k] != null && rStamps!!.optLong(k, 0L) != (fTimes[k] ?: 0L) })
    val writeFile = sent > 0 || !stampedFile || goneChanged
    val examKeys = (merged.keys + local.keys).toSet().filter { it.startsWith("B|") && it.endsWith("|3") && merged[it] != local[it] }

    // a safety copy of this device's data before anything here changes, and a line in the sync log
    if (received > 0) {
        val names = local.filterKeys { it.startsWith("L|") }.mapValues { it.value.substringBefore(SYNC_SEP) }
        val exams = examKeys.joinToString("; ") { k -> (names["L|" + k.substring(2).substringBefore('|')] ?: "?") + " " + (local[k] ?: "–") + "→" + (merged[k] ?: "–") }
        syncSafetyCopy(dir, localJson, "with $remoteDevice: received $received, sent $sent" + (if (exams.isNotEmpty()) "; exam marks: $exams" else ""))
    }
    // received values keep the time they were typed on the other device
    val writeTime = maxOf(System.currentTimeMillis(), fileTime + 1)
    EditClock.replace(dir, EditStamps(LinkedHashMap(merged), LinkedHashMap(mTimes), LinkedHashMap(mGone), maxOf(mine.seen, fileTime, if (writeFile) writeTime else 0L)))
    s.applyFlat(merged)
    saveBase(ctx, newBase)
    val now = System.currentTimeMillis()
    val clock = if (fileTime > now + 10 * 60_000L) "  ⚠ $remoteDevice saved the file ${(fileTime - now) / 60_000} min \"in the future\": check that both devices have the right date and time (set automatically)." else ""
    return SyncOutcome(conflicts, flatToJson(fileFlat, localName, fTimes, fGone, writeTime), received, sent, remoteDevice, remote, local, meta != null,
        if (keepMissing) goneRemote.size else 0, writeFile, keptNewer, examKeys.size, clock)
}

/** Apply the user's decisions: key -> true = keep the other device's value, false = keep this device's value. */
fun applyChoices(ctx: Context, s: Store, out: SyncOutcome, keepOther: Map<String, Boolean>) {
    val base = loadBase(ctx).toMutableMap()
    val flat = flattenState(s.json()).toMutableMap()
    for (c in out.conflicts) {
        val keep = keepOther[c.key] ?: continue
        if (c.remote == null) base.remove(c.key) else base[c.key] = c.remote
        if (keep) { if (c.remote == null) flat.remove(c.key) else flat[c.key] = c.remote }
    }
    s.applyFlat(flat)
    saveBase(ctx, base)
}

// ---------- human-readable conflicts ----------
class ConflictView(
    val key: String, val klass: String, val learner: String, val where: String, val item: String,
    val thisValue: String, val otherValue: String, val baseValue: String
)

class SyncSession(val uri: Uri?, val remoteText: String, val out: SyncOutcome, val views: List<ConflictView>)

fun describeConflicts(out: SyncOutcome): List<ConflictView> {
    fun learnerOf(lid: String): Pair<String, String> {
        val p = (out.localFlat["L|$lid"] ?: out.remoteFlat["L|$lid"])?.split(SYNC_SEP)
        return (p?.getOrNull(0) ?: "(unknown learner)") to (((p?.getOrNull(1) ?: "") + " " + (p?.getOrNull(2) ?: "")).trim())
    }
    fun skillsOfLearner(lid: String): List<Skill> = skillsFor((out.localFlat["L|$lid"] ?: out.remoteFlat["L|$lid"])?.split(SYNC_SEP)?.getOrNull(1) ?: "5PS")
    val empty = "(empty)"
    return out.conflicts.map { c ->
        val tag = c.key.substringBefore('|')
        val parts = c.key.substringAfter('|').split('|')
        var klass = ""
        var learner = ""
        var where = ""
        var item = c.key
        var fmt: (String?) -> String = { it ?: empty }
        when (tag) {
            "M" -> {
                val (n, k) = learnerOf(parts.getOrElse(0) { "" }); learner = n; klass = k
                where = "Term " + parts.getOrElse(1) { "?" }
                val si = parts.getOrNull(2)?.toIntOrNull(); val ci = parts.getOrNull(3)?.toIntOrNull()
                val sks = skillsOfLearner(parts.getOrElse(0) { "" })
                item = if (si != null && ci != null && si in sks.indices && ci in sks[si].criteria.indices)
                    "Assessment grid · ${sks[si].name} · ${sks[si].criteria[ci]}" else "Assessment grid"
            }
            "N" -> {
                val (n, k) = learnerOf(parts.getOrElse(0) { "" }); learner = n; klass = k
                where = "Term " + parts.getOrElse(1) { "?" }
                val si = parts.getOrNull(2)?.toIntOrNull()
                val sks = skillsOfLearner(parts.getOrElse(0) { "" })
                item = "Assessment grid note · " + (if (si != null && si in sks.indices) sks[si].name else "")
            }
            "B" -> {
                val (n, k) = learnerOf(parts.getOrElse(0) { "" }); learner = n; klass = k
                where = "Term " + parts.getOrElse(1) { "?" }
                val f = parts.getOrElse(2) { "" }
                item = "Marks notebook · " + when (f) {
                    "0" -> "Oral mark"; "1" -> "Reading mark"; "2" -> "Writing mark"; "3" -> "Exam mark"
                    "4" -> "Bonus points"; "bt" -> "Bonus goes to"; "r" -> "Remark"; "st" -> "Stars (grid)"; "pt" -> "Participation points"; "ab" -> "Absences"; "la" -> "Late arrivals"; else -> f
                }
                if (f == "r") fmt = { v -> if (v == null) empty else remarkText(v, "") }
                if (f == "bt") fmt = { v -> when (v) { "1" -> "Reading"; "2" -> "Writing"; null -> empty; else -> "Oral" } }
            }
            "L" -> {
                val (n, k) = learnerOf(parts.getOrElse(0) { "" }); learner = n; klass = k
                where = "Learner list"
                item = "Learner details (name · level · group · gender · school)"
                fmt = { v -> v?.split(SYNC_SEP)?.joinToString(" · ") ?: "(removed)" }
            }
            "R" -> { where = "Game results"; item = "Game result" }
            "S" -> { where = "Header"; item = "Header · " + parts.getOrElse(0) { "" } }
            "C" -> { where = "School list"; item = "School name" }
        }
        ConflictView(c.key, klass, learner, where, item, fmt(c.local), fmt(c.remote), fmt(c.base))
    }
}

fun buildConflictReport(items: List<ConflictView>, thisName: String, otherName: String): ByteArray {
    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    fun t(v: String, st: Int = 3) = XCell(text = v, style = st)
    val info: List<List<XCell?>> = listOf(
        listOf(t("Sync conflict report", 1), t(stamp, 1)),
        listOf(t("Compared"), t("$thisName and $otherName")),
        listOf(t("Conflicts"), t(items.size.toString())),
        listOf(),
        listOf(XCell(text = "These items were changed on both devices, differently, since the last sync. Nothing was overwritten.")),
        listOf(XCell(text = "Decide in the app (Sync dialog) which value to keep. Until then the $thisName value stays here and the $otherName value stays in the shared file."))
    )
    val rows = mutableListOf<List<XCell?>>()
    rows.add(listOf("#", "Class", "Learner", "Where", "Item", "$thisName value", "$otherName value", "Last synced value").map { t(it, 1) })
    items.forEachIndexed { i, c ->
        rows.add(listOf(XCell(num = (i + 1).toDouble(), style = 2), t(c.klass), t(c.learner), t(c.where), t(c.item), t(c.thisValue, 2), t(c.otherValue, 2), t(c.baseValue, 2)))
    }
    return writeXlsx(listOf(
        XSheet("Info", info, listOf(24.0, 60.0), 0, ""),
        XSheet("Conflicts", rows, listOf(5.0, 10.0, 26.0, 12.0, 60.0, 22.0, 22.0, 22.0), 3, "")
    ))
}
