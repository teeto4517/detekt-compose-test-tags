package testtags

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TestTagNameTest {

    private val snakeCase = "pattern" to "[a-z0-9]+(_[a-z0-9]+){2,}"

    private fun findingsInFile(code: String, vararg options: Pair<String, Any>): Int =
        TestTagName(TestConfig(*options)).lint(code).size

    private fun findings(body: String, vararg options: Pair<String, Any> = arrayOf(snakeCase)): Int = findingsInFile(
        "import androidx.compose.runtime.Composable\n\n@Composable\nfun Screen() {\n$body\n}\n",
        *options,
    )

    @Test
    fun `is off without a pattern`() =
        assertEquals(0, TestTagName().lint("import androidx.compose.ui.Modifier\nval m = Modifier.testTag(\"Bad Name\")").size)

    @Test
    fun `accepts a matching tag`() = assertEquals(0, findings("Row(Modifier.testTag(\"profile_form_save\")) {}"))

    @Test
    fun `reports a tag that does not match`() = assertEquals(1, findings("Row(Modifier.testTag(\"SaveButton\")) {}"))

    @Test
    fun `the whole tag must match`() = assertEquals(1, findings("Row(Modifier.testTag(\"profile_form_save!\")) {}"))

    @Test
    fun `reports an empty tag`() = assertEquals(1, findings("Row(Modifier.testTag(\"\")) {}"))

    @Test
    fun `checks tags set through semantics`() =
        assertEquals(1, findings("Row(Modifier.semantics { testTag = \"Save\" }) {}"))

    @Test
    fun `checks tags passed as a parameter`() = assertEquals(1, findings("AppButton(testTag = \"Save\")"))

    @Test
    fun `checks a default parameter value`() = assertEquals(
        1,
        findingsInFile("import androidx.compose.ui.Modifier\nfun AppButton(testTag: String = \"Save\") {}", snakeCase),
    )

    @Test
    fun `checks a team helper`() =
        assertEquals(1, findings("Row(Modifier.qaTag(\"Save\")) {}", snakeCase, "tagNames" to listOf("testTag", "qaTag")))

    @Test
    fun `skips templates and references`() =
        assertEquals(0, findings("Row(Modifier.testTag(\"Row-\$id\")) {}\nRow(Modifier.testTag(TestTags.SAVE)) {}"))

    @Test
    fun `checks constants in a tag object, even without Compose imports`() = assertEquals(
        2,
        findingsInFile(
            "object TestTags {\nconst val A = \"Save\"\nconst val B = \"profile_form_save\"\n" +
                "object Login { const val C = \"Submit\" }\n}",
            snakeCase,
        ),
    )

    @Test
    fun `tag objects can be renamed`() = assertEquals(
        1,
        findingsInFile(
            "object QaIds { const val A = \"Save\" }\nobject TestTags { const val A = \"Save\" }",
            snakeCase,
            "tagObjects" to listOf("QaIds"),
        ),
    )

    @Test
    fun `ignores other strings`() =
        assertEquals(0, findings("val title = \"Save\"\nText(\"Save\")\nRow(Modifier.testTag(\"a_b_c\")) { Text(\"Go\") }"))

    @Test
    fun `can be suppressed`() = assertEquals(
        0,
        findingsInFile(
            "import androidx.compose.ui.Modifier\n@Suppress(\"TestTagName\")\nfun S() { Row(Modifier.testTag(\"Save\")) {} }",
            snakeCase,
        ),
    )

    @Test
    fun `ignores previews`() = assertEquals(
        0,
        findingsInFile("import androidx.compose.ui.Modifier\n@Preview\nfun P() { Row(Modifier.testTag(\"Save\")) {} }", snakeCase),
    )
}
