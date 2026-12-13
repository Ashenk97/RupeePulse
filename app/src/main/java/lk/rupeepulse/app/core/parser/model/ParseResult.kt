package lk.rupeepulse.app.core.parser.model

sealed interface ParseResult {
    data class Success(
        val transaction: ParsedTransaction,
    ) : ParseResult

    data class Ignored(
        val reason: String,
    ) : ParseResult
}
