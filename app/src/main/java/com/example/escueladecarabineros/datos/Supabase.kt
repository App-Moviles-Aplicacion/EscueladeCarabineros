package com.example.escueladecarabineros.datos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ErrorServidor(
    mensaje: String,
    val sinConexion: Boolean = false,
    val noAutorizado: Boolean = false
) : Exception(mensaje)

fun JSONObject.texto(clave: String): String = if (isNull(clave)) "" else getString(clave)
fun JSONObject.entero(clave: String): Int = if (isNull(clave)) 0 else getInt(clave)
fun JSONObject.largo(clave: String): Long = if (isNull(clave)) 0L else getLong(clave)
fun JSONObject.logico(clave: String): Boolean = !isNull(clave) && getBoolean(clave)

fun <T> JSONArray.aLista(convertir: (JSONObject) -> T): List<T> {
    val lista = ArrayList<T>()
    for (i in 0 until length()) {
        lista.add(convertir(getJSONObject(i)))
    }
    return lista
}

object Supabase {

    private class Respuesta(val codigo: Int, val cuerpo: String)

    private var sesion: SesionManager? = null
    private val candado = Mutex()

    fun iniciar(sesionManager: SesionManager) {
        sesion = sesionManager
    }

    suspend fun registrar(email: String, contra: String, nombre: String, rol: String) {
        val cuerpo = JSONObject()
            .put("email", email)
            .put("password", contra)
            .put("data", JSONObject().put("nombre", nombre).put("rol", rol))
        llamar("POST", "/auth/v1/signup", cuerpo.toString(), conToken = false)
    }

    suspend fun iniciarSesion(email: String, contra: String): String {
        val cuerpo = JSONObject().put("email", email).put("password", contra)
        val r = llamar("POST", "/auth/v1/token?grant_type=password", cuerpo.toString(), conToken = false)
        val json = JSONObject(r.cuerpo)
        guardarTokens(json)
        return json.getJSONObject("user").getString("id")
    }

    fun descartarTokens() {
        sesion?.limpiarTokens()
    }

    private fun guardarTokens(json: JSONObject) {
        val s = sesion ?: return
        val expira = if (json.has("expires_at")) {
            json.getLong("expires_at")
        } else {
            ahora() + json.optLong("expires_in", 3600L)
        }
        s.guardarTokens(json.getString("access_token"), json.getString("refresh_token"), expira)
    }

    private fun ahora(): Long = System.currentTimeMillis() / 1000

    private suspend fun tokenValido(): String? {
        val s = sesion ?: return null
        if (s.accessToken.isEmpty()) return null
        if (ahora() < s.expiraEn - 60) return s.accessToken

        return candado.withLock {
            if (ahora() < s.expiraEn - 60) {
                s.accessToken
            } else {
                val cuerpo = JSONObject().put("refresh_token", s.refreshToken).toString()
                val r = withContext(Dispatchers.IO) {
                    peticion(
                        "POST",
                        "/auth/v1/token?grant_type=refresh_token",
                        cuerpo.toByteArray(Charsets.UTF_8),
                        null,
                        emptyMap()
                    )
                }
                if (r.codigo !in 200..299) {
                    throw ErrorServidor("Tu sesión expiró. Vuelve a iniciar sesión", noAutorizado = true)
                }
                guardarTokens(JSONObject(r.cuerpo))
                s.accessToken
            }
        }
    }

    suspend fun obtener(tabla: String, consulta: String = "select=*"): JSONArray {
        val r = llamar("GET", "/rest/v1/$tabla?$consulta")
        return if (r.cuerpo.isBlank()) JSONArray() else JSONArray(r.cuerpo)
    }

    suspend fun insertar(
        tabla: String,
        datos: JSONObject,
        ignorarDuplicados: Boolean = false,
        conflicto: String = ""
    ): JSONArray {
        var ruta = "/rest/v1/$tabla"
        if (conflicto.isNotEmpty()) ruta += "?on_conflict=$conflicto"
        var prefer = "return=representation"
        if (ignorarDuplicados) prefer += ",resolution=ignore-duplicates"
        val r = llamar("POST", ruta, datos.toString(), extra = mapOf("Prefer" to prefer))
        return if (r.cuerpo.isBlank()) JSONArray() else JSONArray(r.cuerpo)
    }

    suspend fun borrar(tabla: String, filtro: String) {
        llamar("DELETE", "/rest/v1/$tabla?$filtro")
    }

    suspend fun rpc(nombre: String, argumentos: JSONObject = JSONObject()) {
        llamar("POST", "/rest/v1/rpc/$nombre", argumentos.toString())
    }

    suspend fun subirArchivo(rutaRemota: String, archivo: File, tipoMime: String) {
        verificarConfig()
        val token = tokenValido() ?: throw ErrorServidor("Debes iniciar sesión", noAutorizado = true)
        withContext(Dispatchers.IO) {
            var con: HttpURLConnection? = null
            try {
                val c = conexion("POST", "/storage/v1/object/${SupabaseConfig.BUCKET}/$rutaRemota", token)
                con = c
                c.doOutput = true
                c.setRequestProperty("Content-Type", tipoMime)
                c.setFixedLengthStreamingMode(archivo.length())
                archivo.inputStream().use { entrada ->
                    c.outputStream.use { salida -> entrada.copyTo(salida) }
                }
                val codigo = c.responseCode
                if (codigo !in 200..299) {
                    val texto = c.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    throw errorDe(Respuesta(codigo, texto))
                }
            } catch (e: IOException) {
                throw ErrorServidor("Sin conexión con el servidor. Revisa tu internet.", sinConexion = true)
            } finally {
                con?.disconnect()
            }
        }
    }

