package com.teacher.companion

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

/*
 * Search a learner by saying the name (tablet only). Uses the speech recogniser already on the tablet,
 * on the device when it can (no internet needed once the offline voice pack is on the tablet).
 * The recogniser does not know Algerian names, so what it hears is compared by sound with every learner name
 * of the current school (any order, first name or surname alone); the closest names are offered.
 */

/** Rough "sounds like" spelling: English and French ways of writing the same sound become one. */
private fun sound(x: String): String {
    var t = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
    t = t.replace(Regex("[^a-z]"), "")
    listOf("tch" to "sh", "ch" to "sh", "dj" to "j", "dz" to "j", "kh" to "k", "gh" to "g", "ph" to "f", "ck" to "k", "qu" to "k",
        "ou" to "u", "oo" to "u", "ee" to "i", "ea" to "i", "ai" to "e", "ei" to "e", "ay" to "e", "q" to "k", "c" to "k", "x" to "ks",
        "y" to "i", "w" to "u", "z" to "s", "th" to "t", "o" to "u")
        .forEach { (a, b) -> t = t.replace(a, b) }
    t = t.replace(Regex("(?<!s)h"), "")           // silent h (keeps "sh")
    t = t.replace(Regex("(.)\\1+"), "$1")          // double letters
    return t
}

private fun lev(a: String, b: String): Int {
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val cur = IntArray(b.length + 1); cur[0] = i
        for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        prev = cur
    }
    return prev[b.length]
}

private fun sim(a: String, b: String): Double = if (a.isEmpty() || b.isEmpty()) 0.0 else 1.0 - lev(a, b).toDouble() / maxOf(a.length, b.length)

/** All ways to say a name: one word, two or three words, in any order. */
private fun sayings(name: String): List<String> {
    val w = name.split(Regex("\\s+")).map(::sound).filter { it.isNotEmpty() }.take(4)
    val out = LinkedHashSet<String>()
    fun go(cur: List<String>, rest: List<String>) {
        if (cur.isNotEmpty()) out.add(cur.joinToString(""))
        if (cur.size == 3) return
        rest.forEachIndexed { i, x -> go(cur + x, rest.filterIndexed { k, _ -> k != i }) }
    }
    go(emptyList(), w)
    return out.toList()
}

/** Learners ranked by how close they sound to what was heard (best first, score 0..1). */
fun voiceMatches(heard: List<String>, learners: List<Learner>): List<Pair<Learner, Double>> {
    val hs = heard.map(::sound).filter { it.length >= 2 }.distinct()
    if (hs.isEmpty()) return emptyList()
    return learners.map { l ->
        val says = sayings(l.name)
        l to hs.maxOf { h -> says.maxOfOrNull { sim(h, it) } ?: 0.0 }
    }.sortedByDescending { it.second }
}

private const val PREFS = "voice"
private fun voiceLang(ctx: Context) = ctx.getSharedPreferences(PREFS, 0).getString("lang", "en-US") ?: "en-US"

/** The 🎤 button next to the search box. onPick receives the learner the teacher chose (or the clear winner). */
@Composable
fun VoiceSearchButton(s: Store, onPick: (Learner) -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) open = true else denied = true }
    TextButton(onClick = {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) open = true
        else ask.launch(Manifest.permission.RECORD_AUDIO)
    }) { Text("🎤", fontSize = 22.sp) }
    if (denied) AlertDialog(onDismissRequest = { denied = false }, confirmButton = { TextButton({ denied = false }) { Text("OK") } },
        title = { Text("Microphone not allowed") },
        text = { Text("To search by voice, allow the microphone for Teaching Companion (tablet Settings › Apps › Teaching Companion › Permissions).") })
    if (open) VoiceDialog(s, onClose = { open = false }) { l -> open = false; onPick(l) }
}

