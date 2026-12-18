package com.tennisspeed.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tennisspeed.pro.data.AppSettings
import com.tennisspeed.pro.data.NormalizedPoint
import com.tennisspeed.pro.data.PlayerProfile
import com.tennisspeed.pro.data.ServeAnalysisRecord
import com.tennisspeed.pro.data.ShotType
import com.tennisspeed.pro.data.SpinType
import com.tennisspeed.pro.data.SlowMoMode
import com.tennisspeed.pro.data.SpeedResult
import com.tennisspeed.pro.data.TrackedBallPoint
import com.tennisspeed.pro.engine.RacketGuideDetector
import com.tennisspeed.pro.engine.RacketGuideResult
import com.tennisspeed.pro.engine.ResultExporter
import com.tennisspeed.pro.engine.SpeedCalculator
import com.tennisspeed.pro.engine.TennisBallDetector
import com.tennisspeed.pro.engine.VideoFrameDecoder
import com.tennisspeed.pro.ui.theme.BallRed
import com.tennisspeed.pro.ui.theme.BgBlack
import com.tennisspeed.pro.ui.theme.BorderSubtle
import com.tennisspeed.pro.ui.theme.CalibrationGreen
import com.tennisspeed.pro.ui.theme.SurfaceCard
import com.tennisspeed.pro.ui.theme.SurfaceElevated
import com.tennisspeed.pro.ui.theme.TennisYellow
import com.tennisspeed.pro.ui.theme.TextPrimary
import com.tennisspeed.pro.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class AnalysisStep {
    TRIM,
    CALIBRATE_FRAME,
    CALIBRATE_TOP,
    CALIBRATE_BOTTOM,
    CALIBRATE_CONFIRM,
    FIND_IMPACT_FRAME,
    PICK_BALL_START,
    ADVANCE_FRAME,
    PICK_BALL_NEXT,
    RESULT
}

private data class AnalysisSnapshot(
    val step: AnalysisStep,
    val calTop: NormalizedPoint?,
    val calBottom: NormalizedPoint?,
    val trackedPoints: List<TrackedBallPoint>,
    val currentTimeMs: Long
)

