package com.tennisspeed.pro

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tennisspeed.pro.data.AppRepository
import com.tennisspeed.pro.ui.screens.AnalysisScreen
import com.tennisspeed.pro.ui.screens.CameraRecordScreen
import com.tennisspeed.pro.ui.screens.CompareScreen
import com.tennisspeed.pro.ui.screens.HomeScreen
import com.tennisspeed.pro.ui.screens.ProjectsScreen
import com.tennisspeed.pro.ui.theme.TennisSpeedProTheme

private sealed class Screen {
    data object Home : Screen()
    data object Camera : Screen()
    data class Analyze(val uri: Uri) : Screen()
    data object Compare : Screen()
    data object Projects : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = AppRepository(applicationContext)
        setContent {
            TennisSpeedProTheme {
                TennisSpeedApp(repository)
            }
        }
    }
}

@Composable
private fun TennisSpeedApp(repository: AppRepository) {
    val settings by repository.settings.collectAsState()
    val players by repository.players.collectAsState()
    val records by repository.records.collectAsState()
    val activePlayer = remember(players, settings.activePlayerId) {
        players.find { it.id == settings.activePlayerId } ?: players.first()
    }

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            currentScreen = Screen.Analyze(uri)
        }
    }

    when (val screen = currentScreen) {
        Screen.Home -> {
            HomeScreen(
                settings = settings,
                players = players,
                activePlayer = activePlayer,
                onUpdateSettings = { repository.updateSettings(it) },
                onAddPlayer = { name, gender, height ->
                    repository.addPlayer(name, gender, height)
                },
                onOpenRecord = { currentScreen = Screen.Camera },
                onPickVideo = { videoPicker.launch("video/*") },
                onOpenCompare = { currentScreen = Screen.Compare },
                onOpenProjects = { currentScreen = Screen.Projects }
            )
        }

        Screen.Camera -> {
            CameraRecordScreen(
                onVideoRecorded = { uri -> currentScreen = Screen.Analyze(uri) },
                onClose = { currentScreen = Screen.Home }
            )
        }

        is Screen.Analyze -> {
            AnalysisScreen(
                videoUri = screen.uri,
                settings = settings,
                activePlayer = activePlayer,
                onSaveRecord = { repository.addRecord(it) },
                onOpenCompare = { currentScreen = Screen.Compare },
                onClose = { currentScreen = Screen.Home }
            )
        }

        Screen.Compare -> {
            CompareScreen(
                activePlayer = activePlayer,
                records = records,
                unit = settings.speedUnit,
                onUpdatePlayer = { repository.updatePlayer(it) },
                onBack = { currentScreen = Screen.Home }
            )
        }

        Screen.Projects -> {
            ProjectsScreen(
                players = players,
                records = records,
                unit = settings.speedUnit,
                onDeleteRecord = { repository.deleteRecord(it) },
                onReassignPlayer = { recId, p -> repository.reassignRecordPlayer(recId, p) },
                onBack = { currentScreen = Screen.Home }
            )
        }
    }
}
