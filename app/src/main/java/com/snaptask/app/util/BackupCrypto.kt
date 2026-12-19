package com.snaptask.app.util

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class BackupErrorCode {
    WRONG_PASSWORD,
    UNZIP_LIMIT_EXCEEDED,
    INVALID_ARCHIVE,
    IO_ERROR
}

/** Sai mật khẩu, hoặc tệp bị sửa / cắt cụt / hỏng thẻ xác thực GCM. */
class BackupAuthException(
    message: String,
    cause: Throwable? = null,
    val errorCode: BackupErrorCode = BackupErrorCode.WRONG_PASSWORD
) : IOException(message, cause)

/** Lỗi sao lưu/khôi phục kèm mã lỗi định danh để UI dịch đúng theo ngôn ngữ hệ thống. */
class BackupException(
    val errorCode: BackupErrorCode,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Mã hóa sao lưu bằng mật khẩu, chỉ dùng API chuẩn JDK/Android (không thêm thư viện).
 *
 * Container: header 41 byte (magic 8, version 1, iterations 4 BE, salt 16, baseNonce 12), sau đó các chunk
 * `cipherLen (4 BE) + ciphertext + tag 16`. Mỗi chunk plaintext tối đa 64 KiB nên RAM cố định, hợp máy yếu.
 * Nonce chunk i = baseNonce XOR i (8 byte cuối). AAD = header + i (8 byte) + cờ chunk cuối (1 byte), nên cắt cụt,
 * đảo thứ tự hoặc chèn rác ở cuối đều làm xác thực GCM hỏng.
 */
object BackupCrypto {

    private val MAGIC = "SNPTKENC".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 0x01
    const val HEADER_SIZE = 41
    const val SALT_SIZE = 16
    const val NONCE_SIZE = 12
    const val TAG_SIZE = 16
    const val KEY_SIZE = 32
    const val CHUNK_SIZE = 65_536
    const val DEFAULT_ITERATIONS = 120_000
    const val MIN_ITERATIONS = 10_000
    const val MAX_ITERATIONS = 600_000
    const val MAX_TOTAL_DECRYPTED_BYTES = 260L * 1024 * 1024

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val HMAC = "HmacSHA256"

    /** Chỉ cần 8 byte đầu của tệp. */
    fun hasEncryptedHeader(prefixBytes: ByteArray): Boolean {
        if (prefixBytes.size < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (prefixBytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        password: CharArray,
        iterations: Int = DEFAULT_ITERATIONS,
        random: SecureRandom = SecureRandom()
    ) {
        require(password.isNotEmpty()) { "Mật khẩu không được để trống." }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Số vòng lặp không hợp lệ." }

        val salt = ByteArray(SALT_SIZE).also { random.nextBytes(it) }
        val baseNonce = ByteArray(NONCE_SIZE).also { random.nextBytes(it) }
        val header = buildHeader(iterations, salt, baseNonce)
        val key = deriveKey(password, salt, iterations)
        try {
            val keySpec = SecretKeySpec(key, "AES")
            output.write(header)

            var current = ByteArray(CHUNK_SIZE)
            var next = ByteArray(CHUNK_SIZE)
            var currentLen = readFully(input, current)
            var index = 0L
            while (true) {
                // Đọc trước 1 chunk để biết chunk hiện tại có phải chunk cuối không.
                val nextLen = if (currentLen == CHUNK_SIZE) readFully(input, next) else 0
                val isFinal = nextLen == 0
                val cipher = newCipher(Cipher.ENCRYPT_MODE, keySpec, baseNonce, index)
                cipher.updateAAD(buildAad(header, index, isFinal))
                val sealed = cipher.doFinal(current, 0, currentLen)
                output.write(ByteBuffer.allocate(4).putInt(sealed.size).array())
                output.write(sealed)
                if (isFinal) break
                val swap = current
                current = next
                next = swap
                currentLen = nextLen
                index++
            }
            output.flush()
        } catch (e: GeneralSecurityException) {
            throw BackupException(BackupErrorCode.IO_ERROR, "Không thể mã hóa bản sao lưu.", e)
        } finally {
            key.fill(0)
        }
    }

    /** Giải mã tuần tự; trả số byte plaintext đã ghi. */
    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        password: CharArray,
        maxTotalBytes: Long = MAX_TOTAL_DECRYPTED_BYTES
    ): Long {
        val header = ByteArray(HEADER_SIZE)
        try {
            readExactly(input, header)
        } catch (e: EOFException) {
            throw BackupException(
                BackupErrorCode.INVALID_ARCHIVE,
                "Tệp sao lưu mã hóa bị cắt cụt hoặc không hợp lệ.",
                e
            )
        }
        if (!hasEncryptedHeader(header)) {
            throw BackupException(
                BackupErrorCode.INVALID_ARCHIVE,
                "Đây không phải tệp sao lưu mã hóa của SnapTask."
            )
        }
        if (header[8] != VERSION) {
            throw BackupException(
                BackupErrorCode.INVALID_ARCHIVE,
                "Phiên bản tệp mã hóa chưa được hỗ trợ."
            )
        }
        val iterations = ByteBuffer.wrap(header, 9, 4).int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw BackupException(
                BackupErrorCode.INVALID_ARCHIVE,
                "Tệp sao lưu có thông số mã hóa không hợp lệ."
            )
        }
        val salt = header.copyOfRange(13, 13 + SALT_SIZE)
        val baseNonce = header.copyOfRange(13 + SALT_SIZE, HEADER_SIZE)

        val key = deriveKey(password, salt, iterations)
        try {
            val keySpec = SecretKeySpec(key, "AES")
            val pushback = PushbackInputStream(input, 1)
            var index = 0L
            var total = 0L
            while (true) {
                val lenBytes = ByteArray(4)
                try {
                    readExactly(pushback, lenBytes)
                } catch (e: EOFException) {
                    throw BackupAuthException("Tệp sao lưu bị cắt cụt hoặc hỏng.", e)
                }
                val cipherLen = ByteBuffer.wrap(lenBytes).int
                if (cipherLen < TAG_SIZE || cipherLen > CHUNK_SIZE + TAG_SIZE) {
                    throw BackupAuthException("Tệp sao lưu bị hỏng (độ dài khối không hợp lệ).")
                }
                val sealed = ByteArray(cipherLen)
                try {
                    readExactly(pushback, sealed)
                } catch (e: EOFException) {
                    throw BackupAuthException("Tệp sao lưu bị cắt cụt hoặc hỏng.", e)
                }
                // Chunk cuối là chunk không còn byte nào theo sau.
                val peek = pushback.read()
                val isFinal = peek < 0
                if (!isFinal) pushback.unread(peek)

                val plain = try {
                    val cipher = newCipher(Cipher.DECRYPT_MODE, keySpec, baseNonce, index)
                    cipher.updateAAD(buildAad(header, index, isFinal))
                    cipher.doFinal(sealed)
                } catch (e: GeneralSecurityException) {
                    throw BackupAuthException("Sai mật khẩu hoặc tệp sao lưu đã bị sửa/hỏng.", e)
                }
                total += plain.size
                if (total > maxTotalBytes) {
                    plain.fill(0)
                    throw BackupException(
                        BackupErrorCode.UNZIP_LIMIT_EXCEEDED,
                        "Bản sao lưu giải mã ra quá lớn, đã dừng để bảo vệ máy."
                    )
                }
                output.write(plain)
                plain.fill(0)
                if (isFinal) break
                index++
            }
            output.flush()
            return total
        } finally {
            key.fill(0)
        }
    }

    /** PBKDF2-HMAC-SHA256 (RFC 2898) tự cài bằng `Mac`, vì `PBKDF2WithHmacSHA256` thiếu ở API 24–25. */
    internal fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val passwordBytes = utf8Bytes(password)
        try {
            return pbkdf2HmacSha256(passwordBytes, salt, iterations)
        } finally {
            passwordBytes.fill(0)
        }
    }

    internal fun pbkdf2HmacSha256(passwordBytes: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        require(passwordBytes.isNotEmpty()) { "Mật khẩu không được để trống." }
        val mac = Mac.getInstance(HMAC)
        val macKey = SecretKeySpec(passwordBytes, HMAC)
        try {
            mac.init(macKey)
            // dkLen = 32 = hLen, nên chỉ có đúng 1 khối (i = 1).
            mac.update(salt)
            mac.update(byteArrayOf(0, 0, 0, 1))
            var u = mac.doFinal()
            val result = u.copyOf()
            repeat(iterations - 1) {
                u = mac.doFinal(u)
                for (k in result.indices) {
                    result[k] = (result[k].toInt() xor u[k].toInt()).toByte()
                }
            }
            u.fill(0)
            return result
        } catch (e: GeneralSecurityException) {
            throw IOException("Không thể dẫn xuất khóa.", e)
        }
    }

    private fun utf8Bytes(chars: CharArray): ByteArray {
        val buffer = Charsets.UTF_8.encode(java.nio.CharBuffer.wrap(chars))
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        if (buffer.hasArray()) buffer.array().fill(0)
        return bytes
    }

    private fun buildHeader(iterations: Int, salt: ByteArray, baseNonce: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_SIZE)
        buf.put(MAGIC)
        buf.put(VERSION)
        buf.putInt(iterations)
        buf.put(salt)
        buf.put(baseNonce)
        return buf.array()
    }

    private fun buildAad(header: ByteArray, index: Long, isFinal: Boolean): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_SIZE + 8 + 1)
        buf.put(header)
        buf.putLong(index)
        buf.put(if (isFinal) 1 else 0)
        return buf.array()
    }

    private fun newCipher(mode: Int, key: SecretKeySpec, baseNonce: ByteArray, index: Long): Cipher {
        val nonce = baseNonce.copyOf()
        val indexBytes = ByteBuffer.allocate(8).putLong(index).array()
        for (i in 0 until 8) {
            nonce[NONCE_SIZE - 8 + i] = (nonce[NONCE_SIZE - 8 + i].toInt() xor indexBytes[i].toInt()).toByte()
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(mode, key, GCMParameterSpec(TAG_SIZE * 8, nonce))
        return cipher
    }

    /** Đọc tới khi đầy buffer hoặc hết luồng; trả số byte đọc được. */
    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun readExactly(input: InputStream, buffer: ByteArray) {
        if (readFully(input, buffer) < buffer.size) throw EOFException()
    }
}
