package com.farhan.calculatorvault

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {
    private val purple = Color.rgb(112, 82, 210)
    private val dark = Color.rgb(25, 23, 34)
    private lateinit var root: LinearLayout
    private lateinit var display: TextView
    private var expression = ""
    private var firstValue: Double? = null
    private var pendingOp: String? = null
    private var freshInput = true
    private val prefs by lazy { getSharedPreferences("vault_index", MODE_PRIVATE) }
    private val vaultDir by lazy { File(filesDir, "vault").apply { mkdirs() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showCalculator()
    }

    private fun baseLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            setBackgroundColor(Color.rgb(248, 247, 251))
        }
    }

    private fun showCalculator() {
        root = baseLayout()
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "Calculator"
            textSize = 21f
            setTextColor(dark)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        top.addView(title, LinearLayout.LayoutParams(0, 56, 1f))
        val menu = Button(this).apply {
            text = "⋮"
            textSize = 24f
            setTextColor(dark)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Options")
                    .setItems(arrayOf("Open Private Vault", "About storage & privacy")) { _, which ->
                        if (which == 0) askPin() else showPrivacyInfo()
                    }.show()
            }
        }
        top.addView(menu)
        root.addView(top)

        display = TextView(this).apply {
            text = "0"
            textSize = 44f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(dark)
            setPadding(8, 20, 8, 20)
        }
        root.addView(display, LinearLayout.LayoutParams(-1, 0, 1f))

        val rows = listOf(
            listOf("AC", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("±", "0", ".", "=")
        )
        rows.forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { label ->
                val button = Button(this).apply {
                    text = label
                    textSize = 20f
                    isAllCaps = false
                    setTextColor(if (label in listOf("÷", "×", "−", "+", "=")) Color.WHITE else dark)
                    setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        if (label in listOf("÷", "×", "−", "+", "=")) purple else Color.WHITE
                    ))
                    setOnClickListener { onCalculatorKey(label) }
                }
                line.addView(button, LinearLayout.LayoutParams(0, 66, 1f).apply {
                    setMargins(4, 4, 4, 4)
                })
            }
            root.addView(line)
        }
        setContentView(root)
    }

    private fun onCalculatorKey(key: String) {
        when (key) {
            "AC" -> { expression = ""; firstValue = null; pendingOp = null; display.text = "0"; freshInput = true }
            "⌫" -> { expression = expression.dropLast(1); display.text = expression.ifBlank { "0" } }
            "±" -> {
                val n = display.text.toString().toDoubleOrNull() ?: 0.0
                display.text = format(-n); expression = display.text.toString()
            }
            "%" -> {
                val n = display.text.toString().toDoubleOrNull() ?: 0.0
                display.text = format(n / 100.0); expression = display.text.toString()
            }
            "+", "−", "×", "÷" -> {
                firstValue = display.text.toString().toDoubleOrNull()
                pendingOp = key
                expression = ""
                freshInput = true
            }
            "=" -> calculate()
            else -> {
                if (freshInput) { expression = ""; freshInput = false }
                if (key != "." || !expression.contains(".")) expression += key
                display.text = expression.ifBlank { "0" }
            }
        }
    }

    private fun calculate() {
        val a = firstValue ?: return
        val b = display.text.toString().toDoubleOrNull() ?: return
        val result = when (pendingOp) {
            "+" -> a + b
            "−" -> a - b
            "×" -> a * b
            "÷" -> if (b == 0.0) { Toast.makeText(this, "Cannot divide by zero", Toast.LENGTH_SHORT).show(); return } else a / b
            else -> b
        }
        display.text = format(result)
        expression = display.text.toString()
        firstValue = null
        pendingOp = null
        freshInput = true
    }

    private fun format(value: Double): String =
        if (value.isFinite() && value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private fun askPin() {
        val input = EditText(this).apply {
            hint = "Enter demo PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Private Vault")
            .setMessage("Enter your PIN to continue.")
            .setView(input)
            .setPositiveButton("Unlock") { _, _ ->
                if (input.text.toString() == "0000") showVault()
                else Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showVault() {
        root = baseLayout()
        val heading = TextView(this).apply {
            text = "Private Vault"
            textSize = 24f
            setTextColor(dark)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        root.addView(heading)
        val subtitle = TextView(this).apply {
            text = "Stored on this device only"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 4, 0, 16)
        }
        root.addView(subtitle)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val addFile = Button(this).apply {
            text = "Import file"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, 41)
            }
        }
        val addNote = Button(this).apply {
            text = "New note"
            setOnClickListener { createNote() }
        }
        actions.addView(addFile, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(addNote, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)

        val items = readIndex()
        if (items.length() == 0) {
            root.addView(TextView(this).apply {
                text = "Your vault is empty. Import a file or create a note."
                textSize = 16f
                setTextColor(Color.DKGRAY)
                setPadding(0, 28, 0, 0)
            })
        } else {
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val id = item.getString("id")
                val name = item.optString("name", "Vault item")
                val kind = item.optString("kind", "file")
                val entry = Button(this).apply {
                    text = (if (kind == "note") "▤  " else "▣  ") + name
                    isAllCaps = false
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    setOnClickListener { showItemOptions(id, name, kind) }
                }
                root.addView(entry, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 6, 0, 6) })
            }
        }
        val back = Button(this).apply {
            text = "Back to calculator"
            setOnClickListener { showCalculator() }
        }
        root.addView(back)
        setContentView(root)
    }

    private fun createNote() {
        val editor = EditText(this).apply {
            hint = "Write a note..."
            minLines = 5
            gravity = Gravity.TOP
        }
        AlertDialog.Builder(this)
            .setTitle("New encrypted note")
            .setView(editor)
            .setPositiveButton("Save") { _, _ ->
                val note = editor.text.toString()
                if (note.isNotBlank()) {
                    val id = java.util.UUID.randomUUID().toString()
                    encryptBytes(note.toByteArray(Charsets.UTF_8), File(vaultDir, "$id.bin"))
                    val item = JSONObject().put("id", id).put("name", "Note " + (readIndex().length() + 1)).put("kind", "note")
                    addIndexItem(item)
                    showVault()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @Deprecated("Use Activity Result APIs in a future update")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) data?.data?.let { importFile(it) }
    }

    private fun importFile(uri: Uri) {
        try {
            val id = java.util.UUID.randomUUID().toString()
            val target = File(vaultDir, "$id.bin")
            val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot read selected file")
            input.use { source ->
                val cipher = newEncryptCipher()
                FileOutputStream(target).use { output ->
                    output.write(cipher.iv)
                    CipherOutputStream(output, cipher).use { encrypted -> source.copyTo(encrypted) }
                }
            }
            val displayName = queryDisplayName(uri) ?: "Imported file"
            addIndexItem(JSONObject().put("id", id).put("name", displayName).put("kind", "file"))
            Toast.makeText(this, "File encrypted and saved", Toast.LENGTH_SHORT).show()
            showVault()
        } catch (e: Exception) {
            Toast.makeText(this, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val cursor = contentResolver.query(uri, null, null, null, null) ?: return null
        cursor.use {
            val index = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            return if (it.moveToFirst() && index >= 0) it.getString(index) else null
        }
    }

    private fun showItemOptions(id: String, name: String, kind: String) {
        val options = if (kind == "note") arrayOf("View note", "Delete") else arrayOf("File info", "Delete")
        AlertDialog.Builder(this).setTitle(name).setItems(options) { _, which ->
            if (which == 1) deleteItem(id)
            else if (kind == "note") viewNote(id, name) else {
                AlertDialog.Builder(this).setTitle(name)
                    .setMessage("This file is encrypted in app-private storage. File preview/export is not included in this starter build.")
                    .setPositiveButton("OK", null).show()
            }
        }.show()
    }

    private fun viewNote(id: String, name: String) {
        try {
            val bytes = decryptFile(File(vaultDir, "$id.bin"))
            AlertDialog.Builder(this).setTitle(name)
                .setMessage(String(bytes, Charsets.UTF_8))
                .setPositiveButton("Close", null).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not decrypt note", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteItem(id: String) {
        File(vaultDir, "$id.bin").delete()
        val old = readIndex()
        val updated = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.getJSONObject(i)
            if (item.optString("id") != id) updated.put(item)
        }
        prefs.edit().putString("items", updated.toString()).apply()
        showVault()
    }

    private fun readIndex(): JSONArray = try {
        JSONArray(prefs.getString("items", "[]"))
    } catch (_: Exception) { JSONArray() }

    private fun addIndexItem(item: JSONObject) {
        val list = readIndex()
        list.put(item)
        prefs.edit().putString("items", list.toString()).apply()
    }

    private fun getVaultKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey("calculator_vault_aes", null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(
            "calculator_vault_aes",
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun newEncryptCipher(): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(Cipher.ENCRYPT_MODE, getVaultKey())
    }

    private fun encryptBytes(bytes: ByteArray, target: File) {
        val cipher = newEncryptCipher()
        FileOutputStream(target).use { output ->
            output.write(cipher.iv)
            CipherOutputStream(output, cipher).use { it.write(bytes) }
        }
    }

    private fun decryptFile(file: File): ByteArray {
        val all = file.readBytes()
        val iv = all.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getVaultKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(all.copyOfRange(12, all.size))
    }

    private fun showPrivacyInfo() {
        AlertDialog.Builder(this)
            .setTitle("Storage & privacy")
            .setMessage("Vault files are encrypted on this device using Android Keystore. There is no cloud upload. The app remains visible in Android Settings, and its storage usage may be visible. Clearing app data or uninstalling can permanently delete vault contents. The current demo PIN is 0000; change it before using this for private material.")
            .setPositiveButton("OK", null)
            .show()
    }
}
