package lk.rupeepulse.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class RupeePulseRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "rupeepulse"

    override fun instance(config: Config): RuleSet {
        return RuleSet(
            ruleSetId,
            listOf(NoFloatingPointMoneyRule(config.subConfig("NoFloatingPointMoney"))),
        )
    }
}
