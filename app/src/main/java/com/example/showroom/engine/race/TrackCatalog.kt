package com.example.showroom.engine.race

import com.example.showroom.engine.model.TrackEnvironmentTheme

/**
 * Central catalog mapping all 8 track IDs to their pure-Kotlin definitions and biomes.
 */
object TrackCatalog {

    private val allDefinitions: List<TrackDefinition> = listOf(
        TrackDefinitionsA.AUSTIN,
        TrackDefinitionsB.INTERLAGOS,
        TrackDefinitionsA.CATALUNYA,
        TrackDefinitionsA.SEPANG,
        TrackDefinitionsA.SHANGHAI,
        TrackDefinitionsB.MONACO,
        TrackDefinitionsB.MONZA,
        TrackDefinitionsB.SUZUKA,
        TrackDefinitionsB.SILVERSTONE_METRO_LOOP,
        TrackDefinitionsB.LONG_BEACH_DOCKS
    )

    private val byId: Map<String, TrackDefinition> = allDefinitions.associateBy { it.id }

    fun getDefinition(trackId: String): TrackDefinition {
        return byId[trackId] ?: TrackDefinitionsA.AUSTIN
    }

    fun getTheme(trackId: String): TrackEnvironmentTheme = getDefinition(trackId).theme

    fun allIds(): List<String> = allDefinitions.map { it.id }
}
