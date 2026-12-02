package com.pacefit.ai.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.Settings
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.R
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
import org.osmdroid.views.CustomZoomButtonsController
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
        fix != null && location.precise && fix.accuracyMeters <= 100 -> PaceColors.Success
        fix != null -> PaceColors.Warning
        !location.permitted || !location.servicesEnabled -> PaceColors.Warning
        else -> PaceColors.Muted
    }
    val text = when {
        fix != null && location.precise && fix.accuracyMeters <= 100 -> "Estás aquí · precisión ±${fix.accuracyMeters.roundToInt()} m"
        fix != null -> "Ubicación aproximada · ±${fix.accuracyMeters.roundToInt()} m"
        !location.permitted -> "Permite la ubicación para verte en el mapa."
        !location.servicesEnabled -> "La ubicación del teléfono está desactivada."
        else -> location.message
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (location.searching && fix == null) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        else Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = PaceColors.OnBackground)
        if (fix == null && !location.searching && onAction != null) TextButton(onAction) {
            Text(if (!location.permitted) "Permitir" else if (!location.servicesEnabled) "Activar" else "Reintentar")
        }
    }
}

@Composable
private fun MapKeyDot(color: ComposeColor) {
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapLegend(hasRoute: Boolean, hasPlanned: Boolean, hasPins: Boolean, selecting: Boolean) {
    val keys = buildList {
        if (hasRoute) addAll(listOf(PaceColors.Red to "A pie", PaceColors.Warning to "Vehículo",
            PaceColors.Muted to "Sin clasificar"))
        if (hasPlanned) add(ComposeColor(0xFF00E5FF) to "Ruta planificada")
        if (hasPins) add(PaceColors.Red to if (selecting) "Lugar del registro" else "Publicaciones")
    }
    if (keys.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((dot, label) in keys) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MapKeyDot(dot)
                Text(label, style = MaterialTheme.typography.labelSmall, color = PaceColors.Muted)
            }
        }
    }
}

/** The camera is shared between viewports in memory only, including when it centers on a GPS fix. */
private class MapCamera(initialCenter: GeoPoint?, initialZoom: Double) {
    var center: GeoPoint = initialCenter ?: GeoPoint(0.0, 0.0)
    var zoom: Double = initialZoom
    var viewport: MapView? = null
    var following by mutableStateOf(true)
    var hasCenteredOnFix = false
    var hasFramedData = false

    fun capture() {
        val map = viewport ?: return
        center = GeoPoint(map.mapCenter.latitude, map.mapCenter.longitude)
        zoom = map.zoomLevelDouble
    }
}

