package com.teacher.companion

import android.app.Activity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

// Teacher-only edition: no learner games, no in-app updater. Same names as the full Edition.kt.

/** The app opens straight on the teacher's screens. */
@Composable
fun Root(s: Store) {
    val activity = LocalContext.current as? Activity
    remember { learnerSide = false }
    WeeklyBackup(s)
    DataProblemDialog(s)
    App(s) { activity?.finish() }
}

class LearnerTools

@Composable
fun LearnerMenuItems(tools: LearnerTools, close: () -> Unit, leave: () -> Unit) {}

@Composable
fun LearnerLockItem(s: Store, close: () -> Unit, say: (String) -> Unit) {}

@Composable
fun LearnerDialogs(s: Store, tools: LearnerTools) {}
