package samples

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun Tagged() {
    Button(onClick = {}, modifier = Modifier.testTag("profile_form_save")) { Text("Save") }
}
