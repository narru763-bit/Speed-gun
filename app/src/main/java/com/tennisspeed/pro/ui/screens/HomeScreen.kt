package com.tennisspeed.pro.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tennisspeed.pro.data.AppSettings
import com.tennisspeed.pro.data.Gender
import com.tennisspeed.pro.data.PlayerProfile
import com.tennisspeed.pro.data.RacketPreset
import com.tennisspeed.pro.data.ShotType
import com.tennisspeed.pro.data.SlowMoMode
import com.tennisspeed.pro.data.SpeedUnit
import com.tennisspeed.pro.engine.SpeedCalculator
import com.tennisspeed.pro.ui.theme.BallRed
import com.tennisspeed.pro.ui.theme.BgBlack
import com.tennisspeed.pro.ui.theme.BorderSubtle
import com.tennisspeed.pro.ui.theme.RecordBg
import com.tennisspeed.pro.ui.theme.SurfaceCard
import com.tennisspeed.pro.ui.theme.SurfaceElevated
import com.tennisspeed.pro.ui.theme.TennisYellow
import com.tennisspeed.pro.ui.theme.TextPrimary
import com.tennisspeed.pro.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    settings: AppSettings,
    players: List<PlayerProfile>,
    activePlayer: PlayerProfile,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onAddPlayer: (String, Gender, Double) -> Unit,
    onOpenRecord: () -> Unit,
    onPickVideo: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenProjects: () -> Unit
) {
    val context = LocalContext.current
    var showInfoDialog by remember { mutableStateOf(false) }
    var showRacketDialog by remember { mutableStateOf(false) }
    var showSlowMoDialog by remember { mutableStateOf(false) }
    var showPlayerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                TopNavButton(Icons.Default.Info, "정보", TextPrimary) {
                    showInfoDialog = true
                }
                TopNavButton(Icons.Default.Share, "공유", TextPrimary) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "테니스 스피드 Pro 앱으로 슬로우모션 서브 속도를 측정해 보세요!"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "앱 공유"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                TopNavButton(Icons.Default.EmojiEvents, "프로 비교", TennisYellow, onOpenCompare)
                TopNavButton(Icons.Default.Storage, "이전 기록", TextPrimary, onOpenProjects)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(TennisYellow.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SportsTennis,
                    contentDescription = null,
                    tint = TennisYellow,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "테니스 스피드 Pro",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "정확한 공 속도·구질·자세 분석을 위한 촬영 지침",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            // Shot Mode Switcher (서브 / 포핸드)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShotType.entries.forEach { st ->
                    val selected = settings.shotType == st
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                onUpdateSettings { cur -> cur.copy(shotType = st) }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) TennisYellow else SurfaceCard,
                        border = BorderStroke(1.dp, if (selected) TennisYellow else BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (st) {
                                    ShotType.SERVE -> "🎾 서브"
                                    ShotType.FOREHAND -> "🔥 포핸드"
                                    ShotType.BACKHAND -> "⚡ 백핸드"
                                },
                                color = if (selected) Color.Black else TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            GuideItem("1", "수직각 측면 촬영 (2~4m)", "공이 날아가는 궤적과 수직인 측면 2~4m 거리에서 촬영하세요.")
            Spacer(modifier = Modifier.height(12.dp))
            GuideItem("2", "높은 프레임률 (120/240fps)", "임팩트 직후 최고 초속도를 측정하려면 슬로우모션(120/240fps)으로 촬영하고 배율을 맞춰주세요.")
            Spacer(modifier = Modifier.height(12.dp))
            GuideItem("3", "선명한 라켓 & 공 시야", "스윙하는 동안 라켓 전체와 공이 화면에 또렷하게 보이도록 촬영하세요.")

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = BorderSubtle)

            SettingRow(
                label = "측정 선수",
                value = "${activePlayer.name} (${activePlayer.heightCm.toInt()} cm)",
                subValue = activePlayer.gender.label,
                onClick = { showPlayerDialog = true }
            )
            SettingRow(
                label = "기준 라켓 길이",
                value = RacketPreset.byId(settings.racketPresetId).name.substringBefore(" ("),
                subValue = SpeedCalculator.formatLength(settings.activeReferenceCm, settings.speedUnit),
                onClick = { showRacketDialog = true }
            )
            SettingRow(
                label = "슬로우모션 배율",
                value = settings.slowMoMode.label,
                subValue = null,
                onClick = { showSlowMoDialog = true }
            )
            SettingRow(
                label = "표시 단위",
                value = settings.speedUnit.label,
                subValue = null,
                onClick = {
                    val next = if (settings.speedUnit == SpeedUnit.KMH_CM) {
                        SpeedUnit.MPH_IN
                    } else {
                        SpeedUnit.KMH_CM
                    }
                    onUpdateSettings { it.copy(speedUnit = next) }
                }
            )

            Text(
                text = "버전 1.0.0  •  AI 공 자동 추적 지원",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }

        // Bottom Action Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "분석 준비 완료", color = TextSecondary, fontSize = 12.sp)
                Text(
                    text = "영상을 선택하거나 바로 촬영하세요",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
                )

                Button(
                    onClick = onOpenRecord,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RecordBg)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(BallRed)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "직접 촬영",
                        color = BallRed,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onPickVideo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TennisYellow)
                ) {
                    Text(
                        text = "영상 불러오기",
                        color = Color.Black,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = SurfaceCard,
            title = { Text("테니스 스피드 Pro 안내", color = TextPrimary) },
            text = {
                Text(
                    text = "• 라켓 길이를 기준 자로 삼아 슬로우모션 프레임 간 공의 이동 거리로 서브 속도를 계산합니다.\n" +
                        "• AI 자동 인식으로 공 위치를 빠르게 찾고, 돋보기(루페)로 픽셀 단위 미세 조정이 가능합니다.\n" +
                        "• 3~5프레임 다중 포인트 평균 측정, 발사각 및 추정 타점 계산, 선수별 기록 관리를 지원합니다.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("확인", color = TennisYellow)
                }
            }
        )
    }

    if (showRacketDialog) {
        var customText by remember { mutableStateOf(settings.customReferenceCm.toString()) }
        AlertDialog(
            onDismissRequest = { showRacketDialog = false },
            containerColor = SurfaceCard,
            title = { Text("기준 라켓 길이 선택", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RacketPreset.presets.forEach { preset ->
                        val selected = settings.racketPresetId == preset.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(racketPresetId = preset.id) }
                                    if (preset.id != "custom") showRacketDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TennisYellow.copy(alpha = 0.16f) else SurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) TennisYellow else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(preset.name, color = TextPrimary, fontSize = 14.sp)
                                Text(
                                    preset.subtitle,
                                    color = if (selected) TennisYellow else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (settings.racketPresetId == "custom") {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { customText = it },
                            label = { Text("사용자 지정 길이 (cm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    customText.toDoubleOrNull()?.let { cm ->
                        onUpdateSettings { it.copy(customReferenceCm = cm.coerceIn(20.0, 300.0)) }
                    }
                    showRacketDialog = false
                }) {
                    Text("적용", color = TennisYellow)
                }
            }
        )
    }

    if (showSlowMoDialog) {
        AlertDialog(
            onDismissRequest = { showSlowMoDialog = false },
            containerColor = SurfaceCard,
            title = { Text("슬로우모션 재생 배율", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlowMoMode.entries.forEach { mode ->
                        val selected = settings.slowMoMode == mode
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(slowMoMode = mode) }
                                    showSlowMoDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TennisYellow.copy(alpha = 0.16f) else SurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) TennisYellow else Color.Transparent
                            )
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) TennisYellow else TextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSlowMoDialog = false }) {
                    Text("닫기", color = TextSecondary)
                }
            }
        )
    }

    if (showPlayerDialog) {
        var newName by remember { mutableStateOf("") }
        var newHeight by remember { mutableStateOf("155") }
        var newGender by remember { mutableStateOf(Gender.UNSPECIFIED) }

        AlertDialog(
            onDismissRequest = { showPlayerDialog = false },
            containerColor = SurfaceCard,
            title = { Text("측정 선수 선택 / 추가", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    players.forEach { p ->
                        val selected = p.id == activePlayer.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(activePlayerId = p.id) }
                                    showPlayerDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TennisYellow.copy(alpha = 0.16f) else SurfaceElevated
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (selected) TennisYellow else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${p.name} (${p.heightCm.toInt()}cm, ${p.gender.label})",
                                    color = if (selected) TennisYellow else TextPrimary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                    Text("새 선수 추가", color = TextSecondary, fontSize = 12.sp)
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("이름 (예: 민수, 지민)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newHeight,
                        onValueChange = { newHeight = it },
                        label = { Text("키 (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gender.entries.forEach { g ->
                            val sel = newGender == g
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { newGender = g },
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) TennisYellow else SurfaceElevated
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        g.label,
                                        color = if (sel) Color.Black else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddPlayer(newName, newGender, newHeight.toDoubleOrNull() ?: 160.0)
                        }
                        showPlayerDialog = false
                    }
                ) {
                    Text("추가 및 선택", color = TennisYellow)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlayerDialog = false }) {
                    Text("닫기", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TopNavButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun GuideItem(number: String, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                color = TennisYellow,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(desc, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String,
    subValue: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End) {
                Text(value, color = TennisYellow, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (subValue != null) {
                    Text(subValue, color = TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))
}
