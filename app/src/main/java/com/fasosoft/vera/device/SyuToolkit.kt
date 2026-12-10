package com.fasosoft.vera.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Service système des autoradios FYT / SYU (v0.33) : `com.syu.ms` tient la radio, le module
 * Bluetooth (téléphone, musique du téléphone), le son et la source audio. On lui parle par ses
 * transactions `com.syu.ipc` (IRemoteToolkit → IRemoteModule.cmd / register → IModuleCallback.update),
 * comme les lanceurs libres faits pour ces autoradios, sans aucune classe du firmware. Rien n'est
 * envoyé si le service n'est pas celui de SYU ; rien de ce qu'il dit n'est enregistré.
 */
object SyuToolkit {
    const val PACKAGE = "com.syu.ms"
    private const val SERVICE = "app.ToolkitService"
    private const val TOOLKIT = "com.syu.ipc.IRemoteToolkit"
    private const val MODULE = "com.syu.ipc.IRemoteModule"
    private const val CALLBACK = "com.syu.ipc.IModuleCallback"
    private const val T_GET_MODULE = 1
    private const val T_CMD = 1
    private const val T_REGISTER = 3

    const val MAIN = 0
    const val RADIO = 1
    const val BT = 2
    const val SOUND = 4
    private val MODULES = intArrayOf(MAIN, RADIO, BT, SOUND)

    /** Mises à jour suivies, par module (codes du firmware). */
    private val WATCHED = mapOf(
        MAIN to intArrayOf(Syu.U_APP_ID),
        RADIO to intArrayOf(Syu.U_RADIO_FREQ, Syu.U_RADIO_PS),
        SOUND to intArrayOf(Syu.U_SOUND_VOL, Syu.U_SOUND_MUTE),
    )

    private val modules = arrayOfNulls<IBinder>(SOUND + 1)
    private var bound = false

    @Volatile
    private var toolkit: IBinder? = null

    /** Dernières valeurs envoyées par le service (code → premier entier), par module. */
    private val values = Array(SOUND + 1) { mutableMapOf<Int, Int>() }

    /** Abonnés supplémentaires (répertoire du téléphone, v0.34). */
    private val listeners = mutableListOf<(module: Int, code: Int, ints: IntArray?, strings: Array<String?>?) -> Unit>()

    val available: Boolean get() = toolkit?.isBinderAlive == true

    /** Relie Vera au service, une fois ; sans service SYU, une ligne au journal et rien d'autre. */
    fun connect(context: Context) {
        if (bound) return
        PhoneBook.watch() // v0.34 : répertoire du téléphone, en mémoire
        CallAnnouncer.watch(context) // v0.37 : appels entrants annoncés
        UnitMedia.watch() // v0.37 : radio et musique du téléphone dans le bloc musique

        bound = try {
            context.applicationContext.bindService(
                Intent().setClassName(PACKAGE, SERVICE),
                connection,
                Context.BIND_AUTO_CREATE,
            )
        } catch (e: SecurityException) {
            DiagnosticLog.warn(Area.APP, "Autoradio : $PACKAGE refuse la liaison (${e.javaClass.simpleName})")
            false
        }
        if (!bound) DiagnosticLog.info(Area.APP, "Autoradio : pas de service $PACKAGE (autoradio non FYT ?)")
    }

    /** Dernière valeur connue d'une mise à jour, ou null. */
    fun value(module: Int, code: Int): Int? = synchronized(values) { values[module][code] }

    fun listen(listener: (Int, Int, IntArray?, Array<String?>?) -> Unit) {
        synchronized(listeners) { listeners += listener }
    }

    /** IRemoteModule.cmd(code, ints, null, strings) ; faux si le service ou le module manque. */
    fun cmd(module: Int, code: Int, ints: IntArray? = null, strings: Array<String>? = null): Boolean {
        val target = modules[module]?.takeIf { available } ?: return false
        val data = Parcel.obtain()
        return try {
            data.writeInterfaceToken(MODULE)
            data.writeInt(code)
            data.writeIntArray(ints)
            data.writeFloatArray(null)
            data.writeStringArray(strings)
            target.transact(T_CMD, data, null, IBinder.FLAG_ONEWAY)
        } catch (e: android.os.RemoteException) {
            DiagnosticLog.warn(Area.APP, "Autoradio : commande $module/$code refusée (${e.javaClass.simpleName})")
            false
        } finally {
            data.recycle()
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Thread({ attach(service) }, "vera-syu").start()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            toolkit = null
            modules.fill(null)
            DiagnosticLog.warn(Area.APP, "Autoradio : service $PACKAGE perdu")
        }
    }

