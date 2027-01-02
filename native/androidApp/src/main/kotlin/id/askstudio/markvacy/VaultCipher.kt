package id.askstudio.markvacy

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Independently authenticated, bounded-size records. File identity, record index and
 * length (including a mandatory authenticated end marker) are bound as AAD.
 * The random vault key is wrapped by the existing password-based NativeCrypto envelope.
 */
internal class VaultCipher(private val key: ByteArray) : AutoCloseable {
    private val random = SecureRandom()
    private val blockSize = 1024 * 1024
    private fun cipher(mode: Int, nonce: ByteArray, name: String, index: Long, size: Int): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            updateAAD("Markvacy vault v1:".toByteArray(Charsets.UTF_8))
            updateAAD(name.toByteArray(Charsets.UTF_8))
            updateAAD(ByteBuffer.allocate(12).putLong(index).putInt(size).array())
        }
    fun encrypt(name: String, input: InputStream, output: OutputStream) {
        val out = DataOutputStream(output)
        val buffer = ByteArray(blockSize)
        var index = 0L
        try {
            while (true) {
                var filled = 0
                while (filled < buffer.size) {
                    val n = input.read(buffer, filled, buffer.size - filled)
                    if (n < 0) break
                    check(n > 0) { "Pembacaan berkas terhenti." }
                    filled += n
                }
                val nonce = ByteArray(12).also(random::nextBytes)
                out.writeInt(filled)
                out.write(nonce)
                out.write(cipher(Cipher.ENCRYPT_MODE, nonce, name, index++, filled).doFinal(buffer, 0, filled))
                if (filled == 0) break
            }
            out.flush()
        } finally { buffer.fill(0) }
    }
    fun decrypt(name: String, input: InputStream, output: OutputStream, limit: Long): FileProof {
        val source = DataInputStream(input)
        val digest = MessageDigest.getInstance("SHA-256")
        var index = 0L
        var total = 0L
        while (true) {
            val n = source.readInt()
            require(n in 0..blockSize && total + n <= limit) { "Berkas koleksi tidak valid." }
            val nonce = ByteArray(12).also(source::readFully)
            val sealed = ByteArray(n + 16).also(source::readFully)
            val plain = cipher(Cipher.DECRYPT_MODE, nonce, name, index++, n).doFinal(sealed)
            try {
                require(plain.size == n)
                if (n == 0) {
                    require(source.read() == -1) { "Berkas koleksi memiliki data tambahan." }
                    return FileProof(total, digest.digest().hex())
                }
                digest.update(plain)
                output.write(plain)
                total += n
            } finally { plain.fill(0) }
        }
    }
    fun copyKey(): ByteArray = key.copyOf()
    override fun close() { key.fill(0) }
}

internal data class FileProof(val size: Long, val sha256: String)
internal fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }
internal fun InputStream.proof(): FileProof {
    val digest = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(64 * 1024)
    var size = 0L
    try {
        while (true) {
            val n = read(buf)
            if (n < 0) break
            check(n > 0)
            digest.update(buf, 0, n); size += n
        }
        return FileProof(size, digest.digest().hex())
    } finally { buf.fill(0) }
}
