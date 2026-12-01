package com.pacefit.ai.data.local

import com.google.gson.Gson
import com.pacefit.ai.database.SampleRouteEntity
import com.pacefit.ai.domain.model.MovementType
import com.pacefit.ai.domain.model.SampleRoute
import com.pacefit.ai.domain.model.TrackPoint

/**
 * Rutas de prueba precargadas para PF-004.
 * Coordenadas y altitudes son datos de demostración en la zona de La Paz;
 * no representan mediciones GPS reales de un recorrido específico.
 */
object SampleRoutes {

    private val gson = Gson()

    // Ruta plana (~2 km, casi sin desnivel)
    private val flatPoints = listOf(
        TrackPoint(-16.5000, -68.1500, 3600.0, 5.0),
        TrackPoint(-16.5010, -68.1490, 3601.0, 5.0),
        TrackPoint(-16.5020, -68.1480, 3600.0, 6.0),
        TrackPoint(-16.5030, -68.1470, 3602.0, 5.0),
        TrackPoint(-16.5040, -68.1460, 3601.0, 5.0),
        TrackPoint(-16.5050, -68.1450, 3600.0, 5.0)
    )

    // Ruta con subida significativa (~1.5 km, +180 m)
    private val uphillPoints = listOf(
        TrackPoint(-16.5000, -68.1500, 3600.0, 5.0),
        TrackPoint(-16.5015, -68.1490, 3630.0, 6.0),
        TrackPoint(-16.5030, -68.1480, 3665.0, 5.0),
        TrackPoint(-16.5045, -68.1470, 3700.0, 7.0),
        TrackPoint(-16.5060, -68.1460, 3740.0, 5.0),
        TrackPoint(-16.5075, -68.1450, 3780.0, 5.0)
    )

    // Ruta con bajada
    private val downhillPoints = listOf(
        TrackPoint(-16.5000, -68.1500, 3800.0, 5.0),
        TrackPoint(-16.5015, -68.1490, 3760.0, 5.0),
        TrackPoint(-16.5030, -68.1480, 3720.0, 6.0),
        TrackPoint(-16.5045, -68.1470, 3680.0, 5.0),
        TrackPoint(-16.5060, -68.1460, 3640.0, 5.0),
        TrackPoint(-16.5075, -68.1450, 3600.0, 5.0)
    )

    // Ruta mixta con pendiente cercana al límite
    private val steepPoints = listOf(
        TrackPoint(-16.5000, -68.1500, 3600.0, 5.0),
        TrackPoint(-16.5005, -68.1495, 3650.0, 8.0),
        TrackPoint(-16.5010, -68.1490, 3720.0, 6.0),
        TrackPoint(-16.5015, -68.1485, 3800.0, 5.0)
    )

    val routes: List<SampleRoute> = listOf(
        SampleRoute(
            id = "flat_demo",
            name = "Ruta plana (demo)",
            description = "Recorrido casi horizontal para comparar esfuerzo basal.",
            points = flatPoints,
            movementType = MovementType.WALKING
        ),
        SampleRoute(
            id = "uphill_demo",
            name = "Subida La Paz (demo)",
            description = "Subida con desnivel positivo notable. Debe mostrar mayor energía que la ruta plana.",
            points = uphillPoints,
            movementType = MovementType.WALKING
        ),
        SampleRoute(
            id = "downhill_demo",
            name = "Bajada (demo)",
            description = "Descenso. Pendiente negativa; Tobler y Minetti aplican el modelo de pendiente.",
            points = downhillPoints,
            movementType = MovementType.WALKING
        ),
        SampleRoute(
            id = "steep_demo",
            name = "Pendiente fuerte (demo)",
            description = "Tramos con pendiente cercana o superior al límite validado ±0,45.",
            points = steepPoints,
            movementType = MovementType.WALKING
        )
    )

    fun allEntities(): List<SampleRouteEntity> = routes.map {
        SampleRouteEntity(
            id = it.id,
            name = it.name,
            description = it.description,
            pointsJson = gson.toJson(it.points),
            movementType = it.movementType.name
        )
    }

    fun parsePoints(json: String): List<TrackPoint> {
        return try {
            gson.fromJson(json, Array<TrackPoint>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
