package com.tennisspeed.pro.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tennisspeed.pro.data.PlayerProfile
import com.tennisspeed.pro.data.ServeAnalysisRecord
import com.tennisspeed.pro.data.SpeedUnit
import com.tennisspeed.pro.engine.SpeedCalculator
import com.tennisspeed.pro.ui.theme.BallRed
import com.tennisspeed.pro.ui.theme.BgBlack
import com.tennisspeed.pro.ui.theme.BorderSubtle
import com.tennisspeed.pro.ui.theme.CalibrationGreen
import com.tennisspeed.pro.ui.theme.SurfaceCard
import com.tennisspeed.pro.ui.theme.SurfaceElevated
import com.tennisspeed.pro.ui.theme.TennisYellow
import com.tennisspeed.pro.ui.theme.TextPrimary
import com.tennisspeed.pro.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    players: List<PlayerProfile>,
    records: List<ServeAnalysisRecord>,
    unit: SpeedUnit,
    onDeleteRecord: (String) -> Unit,
    onReassignPlayer: (String, PlayerProfile) -> Unit,
    onBack: () -> Unit
) {
    var selectedPlayerId by remember { mutableStateOf<String?>(null) }
    var previewRecord by remember { mutableStateOf<ServeAnalysisRecord?>(null) }

    val filtered = remember(records, selectedPlayerId) {
        if (selectedPlayerId == null) records else records.filter { it.playerId == selectedPlayerId }
    }

    val bestSpeed = filtered.maxOfOrNull { it.speedKmh } ?: 0.0
    val avgSpeed = if (filtered.isNotEmpty()) filtered.map { it.speedKmh }.average() else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = TextPrimary)
            }
            Icon(
                Icons.Default.SportsTennis,
                contentDescription = null,
                tint = TennisYellow,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("이전 기록", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("전체 (${records.size})", selectedPlayerId == null) {
                selectedPlayerId = null
            }
            players.forEach { p ->
                val count = records.count { it.playerId == p.id }
                FilterChip("${p.name} ($count)", selectedPlayerId == p.id) {
                    selectedPlayerId = p.id
                }
            }
        }

        if (filtered.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetric("최고 속도", SpeedCalculator.formatSpeed(bestSpeed, unit), TennisYellow)
                        StatMetric("평균 속도", SpeedCalculator.formatSpeed(avgSpeed, unit), CalibrationGreen)
                        StatMetric("측정 횟수", "${filtered.size}회", TextPrimary)
                    }
                    if (filtered.size >= 2) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val chronological = filtered.reversed().takeLast(12).map { it.speedKmh.toFloat() }
                        SparklineChart(
                            values = chronological,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("저장된 이전 기록이 없습니다.", color = TextSecondary, fontSize = 15.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    HistoryPreviewCard(
                        record = item,
                        players = players,
                        unit = unit,
                        onPreview = { previewRecord = item },
                        onDelete = { onDeleteRecord(item.id) },
                        onReassign = { p -> onReassignPlayer(item.id, p) }
                    )
                }
            }
        }
    }

    // Looping Video Preview Modal
    previewRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { previewRecord = null },
            containerColor = SurfaceCard,
            title = {
                Text(
                    text = "${rec.shotType.label} • ${SpeedCalculator.formatSpeed(rec.speedKmh, unit)}",
                    color = TennisYellow,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (rec.videoUri.isNotBlank()) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black),
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    runCatching {
                                        setVideoURI(Uri.parse(rec.videoUri))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            mp.setVolume(0f, 0f)
                                            start()
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        val bmp = remember(rec.thumbnailPath) {
                            val f = File(rec.thumbnailPath)
                            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = String.format(
                            "%s • 발사각 %.1f° • 타점 %.0fcm",
                            rec.playerName,
                            rec.launchAngleDeg,
                            rec.contactHeightCm
                        ),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { previewRecord = null }) {
                    Text("닫기", color = TennisYellow)
                }
            }
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) TennisYellow else SurfaceElevated
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else TextPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun StatMetric(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, color = TextSecondary, fontSize = 11.sp)
        Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SparklineChart(values: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minV = (values.minOrNull() ?: 0f) - 5f
        val maxV = (values.maxOrNull() ?: 100f) + 5f
        val range = (maxV - minV).coerceAtLeast(10f)
        val stepX = size.width / (values.size - 1)

        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height * (1f - (v - minV) / range)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color = TennisYellow, radius = 4f, center = Offset(x, y))
        }
        drawPath(path, color = TennisYellow.copy(alpha = 0.7f), style = Stroke(width = 3f))
    }
}

@Composable
private fun HistoryPreviewCard(
    record: ServeAnalysisRecord,
    players: List<PlayerProfile>,
    unit: SpeedUnit,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
    onReassign: (PlayerProfile) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbBitmap = remember(record.thumbnailPath) {
        val f = File(record.thumbnailPath)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
    }
    val dateStr = remember(record.createdAtMillis) {
        SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(record.createdAtMillis))
    }

    Surface(
        modifier = Modifier.clickable(onClick = onPreview),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Default.SportsTennis,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                // Play preview overlay badge
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "미리보기 재생",
                        tint = TennisYellow,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "${record.shotType.label} • ${record.playerName}",
                        color = Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = SpeedCalculator.formatSpeed(record.speedKmh, unit),
                        color = TennisYellow,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreHoriz,
                                contentDescription = "옵션",
                                tint = TextSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            players.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("선수 변경: ${p.name}") },
                                    onClick = {
                                        onReassign(p)
                                        menuExpanded = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("삭제", color = BallRed) },
                                onClick = {
                                    onDelete()
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
                Text(
                    text = String.format("발사각 %.1f° • 타점 %.0fcm", record.launchAngleDeg, record.contactHeightCm),
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    text = "$dateStr • 탭하여 미리보기",
                    color = TextSecondary.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
