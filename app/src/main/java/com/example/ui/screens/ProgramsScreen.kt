package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.DiscoveredProgram
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.ui.DiscoveryUiState
import com.example.ui.RewardFilter
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg

@Composable
fun ProgramsScreen(
    programs: List<ResearchProgram>,
    discoveryState: DiscoveryUiState,
    onAddProgram: (
        name: String,
        platform: ProgramPlatform,
        rewardType: RewardType,
        policyUrl: String,
        inScopeRaw: String,
        outOfScopeRaw: String,
        rpm: Long
    ) -> Unit,
    onToggleApproval: (ResearchProgram) -> Unit,
    onToggleFavorite: (ResearchProgram) -> Unit,
    onDeleteProgram: (ResearchProgram) -> Unit,
    onLoadPublicDirectory: (ProgramPlatform) -> Unit,
    onDiscoverySearchChange: (String) -> Unit,
    onDiscoveryRewardFilterChange: (RewardFilter) -> Unit,
    onImportDiscovered: (DiscoveredProgram) -> Unit,
    onParsePolicy: (name: String, platform: ProgramPlatform, policyUrl: String, rawText: String, useAi: Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf(strings.progTabMy, strings.progTabDiscover, strings.progTabParser).forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("programs_tab_$idx")
                ) {
                    Text(label)
                }
            }
        }

        when (selectedTab) {
            0 -> MyProgramsTab(
                programs = programs,
                onShowAdd = { showAddDialog = true },
                onToggleApproval = onToggleApproval,
                onToggleFavorite = onToggleFavorite,
                onDeleteProgram = onDeleteProgram
            )
            1 -> DiscoveryDirectoryTab(
                state = discoveryState,
                onLoadPlatform = onLoadPublicDirectory,
                onSearchChange = onDiscoverySearchChange,
                onRewardFilterChange = onDiscoveryRewardFilterChange,
                onImport = onImportDiscovered
            )
            2 -> PolicyParserTab(
                onParse = { name, platform, url, raw, useAi ->
                    onParsePolicy(name, platform, url, raw, useAi)
                    selectedTab = 0
                }
            )
        }
    }

    if (showAddDialog) {
        AddProgramDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, platform, rewardType, policyUrl, inScope, outScope, rpm ->
                onAddProgram(name, platform, rewardType, policyUrl, inScope, outScope, rpm)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun MyProgramsTab(
    programs: List<ResearchProgram>,
    onShowAdd: () -> Unit,
    onToggleApproval: (ResearchProgram) -> Unit,
    onToggleFavorite: (ResearchProgram) -> Unit,
    onDeleteProgram: (ResearchProgram) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("programs_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.myProgramsTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = strings.myProgramsSub,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onShowAdd,
                    modifier = Modifier.testTag("add_program_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberEmerald,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = strings.addProgramBtn)
                    Text(" ${strings.addProgramBtn}")
                }
            }
        }

        if (programs.isEmpty()) {
            item {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CarbonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.emptyProgramsText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(programs, key = { it.id }) { program ->
                ProgramCard(
                    program = program,
                    onToggleApproval = { onToggleApproval(program) },
                    onToggleFavorite = { onToggleFavorite(program) },
                    onDelete = { onDeleteProgram(program) }
                )
            }
        }
    }
}

