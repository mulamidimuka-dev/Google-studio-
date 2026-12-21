package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class VaultKey(val prefKey: String, val label: String, val service: String) {
    GITHUB_TOKEN("github_token", "GitHub Personal Access Token", "GitHub"),
    GITHUB_REPO("github_default_repo", "GitHub Default Repo (owner/repo)", "GitHub"),
    ONEDRIVE_TOKEN("onedrive_token", "OneDrive Graph Bearer Token", "OneDrive"),
    NOTION_TOKEN("notion_token", "Notion Integration Secret", "Notion"),
    GEMINI_API_KEY("gemini_api_key", "Google Gemini API Key", "Gemini"),
    OPENAI_API_KEY("openai_api_key", "OpenAI API Key (Responses API)", "OpenAI / ChatGPT"),
    CUSTOM_WEBHOOK("custom_webhook_url", "Custom CI/CD Webhook URL", "Webhooks")
}

data class VaultStatusSnapshot(
    val hardwareBackedOrKeystore: Boolean,
    val cipherMode: String,
    val configuredCount: Int,
    val totalSlots: Int,
    val lastRotatedAt: Long,
    val statuses: Map<VaultKey, Boolean>,
    val maskedPreviews: Map<VaultKey, String>
)

/**
 * Encrypts sensitive user credentials with AES-256-GCM backed by Android Keystore.
 * Tokens are never persisted in plaintext or logged.
 */
class CredentialVault(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var keystoreAvailable: Boolean = false

    init {
        keystoreAvailable = try {
            ensureKeystoreKey()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isKeystoreBacked(): Boolean = keystoreAvailable

    fun saveSecret(key: VaultKey, rawValue: String): Result<Unit> {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            removeSecret(key)
            return Result.success(Unit)
        }
        return runCatching {
            val secretKey = getOrCreateKey()
            val encoded = if (secretKey != null) {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
                "GCM:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
            } else {
                // Only used if platform AndroidKeyStore is unavailable (e.g., JVM unit tests).
                throw IllegalStateException("Android Keystore is unavailable on this runtime.")
            }
            prefs.edit()
                .putString(key.prefKey, encoded)
                .putLong("${key.prefKey}_rotated", System.currentTimeMillis())
                .putLong(KEY_LAST_ROTATED, System.currentTimeMillis())
                .apply()
        }
    }

    fun readSecret(key: VaultKey): String? {
        val stored = prefs.getString(key.prefKey, null) ?: return null
        if (!stored.startsWith("GCM:")) return null
        return runCatching {
            val parts = stored.split(":")
            if (parts.size != 3) return null
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
            val secretKey = getOrCreateKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    fun removeSecret(key: VaultKey) {
        prefs.edit()
            .remove(key.prefKey)
            .remove("${key.prefKey}_rotated")
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    fun hasSecret(key: VaultKey): Boolean = !prefs.getString(key.prefKey, null).isNullOrBlank()

    fun getMaskedPreview(key: VaultKey): String {
        val value = readSecret(key) ?: return "Not configured"
        if (key == VaultKey.GITHUB_REPO) return value
        return when {
            value.length <= 6 -> "••••••"
            else -> "${value.take(4)}••••${value.takeLast(3)}"
        }
    }

    fun snapshot(): VaultStatusSnapshot {
        val statuses = VaultKey.entries.associateWith { hasSecret(it) }
        val previews = VaultKey.entries.associateWith { getMaskedPreview(it) }
        return VaultStatusSnapshot(
            hardwareBackedOrKeystore = keystoreAvailable,
            cipherMode = if (keystoreAvailable) "AES-256-GCM (Android Keystore)" else "Keystore Unavailable",
            configuredCount = statuses.values.count { it },
            totalSlots = VaultKey.entries.size,
            lastRotatedAt = prefs.getLong(KEY_LAST_ROTATED, 0L),
            statuses = statuses,
            maskedPreviews = previews
        )
    }

    private fun ensureKeystoreKey() {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        }
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                ensureKeystoreKey()
            }
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "bgs_encrypted_vault"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "bgs_command_core_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_LAST_ROTATED = "vault_last_rotated"
    }
}
