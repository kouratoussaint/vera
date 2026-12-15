package com.fasosoft.vera.mobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import com.fasosoft.vera.mobile.databinding.ActivityInfoBinding
import com.fasosoft.vera.mobile.databinding.ItemHelpStepBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.Fold
import com.fasosoft.vera.mobile.ui.FoldRow
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Icons

/** Un bloc de la page Confidentialité : icône et sa couleur, titre, puis les lignes (séparées par « | »). */
private class Block(
    @DrawableRes val icon: Int,
    @ColorRes val color: Int,
    @StringRes val title: Int,
    @StringRes val items: Int,
)

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileAideConfidentialite) : pages « Aide et premiers
 * pas » et « Confidentialité », ouvertes depuis Réglages › À propos, sans internet. Le bouton rond ou
 * le retour ramène aux réglages.
 */
class InfoActivity : VeraActivity() {
    private lateinit var binding: ActivityInfoBinding
    private lateinit var sounds: SoundPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        binding.back.setOnClickListener {
            sounds.play(Sound.TAP)
            finish()
        }
        if (intent.getStringExtra(EXTRA_PAGE) == PRIVACY) privacy() else help()
    }

    private fun help() {
        binding.infoTitle.setText(R.string.help_title)
        label(R.string.help_steps, R.drawable.ic_vm_help)
        val steps = card()
        STEPS.forEachIndexed { index, (title, text) ->
            val step = ItemHelpStepBinding.inflate(layoutInflater, steps, true)
            step.stepNumber.text = (index + 1).toString()
            step.stepTitle.setText(title)
            step.stepText.setText(text)
            step.root.contentDescription = "${index + 1}. ${getString(title)}. ${getString(text)}"
        }
        label(R.string.help_questions, R.drawable.ic_vm_help)
        val questions = card()
        val fold = Fold(layoutInflater, setOf(KEY + 0)) { sounds.play(Sound.TAP) }
        QUESTIONS.forEachIndexed { index, (question, answer) ->
            fold.add(questions, FoldRow(KEY + index, 0, getString(question), "", "")) { body ->
                val text = layoutInflater.inflate(R.layout.item_note_text, body, false) as TextView
                text.setText(answer)
                body.addView(text)
            }
        }
    }

    private fun privacy() {
        binding.infoTitle.setText(R.string.privacy_title)
        BLOCKS.forEach { block ->
            val card = card()
            val title = layoutInflater.inflate(R.layout.item_bilan_task, card, false) as TextView
            title.setText(block.title)
            title.textSize = TITLE_SP
            ViewCompat.setAccessibilityHeading(title, true)
            Icons.lead(title, block.icon, ICON_DP, block.color)
            card.addView(title)
            getString(block.items).split('|').forEach { line ->
                val item = layoutInflater.inflate(R.layout.item_note_text, card, false) as TextView
                item.text = "• $line"
                card.addView(item)
            }
        }
    }

    private fun label(@StringRes text: Int, @DrawableRes icon: Int) {
        val view = layoutInflater.inflate(R.layout.item_sheet_label, binding.infoBody, false) as TextView
        view.setText(text)
        Icons.lead(view, icon)
        binding.infoBody.addView(view)
    }

    private fun card(): LinearLayout =
        (layoutInflater.inflate(R.layout.item_info_card, binding.infoBody, false) as LinearLayout)
            .also(binding.infoBody::addView)

    companion object {
        private const val EXTRA_PAGE = "page"
        private const val HELP = "aide"
        private const val PRIVACY = "confidentialite"
        private const val KEY = "q"
        private const val TITLE_SP = 15f
        private const val ICON_DP = 20
        private val STEPS = listOf(
            R.string.help_step1_title to R.string.help_step1,
            R.string.help_step2_title to R.string.help_step2,
            R.string.help_step3_title to R.string.help_step3,
            R.string.help_step4_title to R.string.help_step4,
        )
        private val QUESTIONS = listOf(
            R.string.help_q1 to R.string.help_a1,
            R.string.help_q2 to R.string.help_a2,
            R.string.help_q3 to R.string.help_a3,
            R.string.help_q4 to R.string.help_a4,
        )
        private val BLOCKS = listOf(
            Block(R.drawable.ic_vm_shield, R.color.vm_positive, R.string.privacy_phone, R.string.privacy_phone_items),
            Block(R.drawable.ic_vm_cloud, R.color.vm_accent, R.string.privacy_drive, R.string.privacy_drive_items),
            Block(R.drawable.ic_vm_bluetooth, R.color.vm_accent, R.string.privacy_link, R.string.privacy_link_items),
            Block(R.drawable.ic_vm_trash, R.color.vm_danger, R.string.privacy_never, R.string.privacy_never_items),
        )

        fun help(context: Context) =
            context.startActivity(Intent(context, InfoActivity::class.java).putExtra(EXTRA_PAGE, HELP))

        fun privacy(context: Context) =
            context.startActivity(Intent(context, InfoActivity::class.java).putExtra(EXTRA_PAGE, PRIVACY))
    }
}
