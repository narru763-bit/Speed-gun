package com.tennisspeed.pro.data

import java.util.UUID

enum class ShotType(val label: String) {
    SERVE("서브"),
    FOREHAND("포핸드"),
    BACKHAND("백핸드")
}

enum class SpinType(val label: String) {
    TOPSPIN("탑스핀"),
    FLAT("플랫"),
    SLICE("슬라이스"),
    UNKNOWN("분석 필요")
}

enum class SpeedUnit(val label: String, val speedSuffix: String, val lengthSuffix: String) {
    KMH_CM("km/h (cm)", "km/h", "cm"),
    MPH_IN("mph (in)", "mph", "in")
}

enum class SlowMoMode(val label: String, val multiplier: Double?) {
    AUTO("자동 감지", null),
    X1("1x (일반)", 1.0),
    X1_2("1/2x", 0.5),
    X1_4("1/4x", 0.25),
    X1_8("1/8x", 0.125),
    X1_16("1/16x", 0.0625)
}

data class RacketPreset(
    val id: String,
    val name: String,
    val lengthCm: Double,
    val subtitle: String
) {
    companion object {
        val presets = listOf(
            RacketPreset("adult_27", "성인 표준 라켓 (27인치)", 68.5, "68.5 cm"),
            RacketPreset("junior_26", "주니어 라켓 (26인치)", 66.0, "66.0 cm"),
            RacketPreset("junior_25", "주니어 라켓 (25인치)", 63.5, "63.5 cm"),
            RacketPreset("junior_23", "주니어 라켓 (23인치)", 58.4, "58.4 cm"),
            RacketPreset("junior_21", "주니어 라켓 (21인치)", 53.3, "53.3 cm"),
            RacketPreset("custom", "직접 입력", 68.5, "사용자 지정")
        )

        fun byId(id: String): RacketPreset = presets.find { it.id == id } ?: presets.first()
    }
}

enum class Gender(val label: String) {
    MALE("남성"),
    FEMALE("여성"),
    UNSPECIFIED("미설정")
}

data class PlayerProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val gender: Gender = Gender.UNSPECIFIED,
    val heightCm: Double = 170.0
)

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class TrackedBallPoint(
    val timeUs: Long,
    val point: NormalizedPoint,
    val isAiDetected: Boolean = false
)

data class VideoMetadata(
    val durationMs: Long,
    val fps: Double,
    val captureFps: Double?,
    val width: Int,
    val height: Int
) {
    val frameDurationMs: Long
        get() = (1000.0 / fps.coerceAtLeast(1.0)).toLong().coerceAtLeast(1L)

    val frameDurationUs: Long
        get() = (1_000_000.0 / fps.coerceAtLeast(1.0)).toLong().coerceAtLeast(1000L)

    fun resolveSlowMoMultiplier(mode: SlowMoMode): Double {
        if (mode.multiplier != null) return mode.multiplier
        if (captureFps != null && captureFps > fps * 1.3) {
            return (fps / captureFps).coerceIn(0.03125, 1.0)
        }
        return 1.0
    }

    fun resolveSlowMoLabel(mode: SlowMoMode): String {
        if (mode != SlowMoMode.AUTO) return mode.label
        val mult = resolveSlowMoMultiplier(mode)
        return when {
            mult >= 0.9 -> "1x (자동)"
            mult >= 0.4 -> "1/2x (자동)"
            mult >= 0.2 -> "1/4x (자동)"
            mult >= 0.1 -> "1/8x (자동)"
            else -> "1/16x (자동)"
        }
    }
}

data class SpeedResult(
    val speedKmh: Double,
    val launchAngleDeg: Double,
    val estimatedContactHeightCm: Double,
    val segmentSpeedsKmh: List<Double>,
    val totalDistanceCm: Double,
    val totalRealTimeMs: Double,
    val spinType: SpinType = SpinType.UNKNOWN,
    val estimatedRpm: Int = 0,
    val kneeAngleDeg: Double? = null,
    val elbowAngleDeg: Double? = null
)

