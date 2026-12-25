package app.safetykeyboard.keyboard

import android.graphics.Paint
import android.icu.text.BreakIterator

/** A small set for chatting, with faces first. Nothing is remembered about which ones are used. */
object Emoji {
    private const val FACES = "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😋 😛 😜 🤪 🤗 🤭 🤫 🤔 😐 😏 🙄 😬 😴 😷 🤒 🥳 😎 🤓 😕 😟 🙁 😮 😲 😳 🥺 😢 😭 😱 😖 😞 😩 🥱 😤 😠 😡 🥲 🥹 🤩 😈 💀 👻 🤡 💩 🫠 🫡 🤯 🥵 🥶 🙈 👀"
    private const val HANDS = "👍 👎 👌 ✌️ 🤞 🤟 👋 🙌 👏 🙏 💪 🤝 👊 ✋ 👆 👇 👉 👈 🤷 🤦 💁 🙋 🫶 🫂 🤙 ✊ 🖐️ ✍️ 💅"
    private const val HEARTS = "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 💕 💖 💯 ✨ 🔥 ⭐ 🌈 💗 💘 💝 🤎 💋 💥 💫"
    private const val THINGS = "🎉 🎂 🎁 🎈 ⚽ 🏆 🎮 🎵 📷 📱 💻 📚 ✏️ 💡 🔑 🏠 🚗 🚌 🚆 ✈️ ⏰ 📅 ☎️ ✅ ❌ ❓ ❗ 🎓 🎬 🎧 🎤 🎨 🏀 🏐 🎯 🚲 💊 💷 🛒 🎄 🎃 👑 💐"
    private const val NATURE = "🐶 🐱 🐰 🐻 🐼 🐵 🐸 🦄 🐝 🦋 🌸 🌹 🌻 🌳 ☀️ ⛅ 🌧️ ❄️ 🌙 🌍 🐈 🐕 🐧 🦊 🐨 🐷 🐢 🌷 🍀 🌴 ⛄ 🌊"
    private const val FOOD = "☕ 🍵 🍰 🍪 🍫 🍕 🍔 🍟 🍎 🍌 🍓 🥕 🍞 🍳 🍦 🍺 🍷 🥂 🍩 🍿 🥪 🥗 🍜 🍇 🍉 🍗 🌮"

    /** One kind of picture. [name] is for screen readers. */
    class Group(val name: String, val faces: List<String>)

    /** Older phones do not have every picture, and an empty box helps nobody. */
    val groups: List<Group> by lazy {
        val paint = Paint()
        listOf("Faces" to FACES, "Hands" to HANDS, "Hearts" to HEARTS, "Animals and nature" to NATURE, "Food" to FOOD, "Things" to THINGS)
            .map { (name, faces) -> Group(name, faces.split(" ").filter { paint.hasGlyph(it) }) }.filter { it.faces.isNotEmpty() }
    }
    val all: List<String> by lazy { groups.flatMap { it.faces } }

    /** How many characters the last thing on the screen takes up. An emoji can be eleven, and must not be cut in half. */
    fun lastLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0
        val edges = BreakIterator.getCharacterInstance().apply { setText(text.toString()) }
        val end = edges.last()
        return end - edges.previous()
    }

    /** The same for what comes next. */
    fun firstLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0
        val edges = BreakIterator.getCharacterInstance().apply { setText(text.toString()) }
        edges.first()
        return edges.next()
    }
}
