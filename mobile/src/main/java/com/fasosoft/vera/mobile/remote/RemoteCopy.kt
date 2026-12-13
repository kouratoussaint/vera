package com.fasosoft.vera.mobile.remote

import com.fasosoft.vera.core.sync.PhoneCopy

/**
 * La copie pour le téléphone rangée dans une sauvegarde de Vera (lot M4, demande 1 du document
 * commun) : entrée `vera-mobile/copie.json`, au format de `PhoneCopy.save()`. Tant que Vera ne l'y
 * met pas, une sauvegarde n'apprend rien au téléphone sur les données.
 */
internal object RemoteCopy {
    const val ENTRY = "vera-mobile/copie.json"

    /** La copie trouvée dans les fichiers d'une sauvegarde déchiffrée, si elle est complète. */
    fun read(files: Map<String, ByteArray>): PhoneCopy? =
        files[ENTRY]?.let { PhoneCopy.load(String(it, Charsets.UTF_8)) }?.takeIf { it.readAt != null }

    /** Plus récente que la copie du téléphone (venue par Bluetooth) : on la prend. */
    fun newer(remote: PhoneCopy, current: PhoneCopy): Boolean = (remote.readAt ?: 0L) > (current.readAt ?: 0L)
}
