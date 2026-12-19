package app.bosunarr.data

import java.security.GeneralSecurityException

/**
 * Tells a lost/invalidated encryption key (the saved data can never be read again) from a transient Keystore hiccup
 * (right after boot, device locked, provider busy) that is worth retrying. Only the first may reset saved services.
 * Types are matched by name so this stays a plain JVM class (the Keystore exception types are Android-only).
 */
object KeyErrors {
    private val permanent = setOf(
        "KeyPermanentlyInvalidatedException",
        "AEADBadTagException",
        "BadPaddingException",
        "InvalidKeyException",
        "UnrecoverableKeyException",
        "InvalidProtocolBufferException",
    )

    fun isUnrecoverable(error: Throwable): Boolean {
        var e: Throwable? = error
        var depth = 0
        while (e != null && depth < 8) {
            // Tink reports "decryption failed" / "invalid keyset" as a bare GeneralSecurityException; its subclasses
            // such as KeyStoreException are the transient kind.
            if (e.javaClass == GeneralSecurityException::class.java) return true
            var c: Class<*>? = e.javaClass
            while (c != null) {
                if (c.simpleName in permanent) return true
                c = c.superclass
            }
            e = e.cause
            depth++
        }
        return false
    }
}
