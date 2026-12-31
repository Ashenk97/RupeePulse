package lk.rupeepulse.app.core.parser.rules

internal object BankCodes {
    const val COMBANK: String = "COMBANK"
    const val SAMPATH: String = "SAMPATH"
    const val HNB: String = "HNB"
    const val BOC: String = "BOC"
    const val SEYLAN: String = "SEYLAN"
    const val NTB: String = "NTB"
    const val FRIMI: String = "FRIMI"
    const val NDB: String = "NDB"
    const val DFCC: String = "DFCC"
    const val PEOPLES: String = "PEOPLES"
    const val NSB: String = "NSB"
    const val STANCHART: String = "STANCHART"
    const val PANASIA: String = "PANASIA"
    const val CARGILLS: String = "CARGILLS"
    const val GENIE: String = "GENIE"
    const val HSBC: String = "HSBC"
    const val UNION: String = "UNION"
    const val AMANA: String = "AMANA"
    const val UNKNOWN: String = "UNKNOWN"
    private const val PEOPLESBANK: String = "PEOPLESBANK"
    private const val NATIONS: String = "NATIONS"

    val specificRuleBanks: Set<String> =
        setOf(
            COMBANK,
            SAMPATH,
            HNB,
            BOC,
            SEYLAN,
            NTB,
            FRIMI,
            PEOPLES,
            NSB,
            STANCHART,
        )

    private val aliases: List<Pair<String, String>> =
        listOf(
            STANCHART to STANCHART,
            PANASIA to PANASIA,
            CARGILLS to CARGILLS,
            GENIE to GENIE,
            HSBC to HSBC,
            UNION to UNION,
            AMANA to AMANA,
            PEOPLESBANK to PEOPLES,
            PEOPLES to PEOPLES,
            NATIONS to NTB,
            COMBANK to COMBANK,
            SAMPATH to SAMPATH,
            SEYLAN to SEYLAN,
            FRIMI to FRIMI,
            DFCC to DFCC,
            NTB to NTB,
            NDB to NDB,
            HNB to HNB,
            BOC to BOC,
            NSB to NSB,
        ).sortedByDescending { it.first.length }

    fun fromContext(
        senderId: String,
        body: String,
    ): String {
        resolveAlias(senderId.uppercase().replace(Regex("[^A-Z]"), ""))?.let { return it }
        val leading = Regex("""^[A-Za-z]{2,12}""").find(body)?.value?.uppercase() ?: return UNKNOWN
        return aliases.firstOrNull { it.first == leading }?.second ?: UNKNOWN
    }

    private fun resolveAlias(normalizedSender: String): String? {
        if (normalizedSender.isEmpty()) {
            return null
        }
        return aliases
            .firstOrNull { (alias, _) ->
                normalizedSender == alias || normalizedSender.startsWith(alias)
            }?.second
    }
}
