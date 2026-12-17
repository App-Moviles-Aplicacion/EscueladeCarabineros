package com.example.escueladecarabineros.datos

interface UsuarioAcceso {
    suspend fun registrar(nombre: String, email: String, contra: String, rol: String)

    suspend fun iniciarSesion(email: String, contra: String): Usuario

    suspend fun buscarPorId(id: Int): Usuario?

    suspend fun listarPorRol(rol: String): List<Usuario>

    suspend fun actualizarUltimoIngreso(id: Int, fecha: Long)
}