data class ServeAnalysisRecord(
    val id: String = UUID.randomUUID().toString(),
    val playerId: String,
    val playerName: String,
    val shotType: ShotType = ShotType.SERVE,
    val speedKmh: Double,
    val launchAngleDeg: Double,
    val contactHeightCm: Double,
    val spinType: SpinType = SpinType.UNKNOWN,
    val estimatedRpm: Int = 0,
    val kneeAngleDeg: Double? = null,
    val elbowAngleDeg: Double? = null,
    val fps: Double,
    val slowMoLabel: String,
    val referenceLengthCm: Double,
    val thumbnailPath: String,
    val videoUri: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val pointCount: Int = 2
)

data class AppSettings(
    val shotType: ShotType = ShotType.SERVE,
    val racketPresetId: String = "adult_27",
    val customReferenceCm: Double = 68.5,
    val slowMoMode: SlowMoMode = SlowMoMode.X1_8,
    val speedUnit: SpeedUnit = SpeedUnit.KMH_CM,
    val activePlayerId: String = "default_player"
) {
    val activeReferenceCm: Double
        get() = if (racketPresetId == "custom") {
            customReferenceCm.coerceIn(20.0, 300.0)
        } else {
            RacketPreset.byId(racketPresetId).lengthCm
        }
}

data class JuniorAverageRow(
    val ageGroup: String,
    val avgHeightCm: Double,
    val maleSpeedKmh: Double,
    val femaleSpeedKmh: Double
) {
    companion object {
        val serveAverages = listOf(
            JuniorAverageRow("U12", 150.0, 124.0, 116.0),
            JuniorAverageRow("U13", 156.0, 138.0, 127.0),
            JuniorAverageRow("U14", 162.0, 145.0, 122.0),
            JuniorAverageRow("U15", 167.0, 151.0, 143.0),
            JuniorAverageRow("U16", 172.0, 157.0, 146.0),
            JuniorAverageRow("U17", 176.0, 176.0, 155.0),
            JuniorAverageRow("U18", 180.0, 177.0, 151.0)
        )

        val forehandAverages = listOf(
            JuniorAverageRow("U12", 150.0, 78.0, 74.0),
            JuniorAverageRow("U14", 162.0, 92.0, 86.0),
            JuniorAverageRow("U16", 172.0, 105.0, 96.0),
            JuniorAverageRow("U18", 180.0, 114.0, 106.0)
        )

        val backhandAverages = listOf(
            JuniorAverageRow("U12", 150.0, 70.0, 66.0),
            JuniorAverageRow("U14", 162.0, 82.0, 77.0),
            JuniorAverageRow("U16", 172.0, 94.0, 86.0),
            JuniorAverageRow("U18", 180.0, 103.0, 95.0)
        )
    }
}

