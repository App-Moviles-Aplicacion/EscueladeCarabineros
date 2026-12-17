package com.example.escueladecarabineros.datos

import android.content.Context
import android.content.SharedPreferences

/** Guarda quién tiene la sesión iniciada para que no se pierda al rotar o reabrir la app. */
class SesionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("sesion_escuela", Context.MODE_PRIVATE)

    val usuarioId: Int get() = prefs.getInt(CLAVE_ID, 0)
    val nombre: String get() = prefs.getString(CLAVE_NOMBRE, "") ?: ""
    val rol: String get() = prefs.getString(CLAVE_ROL, "") ?: ""

    // Tokens de Supabase (se renuevan solos antes de vencer)
    val accessToken: String get() = prefs.getString(CLAVE_ACCESS, "") ?: ""
    val refreshToken: String get() = prefs.getString(CLAVE_REFRESH, "") ?: ""
    val expiraEn: Long get() = prefs.getLong(CLAVE_EXPIRA, 0L)

    fun guardarTokens(access: String, refresh: String, expiraEnSegundos: Long) {
        prefs.edit()
            .putString(CLAVE_ACCESS, access)
            .putString(CLAVE_REFRESH, refresh)
            .putLong(CLAVE_EXPIRA, expiraEnSegundos)
            .apply()
    }

    fun limpiarTokens() {
        prefs.edit()
            .remove(CLAVE_ACCESS)
            .remove(CLAVE_REFRESH)
            .remove(CLAVE_EXPIRA)
            .apply()
    }

    fun hayUsuario(): Boolean = usuarioId != 0 && rol.isNotEmpty()

    fun iniciar(usuario: Usuario) {
        prefs.edit()
            .putInt(CLAVE_ID, usuario.id)
            .putString(CLAVE_NOMBRE, usuario.nombre)
            .putString(CLAVE_ROL, usuario.rol)
            .apply()
    }

    fun cerrar() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val CLAVE_ID = "usuario_id"
        const val CLAVE_NOMBRE = "usuario_nombre"
        const val CLAVE_ROL = "usuario_rol"
        const val CLAVE_ACCESS = "token_acceso"
        const val CLAVE_REFRESH = "token_refresco"
        const val CLAVE_EXPIRA = "token_expira"
    }
}
