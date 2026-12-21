package android.widget

import com.teacher.companion.ToastBus

/** Messages that the tablet shows as toasts appear in a bar at the bottom of the PC window. */
class Toast private constructor(private val msg: String) {
    fun show() { ToastBus.post(msg) }

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        fun makeText(ctx: Any?, text: CharSequence, duration: Int): Toast = Toast(text.toString())
    }
}
