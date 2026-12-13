package com.joshuaglenlee.toolkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.joshuaglenlee.toolkit.data.local.ToolKitDatabase
import com.joshuaglenlee.toolkit.data.repository.ToolKitRepository
import com.joshuaglenlee.toolkit.ui.navigation.ToolKitRoutes
import com.joshuaglenlee.toolkit.ui.screens.altimeter.AltimeterScreen
import com.joshuaglenlee.toolkit.ui.screens.compass.CompassScreen
import com.joshuaglenlee.toolkit.ui.screens.converter.UnitConverterScreen
import com.joshuaglenlee.toolkit.ui.screens.decibel.DecibelMeterScreen
import com.joshuaglenlee.toolkit.ui.screens.home.HomeScreen
import com.joshuaglenlee.toolkit.ui.screens.hrmonitor.HeartRateMonitorScreen
import com.joshuaglenlee.toolkit.ui.screens.illuminometer.IlluminometerScreen
import com.joshuaglenlee.toolkit.ui.screens.level.LevelScreen
import com.joshuaglenlee.toolkit.ui.screens.magdetector.MagDetectorScreen
import com.joshuaglenlee.toolkit.ui.screens.protractor.ProtractorScreen
import com.joshuaglenlee.toolkit.ui.screens.ruler.RulerScreen
import com.joshuaglenlee.toolkit.ui.screens.tracker.TrackerScreen
import com.joshuaglenlee.toolkit.ui.screens.vibometer.VibometerScreen
import com.joshuaglenlee.toolkit.ui.theme.ToolKitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ToolKitTheme {
                ToolKitApp()
            }
        }
    }
}

@Composable
fun ToolKitApp() {
    val context = LocalContext.current
    val repository = remember(context) {
        val db = ToolKitDatabase.getInstance(context)
        ToolKitRepository(
            trackDao = db.trackDao(),
            heartRateLogDao = db.heartRateLogDao(),
            context = context
        )
    }

    val navController = rememberNavController()
    val navigateBack: () -> Unit = remember(navController) {
        { navController.popBackStack() }
    }

    NavHost(
        navController = navController,
        startDestination = ToolKitRoutes.HOME
    ) {
        composable(ToolKitRoutes.HOME) {
            HomeScreen(onOpenTool = { route -> navController.navigate(route) })
        }
        composable(ToolKitRoutes.UNIT_CONVERTER) {
            UnitConverterScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.COMPASS) {
            CompassScreen(repository = repository, onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.LEVEL) {
            LevelScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.RULER) {
            RulerScreen(repository = repository, onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.PROTRACTOR) {
            ProtractorScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.VIBOMETER) {
            VibometerScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.MAG_DETECTOR) {
            MagDetectorScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.ALTIMETER) {
            AltimeterScreen(onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.TRACKER) {
            TrackerScreen(repository = repository, onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.HR_MONITOR) {
            HeartRateMonitorScreen(repository = repository, onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.DECIBEL_METER) {
            DecibelMeterScreen(repository = repository, onNavigateBack = navigateBack)
        }
        composable(ToolKitRoutes.ILLUMINOMETER) {
            IlluminometerScreen(onNavigateBack = navigateBack)
        }
    }
}
