package com.example.app.data.dao

import androidx.room.*
import com.example.app.data.entity.AddressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AddressDao {

    @Query("SELECT * FROM addresses ORDER BY `order` ASC")
    fun getAllFlow(): Flow<List<AddressEntity>>

    @Query("SELECT * FROM addresses ORDER BY `order` ASC")
    suspend fun getAll(): List<AddressEntity>

    @Query("SELECT * FROM addresses WHERE id = :id")
    suspend fun getById(id: String): AddressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(address: AddressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(addresses: List<AddressEntity>)

    @Update
    suspend fun update(address: AddressEntity)

    @Delete
    suspend fun delete(address: AddressEntity)

    @Query("DELETE FROM addresses")
    suspend fun deleteAll()

    // 🔴 atualizar status da entrega
    @Query("UPDATE addresses SET status = :status WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String
    )

    // atualizar localização
    @Query("UPDATE addresses SET lat = :lat, lng = :lng WHERE id = :id")
    suspend fun updateLocation(
        id: String,
        lat: Double?,
        lng: Double?
    )

    // edição manual
    @Query("""
        UPDATE addresses 
        SET name = :name,
            street = :street,
            postalCode = :postalCode,
            city = :city,
            lat = :lat,
            lng = :lng
        WHERE id = :id
    """)
    suspend fun updateManual(
        id: String,
        name: String,
        street: String,
        postalCode: String,
        city: String,
        lat: Double?,
        lng: Double?
    )
}