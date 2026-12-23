package app.safetykeyboard.keyboard

import android.graphics.Paint
import android.icu.text.BreakIterator

/** A small set for chatting, with faces first. Nothing is remembered about which ones are used. */
object Emoji {
    private const val FACES = "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😋 😛 😜 🤪 🤗 🤭 🤫 🤔 😐 😏 🙄 😬 😴 😷 🤒 🥳 😎 🤓 😕 😟 🙁 😮 😲 😳 🥺 😢 😭 😱 😖 😞 😩 🥱 😤 😠 😡"
    private const val HANDS = "👍 👎 👌 ✌️ 🤞 🤟 👋 🙌 👏 🙏 💪 🤝 👊 ✋ 👆 👇 👉 👈 🤷 🤦 💁 🙋"
    private const val HEARTS = "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 💕 💖 💯 ✨ 🔥 ⭐ 🌈"
    private const val THINGS = "🎉 🎂 🎁 🎈 ⚽ 🏆 🎮 🎵 📷 📱 💻 📚 ✏️ 💡 🔑 🏠 🚗 🚌 🚆 ✈️ ⏰ 📅 ☎️ ✅ ❌ ❓ ❗"
    private const val NATURE = "🐶 🐱 🐰 🐻 🐼 🐵 🐸 🦄 🐝 🦋 🌸 🌹 🌻 🌳 ☀️ ⛅ 🌧️ ❄️ 🌙 🌍"
    private const val FOOD = "☕ 🍵 🍰 🍪 🍫 🍕 🍔 🍟 🍎 🍌 🍓 🥕 🍞 🍳 🍦 🍺 🍷"

    /** Older phones do not have every picture, and an empty box helps nobody. */
    val all: List<String> by lazy {
        val paint = Paint()
        listOf(FACES, HANDS, HEARTS, THINGS, NATURE, FOOD).flatMap { it.split(" ") }.filter { paint.hasGlyph(it) }
    }

    /** How many characters the last thing on the screen takes up. An emoji can be eleven, and must not be cut in half. */
    fun lastLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0
        val edges = BreakIterator.getCharacterInstance().apply { setText(text.toString()) }
        val end = edges.last()
        return end - edges.previous()
    }
}