@Composable
private fun VoiceDialog(s: Store, onClose: () -> Unit, onPick: (Learner) -> Unit) {
    val ctx = LocalContext.current
    var lang by remember { mutableStateOf(voiceLang(ctx)) }
    var state by remember { mutableStateOf("listening") }      // listening, heard, error
    var heard by remember { mutableStateOf(listOf<String>()) }
    var error by remember { mutableStateOf("") }
    var run by remember { mutableStateOf(0) }                    // +1 = listen again
    val pool = remember(s.learners.size) { s.learners.filter { s.schoolOf(it) == s.curSchool } }
    val matches = remember(heard) { voiceMatches(heard, pool).take(4) }

    DisposableEffect(run, lang) {
        state = "listening"; heard = emptyList(); error = ""
        var triedDefault = false
        var rec: SpeechRecognizer? = null
        fun start(onDevice: Boolean) {
            rec?.destroy()
            rec = if (onDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx))
                SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx) else { triedDefault = true; SpeechRecognizer.createSpeechRecognizer(ctx) }
            rec!!.setRecognitionListener(object : RecognitionListener {
                override fun onResults(b: Bundle?) {
                    val r = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    heard = r; state = if (r.isEmpty()) "error" else "heard"
                    if (r.isEmpty()) error = "I heard nothing. Tap “Listen again” and say the name."
                    else {
                        val m = voiceMatches(r, pool)
                        // a clear winner opens straight away
                        if (m.isNotEmpty() && m[0].second >= 0.75 && (m.size == 1 || m[0].second - m[1].second >= 0.12)) onPick(m[0].first)
                    }
                }
                override fun onError(e: Int) {
                    if (!triedDefault && e in setOf(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                            SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_CLIENT)) { start(false); return }
                    state = "error"
                    error = when (e) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I did not catch a name. Tap “Listen again” and say it clearly."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER,
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "The offline voice pack for this language is not on the tablet. Once, with internet: tablet Settings › search “Offline speech recognition” (or Speech Services by Google › Offline speech recognition) › download " +
                                (if (lang.startsWith("fr")) "French" else "English (US)") + "."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "The microphone is not allowed for this app."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The microphone is busy. Try again in a moment."
                        else -> "Voice search stopped (error $e). Tap “Listen again”."
                    }
                }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
            rec!!.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            })
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx) && !(Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx))) {
            state = "error"; error = "This tablet has no speech recogniser."
        } else start(true)
        onDispose { rec?.destroy() }
    }

    AlertDialog(onDismissRequest = onClose,
        confirmButton = { if (state != "listening") TextButton({ run++ }) { Text("🎤 Listen again") } },
        dismissButton = { TextButton(onClose) { Text("Close") } },
        title = { Text("🎤 Say a learner's name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("I listen in:  ", fontSize = 13.sp)
                    listOf("en-US" to "English", "fr-FR" to "Français").forEach { (code, name) ->
                        FilterChip(lang == code, { lang = code; ctx.getSharedPreferences(PREFS, 0).edit().putString("lang", code).apply() }, { Text(name) },
                            modifier = Modifier.padding(end = 6.dp))
                    }
                }
                when (state) {
                    "listening" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp); Spacer(Modifier.width(10.dp))
                        Text("Listening… say the name now", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    "error" -> Text(error, fontSize = 15.sp)
                    else -> {
                        Text("I heard: “${heard.firstOrNull() ?: ""}”", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (matches.isEmpty() || matches[0].second < 0.35) Text("No learner sounds like that in this school.", fontSize = 15.sp)
                        else {
                            Text("Tap the learner:", fontSize = 13.sp)
                            matches.filter { it.second >= 0.35 }.forEachIndexed { i, (l, _) ->
                                val label = "${l.name}   ·   ${l.level} ${l.group}"
                                if (i == 0) Button({ onPick(l) }, Modifier.fillMaxWidth()) { Text(label, fontSize = 17.sp) }
                                else OutlinedButton({ onPick(l) }, Modifier.fillMaxWidth()) { Text(label, fontSize = 16.sp) }
                            }
                        }
                    }
                }
            }
        })
}
