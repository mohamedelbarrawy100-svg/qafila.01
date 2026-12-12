package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Pilgrim
import com.example.model.PilgrimFilter
import com.example.model.PilgrimSort
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.ReportExportIconButton
import com.example.ui.theme.QafilahTheme

@Composable
fun CaravanHubScreen(
    workspace: SupervisorWorkspace,
    initialSubTab: Int = 0,
    isBusy: Boolean,
    searchQuery: String,
    activeFilter: PilgrimFilter,
    activeSort: PilgrimSort,
    onSearchChange: (String) -> Unit,
    onFilterChange: (PilgrimFilter) -> Unit,
    onSortChange: (PilgrimSort) -> Unit,
    onOpenNewPilgrim: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onToggleDelay: (Pilgrim, Boolean) -> Unit = { _, _ -> },
    onAddGroup: (name: String, meetingPoint: String, currentCount: Int) -> Unit,
    onUpdateGroup: (groupId: String, name: String, umrahDate: String, umrahTime: String, meetingPoint: String, notes: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onSaveCampaign: (
        title: String,
        startDate: String,
        days: Long,
        hotelName: String,
        supervisorName: String,
        supervisorPhone: String,
        notes: String,
        arafahDate: String
    ) -> Unit,
    onGeneratePlan: (arafahDate: String, hotelName: String) -> Unit,
    onAddMovement: (title: String, kind: String, day: String, timeLabel: String, place: String, groupId: String, notes: String) -> Unit,
    onDeleteMovement: (moveId: String) -> Unit,
    onOpenReport: (ReportType) -> Unit,
    onExportPilgrimsPdf: (filteredIds: List<String>, filterSummary: String) -> Unit = { _, _ -> },
    onExportGroupPdf: (groupId: String) -> Unit = {},
    onOpenLinking: () -> Unit = {},
    onOpenMashaaerMap: () -> Unit = {},
    onVoiceError: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }

    LaunchedEffect(initialSubTab) {
        if (initialSubTab in 0..2) {
            selectedTab = initialSubTab
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("إدارة القافلة", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${QafilahTime.toArabicDigits(workspace.pilgrims.size)} حاج • ${QafilahTime.toArabicDigits(workspace.groups.size)} مجموعات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                color = QafilahTheme.extraColors.beigePanel,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                IconButton(
                                    onClick = onOpenMashaaerMap,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("caravan_map_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = "خريطة المشاعر وتتبع الحجاج",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                color = QafilahTheme.extraColors.beigePanel,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                IconButton(
                                    onClick = onOpenLinking,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("caravan_linking_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "ربط الحجاج ورموز QR",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            ReportExportIconButton(
                                onClick = {
                                    val report = when (selectedTab) {
                                        1 -> ReportType.GROUP
                                        2 -> ReportType.RITUALS
                                        else -> ReportType.PILGRIMS_LIST
                                    }
                                    onOpenReport(report)
                                },
                                testTagName = "caravan_report_button"
                            )
                        }
                    }

                    val segColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveContainerColor = QafilahTheme.extraColors.beigePanel,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            colors = segColors,
                            modifier = Modifier.testTag("caravan_tab_pilgrims")
                        ) {
                            Text("الحجاج", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            colors = segColors,
                            modifier = Modifier.testTag("caravan_tab_groups")
                        ) {
                            Text("المجموعات", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            colors = segColors,
                            modifier = Modifier.testTag("caravan_tab_trip")
                        ) {
                            Text("إعدادات الرحلة", maxLines = 1)
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> PilgrimsScreen(
                        workspace = workspace,
                        searchQuery = searchQuery,
                        activeFilter = activeFilter,
                        activeSort = activeSort,
                        onSearchChange = onSearchChange,
                        onFilterChange = onFilterChange,
                        onSortChange = onSortChange,
                        onOpenNewPilgrim = onOpenNewPilgrim,
                        onOpenPilgrimDetail = onOpenPilgrimDetail,
                        onToggleDelay = onToggleDelay,
                        onExportPilgrimsPdf = onExportPilgrimsPdf,
                        onVoiceError = onVoiceError
                    )
                    1 -> GroupsScreen(
                        workspace = workspace,
                        onAddGroup = onAddGroup,
                        onUpdateGroup = onUpdateGroup,
                        onDeleteGroup = onDeleteGroup,
                        onOpenPilgrimDetail = onOpenPilgrimDetail,
                        onExportGroupReport = onExportGroupPdf,
                        onVoiceError = onVoiceError
                    )
                    else -> TripScreen(
                        workspace = workspace,
                        isBusy = isBusy,
                        onSaveCampaign = onSaveCampaign,
                        onGeneratePlan = onGeneratePlan,
                        onAddMovement = onAddMovement,
                        onDeleteMovement = onDeleteMovement,
                        onExportTripReport = { onOpenReport(ReportType.RITUALS) },
                        onVoiceError = onVoiceError
                    )
                }
            }
        }
    }
}
