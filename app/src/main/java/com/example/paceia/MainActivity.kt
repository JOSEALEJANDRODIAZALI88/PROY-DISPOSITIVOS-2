package com.example.paceia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.paceia.ui.ActivityScreen
import com.example.paceia.ui.BaseScreen
import com.example.paceia.ui.HeartScreen
import com.example.paceia.ui.Pace
import com.example.paceia.ui.ProfileScreen
import com.example.paceia.ui.ReportScreen
import com.example.paceia.ui.RoutesScreen
import com.example.paceia.ui.dp

class MainActivity : AppCompatActivity() {

    private lateinit var container: FrameLayout
    private lateinit var nav: LinearLayout
    private val screens = ArrayList<BaseScreen>()
    private val navItems = ArrayList<TextView>()
    private var current = -1

    private var permCallback: ((Map<String, Boolean>) -> Unit)? = null
    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val cb = permCallback
        permCallback = null
        cb?.invoke(result)
    }

    private var imageCallback: ((Uri?) -> Unit)? = null
    private val imageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val cb = imageCallback
        imageCallback = null
        cb?.invoke(uri)
    }

    lateinit var activityScreen: ActivityScreen
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        container = findViewById(R.id.container)
        nav = findViewById(R.id.nav)

        activityScreen = ActivityScreen(this)
        screens.add(activityScreen)
        screens.add(HeartScreen(this))
        screens.add(RoutesScreen(this))
        screens.add(ReportScreen(this))
        screens.add(ProfileScreen(this))
        val titles = listOf("🏃" to "Actividad", "❤" to "Pulso", "🗺" to "Rutas", "📄" to "Informe", "👤" to "Perfil")
        titles.forEachIndexed { i, (icon, name) ->
            val item = TextView(this).apply {
                text = "$icon\n$name"
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
                minHeight = dp(68)
                contentDescription = name
                setOnClickListener { select(i) }
            }
            nav.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            navItems.add(item)
        }
        select(savedInstanceState?.getInt("tab", 0) ?: 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", current)
    }

    fun select(index: Int) {
        if (index == current) return
        if (current >= 0) {
            screens[current].onHide()
            container.removeAllViews()
        }
        current = index
        container.addView(screens[index].root, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        screens[index].onShow()
        navItems.forEachIndexed { i, tv -> tv.setTextColor(if (i == index) Pace.Primary else Pace.TextSecondary) }
    }

    /** Desde Rutas: inicia el flujo de actividad guiada con el recorrido elegido. */
    fun startGuidedActivity(routeId: Long) {
        select(0)
        activityScreen.prepareRoute(routeId)
    }

    override fun onStop() {
        super.onStop()
        paceApp.ble.stopScan() // ahorro de batería
    }

    override fun onDestroy() {
        super.onDestroy()
        if (current >= 0) screens[current].onHide()
        screens.forEach { it.onDestroy() }
        if (isFinishing && !paceApp.tracker.state.active) paceApp.ble.disconnect()
    }

    // ------------------------------------------------------------- permisos
    /**
     * Explica por qué se necesitan los permisos y los solicita. onResult(granted, permanentlyDenied).
     * Si están permanentemente denegados, el llamador puede ofrecer abrir los ajustes.
     */
    fun requestPerms(perms: Array<String>, rationale: String, onResult: (granted: Boolean, permanentlyDenied: Boolean) -> Unit) {
        val missing = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) { onResult(true, false); return }
        AlertDialog.Builder(this)
            .setTitle("Permiso necesario")
            .setMessage(rationale)
            .setPositiveButton("Continuar") { _, _ ->
                permCallback = { result ->
                    val allGranted = missing.all { result[it] == true }
                    val permanent = !allGranted && missing.any {
                        result[it] != true && !shouldShowRequestPermissionRationale(it)
                    }
                    onResult(allGranted, permanent)
                }
                permLauncher.launch(missing.toTypedArray())
            }
            .setNegativeButton("Ahora no") { _, _ -> onResult(false, false) }
            .show()
    }

    fun locationPerms(): Array<String> = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    fun openLocationSettings() {
        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    fun openBluetoothSettings() {
        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    fun pickImage(callback: (Uri?) -> Unit) {
        imageCallback = callback
        imageLauncher.launch("image/*")
    }

    fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show()
    }

}
