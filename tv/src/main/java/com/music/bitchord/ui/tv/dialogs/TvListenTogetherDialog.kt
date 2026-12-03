package com.music.bitchord.ui.tv.dialogs

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.listentogether.PartyMember
import com.music.bitchord.ui.tv.components.TvDialog
import com.music.bitchord.ui.tv.components.TvDialogButton
import com.music.bitchord.ui.tv.components.TvListHeader
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.components.TvTextField
import com.music.bitchord.ui.tv.components.tvInitialFocus
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvType
import androidx.compose.material3.Text
import kotlinx.coroutines.launch

private enum class TvPartyStep { Menu, Join }

/**
 * Listen Together on a TV: usually the host of the room rather than a guest,
 * so this leads with hosting and keeps joining one step away, behind "Join a
 * Party". The business logic is the same [ListenTogether] singleton the phone
 * app drives — a party started here and one started on a phone are
 * interchangeable, and either can join the other.
 */
@Composable
fun TvListenTogetherDialog(
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onDismiss: () -> Unit,
) {
    val state by ListenTogether.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var step by remember { mutableStateOf(TvPartyStep.Menu) }
    var codeInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingKick by remember { mutableStateOf<PartyMember?>(null) }

    if (!signedIn) {
        TvDialog(
            title = "Listen Together",
            message = "Sign in to your YouTube Music account to host or join a party.",
            onDismissRequest = onDismiss,
        ) {
            TvDialogButton(
                text = "Sign In",
                onClick = {
                    onDismiss()
                    onSignIn()
                },
                modifier = Modifier.tvInitialFocus(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            TvDialogButton(text = "Not Now", onClick = onDismiss)
        }
        return
    }

    if (state.inParty) {
        val code = state.code.orEmpty()
        val you = state.you
        TvDialog(
            title = "Listen Together",
            message = when (state.connection) {
                ListenTogether.Connection.LIVE ->
                    "Code $code · ${state.members.size} of ${state.maxMembers} connected"
                ListenTogether.Connection.CONNECTING -> "Reconnecting…"
                ListenTogether.Connection.OFFLINE -> "Not connected"
            },
            width = 520.dp,
            onDismissRequest = onDismiss,
        ) {
            TvDialogButton(
                text = "Copy Invite Code",
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.tvInitialFocus(),
            )
            Spacer(modifier = Modifier.height(14.dp))
            TvListHeader("In this party")
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                state.members.forEach { member ->
                    val canKick = you?.isHost == true && !member.isHost
                    TvListRow(
                        title = member.displayName.ifBlank { "Guest" },
                        value = when {
                            member.isHost -> "Host"
                            !member.connected -> "Away"
                            else -> null
                        },
                        leadingIcon = Icons.Rounded.Person,
                        enabled = canKick,
                        onClick = { if (canKick) pendingKick = member },
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            TvDialogButton(
                text = "Leave Party",
                destructive = true,
                onClick = {
                    scope.launch { ListenTogether.leaveParty() }
                    onDismiss()
                },
            )
        }

        pendingKick?.let { member ->
            TvDialog(
                title = "Remove ${member.displayName.ifBlank { "this guest" }}?",
                message = "They can rejoin later with the same code.",
                onDismissRequest = { pendingKick = null },
            ) {
                TvDialogButton(
                    text = "Remove",
                    destructive = true,
                    onClick = {
                        ListenTogether.kick(member.memberId)
                        pendingKick = null
                    },
                    modifier = Modifier.tvInitialFocus(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                TvDialogButton(text = "Cancel", onClick = { pendingKick = null })
            }
        }
        return
    }

    when (step) {
        TvPartyStep.Menu -> TvDialog(
            title = "Listen Together",
            message = "Host a party so every device in the room hears the same music together, or join one with a code.",
            onDismissRequest = onDismiss,
        ) {
            TvDialogButton(
                text = if (busy) "Starting…" else "Host a Party",
                enabled = !busy,
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        val result = ListenTogether.createParty()
                        busy = false
                        result.onFailure { error = it.message ?: "Couldn't start the party." }
                    }
                },
                modifier = Modifier.tvInitialFocus(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            TvDialogButton(
                text = "Join a Party",
                enabled = !busy,
                onClick = {
                    error = null
                    step = TvPartyStep.Join
                },
            )
            errorText(error)
            Spacer(modifier = Modifier.height(6.dp))
            TvDialogButton(text = "Cancel", onClick = onDismiss)
        }

        TvPartyStep.Join -> TvDialog(
            title = "Join a Party",
            message = "Enter the code shown on the host's screen.",
            onDismissRequest = { step = TvPartyStep.Menu },
        ) {
            TvTextField(
                value = codeInput,
                onValueChange = { codeInput = it.uppercase().take(8) },
                placeholder = "Code",
                modifier = Modifier.tvInitialFocus(),
                onImeAction = {
                    if (codeInput.isNotBlank() && !busy) {
                        busy = true
                        error = null
                        scope.launch {
                            val result = ListenTogether.joinParty(codeInput.trim())
                            busy = false
                            result.onFailure { error = it.message ?: "Couldn't join that party." }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
            TvDialogButton(
                text = if (busy) "Joining…" else "Join",
                enabled = !busy && codeInput.isNotBlank(),
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        val result = ListenTogether.joinParty(codeInput.trim())
                        busy = false
                        result.onFailure { error = it.message ?: "Couldn't join that party." }
                    }
                },
            )
            errorText(error)
            Spacer(modifier = Modifier.height(6.dp))
            TvDialogButton(text = "Back", onClick = { step = TvPartyStep.Menu })
        }
    }
}

@Composable
private fun errorText(error: String?) {
    if (error.isNullOrBlank()) return
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = error,
        style = TvType.Caption.copy(fontWeight = FontWeight.SemiBold),
        color = TvGlass.Destructive,
        textAlign = TextAlign.Center,
    )
}
