package com.music.bitchord.ui.tv.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.ui.tv.components.TvDialog
import com.music.bitchord.ui.tv.components.TvDialogButton
import com.music.bitchord.ui.tv.components.TvListHeader
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.components.TvTextField
import com.music.bitchord.ui.tv.components.tvInitialFocus
import com.music.bitchord.ui.tv.theme.TvGlass
import com.music.bitchord.ui.tv.theme.TvType
import kotlinx.coroutines.launch

private fun onOff(value: Boolean) = if (value) "On" else "Off"

/**
 * Sources: the addons and module indexes BitChord also searches and streams
 * from, tried before YouTube Music — plus Direct Source Stream, which belongs
 * beside them rather than in Sound, since it only changes how an addon
 * answer is raced against YouTube's.
 *
 * All of it runs on [SourceRegistry] and [AppSettings], the same objects the
 * phone's Sources screen drives, so an addon added on the TV shows up on the
 * phone and back.
 */
@Composable
fun TvSourcesDialog(onDismiss: () -> Unit) {
    val configs by SourceRegistry.configs.collectAsState()
    val directSource by AppSettings.directSourceStream.collectAsState()
    val party by ListenTogether.state.collectAsState()
    val scope = rememberCoroutineScope()

    var urlInput by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<SourceConfig?>(null) }

    fun addSource() {
        val url = urlInput.trim()
        if (url.isBlank() || adding) return
        adding = true
        error = null
        scope.launch {
            val result = SourceRegistry.identify(url)
            adding = false
            result
                .onSuccess { config ->
                    SourceRegistry.add(config)
                    urlInput = ""
                }
                .onFailure { error = it.message ?: "Couldn't add that source." }
        }
    }

    TvDialog(
        title = "Sources",
        message = "Addons and indexes BitChord also searches and streams from, tried before YouTube Music.",
        width = 520.dp,
        onDismissRequest = onDismiss,
    ) {
        if (configs.isNotEmpty()) {
            TvListHeader("Configured")
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                configs.forEachIndexed { index, config ->
                    TvListRow(
                        title = config.displayName,
                        subtitle = config.kind.label,
                        value = onOff(config.enabled),
                        modifier = Modifier.tvInitialFocus(index == 0),
                        onClick = { actionTarget = config },
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        TvTextField(
            value = urlInput,
            onValueChange = {
                urlInput = it
                error = null
            },
            placeholder = "Addon or index URL",
            modifier = Modifier.tvInitialFocus(configs.isEmpty()),
            onImeAction = ::addSource,
        )
        Spacer(modifier = Modifier.height(10.dp))
        TvDialogButton(
            text = if (adding) "Adding…" else "Add Source",
            enabled = !adding && urlInput.isNotBlank(),
            onClick = ::addSource,
        )
        if (!error.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = error.orEmpty(),
                style = TvType.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = TvGlass.Destructive,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        TvListHeader("Direct Source Stream")
        TvListRow(
            title = "Direct Source Stream",
            value = onOff(directSource),
            subtitle = if (party.inParty) {
                "Off for the length of a Listen Together party, to stay in sync."
            } else {
                "Waits for an addon's own answer instead of racing YouTube Music for every track."
            },
            enabled = !party.inParty,
            onClick = { AppSettings.setDirectSourceStream(!directSource) },
        )

        Spacer(modifier = Modifier.height(18.dp))
        TvDialogButton(text = "Done", onClick = onDismiss)
    }

    actionTarget?.let { config ->
        TvDialog(
            title = config.displayName,
            onDismissRequest = { actionTarget = null },
        ) {
            if (config.kind != SourceKind.YOUTUBE) {
                TvDialogButton(
                    text = if (config.enabled) "Turn Off" else "Turn On",
                    onClick = {
                        SourceRegistry.setEnabled(config.id, !config.enabled)
                        actionTarget = null
                    },
                    modifier = Modifier.tvInitialFocus(),
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (config.kind == SourceKind.ADDON || config.kind == SourceKind.CUSTOM_MODULE) {
                TvDialogButton(
                    text = "Remove",
                    destructive = true,
                    onClick = {
                        SourceRegistry.remove(config.id)
                        actionTarget = null
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            TvDialogButton(text = "Cancel", onClick = { actionTarget = null })
        }
    }
}
