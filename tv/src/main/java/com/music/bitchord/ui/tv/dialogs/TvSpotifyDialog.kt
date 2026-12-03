package com.music.bitchord.ui.tv.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.tv.components.TvDialog
import com.music.bitchord.ui.tv.components.TvDialogButton
import com.music.bitchord.ui.tv.components.TvListHeader
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.components.TvTextField
import com.music.bitchord.ui.tv.components.tvInitialFocus

private fun onOff(value: Boolean) = if (value) "On" else "Off"

/**
 * Spotify Canvas: the short looping videos some tracks show behind Now
 * Playing. There is no public API for it, so this runs on the listener's own
 * `sp_dc` session cookie, pasted in by hand — the same [AppSettings] flows
 * the phone's Spotify screen reads and writes, so a token or a toggle set
 * here or there agrees either way.
 */
@Composable
fun TvSpotifyDialog(onDismiss: () -> Unit) {
    val token by AppSettings.spotifySpdcToken.collectAsState()
    val disabled by AppSettings.disableSpotifyCanvas.collectAsState()
    val autoHide by AppSettings.spotifyCanvasAutoHide.collectAsState()
    val prioritize by AppSettings.prioritizeSpotifyCanvas.collectAsState()
    var tokenInput by remember(token) { mutableStateOf(token) }

    TvDialog(
        title = "Spotify Canvas",
        message = "Shows the short looping video some tracks have on Spotify, behind Now Playing.",
        width = 520.dp,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            TvListRow(
                title = "Spotify Canvas",
                value = onOff(!disabled),
                modifier = Modifier.tvInitialFocus(),
                onClick = { AppSettings.setDisableSpotifyCanvas(!disabled) },
            )
            TvListRow(
                title = "Auto-Hide Player",
                subtitle = "Fades the player out of the way while a Canvas plays.",
                value = onOff(autoHide),
                enabled = !disabled,
                onClick = { AppSettings.setSpotifyCanvasAutoHide(!autoHide) },
            )
            TvListRow(
                title = "Prioritize Over Cover Art",
                subtitle = "Shows Canvas even for a song whose own cover art has one too.",
                value = onOff(prioritize),
                enabled = !disabled,
                onClick = { AppSettings.setPrioritizeSpotifyCanvas(!prioritize) },
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        TvListHeader("sp_dc Token")
        TvTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            placeholder = "sp_dc cookie value",
            modifier = Modifier.tvInitialFocus(false),
        )
        Spacer(modifier = Modifier.height(10.dp))
        TvDialogButton(
            text = "Save",
            enabled = tokenInput != token,
            onClick = { AppSettings.setSpotifySpdcToken(tokenInput.trim()) },
        )

        Spacer(modifier = Modifier.height(18.dp))
        TvDialogButton(text = "Done", onClick = onDismiss)
    }
}