@Composable
private fun DiscoveryDirectoryTab(
    state: DiscoveryUiState,
    onLoadPlatform: (ProgramPlatform) -> Unit,
    onSearchChange: (String) -> Unit,
    onRewardFilterChange: (RewardFilter) -> Unit,
    onImport: (DiscoveredProgram) -> Unit
) {
    val filtered = state.programs.filter { prog ->
        val matchesReward = when (state.rewardFilter) {
            RewardFilter.ALL -> true
            RewardFilter.PAID_BOUNTY -> prog.rewardType == RewardType.PAID_BOUNTY
            RewardFilter.VDP_ONLY -> prog.rewardType != RewardType.PAID_BOUNTY
        }
        val query = state.searchQuery.trim().lowercase()
        val matchesQuery = query.isEmpty() ||
            prog.name.lowercase().contains(query) ||
            prog.inScopeDomains.any { it.lowercase().contains(query) }
        matchesReward && matchesQuery
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("discovery_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Public Program Discovery",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Fetches public scope directories (HackerOne, Bugcrowd, Intigriti, YesWeHack, Federacy) & local Safe Labs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgramPlatform.entries.forEach { platform ->
                    FilterChip(
                        selected = state.selectedPlatform == platform,
                        onClick = { onLoadPlatform(platform) },
                        label = { Text(platform.displayName) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search name or domain") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discovery_search_input")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RewardFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.rewardFilter == filter,
                        onClick = { onRewardFilterChange(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        if (state.isLoading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        state.errorMessage?.let { err ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { item ->
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BadgePill(text = item.platform.displayName)
                                BadgePill(text = item.rewardType.displayName)
                            }
                        }
                        OutlinedButton(
                            onClick = { onImport(item) },
                            border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("import_program_${item.id}")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = CyberEmerald)
                            Text(" Import", color = CyberEmerald)
                        }
                    }
                    Text(
                        text = "In-Scope (${item.inScopeDomains.size}): ${item.inScopeDomains.take(4).joinToString(", ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberEmerald
                    )
                    if (item.outOfScopeDomains.isNotEmpty()) {
                        Text(
                            text = "Excluded: ${item.outOfScopeDomains.take(3).joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyParserTab(
    onParse: (name: String, platform: ProgramPlatform, policyUrl: String, rawText: String, useAi: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("Example FinTech Bug Bounty") }
    var platform by remember { mutableStateOf(ProgramPlatform.HACKERONE) }
    var policyUrl by remember { mutableStateOf("https://hackerone.com/example") }
    var rawText by remember {
        mutableStateOf(
            "Rewards: Paid bounty for Critical and High findings.\n" +
                "In-Scope:\n*.api.example.com\nportal.example.com\n" +
                "Out-of-Scope:\nlegacy.example.com\nblog.example.com\n" +
                "Rules: Max 15 req/min. No DoS, no automated scanner floods."
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("policy_parser_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Program Policy Parser",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Extracts in-scope domains, exclusions, reward model, rate limit, and prohibited techniques.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Program Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgramPlatform.entries.forEach { entry ->
                    FilterChip(
                        selected = platform == entry,
                        onClick = { platform = entry },
                        label = { Text(entry.displayName) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = policyUrl,
                onValueChange = { policyUrl = it },
                label = { Text("Official Policy URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text("Paste Program Policy Text") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("policy_raw_input")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onParse(name, platform, policyUrl, rawText, false) },
                    enabled = rawText.isNotBlank(),
                    modifier = Modifier.weight(1f).testTag("parse_rule_button")
                ) {
                    Text("Parse (Free Rules)")
                }
                Button(
                    onClick = { onParse(name, platform, policyUrl, rawText, true) },
                    enabled = rawText.isNotBlank(),
                    modifier = Modifier.weight(1f).testTag("parse_ai_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null)
                    Text(" Parse w/ AI")
                }
            }
        }
    }
}

@Composable
private fun ProgramCard(
    program: ResearchProgram,
    onToggleApproval: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val borderAccent = if (program.humanApproved) CyberEmerald.copy(alpha = 0.55f) else CarbonBorder
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderAccent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("program_card_${program.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = program.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BadgePill(text = program.platformEnum().displayName)
                        BadgePill(text = program.rewardEnum().displayName)
                        BadgePill(text = "${program.maxRequestsPerMinute} RPM")
                    }
                }
                Row {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (program.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (program.favorite) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete Program",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "In-Scope: ${program.inScopeDomains.joinToString(", ").ifEmpty { "None" }}",
                style = MaterialTheme.typography.labelMedium,
                color = CyberEmerald
            )
            if (program.outOfScopeDomains.isNotEmpty()) {
                Text(
                    text = "Excluded: ${program.outOfScopeDomains.joinToString(", ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (program.humanApproved) CyberEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (program.humanApproved) LocalAppStrings.current.approvedActiveText else LocalAppStrings.current.approvalOffText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = program.humanApproved,
                    onCheckedChange = { onToggleApproval() }
                )
            }
        }
    }
}

@Composable
private fun BadgePill(text: String) {
    Surface(
        color = ElectricCyan.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AddProgramDialog(
    onDismiss: () -> Unit,
    onSave: (String, ProgramPlatform, RewardType, String, String, String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf(ProgramPlatform.HACKERONE) }
    var rewardType by remember { mutableStateOf(RewardType.PAID_BOUNTY) }
    var policyUrl by remember { mutableStateOf("https://") }
    var inScope by remember { mutableStateOf("*.example.com") }
    var outOfScope by remember { mutableStateOf("admin.example.com") }
    var rpmText by remember { mutableStateOf("20") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Authorized Program") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Program Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProgramPlatform.entries.forEach { entry ->
                        FilterChip(
                            selected = platform == entry,
                            onClick = { platform = entry },
                            label = { Text(entry.displayName) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RewardType.entries.forEach { entry ->
                        FilterChip(
                            selected = rewardType == entry,
                            onClick = { rewardType = entry },
                            label = { Text(entry.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = policyUrl,
                    onValueChange = { policyUrl = it },
                    label = { Text("Official Policy URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = inScope,
                    onValueChange = { inScope = it },
                    label = { Text("In-Scope Domains (comma separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = outOfScope,
                    onValueChange = { outOfScope = it },
                    label = { Text("Excluded Domains (comma separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rpmText,
                    onValueChange = { rpmText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Max Requests / Min (1-120)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        platform,
                        rewardType,
                        policyUrl,
                        inScope,
                        outOfScope,
                        rpmText.toLongOrNull() ?: 20L
                    )
                },
                enabled = name.isNotBlank() && inScope.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
