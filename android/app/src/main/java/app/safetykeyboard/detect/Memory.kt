package app.safetykeyboard.detect

import android.app.ActivityManager
import android.content.Context

/** How the engine may use memory right now. */
enum class Room {
    /** Too little. The rules do the checking. */
    None,

    /** Read the weights straight from the file. Android can drop those pages and read them again whenever it likes. */
    Lean,

    /** Room for a second copy of the weights, laid out for this processor. Somewhat faster. */
    Plenty;

    companion object {
        private const val MB = 1_000_000L

        /** What the engine keeps for itself, measured with run 2: 126 MB. A second copy takes up to six tenths of the size of the file. */
        private const val LEAN = 150 * MB

        /** A phone sold with 4 GB says a bit under that. With 3 GB the model would never have room, so it is not offered. */
        private const val SMALLEST = 3_300 * MB

        fun possible(context: Context): Boolean = memory(context).let { it.totalMem >= SMALLEST } && !manager(context).isLowRamDevice

        /** The memory that the phone was made with. */
        fun total(context: Context): Long = memory(context).totalMem

        fun now(context: Context, model: Long): Room = memory(context).let { of(it.availMem - it.threshold, it.lowMemory, model) }

        /** [spare] is what is free before Android starts to close other apps. That must not happen on our account. */
        internal fun of(spare: Long, low: Boolean, model: Long): Room = when {
            low || spare < model + LEAN -> None
            spare < model + LEAN + model * 6 / 10 -> Lean
            else -> Plenty
        }

        private fun manager(context: Context) = context.getSystemService(ActivityManager::class.java)
        private fun memory(context: Context) = ActivityManager.MemoryInfo().also { manager(context).getMemoryInfo(it) }
    }
}
