package androidx.compose.ui.platform

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

/** Same name as on Android, so the shared screens compile unchanged. The PC app provides the value. */
val LocalContext = staticCompositionLocalOf<Context> { error("LocalContext was not provided") }
