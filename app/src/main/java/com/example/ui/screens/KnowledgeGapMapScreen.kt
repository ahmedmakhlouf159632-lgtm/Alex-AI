package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SkillMasteryDoc
import com.example.domain.KnowledgeTaxonomy
import com.example.domain.MasteryState
import com.example.domain.SkillNodeDefinition
import com.example.i18n.AppStrings
import com.example.ui.DataUiState
import com.example.ui.components.ErrorBanner

@Composable
fun KnowledgeGapMapScreen(
    strings: AppStrings,
    skillsState: DataUiState<List<SkillMasteryDoc>>,
    onPracticeSkill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val masteryById = ((skillsState as? DataUiState.Success)?.data.orEmpty()).associateBy { it.skillId }
    var selectedSubject by remember { mutableStateOf("All") }
    var selectedNodeId by remember { mutableStateOf(KnowledgeTaxonomy.skillGraph.first().id) }

    val subjectTabs = listOf("All") + KnowledgeTaxonomy.skillGraph.map { it.subject }.distinct()
    val filteredNodes = if (selectedSubject == "All") {
        KnowledgeTaxonomy.skillGraph
    } else {
        KnowledgeTaxonomy.skillGraph.filter { it.subject == selectedSubject }
    }
    val selectedNode = KnowledgeTaxonomy.findNode(selectedNodeId)
    val selectedMastery = masteryById[selectedNode.id]

    Box(
        modifier = modifier.fillMaxSize(),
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
                        text = strings.gapMapTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = strings.gapMapSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (skillsState is DataUiState.Error) {
                item { ErrorBanner(title = strings.genericErrorTitle, message = skillsState.message) }
            }

            // Subject Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    subjectTabs.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = {
                                Text(
                                    if (subj == "All") {
                                        if (strings.language.code == "ar") "الكل" else "All"
                                    } else subj
                                )
                            },
                        )
                    }
                }
            }

            // Legend Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LegendDot(MaterialTheme.colorScheme.secondary, strings.stateMastered)
                    LegendDot(MaterialTheme.colorScheme.primary, strings.stateImproving)
                    LegendDot(MaterialTheme.colorScheme.tertiary, strings.stateNeedsPractice)
                    LegendDot(MaterialTheme.colorScheme.outline, strings.stateNotAssessed)
                }
            }

            // Selected Concept Detail Inspector
            item {
                SkillInspectorCard(
                    node = selectedNode,
                    mastery = selectedMastery,
                    strings = strings,
                    onPracticeSkill = { onPracticeSkill(selectedNode.id) },
                )
            }

            // Connected Prerequisite Nodes List
            items(filteredNodes, key = { it.id }) { node ->
                val doc = masteryById[node.id]
                val state = MasteryState.fromWire(doc?.masteryState)
                val isSelected = node.id == selectedNode.id

                ConnectedSkillNodeCard(
                    node = node,
                    state = state,
                    doc = doc,
                    isSelected = isSelected,
                    strings = strings,
                    onClick = { selectedNodeId = node.id },
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConnectedSkillNodeCard(
    node: SkillNodeDefinition,
    state: MasteryState,
    doc: SkillMasteryDoc?,
    isSelected: Boolean,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val (accent, icon, stateLabel) = when (state) {
        MasteryState.MASTERED -> Triple(MaterialTheme.colorScheme.secondary, Icons.Rounded.CheckCircle, strings.stateMastered)
        MasteryState.DEMONSTRATED -> Triple(MaterialTheme.colorScheme.secondary, Icons.Rounded.CheckCircle, strings.stateDemonstrated)
        MasteryState.IMPROVING -> Triple(MaterialTheme.colorScheme.primary, Icons.AutoMirrored.Rounded.TrendingUp, strings.stateImproving)
        MasteryState.NEEDS_PRACTICE -> Triple(MaterialTheme.colorScheme.tertiary, Icons.Rounded.WarningAmber, strings.stateNeedsPractice)
        MasteryState.NOT_ASSESSED -> Triple(MaterialTheme.colorScheme.outline, Icons.Rounded.Circle, strings.stateNotAssessed)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Prerequisite connector line + node badge
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(82.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                drawLine(
                    color = accent.copy(alpha = 0.45f),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, size.height),
                    strokeWidth = 4f,
                    pathEffect = if (state == MasteryState.NOT_ASSESSED) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .border(2.dp, accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = stateLabel, tint = accent, modifier = Modifier.size(16.dp))
            }
        }

        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
            ),
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onClick)
                .testTag("gap_node_${node.id}"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = node.subject,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = node.title(strings.language),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (doc != null && doc.lastEvidenceSummary.isNotBlank()) {
                    Text(
                        text = doc.lastEvidenceSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SkillInspectorCard(
    node: SkillNodeDefinition,
    mastery: SkillMasteryDoc?,
    strings: AppStrings,
    onPracticeSkill: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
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
            Text(
                text = node.title(strings.language),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = node.summary(strings.language),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (node.prerequisites.isNotEmpty()) {
                val prereqNames = node.prerequisites.joinToString(" • ") {
                    KnowledgeTaxonomy.findNode(it).title(strings.language)
                }
                Text(
                    text = "${strings.prerequisitesLabel}: $prereqNames",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (node.unlocks.isNotEmpty()) {
                val unlockNames = node.unlocks.joinToString(" • ") {
                    KnowledgeTaxonomy.findNode(it).title(strings.language)
                }
                Text(
                    text = "${strings.unlocksLabel}: $unlockNames",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (mastery != null) {
                Text(
                    text = if (strings.language.code == "ar") {
                        "الفجوات المرصودة: ${mastery.gapsObservedCount} • الإصلاحات الناجحة: ${mastery.successfulRepairsCount}"
                    } else {
                        "Observed gaps: ${mastery.gapsObservedCount} • Verified repairs: ${mastery.successfulRepairsCount}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Button(
                onClick = onPracticeSkill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("practice_selected_skill_button"),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.practiceThisSkill)
            }
        }
    }
}
