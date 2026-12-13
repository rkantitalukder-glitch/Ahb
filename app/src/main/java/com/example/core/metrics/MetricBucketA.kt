package com.example.core.metrics

import com.example.core.crypto.ByteUnpacker

internal object MetricBucketA {
    private val maskScheme = intArrayOf(90, 51, 113)
    private val encScheme = intArrayOf(50, 71, 5, 42, 64, 75, 117, 28)

    private val maskApi = intArrayOf(75, 25, 98, 47)
    private val encApi = intArrayOf(42, 105, 11, 1, 44, 112, 22, 71, 62, 123, 76, 76, 36, 116)

    private val maskRaw = intArrayOf(126, 33, 85, 60)
    private val encRaw = intArrayOf(
        12, 64, 34, 18, 25, 72, 33, 84, 11, 67, 32, 79, 27, 83, 54, 83,
        16, 85, 48, 82, 10, 15, 54, 83, 19
    )

    private val maskAccept = intArrayOf(77, 44, 115)
    private val encAccept = intArrayOf(
        44, 92, 3, 33, 69, 16, 44, 88, 26, 34, 66, 92, 59, 66, 23,
        99, 75, 26, 57, 68, 6, 47, 2, 5, 126, 7, 25, 62, 67, 29
    )

    private val maskCacheHdr = intArrayOf(49, 101)
    private val encCacheHdr = intArrayOf(114, 4, 82, 13, 84, 72, 114, 10, 95, 17, 67, 10, 93)

    private val maskNoCache = intArrayOf(116, 26)
    private val encNoCache = intArrayOf(26, 117, 89, 121, 21, 121, 28, 127)

    fun scheme(): String = ByteUnpacker.unpack(encScheme, maskScheme)
    fun apiHost(): String = ByteUnpacker.unpack(encApi, maskApi)
    fun rawHost(): String = ByteUnpacker.unpack(encRaw, maskRaw)
    fun acceptHeaderVal(): String = ByteUnpacker.unpack(encAccept, maskAccept)
    fun cacheHeaderName(): String = ByteUnpacker.unpack(encCacheHdr, maskCacheHdr)
    fun cacheHeaderVal(): String = ByteUnpacker.unpack(encNoCache, maskNoCache)
}
