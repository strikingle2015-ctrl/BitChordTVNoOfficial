package com.music.bitchord.ui.tv.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.tv.components.TvDialog
import com.music.bitchord.ui.tv.components.TvDialogButton
import com.music.bitchord.ui.tv.components.TvTextField
import com.music.bitchord.ui.tv.components.tvInitialFocus
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Paste a Spotify playlist link, match its songs on YouTube Music, keep the
 * result as a new playlist — the same [SpotifyImporter] the phone's paste
 * card uses, without its per-language disambiguation step, which needs more
 * typing than a remote is worth.
 */
@Composable
fun TvSpotifyImportDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    fun start() {
        if (working) return
        val id = SpotifyImporter.extractPlaylistId(link)
        if (id == null) {
            status = "That doesn't look like a Spotify playlist link."
            failed = true
            return
        }
        working = true
        failed = false
        status = "Fetching the playlist…"
        scope.launch {
            try {
                val (name, tracks) = SpotifyImporter.fetchPlaylistTracks(id)
                val (songs, missed) = SpotifyImporter.resolveToSongs(tracks, null) { completed, total ->
                    status = "Matching $completed of $total…"
                }
                if (songs.isEmpty()) {
                    status = "None of these songs could be matched on YouTube Music."
                    failed = true
                } else {
                    viewModel.createPlaylistWithVideoIds(
                        name,
                        PlaylistPrivacy.PRIVATE,
                        songs.map { it.videoId },
                        songs,
                    )
                    status = if (missed.isEmpty()) {
                        "Added “$name” with ${songs.size} songs."
                    } else {
                        "Added “$name” with ${songs.size} songs — ${missed.size} couldn't be matched."
                    }
                    done = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = e.message ?: "Couldn't import that playlist."
                failed = true
            }
            working = false
        }
    }

    TvDialog(
        title = "Import from Spotify",
        message = "Paste a Spotify playlist link. Its songs are matched on YouTube Music and kept as a new playlist.",
        onDismissRequest = onDismiss,
    ) {
        if (!done) {
            TvTextField(
                value = link,
                onValueChange = {
                    link = it
                    status = null
                    failed = false
                },
                placeholder = "https://open.spotify.com/playlist/…",
                modifier = Modifier.tvInitialFocus(),
                onImeAction = ::start,
            )
            Spacer(modifier = Modifier.height(16.dp))
            TvDialogButton(
                text = if (working) "Importing…" else "Import",
                enabled = !working && link.isNotBlank(),
                onClick = ::start,
            )
        }
        if (!status.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = status.orEmpty(),
                style = TvType.Caption,
                color = if (failed) TvGlass.Destructive else TvGlass.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        TvDialogButton(
            text = if (done) "Done" else "Cancel",
            onClick = onDismiss,
            modifier = if (done) Modifier.tvInitialFocus() else Modifier,
        )
    }
}
