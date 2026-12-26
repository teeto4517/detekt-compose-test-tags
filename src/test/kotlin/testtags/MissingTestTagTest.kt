package testtags

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MissingTestTagTest {

    private fun findings(body: String, signature: String = "fun Screen()"): Int =
        findingsInFile("import androidx.compose.runtime.Composable\n\n@Composable\n$signature {\n$body\n}\n")

    private fun findingsInFile(code: String): Int = MissingTestTag().lint(code).size

    private fun findingsWith(option: Pair<String, Any>, body: String): Int = MissingTestTag(TestConfig(option))
        .lint("import androidx.compose.runtime.Composable\n\n@Composable\nfun Screen() {\n$body\n}\n").size

    // Options

    @Test
    fun `additionalComponents adds to the defaults`() =
        assertEquals(2, findingsWith("additionalComponents" to listOf("AppButton"), "AppButton(onClick = {})\nButton(onClick = {}) {}"))

    @Test
    fun `ignoredComponents wins over the defaults and modifiers`() = assertEquals(
        0,
        findingsWith("ignoredComponents" to listOf("Slider", "Row"), "Slider(a, {})\nRow(Modifier.clickable {}) {}"),
    )

    @Test
    fun `ignoredComponents still checks nested elements`() =
        assertEquals(1, findingsWith("ignoredComponents" to listOf("Card"), "Card(onClick = {}) { Button(onClick = {}) {} }"))

    @Test
    fun `clickableComponents can be replaced`() =
        assertEquals(1, findingsWith("clickableComponents" to listOf("AppCard"), "AppCard(onClick = {}) {}\nAppCard {}"))

    @Test
    fun `tagNames accepts a team helper`() =
        assertEquals(0, findingsWith("tagNames" to listOf("qaTag"), "Button(onClick = {}, modifier = Modifier.qaTag(\"a\")) {}"))

    // Reported

    @Test
    fun `reports newer Material components`() = assertEquals(
        3,
        findings("SecureTextField(state = s)\nFilledIconButton(onClick = {}) {}\nSegmentedButton(selected = true, onClick = {})"),
    )

    @Test
    fun `reports a card only when it has a handler`() =
        assertEquals(1, findings("Card(onClick = {}) {}\nCard {}\nSurface(color = c) {}"))

    @Test
    fun `reports a button with no modifier`() =
        assertEquals(1, findings("Button(onClick = {}) { Text(\"Go\") }"))

    @Test
    fun `reports a button whose modifier has no tag`() =
        assertEquals(1, findings("Button(onClick = {}, modifier = Modifier.padding(8.dp)) {}"))

    @Test
    fun `reports a clickable row`() =
        assertEquals(1, findings("Row(Modifier.fillMaxWidth().clickable { open() }) {}"))

    @Test
    fun `reports a local modifier with no tag`() =
        assertEquals(1, findings("val m = Modifier.padding(8.dp)\nButton(onClick = {}, modifier = m) {}"))

    @Test
    fun `reports each untagged element, including nested ones`() =
        assertEquals(2, findings("Column {\nCheckbox(a, {})\nRow { IconButton(onClick = {}) {} }\n}"))

    @Test
    fun `a tag on the parent does not cover the child`() =
        assertEquals(1, findings("Column(Modifier.testTag(\"form\")) { Button(onClick = {}) {} }"))

    @Test
    fun `a content description is not a test tag`() = assertEquals(
        1,
        findings("Button(onClick = {}, modifier = Modifier.semantics { contentDescription = \"Go\" }) {}"),
    )

    @Test
    fun `an exemption needs a reason`() =
        assertEquals(1, findings("// no-test-tag:\nButton(onClick = {}) {}"))

    // Not reported

    @Test
    fun `accepts a tag anywhere on the chain`() = assertEquals(
        0,
        findings("Button(onClick = {}, modifier = Modifier.padding(8.dp).testTag(\"login_form_submit\").width(1.dp)) {}"),
    )

    @Test
    fun `accepts a tag set through semantics`() =
        assertEquals(0, findings("Button(onClick = {}, modifier = Modifier.semantics { testTag = \"a\" }) {}"))

    @Test
    fun `accepts a tag passed as a parameter`() =
        assertEquals(0, findings("Button(onClick = {}, testTag = \"login_form_submit\") {}"))

    @Test
    fun `accepts a local modifier with a tag`() = assertEquals(
        0,
        findings("val m = Modifier.testTag(\"a\")\nButton(onClick = {}, modifier = m.padding(8.dp)) {}"),
    )

    @Test
    fun `leaves the tag to the caller when the modifier is a parameter`() = assertEquals(
        0,
        findings("Button(onClick = {}, modifier = modifier.padding(8.dp)) {}", "fun AppButton(modifier: Modifier = Modifier)"),
    )

    @Test
    fun `handles then with a modifier parameter`() = assertEquals(
        0,
        findings("Button({}, Modifier.padding(8.dp).then(modifier)) {}", "fun AppButton(modifier: Modifier)"),
    )

    @Test
    fun `accepts an exemption with a reason`() =
        assertEquals(0, findings("// no-test-tag: decorative, covered by parent\nButton(onClick = {}) {}"))

    @Test
    fun `ignores non interactive elements`() =
        assertEquals(0, findings("Column(Modifier.padding(8.dp)) { Text(\"Hi\") }"))

    @Test
    fun `ignores controls whose handler is null`() =
        assertEquals(0, findings("RadioButton(selected = true, onClick = null)"))

    @Test
    fun `ignores previews`() = assertEquals(
        0,
        findingsInFile("import androidx.compose.runtime.Composable\n@Preview\n@Composable\nfun P() { Button(onClick = {}) {} }"),
    )

    @Test
    fun `ignores files that do not use Compose`() =
        assertEquals(0, findingsInFile("fun make() { Button(onClick = {}) }"))
}
