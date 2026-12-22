package org.example.safetykeyboard

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS
import android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Set-up and consent, plus a box to check any message by pasting it or sharing it from another app.
 *
 * Consent rules this screen follows: say what is read before asking, one switch per feature,
 * everything off by default, and turning it off is as easy as turning it on. The person who uses the
 * phone makes these choices. Do not set it up secretly on somebody else's phone.
 */
@SuppressLint("SetTextI18n", "UseSwitchCompatOrMaterialCode")
class SetupActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var settings: Settings
    private lateinit var column: LinearLayout
    private lateinit var modelStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 96)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(column)
        })

        heading("Check a message")
        val box = EditText(this).apply {
            hint = "Paste a message here"
            minLines = 2
            setText(if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) else "")
        }
        val answer = label(17f)
        column.addView(box)
        button("Check it") {
            answer.text = "Checking…"
            scope.launch {
                val v = SafetyPipeline.get(this@SetupActivity).check(box.text.toString(), Direction.INCOMING)
                val by = if (v.source == Source.MODEL) "AI model" else "simple rules"
                answer.text = if (v.action == Action.ALLOW) {
                    "Nothing worrying found (checked by $by). If it still feels wrong, trust that feeling and ask someone."
                } else {
                    val advice = Advice.forIncoming(v)
                    "${advice.title}\n${advice.summary}\n\nWhy: ${v.reasons.joinToString(", ")} (checked by $by)"
                }
            }
        }
        column.addView(answer)

        heading("What this app reads")
        body(
            "If you switch these on, the app reads new message notifications from the apps you pick, and what you type " +
                "in those apps with the Safety Keyboard. It checks them on this phone. It does not save them, and it does " +
                "not send them to anyone. You can switch it off here at any time.",
        )
        switch("Check messages I receive", settings.checkIncoming) { settings.checkIncoming = it }
        button("1. Allow notification access") { startActivity(Intent(ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        button("2. Choose apps to watch") { chooseApps() }
        switch("Check messages before I send them", settings.checkOutgoing) { settings.checkOutgoing = it }
        button("3. Turn on the Safety Keyboard") { startActivity(Intent(ACTION_INPUT_METHOD_SETTINGS)) }
        button("4. Switch to the Safety Keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
        switch("Thorough mode: check every message (uses more battery)", settings.thorough) { settings.thorough = it }

        heading("Someone I trust")
        body("Optional. A warning can offer to text this person. You always see the text and press send yourself.")
        column.addView(EditText(this).apply {
            hint = "Their phone number"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setText(settings.trustedNumber)
            setOnFocusChangeListener { _, focused -> if (!focused) settings.trustedNumber = text.toString() }
        })

        heading("AI model")
        modelStatus = body("")
        button("Choose the model file (.gguf)") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK_MODEL)
        }
        showModelStatus()

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
    }

    private fun showModelStatus() {
        val file = SafetyPipeline.modelFile(this)
        modelStatus.text = when {
            !NativeLlama.available -> "This build or phone cannot run the model, so the app uses simple rules only."
            file.exists() -> "Installed: ${file.length() / 1_000_000} MB."
            else -> "Not installed yet. Until then the app uses simple rules only."
        }
    }

    /** Copy the model into private storage. This works without internet access or storage permission. */
    @Deprecated("The replacement needs AndroidX, which this small app does not use")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode != PICK_MODEL || resultCode != RESULT_OK || uri == null) return
        modelStatus.text = "Copying… this can take a minute."
        scope.launch {
            val target = SafetyPipeline.modelFile(this@SetupActivity)
            val ok = withContext(Dispatchers.IO) {
                val part = java.io.File(target.path + ".part")
                try {
                    contentResolver.openInputStream(uri)?.use { from -> part.outputStream().use { from.copyTo(it, 1 shl 20) } }
                    // Every GGUF file starts with these four letters.
                    val start = ByteArray(4)
                    val good = part.length() > 4 && part.inputStream().use { it.read(start) } == 4 && start.decodeToString() == "GGUF"
                    good && part.renameTo(target)
                } catch (_: java.io.IOException) {
                    false
                } finally {
                    part.delete()
                }
            }
            if (ok) SafetyPipeline.reset()
            showModelStatus()
            if (!ok) modelStatus.text = "That file is not a GGUF model, or there was not enough space."
        }
    }

    /** Only lists well-known messaging apps that are installed, so the app does not need to see everything on the phone. */
    private fun chooseApps() {
        val known = MESSAGING_APPS.entries.toList()
        val picked = settings.watchedApps.toMutableSet()
        AlertDialog.Builder(this)
            .setTitle("Check messages from")
            .setMultiChoiceItems(known.map { it.value }.toTypedArray(), BooleanArray(known.size) { known[it].key in picked }) { _, i, on ->
                if (on) picked += known[i].key else picked -= known[i].key
            }
            .setPositiveButton("Save") { _, _ -> settings.watchedApps = picked }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onPause() {
        currentFocus?.clearFocus()   // saves the trusted number if it is still being edited
        super.onPause()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** The theme's strongest text colour, in light and dark mode. The default grey is hard to read for many people. */
    private val ink by lazy {
        val a = obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary))
        a.getColorStateList(0).also { a.recycle() }
    }

    private fun label(size: Float) = TextView(this).apply { textSize = size; setTextColor(ink) }
    private fun heading(s: String) = column.addView(label(22f).apply { text = s; setPadding(0, 48, 0, 8) })
    private fun body(s: String) = label(16f).apply { text = s; setPadding(0, 0, 0, 16) }.also { column.addView(it) }
    private fun button(s: String, onTap: () -> Unit) =
        column.addView(Button(this).apply { text = s; isAllCaps = false; textSize = 16f; setOnClickListener { onTap() } })
    private fun switch(s: String, on: Boolean, change: (Boolean) -> Unit) =
        column.addView(Switch(this).apply { text = s; textSize = 17f; isChecked = on; setPadding(0, 24, 0, 24); setOnCheckedChangeListener { _, v -> change(v) } })

    private companion object {
        const val PICK_MODEL = 1
        val MESSAGING_APPS = mapOf(
            "com.google.android.apps.messaging" to "Messages (Google)",
            "com.samsung.android.messaging" to "Messages (Samsung)",
            "com.whatsapp" to "WhatsApp",
            "com.facebook.orca" to "Messenger",
            "com.instagram.android" to "Instagram",
            "com.snapchat.android" to "Snapchat",
            "com.discord" to "Discord",
            "org.telegram.messenger" to "Telegram",
            "org.thoughtcrime.securesms" to "Signal",
        ) + if (BuildConfig.DEBUG) mapOf(RiskStore.TEST_APP to "Test messages from adb") else emptyMap()
    }
}
