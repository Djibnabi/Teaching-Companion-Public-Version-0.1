package com.teacher.companion

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.floor
import kotlin.math.roundToInt

// ---------- Model ----------
data class Learner(val id: String, val name: String, val level: String, val group: String, val gender: String = "", val school: String = "")
class School(val id: String, val name: String)
/** One finished game played in Learner mode (kept on this device, shown to the teacher only). */
class GameResult(val id: String, val time: Long, val learnerId: String, val learnerName: String, val level: String, val group: String,
                 val lesson: String, val game: String, val type: String, val mode: String, val correct: Int, val total: Int,
                 val term: Int = 0, val feeds: String = "")
class Skill(val name: String, val criteria: List<String>)

val Levels = listOf("3PS", "4PS", "5PS")
val AllGroups = listOf("A", "B", "C", "D", "E", "F")
/** How many classes per level are shown (2 to 6). Grows when a class is added or when learners of a later class arrive (sync, import). */
var groupsShown by mutableStateOf(2)
val Groups: List<String> get() = AllGroups.take(groupsShown.coerceIn(2, AllGroups.size))
val Keys = listOf("A" to "Full Mastery.", "B" to "Acceptable Mastery.", "C" to "Partial Mastery.", "D" to "Minimum Mastery")
/** Game score to letter: at least 90 = A, 75 = B, 50 = C, otherwise D. */
const val GradeA = 90
const val GradeB = 75
const val GradeC = 50
val Rating = mapOf("A" to 100, "B" to 75, "C" to 50, "D" to 25)
val TermNames = listOf("1st Term.", "2nd Term.", "3rd Term.")

val Skills5 = listOf(
    Skill("Oral Interaction", listOf(
        "1. Demonstrate interest in the topic when listening.",
        "2. Recognize the general idea and paralinguistic features in context.",
        "3. Understand the meaning of the oral message.",
        "4. Select appropriate words, expressions, simple sentences and paralinguistic features to interact orally.",
        "5. Use correct pronunciation.",
        "6. Use intonation appropriately with: simple sentences, wh-questions, yes/no-questions, exclamations.",
        "7. Demonstrate positive attitude towards the interlocutor.")),
    Skill("Written Comprehension", listOf(
        "1a. Read a simple message of about 40 words: Decode expressions / phrases and sentences accurately.",
        "1b. Use intonation appropriately with: simple sentences, wh-questions, yes/no-questions, exclamations.",
        "1c. Apply punctuation marks accurately when reading.",
        "2. Recognize the general idea in context.",
        "3. Recognize some specific information in context.",
        "4. Understand the meaning of the written message.",
        "5. Appreciate reading.")),
    Skill("Written Production", listOf(
        "1. Use the relevant information accurately.",
        "2a. Use the writing mechanics accurately: Capitalization.",
        "2b. Punctuation.",
        "2c. Word order (simple sentences).",
        "2d. Spelling.",
        "2e. Subject-verb agreement.",
        "3. Produce a written message of about 20 words.",
        "4. Appreciate others’ writings."))
)

/** The old 5PS grid had 4 skills (Oral, Reading Performance, Reading Comprehension, Written Production). Where an old criterion means the same as a new one, the mark moves
 *  there; the rest is kept untouched under "old5|..." so nothing is ever lost. old (skill, criterion) -> new (skill, criterion). */
private val Grid5Move = mapOf(
    (0 to 0) to (0 to 0), (0 to 1) to (0 to 1), (0 to 3) to (0 to 3),
    (1 to 1) to (1 to 0), (1 to 3) to (1 to 1), (1 to 2) to (1 to 2),
    (2 to 0) to (1 to 3), (2 to 1) to (1 to 4),
    (3 to 0) to (2 to 0), (3 to 1) to (2 to 6), (3 to 2) to (2 to 3), (3 to 3) to (2 to 2)
)
private val Grid5NoteMove = mapOf(0 to 0, 2 to 1, 3 to 2)

/** Year 3 evaluation grid (the official one). Sub-criteria of 2 are separate boxes. */
val Skills3 = listOf(
    Skill("Oral Interaction", listOf(
        "1. Demonstrate the attitude of an attentive listener.",
        "2. Recognize the meaning of words and expressions using phonemic awareness, paralinguistic features and visuals.",
        "3. Infer the topic of the oral message.",
        "4. Use paralinguistic features according to the context.",
        "5. Select appropriate words, or expressions and paralinguistic features to interact orally.")),
    Skill("Written Comprehension", listOf(
        "1. Demonstrate respect to peers’ readings.",
        "2. Read a simple message of about 30 words using the decoding strategies.",
        "3. Apply punctuation marks accurately when reading.",
        "4. Sound letters, or words or expressions or sentences correctly.",
        "5. Recognize the meaning of word, or expressions or sentences using the context and visuals.",
        "6. Infer the topic of the reading passage.")),
    Skill("Written Production", listOf(
        "1. Value others’ writings.",
        "2a. Implement the features of writing: Shaping",
        "2b. Alignment", "2c. Sizing", "2d. Spacing between letters and between words.",
        "3. Achieve readability."))
)

