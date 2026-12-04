package com.xupertv.androidtv.data.crypto

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object MagisCrypto {

    private const val KEY_HEX = "db5ddfdb869cff5e1beffe1cd37fdadb4f7fdfcdde69dd5b"
    const val CLIENT_META_SALT = "213f24ac-14b7-4c03-a209-383ead1b014f"
    const val SN_SALT = "ntFT65w6itH!lHCPw7D=@qnsFC5adD28"

    private val keyBytes: ByteArray by lazy { hexToBytes(KEY_HEX) }

    fun encryptBody(json: String): String {
        val cipher = Cipher.getInstance("DESede/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "DESede"))
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val b64Ascii = Base64.encodeToString(encrypted, Base64.NO_WRAP).toByteArray(Charsets.US_ASCII)
        return bytesToHex(b64Ascii)
    }

    fun decryptBlob(hexData: String): String {
        val asciiBytes = hexToBytes(hexData.trim())
        val b64String = String(asciiBytes, Charsets.US_ASCII)
        val encrypted = Base64.decode(b64String, Base64.DEFAULT)
        val cipher = Cipher.getInstance("DESede/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "DESede"))
        val decrypted = cipher.doFinal(encrypted)
        return String(decrypted, Charsets.UTF_8)
    }

    fun md5Hex(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytesToHex(digest)
    }

    fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val len = clean.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len - 1) {
            val hi = Character.digit(clean[i], 16)
            val lo = Character.digit(clean[i + 1], 16)
            out[i / 2] = ((hi shl 4) or lo).toByte()
            i += 2
        }
        return out
    }

    private const val HEX_CHARS = "0123456789abcdef"

    // --- Custom modified MD5 (signO3) for Magis Live Content-Auth ---

    private val LIVE_K: LongArray = longArrayOf(
        3614090360L, 3905402710L, 606105819L, 3250441966L,
        4118548399L, 1200080426L, 2821735955L, 4249261313L,
        1770035416L, 2336552879L, 4294925233L, 2304563134L,
        1804603682L, 4254626195L, 2792965006L, 1236535329L,
        4129170786L, 3225465664L, 643717713L, 3921069994L,
        3593408605L, 38016083L, 3634488961L, 3889429448L,
        568446438L, 3275163606L, 4107603335L, 1163531501L,
        2850285829L, 4243563512L, 1735328473L, 2368359562L,
        4294588738L, 2272392833L, 1839030562L, 4259657740L,
        2763975236L, 1272893353L, 4139469664L, 3200236656L,
        681279174L, 3936430074L, 3564056709L, 76029189L,
        3654602809L, 3871185381L, 530742520L, 3299628645L,
        4096336452L, 1126891415L, 2878612391L, 4237533241L,
        1700485571L, 2399980690L, 4293706877L, 2240044497L,
        1873313359L, 4264355552L, 2734768916L, 1309151649L,
        4149444226L, 3174756917L, 765973179L, 3951481745L
    )

    private val LIVE_S: IntArray = intArrayOf(
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21
    )

    private val LIVE_ROUND1: IntArray = intArrayOf(
        10, 11, 12, 13, 14, 15, 6, 7, 8, 9, 0, 1, 2, 3, 4, 5
    )

    private val LIVE_G: IntArray = IntArray(64) { i ->
        when {
            i < 16 -> LIVE_ROUND1[i]
            i < 32 -> (5 * i + 1) % 16
            i < 48 -> (3 * i + 5) % 16
            else -> (7 * i) % 16
        }
    }

    private val LIVE_SALT: ByteArray = intArrayOf(
        115, 97, 108, 116, 51, 51, 51, 51, 61, 52, 152, 13, 10, 21, 50, 201, 195, 130, 23, 8, 192
    ).map { it.toByte() }.toByteArray()

    private fun rotl32(value: Int, shift: Int): Int {
        return (value shl shift) or (value ushr (32 - shift))
    }

    private fun liveCompress(state: IntArray, data: ByteArray, offset: Int) {
        val m = IntArray(16)
        for (i in 0 until 16) {
            val o = offset + 4 * i
            m[i] = (data[o].toInt() and 0xFF) or
                ((data[o + 1].toInt() and 0xFF) shl 8) or
                ((data[o + 2].toInt() and 0xFF) shl 16) or
                ((data[o + 3].toInt() and 0xFF) shl 24)
        }
        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        for (i in 0 until 64) {
            val f = when {
                i < 16 -> (b and c) or (b.inv() and d)
                i < 32 -> (d and b) or (d.inv() and c)
                i < 48 -> b xor c xor d
                else -> c xor (b or d.inv())
            }
            val temp = f + a + LIVE_K[i].toInt() + m[LIVE_G[i]]
            a = d
            d = c
            c = b
            b += rotl32(temp, LIVE_S[i])
        }
        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
    }

    fun liveDigestHex(input: ByteArray): String {
        val state = intArrayOf(
            0x67452301,
            0xEFCDAB89.toInt(),
            0x98BADCFE.toInt(),
            0x10325476
        )
        val n = input.size
        val padLen = (56 - (n + 1) % 64 + 64) % 64
        val buf = ByteArray(n + 1 + padLen + 8)
        System.arraycopy(input, 0, buf, 0, n)
        buf[n] = 0x80.toByte()

        val bitLen = n.toLong() * 8L
        for (i in 0 until 8) {
            buf[n + 1 + padLen + i] = ((bitLen ushr (8 * i)) and 0xFFL).toByte()
        }

        var off = 0
        while (off < buf.size) {
            liveCompress(state, buf, off)
            off += 64
        }

        val sb = StringBuilder(32)
        for (word in state) {
            for (b in 0 until 4) {
                val byteVal = (word ushr (8 * b)) and 0xFF
                sb.append(HEX_CHARS[byteVal ushr 4])
                sb.append(HEX_CHARS[byteVal and 0x0F])
            }
        }
        return sb.toString()
    }

    fun signO3(tokenHex32: String, startMomentMs: Long): String {
        val base = "token=$tokenHex32&sign2_method=sign_o3&instance=0&start_moment=$startMomentMs"
            .toByteArray(Charsets.UTF_8)
        val combined = ByteArray(base.size + LIVE_SALT.size)
        System.arraycopy(base, 0, combined, 0, base.size)
        System.arraycopy(LIVE_SALT, 0, combined, base.size, LIVE_SALT.size)
        return liveDigestHex(combined)
    }
}
