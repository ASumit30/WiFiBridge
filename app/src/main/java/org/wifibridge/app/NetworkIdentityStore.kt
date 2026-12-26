package org.wifibridge.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.wifibridge.model.HotspotIdentity
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * User-opt-in encrypted-at-rest fixed local hotspot identity.
 * Never export, log or sync these secrets. Encryption key is scoped to this
 * application installation inside Android Keystore.
 */
internal class NetworkIdentityStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("local_network_identity", Context.MODE_PRIVATE)

    fun isSelected(): Boolean = prefs.getBoolean("use_fixed", false)

    fun setSelected(enabled: Boolean) {
        prefs.edit().putBoolean("use_fixed", enabled).apply()
    }

    fun load(): HotspotIdentity? {
        val encoded = prefs.getString("sealed_identity", null) ?: return null
        return try {
            val encrypted = Base64.getDecoder().decode(encoded)
            if (encrypted.size < 29) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, encrypted, 0, 12))
            val plain = cipher.doFinal(encrypted.copyOfRange(12, encrypted.size)).toString(Charsets.UTF_8)
            val parts = plain.split('\n', limit = 2)
            if (parts.size != 2) return null
            HotspotIdentity(parts[0], parts[1]).takeIf { it.isValid() }
        } catch (_: Exception) {
            prefs.edit().remove("sealed_identity").putBoolean("use_fixed", false).apply()
            null
        }
    }

    fun save(identity: HotspotIdentity): Boolean {
        if (!identity.isValid()) return false
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
            val plain = (identity.ssid + "\n" + identity.passphrase).toByteArray(Charsets.UTF_8)
            val encoded = Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain))
            prefs.edit().putString("sealed_identity", encoded).putBoolean("use_fixed", true).commit()
        } catch (_: Exception) {
            false
        }
    }

    fun clear() {
        prefs.edit().remove("sealed_identity").putBoolean("use_fixed", false).apply()
    }

    private fun encryptionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "WiFiBridgeLocalHotspotIdentityV1"
    }
}
