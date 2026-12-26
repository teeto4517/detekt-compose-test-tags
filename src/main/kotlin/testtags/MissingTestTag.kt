package testtags

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDeclarationWithBody
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.parents

/**
 * Reports interactive Compose elements that have no test tag.
 *
 * The rule works on syntax only, so it is fast enough for a pre-commit hook. When it cannot
 * tell where a modifier comes from, it stays silent instead of guessing.
 */
class MissingTestTag(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        id = "MissingTestTag",
        severity = Severity.Maintainability,
        description = "Interactive Compose elements need a test tag so UI tests can find them.",
        debt = Debt.FIVE_MINS,
    )

    /** Composables that always need a tag. */
    private val components: List<String> by config(DEFAULT_COMPONENTS)

    /** Your own design system composables, added to [components]. */
    private val additionalComponents: List<String> by config(emptyList<String>())

    /** Composables that need a tag only when the call passes a handler, for example Card(onClick = ...). */
    private val clickableComponents: List<String> by config(DEFAULT_CLICKABLE_COMPONENTS)

    /** Composables that are never reported. This wins over every other option. */
    private val ignoredComponents: List<String> by config(emptyList<String>())

    /** Modifiers that make any composable interactive. */
    private val interactiveModifiers: List<String> by config(DEFAULT_INTERACTIVE_MODIFIERS)

    /** Functions, properties or parameters that set a tag. */
    private val tagNames: List<String> by config(listOf("testTag"))

    private var lines: List<String> = emptyList()

    override fun visitKtFile(file: KtFile) {
        val usesCompose = file.importDirectives.any {
            it.importedFqName?.asString()?.startsWith("androidx.compose.") == true
        }
        if (!usesCompose) return
        lines = file.text.lines()
        super.visitKtFile(file)
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        val isPreview = function.annotationEntries.any {
            it.shortName?.asString()?.contains("Preview") == true
        }
        if (!isPreview) super.visitNamedFunction(function)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)

        val name = expression.calleeExpression?.text ?: return
        if (name in ignoredComponents) return
        val modifier = expression.modifierArgument()
        val interactive = name in components ||
            name in additionalComponents ||
            (name in clickableComponents && expression.hasHandler()) ||
            modifier?.callsOnChain()?.any { it in interactiveModifiers } == true
        if (!interactive || expression.hasNullHandler()) return

        val hasTagParameter = expression.valueArguments.any {
            it.getArgumentName()?.asName?.asString() in tagNames
        }
        if (hasTagParameter) return
        if (modifier != null && !modifier.isDefinitelyUntagged()) return
        if (expression.hasExemption()) return

        // Report the whole call: detekt builds the baseline key from this element's text.
        report(
            CodeSmell(
                issue,
                Entity.from(expression),
                "$name has no test tag. Add Modifier.testTag(\"screen_element_action\"), " +
                    "or explain the exception with: // no-test-tag: <reason>",
            ),
        )
    }

    private fun KtCallExpression.hasHandler(): Boolean =
        valueArguments.any { it.getArgumentName()?.asName?.asString() in HANDLERS }

    /** For example RadioButton(onClick = null), where the parent row handles the tap. */
    private fun KtCallExpression.hasNullHandler(): Boolean = valueArguments.any {
        it.getArgumentName()?.asName?.asString() in HANDLERS && it.getArgumentExpression()?.text == "null"
    }

    private fun KtCallExpression.modifierArgument(): KtExpression? {
        val arguments = valueArguments.filter { it !is KtLambdaArgument }
        arguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "modifier" }
            ?.let { return it.getArgumentExpression() }
        return arguments
            .filter { !it.isNamed() }
            .mapNotNull { it.getArgumentExpression() }
            .firstOrNull { it.looksLikeModifier() }
    }

    private fun KtExpression.looksLikeModifier(): Boolean {
        val root = chainRoot() as? KtNameReferenceExpression ?: return false
        val rootName = root.getReferencedName()
        return rootName == "Modifier" || rootName.endsWith("modifier", ignoreCase = true)
    }

    private fun KtExpression.isDefinitelyUntagged(depth: Int = 0): Boolean {
        if (depth > MAX_DEPTH || mentionsTag()) return false

        val joined = chainCalls()
            .filter { it.calleeExpression?.text == "then" }
            .mapNotNull { it.valueArguments.firstOrNull()?.getArgumentExpression() }
        if (joined.any { !it.isDefinitelyUntagged(depth + 1) }) return false

        val root = chainRoot() as? KtNameReferenceExpression ?: return false
        if (root.getReferencedName() == "Modifier") return true
        // A parameter means the caller supplies the tag. Anything unresolved is given the benefit of the doubt.
        return root.localInitializer()?.isDefinitelyUntagged(depth + 1) ?: false
    }

    private fun KtExpression.mentionsTag(): Boolean =
        collectDescendantsOfType<KtNameReferenceExpression>().any { it.getReferencedName() in tagNames }

    private fun KtExpression.chainRoot(): KtExpression {
        var current = this
        while (true) {
            current = when (current) {
                is KtQualifiedExpression -> current.receiverExpression
                is KtParenthesizedExpression -> current.expression ?: return current
                else -> return current
            }
        }
    }

    private fun KtExpression.chainCalls(): List<KtCallExpression> {
        val calls = mutableListOf<KtCallExpression>()
        var current: KtExpression? = this
        while (current != null) {
            current = when (current) {
                is KtQualifiedExpression -> {
                    (current.selectorExpression as? KtCallExpression)?.let(calls::add)
                    current.receiverExpression
                }
                is KtParenthesizedExpression -> current.expression
                else -> null
            }
        }
        return calls
    }

    private fun KtExpression.callsOnChain(): List<String> =
        chainCalls().mapNotNull { it.calleeExpression?.text }

    private fun KtNameReferenceExpression.localInitializer(): KtExpression? {
        val name = getReferencedName()
        for (scope in parents.filterIsInstance<KtDeclarationWithBody>()) {
            if (scope.valueParameters.any { it.name == name }) return null
            val property = scope.bodyExpression
                ?.collectDescendantsOfType<KtProperty> { it.name == name }
                ?.lastOrNull { it.textOffset < textOffset }
            if (property != null) return property.initializer
        }
        return null
    }

    /** Accepts "// no-test-tag: reason" on the call's first line or the line above. */
    private fun KtCallExpression.hasExemption(): Boolean {
        val line = containingFile.text.substring(0, textRange.startOffset).count { it == '\n' }
        val sameLine = lines.getOrNull(line).orEmpty()
        val lineAbove = lines.getOrNull(line - 1).orEmpty().trim()
        return EXEMPTION.containsMatchIn(sameLine) ||
            (lineAbove.startsWith("//") && EXEMPTION.containsMatchIn(lineAbove))
    }

    private companion object {
        const val MAX_DEPTH = 10
        val HANDLERS = listOf("onClick", "onCheckedChange")
        val EXEMPTION = Regex("""//\s*no-test-tag:\s*\S+""")
        val DEFAULT_COMPONENTS = listOf(
            "Button", "TextButton", "OutlinedButton", "ElevatedButton", "FilledTonalButton",
            "IconButton", "FilledIconButton", "FilledTonalIconButton", "OutlinedIconButton",
            "IconToggleButton", "FilledIconToggleButton", "FilledTonalIconToggleButton", "OutlinedIconToggleButton",
            "FloatingActionButton", "SmallFloatingActionButton", "LargeFloatingActionButton",
            "ExtendedFloatingActionButton", "SegmentedButton",
            "TextField", "OutlinedTextField", "BasicTextField",
            "SecureTextField", "OutlinedSecureTextField", "BasicSecureTextField",
            "Checkbox", "TriStateCheckbox", "Switch", "RadioButton", "Slider", "RangeSlider",
            "FilterChip", "AssistChip", "InputChip", "SuggestionChip",
            "ElevatedFilterChip", "ElevatedAssistChip", "ElevatedSuggestionChip",
            "Tab", "LeadingIconTab", "NavigationBarItem", "NavigationRailItem", "DropdownMenuItem",
        )
        val DEFAULT_CLICKABLE_COMPONENTS = listOf("Card", "ElevatedCard", "OutlinedCard", "Surface")
        val DEFAULT_INTERACTIVE_MODIFIERS =
            listOf("clickable", "combinedClickable", "toggleable", "triStateToggleable", "selectable")
    }
}