@Composable
fun AnalysisScreen(
    videoUri: Uri,
    settings: AppSettings,
    activePlayer: PlayerProfile,
    onSaveRecord: (ServeAnalysisRecord) -> Unit,
    onOpenCompare: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val decoder = remember(videoUri) {
        runCatching { VideoFrameDecoder(context, videoUri) }.getOrNull()
    }

    DisposableEffect(decoder) {
        onDispose { decoder?.release() }
    }

    if (decoder == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("영상을 불러올 수 없습니다.", color = TextPrimary, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                ) {
                    Text("돌아가기", color = Color.Black)
                }
            }
        }
        return
    }

    val meta = decoder.metadata
    val frameMs = meta.frameDurationMs
    val fiveFrameMs = frameMs * 5L

    var slowMoMode by remember { mutableStateOf(settings.slowMoMode) }
    var step by remember { mutableStateOf(AnalysisStep.TRIM) }

    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(meta.durationMs) }
    var currentTimeMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }

    var currentFrame by remember { mutableStateOf<Bitmap?>(null) }
    var previousBallFrame by remember { mutableStateOf<Bitmap?>(null) }
    var activeVideoView by remember { mutableStateOf<VideoView?>(null) }

    var calTop by remember { mutableStateOf<NormalizedPoint?>(null) }
    var calBottom by remember { mutableStateOf<NormalizedPoint?>(null) }
    var poseGuide by remember { mutableStateOf<RacketGuideResult?>(null) }
    var capturedKneeDeg by remember { mutableStateOf<Double?>(null) }
    var capturedElbowDeg by remember { mutableStateOf<Double?>(null) }
    var draggingCalEnd by remember { mutableStateOf<String?>(null) } // "TOP" | "BOTTOM"

    var trackedPoints by remember { mutableStateOf<List<TrackedBallPoint>>(emptyList()) }
    var pendingBallPoint by remember { mutableStateOf<NormalizedPoint?>(null) }

    var isDetectingAi by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var activeLoupeNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var activeLoupeColor by remember { mutableStateOf(CalibrationGreen) }

    var undoStack by remember { mutableStateOf<List<AnalysisSnapshot>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<AnalysisSnapshot>>(emptyList()) }
    var finalResult by remember { mutableStateOf<SpeedResult?>(null) }
    var hasSavedCurrent by remember { mutableStateOf(false) }

    fun pushUndo() {
        undoStack = undoStack + AnalysisSnapshot(step, calTop, calBottom, trackedPoints, currentTimeMs)
        redoStack = emptyList()
    }

    fun performUndo() {
        val last = undoStack.lastOrNull() ?: return
        redoStack = redoStack + AnalysisSnapshot(step, calTop, calBottom, trackedPoints, currentTimeMs)
        undoStack = undoStack.dropLast(1)
        step = last.step
        calTop = last.calTop
        calBottom = last.calBottom
        trackedPoints = last.trackedPoints
        currentTimeMs = last.currentTimeMs
        pendingBallPoint = null
        finalResult = null
    }

    fun performRedo() {
        val next = redoStack.lastOrNull() ?: return
        undoStack = undoStack + AnalysisSnapshot(step, calTop, calBottom, trackedPoints, currentTimeMs)
        redoStack = redoStack.dropLast(1)
        step = next.step
        calTop = next.calTop
        calBottom = next.calBottom
        trackedPoints = next.trackedPoints
        currentTimeMs = next.currentTimeMs
        pendingBallPoint = null
    }

    LaunchedEffect(currentTimeMs, isPlaying) {
        if (!isPlaying || currentFrame == null) {
            currentFrame = decoder.getFrameAtUs(currentTimeMs * 1000L)
        }
    }

    LaunchedEffect(isPlaying, trimStartMs, trimEndMs) {
        if (isPlaying) {
            while (isPlaying) {
                delay(40L)
                val vv = activeVideoView
                if (vv != null && vv.isPlaying) {
                    val pos = vv.currentPosition.toLong()
                    if (pos >= trimEndMs) {
                        vv.seekTo(trimStartMs.toInt())
                        currentTimeMs = trimStartMs
                    } else if (pos >= trimStartMs) {
                        currentTimeMs = pos
                    }
                }
            }
        } else {
            runCatching { activeVideoView?.pause() }
        }
    }

    val liveResult = remember(calTop, calBottom, trackedPoints, pendingBallPoint, slowMoMode) {
        val top = calTop ?: return@remember null
        val bot = calBottom ?: return@remember null
        val allPts = if (pendingBallPoint != null) {
            trackedPoints + TrackedBallPoint(currentTimeMs * 1000L, pendingBallPoint!!, false)
        } else {
            trackedPoints
        }
        SpeedCalculator.calculate(
            calTop = top,
            calBottom = bot,
            referenceLengthCm = settings.activeReferenceCm,
            points = allPts,
            frameWidth = meta.width,
            frameHeight = meta.height,
            slowMoMultiplier = meta.resolveSlowMoMultiplier(slowMoMode),
            playerHeightCm = activePlayer.heightCm,
            shotType = settings.shotType,
            kneeAngleDeg = capturedKneeDeg,
            elbowAngleDeg = capturedElbowDeg
        )
    }

    fun finalizeAndSave() {
        val top = calTop ?: return
        val bot = calBottom ?: return
        val committed = if (pendingBallPoint != null) {
            trackedPoints + TrackedBallPoint(currentTimeMs * 1000L, pendingBallPoint!!, false)
        } else {
            trackedPoints
        }
        val computed = SpeedCalculator.calculate(
            calTop = top,
            calBottom = bot,
            referenceLengthCm = settings.activeReferenceCm,
            points = committed,
            frameWidth = meta.width,
            frameHeight = meta.height,
            slowMoMultiplier = meta.resolveSlowMoMultiplier(slowMoMode),
            playerHeightCm = activePlayer.heightCm,
            shotType = settings.shotType,
            kneeAngleDeg = capturedKneeDeg,
            elbowAngleDeg = capturedElbowDeg
        ) ?: return

        pushUndo()
        trackedPoints = committed
        pendingBallPoint = null
        finalResult = computed
        step = AnalysisStep.RESULT

        if (!hasSavedCurrent) {
            hasSavedCurrent = true
            val recId = UUID.randomUUID().toString()
            val thumbPath = currentFrame?.let {
                runCatching { ResultExporter.saveThumbnail(context, it, recId) }.getOrDefault("")
            } ?: ""
            onSaveRecord(
                ServeAnalysisRecord(
                    id = recId,
                    playerId = activePlayer.id,
                    playerName = activePlayer.name,
                    shotType = settings.shotType,
                    speedKmh = computed.speedKmh,
                    spinType = computed.spinType,
                    estimatedRpm = computed.estimatedRpm,
                    kneeAngleDeg = computed.kneeAngleDeg,
                    elbowAngleDeg = computed.elbowAngleDeg,
                    launchAngleDeg = computed.launchAngleDeg,
                    contactHeightCm = computed.estimatedContactHeightCm,
                    fps = meta.fps,
                    slowMoLabel = meta.resolveSlowMoLabel(slowMoMode),
                    referenceLengthCm = settings.activeReferenceCm,
                    thumbnailPath = thumbPath,
                    videoUri = videoUri.toString(),
                    pointCount = committed.size
                )
            )
        }
    }

    fun runAiRacketGuide() {
        val bmp = currentFrame ?: return
        scope.launch {
            isDetectingAi = true
            val detected = RacketGuideDetector.detectRacketGuide(
                context = context,
                frame = bmp,
                referenceRacketCm = settings.activeReferenceCm,
                playerHeightCm = activePlayer.heightCm,
                shotType = settings.shotType
            )
            isDetectingAi = false
            if (detected != null) {
                pushUndo()
                calTop = detected.racketTop
                calBottom = detected.racketBottom
                poseGuide = detected
                capturedKneeDeg = detected.kneeAngleDeg
                capturedElbowDeg = detected.elbowAngleDeg
                step = AnalysisStep.CALIBRATE_CONFIRM
                Toast.makeText(
                    context,
                    "AI가 손목과 라켓 끝을 잡았습니다! 녹색 점을 드래그해 미세 조정하세요.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    "선수의 팔/라켓을 자동 인식하지 못했습니다. 라켓 끝을 직접 터치해 주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    fun screenOffsetToNorm(offset: Offset): NormalizedPoint? {
        val bmp = currentFrame ?: return null
        val boxW = viewportSize.width.toFloat().coerceAtLeast(1f)
        val boxH = viewportSize.height.toFloat().coerceAtLeast(1f)
        val fitScale = min(boxW / bmp.width.toFloat(), boxH / bmp.height.toFloat())
        val drawW = bmp.width * fitScale
        val drawH = bmp.height * fitScale
        val offX = (boxW - drawW) / 2f
        val offY = (boxH - drawH) / 2f

        val unzoomedX = (offset.x - boxW / 2f) / zoomScale + boxW / 2f
        val unzoomedY = (offset.y - boxH / 2f) / zoomScale + boxH / 2f

        val nx = ((unzoomedX - offX) / drawW).coerceIn(0f, 1f)
        val ny = ((unzoomedY - offY) / drawH).coerceIn(0f, 1f)
        return NormalizedPoint(nx, ny)
    }

    fun applyTouchPoint(norm: NormalizedPoint) {
        when (step) {
            AnalysisStep.CALIBRATE_TOP -> {
                calTop = norm
                activeLoupeColor = CalibrationGreen
            }
            AnalysisStep.CALIBRATE_BOTTOM -> {
                calBottom = norm
                activeLoupeColor = CalibrationGreen
            }
            AnalysisStep.CALIBRATE_CONFIRM -> {
                if (draggingCalEnd == "TOP") calTop = norm
                else if (draggingCalEnd == "BOTTOM") calBottom = norm
                activeLoupeColor = CalibrationGreen
            }
            AnalysisStep.PICK_BALL_START, AnalysisStep.PICK_BALL_NEXT -> {
                pendingBallPoint = norm
                activeLoupeColor = BallRed
            }
            else -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
    ) {
        // Video Frame + Interactive Canvas Viewport
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewportSize = it }
                .pointerInput(step, zoomScale, currentFrame) {
                    val interactive = step in setOf(
                        AnalysisStep.CALIBRATE_TOP,
                        AnalysisStep.CALIBRATE_BOTTOM,
                        AnalysisStep.PICK_BALL_START,
                        AnalysisStep.PICK_BALL_NEXT
                    )
                    if (!interactive) return@pointerInput
                    detectTapGestures { offset ->
                        val norm = screenOffsetToNorm(offset) ?: return@detectTapGestures
                        if (step == AnalysisStep.CALIBRATE_TOP) {
                            pushUndo()
                            calTop = norm
                            step = AnalysisStep.CALIBRATE_BOTTOM
                        } else if (step == AnalysisStep.CALIBRATE_BOTTOM) {
                            pushUndo()
                            calBottom = norm
                            step = AnalysisStep.CALIBRATE_CONFIRM
                        } else {
                            applyTouchPoint(norm)
                        }
                    }
                }
                .pointerInput(step, zoomScale, currentFrame, calTop, calBottom) {
                    val interactive = step in setOf(
                        AnalysisStep.CALIBRATE_TOP,
                        AnalysisStep.CALIBRATE_BOTTOM,
                        AnalysisStep.CALIBRATE_CONFIRM,
                        AnalysisStep.PICK_BALL_START,
                        AnalysisStep.PICK_BALL_NEXT
                    )
                    if (!interactive) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            val norm = screenOffsetToNorm(start) ?: return@detectDragGestures
                            if (step == AnalysisStep.CALIBRATE_CONFIRM) {
                                val t = calTop
                                val b = calBottom
                                if (t != null && b != null) {
                                    val dTop = hypot(norm.x - t.x, norm.y - t.y)
                                    val dBot = hypot(norm.x - b.x, norm.y - b.y)
                                    draggingCalEnd = if (dTop <= dBot) "TOP" else "BOTTOM"
                                }
                            }
                            applyTouchPoint(norm)
                            activeLoupeNorm = norm
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val norm = screenOffsetToNorm(change.position) ?: return@detectDragGestures
                            applyTouchPoint(norm)
                            activeLoupeNorm = norm
                        },
                        onDragEnd = {
                            activeLoupeNorm = null
                            draggingCalEnd = null
                            if (step == AnalysisStep.CALIBRATE_TOP && calTop != null) {
                                step = AnalysisStep.CALIBRATE_BOTTOM
                            } else if (step == AnalysisStep.CALIBRATE_BOTTOM && calBottom != null) {
                                step = AnalysisStep.CALIBRATE_CONFIRM
                            }
                        },
                        onDragCancel = {
                            activeLoupeNorm = null
                            draggingCalEnd = null
                        }
                    )
                }
        ) {
            if (isPlaying) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val vv = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER
                                )
                                setVideoURI(videoUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    val startAt = currentTimeMs.coerceIn(trimStartMs, trimEndMs).toInt()
                                    seekTo(startAt)
                                    start()
                                }
                                setOnCompletionListener {
                                    seekTo(trimStartMs.toInt())
                                    start()
                                }
                            }
                            activeVideoView = vv
                            addView(vv)
                        }
                    },
                    onRelease = {
                        runCatching { activeVideoView?.stopPlayback() }
                        activeVideoView = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
                )
            }

            val frameBmp = currentFrame
            if (!isPlaying && frameBmp != null) {
                val imgBmp = remember(frameBmp) { frameBmp.asImageBitmap() }
                Image(
                    bitmap = imgBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boxW = size.width
                    val boxH = size.height
                    val fitScale = min(boxW / frameBmp.width.toFloat(), boxH / frameBmp.height.toFloat())
                    val drawW = frameBmp.width * fitScale
                    val drawH = frameBmp.height * fitScale
                    val offX = (boxW - drawW) / 2f
                    val offY = (boxH - drawH) / 2f

                    fun normToScreen(p: NormalizedPoint): Offset {
                        val ux = offX + p.x * drawW
                        val uy = offY + p.y * drawH
                        return Offset(
                            x = (ux - boxW / 2f) * zoomScale + boxW / 2f,
                            y = (uy - boxH / 2f) * zoomScale + boxH / 2f
                        )
                    }

                    // Draw MediaPipe Pose arm skeleton during calibration confirmation
                    if (step == AnalysisStep.CALIBRATE_CONFIRM) {
                        val pg = poseGuide
                        if (pg?.shoulder != null && pg.elbow != null && pg.wrist != null) {
                            val sPt = normToScreen(pg.shoulder)
                            val ePt = normToScreen(pg.elbow)
                            val wPt = normToScreen(pg.wrist)
                            val poseCyan = Color(0xFF38BDF8)
                            drawLine(poseCyan.copy(alpha = 0.85f), sPt, ePt, strokeWidth = 6f)
                            drawLine(poseCyan.copy(alpha = 0.85f), ePt, wPt, strokeWidth = 6f)
                            drawCircle(poseCyan, 10f, sPt)
                            drawCircle(poseCyan, 10f, ePt)
                            drawCircle(poseCyan, 10f, wPt)
                        }
                    }

                    // Calibration points & green arrow
                    val top = calTop
                    val bot = calBottom
                    if (top != null && bot != null) {
                        val p1 = normToScreen(top)
                        val p2 = normToScreen(bot)
                        drawLine(Color.White, p1, p2, strokeWidth = 10f)
                        drawLine(CalibrationGreen, p1, p2, strokeWidth = 6f)
                        val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                        val labelPaint = Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 34f
                            isAntiAlias = true
                            setShadowLayer(6f, 0f, 2f, android.graphics.Color.BLACK)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            SpeedCalculator.formatLength(settings.activeReferenceCm, settings.speedUnit),
                            mid.x - 90f,
                            mid.y,
                            labelPaint
                        )
                    }
                    top?.let {
                        val c = normToScreen(it)
                        drawCircle(Color.White, if (step == AnalysisStep.CALIBRATE_CONFIRM) 19f else 15f, c)
                        drawCircle(CalibrationGreen, if (step == AnalysisStep.CALIBRATE_CONFIRM) 13f else 10f, c)
                    }
                    bot?.let {
                        val c = normToScreen(it)
                        drawCircle(Color.White, if (step == AnalysisStep.CALIBRATE_CONFIRM) 19f else 15f, c)
                        drawCircle(CalibrationGreen, if (step == AnalysisStep.CALIBRATE_CONFIRM) 13f else 10f, c)
                    }

                    // Tracked ball points & trajectory line
                    val allBallPts = if (pendingBallPoint != null) {
                        trackedPoints.map { it.point } + pendingBallPoint!!
                    } else {
                        trackedPoints.map { it.point }
                    }
                    if (allBallPts.size >= 2) {
                        for (i in 0 until allBallPts.size - 1) {
                            drawLine(
                                color = TennisYellow,
                                start = normToScreen(allBallPts[i]),
                                end = normToScreen(allBallPts[i + 1]),
                                strokeWidth = 5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                            )
                        }
                    }
                    allBallPts.forEachIndexed { idx, pt ->
                        val c = normToScreen(pt)
                        drawCircle(Color.White, 15f, c)
                        drawCircle(BallRed, 10.5f, c)
                        if (idx == allBallPts.lastIndex && (finalResult != null || liveResult != null)) {
                            val spd = (finalResult ?: liveResult)!!.speedKmh
                            val spdPaint = Paint().apply {
                                color = android.graphics.Color.WHITE
                                textSize = 42f
                                isFakeBoldText = true
                                isAntiAlias = true
                                setShadowLayer(8f, 0f, 2f, android.graphics.Color.BLACK)
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                SpeedCalculator.formatSpeed(spd, settings.speedUnit),
                                (c.x - 60f).coerceIn(20f, boxW - 220f),
                                (c.y - 28f).coerceAtLeast(120f),
                                spdPaint
                            )
                        }
                    }

                    // Magnifier Loupe (2.8x zoom) when dragging
                    activeLoupeNorm?.let { target ->
                        val screenPt = normToScreen(target)
                        val loupeRadius = 115f
                        val loupeCenter = Offset(
                            x = screenPt.x.coerceIn(loupeRadius + 24f, boxW - loupeRadius - 24f),
                            y = if (screenPt.y > loupeRadius * 2.5f + 120f) {
                                screenPt.y - loupeRadius * 1.8f
                            } else {
                                screenPt.y + loupeRadius * 1.8f
                            }
                        )
                        val cropHalfPx = (min(frameBmp.width, frameBmp.height) * 0.08f).roundToInt().coerceAtLeast(24)
                        val srcCx = (target.x * frameBmp.width).roundToInt()
                        val srcCy = (target.y * frameBmp.height).roundToInt()
                        val srcX = (srcCx - cropHalfPx).coerceIn(0, (frameBmp.width - cropHalfPx * 2).coerceAtLeast(0))
                        val srcY = (srcCy - cropHalfPx).coerceIn(0, (frameBmp.height - cropHalfPx * 2).coerceAtLeast(0))
                        val srcW = (cropHalfPx * 2).coerceAtMost(frameBmp.width - srcX)
                        val srcH = (cropHalfPx * 2).coerceAtMost(frameBmp.height - srcY)

                        val circlePath = Path().apply {
                            addOval(
                                Rect(
                                    loupeCenter.x - loupeRadius,
                                    loupeCenter.y - loupeRadius,
                                    loupeCenter.x + loupeRadius,
                                    loupeCenter.y + loupeRadius
                                )
                            )
                        }
                        clipPath(circlePath) {
                            drawImage(
                                image = imgBmp,
                                srcOffset = IntOffset(srcX, srcY),
                                srcSize = IntSize(srcW.coerceAtLeast(1), srcH.coerceAtLeast(1)),
                                dstOffset = IntOffset(
                                    (loupeCenter.x - loupeRadius).roundToInt(),
                                    (loupeCenter.y - loupeRadius).roundToInt()
                                ),
                                dstSize = IntSize((loupeRadius * 2).roundToInt(), (loupeRadius * 2).roundToInt())
                            )
                            drawLine(
                                color = activeLoupeColor,
                                start = Offset(loupeCenter.x - 28f, loupeCenter.y),
                                end = Offset(loupeCenter.x + 28f, loupeCenter.y),
                                strokeWidth = 3f
                            )
                            drawLine(
                                color = activeLoupeColor,
                                start = Offset(loupeCenter.x, loupeCenter.y - 28f),
                                end = Offset(loupeCenter.x, loupeCenter.y + 28f),
                                strokeWidth = 3f
                            )
                        }
                        drawCircle(
                            color = Color.White,
                            radius = loupeRadius,
                            center = loupeCenter,
                            style = Stroke(width = 5f)
                        )
                    }
                }
            } else if (!isPlaying) {
                CircularProgressIndicator(
                    color = TennisYellow,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Top HUD Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text(
                        text = String.format("%.2f FPS", meta.fps),
                        color = TennisYellow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier.clickable {
                            val entries = SlowMoMode.entries
                            val nextIdx = (entries.indexOf(slowMoMode) + 1) % entries.size
                            slowMoMode = entries[nextIdx]
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = meta.resolveSlowMoLabel(slowMoMode),
                            color = BallRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.clickable {
                            zoomScale = if (zoomScale < 1.8f) 2.2f else 1f
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (zoomScale > 1.2f) Icons.Default.ZoomOut else Icons.Default.ZoomIn,
                                contentDescription = "확대",
                                tint = TextPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (zoomScale > 1.2f) "1x" else "2.2x",
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "실행 취소",
                        color = if (undoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(enabled = undoStack.isNotEmpty()) { performUndo() }
                    )
                    Text(
                        text = "다시 실행",
                        color = if (redoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(enabled = redoStack.isNotEmpty()) { performRedo() }
                    )
                    Text(
                        text = "닫기",
                        color = BallRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onClose() }
                    )
                }
            }
        }

        // Bottom Wizard Card
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = SurfaceCard.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (step) {
                    AnalysisStep.TRIM -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatMs(trimStartMs), color = TextSecondary, fontSize = 12.sp)
                            Text(
                                text = "현재 ${formatMs(currentTimeMs)}",
                                color = TennisYellow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(formatMs(trimEndMs), color = TextSecondary, fontSize = 12.sp)
                        }
                        LinearProgressIndicator(
                            progress = {
                                ((currentTimeMs - trimStartMs).toFloat() /
                                    (trimEndMs - trimStartMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = TennisYellow,
                            trackColor = SurfaceElevated
                        )
                        RangeSlider(
                            value = trimStartMs.toFloat()..trimEndMs.toFloat(),
                            onValueChange = { range ->
                                isPlaying = false
                                val s = range.start.toLong()
                                val e = range.endInclusive.toLong().coerceAtLeast(s + frameMs * 3)
                                trimStartMs = s
                                trimEndMs = e
                                currentTimeMs = currentTimeMs.coerceIn(s, e)
                            },
                            valueRange = 0f..meta.durationMs.toFloat().coerceAtLeast(100f),
                            colors = SliderDefaults.colors(
                                thumbColor = TennisYellow,
                                activeTrackColor = TennisYellow
                            )
                        )
                        FrameTransportRow(
                            frameMs = frameMs,
                            fiveFrameMs = fiveFrameMs,
                            isPlaying = isPlaying,
                            onStep = { delta ->
                                isPlaying = false
                                currentTimeMs = (currentTimeMs + delta).coerceIn(trimStartMs, trimEndMs)
                            },
                            onTogglePlay = { isPlaying = !isPlaying }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("1/4단계: 구간 자르기", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            "핸들을 움직여 스윙 전체 구간을 분리하세요",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                        )
                        Button(
                            onClick = {
                                isPlaying = false
                                pushUndo()
                                step = AnalysisStep.CALIBRATE_FRAME
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                        ) {
                            Text("범위 확인", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    AnalysisStep.CALIBRATE_FRAME -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatMs(currentTimeMs), color = CalibrationGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("길이 보정 프레임 찾기", color = TextSecondary, fontSize = 12.sp)
                            Text(formatMs(trimEndMs), color = TextSecondary, fontSize = 12.sp)
                        }
                        Slider(
                            value = currentTimeMs.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                currentTimeMs = it.toLong()
                            },
                            valueRange = trimStartMs.toFloat()..trimEndMs.toFloat().coerceAtLeast(trimStartMs + 100f),
                            colors = SliderDefaults.colors(
                                thumbColor = CalibrationGreen,
                                activeTrackColor = CalibrationGreen
                            )
                        )
                        FrameTransportRow(
                            frameMs = frameMs,
                            fiveFrameMs = fiveFrameMs,
                            isPlaying = isPlaying,
                            onStep = { delta ->
                                isPlaying = false
                                currentTimeMs = (currentTimeMs + delta).coerceIn(trimStartMs, trimEndMs)
                            },
                            onTogglePlay = { isPlaying = !isPlaying }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("2/4단계: 길이 보정 (프레임 선택)", color = CalibrationGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "라켓이 정면으로 가장 잘 보이는 프레임을 선택하세요",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        Button(
                            onClick = {
                                isPlaying = false
                                pushUndo()
                                step = AnalysisStep.CALIBRATE_TOP
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CalibrationGreen)
                        ) {
                            Text("이 프레임에서 길이 보정", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    AnalysisStep.CALIBRATE_TOP -> {
                        Text("2/4단계: 보정 (라켓 길이)", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            "라켓 윗부분을 터치하거나 AI 라켓 가이드를 실행하세요",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        OutlinedButton(
                            onClick = { runAiRacketGuide() },
                            enabled = !isDetectingAi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CalibrationGreen)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CalibrationGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDetectingAi) "MediaPipe AI 분석 중..." else "AI 라켓 가이드 자동 잡기 (Pose)",
                                color = CalibrationGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            "누른 채로 움직이면 2.8배 돋보기 확대창이 나타납니다",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    AnalysisStep.CALIBRATE_BOTTOM -> {
                        Text("2/4단계: 보정 (라켓 하단)", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            "라켓의 아랫부분(그립 끝)을 터치하세요",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                        )
                        Text(
                            "기준 길이: ${SpeedCalculator.formatLength(settings.activeReferenceCm, settings.speedUnit)}",
                            color = CalibrationGreen,
                            fontSize = 12.sp
                        )
                    }

                    AnalysisStep.CALIBRATE_CONFIRM -> {
                        Text("2/4단계: 라켓 보정 미세 조정", color = CalibrationGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "녹색 양 끝점을 드래그해 맞춘 뒤 확정하세요",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        Button(
                            onClick = {
                                pushUndo()
                                poseGuide = null
                                step = AnalysisStep.FIND_IMPACT_FRAME
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                        ) {
                            Text("길이 보정 완료 → 속도 추적으로", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    AnalysisStep.FIND_IMPACT_FRAME -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatMs(currentTimeMs), color = TennisYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("임팩트 프레임 찾기", color = TextSecondary, fontSize = 12.sp)
                            Text(formatMs(trimEndMs), color = TextSecondary, fontSize = 12.sp)
                        }
                        Slider(
                            value = currentTimeMs.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                currentTimeMs = it.toLong()
                            },
                            valueRange = trimStartMs.toFloat()..trimEndMs.toFloat().coerceAtLeast(trimStartMs + 100f),
                            colors = SliderDefaults.colors(
                                thumbColor = TennisYellow,
                                activeTrackColor = TennisYellow
                            )
                        )
                        FrameTransportRow(
                            frameMs = frameMs,
                            fiveFrameMs = fiveFrameMs,
                            isPlaying = isPlaying,
                            onStep = { delta ->
                                isPlaying = false
                                currentTimeMs = (currentTimeMs + delta).coerceIn(trimStartMs, trimEndMs)
                            },
                            onTogglePlay = { isPlaying = !isPlaying }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("3/4단계: 속도 추적 (임팩트 프레임)", color = TennisYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "공이 라켓에 맞는 임팩트 프레임으로 이동하세요",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        Button(
                            onClick = {
                                isPlaying = false
                                pushUndo()
                                step = AnalysisStep.PICK_BALL_START
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                        ) {
                            Text("임팩트 프레임 확정", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    AnalysisStep.PICK_BALL_START -> {
                        Text("3/4단계: 속도 추적 (임팩트 공 선택)", color = TennisYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "공을 터치하거나 AI 자동 찾기를 누르세요",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                val bmp = currentFrame ?: return@OutlinedButton
                                scope.launch {
                                    isDetectingAi = true
                                    val found = TennisBallDetector.detectBall(bmp)
                                    isDetectingAi = false
                                    if (found != null) {
                                        pendingBallPoint = found
                                        Toast.makeText(context, "AI가 공 위치를 찾았습니다. 드래그로 미세 조정 가능!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "공을 찾지 못했습니다. 화면에서 직접 터치해 주세요.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isDetectingAi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TennisYellow)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TennisYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDetectingAi) "AI 공 분석 중..." else "AI 공 자동 찾기",
                                color = TennisYellow,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val pt = pendingBallPoint ?: return@Button
                                pushUndo()
                                previousBallFrame = currentFrame
                                trackedPoints = listOf(TrackedBallPoint(currentTimeMs * 1000L, pt, false))
                                pendingBallPoint = null
                                step = AnalysisStep.ADVANCE_FRAME
                            },
                            enabled = pendingBallPoint != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                        ) {
                            Text("추적 지점 확인", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    AnalysisStep.ADVANCE_FRAME -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatMs(currentTimeMs), color = TennisYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("누적 포인트: ${trackedPoints.size}개", color = TextSecondary, fontSize = 12.sp)
                            Text(formatMs(trimEndMs), color = TextSecondary, fontSize = 12.sp)
                        }
                        Slider(
                            value = currentTimeMs.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                currentTimeMs = it.toLong()
                            },
                            valueRange = trimStartMs.toFloat()..trimEndMs.toFloat().coerceAtLeast(trimStartMs + 100f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = TennisYellow
                            )
                        )
                        FrameTransportRow(
                            frameMs = frameMs,
                            fiveFrameMs = fiveFrameMs,
                            isPlaying = isPlaying,
                            onStep = { delta ->
                                isPlaying = false
                                currentTimeMs = (currentTimeMs + delta).coerceIn(trimStartMs, trimEndMs)
                            },
                            onTogglePlay = { isPlaying = !isPlaying }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("4/4단계: 속도 추적 (프레임 이동)", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            "1~3프레임 앞으로 이동하세요",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        Button(
                            onClick = {
                                isPlaying = false
                                val lastTimeUs = trackedPoints.lastOrNull()?.timeUs ?: 0L
                                if (currentTimeMs * 1000L <= lastTimeUs) {
                                    Toast.makeText(context, "이전 포인트보다 최소 1프레임 앞으로 이동해 주세요.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                pushUndo()
                                step = AnalysisStep.PICK_BALL_NEXT
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                        ) {
                            Text("다음 프레임 잠금", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    AnalysisStep.PICK_BALL_NEXT -> {
                        Text("4/4단계: 속도 확인 (${trackedPoints.size + (if (pendingBallPoint != null) 1 else 0)}포인트)", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            "이동한 공 위치를 터치하거나 AI 자동 추적을 누르세요",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                val bmp = currentFrame ?: return@OutlinedButton
                                val lastPt = trackedPoints.lastOrNull()?.point
                                scope.launch {
                                    isDetectingAi = true
                                    val found = TennisBallDetector.detectBall(
                                        currentFrame = bmp,
                                        previousFrame = previousBallFrame,
                                        hintPoint = lastPt
                                    )
                                    isDetectingAi = false
                                    if (found != null) {
                                        pendingBallPoint = found
                                        Toast.makeText(context, "AI 자동 추적 완료! 필요 시 드래그해 미세 조정하세요.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "자동 추적 실패. 공 위치를 직접 터치해 주세요.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isDetectingAi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TennisYellow)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TennisYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDetectingAi) "AI 추적 중..." else "AI 다음 공 위치 자동 추적",
                                color = TennisYellow,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (trackedPoints.size < 4) {
                                OutlinedButton(
                                    onClick = {
                                        val pt = pendingBallPoint ?: return@OutlinedButton
                                        pushUndo()
                                        previousBallFrame = currentFrame
                                        trackedPoints = trackedPoints + TrackedBallPoint(currentTimeMs * 1000L, pt, false)
                                        pendingBallPoint = null
                                        step = AnalysisStep.ADVANCE_FRAME
                                    },
                                    enabled = pendingBallPoint != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, BorderSubtle)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("포인트 추가", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Button(
                                onClick = { finalizeAndSave() },
                                enabled = pendingBallPoint != null || trackedPoints.size >= 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                            ) {
                                Text("완료", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }

                    AnalysisStep.RESULT -> {
                        val res = finalResult
                        Text("분석 완료 • ${trackedPoints.size}포인트 평균", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            text = if (res != null) {
                                "속도: ${SpeedCalculator.formatSpeed(res.speedKmh, settings.speedUnit)}"
                            } else {
                                "측정 불가"
                            },
                            color = TennisYellow,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        if (res != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ResultPill("구질", if (res.spinType != SpinType.UNKNOWN) res.spinType.label else settings.shotType.label)
                                ResultPill("추정 RPM", if (res.estimatedRpm > 0) "${res.estimatedRpm}" else "3점+ 필요")
                                ResultPill("발사각", String.format("%.1f°", res.launchAngleDeg))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ResultPill("추정 타점", String.format("%.0f cm", res.estimatedContactHeightCm))
                                ResultPill("무릎 각도", res.kneeAngleDeg?.let { String.format("%.0f°", it) } ?: "-")
                                ResultPill("팔꿈치", res.elbowAngleDeg?.let { String.format("%.0f°", it) } ?: "-")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenCompare,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                            ) {
                                Text("프로 선수 비교", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val bmp = currentFrame ?: return@OutlinedButton
                                    val r = finalResult ?: return@OutlinedButton
                                    val top = calTop ?: return@OutlinedButton
                                    val bot = calBottom ?: return@OutlinedButton
                                    val card = ResultExporter.renderAnnotatedCard(
                                        baseFrame = bmp,
                                        calTop = top,
                                        calBottom = bot,
                                        referenceLengthCm = settings.activeReferenceCm,
                                        points = trackedPoints,
                                        result = r,
                                        unit = settings.speedUnit,
                                        playerName = activePlayer.name,
                                        fpsText = String.format("%.1f FPS • %s", meta.fps, meta.resolveSlowMoLabel(slowMoMode))
                                    )
                                    ResultExporter.shareAnnotatedCard(context, card)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, TennisYellow)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = TennisYellow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("결과 카드 공유", color = TennisYellow, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onClose,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated)
                        ) {
                            Text("새로운 분석", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameTransportRow(
    frameMs: Long,
    fiveFrameMs: Long,
    isPlaying: Boolean,
    onStep: (Long) -> Unit,
    onTogglePlay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepIconBtn(Icons.Default.FastRewind, "-${fiveFrameMs}ms") { onStep(-fiveFrameMs) }
        StepIconBtn(Icons.Default.SkipPrevious, "-${frameMs}ms") { onStep(-frameMs) }
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(Color.White)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "재생",
                tint = Color.Black,
                modifier = Modifier.size(28.dp)
            )
        }
        StepIconBtn(Icons.Default.SkipNext, "+${frameMs}ms") { onStep(frameMs) }
        StepIconBtn(Icons.Default.FastForward, "+${fiveFrameMs}ms") { onStep(fiveFrameMs) }
    }
}

@Composable
private fun StepIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(label, color = TextSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun ResultPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceElevated
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = TextSecondary, fontSize = 10.sp)
            Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val rem = ms % 1000
    return String.format("%02d:%02d:%03d", min, sec, rem)
}