    private fun attach(service: IBinder?) {
        val descriptor = runCatching { service?.interfaceDescriptor }.getOrNull()
        if (service == null || descriptor != TOOLKIT) {
            DiagnosticLog.warn(Area.APP, "Autoradio : $PACKAGE n'est pas le service SYU attendu ($descriptor)")
            return
        }
        MODULES.forEach { modules[it] = runCatching { module(service, it) }.getOrNull() }
        toolkit = service
        val found = MODULES.filter { modules[it] != null }
        DiagnosticLog.info(Area.APP, "Autoradio : service $PACKAGE relié, modules $found")
        WATCHED.forEach { (module, codes) -> codes.forEach { register(module, it) } }
        listOf(
            Syu.U_PHONE_STATE, Syu.U_BOOK, Syu.U_PHONE_NAME, Syu.U_PHONE_NUMBER,
            Syu.U_BT_TITLE, Syu.U_BT_ARTIST, Syu.U_BT_TOTAL, Syu.U_BT_STATE, Syu.U_BT_TIME,
        ).forEach { register(BT, it) }
    }

    /** IRemoteToolkit.getRemoteModule(code). */
    private fun module(toolkit: IBinder, code: Int): IBinder? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(TOOLKIT)
            data.writeInt(code)
            toolkit.transact(T_GET_MODULE, data, reply, 0)
            reply.readException()
            reply.readStrongBinder()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /** IRemoteModule.register(callback, code, 1 = envoyer tout de suite la valeur actuelle). */
    private fun register(module: Int, code: Int) {
        val target = modules[module] ?: return
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(MODULE)
            data.writeStrongBinder(callbacks[module])
            data.writeInt(code)
            data.writeInt(1)
            target.transact(T_REGISTER, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: android.os.RemoteException) {
            // Module perdu : la prochaine liaison réessaiera
        } finally {
            data.recycle()
        }
    }

    private val callbacks = Array(SOUND + 1) { Callback(it) }

    private fun updated(module: Int, code: Int, ints: IntArray?, strings: Array<String?>?) {
        ints?.firstOrNull()?.let { first -> synchronized(values) { values[module][code] = first } }
        synchronized(listeners) { listeners.toList() }.forEach { it(module, code, ints, strings) }
    }

    /** IModuleCallback.update(code, ints, floats, strings), appelé par le service. */
    private class Callback(private val module: Int) : Binder() {
        init {
            attachInterface(null, CALLBACK)
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == INTERFACE_TRANSACTION) {
                reply?.writeString(CALLBACK)
                return true
            }
            if (code == T_CMD) {
                runCatching {
                    data.enforceInterface(CALLBACK)
                    val update = data.readInt()
                    val ints = data.createIntArray()
                    data.createFloatArray()
                    val strings = data.createStringArray()
                    updated(module, update, ints, strings)
                    reply?.writeNoException()
                }
            }
            return code == T_CMD
        }
    }
}

/** Codes du firmware SYU utilisés par Vera. */
object Syu {
    // Module principal : source audio (« app id »)
    const val C_APP_ID = 0
    const val U_APP_ID = 0
    const val APP_RADIO = 1
    const val APP_BLUETOOTH = 3
    const val APP_PLAYER = 8

    // Radio : fréquence en centièmes de MHz (96,4 MHz → 9640)
    const val C_RADIO_NEXT = 0
    const val C_RADIO_PREVIOUS = 1
    const val C_RADIO_FREQ = 13
    const val RADIO_FREQ_DIRECT = 3
    const val C_RADIO_SEARCH = 22
    const val RADIO_SEARCH_AUTO = 2
    const val U_RADIO_FREQ = 1
    const val U_RADIO_PS = 26

    // Son : volume (0 à 40) ; -5 bascule la sourdine, comme la touche du firmware
    const val C_SOUND_VOL = 0
    const val SOUND_TOGGLE_MUTE = -5
    const val U_SOUND_VOL = 2
    const val U_SOUND_MUTE = 3

    // Bluetooth : musique et téléphone
    const val C_BT_PREVIOUS = 0
    const val C_BT_NEXT = 1
    const val C_BT_PLAY_PAUSE = 2
    const val C_BT_PAUSE = 3
    const val C_BT_PLAY = 27
    const val U_BT_TITLE = 0
    const val U_BT_ARTIST = 1
    const val U_BT_TOTAL = 2
    const val U_BT_STATE = 13
    const val U_BT_TIME = 28
    const val U_PHONE_NUMBER = 8
    const val PHONE_DIALING = 3
    const val PHONE_RING = 4
    const val C_DIAL = 7
    const val C_REDIAL = 8
    const val C_PICKUP = 9
    const val C_HANG = 10
    const val C_REJECT = 11
    const val C_DOWNLOAD_BOOK = 26
    const val U_PHONE_NAME = 7
    const val U_PHONE_STATE = 9
    const val U_BOOK = 22

    /**
     * Texte d'une mise à jour ; certains services, prévus pour deux téléphones, mettent d'abord
     * l'indice du téléphone (« 0 » ou « 1 »).
     */
    fun text(strings: Array<String?>?): String? {
        val values = strings.orEmpty()
        val indexed = values.size >= 2 && values[0]?.trim() in setOf("0", "1")
        return values.getOrNull(if (indexed) 1 else 0)?.trim()?.takeIf { it.isNotEmpty() }
    }
}
