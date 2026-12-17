package com.example.escueladecarabineros.datos

object SupabaseConfig {
    const val URL = "https://nmllvdbjjurzxffsqpvc.supabase.co"
    const val CLAVE_PUBLICA = "sb_publishable_Qy0UJInB0_xYzszI0S-j3A_MAH50-vu"

    const val BUCKET = "materiales"

    fun estaConfigurado(): Boolean {
        return !URL.contains("TU-PROYECTO") && !CLAVE_PUBLICA.startsWith("TU_")
    }
}
