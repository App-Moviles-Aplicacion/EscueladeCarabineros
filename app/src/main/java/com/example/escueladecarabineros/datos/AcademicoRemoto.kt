package com.example.escueladecarabineros.datos

import org.json.JSONObject

/**
 * Datos académicos guardados en Supabase.
 * Las descargas son la excepción: se guardan en Room (en el teléfono) para poder verlas sin internet.
 */
class AcademicoRemoto(private val descargas: DescargaDao) : AcademicoAcceso {

    // ---------------- Asignaturas, unidades y materiales ----------------

    override suspend fun listarAsignaturas(): List<Asignatura> {
        return Supabase.obtener("asignaturas", "select=*&order=nombre").aLista {
            Asignatura(id = it.entero("id"), codigo = it.texto("codigo"), nombre = it.texto("nombre"))
        }
    }

    override suspend fun listarUnidades(): List<Unidad> {
        return Supabase.obtener("unidades", "select=*&order=asignatura_id,numero").aLista {
            Unidad(
                id = it.entero("id"),
                asignaturaId = it.entero("asignatura_id"),
                numero = it.entero("numero"),
                nombre = it.texto("nombre")
            )
        }
    }

    override suspend fun listarMateriales(): List<Material> {
        return Supabase.obtener("materiales", "select=*&order=fecha").aLista {
            Material(
                id = it.entero("id"),
                unidadId = it.entero("unidad_id"),
                titulo = it.texto("titulo"),
                tipo = it.texto("tipo"),
                enlace = it.texto("enlace"),
                fecha = it.largo("fecha"),
                archivoNombre = it.texto("archivo_nombre"),
                archivoRuta = it.texto("archivo_ruta"),
                contenido = it.texto("contenido")
            )
        }
    }

    override suspend fun insertarMaterial(material: Material): Long {
        val datos = JSONObject()
            .put("unidad_id", material.unidadId)
            .put("titulo", material.titulo)
            .put("tipo", material.tipo)
            .put("enlace", material.enlace)
            .put("contenido", material.contenido)
            .put("archivo_nombre", material.archivoNombre)
            .put("archivo_ruta", material.archivoRuta)
        val filas = Supabase.insertar("materiales", datos)
        return if (filas.length() > 0) filas.getJSONObject(0).largo("id") else 0L
    }

    // ---------------- Progreso del estudiante ----------------

    override suspend fun marcarEstudiado(progreso: Progreso) {
        val datos = JSONObject()
            .put("usuario_id", progreso.usuarioId)
            .put("material_id", progreso.materialId)
        Supabase.insertar("progreso", datos, ignorarDuplicados = true, conflicto = "usuario_id,material_id")
    }

    override suspend fun desmarcarEstudiado(usuarioId: Int, materialId: Int) {
        Supabase.borrar("progreso", "usuario_id=eq.$usuarioId&material_id=eq.$materialId")
    }

    override suspend fun listarRevisados(usuarioId: Int): List<Int> {
        return Supabase.obtener("progreso", "select=material_id&usuario_id=eq.$usuarioId")
            .aLista { it.entero("material_id") }
    }

    // ---------------- Consultas sobre un material ----------------

    override suspend fun insertarConsulta(consulta: Consulta) {
        val datos = JSONObject()
            .put("asignatura_id", consulta.asignaturaId)
            .put("unidad_id", consulta.unidadId)
            .put("material_id", consulta.materialId)
            .put("material_titulo", consulta.materialTitulo)
            .put("contexto", consulta.contexto)
            .put("emisor_id", consulta.emisorId)
            .put("emisor_nombre", consulta.emisorNombre)
            .put("docente_id", consulta.docenteId)
            .put("asunto", consulta.asunto)
            .put("contenido", consulta.contenido)
        Supabase.insertar("consultas", datos)
    }

    override suspend fun consultasDe(usuarioId: Int): List<Consulta> {
        return Supabase.obtener("consultas", "select=*&emisor_id=eq.$usuarioId&order=fecha.desc")
            .aLista { aConsulta(it) }
    }

    override suspend fun consultasDeDocente(docenteId: Int): List<Consulta> {
        return Supabase.obtener("consultas", "select=*&docente_id=eq.$docenteId&order=fecha.desc")
            .aLista { aConsulta(it) }
    }

