package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.i18n.AppStrings
import com.example.ui.DiagnosticFlowState
import com.example.ui.GuidedDraftState
import com.example.ui.SolverStepPhase
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GuidedProblemSolver
import com.example.ui.components.GuidedSolverInputTab
import com.example.util.ImageProcessor
import com.example.util.ProcessedSolutionImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedSolverWorkspaceScreen(
    strings: AppStrings,
    draft: GuidedDraftState,
    flowState: DiagnosticFlowState,
    onBack: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onQuestionChange: (String) -> Unit,
    onInsertMathSymbol: (String) -> Unit,
    onAppendVoiceTranscript: (String) -> Unit,
    onAttachmentsProcessing: (Boolean) -> Unit,
    onAddAttachments: (List<ProcessedSolutionImage>) -> Unit,
    onRotateAttachment: (Int, ProcessedSolutionImage) -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onLoadSample: () -> Unit,
    onRunGuidedAnalysis: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localWarning by remember { mutableStateOf<String?>(null) }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var activePreviewPhaseIndex by rememberSaveable { mutableIntStateOf(0) }

    // Zero-permission multi-photo Android Photo Picker (up to 5 pages)
    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
    ) { uris ->
        if (uris.isNotEmpty()) {
            localWarning = null
            onAttachmentsProcessing(true)
            scope.launch {
                val processed = mutableListOf<ProcessedSolutionImage>()
                var failedCount = 0
                uris.forEachIndexed { idx, uri ->
                    ImageProcessor.loadAndCompress(
                        context = context,
                        uri = uri,
                        sourceLabel = "Photo ${draft.attachments.size + idx + 1}",
                    ).fold(
                        onSuccess = { processed.add(it) },
                        onFailure = { failedCount++ },
                    )
                }
                onAddAttachments(processed)
                if (failedCount > 0) {
                    localWarning = if (strings.language.code == "ar") {
                        "تعذر قراءة $failedCount من الصور المختارة."
                    } else {
                        "Could not read $failedCount selected image(s)."
                    }
                }
            }
        }
    }

    // Zero-permission SAF PDF picker
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            localWarning = null
            onAttachmentsProcessing(true)
            scope.launch {
                ImageProcessor.loadPdfPages(context, uri, maxPages = 4).fold(
                    onSuccess = { pages -> onAddAttachments(pages) },
                    onFailure = { err ->
                        onAttachmentsProcessing(false)
                        localWarning = err.localizedMessage ?: "Unable to read PDF pages."
                    },
                )
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            localWarning = null
            onAttachmentsProcessing(true)
            scope.launch {
                ImageProcessor.loadAndCompress(
                    context = context,
                    uri = uri,
                    sourceLabel = "Camera ${draft.attachments.size + 1}",
                ).fold(
                    onSuccess = { onAddAttachments(listOf(it)) },
                    onFailure = { err ->
                        onAttachmentsProcessing(false)
                        localWarning = err.localizedMessage ?: "Unable to process captured photo."
                    },
                )
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            ImageProcessor.createTempCaptureUriSafe(context).fold(
                onSuccess = { uri ->
                    pendingCameraUri = uri
                    try {
                        cameraLauncher.launch(uri)
                    } catch (e: Exception) {
                        localWarning = e.localizedMessage ?: strings.cameraPermissionDenied
                    }
                },
                onFailure = { e ->
                    localWarning = e.localizedMessage ?: strings.cameraPermissionDenied
                },
            )
        } else {
            localWarning = strings.cameraPermissionDenied
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val transcript = matches?.firstOrNull().orEmpty()
            if (transcript.isNotBlank()) {
                onAppendVoiceTranscript(transcript)
            }
        }
    }

    val isAnalyzing = flowState is DiagnosticFlowState.Loading
    val activeTab = GuidedSolverInputTab.fromIndex(selectedTabIndex)
    val activePhase = SolverStepPhase.fromIndex(activePreviewPhaseIndex)

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.guidedWorkspaceTitle, maxLines = 1) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("guided_workspace_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        selectedTabIndex = GuidedSolverInputTab.TEXT.index
                        activePreviewPhaseIndex = SolverStepPhase.UNDERSTAND.index
                        onLoadSample()
                    },
                    enabled = !isAnalyzing,
                    modifier = Modifier.testTag("guided_sample_button"),
                ) {
                    Text(strings.guidedSampleButton)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        GuidedProblemSolver(
            strings = strings,
            draft = draft,
            selectedTab = activeTab,
            onSelectTab = { selectedTabIndex = it.index },
            activePhase = activePhase,
            onSelectPhase = { activePreviewPhaseIndex = it.index },
            isProcessing = isAnalyzing,
            onSelectSubject = onSelectSubject,
            onQuestionChange = {
                if (flowState is DiagnosticFlowState.Error) onDismissError()
                onQuestionChange(it)
            },
            onInsertMathSymbol = onInsertMathSymbol,
            onVoiceExplainClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE,
                        if (strings.language.code == "ar") "ar-EG" else "en-US",
                    )
                    putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceListeningHint)
                }
                try {
                    speechLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    localWarning = strings.voiceNotAvailable
                } catch (e: Exception) {
                    localWarning = e.localizedMessage ?: strings.voiceNotAvailable
                }
            },
            onCameraCaptureClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    ImageProcessor.createTempCaptureUriSafe(context).fold(
                        onSuccess = { uri ->
                            pendingCameraUri = uri
                            try {
                                cameraLauncher.launch(uri)
                            } catch (e: Exception) {
                                localWarning = e.localizedMessage ?: strings.cameraPermissionDenied
                            }
                        },
                        onFailure = { e ->
                            localWarning = e.localizedMessage ?: strings.cameraPermissionDenied
                        },
                    )
                } else {
                    try {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    } catch (e: Exception) {
                        localWarning = e.localizedMessage ?: strings.cameraPermissionDenied
                    }
                }
            },
            onPickPhotosClick = {
                try {
                    multiPhotoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                } catch (_: ActivityNotFoundException) {
                    localWarning = "Photo picker is unavailable on this device."
                } catch (e: Exception) {
                    localWarning = e.localizedMessage ?: "Photo picker is unavailable on this device."
                }
            },
            onPickPdfClick = {
                try {
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                } catch (_: ActivityNotFoundException) {
                    localWarning = "Document picker is unavailable on this device."
                } catch (e: Exception) {
                    localWarning = e.localizedMessage ?: "Document picker is unavailable on this device."
                }
            },
            onRotateAttachment = onRotateAttachment,
            onRemoveAttachment = onRemoveAttachment,
            primaryActionLabel = strings.modeAButton,
            onPrimaryActionClick = onRunGuidedAnalysis,
            headerBannerContent = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                                    ),
                                ),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondary,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(22.dp),
                                )
                            }
                            Text(
                                text = strings.guidedWorkspaceSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (flowState is DiagnosticFlowState.Error) {
                        ErrorBanner(
                            title = strings.genericErrorTitle,
                            message = flowState.message,
                            onDismiss = onDismissError,
                        )
                    }
                    if (!localWarning.isNullOrBlank()) {
                        ErrorBanner(
                            title = strings.genericErrorTitle,
                            message = localWarning.orEmpty(),
                            onDismiss = { localWarning = null },
                        )
                    }

                    if (flowState is DiagnosticFlowState.Loading) {
                        val stageText = when (flowState.stage) {
                            0 -> strings.guidedLoadingReading
                            else -> strings.guidedLoadingPlan
                        }
                        val progress = ((flowState.stage + 1) / 3f).coerceIn(0.25f, 0.92f)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                    Text(
                                        text = stageText,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
}
