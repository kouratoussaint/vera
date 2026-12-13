package com.fasosoft.vera.mobile

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.AirData
import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.EngineWords
import com.fasosoft.vera.mobile.data.Metric
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ActivityEngineBinding
import com.fasosoft.vera.mobile.databinding.ItemMetricBinding
import com.fasosoft.vera.mobile.motion.Motion
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.dp
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.screens.Line
import com.fasosoft.vera.mobile.screens.Rows
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Moteur et clim (maquette MobileMoteur) : les dernières valeurs lues par Vera (boîtier OBD) et la
 * clim (boîtier CAN), en lecture seule. S'ouvre depuis la carte « Codes défaut » de l'accueil ; le
 * bouton rond ou le retour ramène à l'accueil. « Lire le boîtier directement » ouvre [ScannerActivity] (0.9).
 */
class EngineActivity : VeraActivity() {
    private lateinit var binding: ActivityEngineBinding
    private lateinit var sounds: SoundPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEngineBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        binding.back.setOnClickListener {
            sounds.play(Sound.TAP)
            finish()
        }
        binding.scanner.setOnClickListener {
            sounds.play(Sound.TAP)
            startActivity(android.content.Intent(this, ScannerActivity::class.java))
        }
        val copy = CopyStore.copy(this)
        val engine = SyncRead.engine(copy)
        binding.engineDot.breathe()
        binding.engineAge.text = CopyStore.syncedAt(this)?.let { Ages.since(System.currentTimeMillis(), it) }
            ?: getString(R.string.chip_now)
        binding.readAt.text = copy.readAt?.let { getString(R.string.engine_read_at, Ages.moment(it)) }
            ?: getString(R.string.engine_never)
        val metrics = listOf(
            Triple(binding.coolant, R.string.engine_coolant, EngineWords.coolant(engine)),
            Triple(binding.battery, R.string.engine_battery, EngineWords.battery(engine)),
            Triple(binding.load, R.string.engine_load, EngineWords.load(engine)),
            Triple(binding.intake, R.string.engine_intake, EngineWords.intake(engine)),
        )
        metrics.forEachIndexed { i, (view, label, value) -> metric(view, label, value, i) }
        codes(engine)
        air(SyncRead.air(copy), engine)
        listOf(binding.codesCard, binding.airCard).forEachIndexed { i, card -> card.rise(metrics.size + i) }
        if (savedInstanceState == null && Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_enter_right, R.anim.vm_stay)
        }
    }

    override fun finish() {
        super.finish()
        if (Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_stay, R.anim.vm_leave_right)
        }
    }

    private fun metric(b: ItemMetricBinding, label: Int, metric: Metric, index: Int) {
        b.metricLabel.setText(label)
        b.metricValue.text = metric.value
        b.metricUnit.text = metric.unit
        b.metricState.text = metric.state
        Tones.gauge(b.metricGauge, metric.fraction, metric.tone, GAUGE_DELAY_MS + index * GAUGE_STEP_MS)
        b.root.rise(index)
    }

    private fun codes(engine: EngineData?) {
        val card = binding.codesCard
        val codes = engine?.codes.orEmpty()
        if (engine?.milOn == true) {
            Rows.line(
                card,
                layoutInflater,
                Line(
                    R.drawable.ic_vm_alert,
                    Tone.DANGER,
                    getString(R.string.engine_mil),
                    getString(R.string.engine_mil_detail),
                ),
            )
        }
        codes.forEach {
            Rows.line(
                card,
                layoutInflater,
                Line(R.drawable.ic_vm_alert, Tone.DANGER, it, getString(R.string.engine_code_detail)),
            )
        }
        if (codes.isEmpty() && engine?.milOn != true) {
            val detail = if (engine?.connected == true) R.string.engine_codes_none_detail else R.string.engine_obd_off
            Rows.line(
                card,
                layoutInflater,
                Line(R.drawable.ic_vm_health, Tone.POSITIVE, getString(R.string.engine_codes_none), getString(detail)),
            )
        }
    }

    private fun air(air: AirData?, engine: EngineData?) {
        if (air == null || !air.available) {
            binding.airState.setText(R.string.air_unavailable)
            binding.airDetail.setText(R.string.air_unavailable_detail)
            binding.fanBox.visibility = View.GONE
            binding.outlets.visibility = View.GONE
            return
        }
        binding.airState.setText(
            when {
                air.on == false -> R.string.air_off
                air.ac == true -> R.string.air_on_ac
                else -> R.string.air_on
            },
        )
        binding.airDetail.text = EngineWords.airDetail(air, engine)
        if (air.on == true) binding.airFan.spin()
        AirViews.fan(binding.fanBars, binding.fanText, air.fan)
        AirViews.outlets(binding.outlets, air.outlets)
    }

    private companion object {
        const val GAUGE_DELAY_MS = 250L
        const val GAUGE_STEP_MS = 90L
    }
}

/** Ventilation en barres et sorties d'air en pastilles (maquette MobileMoteur). */
internal object AirViews {
    private const val BAR_W = 14f
    private const val BAR_GAP = 4f
    private const val BAR_MIN = 10f
    private const val BAR_STEP = 7f
    private const val CHIP_H = 34f
    private const val CHIP_PAD = 12f
    private const val CHIP_GAP = 8f
    private const val CHIP_SP = 14f

    fun fan(bars: LinearLayout, text: TextView, fan: Int?) {
        val level = fan ?: 0
        val steps = maxOf(EngineWords.FAN_STEPS, level)
        bars.removeAllViews()
        repeat(steps) { i ->
            val bar = View(bars.context)
            bar.setBackgroundResource(R.drawable.bg_fan_bar)
            val color = if (i < level) R.color.vm_accent else R.color.vm_track
            bar.backgroundTintList =
                android.content.res.ColorStateList.valueOf(ContextCompat.getColor(bars.context, color))
            val params = LinearLayout.LayoutParams(bars.dp(BAR_W).toInt(), bars.dp(BAR_MIN + i * BAR_STEP).toInt())
            if (i > 0) params.marginStart = bars.dp(BAR_GAP).toInt()
            bars.addView(bar, params)
        }
        text.text = text.context.getString(R.string.air_fan, level, steps)
    }

    fun outlets(row: LinearLayout, active: List<String>) {
        row.removeAllViews()
        listOf("FACE" to R.string.air_face, "FEET" to R.string.air_feet, "WINDSHIELD" to R.string.air_windshield)
            .forEachIndexed { i, (key, label) ->
                val on = key in active
                val chip = TextView(row.context)
                chip.setText(label)
                chip.textSize = CHIP_SP
                chip.typeface = androidx.core.content.res.ResourcesCompat.getFont(row.context, R.font.inter_600)
                chip.gravity = android.view.Gravity.CENTER
                chip.setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
                chip.setTextColor(
                    ContextCompat.getColor(row.context, if (on) R.color.vm_accent_light else R.color.vm_text_secondary),
                )
                val pad = row.dp(CHIP_PAD).toInt()
                chip.setPadding(pad, 0, pad, 0)
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, row.dp(CHIP_H).toInt())
                if (i > 0) params.marginStart = row.dp(CHIP_GAP).toInt()
                row.addView(chip, params)
            }
    }
}
