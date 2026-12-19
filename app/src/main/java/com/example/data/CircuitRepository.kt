package com.example.data

import com.example.model.CircuitBlueprint
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SavedCircuit(
    val id: Long,
    val name: String,
    val description: String,
    val blueprint: CircuitBlueprint,
    val componentCount: Int,
    val wireCount: Int,
    val updatedAt: Long
)

class CircuitRepository(private val dao: CircuitDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(CircuitBlueprint::class.java)

    val savedCircuits: Flow<List<SavedCircuit>> = dao.getAllCircuits().map { entities ->
        entities.mapNotNull { entity ->
            runCatching {
                val bp = adapter.fromJson(entity.blueprintJson) ?: return@mapNotNull null
                SavedCircuit(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    blueprint = bp,
                    componentCount = entity.componentCount,
                    wireCount = entity.wireCount,
                    updatedAt = entity.updatedAt
                )
            }.getOrNull()
        }
    }

    suspend fun saveCircuit(blueprint: CircuitBlueprint, existingId: Long = 0L): Long {
        val json = adapter.toJson(blueprint)
        return dao.insertCircuit(
            CircuitEntity(
                id = existingId,
                name = blueprint.name,
                description = blueprint.description,
                blueprintJson = json,
                componentCount = blueprint.components.size,
                wireCount = blueprint.wires.size,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCircuit(id: Long) {
        dao.deleteCircuitById(id)
    }
}
