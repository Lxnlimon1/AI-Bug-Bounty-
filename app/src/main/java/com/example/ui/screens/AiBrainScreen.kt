package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AgentRole
import com.example.domain.ai.AiProviderType
import com.example.security.SecretKeySlot
import com.example.ui.AiWorkspaceState

@Composable
fun AiBrainScreen(
    aiState: AiWorkspaceState,
    primaryProvider: AiProviderType,
    reviewerProvider: AiProviderType,
    providerStatuses: List<Pair<AiProviderType, Boolean>>,
    maskedPreviewFor: (SecretKeySlot) -> String,
    onSelectPrimary: (AiProviderType) -> Unit,
    onSelectReviewer: (AiProviderType) -> Unit,
    onRunAnalysis: (String, AgentRole) -> Unit,
    onRunCrossReview: (String) -> Unit,
    onSaveKey: (SecretKeySlot, String) -> Unit,
    onDeleteKey: (SecretKeySlot) -> Unit
) {
    var selectedRole by remember { mutableStateOf(AgentRole.PROGRAM_INTELLIGENCE) }
    var inputPayload by remember {
        mutableStateOf(
            "Program Policy Excerpt:\nIn-Scope: *.demo.owasp-juice.shop\nOut-of-Scope: admin.internal.local\nRules: Passive analysis allowed. No DoS, no automated brute-force. Max 20 req/min."
        )
    }
    var editingSlot by remember { mutableStateOf<SecretKeySlot?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_brain_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Multi-AI Brain & Key Vault",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Gemini runs keyless via Firebase AI Logic. Rule-Based Mode works 100% free offline. Add optional Claude/GPT keys locally.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text(
                text = "Primary Model Provider",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                providerStatuses.forEach { (type, available) ->
                    FilterChip(
                        selected = primaryProvider == type,
                        onClick = { onSelectPrimary(type) },
                        label = {
                            val badge = if (available) "Ready" else "No Key"
                            Text("${type.displayName} ($badge)")
                        }
                    )
                }
            }
        }

        item {
            Text(
                text = "Secondary Cross-Review Provider",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                providerStatuses.forEach { (type, _) ->
                    FilterChip(
                        selected = reviewerProvider == type,
                        onClick = { onSelectReviewer(type) },
                        label = { Text(type.displayName) }
                    )
                }
            }
        }

        item {
            Text(
                text = "Specialized Agent Role",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AgentRole.entries.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.displayName) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = inputPayload,
                onValueChange = { inputPayload = it },
                label = { Text("Untrusted Policy / Header / Finding Input") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_input_field")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onRunAnalysis(inputPayload, selectedRole) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("run_ai_agent_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Psychology, contentDescription = null)
                    Text(" Run Agent")
                }
                OutlinedButton(
                    onClick = { onRunCrossReview(inputPayload) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cross_review_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
                    Text(" Cross-Review")
                }
            }
        }

        item {
            AiResultCard(aiState = aiState)
        }

        item {
            Text(
                text = "On-Device Encrypted API Key Vault",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SecretKeySlot.entries.forEach { slot ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slot.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = maskedPreviewFor(slot),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            TextButton(onClick = { editingSlot = slot }) {
                                Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                                Text(" Edit")
                            }
                        }
                    }
                }
            }
        }
    }

    editingSlot?.let { slot ->
        KeyEditDialog(
            slot = slot,
            onDismiss = { editingSlot = null },
            onSave = { secret ->
                onSaveKey(slot, secret)
                editingSlot = null
            },
            onDelete = {
                onDeleteKey(slot)
                editingSlot = null
            }
        )
    }
}

@Composable
private fun AiResultCard(aiState: AiWorkspaceState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_output_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (aiState) {
                AiWorkspaceState.Idle -> {
                    Text(
                        text = "Select a provider and run an agent or dual-model cross-review.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AiWorkspaceState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Running isolated AI verification...")
                    }
                }
                is AiWorkspaceState.Streaming -> {
                    Text(
                        text = "Streaming (${aiState.provider.displayName})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = aiState.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is AiWorkspaceState.Success -> {
                    Text(
                        text = "${aiState.provider.displayName} • ${aiState.model}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = aiState.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is AiWorkspaceState.CrossReviewed -> {
                    val res = aiState.result
                    Text(
                        text = if (res.requiresManualReview) {
                            "DISAGREEMENT DETECTED — MANUAL REVIEW REQUIRED"
                        } else {
                            "MODELS ALIGNED (${res.primaryProvider.displayName} & ${res.reviewerProvider.displayName})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (res.requiresManualReview) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Primary:\n${res.primarySummary}\n\nIndependent Reviewer:\n${res.reviewerSummary}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is AiWorkspaceState.Error -> {
                    Text(
                        text = "Error: ${aiState.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyEditDialog(
    slot: SecretKeySlot,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(slot.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Encrypted with Android Keystore AES-256-GCM on this device only. Never uploaded to cloud.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(slot.hint) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(value) }, enabled = value.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
