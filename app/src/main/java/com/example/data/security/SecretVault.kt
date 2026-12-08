package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for storing user-entered
 * Gemini API keys, GitHub access tokens, and OAuth configuration privately on-device.
 * Secrets are never logged, never bundled in project files, and never included in ZIP exports.
 */
class SecretVault(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveGeminiApiKey(apiKey: String) {
        saveEncrypted(KEY_GEMINI_API, apiKey.trim())
    }

    fun getGeminiApiKey(): String = readDecrypted(KEY_GEMINI_API)

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun saveGitHubToken(token: String) {
        saveEncrypted(KEY_GITHUB_TOKEN, token.trim())
    }

    fun getGitHubToken(): String = readDecrypted(KEY_GITHUB_TOKEN)

    fun clearGitHubToken() {
        prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
    }

    fun saveGitHubOAuthClientId(clientId: String) {
        saveEncrypted(KEY_GITHUB_OAUTH_CLIENT_ID, clientId.trim())
    }

    fun getGitHubOAuthClientId(): String = readDecrypted(KEY_GITHUB_OAUTH_CLIENT_ID)

    fun saveGitHubOAuthProxyUrl(proxyUrl: String) {
        saveEncrypted(KEY_GITHUB_OAUTH_PROXY_URL, proxyUrl.trim())
    }

    fun getGitHubOAuthProxyUrl(): String = readDecrypted(KEY_GITHUB_OAUTH_PROXY_URL)

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) return existingKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun saveEncrypted(prefKey: String, plaintext: String) {
        if (plaintext.isBlank()) {
            prefs.edit().remove(prefKey).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(prefKey, encoded).apply()
    }

    private fun readDecrypted(prefKey: String): String {
        val stored = prefs.getString(prefKey, null) ?: return ""
        val parts = stored.split(":")
        if (parts.size != 2) return ""
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nethsara_studio_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "nethsara_secret_vault"
        private const val KEY_GEMINI_API = "enc_gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "enc_github_token"
        private const val KEY_GITHUB_OAUTH_CLIENT_ID = "enc_github_client_id"
        private const val KEY_GITHUB_OAUTH_PROXY_URL = "enc_github_proxy_url"
    }
}
