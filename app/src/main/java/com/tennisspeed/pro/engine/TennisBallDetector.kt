package com.tennisspeed.pro.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.tennisspeed.pro.data.NormalizedPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * On-device AI/CV tennis ball detector combining optic-yellow HSV color scoring,
 * temporal motion differencing against the previous frame, and spatial blob clustering.
 */
object TennisBallDetector {

    suspend fun detectBall(
        currentFrame: Bitmap,
        previousFrame: Bitmap? = null,
        hintPoint: NormalizedPoint? = null,
        searchRadiusNorm: Float = 0.30f
    ): NormalizedPoint? = withContext(Dispatchers.Default) {
        val targetW = 240
        val aspect = currentFrame.height.toFloat() / currentFrame.width.coerceAtLeast(1).toFloat()
        val targetH = (targetW * aspect).toInt().coerceIn(120, 480)

        val currScaled = Bitmap.createScaledBitmap(currentFrame, targetW, targetH, true)
        val prevScaled = previousFrame?.let {
            Bitmap.createScaledBitmap(it, targetW, targetH, true)
        }

        val currPixels = IntArray(targetW * targetH)
        currScaled.getPixels(currPixels, 0, targetW, 0, 0, targetW, targetH)

        val prevPixels = prevScaled?.let {
            IntArray(targetW * targetH).also { arr ->
                it.getPixels(arr, 0, targetW, 0, 0, targetW, targetH)
            }
        }

        val scores = FloatArray(targetW * targetH)
        val hsv = FloatArray(3)

        val minX: Int
        val maxX: Int
        val minY: Int
        val maxY: Int

        if (hintPoint != null) {
            val cx = (hintPoint.x * targetW).toInt()
            val cy = (hintPoint.y * targetH).toInt()
            val radX = (searchRadiusNorm * targetW).toInt().coerceAtLeast(28)
            val radY = (searchRadiusNorm * targetH).toInt().coerceAtLeast(28)
            minX = (cx - radX).coerceIn(2, targetW - 3)
            maxX = (cx + radX).coerceIn(2, targetW - 3)
            minY = (cy - radY).coerceIn(2, targetH - 3)
            maxY = (cy + radY).coerceIn(2, targetH - 3)
        } else {
            minX = 2
            maxX = targetW - 3
            minY = 2
            maxY = targetH - 3
        }

        for (y in minY..maxY) {
            val rowOffset = y * targetW
            for (x in minX..maxX) {
                val idx = rowOffset + x
                val c = currPixels[idx]
                Color.colorToHSV(c, hsv)
                val h = hsv[0]
                val s = hsv[1]
                val v = hsv[2]

                // Optic-yellow / chartreuse tennis ball hue range (~46..98 deg)
                if (h in 46f..98f && s >= 0.24f && v >= 0.30f) {
                    val hueCenterDist = abs(h - 68f) / 30f
                    val colorScore = (1f - hueCenterDist).coerceAtLeast(0.15f) * s * v

                    var motionBoost = 1.0f
                    if (prevPixels != null) {
                        val p = prevPixels[idx]
                        val diff = (
                            abs(Color.red(c) - Color.red(p)) +
                            abs(Color.green(c) - Color.green(p)) +
                            abs(Color.blue(c) - Color.blue(p))
                        ) / 765f
                        // Strongly favor moving optic-yellow objects over static background
                        motionBoost = if (diff > 0.08f) 1.5f + diff * 6.0f else 0.25f
                    }

                    // Slight preference for upper 75% of frame during serve if no hint
                    val verticalWeight = if (hintPoint == null && y > targetH * 0.78f) 0.4f else 1.0f
                    scores[idx] = colorScore * motionBoost * verticalWeight
                }
            }
        }

        // Spatial 5x5 box-filter peak search (tennis ball blob size at 240px width is ~4-14px)
        var bestScore = 0f
        var bestX = -1
        var bestY = -1
        val radius = 3

        for (y in (minY + radius)..(maxY - radius)) {
            for (x in (minX + radius)..(maxX - radius)) {
                var sum = 0f
                var activeCount = 0
                for (dy in -radius..radius) {
                    val rOff = (y + dy) * targetW
                    for (dx in -radius..radius) {
                        val sc = scores[rOff + x + dx]
                        if (sc > 0.05f) {
                            sum += sc
                            activeCount++
                        }
                    }
                }
                // Penalize huge flat yellow patches (e.g. bright yellow shirts) by checking border
                if (activeCount in 4..42 && sum > bestScore) {
                    bestScore = sum
                    bestX = x
                    bestY = y
                }
            }
        }

        currScaled.recycle()
        prevScaled?.recycle()

        if (bestX < 0 || bestScore < 0.85f) {
            // Fallback: if ROI search missed a very fast ball, retry full frame once
            if (hintPoint != null) {
                return@withContext detectBall(currentFrame, previousFrame, null, 1.0f)
            }
            return@withContext null
        }

        // Weighted centroid refinement around best peak
        var weightedX = 0f
        var weightedY = 0f
        var weightSum = 0f
        val refineR = 5
        for (dy in -refineR..refineR) {
            val yy = (bestY + dy).coerceIn(0, targetH - 1)
            for (dx in -refineR..refineR) {
                val xx = (bestX + dx).coerceIn(0, targetW - 1)
                val w = scores[yy * targetW + xx]
                if (w > 0f) {
                    weightedX += xx * w
                    weightedY += yy * w
                    weightSum += w
                }
            }
        }

        val finalX = if (weightSum > 0f) weightedX / weightSum else bestX.toFloat()
        val finalY = if (weightSum > 0f) weightedY / weightSum else bestY.toFloat()

        // Ensure we didn't just lock onto the exact same pixel when hintPoint was provided
        if (hintPoint != null) {
            val dist = sqrt(
                (finalX / targetW - hintPoint.x).let { it * it } +
                (finalY / targetH - hintPoint.y).let { it * it }
            )
            if (dist < 0.008f && previousFrame != null) {
                return@withContext null
            }
        }

        NormalizedPoint(
            x = (finalX / targetW.toFloat()).coerceIn(0.02f, 0.98f),
            y = (finalY / targetH.toFloat()).coerceIn(0.02f, 0.98f)
        )
    }
}
