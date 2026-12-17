package com.example.escueladecarabineros.datos

import org.json.JSONObject
class UsuarioRemoto : UsuarioAcceso {

    override suspend fun registrar(nombre: String, email: String, contra: String, rol: String) {
        Supabase.registrar(email.trim(), contra, nombre.trim(), rol)
    }

    override suspend fun iniciarSesion(email: String, contra: String): Usuario {
        val authId = Supabase.iniciarSesion(email.trim(), contra)
        try {
            val filas = Supabase.obtener("perfiles", "auth_id=eq.$authId&select=*")
            if (filas.length() == 0) {
                throw ErrorServidor("Tu cuenta no tiene perfil. Revisa que ejecutaste supabase/schema.sql completo")
            }
            return aUsuario(filas.getJSONObject(0))
        } catch (e: Exception) {
            Supabase.descartarTokens()
            throw e
        }
    }

    override suspend fun buscarPorId(id: Int): Usuario? {
        val filas = Supabase.obtener("perfiles", "id=eq.$id&select=*")
        return if (filas.length() == 0) null else aUsuario(filas.getJSONObject(0))
    }

    override suspend fun listarPorRol(rol: String): List<Usuario> {
        return Supabase.obtener("perfiles", "rol=eq.$rol&select=*&order=nombre")
            .aLista { aUsuario(it) }
    }

    override suspend fun actualizarUltimoIngreso(id: Int, fecha: Long) {
        Supabase.rpc("actualizar_ultimo_ingreso")
    }

    private fun aUsuario(j: JSONObject): Usuario {
        return Usuario(
            id = j.entero("id"),
            nombre = j.texto("nombre"),
            rol = j.texto("rol"),
            ultimoIngreso = j.largo("ultimo_ingreso")
        )
    }
}
