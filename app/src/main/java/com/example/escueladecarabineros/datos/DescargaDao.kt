package com.example.escueladecarabineros.datos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface DescargaDao {
    @Insert
    suspend fun insertarDescarga(descarga: Descarga): Long

    @Query("SELECT * FROM descargas WHERE usuarioId = :usuarioId ORDER BY fecha DESC")
    suspend fun listarDescargas(usuarioId: Int): List<Descarga>

    @Query("DELETE FROM descargas WHERE usuarioId = :usuarioId AND materialId = :materialId")
    suspend fun eliminarDescarga(usuarioId: Int, materialId: Int)
}
