// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.StorageProblem

/** Says why something could not be stored or opened, and what helps. The words of the system are in the log only. */
@Composable
fun StorageDialog(error: StorageException, onClose: () -> Unit) {
    val text = when (error.problem) {
        StorageProblem.FULL -> R.string.road_no_space
        StorageProblem.DENIED -> R.string.storage_denied
        StorageProblem.DEVICE -> R.string.storage_device
        StorageProblem.OTHER, null -> R.string.storage_other
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (error.failedRead) R.string.storage_read_failed else R.string.storage_write_failed)) },
        text = { Text(stringResource(text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    )
}

/** A stored file is damaged or newer. A damaged one can be set aside, nothing is deleted. Its name would tell the district. */
@Composable
fun DamagedDialog(error: StorageException, onSetAside: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.storage_title)) },
        text = {
            Text(
                stringResource(if (error.newer) R.string.storage_newer else R.string.storage_damaged),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            if (error.newer) TextButton(onClose) { Text(stringResource(R.string.close)) }
            else TextButton(onSetAside) { Text(stringResource(R.string.storage_aside)) }
        },
        dismissButton = if (error.newer) null else {
            { TextButton(onClose) { Text(stringResource(R.string.close)) } }
        },
    )
}
