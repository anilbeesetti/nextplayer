package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import androidx.media3.common.util.ParsableBitArray
import androidx.media3.common.util.UnstableApi
import kotlin.math.pow
import kotlin.math.roundToInt

private val distributionIndexes = intArrayOf(
    1,
    5,
    10,
    25,
    50,
    75,
    90,
    95,
    99,
)
private val distributionPercentiles = doubleArrayOf(
    0.0,
    1.0,
    25.0,
    50.0,
    75.0,
    90.0,
    95.0,
    99.98,
    100.0,
)

private const val PQ_M1 = 2610.0 / 16384.0
private const val PQ_M2 = 2523.0 / 32.0
private const val PQ_C1 = 3424.0 / 4096.0
private const val PQ_C2 = 2413.0 / 128.0
private const val PQ_C3 = 2392.0 / 128.0

// Dolby Vision L1 supplies min/mean/max PQ. Estimate the HDR10+ distribution between those points.
@UnstableApi
internal fun hdr10PlusSei(level1: IntArray?, level6: IntArray?): ByteArray? {
    val max: Double
    val mean: Double
    val min: Double
    if (level1 != null) {
        max = level1[1] / 4095.0
        mean = (level1[2] / 4095.0).coerceAtMost(max)
        min = (level1[0] / 4095.0).coerceAtMost(mean)
    } else if (level6 != null && level6[0] > 0) {
        max = luminanceToPq(level6[0].toDouble())
        mean = luminanceToPq(level6[1].coerceAtMost(level6[0]).toDouble())
        min = 0.0
    } else {
        return null
    }
    val belowMean = mean - min
    val aboveMean = max - mean
    val distribution = doubleArrayOf(
        min,
        min + 0.05 * belowMean,
        min + 0.55 * belowMean,
        mean,
        mean + 0.25 * aboveMean,
        mean + 0.47 * aboveMean,
        mean + 0.62 * aboveMean,
        mean + 0.97 * aboveMean,
        max,
    )
    val values = intArrayOf(
        pqToTenthsOfNits(distribution[1]),
        pqToTenthsOfNits(mean + 0.95 * aboveMean), // DistributionY99
        percentBelow100Nits(distribution),
        pqToTenthsOfNits(distribution[2]),
        pqToTenthsOfNits(distribution[3]),
        pqToTenthsOfNits(distribution[4]),
        pqToTenthsOfNits(distribution[5]),
        pqToTenthsOfNits(distribution[6]),
        pqToTenthsOfNits(distribution[7]),
    )

    val payload = ByteArray(64)
    val bits = ParsableBitArray(payload)
    bits.putInt(
        0xb5,
        8,
    )
    bits.putInt(
        0x003c,
        16,
    )
    bits.putInt(
        0x0001,
        16,
    )
    bits.putInt(
        4,
        8,
    ) // SMPTE ST 2094-40 application identifier
    bits.putInt(
        1,
        8,
    ) // application version
    bits.putInt(
        1,
        2,
    ) // one processing window
    bits.putInt(
        0,
        28,
    ) // target display luminance and peak luminance flag, Profile A
    repeat(3) {
        bits.putInt(
            pqToTenthsOfNits(max),
            17,
        )
    }
    bits.putInt(
        pqToTenthsOfNits(mean),
        17,
    )
    bits.putInt(
        distributionIndexes.size,
        4,
    )
    distributionIndexes.forEachIndexed { index, percentile ->
        bits.putInt(
            percentile,
            7,
        )
        bits.putInt(
            values[index],
            17,
        )
    }
    bits.putInt(
        0,
        13,
    ) // bright pixel fraction, display peak, tone mapping and saturation flags
    val payloadSize = (bits.position + 7) / 8

    val rbsp = ByteArray(payloadSize + 3)
    rbsp[0] = 4 // registered ITU-T T.35 user data
    rbsp[1] = payloadSize.toByte()
    payload.copyInto(
        rbsp,
        destinationOffset = 2,
        endIndex = payloadSize,
    )
    rbsp[rbsp.lastIndex] = 0x80.toByte()
    val nal = ByteArray(6 + rbsp.size * 2)
    nal[3] = 1
    nal[4] = 0x4e // HEVC prefix SEI
    nal[5] = 1
    var end = 6
    var zeros = 0
    for (byte in rbsp) {
        if (zeros == 2 && (byte.toInt() and 0xff) <= 3) {
            nal[end++] = 3
            zeros = 0
        }
        nal[end++] = byte
        zeros = if (byte == 0.toByte()) zeros + 1 else 0
    }
    return nal.copyOf(end)
}

private fun luminanceToPq(nits: Double): Double {
    val power = (
        nits.coerceIn(
            0.0,
            10_000.0,
        ) / 10_000.0
        ).pow(PQ_M1)
    return ((PQ_C1 + PQ_C2 * power) / (1 + PQ_C3 * power)).pow(PQ_M2)
}

private fun pqToTenthsOfNits(pq: Double): Int {
    val power = pq.pow(1 / PQ_M2)
    val luminance = ((power - PQ_C1).coerceAtLeast(0.0) / (PQ_C2 - PQ_C3 * power)).pow(1 / PQ_M1)
    return (luminance * 100_000).roundToInt().coerceAtMost(100_000)
}

private fun percentBelow100Nits(distribution: DoubleArray): Int {
    val pq = luminanceToPq(100.0)
    if (pq < distribution.first()) return 0
    for (index in distribution.lastIndex downTo 1) {
        val lower = distribution[index - 1]
        val upper = distribution[index]
        if (pq >= upper) return distributionPercentiles[index].roundToInt()
        if (pq >= lower) {
            val ratio = (pq - lower) / (upper - lower)
            val from = distributionPercentiles[index - 1]
            return (from + ratio * (distributionPercentiles[index] - from)).roundToInt()
        }
    }
    return 0
}
