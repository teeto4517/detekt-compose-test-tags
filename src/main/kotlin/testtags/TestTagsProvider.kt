package testtags

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class TestTagsProvider : RuleSetProvider {
    override val ruleSetId: String = "test-tags"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(MissingTestTag(config), TestTagName(config)))
}
