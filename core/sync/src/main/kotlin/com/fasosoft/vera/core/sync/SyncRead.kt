package com.fasosoft.vera.core.sync

/** Lecture des sections d'une [PhoneCopy] en données typées (côté téléphone, protocole 3). */
object SyncRead {
    fun vehicle(copy: PhoneCopy): VehicleData? =
        copy.items(SyncSections.VEHICLE).firstOrNull()?.decode(VehicleData.serializer())

    fun tasks(copy: PhoneCopy): List<TaskData> = followUp(copy, SyncSections.TASK).map {
        it.decode(TaskData.serializer())
    }

    fun papers(copy: PhoneCopy): List<PaperData> =
        followUp(copy, SyncSections.PAPER).map { it.decode(PaperData.serializer()) }

    fun checks(copy: PhoneCopy): ChecksData? = copy.items(SyncSections.FOLLOWUP)
        .firstOrNull { it.id == SyncSections.CHECKS }?.decode(ChecksData.serializer())

    /** Pleins, du plus récent au plus ancien. */
    fun fills(copy: PhoneCopy): List<FillData> = copy.items(SyncSections.FUEL).map { it.decode(FillData.serializer()) }
        .sortedWith(compareByDescending<FillData> { it.date }.thenByDescending { it.km })

    /** Trajets, du plus récent au plus ancien. */
    fun trips(copy: PhoneCopy): List<TripData> = copy.items(SyncSections.TRIPS).map { it.decode(TripData.serializer()) }
        .sortedWith(compareByDescending<TripData> { it.date }.thenByDescending { it.start })

    fun engine(copy: PhoneCopy): EngineData? =
        copy.items(SyncSections.ENGINE).firstOrNull()?.decode(EngineData.serializer())

    fun air(copy: PhoneCopy): AirData? = copy.items(SyncSections.AIR).firstOrNull()?.decode(AirData.serializer())

    fun settings(copy: PhoneCopy): SettingsData? =
        copy.items(SyncSections.SETTINGS).firstOrNull()?.decode(SettingsData.serializer())

    private fun followUp(copy: PhoneCopy, prefix: String) =
        copy.items(SyncSections.FOLLOWUP).filter { it.id.startsWith(prefix) }
}
