package com.tennisspeed.pro.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.tennisspeed.pro.data.NormalizedPoint
import com.tennisspeed.pro.data.SpeedResult
import com.tennisspeed.pro.data.SpeedUnit
import com.tennisspeed.pro.data.TrackedBallPoint
import java.io.File
import java.io.FileOutputStream

object ResultExporter {

    fun saveThumbnail(context: Context, frame: Bitmap, recordId: String): String {
        val dir = File(context.filesDir, "thumbs").apply { mkdirs() }
        val file = File(dir, "$recordId.jpg")
        val targetW = 480
        val targetH = (frame.height * (targetW.toFloat() / frame.width.coerceAtLeast(1))).toInt()
            .coerceAtLeast(240)
        val scaled = Bitmap.createScaledBitmap(frame, targetW, targetH, true)
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        scaled.recycle()
        return file.absolutePath
    }

    fun renderAnnotatedCard(
        baseFrame: Bitmap,
        calTop: NormalizedPoint,
        calBottom: NormalizedPoint,
        referenceLengthCm: Double,
        points: List<TrackedBallPoint>,
        result: SpeedResult,
        unit: SpeedUnit,
        playerName: String,
        fpsText: String
    ): Bitmap {
        val out = baseFrame.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val scale = (w / 1080f).coerceAtLeast(0.6f)

        // Calibration green arrow line
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            strokeWidth = 8f * scale
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val ctX = calTop.x * w
        val ctY = calTop.y * h
        val cbX = calBottom.x * w
        val cbY = calBottom.y * h
        canvas.drawLine(ctX, ctY, cbX, cbY, greenPaint)

        val dotWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val dotGreen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(ctX, ctY, 16f * scale, dotWhite)
        canvas.drawCircle(ctX, ctY, 11f * scale, dotGreen)
        canvas.drawCircle(cbX, cbY, 16f * scale, dotWhite)
        canvas.drawCircle(cbX, cbY, 11f * scale, dotGreen)

        // Trajectory dashed line
        if (points.size >= 2) {
            val trajPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFE01B")
                strokeWidth = 6f * scale
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(18f * scale, 12f * scale), 0f)
            }
            for (i in 0 until points.size - 1) {
                val a = points[i].point
                val b = points[i + 1].point
                canvas.drawLine(a.x * w, a.y * h, b.x * w, b.y * h, trajPaint)
            }
        }

        // Ball points
        val dotRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EF4444")
            style = Paint.Style.FILL
        }
        points.forEach { pt ->
            val px = pt.point.x * w
            val py = pt.point.y * h
            canvas.drawCircle(px, py, 16f * scale, dotWhite)
            canvas.drawCircle(px, py, 11f * scale, dotRed)
        }

        // Bottom HUD Card
        val cardMargin = 36f * scale
        val cardHeight = 230f * scale
        val cardRect = RectF(cardMargin, h - cardHeight - cardMargin, w - cardMargin, h - cardMargin)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 16, 16, 20)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 255, 224, 27)
            strokeWidth = 3f * scale
            style = Paint.Style.STROKE
        }
        canvas.drawRoundRect(cardRect, 28f * scale, 28f * scale, bgPaint)
        canvas.drawRoundRect(cardRect, 28f * scale, 28f * scale, borderPaint)

        val speedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFE01B")
            textSize = 78f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f * scale
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B4BE")
            textSize = 26f * scale
        }

        val speedStr = SpeedCalculator.formatSpeed(result.speedKmh, unit)
        canvas.drawText(speedStr, cardRect.left + 36f * scale, cardRect.top + 96f * scale, speedPaint)

        val spinPart = if (result.estimatedRpm > 0) "${result.spinType.label} ~${result.estimatedRpm}RPM  •  " else ""
        val metricsLine = spinPart + String.format(
            "발사각 %.1f°  •  타점 %.0f cm",
            result.launchAngleDeg,
            result.estimatedContactHeightCm
        )
        canvas.drawText(metricsLine, cardRect.left + 36f * scale, cardRect.top + 150f * scale, subPaint)
        canvas.drawText(
            "$playerName  •  $fpsText  •  Tennis Speed Pro",
            cardRect.left + 36f * scale,
            cardRect.top + 196f * scale,
            mutedPaint
        )

        return out
    }

    fun shareAnnotatedCard(context: Context, bitmap: Bitmap) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "tennis_serve_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "테니스 스피드 Pro로 측정한 서브 속도입니다!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "측정 결과 공유하기"))
    }
}
