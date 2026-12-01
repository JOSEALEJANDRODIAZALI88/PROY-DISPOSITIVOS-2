package com.example.paceia

import android.app.Application
import android.content.Context
import com.example.paceia.auth.AuthManager
import com.example.paceia.ble.BleHeartRateClient
import com.example.paceia.data.Bg
import com.example.paceia.data.PaceDb
import com.example.paceia.data.Repository
import com.example.paceia.route.ActivityTracker

class PaceApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var ble: BleHeartRateClient
        private set
    lateinit var auth: AuthManager
        private set
    lateinit var tracker: ActivityTracker
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(PaceDb(this))
        ble = BleHeartRateClient(this)
        auth = AuthManager(this)
        tracker = ActivityTracker(this, repo, ble)
        // Si la app se cerró en mitad de una actividad, se marca como interrumpida.
        Bg.fire { repo.recoverInterrupted() }
    }
}

val Context.paceApp: PaceApp get() = applicationContext as PaceApp
