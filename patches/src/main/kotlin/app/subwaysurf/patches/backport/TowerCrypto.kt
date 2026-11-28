package app.subwaysurf.patches.backport

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The container SYBO.Core.Crypt.EncryptedCTRStream uses for the files under assets/tower.
 *
 * Layout (from EncryptedCTRStream.SetupRead in libil2cpp.so, 3.42.2):
 *   [16 bytes initial counter][16 bytes AES-128 key][AES-128-CTR ciphertext]
 * The counter is incremented as one 128-bit big-endian integer
 * (CounterModeCryptoTransform.IncrementCounter), which is what javax "AES/CTR" does.
 * The key travels with the file, so this is obfuscation, not secrecy.
 */
internal object TowerCrypto {
    private const val BLOCK = 16
    const val HEADER_SIZE = 2 * BLOCK

    private val random = SecureRandom()

    fun decrypt(data: ByteArray): ByteArray {
        require(data.size >= HEADER_SIZE) { "Encrypted tower file is shorter than its header" }
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(data.copyOfRange(BLOCK, HEADER_SIZE), "AES"),
            IvParameterSpec(data.copyOfRange(0, BLOCK)),
        )
        return cipher.doFinal(data, HEADER_SIZE, data.size - HEADER_SIZE)
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val counter = ByteArray(BLOCK).also(random::nextBytes)
        val key = ByteArray(BLOCK).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(counter))
        return counter + key + cipher.doFinal(plain)
    }

    /**
     * Returns the plaintext JSON of a tower file and whether it was encrypted.
     * Newer or older builds that ship plain JSON are accepted as they are.
     */
    fun open(data: ByteArray): Pair<ByteArray, Boolean> {
        if (data.size >= HEADER_SIZE) {
            val plain = decrypt(data)
            if (looksLikeJson(plain)) return plain to true
        }
        require(looksLikeJson(data)) { "Tower file is neither SYBO CTR-encrypted nor plain JSON" }
        return data to false
    }

    private fun looksLikeJson(b: ByteArray): Boolean {
        var i = 0
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) i = 3
        while (i < b.size && b[i].toInt().toChar().isWhitespace()) i++
        return i < b.size && (b[i] == '{'.code.toByte() || b[i] == '['.code.toByte())
    }

    fun sha1Hex(data: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(data).joinToString("") { "%02x".format(it) }
}
