package com.hackqing.scale.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class WebDavConnection(val address: String, val username: String, val password: String)

internal class WebDavConnectionStore(context: Context) {
    private val preferences = context.getSharedPreferences("webdav_connection", Context.MODE_PRIVATE)

    fun load(): WebDavConnection {
        val saved = preferences.all
        val password = (saved["password"] as? String)?.let { stored ->
            val parts = stored.split('.', limit = 2)
            check(parts.size == 2)
            val decoder = Base64.getDecoder()
            val cipher = Cipher.getInstance(AES_GCM)
            val parameters = GCMParameterSpec(128, decoder.decode(parts[0]))
            cipher.init(Cipher.DECRYPT_MODE, checkNotNull(existingKey()), parameters)
            cipher.doFinal(decoder.decode(parts[1])).toString(Charsets.UTF_8)
        }.orEmpty()
        return WebDavConnection(
            address = saved["address"] as? String ?: NAS_WEBDAV_URL,
            username = (saved["username"] as? String).orEmpty(),
            password = password,
        )
    }

    fun save(address: String, username: String, password: String) {
        val editor = preferences.edit()
            .putString("address", address.trim())
            .putString("username", username)
        if (password.isEmpty()) {
            editor.remove("password")
        } else {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, keyForEncryption())
            val encoder = Base64.getEncoder()
            val iv = encoder.encodeToString(cipher.iv)
            val encrypted = encoder.encodeToString(cipher.doFinal(password.toByteArray(Charsets.UTF_8)))
            editor.putString("password", "$iv.$encrypted")
        }
        check(editor.commit()) { "Could not save WebDAV connection" }
    }

    private fun existingKey(): SecretKey? = KeyStore.getInstance(KEYSTORE).run {
        load(null)
        getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun keyForEncryption(): SecretKey = synchronized(keyLock) {
        existingKey() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "webdav_password"
        const val AES_GCM = "AES/GCM/NoPadding"
        val keyLock = Any()
    }
}
