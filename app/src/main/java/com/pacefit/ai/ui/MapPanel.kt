package com.pacefit.ai.ui

import android.content.Intent
import android.graphics.Color
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.Settings
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.data.RoutePointEntity
import com.pacefit.ai.data.TransportSegmentEntity
import com.pacefit.ai.domain.Coordinates
import com.pacefit.ai.ui.theme.PaceColors
import java.io.File
import kotlin.math.roundToInt
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline

data class MapPin(val id: String, val latitude: Double, val longitude: Double, val label: String)
data class MapZone(val cellId: String, val south: Double, val west: Double, val north: Double, val east: Double,
    val ownerId: String, val meters: Double, val disputed: Boolean, val mine: Boolean)

@Composable
private fun mapOnline(): Boolean {
    val context = LocalContext.current
    val online by produceState(true, context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun connected(): Boolean = manager.getNetworkCapabilities(manager.activeNetwork)?.let {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } == true
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { value = connected() }
            override fun onLost(network: Network) { value = connected() }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { value = connected() }
        }
        value = connected()
        manager.registerDefaultNetworkCallback(callback)
        awaitDispose { manager.unregisterNetworkCallback(callback) }
    }
    return online
}

/** Compact, unmissable summary of what the map is (or is not) showing. */
@Composable
fun LocationStatus(location: MapLocationState?, onAction: (() -> Unit)? = null) {
    if (location == null) return
    val fix = location.position
    val accent = when {
        fix != null && location.precise -> PaceColors.Success
        fix != null -> PaceColors.Warning
        !location.permitted || !location.servicesEnabled -> PaceColors.Warning
        else -> PaceColors.Muted
    }
    val text = when {
        fix != null && location.precise -> "Estás aquí · precisión ±${fix.accuracyMeters.roundToInt()} m"
        fix != null -> "Ubicación aproximada · ±${fix.accuracyMeters.roundToInt()} m"
        !location.permitted -> "Permite la ubicación para verte en el mapa."
        !location.servicesEnabled -> "La ubicación del teléfono está desactivada."
        else -> location.message
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = PaceColors.OnBackground, maxLines = 2)
        if (fix == null && onAction != null) TextButton(onAction) {
            Text(if (!location.permitted) "Permitir" else if (!location.servicesEnabled) "Activar" else "Reintentar")
        }
    }
}

