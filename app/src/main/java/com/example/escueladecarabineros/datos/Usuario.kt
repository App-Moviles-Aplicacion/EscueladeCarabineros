package com.example.escueladecarabineros.datos

import androidx.room.Entity
import androidx.room.PrimaryKey

const val ROL_ESTUDIANTE = "ESTUDIANTE"
const val ROL_DOCENTE = "DOCENTE"
@Entity(tableName = "usuarios")
data class Usuario(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nombre: String,
    val rol: String,
    val ultimoIngreso: Long = System.currentTimeMillis()
)