    // ---------------- Qué docente dicta cada asignatura ----------------

    override suspend fun listarAsignaturaDocentes(): List<AsignaturaDocente> {
        return Supabase.obtener("asignatura_docentes", "select=*").aLista {
            AsignaturaDocente(asignaturaId = it.entero("asignatura_id"), docenteId = it.entero("docente_id"))
        }
    }

    override suspend fun dictarAsignatura(asignaturaId: Int, docenteId: Int) {
        val datos = JSONObject().put("asignatura_id", asignaturaId).put("docente_id", docenteId)
        Supabase.insertar("asignatura_docentes", datos, ignorarDuplicados = true, conflicto = "asignatura_id,docente_id")
    }

    override suspend fun dejarDeDictarAsignatura(asignaturaId: Int, docenteId: Int) {
        Supabase.borrar("asignatura_docentes", "asignatura_id=eq.$asignaturaId&docente_id=eq.$docenteId")
    }

    override suspend fun responder(id: Int, respuesta: String, fecha: Long) {
        Supabase.rpc(
            "responder_consulta",
            JSONObject().put("p_id", id).put("p_respuesta", respuesta)
        )
    }

    override suspend fun marcarRespuestasVistas(usuarioId: Int) {
        Supabase.rpc("marcar_respuestas_vistas")
    }

    private fun aConsulta(j: JSONObject): Consulta {
        return Consulta(
            id = j.entero("id"),
            asignaturaId = j.entero("asignatura_id"),
            unidadId = j.entero("unidad_id"),
            materialId = j.entero("material_id"),
            materialTitulo = j.texto("material_titulo"),
            contexto = j.texto("contexto"),
            emisorId = j.entero("emisor_id"),
            emisorNombre = j.texto("emisor_nombre"),
            asunto = j.texto("asunto"),
            contenido = j.texto("contenido"),
            fecha = j.largo("fecha"),
            respuesta = j.texto("respuesta"),
            fechaRespuesta = j.largo("fecha_respuesta"),
            respuestaVista = j.logico("respuesta_vista"),
            docenteId = j.entero("docente_id")
        )
    }

    // ---------------- Descargas: locales (Room) ----------------

    override suspend fun insertarDescarga(descarga: Descarga): Long = descargas.insertarDescarga(descarga)

    override suspend fun listarDescargas(usuarioId: Int): List<Descarga> = descargas.listarDescargas(usuarioId)

    override suspend fun eliminarDescarga(usuarioId: Int, materialId: Int) {
        descargas.eliminarDescarga(usuarioId, materialId)
    }

    // ---------------- Mensajes ----------------

    override suspend fun insertarMensaje(mensaje: Mensaje): Long {
        val datos = JSONObject()
            .put("estudiante_id", mensaje.estudianteId)
            .put("docente_id", mensaje.docenteId)
            .put("emisor_id", mensaje.emisorId)
            .put("emisor_nombre", mensaje.emisorNombre)
            .put("contenido", mensaje.contenido)
        val filas = Supabase.insertar("mensajes", datos)
        return if (filas.length() > 0) filas.getJSONObject(0).largo("id") else 0L
    }

    override suspend fun mensajesDeUsuario(usuarioId: Int): List<Mensaje> {
        // La base de datos (RLS) ya entrega solo las conversaciones donde participa este usuario
        return Supabase.obtener("mensajes", "select=*&order=fecha").aLista {
            Mensaje(
                id = it.entero("id"),
                estudianteId = it.entero("estudiante_id"),
                docenteId = it.entero("docente_id"),
                emisorId = it.entero("emisor_id"),
                emisorNombre = it.texto("emisor_nombre"),
                contenido = it.texto("contenido"),
                fecha = it.largo("fecha"),
                leido = it.logico("leido")
            )
        }
    }

    override suspend fun marcarMensajesLeidos(estudianteId: Int, docenteId: Int, lectorId: Int) {
        Supabase.rpc(
            "marcar_mensajes_leidos",
            JSONObject().put("p_estudiante", estudianteId).put("p_docente", docenteId)
        )
    }
}
