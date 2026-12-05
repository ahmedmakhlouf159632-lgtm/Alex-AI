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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.KnowledgeTaxonomy
import com.example.i18n.AppStrings
import com.example.ui.DiagnosticFlowState
import com.example.ui.GuidedDraftState
import com.example.ui.components.ErrorBanner
import com.example.util.ImageProcessor
import com.example.util.ProcessedSolutionImage
import kotlinx.coroutines.launch

private val QUICK_MATH_SYMBOLS = listOf("x²", "√", "π", "÷", "×", "±", "≤", "≥", "∫", "→", "=")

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
                    onSuccess = { pages ->
                        onAddAttachments(pages)
                    },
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
            val uri = ImageProcessor.createTempCaptureUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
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

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.guidedWorkspaceTitle) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("guided_workspace_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
            },
            actions = {
                TextButton(
                    onClick = onLoadSample,
                    enabled = !isAnalyzing,
                    modifier = Modifier.testTag("guided_sample_button"),
                ) {
                    Text(strings.guidedSampleButton)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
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
                    )
                }
                if (!localWarning.isNullOrBlank()) {
                    ErrorBanner(
                        title = strings.genericErrorTitle,
                        message = localWarning.orEmpty(),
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

                // Subject Selection (12 Global Subjects + Auto-detect)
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
                                enabled = !isAnalyzing,
                                modifier = Modifier.testTag("guided_subject_chip_${subj.id}"),
                            )
                        }
                    }
                }

                // Question / Equation Input + Quick Math Symbols
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft.questionText,
                        onValueChange = {
                            if (flowState is DiagnosticFlowState.Error) onDismissError()
                            onQuestionChange(it)
                        },
                        label = { Text(strings.guidedQuestionLabel) },
                        placeholder = { Text(strings.guidedQuestionPlaceholder) },
                        minLines = 4,
                        maxLines = 8,
                        enabled = !isAnalyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_question_input"),
                    )

                    Text(
                        text = strings.mathSymbolsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            QUICK_MATH_SYMBOLS.forEach { symbol ->
                                AssistChip(
                                    onClick = { onInsertMathSymbol(symbol) },
                                    label = { Text(symbol) },
                                    enabled = !isAnalyzing,
                                )
                            }
                        }
                    }
                }

                // Multimodal Question Attachments: Multi-Photo, Camera, PDF, Voice
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = strings.guidedAttachHint,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    multiPhotoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isAnalyzing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("guided_pick_photos_button"),
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pickMultiplePhotos, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val uri = ImageProcessor.createTempCaptureUri(context)
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                enabled = !isAnalyzing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("guided_camera_button"),
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.takePhoto, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                },
                                enabled = !isAnalyzing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("guided_pick_pdf_button"),
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pickPdfDocument, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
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
                                    }
                                },
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("guided_voice_button"),
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.voiceExplainButton, maxLines = 1)
                            }
                        }

                        if (draft.attachmentsProcessing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        if (draft.attachments.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "${draft.attachments.size} ${strings.attachmentsCountBadge} (max 5)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                draft.attachments.forEachIndexed { index, item ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        ),
                                        modifier = Modifier.width(220.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "${item.sourceLabel} • ${item.compressedBytesCount / 1024} KB",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Image(
                                                bitmap = item.bitmap.asImageBitmap(),
                                                contentDescription = item.sourceLabel,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(140.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                                contentScale = ContentScale.Fit,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        onRotateAttachment(index, ImageProcessor.rotateBitmap(item, 90))
                                                    },
                                                    enabled = !isAnalyzing,
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Rounded.RotateRight,
                                                        contentDescription = strings.rotateImage,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(strings.rotateImage)
                                                }
                                                TextButton(
                                                    onClick = { onRemoveAttachment(index) },
                                                    enabled = !isAnalyzing,
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = strings.removeImage,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(strings.removeImage)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Mode A CTA
                Button(
                    onClick = onRunGuidedAnalysis,
                    enabled = !isAnalyzing && !draft.attachmentsProcessing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("guided_submit_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.modeAButton,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}
