package com.tennisspeed.pro.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataFile = File(appContext.filesDir, "tennis_speed_pro_store.json")

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _players = MutableStateFlow(listOf(defaultPlayer()))
    val players: StateFlow<List<PlayerProfile>> = _players.asStateFlow()

    private val _records = MutableStateFlow<List<ServeAnalysisRecord>>(emptyList())
    val records: StateFlow<List<ServeAnalysisRecord>> = _records.asStateFlow()

    init {
        loadFromDisk()
    }

    private fun defaultPlayer() = PlayerProfile(
        id = "default_player",
        name = "기본 선수",
        gender = Gender.UNSPECIFIED,
        heightCm = 170.0
    )

    fun activePlayer(): PlayerProfile {
        val currentId = _settings.value.activePlayerId
        return _players.value.find { it.id == currentId } ?: _players.value.first()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
        saveToDisk()
    }

    fun addPlayer(name: String, gender: Gender, heightCm: Double): PlayerProfile {
        val trimmed = name.trim().ifEmpty { "선수 ${_players.value.size + 1}" }
        val profile = PlayerProfile(
            name = trimmed,
            gender = gender,
            heightCm = heightCm.coerceIn(90.0, 230.0)
        )
        _players.value = _players.value + profile
        _settings.value = _settings.value.copy(activePlayerId = profile.id)
        saveToDisk()
        return profile
    }

    fun updatePlayer(updated: PlayerProfile) {
        _players.value = _players.value.map { if (it.id == updated.id) updated else it }
        _records.value = _records.value.map {
            if (it.playerId == updated.id) it.copy(playerName = updated.name) else it
        }
        saveToDisk()
    }

    fun addRecord(record: ServeAnalysisRecord) {
        _records.value = listOf(record) + _records.value
        saveToDisk()
    }

    fun deleteRecord(recordId: String) {
        val target = _records.value.find { it.id == recordId }
        if (target != null && target.thumbnailPath.isNotBlank()) {
            runCatching { File(target.thumbnailPath).delete() }
        }
        _records.value = _records.value.filterNot { it.id == recordId }
        saveToDisk()
    }

    fun reassignRecordPlayer(recordId: String, player: PlayerProfile) {
        _records.value = _records.value.map {
            if (it.id == recordId) {
                it.copy(playerId = player.id, playerName = player.name)
            } else {
                it
            }
        }
        saveToDisk()
    }

    private fun saveToDisk() {
        runCatching {
            val root = JSONObject()
            val s = _settings.value
            root.put("settings", JSONObject().apply {
                put("shotType", s.shotType.name)
                put("racketPresetId", s.racketPresetId)
                put("customReferenceCm", s.customReferenceCm)
                put("slowMoMode", s.slowMoMode.name)
                put("speedUnit", s.speedUnit.name)
                put("activePlayerId", s.activePlayerId)
            })

            val playersArr = JSONArray()
            _players.value.forEach { p ->
                playersArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("gender", p.gender.name)
                    put("heightCm", p.heightCm)
                })
            }
            root.put("players", playersArr)

            val recordsArr = JSONArray()
            _records.value.forEach { r ->
                recordsArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("playerId", r.playerId)
                    put("playerName", r.playerName)
                    put("shotType", r.shotType.name)
                    put("speedKmh", r.speedKmh)
                    put("launchAngleDeg", r.launchAngleDeg)
                    put("contactHeightCm", r.contactHeightCm)
                    put("spinType", r.spinType.name)
                    put("estimatedRpm", r.estimatedRpm)
                    if (r.kneeAngleDeg != null) put("kneeAngleDeg", r.kneeAngleDeg)
                    if (r.elbowAngleDeg != null) put("elbowAngleDeg", r.elbowAngleDeg)
                    put("fps", r.fps)
                    put("slowMoLabel", r.slowMoLabel)
                    put("referenceLengthCm", r.referenceLengthCm)
                    put("thumbnailPath", r.thumbnailPath)
                    put("videoUri", r.videoUri)
                    put("createdAtMillis", r.createdAtMillis)
                    put("pointCount", r.pointCount)
                })
            }
            root.put("records", recordsArr)

            dataFile.writeText(root.toString())
        }
    }

    private fun loadFromDisk() {
        if (!dataFile.exists()) return
        runCatching {
            val root = JSONObject(dataFile.readText())
            root.optJSONObject("settings")?.let { s ->
                _settings.value = AppSettings(
                    shotType = runCatching {
                        ShotType.valueOf(s.optString("shotType", ShotType.SERVE.name))
                    }.getOrDefault(ShotType.SERVE),
                    racketPresetId = s.optString("racketPresetId", "adult_27"),
                    customReferenceCm = s.optDouble("customReferenceCm", 68.5),
                    slowMoMode = runCatching {
                        SlowMoMode.valueOf(s.optString("slowMoMode", SlowMoMode.X1_8.name))
                    }.getOrDefault(SlowMoMode.X1_8),
                    speedUnit = runCatching {
                        SpeedUnit.valueOf(s.optString("speedUnit", SpeedUnit.KMH_CM.name))
                    }.getOrDefault(SpeedUnit.KMH_CM),
                    activePlayerId = s.optString("activePlayerId", "default_player")
                )
            }

            root.optJSONArray("players")?.let { arr ->
                val list = mutableListOf<PlayerProfile>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        PlayerProfile(
                            id = obj.optString("id", "default_player"),
                            name = obj.optString("name", "기본 선수"),
                            gender = runCatching {
                                Gender.valueOf(obj.optString("gender", Gender.UNSPECIFIED.name))
                            }.getOrDefault(Gender.UNSPECIFIED),
                            heightCm = obj.optDouble("heightCm", 170.0)
                        )
                    )
                }
                if (list.isNotEmpty()) _players.value = list
            }

            root.optJSONArray("records")?.let { arr ->
                val list = mutableListOf<ServeAnalysisRecord>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        ServeAnalysisRecord(
                            id = obj.optString("id"),
                            playerId = obj.optString("playerId", "default_player"),
                            playerName = obj.optString("playerName", "기본 선수"),
                            shotType = runCatching {
                                ShotType.valueOf(obj.optString("shotType", ShotType.SERVE.name))
                            }.getOrDefault(ShotType.SERVE),
                            speedKmh = obj.optDouble("speedKmh", 0.0),
                            launchAngleDeg = obj.optDouble("launchAngleDeg", 0.0),
                            contactHeightCm = obj.optDouble("contactHeightCm", 0.0),
                            spinType = runCatching {
                                SpinType.valueOf(obj.optString("spinType", SpinType.UNKNOWN.name))
                            }.getOrDefault(SpinType.UNKNOWN),
                            estimatedRpm = obj.optInt("estimatedRpm", 0),
                            kneeAngleDeg = if (obj.has("kneeAngleDeg")) obj.optDouble("kneeAngleDeg") else null,
                            elbowAngleDeg = if (obj.has("elbowAngleDeg")) obj.optDouble("elbowAngleDeg") else null,
                            fps = obj.optDouble("fps", 30.0),
                            slowMoLabel = obj.optString("slowMoLabel", "1/8x"),
                            referenceLengthCm = obj.optDouble("referenceLengthCm", 68.5),
                            thumbnailPath = obj.optString("thumbnailPath", ""),
                            videoUri = obj.optString("videoUri", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                            pointCount = obj.optInt("pointCount", 2)
                        )
                    )
                }
                _records.value = list
            }
        }
    }
}
