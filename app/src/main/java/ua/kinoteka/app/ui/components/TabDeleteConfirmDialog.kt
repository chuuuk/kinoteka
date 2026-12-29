package ua.kinoteka.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.ui.viewmodel.LibraryTab

/**
 * Unified confirmation dialog for deleting ANY tab (built-in or custom/shared).
 * - Built-in tabs show an explicit warning that it can be restored via Settings reset.
 * - Deleting the active Main («Головна») tab requires selecting a replacement Main tab
 *   from the radio list before «Видалити» becomes enabled.
 */
@Composable
fun TabDeleteConfirmDialog(
    tab: LibraryTab,
    remainingTabs: List<LibraryTab>,
    onDismiss: () -> Unit,
    onConfirmDelete: (replacementMainTabId: String?) -> Unit
) {
    var selectedReplacementId by remember(tab.id) { mutableStateOf<String?>(null) }
    val canConfirm = remainingTabs.isNotEmpty() && (!tab.isMain || selectedReplacementId != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = {
            Text(
                text = if (tab.isBuiltIn) {
                    "Видалити системну підбірку «${tab.title}»?"
                } else {
                    "Видалити підбірку «${tab.title}»?"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (tab.isBuiltIn) {
                        "Це важлива стандартна підбірка, але її можна буде повернути скиданням налаштувань."
                    } else {
                        "Буде видалено лише підбірку списку. Усі фільми та серіали залишаться у вашій бібліотеці."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (tab.isMain && remainingTabs.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "Це поточна головна вкладка. Оберіть нову головну вкладку перед видаленням:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        remainingTabs.forEach { candidate ->
                            val selected = selectedReplacementId == candidate.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedReplacementId = candidate.id }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedReplacementId = candidate.id }
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    onConfirmDelete(if (tab.isMain) selectedReplacementId else null)
                }
            ) {
                Text(
                    text = "Видалити",
                    color = if (canConfirm) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Скасувати")
            }
        }
    )
}
