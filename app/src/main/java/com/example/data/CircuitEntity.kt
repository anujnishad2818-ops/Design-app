package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_circuits")
data class CircuitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val blueprintJson: String,
    val componentCount: Int,
    val wireCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
