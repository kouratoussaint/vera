package com.fasosoft.vera.core.sync

/**
 * Côté Vera (protocole 3) : tout ce qui part vers le téléphone, rangé en sections d'éléments
 * identifiés. Les positions des trajets ne sont gardées que si [places] est vrai (accord sur Vera
 * et sur le téléphone).
 */
data class VeraData(
    val vehicle: VehicleData,
    val tasks: List<TaskData> = emptyList(),
    val papers: List<PaperData> = emptyList(),
    val checks: ChecksData = ChecksData(),
    val fills: List<FillData> = emptyList(),
    val trips: List<TripData> = emptyList(),
    val engine: EngineData = EngineData(),
    val air: AirData = AirData(),
    val settings: SettingsData? = null,
) {
    fun sections(places: Boolean): Map<String, List<SyncItem>> = linkedMapOf(
        SyncSections.VEHICLE to listOf(SyncItem.of(SyncSections.VEHICLE, vehicle, VehicleData.serializer())),
        SyncSections.FOLLOWUP to followUp(),
        SyncSections.FUEL to fills.map { SyncItem.of(SyncSections.FILL + it.id, it, FillData.serializer()) },
        SyncSections.TRIPS to trips.map { trip ->
            val kept = if (places) trip else trip.copy(points = null)
            SyncItem.of(SyncSections.TRIP + trip.id, kept, TripData.serializer())
        },
        SyncSections.ENGINE to listOf(SyncItem.of(SyncSections.ENGINE, engine, EngineData.serializer())),
        SyncSections.AIR to listOf(SyncItem.of(SyncSections.AIR, air, AirData.serializer())),
        SyncSections.SETTINGS to listOfNotNull(
            settings?.let { SyncItem.of(SyncSections.SETTINGS, it, SettingsData.serializer()) },
        ),
    )

    private fun followUp() = tasks.map { SyncItem.of(SyncSections.TASK + it.id, it, TaskData.serializer()) } +
        papers.map { SyncItem.of(SyncSections.PAPER + it.id, it, PaperData.serializer()) } +
        SyncItem.of(SyncSections.CHECKS, checks, ChecksData.serializer())

    companion object {
        /** Positions en cent-millièmes de degré, latitude et longitude alternées. */
        const val POINT_SCALE = 100_000.0

        fun points(track: List<Pair<Double, Double>>): List<Int> = track.flatMap { (lat, lon) ->
            listOf(Math.round(lat * POINT_SCALE).toInt(), Math.round(lon * POINT_SCALE).toInt())
        }
    }
}
