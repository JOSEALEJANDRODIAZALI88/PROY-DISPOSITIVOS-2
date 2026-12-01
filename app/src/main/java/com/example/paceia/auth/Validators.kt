package com.example.paceia.auth

object Validators {
    private val EMAIL = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    /** Devuelve null si es válido, o el mensaje de error. */
    fun email(v: String): String? = when {
        v.isBlank() -> "Introduce tu correo."
        !EMAIL.matches(v.trim()) -> "El correo no tiene un formato válido."
        else -> null
    }

    fun password(v: String): String? = when {
        v.isEmpty() -> "Introduce una contraseña."
        v.length < 8 -> "La contraseña debe tener al menos 8 caracteres."
        v.none { it.isLetter() } || v.none { it.isDigit() } -> "Usa letras y números en la contraseña."
        else -> null
    }

    fun displayName(v: String): String? {
        val t = v.trim()
        return when {
            t.length < 2 -> "El nombre visible debe tener al menos 2 caracteres."
            t.length > 40 -> "El nombre visible admite como máximo 40 caracteres."
            else -> null
        }
    }

    fun avatarUrl(v: String): Boolean = v.isBlank() || v.startsWith("https://")
}