data class ProPlayerBenchmark(
    val name: String,
    val flag: String,
    val heightCm: Double,
    val speedKmh: Double,
    val gender: Gender,
    val isJunior: Boolean = false,
    val showLabel: Boolean = false,
    val note: String = ""
) {
    companion object {
        val serveList = listOf(
            // Named Pro Junior / Teen Real Measurements (점)
            ProPlayerBenchmark("Alcaraz (10세)", "🇪🇸", 140.0, 95.0, Gender.MALE, isJunior = true, showLabel = true, note = "유소년 실측"),
            ProPlayerBenchmark("Gauff (15세)", "🇺🇸", 173.0, 190.0, Gender.FEMALE, isJunior = true, showLabel = true, note = "2019 윔블던 118mph"),
            ProPlayerBenchmark("Andreeva (18세)", "🇷🇺", 175.0, 195.0, Gender.FEMALE, isJunior = true, showLabel = true, note = "2025 윔블던 121mph"),
            ProPlayerBenchmark("Fonseca (18세)", "🇧🇷", 185.0, 198.0, Gender.MALE, isJunior = true, showLabel = true, note = "2025 윔블던 평균"),
            ProPlayerBenchmark("Ivanovic (19세)", "🇷🇸", 184.0, 201.0, Gender.FEMALE, isJunior = true, showLabel = false, note = "2007 롤랑가로스"),
            ProPlayerBenchmark("Gauff (18세)", "🇺🇸", 175.0, 206.0, Gender.FEMALE, isJunior = true, showLabel = true, note = "2022 US오픈 128mph"),
            // Adult Pro Real Measurements (점)
            ProPlayerBenchmark("Isner", "🇺🇸", 208.0, 253.0, Gender.MALE, showLabel = true, note = "2016 데이비스컵"),
            ProPlayerBenchmark("Karlović", "🇭🇷", 211.0, 251.0, Gender.MALE, note = "2011 데이비스컵"),
            ProPlayerBenchmark("Fritz", "🇺🇸", 196.0, 235.0, Gender.MALE, showLabel = true, note = "ATP 투어 최고"),
            ProPlayerBenchmark("Djokovic", "🇷🇸", 188.0, 219.0, Gender.MALE, showLabel = true, note = "ATP 투어 최고"),
            ProPlayerBenchmark("Sabalenka", "🇧🇾", 182.0, 214.0, Gender.FEMALE, showLabel = true, note = "WTA 투어 최고"),
            ProPlayerBenchmark("Serena", "🇺🇸", 175.0, 207.0, Gender.FEMALE, note = "2013 호주오픈"),
            ProPlayerBenchmark("Osaka", "🇯🇵", 180.0, 205.0, Gender.FEMALE, note = "WTA 투어 최고"),
            ProPlayerBenchmark("Rybakina", "🇰🇿", 184.0, 204.0, Gender.FEMALE, note = "WTA 투어 최고")
        )

        val forehandList = listOf(
            // Named Pro Junior / Teen Real Measurements (점)
            ProPlayerBenchmark("Fonseca (18세)", "🇧🇷", 185.0, 135.0, Gender.MALE, isJunior = true, showLabel = true, note = "2025 ATP 평균 84mph"),
            // Official ATP/WTA Grand Slam Average Forehand Speeds (점)
            ProPlayerBenchmark("Sabalenka", "🇧🇾", 182.0, 129.0, Gender.FEMALE, showLabel = true, note = "US오픈 평균"),
            ProPlayerBenchmark("Alcaraz", "🇪🇸", 183.0, 127.0, Gender.MALE, showLabel = true, note = "US오픈 평균"),
            ProPlayerBenchmark("Sinner", "🇮🇹", 191.0, 125.0, Gender.MALE, showLabel = true, note = "US오픈 평균 3041RPM"),
            ProPlayerBenchmark("Djokovic", "🇷🇸", 188.0, 122.0, Gender.MALE, showLabel = true, note = "US오픈 평균"),
            ProPlayerBenchmark("Swiatek", "🇵🇱", 176.0, 118.0, Gender.FEMALE, showLabel = true, note = "롤랑가로스 평균")
        )

        val backhandList = listOf(
            ProPlayerBenchmark("Sinner", "🇮🇹", 191.0, 117.0, Gender.MALE, showLabel = true, note = "ATP 평균 73mph·2235RPM"),
            ProPlayerBenchmark("Zverev", "🇩🇪", 198.0, 116.0, Gender.MALE, showLabel = true, note = "ATP 평균 72mph·1820RPM"),
            ProPlayerBenchmark("Sabalenka", "🇧🇾", 182.0, 114.0, Gender.FEMALE, showLabel = true, note = "WTA 평균 71mph"),
            ProPlayerBenchmark("Nadal", "🇪🇸", 185.0, 112.0, Gender.MALE, showLabel = true, note = "ATP 평균 70mph"),
            ProPlayerBenchmark("Rybakina", "🇰🇿", 184.0, 109.0, Gender.FEMALE, showLabel = true, note = "WTA 평균 68mph"),
            ProPlayerBenchmark("Gauff", "🇺🇸", 175.0, 106.0, Gender.FEMALE, showLabel = true, note = "WTA 평균 66mph"),
            ProPlayerBenchmark("Swiatek", "🇵🇱", 176.0, 106.0, Gender.FEMALE, showLabel = false, note = "WTA 평균 66mph")
        )
    }
}
