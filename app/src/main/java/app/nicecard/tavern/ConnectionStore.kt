package app.nicecard.tavern

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class ConnectionStore(context: Context) {
    private val prefs = context.getSharedPreferences("connection", Context.MODE_PRIVATE)

    fun load(): ConnectionProfiles = synchronized(prefs) {
        val stored = prefs.getString("profile", null) ?: return@synchronized ConnectionProfiles()
        val (iv, encrypted) = stored.split(':', limit = 2)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        val plaintext = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
        try {
            ConnectionProfiles.decode(plaintext)
        } finally {
            plaintext.fill(0)
        }
    }

    fun save(profile: ModelConnection, makeDefault: Boolean): ConnectionProfiles = update { it.save(profile, makeDefault) }

    fun addCatalogModels(
        address: String,
        apiKey: String,
        modelIds: List<String>,
        streamReplies: Boolean,
    ): ConnectionProfiles = update { it.addCatalogModels(address, apiKey, modelIds, streamReplies) }

    fun selectDefault(id: ConnectionId): ConnectionProfiles = update { it.select(id) }

    fun remove(id: ConnectionId): ConnectionProfiles = update { it.remove(id) }

    private fun update(change: (ConnectionProfiles) -> ConnectionProfiles): ConnectionProfiles = synchronized(prefs) {
        val current = load()
        val updated = change(current)
        if (updated === current) return@synchronized current
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = updated.encode()
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val encrypted = try {
            Base64.encodeToString(cipher.doFinal(data), Base64.NO_WRAP)
        } finally {
            data.fill(0)
        }
        check(prefs.edit().putString("profile", "$iv:$encrypted").commit())
        updated
    }

    private fun key(): SecretKey {
        val alias = "nicecard-model-connection"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }
}
