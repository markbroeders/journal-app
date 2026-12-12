package nl.markbroeders.journal.desktop.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A dialog in the journal's look instead of Material's: the page's white (or dark) surface with no
 * tint, smaller corners, a bold title, body text in the muted grey. Same slots as [AlertDialog].
 */
@Composable
fun JournalDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title?.let { { ProvideTextStyle(JournalType.dialogTitle) { it() } } },
        text = text?.let { { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { it() } } },
        shape = RoundedCornerShape(16.dp),
        containerColor = LocalJournalColors.current.card,
        titleContentColor = colors.onSurface,
        textContentColor = LocalJournalColors.current.body,
        tonalElevation = 0.dp,
    )
}

/** A dialog button for an action that removes something: in the error colour, bold. */
@Composable
fun DestructiveButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

/** A dialog's main button: bold, in the accent. */
@Composable
fun ConfirmButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(label, fontWeight = FontWeight.Bold) }
}
