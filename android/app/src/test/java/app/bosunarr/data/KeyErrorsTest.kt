package app.bosunarr.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException

class KeyErrorsTest {
    @Test
    fun lostOrBrokenKeysAreUnrecoverable() {
        assertTrue(KeyErrors.isUnrecoverable(InvalidKeyException("Key permanently invalidated")))
        assertTrue(KeyErrors.isUnrecoverable(AEADBadTagException("tag mismatch")))
        assertTrue(KeyErrors.isUnrecoverable(UnrecoverableKeyException("gone")))
        // Tink's "decryption failed" is a bare GeneralSecurityException.
        assertTrue(KeyErrors.isUnrecoverable(GeneralSecurityException("decryption failed")))
    }

    @Test
    fun causeChainIsChecked() {
        assertTrue(KeyErrors.isUnrecoverable(RuntimeException("wrapper", InvalidKeyException("inner"))))
    }

    @Test
    fun transientErrorsAreNot() {
        assertFalse(KeyErrors.isUnrecoverable(ProviderException("Keystore not ready")))
        assertFalse(KeyErrors.isUnrecoverable(KeyStoreException("busy")))
        assertFalse(KeyErrors.isUnrecoverable(IOException("disk")))
        assertFalse(KeyErrors.isUnrecoverable(IllegalStateException("locked")))
        assertFalse(KeyErrors.isUnrecoverable(RuntimeException("wrapper", ProviderException("inner"))))
    }
}