    suspend fun bajarArchivo(rutaRemota: String, destino: File) {
        verificarConfig()
        val token = tokenValido() ?: throw ErrorServidor("Debes iniciar sesión", noAutorizado = true)
        withContext(Dispatchers.IO) {
            var con: HttpURLConnection? = null
            try {
                val c = conexion(
                    "GET",
                    "/storage/v1/object/authenticated/${SupabaseConfig.BUCKET}/$rutaRemota",
                    token
                )
                con = c
                val codigo = c.responseCode
                if (codigo !in 200..299) {
                    val texto = c.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    throw errorDe(Respuesta(codigo, texto))
                }
                c.inputStream.use { entrada ->
                    destino.outputStream().use { salida -> entrada.copyTo(salida) }
                }
            } catch (e: IOException) {
                throw ErrorServidor("Sin conexión con el servidor. Revisa tu internet.", sinConexion = true)
            } finally {
                con?.disconnect()
            }
        }
    }

    private fun verificarConfig() {
        if (!SupabaseConfig.estaConfigurado()) {
            throw ErrorServidor("Falta configurar Supabase: pega tu URL y tu clave en SupabaseConfig.kt")
        }
    }

    private fun conexion(metodo: String, ruta: String, token: String?): HttpURLConnection {
        val con = URL(SupabaseConfig.URL + ruta).openConnection() as HttpURLConnection
        con.requestMethod = metodo
        con.connectTimeout = 15000
        con.readTimeout = 30000
        con.setRequestProperty("apikey", SupabaseConfig.CLAVE_PUBLICA)
        if (token != null) con.setRequestProperty("Authorization", "Bearer $token")
        con.setRequestProperty("Accept", "application/json")
        return con
    }

    private suspend fun llamar(
        metodo: String,
        ruta: String,
        cuerpo: String? = null,
        conToken: Boolean = true,
        extra: Map<String, String> = emptyMap()
    ): Respuesta {
        verificarConfig()
        val token = if (conToken) tokenValido() else null
        val bytes = cuerpo?.toByteArray(Charsets.UTF_8)
        val r = withContext(Dispatchers.IO) { peticion(metodo, ruta, bytes, token, extra) }
        if (r.codigo !in 200..299) throw errorDe(r)
        return r
    }

    private fun peticion(
        metodo: String,
        ruta: String,
        cuerpo: ByteArray?,
        token: String?,
        extra: Map<String, String>
    ): Respuesta {
        var con: HttpURLConnection? = null
        try {
            val c = conexion(metodo, ruta, token)
            con = c
            for ((clave, valor) in extra) {
                c.setRequestProperty(clave, valor)
            }
            if (cuerpo != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(cuerpo) }
            }
            val codigo = c.responseCode
            val flujo = if (codigo in 200..299) c.inputStream else c.errorStream
            val texto = flujo?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return Respuesta(codigo, texto)
        } catch (e: IOException) {
            throw ErrorServidor("Sin conexión con el servidor. Revisa tu internet.", sinConexion = true)
        } finally {
            con?.disconnect()
        }
    }

    private fun errorDe(r: Respuesta): ErrorServidor {
        var detalle = ""
        try {
            val json = JSONObject(r.cuerpo)
            detalle = json.texto("msg")
            if (detalle.isEmpty()) detalle = json.texto("message")
            if (detalle.isEmpty()) detalle = json.texto("error_description")
            if (detalle.isEmpty()) detalle = json.texto("error")
        } catch (e: Exception) {

        }
        val d = detalle.lowercase()
        val mensaje = when {
            d.contains("invalid login credentials") -> "Correo o contraseña incorrectos"
            d.contains("email not confirmed") ->
                "Falta confirmar el correo. Desactiva \"Confirm email\" en Supabase (Authentication > Providers > Email)"
            d.contains("already registered") || d.contains("already been registered") ->
                "Ese correo ya está registrado"
            d.contains("password") && d.contains("character") -> "La contraseña es demasiado corta"
            d.contains("rate limit") -> "Demasiados intentos. Espera un momento e inténtalo de nuevo"
            d.contains("row-level security") || d.contains("permission denied") ->
                "No tienes permiso para realizar esta acción"
            d.contains("invalid api key") || d.contains("no api key") ->
                "La clave de Supabase no es válida. Revisa SupabaseConfig.kt"
            r.codigo == 401 -> "Tu sesión no es válida. Vuelve a iniciar sesión"
            detalle.isNotEmpty() -> detalle
            else -> "El servidor respondió con el código ${r.codigo}"
        }
        return ErrorServidor(mensaje, noAutorizado = r.codigo == 401)
    }
}
