package app.bosunarr.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * App state (services with their API keys/passwords, dashboard layout, appearance) in one DataStore file,
 * encrypted with AES-256-GCM. The key lives in the Android Keystore (hardware-backed where available), so the
 * file is useless off this device. Excluded from backups (see data_extraction_rules.xml).
 *
 * Saved services are only ever reset when the key is genuinely gone or the data genuinely unreadable (see
 * [KeyErrors]); transient Keystore errors are retried once and otherwise surface as an error instead of wiping. A
 * reset keeps the old file as `state.enc.bak` and raises [resetNotice] so the user is told.
 */
class SecureStore(context: Context) {
    private val stateFile = File(context.filesDir, "datastore/state.enc")
    private val prefs = context.getSharedPreferences("bosunarr_recovery", Context.MODE_PRIVATE)
    private val _resetNotice = MutableStateFlow(prefs.getBoolean(KEY_RESET_NOTICE, false))

    /** True once saved services had to be reset because the encryption key was lost; until the user dismisses it. */
    val resetNotice: StateFlow<Boolean> = _resetNotice

    fun dismissResetNotice() {
        prefs.edit().putBoolean(KEY_RESET_NOTICE, false).apply()
        _resetNotice.value = false
    }

    /** Keeps the unreadable file as `state.enc.bak` and remembers to tell the user. */
    private fun backUpAndNotify() {
        if (stateFile.exists() && stateFile.length() > 0) {
            runCatching { stateFile.copyTo(File(stateFile.parentFile, "state.enc.bak"), overwrite = true) }
            prefs.edit().putBoolean(KEY_RESET_NOTICE, true).commit()
            _resetNotice.value = true
        }
    }

    private val aead: Aead = run {
        AeadConfig.register()
        fun build() = AndroidKeysetManager.Builder()
            .withSharedPref(context, "bosunarr_keyset", "bosunarr_keyset_prefs")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://bosunarr_master_key")
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        try {
            build()
        } catch (first: Exception) {
            var failure: Exception = first
            if (!KeyErrors.isUnrecoverable(first)) {
                // Probably transient (Keystore not ready yet): one more try before giving up.
                try { Thread.sleep(300) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
                try {
                    return@run build()
                } catch (second: Exception) {
                    failure = second
                }
            }
            // Never wipe for an error we can't identify as a lost key: fail loudly and keep the data.
            if (!KeyErrors.isUnrecoverable(failure)) throw IllegalStateException("Secure storage is not available right now", failure)
            // The Keystore key was lost or invalidated (happens on some devices after a lock-screen reset): the saved
            // state can't be decrypted any more, so keep a copy, start fresh and tell the user.
            backUpAndNotify()
            context.getSharedPreferences("bosunarr_keyset_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            runCatching { java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("bosunarr_master_key") }
            stateFile.delete()
            build()
        }
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val associated = "bosunarr-state-v1".toByteArray()

    private fun decode(bytes: ByteArray): AppState =
        json.decodeFromString(AppState.serializer(), aead.decrypt(bytes, associated).decodeToString())

    private val serializer = object : Serializer<AppState> {
        override val defaultValue = AppState()
        override suspend fun readFrom(input: InputStream): AppState {
            val bytes = input.readBytes()
            if (bytes.isEmpty()) return defaultValue
            return try {
                decode(bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SerializationException) {
                backUpAndNotify()
                throw CorruptionException("Unreadable app state", e)
            } catch (e: Exception) {
                if (KeyErrors.isUnrecoverable(e)) {
                    backUpAndNotify()
                    throw CorruptionException("App state can't be decrypted", e)
                }
                // Transient (e.g. Keystore busy): retry once, then fail without touching the file.
                try {
                    decode(bytes)
                } catch (e2: CancellationException) {
                    throw e2
                } catch (e2: SerializationException) {
                    backUpAndNotify()
                    throw CorruptionException("Unreadable app state", e2)
                } catch (e2: Exception) {
                    if (KeyErrors.isUnrecoverable(e2)) {
                        backUpAndNotify()
                        throw CorruptionException("App state can't be decrypted", e2)
                    }
                    throw IOException("Secure storage is not available right now", e2)
                }
            }
        }
        override suspend fun writeTo(t: AppState, output: OutputStream) {
            output.write(aead.encrypt(json.encodeToString(AppState.serializer(), t).toByteArray(), associated))
        }
    }

    private val store: DataStore<AppState> = DataStoreFactory.create(
        serializer = serializer,
        // Only reached for a file that's provably unreadable; it was backed up and the user is told (see readFrom).
        corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { AppState() },
        produceFile = { stateFile },
    )

    val state: Flow<AppState> = store.data

    suspend fun update(transform: (AppState) -> AppState) {
        store.updateData(transform)
    }

    private companion object {
        const val KEY_RESET_NOTICE = "reset_notice"
    }
}
