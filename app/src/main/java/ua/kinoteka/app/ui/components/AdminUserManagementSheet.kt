@file:OptIn(ExperimentalFoundationApi::class)

package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.remote.FirebaseManager
import java.security.SecureRandom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUserManagementSheet(
    allUsers: List<AppUser>,
    managedUsers: List<AppUser>,
    onDismiss: () -> Unit,
    onAddPendingUser: suspend (email: String, displayName: String) -> Result<AppUser>,
    onProvisionNewUser: suspend (email: String, password: String, displayName: String) -> Result<AppUser>,
    onUpdateAllowedContacts: suspend (targetUid: String, allowedContacts: List<String>) -> Result<Unit>,
    onUpdateUserCredentials: suspend (
        targetUser: AppUser,
        newDisplayName: String,
        newEmail: String,
        currentPassword: String,
        newPassword: String
    ) -> Result<String>,
    onSendPasswordReset: suspend (email: String) -> Result<Unit>,
    onDeleteUser: suspend (targetUser: AppUser) -> Result<Unit>,
    onExportQuickSignInForUser: (AppUser) -> Unit,
    onNotify: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var showAddForm by remember { mutableStateOf(false) }
    var createAuthWithPassword by remember { mutableStateOf(true) }
    var newEmail by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var isAdding by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }

    var selectedUserUid by remember { mutableStateOf<String?>(null) }
    var visibilityTargetUid by remember { mutableStateOf<String?>(null) }
    var credentialsTargetUid by remember { mutableStateOf<String?>(null) }
    var deleteConfirmUser by remember { mutableStateOf<AppUser?>(null) }
    var isDeletingUser by remember { mutableStateOf(false) }

    fun generateTempPassword(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return buildString(10) { repeat(10) { append(chars[rnd.nextInt(chars.length)]) } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Керування користувачами",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Створення акаунтів, видимість контактів, зміна пароля та експорт",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // 1. Add User (either Firebase Auth with password OR pending pre-add)
            OutlinedButton(
                onClick = {
                    showAddForm = !showAddForm
                    addError = null
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showAddForm) "Згорнути форму додавання" else "Додати користувача",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            AnimatedVisibility(
                visible = showAddForm,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val newEmailBiv = remember { BringIntoViewRequester() }
                        val newNameBiv = remember { BringIntoViewRequester() }
                        val newPasswordBiv = remember { BringIntoViewRequester() }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Створити акаунт у Firebase одразу",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (createAuthWithPassword) {
                                        "Реєструє email + пароль без виходу адміністратора"
                                    } else {
                                        "Попереднє додавання (статус «Очікує входу»)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = createAuthWithPassword,
                                onCheckedChange = {
                                    createAuthWithPassword = it
                                    addError = null
                                }
                            )
                        }

                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = {
                                newEmail = it
                                addError = null
                            },
                            label = { Text("Email") },
                            placeholder = { Text("example@gmail.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(newEmailBiv)
                                .onFocusChanged { if (it.isFocused) scope.launch { newEmailBiv.bringIntoView() } }
                        )
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Ім'я (необов'язково)") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(newNameBiv)
                                .onFocusChanged { if (it.isFocused) scope.launch { newNameBiv.bringIntoView() } }
                        )

                        AnimatedVisibility(visible = createAuthWithPassword) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = {
                                        newPassword = it
                                        addError = null
                                    },
                                    label = { Text("Пароль (мін. 6 символів)") },
                                    singleLine = true,
                                    visualTransformation = if (showNewPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    trailingIcon = {
                                        IconButton(onClick = { showNewPassword = !showNewPassword }) {
                                            Icon(
                                                imageVector = if (showNewPassword) Icons.Rounded.VisibilityOff
                                                else Icons.Rounded.Visibility,
                                                contentDescription = null
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bringIntoViewRequester(newPasswordBiv)
                                        .onFocusChanged { if (it.isFocused) scope.launch { newPasswordBiv.bringIntoView() } }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            newPassword = generateTempPassword()
                                            showNewPassword = true
                                            addError = null
                                        }
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Згенерувати пароль", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        if (addError != null) {
                            Text(
                                text = addError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = {
                                if (isAdding) return@Button
                                isAdding = true
                                addError = null
                                scope.launch {
                                    val res = if (createAuthWithPassword) {
                                        onProvisionNewUser(newEmail, newPassword, newName)
                                    } else {
                                        onAddPendingUser(newEmail, newName)
                                    }
                                    isAdding = false
                                    res.fold(
                                        onSuccess = { added ->
                                            newEmail = ""
                                            newName = ""
                                            newPassword = ""
                                            showAddForm = false
                                            val note = if (createAuthWithPassword) {
                                                "Створено в Firebase: ${added.label} (${added.email})"
                                            } else {
                                                "Додано: ${added.label} (${added.email})"
                                            }
                                            onNotify(note)
                                        },
                                        onFailure = { err ->
                                            addError = err.message ?: "Помилка додавання"
                                        }
                                    )
                                }
                            },
                            enabled = !isAdding && newEmail.isNotBlank() &&
                                (!createAuthWithPassword || newPassword.length >= 6),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isAdding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (createAuthWithPassword) "Створення..." else "Додавання...")
                            } else {
                                Text(
                                    if (createAuthWithPassword) "Створити акаунт у Firebase"
                                    else "Зберегти (очікує входу)"
                                )
                            }
                        }
                    }
                }
            }

            // 2. All Users List
            Text(
                text = "Користувачі (${managedUsers.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (managedUsers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Інших користувачів поки немає. Додайте користувача вище.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    managedUsers.forEach { user ->
                        val othersForUser = allUsers.filter { it.uid != user.uid }
                        val effectiveContactsCount = if (user.isAdmin) {
                            othersForUser.size
                        } else if (user.allowedContacts == null) {
                            othersForUser.count { it.isAdmin }
                        } else {
                            othersForUser.count { candidate ->
                                user.allowedContacts.any { candidate.matchesIdentifier(it) }
                            }
                        }

                        val rowShape = RoundedCornerShape(14.dp)
                        Surface(
                            shape = rowShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .clickable { selectedUserUid = user.uid }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = user.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (!user.isPending) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        ) {
                                            Text(
                                                 text = if (!user.isPending) "Активний" else "Очікує входу",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (!user.isPending) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    if (user.email.isNotBlank()) {
                                        Text(
                                            text = user.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = "Доступних контактів: $effectiveContactsCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(Modifier.width(8.dp))

                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Дії з користувачем",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    // Per-User Actions Hub Dialog
    val activeSelectedUser = selectedUserUid?.let { id -> managedUsers.firstOrNull { it.uid == id } }
    if (activeSelectedUser != null) {
        Dialog(onDismissRequest = { selectedUserUid = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = activeSelectedUser.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeSelectedUser.email.isNotBlank()) {
                        Text(
                            text = activeSelectedUser.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    OutlinedButton(
                        onClick = {
                            val uid = activeSelectedUser.uid
                            selectedUserUid = null
                            visibilityTargetUid = uid
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Видимість контактів")
                    }

                    OutlinedButton(
                        onClick = {
                            val uid = activeSelectedUser.uid
                            selectedUserUid = null
                            credentialsTargetUid = uid
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Змінити Email / пароль / ім'я")
                    }

                    Button(
                        onClick = {
                            val target = activeSelectedUser
                            selectedUserUid = null
                            onExportQuickSignInForUser(target)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Експорт швидкого входу (.json)")
                    }

                    if (!activeSelectedUser.isAdmin) {
                        OutlinedButton(
                            onClick = {
                                val target = activeSelectedUser
                                selectedUserUid = null
                                deleteConfirmUser = target
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Видалити користувача", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { selectedUserUid = null }) {
                            Text("Закрити")
                        }
                    }
                }
            }
        }
    }

    // 3. Per-User Visibility Matrix Dialog
    val editingVisibilityUser = visibilityTargetUid?.let { targetId ->
        managedUsers.firstOrNull { it.uid == targetId }
    }
    if (editingVisibilityUser != null) {
        val candidates = remember(allUsers, editingVisibilityUser.uid) {
            allUsers.filter { it.uid != editingVisibilityUser.uid }
                .sortedWith(
                    compareByDescending<AppUser> { it.isAdmin }
                        .thenBy { it.isPending }
                        .thenBy { it.label.lowercase() }
                )
        }

        UserVisibilityMatrixDialog(
            targetUser = editingVisibilityUser,
            candidates = candidates,
            onDismiss = { visibilityTargetUid = null },
            onSave = { selectedKeys ->
                scope.launch {
                    val res = onUpdateAllowedContacts(editingVisibilityUser.uid, selectedKeys)
                    res.fold(
                        onSuccess = {
                            visibilityTargetUid = null
                            onNotify("Видимість для «${editingVisibilityUser.label}» збережено")
                        },
                        onFailure = { err ->
                            onNotify(err.message ?: "Помилка збереження доступу")
                        }
                    )
                }
            }
        )
    }

    // 4. Edit User Email / Password / Display Name Dialog
    val editingCredsUser = credentialsTargetUid?.let { targetId ->
        managedUsers.firstOrNull { it.uid == targetId }
    }
    if (editingCredsUser != null) {
        EditUserCredentialsDialog(
            targetUser = editingCredsUser,
            onDismiss = { credentialsTargetUid = null },
            onSave = { name, email, curPass, newPass ->
                onUpdateUserCredentials(editingCredsUser, name, email, curPass, newPass)
            },
            onSendPasswordReset = { email -> onSendPasswordReset(email) },
            onDone = { msg ->
                credentialsTargetUid = null
                onNotify(msg)
            }
        )
    }

    // 5. Delete User Confirmation (explicitly preserves «Додав:» attribution on shared lists)
    deleteConfirmUser?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isDeletingUser) deleteConfirmUser = null },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Видалити користувача?") },
            text = {
                Text(
                    "Користувача «${target.label}» (${target.email}) буде видалено зі списку профілів і контактів.\n\nПідпис «Додав: ${target.label}» та історія переглядів у спільних і перехресних списках збережуться без змін."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingUser,
                    onClick = {
                        isDeletingUser = true
                        scope.launch {
                            val res = onDeleteUser(target)
                            isDeletingUser = false
                            deleteConfirmUser = null
                            res.fold(
                                onSuccess = {
                                    onNotify("Користувача «${target.label}» видалено (історію збережено)")
                                },
                                onFailure = { err ->
                                    onNotify(err.message ?: "Помилка видалення користувача")
                                }
                            )
                        }
                    }
                ) {
                    Text(
                        text = if (isDeletingUser) "Видалення..." else "Видалити",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingUser,
                    onClick = { deleteConfirmUser = null }
                ) {
                    Text("Скасувати")
                }
            }
        )
    }
}

@Composable
private fun EditUserCredentialsDialog(
    targetUser: AppUser,
    onDismiss: () -> Unit,
    onSave: suspend (newName: String, newEmail: String, curPass: String, newPass: String) -> Result<String>,
    onSendPasswordReset: suspend (email: String) -> Result<Unit>,
    onDone: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var nameInput by remember(targetUser.uid) { mutableStateOf(targetUser.displayName) }
    var emailInput by remember(targetUser.uid) { mutableStateOf(targetUser.email) }
    var currentPassInput by remember(targetUser.uid) { mutableStateOf("") }
    var newPassInput by remember(targetUser.uid) { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val emailChanged = emailInput.trim().lowercase() != targetUser.normalizedEmail
    val needsCurrentPassword = !targetUser.isPending && (emailChanged || newPassInput.isNotBlank())

    Dialog(onDismissRequest = { if (!isSaving) onDismiss() }) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val nameBiv = remember { BringIntoViewRequester() }
                val emailBiv = remember { BringIntoViewRequester() }
                val currentPassBiv = remember { BringIntoViewRequester() }
                val newPassBiv = remember { BringIntoViewRequester() }

                Text(
                    text = "Редагувати користувача",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (targetUser.isPending) {
                        "Користувач очікує входу. Можна змінити ім'я/email або одразу задати пароль для створення акаунту в Firebase Auth."
                    } else {
                        "Для зміни Email або пароля в Firebase Auth вкажіть поточний пароль користувача або надішліть лист скидання пароля."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Ім'я користувача") },
                    singleLine = true,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(nameBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { nameBiv.bringIntoView() } }
                )

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        errorText = null
                    },
                    label = { Text("Email") },
                    singleLine = true,
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(emailBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { emailBiv.bringIntoView() } }
                )

                if (!targetUser.isPending) {
                        OutlinedTextField(
                            value = currentPassInput,
                            onValueChange = {
                                currentPassInput = it
                                errorText = null
                            },
                            label = { Text("Поточний пароль (для зміни Email/пароля)") },
                            singleLine = true,
                            enabled = !isSaving,
                            visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showPasswords = !showPasswords }) {
                                    Icon(
                                        imageVector = if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(currentPassBiv)
                                .onFocusChanged { if (it.isFocused) scope.launch { currentPassBiv.bringIntoView() } }
                        )
                }

                OutlinedTextField(
                    value = newPassInput,
                    onValueChange = {
                        newPassInput = it
                        errorText = null
                    },
                    label = {
                        Text(
                            if (targetUser.isPending) "Пароль (необов'язково — створить Auth акаунт)"
                            else "Новий пароль (необов'язково, мін. 6 симв.)"
                        )
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(newPassBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { newPassBiv.bringIntoView() } }
                )

                if (!targetUser.isPending && targetUser.email.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            isSaving = true
                            errorText = null
                            scope.launch {
                                val res = onSendPasswordReset(targetUser.email)
                                isSaving = false
                                res.fold(
                                    onSuccess = { onDone("Лист скидання пароля надіслано на ${targetUser.email}") },
                                    onFailure = { errorText = it.message ?: "Помилка надсилання листа" }
                                )
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Надіслати лист скидання пароля", style = MaterialTheme.typography.labelMedium)
                    }
                }

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (needsCurrentPassword && currentPassInput.isBlank()) {
                                errorText = "Вкажіть поточний пароль користувача"
                                return@Button
                            }
                            isSaving = true
                            errorText = null
                            scope.launch {
                                val res = onSave(nameInput, emailInput, currentPassInput, newPassInput)
                                isSaving = false
                                res.fold(
                                    onSuccess = { msg -> onDone(msg) },
                                    onFailure = { err -> errorText = err.message ?: "Помилка оновлення" }
                                )
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Зберегти")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserVisibilityMatrixDialog(
    targetUser: AppUser,
    candidates: List<AppUser>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val initialSelected = remember(targetUser.uid, targetUser.allowedContacts, candidates) {
        candidates.filter { candidate ->
            if (targetUser.allowedContacts == null) {
                candidate.isAdmin
            } else {
                targetUser.allowedContacts.any { entry -> candidate.matchesIdentifier(entry) }
            }
        }.map { it.contactKey }.toSet()
    }

    var selectedKeys by remember(targetUser.uid, initialSelected) {
        mutableStateOf(initialSelected)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Контакти: ${targetUser.label}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Оберіть, кого «${targetUser.label}» може бачити та з ким ділитися списками й рекомендаціями.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (candidates.isEmpty()) {
                    Text(
                        text = "Немає інших користувачів для налаштування.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        candidates.forEach { candidate ->
                            val key = candidate.contactKey
                            val isChecked = selectedKeys.contains(key)
                            val rowShape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable {
                                        selectedKeys = if (isChecked) {
                                            selectedKeys - key
                                        } else {
                                            selectedKeys + key
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedKeys = if (checked) {
                                            selectedKeys + key
                                        } else {
                                            selectedKeys - key
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = candidate.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (candidate.isAdmin) {
                                            Text(
                                                text = "• Адмін",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (candidate.isPending) {
                                            Text(
                                                text = "• Очікує",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (candidate.email.isNotBlank()) {
                                        Text(
                                            text = candidate.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(selectedKeys.toList()) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Зберегти")
                    }
                }
            }
        }
    }
}
