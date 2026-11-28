package ie.griffith.digitalatlas.ui.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ie.griffith.digitalatlas.R
import ie.griffith.digitalatlas.data.local.AdditionType
import ie.griffith.digitalatlas.data.local.UserAddition
import ie.griffith.digitalatlas.ui.components.EmptyState
import java.text.DateFormat
import java.util.Date

//long enough for a short heading, short enough to fit on one line of the card
private const val MAX_TITLE_LENGTH = 60
//room for a proper tip or fact without turning into an essay
private const val MAX_TEXT_LENGTH = 500

//the text and icon shown for each type
@StringRes
private fun AdditionType.labelRes(): Int = when (this) {
    AdditionType.FACT -> R.string.addition_type_fact
    AdditionType.TIP -> R.string.addition_type_tip
}

private fun AdditionType.icon(): ImageVector = when (this) {
    AdditionType.FACT -> Icons.Outlined.Info
    AdditionType.TIP -> Icons.Outlined.Lightbulb
}

//the "my additions" tab: the user's own facts and tips about this place,
//with full create, read, update and delete on the user_additions table
@Composable
fun AdditionsTab(
    //null while the database is still loading
    additions: List<UserAddition>?,
    onAdd: (AdditionType, String, String) -> Unit,
    onUpdate: (UserAddition, AdditionType, String, String) -> Unit,
    onDelete: (UserAddition) -> Unit
) {
    //which dialog is open. ids instead of whole objects so rememberSaveable can keep them,
    //which means an open dialog is still open after rotating the phone
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            additions == null -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            additions.isEmpty() -> EmptyState(
                icon = Icons.Outlined.EditNote,
                title = stringResource(R.string.additions_placeholder_title),
                message = stringResource(R.string.additions_placeholder_message),
                actionLabel = stringResource(R.string.add_addition_title),
                onAction = { showAddDialog = true }
            )
            else -> {
                //bottom padding so the add button never covers the last card
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(additions, key = { it.id }) { addition ->
                        AdditionItem(
                            addition = addition,
                            onEdit = { editingId = addition.id },
                            onDelete = { deletingId = addition.id },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                    text = { Text(text = stringResource(R.string.add_addition)) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }

    if (showAddDialog) {
        AdditionDialog(
            existing = null,
            onDismiss = { showAddDialog = false },
            onSave = { type, title, text ->
                onAdd(type, title, text)
                showAddDialog = false
            }
        )
    }
    //looking the addition up by id, if it was deleted in the meantime the dialog just doesn't show
    additions?.find { it.id == editingId }?.let { addition ->
        AdditionDialog(
            existing = addition,
            onDismiss = { editingId = null },
            onSave = { type, title, text ->
                onUpdate(addition, type, title, text)
                editingId = null
            }
        )
    }
    additions?.find { it.id == deletingId }?.let { addition ->
        DeleteAdditionDialog(
            addition = addition,
            onDismiss = { deletingId = null },
            onConfirm = {
                onDelete(addition)
                deletingId = null
            }
        )
    }
}

//one fact or tip as a card, the two icons on the right edit or delete it
@Composable
private fun AdditionItem(
    addition: UserAddition,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                TypeLabel(type = addition.type)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = addition.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = addition.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                //showing "edited" instead of "added" once it has been changed
                val edited = addition.editedAt > addition.createdAt
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM)
                    .format(Date(if (edited) addition.editedAt else addition.createdAt))
                Text(
                    text = stringResource(if (edited) R.string.edited_on else R.string.added_on, date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            //descriptions include the title so a screen reader says "edit best chipper", not just "edit"
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.edit_addition_cd, addition.title)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete_addition_cd, addition.title)
                )
            }
        }
    }
}

//small coloured label so facts and tips can be told apart at a glance
@Composable
private fun TypeLabel(type: AdditionType) {
    val tip = type == AdditionType.TIP
    Surface(
        shape = RoundedCornerShape(50),
        color = if (tip) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (tip) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = type.icon(), contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(type.labelRes()), style = MaterialTheme.typography.labelMedium)
        }
    }
}

//one dialog for both adding and editing. existing is null when adding a new one
@Composable
private fun AdditionDialog(
    existing: UserAddition?,
    onDismiss: () -> Unit,
    onSave: (AdditionType, String, String) -> Unit
) {
    //starting from the current values when editing. rememberSaveable keeps what the user typed
    //if the phone is rotated, keyed by id so opening a different one starts fresh
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: AdditionType.FACT) }
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var text by rememberSaveable(existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    //validation: both boxes need something in them (spaces don't count) before it can be saved
    val canSave = title.isNotBlank() && text.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (existing == null) R.string.add_addition_title else R.string.edit_addition_title))
        },
        text = {
            Column {
                //filter chips so only one type can be picked, same as the pin status in the pinned tab
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdditionType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(text = stringResource(option.labelRes())) },
                            leadingIcon = {
                                Icon(imageVector = option.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    //stopping at the limit instead of letting the user type past it
                    onValueChange = { if (it.length <= MAX_TITLE_LENGTH) title = it },
                    label = { Text(text = stringResource(R.string.addition_title_label)) },
                    placeholder = { Text(text = stringResource(R.string.addition_title_hint)) },
                    supportingText = {
                        Text(text = stringResource(R.string.note_counter, title.length, MAX_TITLE_LENGTH))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_TEXT_LENGTH) text = it },
                    label = { Text(text = stringResource(R.string.addition_text_label)) },
                    placeholder = { Text(text = stringResource(R.string.addition_text_hint)) },
                    supportingText = {
                        Text(text = stringResource(R.string.note_counter, text.length, MAX_TEXT_LENGTH))
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            //greyed out until both boxes are filled in
            TextButton(onClick = { onSave(type, title, text) }, enabled = canSave) {
                Text(text = stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

//asking before deleting, since there's no way to get it back
@Composable
private fun DeleteAdditionDialog(
    addition: UserAddition,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Outlined.Delete, contentDescription = null) },
        title = { Text(text = stringResource(R.string.delete_addition_title, addition.title)) },
        text = { Text(text = stringResource(R.string.delete_addition_message)) },
        confirmButton = {
            //red text so it's clear this button deletes something
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(text = stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}