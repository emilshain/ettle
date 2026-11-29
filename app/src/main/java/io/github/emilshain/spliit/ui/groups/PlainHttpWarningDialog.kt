package io.github.emilshain.spliit.ui.groups

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.emilshain.spliit.domain.ServerInstance

/**
 * The one-time question asked before the app first talks to a plain-http instance.
 *
 * Not a warning about a bad address: an instance on a home network over http is a real setup.
 * It is the cost that has to be named — the group's names and amounts are readable by anyone on
 * the network — so the choice is informed rather than silent.
 */
@Composable
fun PlainHttpWarningDialog(
    instanceUrl: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.LockOpen, contentDescription = null) },
        title = { Text("Unencrypted connection") },
        text = {
            Text(
                "Group names and amounts sent to ${ServerInstance.displayName(instanceUrl)} " +
                    "travel over plain http, so anyone on the same network can read them. " +
                    "Continue only if you trust this network and this server.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Continue") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
