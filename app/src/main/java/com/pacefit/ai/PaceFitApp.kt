package com.pacefit.ai

import android.app.Application
import com.pacefit.ai.database.PaceFitDatabase
import com.pacefit.ai.domain.model.AiGatewayConfig
import com.pacefit.ai.network.AiGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PaceFitApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: PaceFitDatabase
        private set

    lateinit var aiGateway: AiGateway
        private set

    // Demo mode by default — set real URL/key via BuildConfig or SharedPreferences in production
    var gatewayConfig = AiGatewayConfig(
        baseUrl = "",
        anonKey = "",
        useDemoMode = true
    )

    override fun onCreate() {
        super.onCreate()
        database = PaceFitDatabase.getInstance(this)
        aiGateway = AiGateway(gatewayConfig)
        appScope.launch {
            PaceFitDatabase.seedIfNeeded(database)
        }
    }

    fun updateGatewayConfig(config: AiGatewayConfig) {
        gatewayConfig = config
        aiGateway = AiGateway(config)
    }
}
