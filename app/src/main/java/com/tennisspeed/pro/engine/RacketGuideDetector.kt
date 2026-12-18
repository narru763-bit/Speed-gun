package com.tennisspeed.pro.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.tennisspeed.pro.data.NormalizedPoint
import com.tennisspeed.pro.data.ShotType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class RacketGuideResult(
    val racketTop: NormalizedPoint,
    val racketBottom: NormalizedPoint,
    val shoulder: NormalizedPoint?,
    val elbow: NormalizedPoint?,
    val wrist: NormalizedPoint?,
    val hip: NormalizedPoint?,
    val knee: NormalizedPoint?,
    val ankle: NormalizedPoint?,
    val kneeAngleDeg: Double?,
    val elbowAngleDeg: Double?,
    val usedMediaPipe: Boolean
)

/**
 * AI Racket Calibration Guide & Forehand/Serve Posture Analyzer powered by Google MediaPipe Pose Landmarker.
 * Detects wrist (grip end), racket head tip via directional edge scanning, plus knee & elbow biomechanics angles.
 */
object RacketGuideDetector {

    private var cachedLandmarker: PoseLandmarker? = null

    private fun getOrCreateLandmarker(context: Context): PoseLandmarker? {
        cachedLandmarker?.let { return it }
        return runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("pose_landmarker_lite.task")
                .build()
            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumPoses(1)
                .build()
            PoseLandmarker.createFromOptions(context.applicationContext, options).also {
                cachedLandmarker = it
            }
        }.getOrNull()
    }

    private fun jointAngleDeg(a: NormalizedPoint, b: NormalizedPoint, c: NormalizedPoint): Double {
        val v1x = (a.x - b.x).toDouble()
        val v1y = (a.y - b.y).toDouble()
        val v2x = (c.x - b.x).toDouble()
        val v2y = (c.y - b.y).toDouble()
        val m1 = hypot(v1x, v1y)
        val m2 = hypot(v2x, v2y)
        if (m1 < 1e-5 || m2 < 1e-5) return 180.0
        val cosTheta = ((v1x * v2x + v1y * v2y) / (m1 * m2)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosTheta))
    }

    suspend fun detectRacketGuide(
        context: Context,
        frame: Bitmap,
        referenceRacketCm: Double,
        playerHeightCm: Double,
        shotType: ShotType = ShotType.SERVE
    ): RacketGuideResult? = withContext(Dispatchers.Default) {
        val landmarker = getOrCreateLandmarker(context)
        if (landmarker != null) {
            val mpResult = runCatching {
                val argb = if (frame.config == Bitmap.Config.ARGB_8888) {
                    frame
                } else {
                    frame.copy(Bitmap.Config.ARGB_8888, false)
                }
                val mpImage = BitmapImageBuilder(argb).build()
                landmarker.detect(mpImage)
            }.getOrNull()

            val landmarks = mpResult?.landmarks()?.firstOrNull()
            if (landmarks != null && landmarks.size >= 29) {
                val lShoulder = landmarks[11]
                val rShoulder = landmarks[12]
                val lElbow = landmarks[13]
                val rElbow = landmarks[14]
                val lWrist = landmarks[15]
                val rWrist = landmarks[16]
                val lHip = landmarks[23]
                val rHip = landmarks[24]
                val lKnee = landmarks[25]
                val rKnee = landmarks[26]
                val lAnkle = landmarks[27]
                val rAnkle = landmarks[28]

                val useRight = if (shotType == ShotType.SERVE) {
                    rWrist.y() <= lWrist.y()
                } else {
                    // For forehand, prefer the more extended arm away from torso center
                    val torsoX = (lShoulder.x() + rShoulder.x()) * 0.5f
                    abs(rWrist.x() - torsoX) >= abs(lWrist.x() - torsoX)
                }

                val shoulder = if (useRight) rShoulder else lShoulder
                val elbow = if (useRight) rElbow else lElbow
                val wrist = if (useRight) rWrist else lWrist
                val hip = if (useRight) rHip else lHip
                val knee = if (useRight) rKnee else lKnee
                val ankle = if (useRight) rAnkle else lAnkle

                val sPt = NormalizedPoint(shoulder.x(), shoulder.y())
                val ePt = NormalizedPoint(elbow.x(), elbow.y())
                val wPt = NormalizedPoint(wrist.x(), wrist.y())
                val hPt = NormalizedPoint(hip.x(), hip.y())
                val kPt = NormalizedPoint(knee.x(), knee.y())
                val aPt = NormalizedPoint(ankle.x(), ankle.y())

                val elbowDeg = jointAngleDeg(sPt, ePt, wPt)
                val kneeDeg = jointAngleDeg(hPt, kPt, aPt)

                val wPx = frame.width.toFloat()
                val hPx = frame.height.toFloat()

                val wristX = wrist.x() * wPx
                val wristY = wrist.y() * hPx
                val elbowX = elbow.x() * wPx
                val elbowY = elbow.y() * hPx

                val midShoulderY = (lShoulder.y() + rShoulder.y()) * 0.5f * hPx
                val midAnkleY = (lAnkle.y() + rAnkle.y()) * 0.5f * hPx
                val torsoLegPx = abs(midAnkleY - midShoulderY)

                val forearmPx = hypot(wristX - elbowX, wristY - elbowY)
                val estRacketPx = if (torsoLegPx > hPx * 0.25f) {
                    val estBodyPx = torsoLegPx / 0.72f
                    (estBodyPx * (referenceRacketCm / playerHeightCm.coerceIn(110.0, 220.0))).toFloat()
                } else {
                    (forearmPx * 2.45f).coerceIn(hPx * 0.14f, hPx * 0.36f)
                }.coerceIn(hPx * 0.12f, hPx * 0.42f)

                val baseAngle = atan2((wristY - elbowY).toDouble(), (wristX - elbowX).toDouble())
                val bestTip = refineRacketTipByEdgeScan(
                    frame = frame,
                    gripX = wristX,
                    gripY = wristY,
                    baseAngleRad = baseAngle,
                    estLengthPx = estRacketPx
                )

                return@withContext RacketGuideResult(
                    racketTop = NormalizedPoint(
                        x = (bestTip.first / wPx).coerceIn(0.03f, 0.97f),
                        y = (bestTip.second / hPx).coerceIn(0.03f, 0.97f)
                    ),
                    racketBottom = NormalizedPoint(
                        x = wrist.x().coerceIn(0.03f, 0.97f),
                        y = wrist.y().coerceIn(0.03f, 0.97f)
                    ),
                    shoulder = sPt,
                    elbow = ePt,
                    wrist = wPt,
                    hip = hPt,
                    knee = kPt,
                    ankle = aPt,
                    kneeAngleDeg = kneeDeg,
                    elbowAngleDeg = elbowDeg,
                    usedMediaPipe = true
                )
            }
        }
        null
    }

    private fun refineRacketTipByEdgeScan(
        frame: Bitmap,
        gripX: Float,
        gripY: Float,
        baseAngleRad: Double,
        estLengthPx: Float
    ): Pair<Float, Float> {
        val w = frame.width
        val h = frame.height
        var bestAngle = baseAngleRad
        var bestScore = -1.0

        for (degOffset in -24..24 step 3) {
            val rad = baseAngleRad + Math.toRadians(degOffset.toDouble())
            val cosA = cos(rad)
            val sinA = sin(rad)
            var edgeEnergy = 0.0
            val samples = 24
            for (s in 3..samples) {
                val dist = estLengthPx * (s.toFloat() / samples.toFloat())
                val px = (gripX + cosA * dist).toInt()
                val py = (gripY + sinA * dist).toInt()
                if (px in 2 until (w - 2) && py in 2 until (h - 2)) {
                    val c1 = frame.getPixel(px - 2, py)
                    val c2 = frame.getPixel(px + 2, py)
                    val c3 = frame.getPixel(px, py - 2)
                    val c4 = frame.getPixel(px, py + 2)
                    val gx = abs(Color.red(c2) - Color.red(c1)) +
                        abs(Color.green(c2) - Color.green(c1)) +
                        abs(Color.blue(c2) - Color.blue(c1))
                    val gy = abs(Color.red(c4) - Color.red(c3)) +
                        abs(Color.green(c4) - Color.green(c3)) +
                        abs(Color.blue(c4) - Color.blue(c3))
                    edgeEnergy += (gx + gy)
                }
            }
            val anglePrior = 1.0 - abs(degOffset) / 65.0
            val total = edgeEnergy * anglePrior
            if (total > bestScore) {
                bestScore = total
                bestAngle = rad
            }
        }

        val tipX = (gripX + cos(bestAngle) * estLengthPx).toFloat()
        val tipY = (gripY + sin(bestAngle) * estLengthPx).toFloat()
        return tipX to tipY
    }
}