@Composable
fun MapPanel(modifier: Modifier = Modifier,
    points: List<RoutePointEntity> = emptyList(), segments: List<TransportSegmentEntity> = emptyList(),
    pins: List<MapPin> = emptyList(), zones: List<MapZone> = emptyList(), onPin: (String) -> Unit = {},
    location: MapLocationState? = null, onLocate: (() -> Unit)? = null,
    onSelect: ((Coordinates) -> Unit)? = null, mapHeight: Dp = 300.dp) {
    val context = LocalContext.current
    val link = LocalUriHandler.current
    val online = mapOnline()
    var following by remember { mutableStateOf(true) }
    var initialized by remember { mutableStateOf(false) }
    val select by rememberUpdatedState(onSelect)
    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = "PaceFit/${BuildConfig.VERSION_NAME} (github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2)"
            osmdroidBasePath = File(context.cacheDir, "osm").apply { mkdirs() }
            osmdroidTileCache = File(osmdroidBasePath, "tiles").apply { mkdirs() }
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true)
            // A world overview is not presented as the user's location.
            controller.setZoom(2.0); controller.setCenter(GeoPoint(0.0, 0.0))
        }
    }
    fun fit() {
        val positions = points.map { GeoPoint(it.latitude, it.longitude) } + pins.map { GeoPoint(it.latitude, it.longitude) } +
            zones.map { GeoPoint((it.south + it.north) / 2, (it.west + it.east) / 2) }
        if (positions.isEmpty()) return
        if (positions.size == 1 || positions.distinctBy { it.latitude to it.longitude }.size == 1) {
            map.controller.setZoom(16.0); map.controller.setCenter(positions.first())
        } else map.zoomToBoundingBox(BoundingBox.fromGeoPoints(positions), false, 70)
    }
    DisposableEffect(map) {
        // Layout/camera scroll events are not a user pan. Only an actual drag stops follow.
        map.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_MOVE) following = false
            if (event.actionMasked == MotionEvent.ACTION_UP) view.performClick()
            false
        }
        map.onResume()
        onDispose { map.setOnTouchListener(null); map.onPause(); map.onDetach() }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The status sits above the map: it never hides the streets or the position marker.
        // The status row owns the "turn location on" shortcut; the map keeps a single, stable label.
        LocationStatus(location) {
            if (location?.servicesEnabled == false)
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            else onLocate?.invoke()
        }
        // Android views do not automatically clip their content to the Compose viewport.
        Box(Modifier.fillMaxWidth().height(mapHeight).clip(RoundedCornerShape(20.dp)).clipToBounds()
            .testTag("map-panel")) {
            AndroidView(factory = { map }, modifier = Modifier.fillMaxSize(), update = {
                it.overlays.clear()
                if (onSelect != null) it.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                        following = false
                        select?.invoke(Coordinates(p.latitude, p.longitude)); return true
                    }
                    override fun longPressHelper(p: GeoPoint) = singleTapConfirmedHelper(p)
                }))
                zones.forEach { zone ->
                    it.overlays.add(Polygon().apply {
                        setPoints(listOf(GeoPoint(zone.south, zone.west), GeoPoint(zone.south, zone.east),
                            GeoPoint(zone.north, zone.east), GeoPoint(zone.north, zone.west)))
                        fillPaint.color = when {
                            zone.disputed -> Color.argb(95, 255, 198, 139)
                            zone.mine -> Color.argb(95, 255, 92, 88)
                            else -> Color.argb(55, 148, 198, 255)
                        }
                        outlinePaint.color = when {
                            zone.disputed -> Color.rgb(255, 198, 139)
                            zone.mine -> Color.rgb(255, 92, 88)
                            else -> Color.rgb(148, 198, 255)
                        }
                        outlinePaint.strokeWidth = 4f
                    })
                }
                points.zipWithNext().forEach { (a, b) ->
                    if (b.timeMillis - a.timeMillis in 1..15_000) {
                        val classification = segments.firstOrNull { s -> a.timeMillis >= s.startedAt && b.timeMillis <= s.endedAt }?.classification
                        it.overlays.add(Polyline().apply {
                            setPoints(listOf(GeoPoint(a.latitude, a.longitude), GeoPoint(b.latitude, b.longitude)))
                            outlinePaint.color = when (classification) {
                                "ACTIVE" -> Color.rgb(255, 92, 88)
                                "VEHICLE" -> Color.rgb(169, 91, 20)
                                else -> Color.rgb(107, 88, 99)
                            }; outlinePaint.strokeWidth = 9f
                        })
                    }
                }
                val routeEnds = if (points.isEmpty()) emptyList() else listOf(
                    MapPin("start", points.first().latitude, points.first().longitude, "Inicio del recorrido"),
                    MapPin("finish", points.last().latitude, points.last().longitude, "Último punto del recorrido"))
                (routeEnds + pins).forEach { pin ->
                    it.overlays.add(Marker(it).apply {
                        position = GeoPoint(pin.latitude, pin.longitude); title = pin.label
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        if (pin in pins) setOnMarkerClickListener { _, _ -> onPin(pin.id); true }
                    })
                }
                location?.position?.let { fix ->
                    val position = GeoPoint(fix.latitude, fix.longitude)
                    it.overlays.add(Polygon().apply {
                        setPoints(Polygon.pointsAsCircle(position, fix.accuracyMeters.toDouble().coerceAtLeast(3.0)))
                        fillPaint.color = Color.argb(45, 35, 110, 220); outlinePaint.color = Color.rgb(35, 110, 220)
                        outlinePaint.strokeWidth = 3f
                    })
                    it.overlays.add(Marker(it).apply {
                        this.position = position; title = "Tu ubicación"
                        icon = androidx.core.content.ContextCompat.getDrawable(context, com.pacefit.ai.R.drawable.ic_map_position)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    })
                    if (following) {
                        if (!initialized) it.controller.setZoom(16.0)
                        it.controller.setCenter(position); initialized = true
                    }
                }
                if (!initialized && location?.position == null && (points.isNotEmpty() || pins.isNotEmpty() || zones.isNotEmpty())) {
                    it.post { fit() }; initialized = true
                }
                it.contentDescription = when {
                    location?.position != null -> "Mapa con tu ubicación y círculo de precisión"
                    location != null -> "Mapa. No hay una ubicación actual confirmada."
                    else -> "Mapa del lugar seleccionado o del recorrido guardado"
                }
                it.invalidate()
            })
            if (points.isNotEmpty() || pins.isNotEmpty()) FilledTonalIconButton({ following = false; fit() },
                Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                Icon(Icons.Default.FitScreen, "Ver todo el recorrido")
            }
            if (onLocate != null) FilledTonalButton({ following = true; onLocate.invoke() },
                Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                Icon(Icons.Default.MyLocation, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                Text("Mi ubicación")
            }
            Surface(Modifier.align(Alignment.BottomStart), color = MaterialTheme.colorScheme.surface.copy(alpha = .9f),
                shape = RoundedCornerShape(topEnd = 10.dp)) {
                TextButton({ link.openUri("https://www.openstreetmap.org/copyright") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                    Text("© OpenStreetMap", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (!online) Text("Sin conexión: las calles pueden no cargar. El GPS y tus recorridos guardados siguen disponibles.",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    }
}
