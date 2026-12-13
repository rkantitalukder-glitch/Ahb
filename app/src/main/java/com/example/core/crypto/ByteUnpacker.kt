package com.example.core.crypto

import java.util.Arrays

internal object ByteUnpacker {
    fun unpack(encoded: IntArray, mask: IntArray): String {
        val len = encoded.size
        val buf = ByteArray(len)
        return try {
            for (i in 0 until len) {
                buf[i] = (encoded[i] xor mask[i % mask.size]).toByte()
            }
            String(buf, Charsets.UTF_8)
        } finally {
            Arrays.fill(buf, 0.toByte())
        }
    }
}
