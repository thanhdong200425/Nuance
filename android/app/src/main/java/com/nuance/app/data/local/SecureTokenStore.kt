package com.nuance.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.tokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nuance_secure_token",
)

/**
 * Encrypts the Personal Bearer Token using an AES-256-GCM key stored in Android Keystore,
 * and saves the base64 `iv:ciphertext` payload in Preferences DataStore.
 * Gracefully falls back when AndroidKeyStore is unavailable (e.g., JVM/Robolectric tests).
 */
class SecureTokenStore(private val context: Context) {
    private val encryptedTokenKey = stringPreferencesKey("encrypted_bearer_token")
    private val keyAlias = "nuance_personal_token_key"

    @Volatile
    private var fallbackToken: String? = null

    val hasToken: Flow<Boolean> = context.tokenDataStore.data.map { prefs ->
        !prefs[encryptedTokenKey].isNullOrBlank() || !fallbackToken.isNullOrBlank()
    }

    suspend fun getToken(): String {
        val encoded = context.tokenDataStore.data.first()[encryptedTokenKey]
        if (encoded.isNullOrBlank()) {
            return fallbackToken.orEmpty()
        }
        return runCatching { decrypt(encoded) }.getOrElse { fallbackToken.orEmpty() }
    }

    suspend fun saveToken(rawToken: String) {
        val trimmed = rawToken.trim()
        if (trimmed.isEmpty()) {
            clearToken()
            return
        }
        val encrypted = runCatching { encrypt(trimmed) }.getOrNull()
        if (encrypted != null) {
            fallbackToken = null
            context.tokenDataStore.edit { prefs ->
                prefs[encryptedTokenKey] = encrypted
            }
        } else {
            // JVM / Robolectric fallback without AndroidKeyStore
            fallbackToken = trimmed
            context.tokenDataStore.edit { prefs ->
                prefs.remove(encryptedTokenKey)
            }
        }
    }

    suspend fun clearToken() {
        fallbackToken = null
        context.tokenDataStore.edit { prefs ->
            prefs.remove(encryptedTokenKey)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ciphertext = Base64.encodeToString(
            cipher.doFinal(plainText.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP,
        )
        return "$iv:$ciphertext"
    }

    private fun decrypt(payload: String): String {
        val parts = payload.split(":", limit = 2)
        require(parts.size == 2) { "Invalid encrypted token payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
