package lk.rupeepulse.app.core.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SmsCorpusCase(
    val id: String,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val expectedOutcome: String,
    val expectedReason: String? = null,
    val bankCode: String? = null,
    val accountSuffix: String? = null,
    val accountTypeHint: String? = null,
    val type: String? = null,
    val amountCents: Long? = null,
    val currency: String? = null,
    val merchantRaw: String? = null,
    val reportedBalanceCents: Long? = null,
) {
    override fun toString(): String = id
}

object SmsCorpusFixtures {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): List<SmsCorpusCase> {
        val stream =
            checkNotNull(
                SmsCorpusFixtures::class.java.classLoader?.getResourceAsStream(RESOURCE),
            ) { "Missing test resource $RESOURCE" }
        val text = stream.bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    private const val RESOURCE: String = "sl_bank_sms_corpus.json"
}
