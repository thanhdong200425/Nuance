package com.nuance.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.ui.components.ComparisonCallout
import com.nuance.app.ui.components.LookupCandidateCard
import com.nuance.app.ui.components.ModeBadge
import com.nuance.app.ui.components.NuanceMotion
import com.nuance.app.ui.theme.NuanceTheme
import kotlinx.coroutines.launch

class ProcessTextActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selectedText = intent
            ?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val app = application as NuanceApplication
        val repo = app.container.repository

        setContent {
            val settings by repo.settings.collectAsState(initial = com.nuance.app.data.local.AppSettings())
            val audioState by repo.audioState.collectAsState()
            val scope = rememberCoroutineScope()

            var isLoading by remember { mutableStateOf(selectedText.isNotEmpty()) }
            var result by remember { mutableStateOf<LookupResponse?>(null) }
            var error by remember { mutableStateOf<String?>(null) }
            var savedTerms by remember { mutableStateOf<Set<String>>(emptySet()) }

            LaunchedEffect(selectedText) {
                if (selectedText.isEmpty()) return@LaunchedEffect
                isLoading = true
                error = null
                repo.lookup(selectedText)
                    .onSuccess {
                        result = it
                        isLoading = false
                    }
                    .onFailure {
                        error = it.message ?: "Tra cứu thất bại."
                        isLoading = false
                    }
            }

            NuanceTheme(themeMode = settings.themeMode) {
                ProcessTextModalHost(
                    selectedText = selectedText,
                    isLoading = isLoading,
                    result = result,
                    error = error,
                    savedTerms = savedTerms,
                    audioState = audioState,
                    onSaveCandidate = { candidate ->
                        scope.launch {
                            repo.saveCandidate(candidate, selectedText)
                            savedTerms = savedTerms + candidate.term.trim().lowercase()
                        }
                    },
                    onPlayAudio = { text, accent ->
                        scope.launch { repo.playAudio(text, accent) }
                    },
                    onOpenApp = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            },
                        )
                        finish()
                    },
                    onDismiss = {
                        repo.stopAudio()
                        finish()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProcessTextModalHost(
    selectedText: String,
    isLoading: Boolean,
    result: LookupResponse?,
    error: String?,
    savedTerms: Set<String>,
    audioState: AudioPlaybackState,
    onSaveCandidate: (LookupCandidate) -> Unit,
    onPlayAudio: (String, Accent) -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        ProcessTextSheetContent(
            selectedText = selectedText,
            isLoading = isLoading,
            result = result,
            error = error,
            savedTerms = savedTerms,
            audioState = audioState,
            onSaveCandidate = onSaveCandidate,
            onPlayAudio = onPlayAudio,
            onOpenApp = onOpenApp,
            onDismiss = onDismiss,
        )
    }
}

private data class SheetBodyState(
    val isLoading: Boolean,
    val error: String?,
    val result: LookupResponse?,
)

@Composable
fun ProcessTextSheetContent(
    selectedText: String,
    isLoading: Boolean,
    result: LookupResponse?,
    error: String?,
    savedTerms: Set<String>,
    audioState: AudioPlaybackState,
    onSaveCandidate: (LookupCandidate) -> Unit,
    onPlayAudio: (String, Accent) -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .animateContentSize(animationSpec = NuanceMotion.ExpandSpring)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "TRA VỚI NUANCE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            if (result != null) {
                ModeBadge(mode = result.mode)
            }
        }

        Text(
            text = selectedText.ifEmpty { "Chưa có văn bản được chọn" },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        AnimatedContent(
            targetState = SheetBodyState(isLoading = isLoading, error = error, result = result),
            contentKey = { Triple(it.isLoading, it.error, it.result?.id) },
            transitionSpec = { NuanceMotion.contentStateTransition() },
            label = "processTextBody",
        ) { body ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    body.isLoading -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Đang phân tích sắc thái & ví dụ…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    body.error != null -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = body.error,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }

                    body.result != null -> {
                        ComparisonCallout(noteVi = body.result.comparisonNoteVi)
                        body.result.candidates.forEach { candidate ->
                            LookupCandidateCard(
                                candidate = candidate,
                                isSaved = candidate.term.trim().lowercase() in savedTerms,
                                audioState = audioState,
                                onSave = { onSaveCandidate(candidate) },
                                onPlayAudio = onPlayAudio,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onOpenApp,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Mở Nuance", color = MaterialTheme.colorScheme.onSurface)
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text("Đóng")
            }
        }
    }
}