@Composable
fun MapPanel(modifier: Modifier = Modifier,
    points: List<RoutePointEntity> = emptyList(), plannedPoints: List<RoutePointEntity> = emptyList(),
    segments: List<TransportSegmentEntity> = emptyList(),
    pins: List<MapPin> = emptyList(), zones: List<MapZone> = emptyList(), onPin: (String) -> Unit = {},
    location: MapLocationState? = null, onLocate: (() -> Unit)? = null,
    onSelect: ((Coordinates) -> Unit)? = null, mapHeight: Dp = 300.dp, title: String = "Mapa",
    initialCenter: GeoPoint? = null) {
    val context = LocalContext.current
    val camera = remember { MapCamera(initialCenter, if (initialCenter == null) 2.0 else 13.0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val safeArea = WindowInsets.safeDrawing
    val closeMap = { camera.capture(); expanded = false }
    val online = mapOnline()
    val locate = onLocate?.let { request ->
        {
            if (location?.permitted == true && !location.servicesEnabled)
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            else request()
        }
    }
    val viewport: @Composable (Modifier, Boolean, () -> Unit) -> Unit = { size, full, close ->
        MapViewport(size, points, plannedPoints, segments, pins, zones, { id ->
            if (full) close()
            onPin(id)
        }, location, locate, onSelect?.let { select ->
            { coordinates ->
                if (full) close()
                select(coordinates)
            }
        }, camera, onExpand = if (full) null else ({ camera.capture(); expanded = true }))
    }
    val extras: @Composable () -> Unit = {
        MapLegend(points.size > 1, plannedPoints.size > 1, pins.isNotEmpty(), onSelect != null)
        if (!online) Text("Sin conexión: puede que algunas calles no carguen. El GPS sigue disponible.",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocationStatus(location, locate)
        if (expanded) Spacer(Modifier.height(mapHeight))
        else viewport(Modifier.fillMaxWidth().height(mapHeight), false) {}
        extras()
    }
    if (expanded) Dialog(onDismissRequest = closeMap,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = PaceColors.Background) {
            // The expanded dialog can draw under system bars without receiving the activity's insets.
            Column(Modifier.fillMaxSize().windowInsetsPadding(safeArea).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(closeMap) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cerrar mapa ampliado")
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                }
                LocationStatus(location, locate)
                viewport(Modifier.fillMaxWidth().weight(1f), true, closeMap)
                extras()
            }
        }
    }
}

@Composable
private fun MapViewport(modifier: Modifier, points: List<RoutePointEntity>, plannedPoints: List<RoutePointEntity>,
    segments: List<TransportSegmentEntity>, pins: List<MapPin>, zones: List<MapZone>, onPin: (String) -> Unit,
    location: MapLocationState?, onLocate: (() -> Unit)?, onSelect: ((Coordinates) -> Unit)?, camera: MapCamera,
    onExpand: (() -> Unit)?) {
    val context = LocalContext.current
    val link = LocalUriHandler.current
    val density = LocalDensity.current
    val routeStroke = with(density) { 4.dp.toPx() }
    val mapPadding = with(density) { 48.dp.roundToPx() }
    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = "PaceFit/${BuildConfig.VERSION_NAME} (+https://github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2)"
            osmdroidBasePath = File(context.cacheDir, "osm").apply { mkdirs() }
            osmdroidTileCache = File(osmdroidBasePath, "tiles").apply { mkdirs() }
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            // Only raster tiles are tinted. The GPS fix, routes, pins and attribution keep their own colors.
            overlayManager.tilesOverlay.apply {
                setColorFilter(ColorMatrixColorFilter(floatArrayOf(
                    -.74f, -.12f, -.04f, 0f, 249f,
                    -.14f, -.72f, -.04f, 0f, 249f,
                    -.14f, -.12f, -.64f, 0f, 252f,
                    0f, 0f, 0f, 1f, 0f,
                )))
                setLoadingBackgroundColor(Color.rgb(25, 25, 25))
                setLoadingLineColor(Color.rgb(36, 36, 36))
            }
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setTilesScaleFactor(1.2f)
            controller.setZoom(camera.zoom)
            controller.setCenter(camera.center)
        }
    }
    val positions = remember(points, plannedPoints, pins, zones) {
        points.map { GeoPoint(it.latitude, it.longitude) } +
            plannedPoints.map { GeoPoint(it.latitude, it.longitude) } +
            pins.map { GeoPoint(it.latitude, it.longitude) } +
            zones.map { GeoPoint((it.south + it.north) / 2, (it.west + it.east) / 2) }
    }
    fun fit() {
        if (positions.isEmpty()) return
        if (positions.all { it == positions.first() }) {
            map.controller.setZoom(16.0)
            map.controller.setCenter(positions.first())
        } else map.zoomToBoundingBox(BoundingBox.fromGeoPoints(positions), false, mapPadding)
    }
    fun centerOnFix(chooseZoom: Boolean) {
        val fix = location?.position ?: return
        if (chooseZoom) map.controller.setZoom(when {
            fix.accuracyMeters >= 1_000 -> 12.0
            fix.accuracyMeters > 100 || location.precise == false -> 14.0
            else -> 16.5
        })
        map.controller.setCenter(GeoPoint(fix.latitude, fix.longitude))
        camera.hasCenteredOnFix = true
    }
    DisposableEffect(map) {
        camera.viewport = map
        map.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_MOVE) camera.following = false
            if (event.actionMasked == MotionEvent.ACTION_UP) view.performClick()
            false
        }
        map.onResume()
        onDispose {
            if (camera.viewport === map) camera.viewport = null
            map.setOnTouchListener(null)
            map.onPause()
            map.onDetach()
        }
    }
    val route = remember(points, segments, routeStroke) {
        points.zipWithNext().mapNotNull { (a, b) ->
            if (!a.connectsTo(b)) return@mapNotNull null
            val classification = segments.firstOrNull { a.timeMillis >= it.startedAt && b.timeMillis <= it.endedAt }?.classification
            Polyline().apply {
                setPoints(listOf(GeoPoint(a.latitude, a.longitude), GeoPoint(b.latitude, b.longitude)))
                outlinePaint.color = when (classification) {
                     "ACTIVE" -> Color.rgb(255, 8, 8)
                     "VEHICLE" -> Color.rgb(255, 179, 91)
                     else -> Color.rgb(180, 167, 187)
                }
                outlinePaint.strokeWidth = routeStroke
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }
        }
    }
    val plannedLine = remember(plannedPoints, routeStroke) {
        if (plannedPoints.size < 2) null else Polyline().apply {
            setPoints(plannedPoints.map { GeoPoint(it.latitude, it.longitude) })
            outlinePaint.color = Color.rgb(0, 229, 255)
            outlinePaint.strokeWidth = routeStroke
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(routeStroke * 3, routeStroke * 2), 0f)
        }
    }
    val contour = RoundedCornerShape(22.dp)
    BoxWithConstraints(modifier.clip(contour).clipToBounds().border(1.dp, PaceColors.Outline, contour).testTag("map-panel")) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize(), update = {
            fun select(coordinates: Coordinates) {
                camera.following = false
                onSelect?.invoke(coordinates)
            }
            it.overlays.clear()
            if (onSelect != null) it.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    select(Coordinates(p.latitude, p.longitude))
                    return true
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
            plannedLine?.let { line -> it.overlays.add(line) }
            it.overlays.addAll(route)
            val routeEnds = if (points.isEmpty()) emptyList() else listOf(
                MapPin("start", points.first().latitude, points.first().longitude, "Inicio del recorrido"),
                MapPin("finish", points.last().latitude, points.last().longitude, "Último punto del recorrido"))
            (routeEnds + pins).forEach { pin ->
                it.overlays.add(Marker(it).apply {
                    position = GeoPoint(pin.latitude, pin.longitude)
                    title = pin.label
                    icon = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    if (pin in pins) setOnMarkerClickListener { _, _ ->
                        if (onSelect != null) select(Coordinates(pin.latitude, pin.longitude))
                        else onPin(pin.id)
                        true
                    }
                })
            }
            location?.position?.let { fix ->
                val position = GeoPoint(fix.latitude, fix.longitude)
                it.overlays.add(Polygon().apply {
                    setPoints(Polygon.pointsAsCircle(position, fix.accuracyMeters.toDouble().coerceAtLeast(3.0)))
                    fillPaint.color = Color.argb(45, 35, 110, 220)
                    outlinePaint.color = Color.rgb(35, 110, 220)
                    outlinePaint.strokeWidth = with(density) { 1.dp.toPx() }
                })
                it.overlays.add(Marker(it).apply {
                    this.position = position
                    title = "Tu ubicación"
                    icon = ContextCompat.getDrawable(context, R.drawable.ic_map_position)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
                if (camera.following) centerOnFix(!camera.hasCenteredOnFix)
            }
            if (camera.following && !camera.hasFramedData && location?.position == null && positions.isNotEmpty()) {
                it.post {
                    if (it.isAttachedToWindow && camera.following && !camera.hasCenteredOnFix && !camera.hasFramedData) {
                        fit()
                        camera.hasFramedData = true
                    }
                }
            }
            it.contentDescription = when {
                location?.position != null -> "Mapa con tu ubicación y círculo de precisión"
                location != null -> "Mapa. No hay una ubicación actual confirmada."
                else -> "Mapa del lugar seleccionado o del recorrido guardado"
            }
            it.invalidate()
        })
        if (onExpand != null) FilledTonalButton(onExpand,
            Modifier.align(Alignment.TopStart).padding(8.dp).heightIn(min = 48.dp)) {
            Icon(Icons.Default.OpenInFull, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Ampliar mapa")
        }
        val zoomControls: @Composable () -> Unit = {
            FilledTonalIconButton({ map.controller.setZoom(map.zoomLevelDouble + 1) }, Modifier.size(48.dp)) {
                Icon(Icons.Default.Add, "Acercar")
            }
            FilledTonalIconButton({ map.controller.setZoom(map.zoomLevelDouble - 1) }, Modifier.size(48.dp)) {
                Icon(Icons.Default.Remove, "Alejar")
            }
            if (positions.isNotEmpty()) FilledTonalIconButton({ camera.following = false; fit() }, Modifier.size(48.dp)) {
                Icon(Icons.Default.FitScreen, if (points.isEmpty()) "Mostrar lugares del mapa" else "Ver todo el recorrido")
            }
        }
        val zoomPosition = Modifier.align(Alignment.TopEnd).padding(8.dp)
        if (maxHeight < 250.dp) Row(zoomPosition, horizontalArrangement = Arrangement.spacedBy(4.dp)) { zoomControls() }
        else Column(zoomPosition, verticalArrangement = Arrangement.spacedBy(4.dp)) { zoomControls() }
        if (onLocate != null) FilledTonalButton({
            camera.following = true
            centerOnFix(true)
            onLocate()
        }, Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 52.dp).heightIn(min = 48.dp)) {
            Icon(Icons.Default.MyLocation, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Mi ubicación")
        }
        Surface(Modifier.align(Alignment.BottomStart), color = PaceColors.Surface.copy(alpha = .95f),
            shape = RoundedCornerShape(topEnd = 12.dp)) {
            TextButton({ link.openUri("https://www.openstreetmap.org/copyright") },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text("© OpenStreetMap contributors", style = MaterialTheme.typography.labelSmall, color = PaceColors.OnBackground)
            }
        }
    }
}
