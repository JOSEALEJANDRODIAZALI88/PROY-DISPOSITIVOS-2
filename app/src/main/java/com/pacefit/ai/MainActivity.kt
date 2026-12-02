package com.pacefit.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pacefit.ai.ui.ActivityViewModel
import com.pacefit.ai.ui.CloudViewModel
import com.pacefit.ai.ui.HeartRateViewModel
import com.pacefit.ai.ui.LocalViewModel
import com.pacefit.ai.ui.MapLocationViewModel
import com.pacefit.ai.ui.PaceFitRoot
import com.pacefit.ai.ui.ProfileViewModel
import com.pacefit.ai.ui.ReportViewModel
import com.pacefit.ai.ui.RouteViewModel
import com.pacefit.ai.ui.ZoneViewModel
import com.pacefit.ai.ui.SocialViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.rgb(16, 12, 13)),
        )
        setContent {
            val app = application as PaceFitApplication
            val profile: ProfileViewModel = viewModel(
                factory = ProfileViewModel.Factory(app.healthRepository, app.database.modulesDao())
            )
            val local: LocalViewModel = viewModel(factory = LocalViewModel.Factory(app, app.localRepository))
            val activity: ActivityViewModel = viewModel()
            val cloud: CloudViewModel = viewModel()
            val location: MapLocationViewModel = viewModel()
            val zones: ZoneViewModel = viewModel()
            val social: SocialViewModel = viewModel()
            val heart: HeartRateViewModel = viewModel()
            val report: ReportViewModel = viewModel()
            val route: RouteViewModel = viewModel()
            PaceFitRoot(profile, local, activity, cloud, location, zones, social, heart, report, route)
        }
    }
}