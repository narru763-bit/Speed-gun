package com.tennisspeed.pro.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tennisspeed.pro.data.Gender
import com.tennisspeed.pro.data.JuniorAverageRow
import com.tennisspeed.pro.data.PlayerProfile
import com.tennisspeed.pro.data.ProPlayerBenchmark
import com.tennisspeed.pro.data.ServeAnalysisRecord
import com.tennisspeed.pro.data.ShotType
import com.tennisspeed.pro.data.SpeedUnit
import com.tennisspeed.pro.engine.SpeedCalculator
import com.tennisspeed.pro.ui.theme.BgBlack
import com.tennisspeed.pro.ui.theme.BorderSubtle
import com.tennisspeed.pro.ui.theme.CalibrationGreen
import com.tennisspeed.pro.ui.theme.ProFemalePink
import com.tennisspeed.pro.ui.theme.ProMaleBlue
import com.tennisspeed.pro.ui.theme.SurfaceCard
import com.tennisspeed.pro.ui.theme.SurfaceElevated
import com.tennisspeed.pro.ui.theme.TennisYellow
import com.tennisspeed.pro.ui.theme.TextPrimary
import com.tennisspeed.pro.ui.theme.TextSecondary

@Composable
fun CompareScreen(
    activePlayer: PlayerProfile,
    records: List<ServeAnalysisRecord>,
    unit: SpeedUnit,
    onUpdatePlayer: (PlayerProfile) -> Unit,
    onBack: () -> Unit
) {
    var selectedShotType by remember { mutableStateOf(ShotType.SERVE) }
    val playerRecords = remember(records, activePlayer, selectedShotType) {
        records.filter { it.playerId == activePlayer.id && it.shotType == selectedShotType }
    }
    val bestSpeedKmh = playerRecords.maxOfOrNull { it.speedKmh } ?: 0.0
    var showHeightDialog by remember { mutableStateOf(false) }

    val benchmarks = when (selectedShotType) {
        ShotType.SERVE -> ProPlayerBenchmark.serveList
        ShotType.FOREHAND -> ProPlayerBenchmark.forehandList
        ShotType.BACKHAND -> ProPlayerBenchmark.backhandList
    }
    val juniorAverages = when (selectedShotType) {
        ShotType.SERVE -> JuniorAverageRow.serveAverages
        ShotType.FOREHAND -> JuniorAverageRow.forehandAverages
        ShotType.BACKHAND -> JuniorAverageRow.backhandAverages
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = TennisYellow)
            }
            Text(
                text = "프로 · 주니어 선수 비교",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Serve vs Forehand Comparison Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShotType.entries.forEach { st ->
                val sel = selectedShotType == st
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedShotType = st },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) TennisYellow else SurfaceCard,
                    border = BorderStroke(1.dp, if (sel) TennisYellow else BorderSubtle)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (st) {
                                ShotType.SERVE -> "🎾 서브"
                                ShotType.FOREHAND -> "🔥 포핸드"
                                ShotType.BACKHAND -> "⚡ 백핸드"
                            },
                            color = if (sel) Color.Black else TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "내 ${selectedShotType.label} 속도는 어느 수준일까요?",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (bestSpeedKmh > 0) {
                "${activePlayer.name} 최고 ${selectedShotType.label}: ${SpeedCalculator.formatSpeed(bestSpeedKmh, unit)}"
            } else {
                "${activePlayer.name} ${selectedShotType.label} 기록이 아직 없습니다"
            },
            color = TextSecondary,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )

        // Scatter Chart Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = when (selectedShotType) {
                        ShotType.SERVE -> "서브 속도 (${unit.speedSuffix}) • 점선: U12~U18 평균 / 점: 프로·주니어 실측"
                        ShotType.FOREHAND -> "포핸드 평균 속도 (${unit.speedSuffix}) • 점선: 주니어 평균 / 점: 프로·10대 실측"
                        ShotType.BACKHAND -> "백핸드 평균 속도 (${unit.speedSuffix}) • 점선: 주니어 평균 / 점: ATP/WTA 실측"
                    },
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                ProComparisonChart(
                    shotType = selectedShotType,
                    player = activePlayer,
                    playerSpeedsKmh = playerRecords.map { it.speedKmh },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                )

                Text(
                    text = "키 (cm)",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendDot(CalibrationGreen, "프로 주니어 실측")
            LegendDot(ProMaleBlue, "남성 프로")
            LegendDot(ProFemalePink, "여성 프로")
            LegendDot(TennisYellow, "내 기록")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text("── 초록 점선: U12~U18 평균", color = CalibrationGreen, fontSize = 11.sp)
            Text("┄┄ 점선: 동호인 평균", color = TextSecondary, fontSize = 11.sp)
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Table 1: Named Pro Junior & Adult Real Measurements
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🏅 유명 프로 주니어 · 성인 실측 기록표",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text("선수", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1.45f))
                    Text("키", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
                    Text("속도", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.85f))
                    Text("비고", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.25f))
                }
                HorizontalDivider(color = BorderSubtle)
                benchmarks.forEach { b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${b.flag} ${b.name}",
                            color = if (b.isJunior) CalibrationGreen else TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (b.isJunior) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1.45f)
                        )
                        Text(
                            text = "${b.heightCm.toInt()}cm",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.65f)
                        )
                        Text(
                            text = SpeedCalculator.formatSpeed(b.speedKmh, unit),
                            color = TennisYellow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.85f)
                        )
                        Text(
                            text = b.note,
                            color = TextSecondary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.25f)
                        )
                    }
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.4f))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Table 2: U12~U18 Junior Average Reference Table
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "📈 연령별 주니어 평균 기준표 (U12~U18)",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text("연령대", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(0.9f))
                    Text("평균 키", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    Text("남자 평균", color = ProMaleBlue, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                    Text("여자 평균", color = ProFemalePink, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                }
                HorizontalDivider(color = BorderSubtle)
                juniorAverages.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(row.ageGroup, color = CalibrationGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                        Text("${row.avgHeightCm.toInt()}cm", color = TextSecondary, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                        Text(SpeedCalculator.formatSpeed(row.maleSpeedKmh, unit), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                        Text(SpeedCalculator.formatSpeed(row.femaleSpeedKmh, unit), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                    }
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.4f))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("성별", color = TextSecondary, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gender.entries.forEach { g ->
                            val sel = activePlayer.gender == g
                            Surface(
                                modifier = Modifier.clickable {
                                    onUpdatePlayer(activePlayer.copy(gender = g))
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) TennisYellow else SurfaceElevated
                            ) {
                                Text(
                                    text = g.label,
                                    color = if (sel) Color.Black else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showHeightDialog = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("내 키", color = TextSecondary, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = String.format("%.1f cm", activePlayer.heightCm),
                            color = TennisYellow,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "수정",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showHeightDialog) {
        var text by remember { mutableStateOf(String.format("%.1f", activePlayer.heightCm)) }
        AlertDialog(
            onDismissRequest = { showHeightDialog = false },
            containerColor = SurfaceCard,
            title = { Text("키 입력 (cm)", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("키 (cm)") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    text.toDoubleOrNull()?.let { cm ->
                        onUpdatePlayer(activePlayer.copy(heightCm = cm.coerceIn(90.0, 230.0)))
                    }
                    showHeightDialog = false
                }) {
                    Text("저장", color = TennisYellow)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHeightDialog = false }) {
                    Text("취소", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = TextPrimary, fontSize = 11.sp)
    }
}

@Composable
private fun ProComparisonChart(
    shotType: ShotType,
    player: PlayerProfile,
    playerSpeedsKmh: List<Double>,
    modifier: Modifier = Modifier
) {
    val isServe = shotType == ShotType.SERVE
    val minH = 135f
    val maxH = if (isServe) 220f else 205f
    val minS = if (isServe) 0f else 50f
    val maxS = if (isServe) 280f else 155f

    Canvas(modifier = modifier) {
        val leftPad = 68f
        val rightPad = 20f
        val topPad = 24f
        val bottomPad = 42f

        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - topPad - bottomPad

        fun xForHeight(cm: Float): Float {
            val t = ((cm - minH) / (maxH - minH)).coerceIn(0f, 1f)
            return leftPad + t * chartW
        }

        fun yForSpeed(kmh: Float): Float {
            val t = ((kmh - minS) / (maxS - minS)).coerceIn(0f, 1f)
            return topPad + chartH * (1f - t)
        }

        val axisPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#8A8F9B")
            textSize = 23f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#D1D5DB")
            textSize = 20f
            isAntiAlias = true
        }
        val juniorLabelPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#A7F3D0")
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val yTicks = if (isServe) listOf(0, 47, 93, 140, 187, 233, 280) else listOf(50, 70, 90, 110, 130, 150)
        yTicks.forEach { spd ->
            val y = yForSpeed(spd.toFloat())
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.5f
            )
            drawContext.canvas.nativeCanvas.drawText(spd.toString(), 8f, y + 8f, axisPaint)
        }

        val xTicks = if (isServe) listOf(135, 152, 169, 186, 203, 220) else listOf(135, 150, 165, 180, 195, 205)
        xTicks.forEach { h ->
            val x = xForHeight(h.toFloat())
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(x, topPad),
                end = Offset(x, topPad + chartH),
                strokeWidth = 1.5f
            )
            drawContext.canvas.nativeCanvas.drawText(
                h.toString(),
                x - 18f,
                topPad + chartH + 30f,
                axisPaint
            )
        }

        fun drawCurve(points: List<Pair<Float, Float>>, color: Color, dashed: Boolean, width: Float = 4f) {
            val path = Path()
            points.forEachIndexed { idx, (h, s) ->
                val px = xForHeight(h)
                val py = yForSpeed(s)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = width,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
                )
            )
        }

        // U12~U18 Junior Average Solid Curves (실선!)
        val jrRows = when (shotType) {
            ShotType.SERVE -> JuniorAverageRow.serveAverages
            ShotType.FOREHAND -> JuniorAverageRow.forehandAverages
            ShotType.BACKHAND -> JuniorAverageRow.backhandAverages
        }
        drawCurve(jrRows.map { it.avgHeightCm.toFloat() to it.maleSpeedKmh.toFloat() }, CalibrationGreen.copy(alpha = 0.9f), true, 4.0f)
        drawCurve(jrRows.map { it.avgHeightCm.toFloat() to it.femaleSpeedKmh.toFloat() }, CalibrationGreen.copy(alpha = 0.55f), true, 3.0f)

        // Pro & Amateur reference curves
        if (isServe) {
            drawCurve(listOf(145f to 75f, 165f to 112f, 185f to 135f, 215f to 142f), ProMaleBlue.copy(alpha = 0.35f), true, 3f)
            drawCurve(listOf(145f to 68f, 162f to 90f, 180f to 102f, 215f to 106f), ProFemalePink.copy(alpha = 0.35f), true, 3f)
        } else {
            drawCurve(listOf(145f to 58f, 165f to 74f, 185f to 88f, 200f to 92f), ProMaleBlue.copy(alpha = 0.35f), true, 3f)
            drawCurve(listOf(145f to 54f, 165f to 68f, 185f to 80f, 200f to 83f), ProFemalePink.copy(alpha = 0.35f), true, 3f)
        }

        // Named Pro Junior & Adult Real Measurements (점!)
        val benchmarks = when (shotType) {
            ShotType.SERVE -> ProPlayerBenchmark.serveList
            ShotType.FOREHAND -> ProPlayerBenchmark.forehandList
            ShotType.BACKHAND -> ProPlayerBenchmark.backhandList
        }
        benchmarks.forEach { pro ->
            val px = xForHeight(pro.heightCm.toFloat())
            val py = yForSpeed(pro.speedKmh.toFloat())
            if (pro.isJunior) {
                drawCircle(color = Color.White, radius = 9.5f, center = Offset(px, py))
                drawCircle(color = CalibrationGreen, radius = 7f, center = Offset(px, py))
            } else {
                val dotColor = if (pro.gender == Gender.MALE) ProMaleBlue else ProFemalePink
                drawCircle(color = dotColor, radius = 6.5f, center = Offset(px, py))
            }

            if (pro.showLabel) {
                drawContext.canvas.nativeCanvas.drawText(
                    "${pro.flag} ${pro.name}",
                    (px - 38f).coerceIn(leftPad, size.width - 155f),
                    (py - 13f).coerceAtLeast(topPad + 16f),
                    if (pro.isJunior) juniorLabelPaint else labelPaint
                )
            }
        }

        val userFill = when (player.gender) {
            Gender.MALE -> ProMaleBlue
            Gender.FEMALE -> ProFemalePink
            Gender.UNSPECIFIED -> CalibrationGreen
        }
        playerSpeedsKmh.take(15).forEach { spd ->
            val px = xForHeight(player.heightCm.toFloat())
            val py = yForSpeed(spd.toFloat())
            drawCircle(color = TennisYellow, radius = 12f, center = Offset(px, py))
            drawCircle(color = userFill, radius = 7.5f, center = Offset(px, py))
        }
    }
}
