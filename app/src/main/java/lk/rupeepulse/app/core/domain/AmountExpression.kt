package lk.rupeepulse.app.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Evaluates a keypad expression such as `1250 + 450 * 2` into Long cents.
 * Multiplication and division bind tighter than addition and subtraction.
 * The only numeric type is [BigDecimal].
 */
@Suppress("ReturnCount")
fun evaluateAmountCents(expression: String): Long? {
    val tokens = tokenize(expression) ?: return null
    if (tokens.isEmpty()) return null
    val parser = ExpressionParser(tokens)
    val value = parser.parseExpression() ?: return null
    if (!parser.finished()) return null
    if (value.signum() < 0) return null
    return try {
        value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

@Suppress("ReturnCount")
fun appendExpression(
    current: String,
    key: String,
): String {
    val body = current.trim()
    if (key == BACKSPACE) return body.dropLast(1).trimEnd()
    if (key in OPERATORS) return appendOperator(body, key)
    if (key == ".") return appendDot(body)
    return appendDigit(body, key)
}

private fun appendDigit(
    body: String,
    key: String,
): String =
    when {
        body.isEmpty() || body == "0" -> key
        body.last() in "+-*/" -> "$body $key"
        else -> body + key
    }

@Suppress("ReturnCount")
private fun appendOperator(
    body: String,
    key: String,
): String {
    if (body.isEmpty()) return if (key == "-") "-" else body
    val last = body.last()
    if (last in "+-*/") return body.dropLast(1).trimEnd() + " $key"
    if (last == '.') return body
    return "$body $key"
}

@Suppress("ReturnCount")
private fun appendDot(body: String): String {
    val lastNumber = body.takeLastWhile { it.isDigit() || it == '.' }
    if (lastNumber.contains('.')) return body
    if (body.isEmpty() || body.last().isDigit().not()) return body + "0."
    return "$body."
}

@Suppress("ReturnCount")
private fun tokenize(raw: String): List<Token>? {
    val text = normalizeOperators(raw)
    if (text.isEmpty()) return emptyList()
    val tokens = mutableListOf<Token>()
    var index = 0
    while (index < text.length) {
        val character = text[index]
        val step = readToken(text, index, character) ?: return null
        if (step.token != null) tokens += step.token
        index = step.next
    }
    return tokens
}

private fun normalizeOperators(raw: String): String =
    raw
        .trim()
        .replace('×', '*')
        .replace('÷', '/')
        .replace('−', '-')

private data class TokenStep(
    val next: Int,
    val token: Token?,
)

private fun readToken(
    text: String,
    index: Int,
    character: Char,
): TokenStep? =
    when {
        character.isWhitespace() -> TokenStep(index + 1, null)
        character in "+-*/" -> TokenStep(index + 1, Token.Op(character))
        character.isDigit() || character == '.' -> readNumber(text, index)
        else -> null
    }

@Suppress("ReturnCount")
private fun readNumber(
    text: String,
    start: Int,
): TokenStep? {
    var index = start
    var dots = 0
    while (index < text.length && (text[index].isDigit() || text[index] == '.')) {
        if (text[index] == '.') dots++
        index++
    }
    if (dots > 1) return null
    val number = text.substring(start, index).toBigDecimalOrNull() ?: return null
    return TokenStep(index, Token.Number(number))
}

private class ExpressionParser(
    private val tokens: List<Token>,
) {
    private var index = 0

    fun finished(): Boolean = index >= tokens.size

    @Suppress("ReturnCount")
    fun parseExpression(): BigDecimal? {
        var left = parseTerm() ?: return null
        while (index < tokens.size) {
            val op = tokens[index] as? Token.Op ?: return null
            if (op.symbol != '+' && op.symbol != '-') break
            index++
            val right = parseTerm() ?: return null
            left = if (op.symbol == '+') left.add(right) else left.subtract(right)
        }
        return left
    }

    @Suppress("ReturnCount")
    private fun parseTerm(): BigDecimal? {
        var left = parseFactor() ?: return null
        while (index < tokens.size) {
            val op = tokens[index] as? Token.Op ?: return null
            if (op.symbol != '*' && op.symbol != '/') break
            index++
            val right = parseFactor() ?: return null
            left =
                if (op.symbol == '*') {
                    left.multiply(right)
                } else {
                    if (right.signum() == 0) return null
                    left.divide(right, DIVISION_SCALE, RoundingMode.HALF_UP)
                }
        }
        return left
    }

    @Suppress("ReturnCount")
    private fun parseFactor(): BigDecimal? {
        if (index >= tokens.size) return null
        val token = tokens[index]
        val unaryMinus = token is Token.Op && token.symbol == '-'
        val afterOperator = index == 0 || tokens[index - 1] is Token.Op
        if (unaryMinus && afterOperator) {
            index++
            val value = parseFactor() ?: return null
            return value.negate()
        }
        if (token is Token.Number) {
            index++
            return token.value
        }
        return null
    }
}

private sealed interface Token {
    data class Number(
        val value: BigDecimal,
    ) : Token

    data class Op(
        val symbol: Char,
    ) : Token
}

private const val BACKSPACE = "⌫"
private const val DIVISION_SCALE = 8
private val OPERATORS = setOf("+", "-", "*", "/")