/** Year 4 evaluation grid (the official one). Sub-criteria of 4 are separate boxes. */
val Skills4 = listOf(
    Skill("Oral Interaction", listOf(
        "1. Demonstrate the attitude of an attentive listener.",
        "2. Recognize the meaning of words, expressions or sentences using phonemic awareness, paralinguistic features and visuals.",
        "3. Infer the topic of the oral message.",
        "4. Use paralinguistic features according to the context.",
        "5. Select appropriate words, expressions, or sentences and paralinguistic features to interact orally.")),
    Skill("Written Comprehension", listOf(
        "1. Demonstrate respect to peers’ readings.",
        "2. Use the decoding strategies appropriately.",
        "3. Read short texts of about 40 words using the decoding strategies.",
        "4. Apply punctuation marks accurately when reading.",
        "5. Infer the meaning of words, expressions and sentences using the context and visuals.",
        "6. Recognize the topic of the reading passage.")),
    Skill("Written Production", listOf(
        "1. Demonstrate respect to others’ writings.",
        "2. Recognize the components of the form.",
        "3. Complete the form with the right piece of information.",
        "4a. Apply the features of correct handwriting to achieve readability: Write consistently on the line and within lines.",
        "4b. Form all letters and numbers correctly.",
        "4c. Leave spaces between words and letters.",
        "4d. Leave spaces between words in sentences.",
        "4e. Distinguish between tall and short letters and those that sit beneath the line.",
        "4f. Use capitals where appropriate."))
)

/** The official evaluation grid of each level. */
fun skillsFor(level: String): List<Skill> = when (level) { "3PS" -> Skills3; "4PS" -> Skills4; else -> Skills5 }
/** Which game feed ("rc" / "wp") fills this skill, by its name. */
fun feedOfSkill(sk: Skill?): String? = when {
    sk == null -> null
    sk.name.contains("Comprehension") -> "rc"
    sk.name.contains("Production") -> "wp"
    else -> null
}

val Gold = Color(0xFFFFD54F)
// One colour per term: Term 1 blue, Term 2 green, Term 3 orange
val TermColors = listOf(Color(0xFF42A5F5), Color(0xFF66BB6A), Color(0xFFFF7043))
val BoyColor = Color(0xFF1E88E5)
val GirlColor = Color(0xFFEC407A)
val BonusPlus = Color(0xFF1E88E5)
val BonusMinus = Color(0xFFD32F2F)

fun letterColor(l: String?) = when (l) {
    "A" -> Color(0xFF2E7D32); "B" -> Color(0xFF1565C0); "C" -> Color(0xFFEF6C00); "D" -> Color(0xFFC62828)
    else -> Color(0xFFE0E0E0)
}

// ---------- Remarks (he / she is chosen automatically from the learner's gender) ----------
val RemarkCodes = listOf("exc", "vg", "g", "gla", "mwm")

fun remarkText(code: String, gender: String): String = when (code) {
    "exc" -> "An excellent pupil."
    "vg" -> "A very good pupil."
    "g" -> "A good pupil."
    "gla" -> "Average."
    "mwm" -> "Not enough."
    else -> code   // older free-text remarks are kept as they were
}

fun fmtMark(d: Double): String = if (d == floor(d)) d.toInt().toString() else "%.1f".format(Locale.US, d)

fun saveToDownloads(ctx: Context, name: String, mime: String, bytes: ByteArray): String {
    if (Build.VERSION.SDK_INT >= 29) {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/TeachingCompanion")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
        return "Downloads/TeachingCompanion/$name"
    }
    val dir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "exports").also { it.mkdirs() }
    File(dir, name).writeBytes(bytes)
    return dir.path + "/" + name
}

/** One background writer for the data file (shared by every Store, so a new screen never reads a half-saved state). */
object SaveQueue {
    private val exec = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "tc-save").apply { isDaemon = true } }
    private val newest = java.util.concurrent.atomic.AtomicLong(0)
    @Volatile var lastError = ""
    fun submit(make: () -> String, write: (String) -> Unit, done: () -> Unit) {
        val n = newest.incrementAndGet()
        exec.execute {
            try { if (newest.get() == n) write(make()) }       // an older save is skipped when a newer one is waiting
            catch (e: Throwable) { lastError = e.message ?: e.toString() }
            finally { done() }
        }
    }
    /** Waits until everything asked to be saved is on disk. */
    fun flush() { try { exec.submit { }.get() } catch (e: Exception) { } }
}

