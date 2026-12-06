package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
import com.example.data.SkillMasteryDoc
import com.example.data.UserProfileDoc
import com.example.domain.KnowledgeTaxonomy
import com.example.domain.MasteryState
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.ui.DataUiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LtrMathBlock

@Composable
fun FormulaNotebookScreen(
    strings: AppStrings,
    notesState: DataUiState<List<FormulaNoteDoc>>,
    onAddNote: (subject: String, title: String, summary: String, example: String, personal: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val notes = (notesState as? DataUiState.Success)?.data.orEmpty()
    val filtered = notes.filter { note ->
        searchQuery.isBlank() ||
            note.ruleTitle.contains(searchQuery, ignoreCase = true) ||
            note.subject.contains(searchQuery, ignoreCase = true) ||
            note.ruleSummary.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_notebook_note_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addPersonalNoteTitle)
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.notebookTitle,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = strings.notebookSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text(strings.searchNotebookPlaceholder) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notebook_search_input"),
                    )
                }

                if (notesState is DataUiState.Error) {
                    item { ErrorBanner(title = strings.genericErrorTitle, message = notesState.message) }
                }

                if (filtered.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(strings.notebookEmptyTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.notebookEmptyDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { index, item -> "note_${item.id.ifBlank { "empty" }}_$index" },
                    ) { _, note ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = note.subject,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note.id) },
                                        modifier = Modifier.testTag("delete_note_${note.id}"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deleteLabel)
                                    }
                                }
                                Text(note.ruleTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    note.ruleSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (note.workedExample.isNotBlank()) {
                                    LtrMathBlock(expression = note.workedExample)
                                }
                                if (note.personalNote.isNotBlank()) {
                                    Text(
                                        text = note.personalNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var subj by remember { mutableStateOf("Algebra") }
        var title by remember { mutableStateOf("") }
        var summary by remember { mutableStateOf("") }
        var example by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(strings.addPersonalNoteTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subj,
                        onValueChange = { subj = it },
                        label = { Text(strings.subjectLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_dialog_subject_input"),
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.foundationalRuleChip) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_dialog_title_input"),
                    )
                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text(strings.section3RescueCapsule) },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_dialog_summary_input"),
                    )
                    OutlinedTextField(
                        value = example,
                        onValueChange = { example = it },
                        label = { Text(strings.workedExampleLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_dialog_example_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddNote(subj, title, summary, example, "")
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank() && summary.isNotBlank(),
                    modifier = Modifier.testTag("note_dialog_confirm_button"),
                ) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false },
                    modifier = Modifier.testTag("note_dialog_cancel_button"),
                ) {
                    Text(strings.cancelLabel)
                }
            },
        )
    }
}

