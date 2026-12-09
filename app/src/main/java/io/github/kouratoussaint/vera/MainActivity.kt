package io.github.kouratoussaint.vera

import android.app.Activity
import android.os.Bundle
import io.github.kouratoussaint.vera.databinding.ActivityMainBinding

/**
 * Écran d'accueil provisoire de la v0.0 : il prouve que le projet compile,
 * s'installe et affiche l'identité visuelle. Il sera remplacé par l'accueil de la v0.1.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.version.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)
    }
}