// ---------- Store ----------
class Store(private val ctx: Context) {
    val learners = mutableStateListOf<Learner>()
    val marks = mutableStateMapOf<String, String>()   // learner|term|skill|criterion -> A..D
    val notes = mutableStateMapOf<String, String>()   // learner|term|skill -> note
    val nb = mutableStateMapOf<String, String>()      // marks notebook: learner|term|field -> value
    var grid5v2 = true                                    // false only for files saved before the official 5PS grid
    var directorate by mutableStateOf("")
    val schools = mutableStateListOf<School>()
    var curSchool by mutableStateOf("")                 // the school shown on this device (not synced)
    private var schoolFallback by mutableStateOf("")
    /** Name of the current school: this is what the headers of the grid, PDFs and Excel files show. */
    var school: String
        get() = schools.firstOrNull { it.id == curSchool }?.name ?: schoolFallback
        set(v) { val i = schools.indexOfFirst { it.id == curSchool }; if (i >= 0) schools[i] = School(schools[i].id, v) else schoolFallback = v }
    var learnerPin by mutableStateOf("")                // teacher PIN that leaves Learner mode (not synced)
    var teacherLock by mutableStateOf(false)            // ask for the PIN before the Teacher area opens (not synced)
    val trash = mutableStateListOf<Learner>()           // deleted learners, can be restored (their marks are kept until deleted for good)
    val seats = mutableStateMapOf<String, String>()     // level|group|row,col -> learner id (seating plan)
    val tt = mutableStateMapOf<String, String>()        // timetable + school calendar (see Timetable.kt), synced
    val results = mutableStateListOf<GameResult>()
    var year by mutableStateOf("2026/2027")
    var teacher by mutableStateOf("")
    var themeMode by mutableStateOf("system")
    var syncUri by mutableStateOf("")        // the shared file used to sync with another device
    var syncStatus by mutableStateOf("")
    var conflictCount by mutableStateOf(0)
    var recent by mutableStateOf(listOf<String>())   // the last learners opened (ids, newest first; this device only)

    // ----- Undo: every change made through setMark / nset is remembered (in memory only) and can be taken back -----
    class UndoChange(val mark: Boolean, val key: String, val old: String?)
    class UndoStep(val label: String, val changes: MutableList<UndoChange>, val at: Long)
    val undoSteps = mutableStateListOf<UndoStep>()
    var editTick by mutableStateOf(0L)                 // time of the last change made by the teacher (not by a sync)
    var onEdit: (() -> Unit)? = null                   // the tablet remembers the time (for the "not synced yet" dot)
    private fun record(mark: Boolean, key: String, old: String?, label: String) {
        val now = System.currentTimeMillis()
        val last = undoSteps.lastOrNull()
        when {
            // several changes from one tap (attendance, "fill from games"...) become one step
            last != null && now - last.at < 400 -> { if (last.changes.none { it.mark == mark && it.key == key }) last.changes.add(UndoChange(mark, key, old)) }
            // typing in the same box: keep the value from before the typing started
            last != null && now - last.at < 4000 && last.changes.size == 1 && last.changes[0].mark == mark && last.changes[0].key == key ->
                undoSteps[undoSteps.lastIndex] = UndoStep(label, last.changes, now)
            else -> { undoSteps.add(UndoStep(label, mutableListOf(UndoChange(mark, key, old)), now)); while (undoSteps.size > 30) undoSteps.removeAt(0) }
        }
        editTick = now
        onEdit?.invoke()
    }
    /** Takes back the last change. Returns what was undone, or null when there is nothing to undo. */
    fun undo(): String? {
        val st = undoSteps.removeLastOrNull() ?: return null
        st.changes.asReversed().forEach { c ->
            val m = if (c.mark) marks else nb
            if (c.old == null) m.remove(c.key) else m[c.key] = c.old
        }
        editTick = System.currentTimeMillis(); onEdit?.invoke()
        save()
        return st.label
    }
    private fun nameOf(lid: String) = learners.firstOrNull { it.id == lid }?.name ?: trash.firstOrNull { it.id == lid }?.name ?: ""
    fun openedLearner(lid: String) { recent = (listOf(lid) + recent.filter { it != lid }).take(5); save() }
    var lastAutoBackup = 0L                    // when the weekly automatic backup was last made (this device only, not synced)
    private val file get() = File(ctx.filesDir, "data2.json")
    fun dir(): File = ctx.filesDir

    fun key(lid: String, term: Int, si: Int, ci: Int) = "$lid|$term|$si|$ci"
    fun nkey(lid: String, term: Int, si: Int) = "$lid|$term|$si"

