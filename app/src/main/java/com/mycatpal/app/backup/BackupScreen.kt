package com.mycatpal.app.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import java.time.Instant
import java.time.ZoneId

/** Event callbacks of [BackupScreen]. */
data class BackupActions(
    val onBack: () -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onConfirmImport: () -> Unit = {},
    val onDismissImport: () -> Unit = {}
)

@Composable
fun BackupRoute(onBack: () -> Unit, viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON_MIME)) { uri ->
        uri?.let { viewModel.onExport(it.toString()) }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onImportFile(it.toString()) }
    }
    BackupScreen(
        state = state,
        actions = BackupActions(
            onBack = onBack,
            onExport = { createFile.launch(state.suggestedFileName) },
            // Some file managers label .json files as text or as generic binary data.
            onImport = { openFile.launch(arrayOf(JSON_MIME, "text/plain", "application/octet-stream")) },
            onConfirmImport = viewModel::onConfirmImport,
            onDismissImport = viewModel::onDismissImport
        )
    )
}

private const val JSON_MIME = "application/json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(state: BackupUiState, actions: BackupActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(stringResource(R.string.backup_export_text), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = actions.onExport, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_export))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(stringResource(R.string.backup_import_text), style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = actions.onImport, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_import))
            }
            Text(
                text = stringResource(R.string.backup_images_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.status?.let { StatusText(it) }
        }
    }

    state.pendingImport?.let { preview ->
        val date = mediumDateText(Instant.ofEpochMilli(preview.exportedAt).atZone(ZoneId.systemDefault()).toLocalDate())
        val foods = pluralStringResource(R.plurals.backup_food_count, preview.foodCount, preview.foodCount)
        val meals = pluralStringResource(R.plurals.history_meal_count, preview.entryCount, preview.entryCount)
        val text = if (preview.hasProfile) R.string.backup_confirm_text else R.string.backup_confirm_text_no_profile
        AlertDialog(
            onDismissRequest = actions.onDismissImport,
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(text, date, foods, meals)) },
            confirmButton = {
                TextButton(
                    onClick = actions.onConfirmImport,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.backup_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissImport) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }
}

@Composable
private fun StatusText(status: BackupStatus) {
    val isError = status !is BackupStatus.Exported && status !is BackupStatus.Imported
    Text(
        text = statusMessage(status),
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun statusMessage(status: BackupStatus): String = when (status) {
    is BackupStatus.Exported -> stringResource(
        R.string.backup_exported,
        pluralStringResource(R.plurals.backup_food_count, status.foodCount, status.foodCount),
        pluralStringResource(R.plurals.history_meal_count, status.entryCount, status.entryCount)
    )

    is BackupStatus.Imported -> stringResource(
        R.string.backup_imported,
        pluralStringResource(R.plurals.backup_food_count, status.foodCount, status.foodCount),
        pluralStringResource(R.plurals.history_meal_count, status.entryCount, status.entryCount)
    )

    BackupStatus.ReadFailed -> stringResource(R.string.backup_error_read)

    BackupStatus.WriteFailed -> stringResource(R.string.backup_error_write)

    is BackupStatus.Invalid -> when (status.issue.kind) {
        BackupIssue.Kind.NOT_A_BACKUP, BackupIssue.Kind.UNKNOWN_SCHEMA -> stringResource(
            R.string.backup_error_not_backup
        )

        BackupIssue.Kind.UNSUPPORTED_VERSION -> stringResource(R.string.backup_error_version)

        BackupIssue.Kind.INVALID_PROFILE -> stringResource(R.string.backup_error_profile)

        BackupIssue.Kind.INVALID_FOOD -> stringResource(R.string.backup_error_food, status.issue.position ?: 0)

        BackupIssue.Kind.INVALID_ENTRY -> stringResource(R.string.backup_error_entry, status.issue.position ?: 0)
    }
}

@Preview(showBackground = true)
@Composable
private fun BackupScreenPreview() {
    MyCatPalTheme {
        BackupScreen(
            state = BackupUiState(
                suggestedFileName = "mycatpal-backup-2026-12-16.json",
                status = BackupStatus.Invalid(BackupIssue(BackupIssue.Kind.INVALID_ENTRY, position = 3))
            ),
            actions = BackupActions()
        )
    }
}
