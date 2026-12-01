package com.example.paceia.auth

import com.example.paceia.BuildConfig

/**
 * Configuración PÚBLICA del cliente (URL + clave anon), tomada de local.properties o variables de entorno
 * al compilar. Nunca pongas aquí la clave service_role: la seguridad real la dan las políticas RLS.
 */
object SupabaseConfig {
    val url: String get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY
    val isConfigured: Boolean get() = url.startsWith("https://") && anonKey.isNotBlank()
}

object AiConfig {
    val endpoint: String get() = BuildConfig.AI_ENDPOINT
    val isConfigured: Boolean get() = endpoint.startsWith("https://")
}
