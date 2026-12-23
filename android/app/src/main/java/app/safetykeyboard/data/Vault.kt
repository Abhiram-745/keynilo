package app.safetykeyboard.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts and decrypts small pieces of data. An interface, because unit tests have no Android Keystore. */
interface Sealer {
    fun seal(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray
}

/**
 * AES-256-GCM with a key that lives in the phone's Keystore and cannot be copied out of it. The files are
 * useless on any other device, and after the app is removed.
 */
class KeystoreSealer(private val alias: String = "safety_vault") : Sealer {
    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    override fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key) }   // a fresh random IV every time
        return byteArrayOf(cipher.iv.size.toByte()) + cipher.iv + cipher.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray {
        if (sealed.isEmpty() || sealed[0] !in 12..16 || sealed.size <= sealed[0] + 1) throw AEADBadTagException("not ours")
        val ivEnd = 1 + sealed[0]
        val cipher = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 1, sealed[0].toInt())) }
        return cipher.doFinal(sealed, ivEnd, sealed.size - ivEnd)
    }

    private companion object {
        const val MODE = "AES/GCM/NoPadding"
    }
}

/** The saved data is still there, but could not be read just now. */
class VaultBusyException(cause: Throwable) : IOException(cause)

/** Encrypted files in private storage: alert history and trusted people. Excluded from backup and device transfer. */
class Vault(private val folder: File, private val sealer: Sealer) {

    /**
     * Null when there is nothing saved, or when nobody can read it any more: then the file is removed.
     * Throws [VaultBusyException] when the Keystore or the disk let us down this time. The file stays, so try again.
     */
    @Synchronized
    fun read(name: String): String? {
        val file = AtomicFile(File(folder, name))
        if (!file.baseFile.exists()) return null
        return try {
            sealer.open(file.readFully()).decodeToString()
        } catch (_: AEADBadTagException) {
            file.delete()   // the key is gone, or the file was changed: nobody can open it again
            null
        } catch (e: GeneralSecurityException) {
            throw VaultBusyException(e)
        } catch (e: ProviderException) {   // how some phones report a Keystore that does not answer
            throw VaultBusyException(e)
        } catch (e: IOException) {
            throw VaultBusyException(e)
        }
    }

    @Synchronized
    fun write(name: String, text: String): Boolean {
        folder.mkdirs()
        val file = AtomicFile(File(folder, name))
        return try {
            val sealed = sealer.seal(text.encodeToByteArray())
            val out = file.startWrite()
            try {
                out.write(sealed)
                file.finishWrite(out)
                true
            } catch (e: IOException) {
                file.failWrite(out)
                throw e
            }
        } catch (_: IOException) {
            false
        } catch (_: GeneralSecurityException) {
            false
        } catch (_: ProviderException) {
            false
        }
    }

    @Synchronized
    fun delete(name: String) = AtomicFile(File(folder, name)).delete()
}
