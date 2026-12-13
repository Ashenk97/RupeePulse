package lk.rupeepulse.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTypeReference

/**
 * Money identifiers in the ledger, parser models, and domain stay Long cents or BigDecimal.
 * A drawing ratio may return Float when its name is not an amount.
 */
class NoFloatingPointMoneyRule(config: Config) : Rule(config) {
    override val issue = Issue(
        "NoFloatingPointMoney",
        Severity.CodeSmell,
        "Amounts, balances, and rates are Long cents or BigDecimal, not Double or Float.",
        Debt.FIVE_MINS,
    )

    override fun visitKtFile(file: KtFile) {
        val pkg = file.packageFqName.asString()
        if (!pkg.inMoneyPackage()) return
        super.visitKtFile(file)
    }

    override fun visitProperty(property: KtProperty) {
        property.name?.let { name ->
            reportIfFloating(name, property.typeReference, property)
        }
        super.visitProperty(property)
    }

    override fun visitParameter(parameter: KtParameter) {
        parameter.name?.let { name ->
            reportIfFloating(name, parameter.typeReference, parameter)
        }
        super.visitParameter(parameter)
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        function.name?.let { name ->
            reportIfFloating(name, function.typeReference, function)
        }
        super.visitNamedFunction(function)
    }

    private fun reportIfFloating(name: String, type: KtTypeReference?, element: PsiElement) {
        if (!MONEY_NAME.containsMatchIn(name)) return
        val typeText = type?.text ?: return
        if (!FLOATING_TYPE.matches(typeText.replace("\\s".toRegex(), ""))) return
        report(
            CodeSmell(
                issue,
                Entity.from(element),
                "`$name` is declared as $typeText. Use Long cents or BigDecimal.",
            ),
        )
    }

    private fun String.inMoneyPackage(): Boolean {
        return this == DATABASE_ENTITY || this.startsWith("$DATABASE_ENTITY.") ||
            this == PARSER_MODEL || this.startsWith("$PARSER_MODEL.") ||
            this == DOMAIN || this.startsWith("$DOMAIN.")
    }

    private companion object {
        const val DATABASE_ENTITY = "lk.rupeepulse.app.core.database.entity"
        const val PARSER_MODEL = "lk.rupeepulse.app.core.parser.model"
        const val DOMAIN = "lk.rupeepulse.app.core.domain"
        val MONEY_NAME = Regex(".*(amount|balance|price|budget|limit|owed|total|fee|rate|cents).*", RegexOption.IGNORE_CASE)
        val FLOATING_TYPE = Regex("""(?:kotlin\.)?(Double|Float)\??""")
    }
}
