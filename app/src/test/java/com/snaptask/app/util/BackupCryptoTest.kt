package com.snaptask.app.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Random
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class BackupCryptoTest {

    private val password = "mat-khau-Việt-123".toCharArray()
    private val fastIterations = BackupCrypto.MIN_ITERATIONS

    private fun randomBytes(size: Int, seed: Long = 42L): ByteArray =
        ByteArray(size).also { Random(seed).nextBytes(it) }

    private fun encrypt(plain: ByteArray, pw: CharArray = password): ByteArray {
        val out = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream(plain), out, pw.copyOf(), fastIterations)
        return out.toByteArray()
    }

    private fun decrypt(cipher: ByteArray, pw: CharArray = password, max: Long = BackupCrypto.MAX_TOTAL_DECRYPTED_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        BackupCrypto.decryptStream(ByteArrayInputStream(cipher), out, pw.copyOf(), max)
        return out.toByteArray()
    }

    @Test
    fun `pbkdf2 matches JDK implementation`() {
        val salt = randomBytes(16, 7)
        val expected = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec("passwd".toCharArray(), salt, 1_000, 256)).encoded
        val actual = BackupCrypto.deriveKey("passwd".toCharArray(), salt, 1_000)
        assertArrayEquals(expected, actual)
    }

    @Test
    fun `round trip small payload`() {
        val plain = randomBytes(700)
        assertArrayEquals(plain, decrypt(encrypt(plain)))
    }

    @Test
    fun `round trip empty payload`() {
        assertEquals(0, decrypt(encrypt(ByteArray(0))).size)
    }

    @Test
    fun `round trip exactly one chunk boundary`() {
        val plain = randomBytes(BackupCrypto.CHUNK_SIZE)
        val sealed = encrypt(plain)
        // header + 4 + chunk + tag: đúng 1 chunk, không có chunk rỗng thừa.
        assertEquals(BackupCrypto.HEADER_SIZE + 4 + BackupCrypto.CHUNK_SIZE + BackupCrypto.TAG_SIZE, sealed.size)
        assertArrayEquals(plain, decrypt(sealed))
    }

    @Test
    fun `round trip multi chunk payload`() {
        val plain = randomBytes(160 * 1024 + 123)
        assertArrayEquals(plain, decrypt(encrypt(plain)))
    }

    @Test
    fun `same plaintext gives different ciphertext each time`() {
        val plain = randomBytes(1000)
        assertFalse(encrypt(plain).contentEquals(encrypt(plain)))
    }

    @Test
    fun `wrong password throws BackupAuthException`() {
        val sealed = encrypt(randomBytes(5000))
        try {
            decrypt(sealed, "sai-mat-khau".toCharArray())
            fail("Phải ném BackupAuthException")
        } catch (e: BackupAuthException) {
            // đúng
        }
    }

    @Test
    fun `flipped ciphertext bit is rejected`() {
        val sealed = encrypt(randomBytes(5000))
        sealed[BackupCrypto.HEADER_SIZE + 10] = (sealed[BackupCrypto.HEADER_SIZE + 10].toInt() xor 1).toByte()
        try {
            decrypt(sealed)
            fail("Phải bị từ chối")
        } catch (e: BackupAuthException) {
            // đúng
        }
    }

    @Test
    fun `flipped salt bit in header is rejected`() {
        val sealed = encrypt(randomBytes(5000))
        sealed[15] = (sealed[15].toInt() xor 1).toByte()
        try {
            decrypt(sealed)
            fail("Phải bị từ chối")
        } catch (e: BackupAuthException) {
            // đúng
        }
    }

    @Test
    fun `truncated last chunk is rejected`() {
        val sealed = encrypt(randomBytes(200 * 1024))
        val cut = sealed.copyOf(sealed.size - 20)
        try {
            decrypt(cut)
            fail("Phải bị từ chối")
        } catch (e: IOException) {
            // đúng (BackupAuthException cũng là IOException)
        }
    }

    @Test
    fun `dropping whole final chunk is rejected`() {
        val plain = randomBytes(BackupCrypto.CHUNK_SIZE * 2 + 10)
        val sealed = encrypt(plain)
        val firstTwoChunks = BackupCrypto.HEADER_SIZE + 2 * (4 + BackupCrypto.CHUNK_SIZE + BackupCrypto.TAG_SIZE)
        try {
            decrypt(sealed.copyOf(firstTwoChunks))
            fail("Cắt đúng ranh giới chunk vẫn phải bị phát hiện")
        } catch (e: BackupAuthException) {
            // đúng
        }
    }

    @Test
    fun `trailing garbage is rejected`() {
        val sealed = encrypt(randomBytes(3000))
        try {
            decrypt(sealed + byteArrayOf(1, 2, 3, 4, 5))
            fail("Phải bị từ chối")
        } catch (e: IOException) {
            // đúng
        }
    }

    @Test
    fun `forged iterations out of range are rejected before key derivation`() {
        for (bad in listOf(0, 1, BackupCrypto.MIN_ITERATIONS - 1, BackupCrypto.MAX_ITERATIONS + 1, Int.MAX_VALUE, -5)) {
            val sealed = encrypt(randomBytes(100))
            ByteBuffer.wrap(sealed).putInt(9, bad)
            try {
                decrypt(sealed)
                fail("Iterations $bad phải bị từ chối")
            } catch (e: IOException) {
                assertFalse("Iterations $bad không phải lỗi mật khẩu", e is BackupAuthException)
            }
        }
    }

    @Test
    fun `decrypted size cap is enforced`() {
        val sealed = encrypt(randomBytes(BackupCrypto.CHUNK_SIZE * 3))
        try {
            decrypt(sealed, max = 1000L)
            fail("Phải vượt trần")
        } catch (e: IOException) {
            assertFalse(e is BackupAuthException)
        }
    }

    @Test
    fun `hasEncryptedHeader tells encrypted from zip`() {
        val sealed = encrypt(randomBytes(10))
        assertTrue(BackupCrypto.hasEncryptedHeader(sealed.copyOf(8)))
        assertFalse(BackupCrypto.hasEncryptedHeader(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0, 0, 0)))
        assertFalse(BackupCrypto.hasEncryptedHeader(byteArrayOf(0x50, 0x4B)))
        assertFalse(BackupCrypto.hasEncryptedHeader(ByteArray(0)))
    }

    @Test
    fun `header layout is 41 bytes with magic and version`() {
        val sealed = encrypt(randomBytes(10))
        assertEquals("SNPTKENC", String(sealed, 0, 8, Charsets.US_ASCII))
        assertEquals(1, sealed[8].toInt())
        assertEquals(fastIterations, ByteBuffer.wrap(sealed, 9, 4).int)
        assertEquals(41, BackupCrypto.HEADER_SIZE)
    }
}
