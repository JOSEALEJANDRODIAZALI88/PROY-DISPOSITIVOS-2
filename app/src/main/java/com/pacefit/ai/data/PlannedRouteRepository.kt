package com.pacefit.ai.data

import com.pacefit.ai.route.Pt
import com.pacefit.ai.route.RouteTransform
import kotlinx.coroutines.flow.Flow

class PlannedRouteRepository(
    private val database: HealthDatabase,
    private val local: LocalRepository,
) {
    val routes: Flow<List<PlannedRouteEntity>> = database.plannedRouteDao().observeAll()

    suspend fun save(
        name: String,
        shapeName: String,
        points: List<Pt>,
        closed: Boolean,
        transform: RouteTransform,
        repetitions: Int,
    ): Long = local.access {
        database.plannedRouteDao().add(
            PlannedRouteEntity(
                name = name,
                shapeName = shapeName,
                closed = closed,
                pointsJson = encode(points),
                targetKm = transform.targetKm,
                rotationDeg = transform.rotationDeg,
                offsetEastM = transform.offsetEastM,
                offsetNorthM = transform.offsetNorthM,
                repetitions = repetitions.coerceIn(1, 20),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun delete(id: Long) = local.access { database.plannedRouteDao().delete(id) }

    suspend fun deleteAll() = local.access { database.plannedRouteDao().deleteAll() }

    companion object {
        fun encode(points: List<Pt>): String = points.joinToString(";") { "${it.x},${it.y}" }

        fun decode(raw: String): List<Pt> = raw.split(';').mapNotNull { part ->
            val values = part.split(',')
            if (values.size != 2) return@mapNotNull null
            val x = values[0].toDoubleOrNull() ?: return@mapNotNull null
            val y = values[1].toDoubleOrNull() ?: return@mapNotNull null
            if (x.isFinite() && y.isFinite()) Pt(x, y) else null
        }
    }
}
