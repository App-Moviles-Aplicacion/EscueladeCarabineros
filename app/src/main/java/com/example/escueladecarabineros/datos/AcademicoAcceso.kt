package com.example.escueladecarabineros.datos

interface AcademicoAcceso {

    suspend fun insertarMaterial(material: Material): Long

    suspend fun listarAsignaturas(): List<Asignatura>

    suspend fun listarUnidades(): List<Unidad>

    suspend fun listarMateriales(): List<Material>

    suspend fun marcarEstudiado(progreso: Progreso)

    suspend fun desmarcarEstudiado(usuarioId: Int, materialId: Int)

    suspend fun listarRevisados(usuarioId: Int): List<Int>

    suspend fun insertarConsulta(consulta: Consulta)

    suspend fun consultasDe(usuarioId: Int): List<Consulta>

    /** Solo las consultas dirigidas a este docente. */
    suspend fun consultasDeDocente(docenteId: Int): List<Consulta>

    // ---------- Qué docente dicta cada asignatura ----------
    suspend fun listarAsignaturaDocentes(): List<AsignaturaDocente>

    suspend fun dictarAsignatura(asignaturaId: Int, docenteId: Int)

    suspend fun dejarDeDictarAsignatura(asignaturaId: Int, docenteId: Int)

    suspend fun responder(id: Int, respuesta: String, fecha: Long)

    suspend fun marcarRespuestasVistas(usuarioId: Int)

    // ---------- Descargas (se guardan solo en este teléfono: sirven sin conexión) ----------
    suspend fun insertarDescarga(descarga: Descarga): Long

    suspend fun listarDescargas(usuarioId: Int): List<Descarga>

    suspend fun eliminarDescarga(usuarioId: Int, materialId: Int)

    // ---------- Mensajes directos docente <-> estudiante ----------
    suspend fun insertarMensaje(mensaje: Mensaje): Long

    suspend fun mensajesDeUsuario(usuarioId: Int): List<Mensaje>

    suspend fun marcarMensajesLeidos(estudianteId: Int, docenteId: Int, lectorId: Int)
}
