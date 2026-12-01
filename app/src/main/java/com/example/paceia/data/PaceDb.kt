package com.example.paceia.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Base de datos LOCAL. Aquí viven actividades, pulso, GPS y recorridos: nunca se sincroniza con Supabase. */
class PaceDb(ctx: Context) : SQLiteOpenHelper(ctx, "paceia.db", null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE routes(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL, shape TEXT NOT NULL, closed INTEGER NOT NULL,
                points TEXT NOT NULL, target_km REAL NOT NULL, rotation_deg REAL NOT NULL,
                offset_east REAL NOT NULL, offset_north REAL NOT NULL,
                published INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE activities(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL, started_at INTEGER NOT NULL, ended_at INTEGER,
                duration_s INTEGER NOT NULL DEFAULT 0, distance_m REAL NOT NULL DEFAULT 0,
                route_id INTEGER REFERENCES routes(id) ON DELETE SET NULL,
                repetitions INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE hr_samples(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                activity_id INTEGER REFERENCES activities(id) ON DELETE CASCADE,
                bpm INTEGER NOT NULL, ts INTEGER NOT NULL, source TEXT NOT NULL,
                device_id TEXT, quality TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE track_points(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                activity_id INTEGER NOT NULL REFERENCES activities(id) ON DELETE CASCADE,
                lat REAL NOT NULL, lon REAL NOT NULL, ts INTEGER NOT NULL, accuracy REAL NOT NULL)"""
        )
        db.execSQL("CREATE INDEX idx_hr_activity ON hr_samples(activity_id)")
        db.execSQL("CREATE INDEX idx_track_activity ON track_points(activity_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Versión 1: sin migraciones todavía.
    }
}
