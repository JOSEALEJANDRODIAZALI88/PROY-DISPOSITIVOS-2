package com.example.paceia.data

import android.content.ContentValues
import android.database.Cursor
import com.example.paceia.route.Pt

/** Acceso a datos locales. Métodos BLOQUEANTES: llamar siempre desde Bg.run. */
class Repository(private val db: PaceDb) {

    // ------------------------------------------------------------ actividades
    fun createActivity(type: String, startedAt: Long, routeId: Long?): Long {
        val cv = ContentValues().apply {
            put("type", type); put("started_at", startedAt); put("status", ActStatus.ACTIVE)
            if (routeId != null) put("route_id", routeId)
        }
        return db.writableDatabase.insertOrThrow("activities", null, cv)
    }

    fun finishActivity(id: Long, endedAt: Long, durationSec: Long, distanceM: Double, repetitions: Int, status: String) {
        val cv = ContentValues().apply {
            put("ended_at", endedAt); put("duration_s", durationSec); put("distance_m", distanceM)
            put("repetitions", repetitions); put("status", status)
        }
        db.writableDatabase.update("activities", cv, "id=?", arrayOf(id.toString()))
    }

    fun updateRepetitions(id: Long, repetitions: Int) {
        val cv = ContentValues().apply { put("repetitions", repetitions) }
        db.writableDatabase.update("activities", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteActivity(id: Long) {
        db.writableDatabase.delete("activities", "id=?", arrayOf(id.toString())) // CASCADE: pulso y GPS
    }

    fun activities(limit: Int): List<ActivityRecord> = queryActivities("1=1", null, "started_at DESC", limit)

    fun allActivities(): List<ActivityRecord> = queryActivities("1=1", null, "started_at ASC", null)

    fun activity(id: Long): ActivityRecord? = queryActivities("id=?", arrayOf(id.toString()), "id", 1).firstOrNull()

    /** Actividades que quedaron "ACTIVE" porque la app se cerró: se marcan como interrumpidas. */
    fun recoverInterrupted() {
        val w = db.writableDatabase
        for (a in queryActivities("status=?", arrayOf(ActStatus.ACTIVE), "id", null)) {
            val lastTrack = scalarLong("SELECT MAX(ts) FROM track_points WHERE activity_id=?", a.id)
            val lastHr = scalarLong("SELECT MAX(ts) FROM hr_samples WHERE activity_id=?", a.id)
            val end = maxOf(a.startedAt, lastTrack ?: 0L, lastHr ?: 0L)
            val dist = trackFor(a.id).let { pts ->
                var d = 0.0
                for (i in 1 until pts.size) d += com.example.paceia.route.GeoMath.haversine(pts[i - 1].lat, pts[i - 1].lon, pts[i].lat, pts[i].lon)
                d
            }
            val cv = ContentValues().apply {
                put("ended_at", end); put("duration_s", (end - a.startedAt) / 1000); put("distance_m", dist)
                put("status", ActStatus.INTERRUPTED)
            }
            w.update("activities", cv, "id=?", arrayOf(a.id.toString()))
        }
    }

    private fun scalarLong(sql: String, id: Long): Long? =
        db.readableDatabase.rawQuery(sql, arrayOf(id.toString())).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }

    private fun queryActivities(where: String, args: Array<String>?, order: String, limit: Int?): List<ActivityRecord> {
        val out = ArrayList<ActivityRecord>()
        db.readableDatabase.query("activities", null, where, args, null, null, order, limit?.toString()).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ActivityRecord(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        type = c.getString(c.getColumnIndexOrThrow("type")),
                        startedAt = c.getLong(c.getColumnIndexOrThrow("started_at")),
                        endedAt = c.longOrNull("ended_at"),
                        durationSec = c.getLong(c.getColumnIndexOrThrow("duration_s")),
                        distanceM = c.getDouble(c.getColumnIndexOrThrow("distance_m")),
                        routeId = c.longOrNull("route_id"),
                        repetitions = c.getInt(c.getColumnIndexOrThrow("repetitions")),
                        status = c.getString(c.getColumnIndexOrThrow("status"))
                    )
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------ pulso
    fun addHr(activityId: Long?, bpm: Int, ts: Long, source: String, deviceId: String?, quality: String): Long {
        val cv = ContentValues().apply {
            if (activityId != null) put("activity_id", activityId)
            put("bpm", bpm); put("ts", ts); put("source", source); put("quality", quality)
            if (deviceId != null) put("device_id", deviceId)
        }
        return db.writableDatabase.insertOrThrow("hr_samples", null, cv)
    }

    fun recentHr(limit: Int): List<HrSample> = queryHr("1=1", null, "ts DESC", limit)

    fun allHr(): List<HrSample> = queryHr("1=1", null, "ts ASC", null)

    private fun queryHr(where: String, args: Array<String>?, order: String, limit: Int?): List<HrSample> {
        val out = ArrayList<HrSample>()
        db.readableDatabase.query("hr_samples", null, where, args, null, null, order, limit?.toString()).use { c ->
            while (c.moveToNext()) {
                out.add(
                    HrSample(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        activityId = c.longOrNull("activity_id"),
                        bpm = c.getInt(c.getColumnIndexOrThrow("bpm")),
                        timestamp = c.getLong(c.getColumnIndexOrThrow("ts")),
                        source = c.getString(c.getColumnIndexOrThrow("source")),
                        deviceId = c.getString(c.getColumnIndexOrThrow("device_id")),
                        quality = c.getString(c.getColumnIndexOrThrow("quality"))
                    )
                )
            }
        }
        return out
    }

    // -------------------------------------------------------------------- GPS
    fun addTrackPoint(activityId: Long, p: TrackPoint) {
        val cv = ContentValues().apply {
            put("activity_id", activityId); put("lat", p.lat); put("lon", p.lon)
            put("ts", p.ts); put("accuracy", p.accuracy.toDouble())
        }
        db.writableDatabase.insertOrThrow("track_points", null, cv)
    }

    fun trackFor(activityId: Long): List<TrackPoint> {
        val out = ArrayList<TrackPoint>()
        db.readableDatabase.query(
            "track_points", null, "activity_id=?", arrayOf(activityId.toString()), null, null, "ts ASC"
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    TrackPoint(
                        c.getDouble(c.getColumnIndexOrThrow("lat")), c.getDouble(c.getColumnIndexOrThrow("lon")),
                        c.getLong(c.getColumnIndexOrThrow("ts")), c.getDouble(c.getColumnIndexOrThrow("accuracy")).toFloat()
                    )
                )
            }
        }
        return out
    }

