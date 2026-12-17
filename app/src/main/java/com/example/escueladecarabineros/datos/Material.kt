package com.example.escueladecarabineros.datos

import androidx.room.Entity
import androidx.room.PrimaryKey

val TIPOS_MATERIAL = listOf("Guía", "Lectura", "Presentación", "Video / Enlace")

@Entity(tableName = "asignaturas")
data class Asignatura(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val codigo: String,
    val nombre: String
)

@Entity(tableName = "unidades")
data class Unidad(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val asignaturaId: Int,
    val numero: Int,
    val nombre: String
)

@Entity(tableName = "materiales")
data class Material(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val unidadId: Int,
    val titulo: String,
    val tipo: String,
    val enlace: String = "",
    val fecha: Long = System.currentTimeMillis(),
    // Archivo que sube el docente (queda guardado en el almacenamiento de la app)
    val archivoNombre: String = "",
    val archivoRuta: String = "",
    // Texto de la lectura/guía: también se puede descargar para leerlo sin conexión
    val contenido: String = ""
)

/** Un material se puede descargar si tiene archivo, texto o un enlace a un archivo. */
fun Material.esDescargable(): Boolean =
    archivoRuta.isNotBlank() ||
        contenido.isNotBlank() ||
        (enlace.isNotBlank() && tipo != "Video / Enlace")

@Entity(tableName = "progreso")
data class Progreso(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val usuarioId: Int,
    val materialId: Int
)

@Entity(tableName = "consultas")
data class Consulta(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val asignaturaId: Int,
    val unidadId: Int,
    val materialId: Int,
    val materialTitulo: String,
    val contexto: String,
    val emisorId: Int,
    val emisorNombre: String,
    val asunto: String,
    val contenido: String,
    val fecha: Long = System.currentTimeMillis(),
    val respuesta: String = "",
    val fechaRespuesta: Long = 0,
    val respuestaVista: Boolean = false,
    // Docente al que va dirigida la consulta (el que dicta la asignatura)
    val docenteId: Int = 0
)

/** Material que un usuario descargó y puede revisar sin conexión a internet. */
@Entity(tableName = "descargas")
data class Descarga(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val usuarioId: Int,
    val materialId: Int,
    val materialTitulo: String,
    val nombreArchivo: String,
    val ruta: String,
    val tamano: Long,
    val fecha: Long = System.currentTimeMillis()
)

/** Mensaje directo dentro de la conversación entre un estudiante y un docente. */
@Entity(tableName = "mensajes")
data class Mensaje(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val estudianteId: Int,
    val docenteId: Int,
    val emisorId: Int,
    val emisorNombre: String,
    val contenido: String,
    val fecha: Long = System.currentTimeMillis(),
    val leido: Boolean = false
)

/** Indica que un docente dicta una asignatura. */
data class AsignaturaDocente(
    val asignaturaId: Int,
    val docenteId: Int
)
