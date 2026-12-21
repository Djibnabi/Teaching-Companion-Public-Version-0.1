package com.teacher.companion

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File

/** Version number and the project page. This app never updates itself: new versions are downloaded from the project page. */
object PcUpdater {
    const val PAGE = "https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1"
    fun myBuild(): Int = try { PcUpdater::class.java.getResourceAsStream("/build.txt")?.bufferedReader()?.readText()?.trim()?.toIntOrNull() ?: 0 } catch (e: Exception) { 0 }
    fun openPage(path: String = "/releases") { try { java.awt.Desktop.getDesktop().browse(java.net.URI(PAGE + path)) } catch (e: Exception) { } }
}

/** A small "About" button in the corner with the link to the project page (new versions, reinstalling). */
@Composable
fun BoxScope.UpdateHost(dataDir: File) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)) { Text("ⓘ About", style = MaterialTheme.typography.labelSmall) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Teaching Companion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Free to use for teaching. It may not be used commercially in any way.")
                Text("New versions, and the file to install again, are on the project page:")
                Text(PcUpdater.PAGE)
            }
        },
        confirmButton = { TextButton(onClick = { PcUpdater.openPage() }) { Text("Open the download page") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Close") } })
}