    fun loadFrom(text: String) {
        val o = JSONObject(text)
        learners.clear(); marks.clear(); notes.clear(); nb.clear(); schools.clear(); results.clear(); trash.clear(); seats.clear(); tt.clear()
        o.optJSONObject("settings")?.let {
            groupsShown = maxOf(2, it.optInt("groups", 2)); directorate = it.optString("directorate", directorate); school = it.optString("school", school)
            year = it.optString("year", year); teacher = it.optString("teacher", teacher)
            themeMode = it.optString("theme", "system")
            syncUri = it.optString("syncUri", "")
            syncStatus = it.optString("syncStatus", "")
            curSchool = it.optString("curSchool", "")
            learnerPin = it.optString("pin", "")
            teacherLock = it.optBoolean("tlock", false)
            lastAutoBackup = it.optLong("lastAuto", 0L)
            grid5v2 = it.optBoolean("grid5v2", false)
            recent = it.optString("recent", "").split(",").filter { x -> x.isNotEmpty() }
        } ?: run { grid5v2 = false }
        o.optJSONArray("schools")?.let { a -> for (i in 0 until a.length()) { val j = a.getJSONObject(i); schools.add(School(j.getString("id"), j.getString("name"))) } }
        o.optJSONArray("learners")?.let { la ->
            for (i in 0 until la.length()) {
                val j = la.getJSONObject(i)
                learners.add(Learner(j.getString("id"), j.getString("name"), j.getString("level"), j.getString("group"), j.optString("gender", ""), j.optString("school", "")))
            }
        }
        // Older files had no terms: "learner|skill|criterion" and "learner|skill". They become Term 1.
        o.optJSONObject("marks")?.let { m ->
            m.keys().forEach { k ->
                val p = k.split("|")
                val nk = if (p.size == 3) "${p[0]}|1|${p[1]}|${p[2]}" else k
                marks[nk] = m.getString(k)
            }
        }
        o.optJSONObject("notes")?.let { m ->
            m.keys().forEach { k ->
                val p = k.split("|")
                val nk = if (p.size == 2) "${p[0]}|1|${p[1]}" else k
                notes[nk] = m.getString(k)
            }
        }
        o.optJSONObject("nb")?.let { m -> m.keys().forEach { nb[it] = m.getString(it) } }
        o.optJSONObject("seats")?.let { m -> m.keys().forEach { seats[it] = m.getString(it) } }
        o.optJSONObject("tt")?.let { m -> m.keys().forEach { tt[it] = m.getString(it) } }
        o.optJSONArray("trash")?.let { la ->
            for (i in 0 until la.length()) {
                val j = la.getJSONObject(i)
                trash.add(Learner(j.getString("id"), j.getString("name"), j.getString("level"), j.getString("group"), j.optString("gender", ""), j.optString("school", "")))
            }
        }
        o.optJSONArray("results")?.let { a ->
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                results.add(GameResult(j.getString("id"), j.optLong("time"), j.optString("lid"), j.optString("ln"), j.optString("level"), j.optString("group"),
                    j.optString("lesson"), j.optString("game"), j.optString("type"), j.optString("mode"), j.optInt("c"), j.optInt("t"), j.optInt("term"), j.optString("feeds")))
            }
        }
        migrateGrid5()
        ensureSchools()
    }

    /** One time: moves the marks of 5PS learners from the old grid to the official one (see Grid5Move). */
    private fun migrateGrid5() {
        if (grid5v2) return
        grid5v2 = true
        val ids = learners.filter { it.level == "5PS" }.map { it.id }.toSet()
        if (ids.isEmpty()) return
        val old = marks.entries.filter { e -> e.key.split("|").let { p -> p.size == 4 && p[0] in ids && !e.key.startsWith("old5|") } }.map { it.key to it.value }
        old.forEach { marks.remove(it.first) }
        old.forEach { (k, v) ->
            val p = k.split("|"); val to = Grid5Move[(p[2].toIntOrNull() ?: -1) to (p[3].toIntOrNull() ?: -1)]
            marks["old5|$k"] = v
            if (to != null) marks["${p[0]}|${p[1]}|${to.first}|${to.second}"] = v
        }
        val oldN = notes.entries.filter { e -> e.key.split("|").let { p -> p.size == 3 && p[0] in ids } }.map { it.key to it.value }
        oldN.forEach { notes.remove(it.first) }
        oldN.forEach { (k, v) ->
            val p = k.split("|"); notes["old5|$k"] = v
            Grid5NoteMove[p[2].toIntOrNull() ?: -1]?.let { notes["${p[0]}|${p[1]}|$it"] = v }
        }
    }

    /** Makes sure at least one school exists and that the current one is valid (older files had a single school). */
    fun ensureSchools() {
        if (schools.isEmpty()) schools.add(School("main", schoolFallback.ifBlank { "My school" }))
        if (schools.none { it.id == curSchool }) curSchool = schools[0].id
    }

    /** Which school a learner belongs to (learners saved before schools existed belong to the first one). */
    fun schoolOf(l: Learner): String = l.school.ifEmpty { schools.firstOrNull()?.id ?: "" }

    fun setCurrentSchool(id: String) { if (schools.any { it.id == id }) { curSchool = id; save() } }
    fun addSchool(name: String): Boolean {
        val n = name.trim(); if (n.isEmpty() || schools.any { it.name.equals(n, true) }) return false
        val s = School(UUID.randomUUID().toString().take(8), n); schools.add(s); curSchool = s.id; save(); return true
    }
    fun renameSchool(id: String, name: String) {
        val i = schools.indexOfFirst { it.id == id }; if (i >= 0 && name.isNotBlank()) { schools[i] = School(id, name.trim()); save() }
    }
    fun schoolLearnerCount(id: String) = learners.count { schoolOf(it) == id }
    /** Only an empty school can be removed, and the last one never. */
    fun deleteSchool(id: String): Boolean {
        if (schools.size <= 1 || schoolLearnerCount(id) > 0) return false
        schools.removeAll { it.id == id }; ensureSchools(); save(); return true
    }

    /** true when the data file could not be read: nothing is saved over it and sync is refused (it would look like everything was deleted). */
    var loadFailed = false
        private set
    var loadNote = ""
    fun load() {
        SaveQueue.flush()                                    // a save still being written (e.g. just before the tablet turned) comes first
        if (!file.exists()) return
        try { loadFrom(file.readText()); if (ensureNumbers()) save(); return } catch (e: Exception) { }
        // damaged file: keep it aside, then take the newest safety copy made before a sync
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
        try { file.copyTo(File(ctx.filesDir, "data2-damaged-$stamp.json"), true) } catch (e: Exception) { }
        val copies = File(ctx.filesDir, "sync-history").listFiles { f -> f.name.startsWith("before-sync-") }?.sortedByDescending { it.name } ?: emptyList()
        for (c in copies) {
            try { loadFrom(c.readText()); loadNote = "The data file was damaged. Your data was brought back from the safety copy ${c.name} (the damaged file was kept as data2-damaged-$stamp.json)."; return } catch (e: Exception) { }
        }
        loadFailed = true
        loadNote = "The data file could not be read. Nothing was changed or synced. It was kept as data2-damaged-$stamp.json: restore a backup."
    }
    fun restore(text: String) {
        val u = syncUri; val st = syncStatus; val cs = curSchool; val pn = learnerPin; val tl = teacherLock; val la = lastAutoBackup; val rc = recent   // these belong to this device, not to the backup
        loadFrom(text)
        syncUri = u; syncStatus = st; learnerPin = pn; teacherLock = tl; lastAutoBackup = la; recent = rc
        if (schools.any { it.id == cs }) curSchool = cs
        loadFailed = false; loadNote = ""
        save(); SaveQueue.flush()
        EditClock.adoptAsOld(ctx.filesDir, json())          // a restored backup is OLD: it only fills gaps, never overwrites newer marks
    }

    fun json(): String {
        val o = JSONObject()
        o.put("settings", JSONObject().put("groups", groupsShown).put("directorate", directorate).put("school", school).put("year", year).put("teacher", teacher).put("theme", themeMode)
            .put("syncUri", syncUri).put("syncStatus", syncStatus).put("curSchool", curSchool).put("pin", learnerPin).put("tlock", teacherLock).put("grid5v2", grid5v2).put("lastAuto", lastAutoBackup).put("recent", recent.joinToString(",")))
        o.put("schools", JSONArray().apply { schools.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } })
        o.put("learners", JSONArray().apply { learners.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("level", it.level).put("group", it.group).put("gender", it.gender).put("school", it.school)) } })
        o.put("results", JSONArray().apply { results.forEach { put(JSONObject().put("id", it.id).put("time", it.time).put("lid", it.learnerId).put("ln", it.learnerName).put("level", it.level).put("group", it.group)
            .put("lesson", it.lesson).put("game", it.game).put("type", it.type).put("mode", it.mode).put("c", it.correct).put("t", it.total).put("term", it.term).put("feeds", it.feeds)) } })
        o.put("marks", JSONObject().apply { marks.forEach { (k, v) -> put(k, v) } })
        o.put("notes", JSONObject().apply { notes.forEach { (k, v) -> put(k, v) } })
        o.put("nb", JSONObject().apply { nb.forEach { (k, v) -> put(k, v) } })
        o.put("seats", JSONObject().apply { seats.forEach { (k, v) -> put(k, v) } })
        o.put("tt", JSONObject().apply { tt.forEach { (k, v) -> put(k, v) } })
        o.put("trash", JSONArray().apply { trash.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("level", it.level).put("group", it.group).put("gender", it.gender).put("school", it.school)) } })
        return o.toString()
    }

    /**
     * Saves in the background so a tap or a typed mark never waits for the whole file to be written
     * (on the tablet that took tens of milliseconds per keystroke). A frozen copy of the data is taken at once,
     * then written by one background thread, in order; when several saves are waiting only the newest is written.
     * Everything that needs the file up to date (load, sync, restore, closing the app) calls [SaveQueue.flush] first.
     */
    fun save() {
        if (loadFailed) return                               // never write an empty state over an unreadable file
        ensureNumbers()                                      // new learners (added here, imported or synced) get their fixed class number
        val snap = Snapshot.takeSnapshot()
        SaveQueue.submit({ snap.enter { json() } }, { j -> writeFile(j) }, { snap.dispose() })
    }
    private fun writeFile(j: String) {
        val tmp = File(ctx.filesDir, "data2.json.tmp")      // write whole, then swap: a crash can never leave half a file
        tmp.writeText(j); if (!tmp.renameTo(file)) { file.writeText(j); tmp.delete() }
        EditClock.noteSave(ctx.filesDir, j)                 // every change gets the time it was typed (sync: newest wins)
    }

    /** Lower-case, accent-free, single-spaced text used for name search and matching. */
    fun norm(x: String): String =
        Normalizer.normalize(x, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim().replace(Regex("\\s+"), " ")

    /**
     * The learner's class number, FIXED for the school year (printed on exam papers, read by the test checker).
     * Stored in the notebook as "<id>|0|num", so it syncs like any other value. Set once by [ensureNumbers]:
     * the first time a class is numbered it follows the class order; a learner added later gets the next free number,
     * and removing a learner never shifts the others. A new school year (notebook cleared) numbers the classes again.
     */
    fun numberOf(l: Learner): Int = nb["${l.id}|0|num"]?.toIntOrNull()
        ?: (classLearners(l.level, l.group).indexOfFirst { it.id == l.id } + 1)

    /** Gives every learner without a class number the next free one of their class; mends duplicates (two devices added learners at once). Returns true when something changed. */
    fun ensureNumbers(): Boolean {
        (learners + trash).forEach { l -> val n = AllGroups.indexOf(l.group) + 1; if (n > groupsShown) groupsShown = n }
        var changed = false
        val all = learners + trash.filter { t -> learners.none { it.id == t.id } }
        for (ls in all.groupBy { Triple(schoolOf(it), it.level, it.group) }.values) {
            val num = HashMap<String, Int>()
            ls.forEach { l -> nb["${l.id}|0|num"]?.toIntOrNull()?.takeIf { it > 0 }?.let { num[l.id] = it } }
            // the same number twice: a learner in the class keeps it before one in the trash, then the smaller id (the same choice on every device); the other gets a new one
            val active = learners.map { it.id }.toSet()
            num.entries.groupBy { it.value }.values.filter { it.size > 1 }.forEach { d -> d.sortedWith(compareBy({ it.key !in active }, { it.key })).drop(1).forEach { num.remove(it.key) } }
            var next = (num.values.maxOrNull() ?: 0) + 1
            for (l in ls) if (l.id !in num && l.id in active) { num[l.id] = next++ }
            for ((id, n) in num) { val k = "$id|0|num"; if (nb[k] != n.toString()) { nb[k] = n.toString(); changed = true } }
        }
        return changed
    }

    fun backup(): String {
        save()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return saveToDownloads(ctx, (if (learnerSide) "" else "teacher-") + "backup-$stamp.json", "application/json", json().toByteArray())
    }

    /** Once a week (when the app opens) a backup is saved by itself. Returns where it went, or null when none was due (or there is nothing to save yet). */
    fun autoBackupIfDue(now: Long = System.currentTimeMillis()): String? {
        if (learners.isEmpty()) return null
        if (now - lastAutoBackup < 7L * 24 * 60 * 60 * 1000) return null
        return try {
            lastAutoBackup = now
            val where = backup()      // backup() saves the app data (with the new date) first
            where
        } catch (e: Exception) { null }
    }

    fun classLearners(level: String, group: String) = learners.filter { it.level == level && it.group == group && schoolOf(it) == curSchool }

    fun addResult(r: GameResult) { results.add(r); save() }
    fun removeResults(ids: Set<String>) { if (ids.isNotEmpty() && results.removeAll { it.id in ids }) save() }

    /** Game results of the learners of the current school (results of other schools stay hidden and untouched). */
    fun resultsHere(): List<GameResult> = results.filter { r ->
        val l = learners.firstOrNull { it.id == r.learnerId }
        if (l == null) schools.size <= 1 else schoolOf(l) == curSchool
    }
    fun clearResultsHere() { val ids = resultsHere().map { it.id }.toSet(); results.removeAll { it.id in ids }; save() }

    /** Game score (0-100) of a learner for one term, over the TEST-mode games (practice never counts) that count towards "rc" (Reading Comprehension) or "wp" (Written Production). */
    fun gameScore(lid: String, term: Int, feeds: String): Int? {
        val rs = results.filter { r -> r.learnerId == lid && r.term == term && r.mode == "test" && r.total > 0 && resultTags(r).any { it == feeds || it.startsWith("$feeds:") } }
        if (rs.isEmpty()) return null
        return (rs.sumOf { it.correct } * 100.0 / rs.sumOf { it.total }).roundToInt()
    }
    /** A game feeds a whole skill ("rc", "wp") or single criteria of it ("wp:3" = the 3rd criterion of Written Production; several, separated by commas). */
    private fun resultTags(r: GameResult) = r.feeds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    /** Score (0-100) of one criterion: Test-mode games that name this criterion, plus games that feed the whole skill. */
    fun critScore(lid: String, term: Int, feed: String, ci: Int): Int? {
        val rs = results.filter { r -> r.learnerId == lid && r.term == term && r.mode == "test" && r.total > 0 && resultTags(r).any { it == feed || it == "$feed:${ci + 1}" } }
        if (rs.isEmpty()) return null
        return (rs.sumOf { it.correct } * 100.0 / rs.sumOf { it.total }).roundToInt()
    }
    /** Fills each criterion of a skill from its own game score. Empty boxes only, unless overwrite. Criteria without game results are left alone. */
    fun applyGameSkill(lid: String, term: Int, si: Int, overwrite: Boolean = false): Int {
        val sk = skillsOf(lid).getOrNull(si) ?: return 0
        val feed = feedOfSkill(sk) ?: return 0
        var n = 0
        sk.criteria.indices.forEach { ci ->
            val p = critScore(lid, term, feed, ci) ?: return@forEach
            val k = key(lid, term, si, ci); val letter = letterFor(p)
            if (overwrite || marks[k] == null) { if (marks[k] != letter) n++; marks[k] = letter }
        }
        if (n > 0) save()
        return n
    }
    /** "criterion 3: 80% → B" lines, only for criteria that have results. */
    fun critDetail(lid: String, term: Int, si: Int): String {
        val sk = skillsOf(lid).getOrNull(si) ?: return ""
        val feed = feedOfSkill(sk) ?: return ""
        return sk.criteria.indices.mapNotNull { ci -> critScore(lid, term, feed, ci)?.let { "${ci + 1}: $it% → ${letterFor(it)}" } }.joinToString("   ")
    }
    fun letterFor(p: Int): String = when { p >= GradeA -> "A"; p >= GradeB -> "B"; p >= GradeC -> "C"; else -> "D" }
    /** Fills only the EMPTY criteria of a skill with the suggested letter. Typed marks are never changed. Returns how many were filled. */
    fun skillsOf(lid: String): List<Skill> = skillsFor(learners.firstOrNull { it.id == lid }?.level ?: "5PS")
    /** Index of the skill that a game feed fills for this learner's level, or -1. */
    fun feedSkill(lid: String, feed: String): Int = skillsOf(lid).indexOfFirst { feedOfSkill(it) == feed }
    fun importNames(names: List<String>, level: String, group: String): Int {
        var n = 0
        names.forEach { nm ->
            if (learners.none { it.level == level && it.group == group && it.name.equals(nm, true) }) {
                learners.add(Learner(UUID.randomUUID().toString(), nm, level, group, "", curSchool)); n++
            }
        }
        save(); return n
    }

    fun setGender(id: String, g: String) {
        val i = learners.indexOfFirst { it.id == id }
        if (i >= 0) { learners[i] = learners[i].copy(gender = g); save() }
    }

    fun renameLearner(id: String, name: String) {
        val i = learners.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) { learners[i] = learners[i].copy(name = name.trim()); save() }
    }

    /** Moves the learner to the trash. Marks stay stored, so "Restore" brings everything back. */
    fun deleteLearner(id: String) {
        learners.firstOrNull { it.id == id }?.let { trash.add(it) }
        learners.removeAll { it.id == id }
        seats.keys.filter { seats[it] == id }.forEach { seats.remove(it) }
        save()
    }

    fun restoreLearner(id: String) {
        val l = trash.firstOrNull { it.id == id } ?: return
        trash.remove(l); learners.add(l); save()
    }

    /** Deletes a trashed learner and all their marks for good. */
    fun purgeLearner(id: String) {
        trash.removeAll { it.id == id }
        marks.keys.filter { it.startsWith("$id|") }.forEach { marks.remove(it) }
        notes.keys.filter { it.startsWith("$id|") }.forEach { notes.remove(it) }
        nb.keys.filter { it.startsWith("$id|") }.forEach { nb.remove(it) }
        results.removeAll { it.learnerId == id }
        save()
    }

    /** New school year: a backup is saved first, then marks, notes, notebook and game results are cleared. Learners and seats stay. */
    fun newYear(label: String): String {
        val where = backup()
        marks.clear(); notes.clear(); nb.clear(); results.clear()
        if (label.isNotBlank()) year = label.trim()
        save()
        return where
    }

    // ----- Assessment grid (per term) -----
    fun setMark(lid: String, term: Int, si: Int, ci: Int, letter: String?) {
        val k = key(lid, term, si, ci)
        if (marks[k] != letter) record(true, k, marks[k], nameOf(lid) + ": " + (skillsOf(lid).getOrNull(si)?.name ?: "grid") + " criterion ${ci + 1} → " + (letter ?: "empty"))
        if (letter == null) marks.remove(key(lid, term, si, ci)) else marks[key(lid, term, si, ci)] = letter
        save()
    }

    fun cycle(lid: String, term: Int, si: Int, ci: Int) {
        setMark(lid, term, si, ci, when (marks[key(lid, term, si, ci)]) { null -> "A"; "A" -> "B"; "B" -> "C"; "C" -> "D"; else -> null })
    }

    fun setNote(lid: String, term: Int, si: Int, text: String) {
        if (text.isBlank()) notes.remove(nkey(lid, term, si)) else notes[nkey(lid, term, si)] = text; save()
    }

    fun skillRating(lid: String, term: Int, si: Int): Int? {
        val sk = skillsOf(lid).getOrNull(si) ?: return null
        val r = sk.criteria.indices.mapNotNull { marks[key(lid, term, si, it)]?.let { l -> Rating[l] } }
        return if (r.isEmpty()) null else r.average().roundToInt()
    }

    fun overall(lid: String, term: Int): Int? {
        val r = skillsOf(lid).indices.mapNotNull { skillRating(lid, term, it) }
        return if (r.isEmpty()) null else r.average().roundToInt()
    }

    /** Average of the terms that have data. */
    fun yearSkill(lid: String, si: Int): Int? {
        val r = (1..3).mapNotNull { skillRating(lid, it, si) }
        return if (r.isEmpty()) null else r.average().roundToInt()
    }

    fun yearOverall(lid: String): Int? {
        val r = (1..3).mapNotNull { overall(lid, it) }
        return if (r.isEmpty()) null else r.average().roundToInt()
    }

    // ----- Marks notebook (per term) -----
    // fields: "0" oral, "1" reading, "2" writing, "3" exam, "4" bonus (whole number, + or -),
    //         "bt" which of 0/1/2 receives the bonus, "r" remark code
    fun nget(lid: String, term: Int, f: String) = nb["$lid|$term|$f"] ?: ""
    fun nset(lid: String, term: Int, f: String, v: String) {
        val k = "$lid|$term|$f"
        if ((nb[k] ?: "") != v.ifBlank { "" }) record(false, k, nb[k], nameOf(lid) + ": " + fieldLabel(f, v))
        if (v.isBlank()) nb.remove(k) else nb[k] = v; save()
    }

    private fun fieldLabel(f: String, v: String) = when (f) {
        "0" -> "oral mark $v"; "1" -> "reading mark $v"; "2" -> "writing mark $v"; "3" -> "exam mark $v"; "4" -> "bonus $v"; "bt" -> "bonus target"
        "r" -> "remark"; "st" -> "stars ${v.ifEmpty { "0" }}"; "pt" -> "🙋 participation ${v.ifEmpty { "0" }}"
        "dob" -> "birth date $v"
        "nar" -> "Arabic name $v"
        "xa" -> "exam: " + when (v) { "j" -> "justified absence"; "u" -> "unjustified absence"; else -> "absence removed" }
        "ab", "ad" -> "absence"; "la", "ld" -> "late arrival"; "ac" -> "absence checked"
        else -> if (f.startsWith("ir-")) "class remark" else if (f.startsWith("alo-")) "A.L.O letter " + v.ifEmpty { "removed" } else "change"
    }

    // teacher's quick 0-5 star rating, per learner and term (field "st")
    fun stars(lid: String, term: Int): Int = (nget(lid, term, "st").toIntOrNull() ?: 0).coerceIn(0, 5)
    fun setStars(lid: String, term: Int, n: Int) = nset(lid, term, "st", if (n <= 0) "" else n.coerceAtMost(5).toString())

    fun mark(lid: String, term: Int, f: String): Double? = nget(lid, term, f).toDoubleOrNull()
    fun bonus(lid: String, term: Int): Int = nget(lid, term, "4").toIntOrNull() ?: 0
    fun bonusTarget(lid: String, term: Int): String = nget(lid, term, "bt").ifEmpty { "0" }

    fun addBonus(lid: String, term: Int, delta: Int) {
        val v = (bonus(lid, term) + delta).coerceIn(-10, 10)
        nset(lid, term, "4", if (v == 0) "" else v.toString())
    }

    /** Oral / reading / writing mark after the bonus (only the chosen one receives it), kept between 0 and 10. */
    fun adjusted(lid: String, term: Int, f: String): Double? {
        val v = mark(lid, term, f) ?: return null
        val b = if (f != "3" && bonusTarget(lid, term) == f) bonus(lid, term) else 0
        return (v + b).coerceIn(0.0, 10.0)
    }

    /** Result = ( (oral + reading + writing) / 3  +  exam ) / 2 , out of 10. */
    /** Remark from the Result when he has not chosen one (9+ excellent, 8+ very good, 6.5+ good, 5+ average, under 5 not enough). */
    fun autoRemark(lid: String, term: Int): String {
        val r = result(lid, term) ?: return ""
        return when { r >= 9.0 -> "exc"; r >= 8.0 -> "vg"; r >= 6.5 -> "g"; r >= 5.0 -> "gla"; else -> "mwm" }
    }
    /** The remark shown and printed: the one he chose, otherwise the automatic one (not saved, so it follows the marks). */
    fun remark(lid: String, term: Int): String = nget(lid, term, "r").ifEmpty { autoRemark(lid, term) }

    fun result(lid: String, term: Int): Double? {
        val o = adjusted(lid, term, "0") ?: return null
        val r = adjusted(lid, term, "1") ?: return null
        val w = adjusted(lid, term, "2") ?: return null
        val e = mark(lid, term, "3") ?: return null
        return ((o + r + w) / 3.0 + e) / 2.0
    }

    fun yearResult(lid: String): Double? {
        val r = (1..3).mapNotNull { result(lid, it) }
        return if (r.isEmpty()) null else r.average()
    }

    fun yearComponent(lid: String, f: String): Double? {
        val r = (1..3).mapNotNull { if (f == "3") mark(lid, it, f) else adjusted(lid, it, f) }
        return if (r.isEmpty()) null else r.average()
    }

    fun successPct(list: List<Learner>, term: Int): Double? {
        val a = list.mapNotNull { result(it.id, term) }
        return if (a.isEmpty()) null else a.count { it >= 5.0 } * 100.0 / a.size
    }

    // ----- Suggested marks, taken from the Assessment Grid -----
    // oral <- Oral Interaction, writing <- Written Production,
    // reading <- average of Reading Performance and Reading Comprehension.
    // A=10, B=7.5, C=5, D=2.5 (grid rating / 10), rounded to the nearest 0.5.
    private fun pctOf(lid: String, term: Int, pick: (Skill) -> Boolean): Double? =
        skillsOf(lid).withIndex().filter { pick(it.value) }.mapNotNull { skillRating(lid, term, it.index) }.let { if (it.isEmpty()) null else it.average() }
    fun suggested(lid: String, term: Int, f: String): Double? {
        val pct: Double? = when (f) {
            "0" -> pctOf(lid, term) { it.name.startsWith("Oral") }
            "2" -> pctOf(lid, term) { it.name.contains("Production") }
            "1" -> pctOf(lid, term) { it.name.contains("Reading") || it.name.contains("Comprehension") }
            else -> null
        }
        return pct?.let { Math.round(it / 10.0 * 2) / 2.0 }
    }

    fun applySuggestions(ids: List<String>, term: Int, overwrite: Boolean): Int {
        var n = 0
        ids.forEach { id ->
            listOf("0", "1", "2").forEach { f ->
                val sg = suggested(id, term, f)
                if (sg != null && (overwrite || nget(id, term, f).isEmpty())) { nb["$id|$term|$f"] = fmtMark(sg); n++ }
            }
        }
        save(); return n
    }
}
