package com.example.core.sync

import com.example.core.crypto.ByteUnpacker

internal object SyncShardB {
    private val maskOwner = intArrayOf(99, 78, 29, 82)
    private val encOwner = intArrayOf(
        17, 37, 124, 60, 23, 39, 105, 51, 15, 59, 118, 54, 6, 60, 48, 53, 15, 39, 105, 49, 11
    )

    private val maskRepo = intArrayOf(57, 119, 42, 97)
    private val encRepo = intArrayOf(
        20, 24, 64, 0, 87, 3, 66, 0, 20, 25, 79, 25, 76, 4, 7, 13, 80, 20, 79, 15, 74, 18
    )

    private val maskBranch = intArrayOf(81, 24)
    private val encBranch = intArrayOf(60, 121, 56, 118)

    fun ownerSegment(): String = ByteUnpacker.unpack(encOwner, maskOwner)
    fun repoSegment(): String = ByteUnpacker.unpack(encRepo, maskRepo)
    fun branchSegment(): String = ByteUnpacker.unpack(encBranch, maskBranch)
}
