package com.tennisspeed.pro.engine

import com.tennisspeed.pro.data.NormalizedPoint
import com.tennisspeed.pro.data.ShotType
import com.tennisspeed.pro.data.SpeedResult
import com.tennisspeed.pro.data.SpeedUnit
import com.tennisspeed.pro.data.SpinType
import com.tennisspeed.pro.data.TrackedBallPoint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

object SpeedCalculator {

    fun calculate(
        calTop: NormalizedPoint,
        calBottom: NormalizedPoint,
        referenceLengthCm: Double,
        points: List<TrackedBallPoint>,
        frameWidth: Int,
        frameHeight: Int,
        slowMoMultiplier: Double,
        playerHeightCm: Double,
        shotType: ShotType = ShotType.SERVE,
        kneeAngleDeg: Double? = null,
        elbowAngleDeg: Double? = null
    ): SpeedResult? {
        if (points.size < 2 || frameWidth <= 0 || frameHeight <= 0) return null

        val calPx = hypot(
            ((calBottom.x - calTop.x) * frameWidth).toDouble(),
            ((calBottom.y - calTop.y) * frameHeight).toDouble()
        )
        if (calPx < 5.0) return null

        val cmPerPixel = referenceLengthCm / calPx
        val sorted = points.sortedBy { it.timeUs }

        val segmentSpeeds = mutableListOf<Double>()
        var totalDistCm = 0.0
        var totalRealSec = 0.0

        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            val dtVideoSec = (b.timeUs - a.timeUs) / 1_000_000.0
            if (dtVideoSec <= 0.0001) continue

            val dtRealSec = dtVideoSec * slowMoMultiplier.coerceIn(0.01, 4.0)
            val distPx = hypot(
                ((b.point.x - a.point.x) * frameWidth).toDouble(),
                ((b.point.y - a.point.y) * frameHeight).toDouble()
            )
            val distCm = distPx * cmPerPixel
            val segSpeedKmh = (distCm / 100.0) / dtRealSec * 3.6

            segmentSpeeds.add(segSpeedKmh)
            totalDistCm += distCm
            totalRealSec += dtRealSec
        }

        if (totalRealSec <= 0.00001) return null
        val averageSpeedKmh = (totalDistCm / 100.0) / totalRealSec * 3.6
        val speedMs = (averageSpeedKmh / 3.6).coerceAtLeast(1.0)

        val first = sorted.first().point
        val last = sorted.last().point
        val dxPx = abs((last.x - first.x) * frameWidth).toDouble()
        val dyPx = ((first.y - last.y) * frameHeight).toDouble() // positive = upward
        val launchAngleDeg = Math.toDegrees(atan2(dyPx, dxPx.coerceAtLeast(1.0)))

        val handleY = maxOf(calTop.y, calBottom.y)
        val deltaAboveHandleCm = ((handleY - first.y) * frameHeight).toDouble() * cmPerPixel
        val baseRatio = if (shotType == ShotType.SERVE) 1.12 else 0.54
        val estimatedContactHeightCm = (playerHeightCm * baseRatio + deltaAboveHandleCm)
            .coerceIn(playerHeightCm * 0.30, playerHeightCm * 1.75)

        // Magnus vertical acceleration & spin estimation when 3+ trajectory points exist
        val (spinType, estimatedRpm) = estimateSpinAndRpm(
            sorted = sorted,
            frameHeight = frameHeight,
            cmPerPixel = cmPerPixel,
            slowMoMultiplier = slowMoMultiplier,
            speedMs = speedMs,
            launchAngleDeg = launchAngleDeg,
            shotType = shotType
        )

        return SpeedResult(
            speedKmh = averageSpeedKmh.coerceIn(0.0, 320.0),
            launchAngleDeg = launchAngleDeg,
            estimatedContactHeightCm = estimatedContactHeightCm,
            segmentSpeedsKmh = segmentSpeeds,
            totalDistanceCm = totalDistCm,
            totalRealTimeMs = totalRealSec * 1000.0,
            spinType = spinType,
            estimatedRpm = estimatedRpm,
            kneeAngleDeg = kneeAngleDeg,
            elbowAngleDeg = elbowAngleDeg
        )
    }

    private fun estimateSpinAndRpm(
        sorted: List<TrackedBallPoint>,
        frameHeight: Int,
        cmPerPixel: Double,
        slowMoMultiplier: Double,
        speedMs: Double,
        launchAngleDeg: Double,
        shotType: ShotType
    ): Pair<SpinType, Int> {
        if (sorted.size < 3) {
            if (shotType == ShotType.FOREHAND || shotType == ShotType.BACKHAND) {
                val fallbackSpin = when {
                    launchAngleDeg >= 10.0 -> SpinType.TOPSPIN
                    launchAngleDeg <= -1.0 -> SpinType.SLICE
                    else -> SpinType.FLAT
                }
                return fallbackSpin to 0
            }
            return SpinType.UNKNOWN to 0
        }

        // Compute downward vertical acceleration (m/s^2) via discrete 2nd derivative across consecutive triplets
        val t0 = sorted.first().timeUs
        val times = sorted.map { ((it.timeUs - t0) / 1_000_000.0) * slowMoMultiplier }
        val yMetersDown = sorted.map { (it.point.y * frameHeight * cmPerPixel) / 100.0 }

        var accSum = 0.0
        var accCount = 0
        for (i in 0 until sorted.size - 2) {
            val dt1 = times[i + 1] - times[i]
            val dt2 = times[i + 2] - times[i + 1]
            val dtMid = 0.5 * (dt1 + dt2)
            if (dt1 > 0.0005 && dt2 > 0.0005 && dtMid > 0.0005) {
                val vy1 = (yMetersDown[i + 1] - yMetersDown[i]) / dt1
                val vy2 = (yMetersDown[i + 2] - yMetersDown[i + 1]) / dt2
                accSum += (vy2 - vy1) / dtMid
                accCount++
            }
        }

        if (accCount == 0) return SpinType.FLAT to 0
        val avgDownAcc = accSum / accCount
        val magnusDownAcc = avgDownAcc - 9.81 // >0 = topspin dip, <0 = slice float

        val spinType = when {
            magnusDownAcc >= 2.2 -> SpinType.TOPSPIN
            magnusDownAcc <= -2.2 -> SpinType.SLICE
            else -> SpinType.FLAT
        }

        // Empirical tennis ball Magnus lift relation: a_magnus ≈ 0.00016 * v(m/s) * RPM
        val rawRpm = (abs(magnusDownAcc) / (0.00016 * speedMs.coerceIn(8.0, 75.0)))
            .roundToInt()
            .coerceIn(0, 4200)
        // Round to nearest 50 RPM for realistic readout
        val roundedRpm = ((rawRpm + 25) / 50) * 50
        return spinType to roundedRpm
    }

    fun formatSpeed(speedKmh: Double, unit: SpeedUnit): String {
        return when (unit) {
            SpeedUnit.KMH_CM -> "${speedKmh.toInt()} km/h"
            SpeedUnit.MPH_IN -> "${(speedKmh * 0.621371).toInt()} mph"
        }
    }

    fun formatLength(lengthCm: Double, unit: SpeedUnit): String {
        return when (unit) {
            SpeedUnit.KMH_CM -> if (lengthCm >= 200.0) String.format("%.2f m", lengthCm / 100.0) else String.format("%.2f cm", lengthCm)
            SpeedUnit.MPH_IN -> String.format("%.2f in", lengthCm / 2.54)
        }
    }
}
