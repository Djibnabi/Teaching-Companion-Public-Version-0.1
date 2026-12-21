@file:OptIn(ExperimentalMaterial3Api::class)

package com.teacher.companion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WorkbookImportDialog(pv: WbPreview, onConfirm: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Import Excel workbook") },
        text = {
            Text(
                "Class: ${pv.level} - Group ${pv.group}\nLearners in the file: ${pv.learners}\n\n" +
                    "Grid marks, stars, notebook marks, bonus, remarks and genders in this workbook will replace the ones in the app " +
                    "for these learners (an empty cell clears the mark). New names are added. Learners you removed from the sheet stay in the app."
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Import") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
fun ConflictDialog(list: List<ConflictView>, thisName: String, otherName: String, onApply: (Map<String, Boolean>) -> Unit, onClose: () -> Unit) {
    val choice = remember { mutableStateMapOf<String, Boolean>() }   // key -> true = keep the other device's value
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${list.size} conflict(s) to decide") },
        text = {
            Column {
                Text(
                    "These items were changed differently on both devices. Nothing was overwritten. " +
                        "An Excel report with the same list was saved in Downloads/TeachingCompanion.",
                    fontSize = 12.sp
                )
                Row {
                    TextButton(onClick = { list.forEach { choice[it.key] = false } }) { Text("Keep all $thisName") }
                    TextButton(onClick = { list.forEach { choice[it.key] = true } }) { Text("Keep all $otherName") }
                }
                LazyColumn(Modifier.height(320.dp)) {
                    items(list, key = { it.key }) { c ->
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text(c.learner + (if (c.klass.isNotEmpty()) " · " + c.klass else "") + " · " + c.where, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(c.item, fontSize = 12.sp)
                            Row {
                                FilterChip(choice[c.key] == false, { choice[c.key] = false }, { Text("$thisName: ${c.thisValue}") }, modifier = Modifier.padding(end = 6.dp))
                                FilterChip(choice[c.key] == true, { choice[c.key] = true }, { Text("$otherName: ${c.otherValue}") })
                            }
                            Text("Last synced: ${c.baseValue}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(choice.toMap()) }) { Text("Apply choices") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Decide later") } }
    )
}
