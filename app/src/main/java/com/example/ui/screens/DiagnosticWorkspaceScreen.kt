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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.KnowledgeTaxonomy
import com.example.i18n.AppStrings
import com.example.ui.DiagnosticFlowState
import com.example.ui.WorkspaceDraftState
import com.example.ui.components.ErrorBanner
import com.example.util.ImageProcessor
import com.example.util.ProcessedSolutionImage
import kotlinx.coroutines.launch

@Composable
fun DiagnosticWorkspaceScreen(
    strings: AppStrings,
    draft: WorkspaceDraftState,
    diagnosticState: DiagnosticFlowState,
    onSelectSubject: (String) -> Unit,
    onOriginalQuestionChange: (String) -> Unit,
    onStudentAttemptChange: (String) -> Unit,
    onAppendVoiceTranscript: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearAttempt: () -> Unit,
    onImageProcessing: (Boolean) -> Unit,
    onImageReady: (ProcessedSolutionImage?) -> Unit,
    onRunDiagnosis: () -> Unit,
    onDismissError: () -> Unit,
    onSwitchToGuidedSolver: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localWarning by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            localWarning = null
            onImageProcessing(true)
            scope.launch {
                ImageProcessor.loadAndCompress(context, uri).fold(
                    onSuccess = { onImageReady(it) },
                    onFailure = {
                        onImageProcessing(false)
                        localWarning = it.localizedMessage ?: "Unable to read image."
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
            onImageProcessing(true)
            scope.launch {
                ImageProcessor.loadAndCompress(context, uri).fold(
                    onSuccess = { onImageReady(it) },
                    onFailure = {
                        onImageProcessing(false)
                        localWarning = it.localizedMessage ?: "Unable to process captured photo."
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

    val isDiagnosing = diagnosticState is DiagnosticFlowState.Loading

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.workspaceTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = strings.workspaceSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (onSwitchToGuidedSolver != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.switchToGuidedHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onSwitchToGuidedSolver,
                            modifier = Modifier.testTag("switch_to_guided_button"),
                        ) {
                            Text(strings.switchToGuidedAction, maxLines = 1)
                        }
                    }
                }
            }

            if (diagnosticState is DiagnosticFlowState.Error) {
                ErrorBanner(
                    title = strings.genericErrorTitle,
                    message = diagnosticState.message,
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

            // Loading progress banner when Reverse Diagnostic Engine is tracing
            if (diagnosticState is DiagnosticFlowState.Loading) {
                val stageText = when (diagnosticState.stage) {
                    0 -> strings.loadingPreparing
                    1 -> strings.loadingReading
                    2 -> strings.loadingTracingBack
                    3 -> strings.loadingRootCause
                    else -> strings.loadingRescueCapsule
                }
                val progress = ((diagnosticState.stage + 1) / 5f).coerceIn(0.15f, 0.95f)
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

            // Subject Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.subjectLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KnowledgeTaxonomy.subjects.forEach { subj ->
                        FilterChip(
                            selected = draft.selectedSubject == subj.id,
                            onClick = { onSelectSubject(subj.id) },
                            label = { Text(subj.label(strings.language)) },
                            enabled = !isDiagnosing,
                            modifier = Modifier.testTag("subject_chip_${subj.id}"),
                        )
                    }
                }
            }

            // Original Question
            OutlinedTextField(
                value = draft.originalQuestion,
                onValueChange = {
                    if (diagnosticState is DiagnosticFlowState.Error) onDismissError()
                    onOriginalQuestionChange(it)
                },
                label = { Text(strings.originalQuestionLabel) },
                placeholder = { Text(strings.originalQuestionPlaceholder) },
                minLines = 2,
                maxLines = 4,
                enabled = !isDiagnosing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("original_question_input"),
            )

            // Student Attempt with Undo / Redo / Clear + Voice Explain
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.studentAttemptLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onUndo,
                            enabled = !isDiagnosing && draft.undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("attempt_undo_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = strings.undoLabel)
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = !isDiagnosing && draft.redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("attempt_redo_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = strings.redoLabel)
                        }
                        IconButton(
                            onClick = onClearAttempt,
                            enabled = !isDiagnosing && draft.studentAttempt.isNotEmpty(),
                            modifier = Modifier.testTag("attempt_clear_button"),
                        ) {
                            Icon(Icons.Rounded.Clear, contentDescription = strings.clearLabel)
                        }
                    }
                }

                OutlinedTextField(
                    value = draft.studentAttempt,
                    onValueChange = {
                        if (diagnosticState is DiagnosticFlowState.Error) onDismissError()
                        onStudentAttemptChange(it)
                    },
                    placeholder = { Text(strings.studentAttemptPlaceholder) },
                    minLines = 5,
                    maxLines = 10,
                    enabled = !isDiagnosing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_attempt_input"),
                )
            }

            // Image Upload, Camera Capture & Optional Voice Reasoning
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = strings.uploadOrCaptureButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    localWarning = "Photo picker is unavailable on this device."
                                } catch (e: Exception) {
                                    localWarning = e.localizedMessage ?: "Photo picker is unavailable on this device."
                                }
                            },
                            enabled = !isDiagnosing && !draft.imageProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_photo_button"),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pickFromGallery, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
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
                            enabled = !isDiagnosing && !draft.imageProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("capture_camera_button"),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.takePhoto, maxLines = 1)
                        }
                    }

                    // Voice Reasoning Input via system Speech Recognizer
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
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
                        enabled = !isDiagnosing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_explain_button"),
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.voiceExplainButton)
                    }

                    if (draft.imageProcessing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    draft.attachedImage?.let { img ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "${strings.imageAttachedBadge} (${img.compressedBytesCount / 1024} KB)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            Image(
                                bitmap = img.bitmap.asImageBitmap(),
                                contentDescription = strings.imageAttachedBadge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = { onImageReady(ImageProcessor.rotateBitmap(img, 90)) },
                                    enabled = !isDiagnosing,
                                    modifier = Modifier.testTag("rotate_image_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.rotateImage)
                                }
                                TextButton(
                                    onClick = { onImageReady(null) },
                                    enabled = !isDiagnosing,
                                    modifier = Modifier.testTag("remove_image_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.removeImage)
                                }
                            }
                        }
                    }
                }
            }

            // Primary Submit Action
            Button(
                onClick = onRunDiagnosis,
                enabled = !isDiagnosing && !draft.imageProcessing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("diagnose_submit_button"),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.diagnosePrimaryButton,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