    // --------------------------------------------------------------- recorridos
    fun saveRoute(r: RouteRecord): Long {
        val cv = ContentValues().apply {
            put("name", r.name); put("shape", r.shape); put("closed", if (r.closed) 1 else 0)
            put("points", encodePoints(r.points)); put("target_km", r.targetKm)
            put("rotation_deg", r.rotationDeg); put("offset_east", r.offsetEastM); put("offset_north", r.offsetNorthM)
            put("published", if (r.published) 1 else 0); put("created_at", r.createdAt)
        }
        return db.writableDatabase.insertOrThrow("routes", null, cv)
    }

    fun routes(): List<RouteRecord> = queryRoutes("1=1", null)

    fun route(id: Long): RouteRecord? = queryRoutes("id=?", arrayOf(id.toString())).firstOrNull()

    fun deleteRoute(id: Long) {
        db.writableDatabase.delete("routes", "id=?", arrayOf(id.toString())) // SET NULL en actividades
    }

    fun setPublished(id: Long, published: Boolean) {
        val cv = ContentValues().apply { put("published", if (published) 1 else 0) }
        db.writableDatabase.update("routes", cv, "id=?", arrayOf(id.toString()))
    }

    fun repetitionsForRoute(routeId: Long): Int =
        db.readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(repetitions),0) FROM activities WHERE route_id=? AND status!=?",
            arrayOf(routeId.toString(), ActStatus.ACTIVE)
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun queryRoutes(where: String, args: Array<String>?): List<RouteRecord> {
        val out = ArrayList<RouteRecord>()
        db.readableDatabase.query("routes", null, where, args, null, null, "created_at DESC").use { c ->
            while (c.moveToNext()) {
                out.add(
                    RouteRecord(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        shape = c.getString(c.getColumnIndexOrThrow("shape")),
                        closed = c.getInt(c.getColumnIndexOrThrow("closed")) == 1,
                        points = decodePoints(c.getString(c.getColumnIndexOrThrow("points"))),
                        targetKm = c.getDouble(c.getColumnIndexOrThrow("target_km")),
                        rotationDeg = c.getDouble(c.getColumnIndexOrThrow("rotation_deg")),
                        offsetEastM = c.getDouble(c.getColumnIndexOrThrow("offset_east")),
                        offsetNorthM = c.getDouble(c.getColumnIndexOrThrow("offset_north")),
                        published = c.getInt(c.getColumnIndexOrThrow("published")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return out
    }

    companion object {
        fun encodePoints(p: List<Pt>): String = p.joinToString(";") { "${it.x},${it.y}" }

        fun decodePoints(s: String): List<Pt> =
            if (s.isBlank()) emptyList() else s.split(";").mapNotNull {
                val parts = it.split(",")
                val x = parts.getOrNull(0)?.toDoubleOrNull()
                val y = parts.getOrNull(1)?.toDoubleOrNull()
                if (x != null && y != null) Pt(x, y) else null
            }
    }
}

private fun Cursor.longOrNull(col: String): Long? {
    val i = getColumnIndexOrThrow(col)
    return if (isNull(i)) null else getLong(i)
}
