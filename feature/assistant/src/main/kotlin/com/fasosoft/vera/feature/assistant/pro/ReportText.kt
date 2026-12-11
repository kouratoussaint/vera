package com.fasosoft.vera.feature.assistant.pro

/**
 * v0.48 : un texte simple mis en rapport, pour le PDF (carnet, rapport d'essai, relevé du boîtier
 * CAN). `# ` donne le titre, `## ` ouvre une section, une ligne de tableau `| a | b |` devient
 * « a · b », les lignes de séparation et le gras `**` disparaissent, le reste reste tel quel.
 */
fun reportFromText(text: String, defaultTitle: String, footer: String): GarageReport {
    var title = defaultTitle
    val sections = mutableListOf<ReportSection>()
    var current: ReportSection? = null
    text.lineSequence().map(String::trim).filter(String::isNotEmpty).forEach { raw ->
        val line = raw.replace("**", "")
        when {
            line.startsWith("# ") -> title = line.removePrefix("# ").trim()
            line.startsWith("## ") || line.startsWith("### ") -> {
                current?.let(sections::add)
                current = ReportSection(line.trimStart('#').trim(), emptyList())
            }
            SEPARATOR.matches(line) -> Unit
            else -> {
                val content = if (line.startsWith("|")) tableRow(line) else line
                val section = current ?: ReportSection("", emptyList())
                current = section.copy(lines = section.lines + content)
            }
        }
    }
    current?.let(sections::add)
    return GarageReport(title, footer, sections)
}

private val SEPARATOR = Regex("""^\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?$""")

private fun tableRow(line: String): String =
    line.trim('|').split('|').map(String::trim).filter(String::isNotEmpty).joinToString("  ·  ")