@Composable
fun LearningDnaScreen(
    strings: AppStrings,
    profileState: DataUiState<UserProfileDoc?>,
    sessionsState: DataUiState<List<DiagnosticSessionDoc>>,
    skillsState: DataUiState<List<SkillMasteryDoc>>,
    onPracticeSkill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = (profileState as? DataUiState.Success)?.data
    val sessions = (sessionsState as? DataUiState.Success)?.data.orEmpty()
    val skills = (skillsState as? DataUiState.Success)?.data.orEmpty()

    val needsFocus = skills.filter {
        MasteryState.fromWire(it.masteryState) == MasteryState.NEEDS_PRACTICE
    }.sortedByDescending { it.gapsObservedCount }
    val repaired = skills.filter { it.successfulRepairsCount > 0L }
    val frequentRules = sessions.groupBy { it.foundationalRule }
        .entries
        .sortedByDescending { it.value.size }
        .take(4)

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
                Column {
                    Text(strings.learningDnaTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        strings.learningDnaSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            ) {
                Text(
                    text = strings.dnaTransparencyNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp),
                )
            }

            // Observed Patterns from Real Sessions
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(strings.observedPatternsTitle, style = MaterialTheme.typography.titleMedium)
                    if (frequentRules.isEmpty()) {
                        Text(
                            text = strings.noSessionsYetDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        frequentRules.forEach { (rule, list) ->
                            val repairedCount = list.count { it.retryCompleted }
                            Text(
                                text = if (strings.language.code == "ar") {
                                    "• $rule — رُصدت $repairedCount من ${list.size} مرات معالجة"
                                } else {
                                    "• $rule — $repairedCount of ${list.size} session(s) independently repaired"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            // Adaptive Revision Plan (Prioritized by high-impact gaps)
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.adaptivePlanTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${profile?.dailyGoalMinutes ?: 10} ${strings.goalMinutesSuffix}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }

                    if (needsFocus.isEmpty()) {
                        Text(
                            text = if (strings.language.code == "ar") {
                                "لا توجد فجوات معلقة حالياً. ابدأ جلسة تشخيصية لاختبار مفهوم جديد."
                            } else {
                                "No pending foundational gaps right now. Start a diagnosis to test a new concept."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        needsFocus.take(3).forEach { skill ->
                            val node = KnowledgeTaxonomy.findNode(skill.skillId)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(node.title(strings.language), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        skill.lastEvidenceSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onPracticeSkill(skill.skillId) }) {
                                    Text(strings.navDiagnose)
                                }
                            }
                        }
                    }
                }
            }

            // Repaired Foundations + Export Learning Passport
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(strings.repairedFoundationsTitle, style = MaterialTheme.typography.titleMedium)
                    if (repaired.isEmpty()) {
                        Text(
                            text = if (strings.language.code == "ar") "ستظهر الأسس المثبتة هنا بعد إتمام المحاولات المستقلة." else "Verified repaired foundations appear here once you complete independent retries.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        repaired.forEach { sk ->
                            val node = KnowledgeTaxonomy.findNode(sk.skillId)
                            Text(
                                text = "✓ ${node.title(strings.language)} (${sk.successfulRepairsCount})",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val summaryText = buildString {
                                appendLine("${strings.appName} — ${strings.learningDnaTitle}")
                                appendLine("${strings.repairedGapsLabel}: ${profile?.repairedGapsCount ?: 0}")
                                appendLine("${strings.knowledgePointsLabel}: ${profile?.knowledgePoints ?: 0}")
                                appendLine("${strings.recentSessionsTitle}: ${sessions.size}")
                                repaired.forEach {
                                    appendLine("• ${KnowledgeTaxonomy.findNode(it.skillId).title(strings.language)} (${it.successfulRepairsCount}x)")
                                }
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summaryText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, strings.exportSummaryButton))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_learning_passport_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportSummaryButton)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    strings: AppStrings,
    currentLanguage: AppLanguage,
    dailyGoalMinutes: Int,
    userEmail: String?,
    hasProAccess: Boolean = false,
    onOpenSubscriptions: () -> Unit = {},
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    onResetData: () -> Unit,
    onSignOut: () -> Unit,
) {
    var showConfirmReset by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.settingsTitle) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
            },
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasProAccess) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        },
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(strings.proScreenTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (hasProAccess) strings.activePlanBadge else strings.proHeroHeadline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenSubscriptions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_subscriptions_button"),
                        ) {
                            Text(strings.proNavBadge)
                        }
                    }
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(strings.languageSettingLabel, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = currentLanguage == lang,
                                    onClick = { onLanguageChange(lang) },
                                    label = { Text(lang.displayLabel) },
                                    modifier = Modifier.testTag("settings_lang_${lang.code}"),
                                )
                            }
                        }
                    }
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(strings.dailyGoalSettingLabel, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 20, 30).forEach { mins ->
                                FilterChip(
                                    selected = dailyGoalMinutes == mins,
                                    onClick = { onDailyGoalChange(mins) },
                                    label = { Text("$mins") },
                                    modifier = Modifier.testTag("settings_goal_$mins"),
                                )
                            }
                        }
                    }
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(strings.accountSectionTitle, style = MaterialTheme.typography.titleMedium)
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = { showConfirmReset = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_learning_data_button"),
                        ) {
                            Text(strings.clearDnaDataButton)
                        }
                        Button(
                            onClick = onSignOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.signOutButton)
                        }
                    }
                }
            }
        }
    }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            title = { Text(strings.clearDnaDataButton) },
            text = { Text(strings.clearDnaConfirmMsg) },
            confirmButton = {
                Button(
                    onClick = {
                        onResetData()
                        showConfirmReset = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("reset_confirm_button"),
                ) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmReset = false },
                    modifier = Modifier.testTag("reset_cancel_button"),
                ) {
                    Text(strings.cancelLabel)
                }
            },
        )
    }
}
