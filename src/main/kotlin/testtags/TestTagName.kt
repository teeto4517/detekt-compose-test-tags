package testtags

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

/**
 * Reports test tags whose name does not match the team's pattern. Does nothing until [pattern] is set.
 *
 * Only plain string literals are checked. Templates and references to constants are skipped, but the
 * constants themselves are checked when they are declared in one of [tagObjects].
 */
class TestTagName(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "TestTagName",
        severity = Severity.Style,
        description = "Test tags should follow the team's naming pattern.",
        debt = Debt.FIVE_MINS,
    )

    /** Regular expression the whole tag must match. Empty turns the rule off. */
    private val pattern: String by config("")

    /** Functions, properties or parameters that set a tag. */
    private val tagNames: List<String> by config(listOf("testTag"))

    /** Objects that hold tag constants. */
    private val tagObjects: List<String> by config(listOf("TestTags"))

    private val regex by lazy { Regex(pattern) }
    private var usesCompose = false

    override fun visitKtFile(file: KtFile) {
        if (pattern.isEmpty()) return
        usesCompose = file.importDirectives.any {
            it.importedFqName?.asString()?.startsWith("androidx.compose.") == true
        }
        super.visitKtFile(file)
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        val isPreview = function.annotationEntries.any {
            it.shortName?.asString()?.contains("Preview") == true
        }
        if (!isPreview) super.visitNamedFunction(function)
    }

    /** testTag("name") and AppButton(testTag = "name"). */
    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (!usesCompose) return
        val arguments = expression.valueArguments
        val tags = if (expression.calleeExpression?.text in tagNames) {
            arguments.take(1)
        } else {
            arguments.filter { it.getArgumentName()?.asName?.asString() in tagNames }
        }
        tags.forEach { check(it.getArgumentExpression()) }
    }

    /** Modifier.semantics { testTag = "name" }. */
    override fun visitBinaryExpression(expression: KtBinaryExpression) {
        super.visitBinaryExpression(expression)
        if (!usesCompose || expression.operationToken != KtTokens.EQ) return
        val left = expression.left
        val target = if (left is KtQualifiedExpression) left.selectorExpression else left
        if ((target as? KtNameReferenceExpression)?.getReferencedName() in tagNames) check(expression.right)
    }

    /** fun AppButton(testTag: String = "name"). */
    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        if (usesCompose && parameter.name in tagNames) check(parameter.defaultValue)
    }

    /** object TestTags { const val SAVE = "name" }, including objects nested inside it. */
    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        if (property.isLocal) return
        val owners = generateSequence(property.containingClassOrObject) { it.containingClassOrObject }
        if (owners.any { it is KtObjectDeclaration && it.name in tagObjects }) check(property.initializer)
    }

    private fun check(expression: KtExpression?) {
        val literal = expression as? KtStringTemplateExpression ?: return
        if (literal.entries.any { it !is KtLiteralStringTemplateEntry }) return
        val tag = literal.entries.joinToString("") { it.text }
        if (regex.matches(tag)) return
        report(CodeSmell(issue, Entity.from(literal), "Test tag \"$tag\" does not match the pattern $pattern"))
    }
}
