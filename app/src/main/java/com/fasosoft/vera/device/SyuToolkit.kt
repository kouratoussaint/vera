package com.fasosoft.vera.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.InputGuard
import com.fasosoft.vera.core.support.RateGate
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Service système des autoradios FYT / SYU (v0.33) : `com.syu.ms` tient la radio, le module
 * Bluetooth (téléphone, musique du téléphone), le son et la source audio. On lui parle par ses
 * transactions `com.syu.ipc` (IRemoteToolkit → IRemoteModule.cmd / register → IModuleCallback.update),
 * comme les lanceurs libres faits pour ces autoradios, sans aucune classe du firmware. Rien n'est
 * envoyé si le service n'est pas celui de SYU ; rien de ce qu'il dit n'est enregistré.
 *
 * v0.41 : c'est l'[Autoradio] des appareils FYT ; ses messages sont bornés ([InputGuard]) et un
 * module qui en envoie à un rythme anormal est ignoré le temps d'une seconde.
 */
object SyuToolkit : Autoradio {
    const val PACKAGE = "com.syu.ms"
    private const val SERVICE = "app.ToolkitService"
    private const val TOOLKIT = "com.syu.ipc.IRemoteToolkit"
    private const val MODULE = "com.syu.ipc.IRemoteModule"
    private const val CALLBACK = "com.syu.ipc.IModuleCallback"
    private const val T_GET_MODULE = 1
    private const val T_CMD = 1
    private const val T_REGISTER = 3

    private const val MAIN = Autoradio.MAIN
    private const val RADIO = Autoradio.RADIO
    private const val BT = Autoradio.BT
    private const val SOUND = Autoradio.SOUND
    private const val CANBUS = Autoradio.CANBUS
    private val MODULES = intArrayOf(MAIN, RADIO, BT, SOUND, CANBUS)

    /** Mises à jour suivies, par module (codes du firmware). */
    private val WATCHED = mapOf(
        MAIN to intArrayOf(Syu.U_APP_ID),
        RADIO to intArrayOf(Syu.U_RADIO_FREQ, Syu.U_RADIO_PS),
        SOUND to intArrayOf(Syu.U_SOUND_VOL, Syu.U_SOUND_MUTE),
        // v0.48 : boîtier CAN, lu seulement : portes et clim (0 à 199) et type de boîtier
        CANBUS to (0 until CanAir.WATCHED_CODES).toList().toIntArray() + CanAir.CANBUS_ID,
    )

    private val modules = arrayOfNulls<IBinder>(CANBUS + 1)
    private var bound = false

    @Volatile
    private var toolkit: IBinder? = null

    /** Dernières valeurs envoyées par le service (code → premier entier), par module. */
    private val values = Array(CANBUS + 1) { mutableMapOf<Int, Int>() }

    /** Abonnés supplémentaires (répertoire du téléphone, v0.34). */
    private val listeners = mutableListOf<UnitListener>()

    /** Rythme admis par module (le répertoire, envoyé fiche par fiche, a sa propre limite). */
    private val gates = Array(CANBUS + 1) {
        // v0.48 : le boîtier CAN envoie ~200 valeurs d'un coup à l'abonnement
        RateGate(if (it == CANBUS) MAX_CAN_PER_SECOND else MAX_PER_SECOND, SECOND_MS)
    }
    private val bookGate = RateGate(MAX_BOOK_PER_SECOND, SECOND_MS)
    private val warned = BooleanArray(CANBUS + 2)

    override val available: Boolean get() = toolkit?.isBinderAlive == true

    /** Relie Vera au service, une fois ; sans service SYU, une ligne au journal et rien d'autre. */
    override fun connect(context: Context) {
        if (bound) return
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
    override fun value(module: Int, code: Int): Int? = synchronized(values) { values.getOrNull(module)?.get(code) }

    override fun listen(listener: UnitListener) {
        synchronized(listeners) { listeners += listener }
    }

    /** IRemoteModule.cmd(code, ints, null, strings) ; faux si le service ou le module manque. */
    override fun cmd(module: Int, code: Int, ints: IntArray?, strings: Array<String>?): Boolean {
        val target = modules.getOrNull(module)?.takeIf { available } ?: return false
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

    private val callbacks = Array(CANBUS + 1) { Callback(it) }

    private fun updated(module: Int, code: Int, ints: IntArray?, strings: Array<String?>?) {
        val book = module == BT && code == Syu.U_BOOK
        val gate = if (book) bookGate else gates[module]
        if (!gate.allow(SystemClock.elapsedRealtime())) {
            val slot = if (book) CANBUS + 1 else module
            if (!warned[slot]) {
                warned[slot] = true
                DiagnosticLog.warn(Area.APP, "Autoradio : rythme anormal du module $module, messages ignorés")
            }
            return
        }
        val safeInts = InputGuard.ints(ints)
        val safeStrings = InputGuard.strings(strings)
        safeInts?.firstOrNull()?.let { first -> synchronized(values) { values[module][code] = first } }
        synchronized(listeners) { listeners.toList() }.forEach { it(module, code, safeInts, safeStrings) }
    }

    /** IModuleCallback.update(code, ints, floats, strings), appelé par le service. */
    private const val MAX_PER_SECOND = 100
    private const val MAX_BOOK_PER_SECOND = 1_000
    private const val MAX_CAN_PER_SECOND = 1_000
    private const val SECOND_MS = 1_000L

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
