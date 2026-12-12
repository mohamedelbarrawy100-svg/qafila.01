package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.example.core.VoiceInputButton
import com.example.model.HealthStatus
import com.example.model.Pilgrim
import com.example.model.PilgrimFilter
import com.example.model.PilgrimSort
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.QafilahTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PilgrimsScreen(
    workspace: SupervisorWorkspace,
    searchQuery: String,
    activeFilter: PilgrimFilter,
    activeSort: PilgrimSort,
    onSearchChange: (String) -> Unit,
    onFilterChange: (PilgrimFilter) -> Unit,
    onSortChange: (PilgrimSort) -> Unit,
    onOpenNewPilgrim: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onToggleDelay: (Pilgrim, Boolean) -> Unit = { _, _ -> },
    onExportPilgrimsPdf: (filteredIds: List<String>, filterSummary: String) -> Unit = { _, _ -> },
    onVoiceError: (String) -> Unit = {}
) {
    val groupMap = remember(workspace.groups) { workspace.groups.associateBy { it.id } }
    val medCountMap = remember(workspace.medications) {
        workspace.medications.filter { it.active }.groupingBy { it.pilgrimId }.eachCount()
    }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filtered = remember(workspace.pilgrims, searchQuery, activeFilter, activeSort, groupMap) {
        val q = searchQuery.trim().lowercase()
        workspace.pilgrims
            .filter { p ->
                val matchesQuery = q.isBlank() ||
                    p.fullName.lowercase().contains(q) ||
                    p.refCode.lowercase().contains(q) ||
                    p.roomNo.lowercase().contains(q) ||
                    p.phone.contains(q) ||
                    p.passportNo.lowercase().contains(q)
                val matchesFilter = when (activeFilter) {
                    PilgrimFilter.ALL -> true
                    PilgrimFilter.DELAYED -> p.delayStatus == "delayed"
                    PilgrimFilter.MALE -> p.gender == "male"
                    PilgrimFilter.FEMALE -> p.gender == "female"
                    PilgrimFilter.OVER60 -> p.age >= 60
                    PilgrimFilter.CARE -> p.healthStatus != "healthy"
                    PilgrimFilter.UNASSIGNED -> p.groupId.isBlank()
                }
                matchesQuery && matchesFilter
            }
            .sortedWith(
                when (activeSort) {
                    PilgrimSort.NAME -> compareBy { it.fullName }
                    PilgrimSort.ROOM -> compareBy({ it.roomNo.ifBlank { "zzz" } }, { it.fullName })
                    PilgrimSort.GROUP -> compareBy({ groupMap[it.groupId]?.name ?: "ي" }, { it.fullName })
                    PilgrimSort.HEALTH -> compareBy(
                        {
                            when (it.healthEnum) {
                                HealthStatus.NEEDS_CARE -> 0
                                HealthStatus.CHRONIC -> 1
                                HealthStatus.HEALTHY -> 2
                            }
                        },
                        { -it.age }
                    )
                }
            )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الحجاج (${QafilahTime.toArabicDigits(filtered.size)} / ${QafilahTime.toArabicDigits(workspace.pilgrims.size)})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReportExportIconButton(
                            onClick = {
                                val summary = buildString {
                                    append("التصفية: ${activeFilter.label} • الترتيب: ${activeSort.label}")
                                    if (searchQuery.isNotBlank()) {
                                        append(" • بحث: «${searchQuery.trim()}»")
                                    }
                                }
                                onExportPilgrimsPdf(filtered.map { it.id }, summary)
                            },
                            testTagName = "pilgrims_export_pdf_button"
                        )
                        Box {
                            OutlinedButton(
                                onClick = { sortMenuExpanded = true },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(activeSort.label)
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                PilgrimSort.entries.forEach { sort ->
                                    DropdownMenuItem(
                                        text = { Text(sort.label) },
                                        onClick = {
                                            onSortChange(sort)
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("ابحث بالاسم، الغرفة، الكود، أو الهاتف...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح البحث", modifier = Modifier.size(18.dp))
                                }
                            }
                            VoiceInputButton(
                                onTextResult = { spoken -> onSearchChange(spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrims_voice_search_button"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pilgrims_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PilgrimFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter == activeFilter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        QafilahCard {
                            Text(
                                text = "لا يوجد حجاج مطابقون للبحث الحالي.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { p ->
                        val grpName = groupMap[p.groupId]?.name ?: "بدون مجموعة"
                        val medsCount = medCountMap[p.id] ?: 0
                        val (healthBg, healthFg) = when (p.healthEnum) {
                            HealthStatus.NEEDS_CARE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                            HealthStatus.CHRONIC -> QafilahTheme.extraColors.warningContainer to QafilahTheme.extraColors.onWarning
                            HealthStatus.HEALTHY -> QafilahTheme.extraColors.successContainer to QafilahTheme.extraColors.onSuccess
                        }
                        QafilahCard(
                            onClick = { onOpenPilgrimDetail(p.id) },
                            modifier = Modifier.testTag("pilgrim_card_${p.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${p.refCode} • ${QafilahTime.toArabicDigits(p.age.toInt())} سنة (${QafilahCopy.ageBand(p.age)}) • غرفة ${p.roomNo.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = p.healthEnum.arabicLabel,
                                    containerColor = healthBg,
                                    contentColor = healthFg
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusBadge(label = grpName)
                                    if (p.delayStatus == "delayed") {
                                        StatusBadge(
                                            label = "متأخر عن المجموعة",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    if (medsCount > 0) {
                                        StatusBadge(label = "${QafilahTime.toArabicDigits(medsCount)} دواء")
                                    }
                                    if (p.linkedUserId.isNotBlank()) {
                                        StatusBadge(
                                            label = "متصل بهاتف",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (p.demo) {
                                        StatusBadge(label = "تجريبي")
                                    }
                                }
                                val isDelayed = p.delayStatus == "delayed"
                                TextButton(
                                    onClick = { onToggleDelay(p, !isDelayed) },
                                    modifier = Modifier.testTag("quick_delay_toggle_${p.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isDelayed) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = if (isDelayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isDelayed) "تأكيد الانتظام" else "تأخر",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isDelayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onOpenNewPilgrim,
            icon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            text = { Text("إضافة حاج") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_pilgrim_fab")
        )
    }
}
