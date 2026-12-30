// Store optional Wi-Fi details per account and home, encrypted with a device-only Keystore key.
package abode

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

// No generated toString or Parcelable. Keep plaintext out of logs and saved activity state.
internal class WifiDetails(val ssid: String, val password: String)

internal class HomeWifi(context: Context, private val scope: String) {
    private val settings = context.applicationContext.settings
    private val entry =
        stringPreferencesKey("privateWifiV1/${scope.also { require(it.isNotBlank()) }}")
    private val alias = "abode.homeWifi.v1.$scope"

    private companion object {
        val lock = Mutex()
        const val KEYSTORE = "AndroidKeyStore"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun createKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    suspend fun save(details: WifiDetails) =
        withContext(Dispatchers.IO) {
            require(details.ssid.isNotBlank())
            lock.withLock {
                val key = keyStore().getKey(alias, null) as? SecretKey ?: createKey()
                val cipher = Cipher.getInstance(TRANSFORM)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                cipher.updateAAD(scope.toByteArray())
                check(cipher.iv.size == IV_SIZE)
                val bytes =
                    JSONArray().put(details.ssid).put(details.password).toString().toByteArray()
                val encrypted =
                    try {
                        cipher.iv + cipher.doFinal(bytes)
                    } finally {
                        bytes.fill(0)
                    }
                settings.edit { it[entry] = Base64.encodeToString(encrypted, Base64.NO_WRAP) }
                Unit
            }
        }

    suspend fun load(): WifiDetails? =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val value = settings.data.first()[entry] ?: return@withLock null
                val bytes = Base64.decode(value, Base64.NO_WRAP)
                require(bytes.size > IV_SIZE + 16)
                val key = checkNotNull(keyStore().getKey(alias, null) as? SecretKey)
                val cipher = Cipher.getInstance(TRANSFORM)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_SIZE))
                cipher.updateAAD(scope.toByteArray())
                val clear = cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)
                try {
                    val json = JSONArray(String(clear, Charsets.UTF_8))
                    WifiDetails(json.getString(0), json.getString(1))
                } finally {
                    clear.fill(0)
                }
            }
        }

    suspend fun forget() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                settings.edit { it.remove(entry) }
                val store = keyStore()
                if (store.containsAlias(alias)) store.deleteEntry(alias)
            }
        }
}
