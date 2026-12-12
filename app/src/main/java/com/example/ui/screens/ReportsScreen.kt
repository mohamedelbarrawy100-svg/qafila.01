package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CsvExportEngine
import com.example.core.PdfReportEngine
import com.example.model.DoseSlotState
import com.example.model.MashaaerZone
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportOptions
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.QafilahTheme

private enum class ExportPilgrimPreset(val label: String) {
    ALL("جميع الحجاج"),
    PASSED_FILTER("القائمة المصفّاة"),
    MEDICAL("رعاية ومزمن"),
    DELAYED("المتأخرون"),
    OVER60("فوق ٦٠ سنة"),
    UNLINKED("غير مربوطي الهاتف")
}

private fun reportIcon(type: ReportType): ImageVector = when (type) {
    ReportType.CAMPAIGN -> Icons.Default.Description
    ReportType.PILGRIMS_LIST -> Icons.Default.People
    ReportType.PILGRIM -> Icons.Default.Person
    ReportType.GROUP -> Icons.Default.Groups
    ReportType.DOSES -> Icons.Default.MedicalServices
    ReportType.RITUALS -> Icons.Default.Mosque
    ReportType.INSTRUCTIONS -> Icons.Default.Campaign
    ReportType.LINKING -> Icons.Default.QrCode2
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    workspace: SupervisorWorkspace,
    initialType: ReportType = ReportType.CAMPAIGN,
    initialPilgrimId: String? = null,
    initialGroupId: String? = null,
    initialFilteredPilgrimIds: List<String>? = null,
    initialFilterSummary: String? = null,
    initialTab: Int = 0,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onOpenMashaaerMap: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    var activeTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var selectedPilgrimId by remember(initialPilgrimId, workspace.pilgrims) {
        mutableStateOf(initialPilgrimId ?: workspace.pilgrims.firstOrNull()?.id.orEmpty())
    }
    var selectedGroupId by remember(initialGroupId, workspace.groups) {
        mutableStateOf(initialGroupId ?: workspace.groups.firstOrNull()?.id.orEmpty())
    }
    var listGroupFilterId by remember { mutableStateOf("") }
    var exportPreset by remember(initialFilteredPilgrimIds) {
        mutableStateOf(
            if (!initialFilteredPilgrimIds.isNullOrEmpty()) ExportPilgrimPreset.PASSED_FILTER
            else ExportPilgrimPreset.ALL
        )
    }
    var options by remember { mutableStateOf(ReportOptions()) }

    LaunchedEffect(initialTab, initialType, initialPilgrimId, initialGroupId, initialFilteredPilgrimIds) {
        activeTab = initialTab.coerceIn(0, 1)
        selectedType = initialType
        if (!initialPilgrimId.isNullOrBlank()) {
            selectedPilgrimId = initialPilgrimId
        }
        if (!initialGroupId.isNullOrBlank()) {
            selectedGroupId = initialGroupId
        }
        if (!initialFilteredPilgrimIds.isNullOrEmpty()) {
            exportPreset = ExportPilgrimPreset.PASSED_FILTER
        }
    }

    // Resolve the active pilgrim subset for PILGRIMS_LIST exports
    val resolvedPilgrimsForList = remember(
        workspace.pilgrims,
        exportPreset,
        listGroupFilterId,
        initialFilteredPilgrimIds
    ) {
        val base = when (exportPreset) {
            ExportPilgrimPreset.ALL -> workspace.pilgrims
            ExportPilgrimPreset.PASSED_FILTER -> {
                val idSet = initialFilteredPilgrimIds?.toSet().orEmpty()
                if (idSet.isNotEmpty()) workspace.pilgrims.filter { it.id in idSet } else workspace.pilgrims
            }
            ExportPilgrimPreset.MEDICAL -> workspace.pilgrims.filter { it.healthStatus != "healthy" }
            ExportPilgrimPreset.DELAYED -> workspace.pilgrims.filter { it.delayStatus == "delayed" }
            ExportPilgrimPreset.OVER60 -> workspace.pilgrims.filter { it.age >= 60 }
            ExportPilgrimPreset.UNLINKED -> workspace.pilgrims.filter { it.linkedUserId.isBlank() }
        }
        if (listGroupFilterId.isNotBlank()) {
            base.filter { it.groupId == listGroupFilterId }
        } else {
            base
        }
    }

    val activePilgrimIds = remember(selectedType, exportPreset, listGroupFilterId, resolvedPilgrimsForList) {
        if (selectedType == ReportType.PILGRIMS_LIST &&
            (exportPreset != ExportPilgrimPreset.ALL || listGroupFilterId.isNotBlank())
        ) {
            resolvedPilgrimsForList.map { it.id }
        } else {
            null
        }
    }

    val activeFilterSummary = remember(selectedType, exportPreset, listGroupFilterId, initialFilterSummary, workspace.groups) {
        if (selectedType != ReportType.PILGRIMS_LIST) null
        else {
            val baseLabel = if (exportPreset == ExportPilgrimPreset.PASSED_FILTER && !initialFilterSummary.isNullOrBlank()) {
                initialFilterSummary
            } else {
                exportPreset.label
            }
            val grpName = workspace.groups.firstOrNull { it.id == listGroupFilterId }?.name
            if (!grpName.isNullOrBlank()) "$baseLabel — $grpName" else baseLabel
        }
    }

    val preview = remember(
        workspace,
        selectedType,
        selectedPilgrimId,
        selectedGroupId,
        activePilgrimIds,
        options
    ) {
        PdfReportEngine.buildPreviewModel(
            workspace = workspace,
            reportType = selectedType,
            pilgrimId = selectedPilgrimId.ifBlank { null },
            groupId = selectedGroupId.ifBlank { null },
            filteredPilgrimIds = activePilgrimIds,
            options = options
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showBackButton) {
            SubScreenTopBar(
                title = "مركز التقارير والإحصائيات",
                subtitle = "إحصائيات القافلة وتصدير كشوف PDF و Excel",
                onBack = onBack
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("التقارير والإحصائيات", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${workspace.campaign.title.ifBlank { "القافلة" }} • ${QafilahTime.toArabicDigits(workspace.pilgrims.size)} حاج",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Assessment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "تحديث حي",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Segmented Switcher: Analytics vs Export Studio
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            val segColors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                inactiveContainerColor = QafilahTheme.extraColors.beigePanel,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                activeBorderColor = MaterialTheme.colorScheme.primary,
                inactiveBorderColor = MaterialTheme.colorScheme.outline
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = segColors,
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("reports_tab_analytics")
                ) {
                    Text("الإحصائيات والتحليلات", maxLines = 1)
                }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = segColors,
                    icon = { Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("reports_tab_export")
                ) {
                    Text("تصدير البيانات والتقارير", maxLines = 1)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (activeTab == 0) {
                ReportsAnalyticsTab(
                    workspace = workspace,
                    onOpenExportWithPreset = { reportType, preset ->
                        selectedType = reportType
                        if (preset != null) {
                            exportPreset = preset
                            listGroupFilterId = ""
                        }
                        activeTab = 1
                    },
                    onQuickShareCsv = {
                        runCatching {
                            CsvExportEngine.shareCsvFile(
                                context = context,
                                workspace = workspace,
                                reportType = ReportType.PILGRIMS_LIST,
                                options = options
                            )
                        }.onFailure {
                            onMessage(it.localizedMessage ?: "تعذر تصدير ملف CSV.")
                        }
                    },
                    onOpenMashaaerMap = onOpenMashaaerMap
                )
            } else {
                ReportsExportTab(
                    workspace = workspace,
                    selectedType = selectedType,
                    onSelectType = { selectedType = it },
                    selectedPilgrimId = selectedPilgrimId,
                    onSelectPilgrim = { selectedPilgrimId = it },
                    selectedGroupId = selectedGroupId,
                    onSelectGroup = { selectedGroupId = it },
                    exportPreset = exportPreset,
                    onSelectPreset = { exportPreset = it },
                    listGroupFilterId = listGroupFilterId,
                    onSelectListGroupFilter = { listGroupFilterId = it },
                    hasPassedFilteredIds = !initialFilteredPilgrimIds.isNullOrEmpty(),
                    passedFilteredCount = initialFilteredPilgrimIds?.size ?: 0,
                    resolvedCount = resolvedPilgrimsForList.size,
                    options = options,
                    onOptionsChange = { options = it },
                    preview = preview
                )
            }
        }

        // Sticky Export Action Bar (shown on Export tab)
        if (activeTab == 1) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                PdfReportEngine.printReport(
                                    context = context,
                                    workspace = workspace,
                                    reportType = selectedType,
                                    pilgrimId = selectedPilgrimId.ifBlank { null },
                                    groupId = selectedGroupId.ifBlank { null },
                                    filteredPilgrimIds = activePilgrimIds,
                                    filterSummary = activeFilterSummary,
                                    options = options
                                )
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "تعذر فتح نافذة الطباعة.")
                            }
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("reports_print_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("طباعة", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                CsvExportEngine.shareCsvFile(
                                    context = context,
                                    workspace = workspace,
                                    reportType = selectedType,
                                    pilgrimId = selectedPilgrimId.ifBlank { null },
                                    groupId = selectedGroupId.ifBlank { null },
                                    filteredPilgrimIds = activePilgrimIds,
                                    options = options
                                )
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "تعذر تصدير ملف CSV.")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reports_csv_button")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel / CSV", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            runCatching {
                                PdfReportEngine.shareReportPdf(
                                    context = context,
                                    workspace = workspace,
                                    reportType = selectedType,
                                    pilgrimId = selectedPilgrimId.ifBlank { null },
                                    groupId = selectedGroupId.ifBlank { null },
                                    filteredPilgrimIds = activePilgrimIds,
                                    filterSummary = activeFilterSummary,
                                    options = options
                                )
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "تعذر إنشاء أو مشاركة ملف PDF.")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reports_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مشاركة PDF", maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportsAnalyticsTab(
    workspace: SupervisorWorkspace,
    onOpenExportWithPreset: (ReportType, ExportPilgrimPreset?) -> Unit,
    onQuickShareCsv: () -> Unit,
    onOpenMashaaerMap: () -> Unit
) {
    val today = QafilahTime.todayRiyadh()
    val nowMins = QafilahTime.nowMinutesRiyadh()
    val totalPilgrims = workspace.pilgrims.size
    val menCount = workspace.pilgrims.count { it.gender == "male" }
    val womenCount = workspace.pilgrims.count { it.gender == "female" }
    val over60Count = workspace.pilgrims.count { it.age >= 60 }
    val healthyCount = workspace.pilgrims.count { it.healthStatus == "healthy" }
    val chronicCount = workspace.pilgrims.count { it.healthStatus == "chronic" }
    val careCount = workspace.pilgrims.count { it.healthStatus == "needs_care" }
    val delayedCount = workspace.pilgrims.count { it.delayStatus == "delayed" }
    val onTimeCount = (totalPilgrims - delayedCount).coerceAtLeast(0)
    val linkedCount = workspace.pilgrims.count { it.linkedUserId.isNotBlank() }

    val doseSlots = remember(workspace, today, nowMins) {
        QafilahCopy.buildDoseSlots(workspace, today, nowMins)
    }
    val takenDoses = doseSlots.count { it.state == DoseSlotState.TAKEN }
    val dueDoses = doseSlots.count { it.state == DoseSlotState.DUE }
    val missedDoses = doseSlots.count { it.state == DoseSlotState.MISSED }
    val upcomingDoses = doseSlots.count { it.state == DoseSlotState.UPCOMING }
    val doseAdherencePct = if (doseSlots.isNotEmpty()) (takenDoses * 100) / doseSlots.size else 100

    val ritualsDone = workspace.ritualSteps.count { it.completed }
    val ritualsTotal = QafilahCopy.HAJJ_RITUALS_GUIDE.size
    val lowStockCount = workspace.medInventory.count { it.isOutOfStock || it.isLowStock }

    val groupsById = remember(workspace.groups) { workspace.groups.associateBy { it.id } }
    val zoneDistribution = remember(workspace.pilgrims, groupsById) {
        MashaaerZone.entries.map { z ->
            z to workspace.pilgrims.count { p -> p.effectiveZone(groupsById[p.groupId]) == z }
        }.filter { it.second > 0 || it.first in listOf(MashaaerZone.HARAM, MashaaerZone.MINA, MashaaerZone.ARAFAT) }
    }

    val emerald = MaterialTheme.colorScheme.primary
    val gold = QafilahTheme.extraColors.sacredGold
    val crimson = MaterialTheme.colorScheme.error

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxSize()
            .testTag("reports_analytics_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Executive Quick Summary Banner
        item {
            QafilahCard(
                containerColor = QafilahTheme.extraColors.deepGreenBanner,
                borderColor = QafilahTheme.extraColors.deepGreenBanner
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ملخص أداء القافلة اليوم",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${QafilahTime.formatArabicDate(today)} • ${QafilahTime.toArabicDigits(workspace.groups.size)} مجموعات نشطة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFEBE1CD)
                        )
                    }
                    Button(
                        onClick = { onOpenExportWithPreset(ReportType.PILGRIMS_LIST, ExportPilgrimPreset.ALL) },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = emerald
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("analytics_quick_export_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("تصدير الكشف")
                    }
                }
            }
        }

        // 4 KPI Cards Grid (2x2 on phone, 4 across on wide)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 680.dp
                val kpiCards = listOf(
                    AnalyticsKpiData(
                        title = "إجمالي الحجاج",
                        value = QafilahTime.toArabicDigits(totalPilgrims),
                        detail = "${QafilahTime.toArabicDigits(menCount)} رجال • ${QafilahTime.toArabicDigits(womenCount)} سيدات • +٦٠: ${QafilahTime.toArabicDigits(over60Count)}",
                        icon = Icons.Default.People,
                        accent = emerald
                    ),
                    AnalyticsKpiData(
                        title = "الانضباط والربط",
                        value = if (totalPilgrims > 0) "${QafilahTime.toArabicDigits((onTimeCount * 100) / totalPilgrims)}٪" else "٠٪",
                        detail = "متأخر: ${QafilahTime.toArabicDigits(delayedCount)} • هواتف مربوطة: ${QafilahTime.toArabicDigits(linkedCount)}/${QafilahTime.toArabicDigits(totalPilgrims)}",
                        icon = Icons.Default.PhoneAndroid,
                        accent = if (delayedCount > 0) crimson else emerald
                    ),
                    AnalyticsKpiData(
                        title = "الالتزام الدوائي اليوم",
                        value = "${QafilahTime.toArabicDigits(doseAdherencePct)}٪",
                        detail = "مؤكد ${QafilahTime.toArabicDigits(takenDoses)} من ${QafilahTime.toArabicDigits(doseSlots.size)} • فائتة: ${QafilahTime.toArabicDigits(missedDoses)}",
                        icon = Icons.Default.MedicalServices,
                        accent = if (missedDoses > 0) crimson else gold
                    ),
                    AnalyticsKpiData(
                        title = "المناسك والصيدلية",
                        value = "${QafilahTime.toArabicDigits(ritualsDone)}/${QafilahTime.toArabicDigits(ritualsTotal)}",
                        detail = "أصناف الدواء: ${QafilahTime.toArabicDigits(workspace.medInventory.size)} • نواقص: ${QafilahTime.toArabicDigits(lowStockCount)}",
                        icon = Icons.Default.Mosque,
                        accent = gold
                    )
                )

                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        kpiCards.forEach { kpi ->
                            AnalyticsKpiCard(kpi, modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsKpiCard(kpiCards[0], modifier = Modifier.weight(1f))
                            AnalyticsKpiCard(kpiCards[1], modifier = Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsKpiCard(kpiCards[2], modifier = Modifier.weight(1f))
                            AnalyticsKpiCard(kpiCards[3], modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Health Distribution Donut Chart Card
        item {
            QafilahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = emerald, modifier = Modifier.size(19.dp))
                        Text("التوزيع الصحي للحجاج", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(
                        onClick = { onOpenExportWithPreset(ReportType.PILGRIMS_LIST, ExportPilgrimPreset.MEDICAL) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("تصدير الحالات")
                    }
                }

                if (totalPilgrims == 0) {
                    Text(
                        "أضف حجاجاً أو حمّل البيانات التوضيحية لعرض الرسوم البيانية الصحية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val healthySweep = (healthyCount.toFloat() / totalPilgrims) * 360f
                        val chronicSweep = (chronicCount.toFloat() / totalPilgrims) * 360f
                        val careSweep = (careCount.toFloat() / totalPilgrims) * 360f
                        val trackColor = QafilahTheme.extraColors.beigePanel

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(124.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 18.dp.toPx()
                                val inset = strokePx / 2f
                                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx)
                                )
                                var start = -90f
                                if (healthySweep > 0f) {
                                    drawArc(
                                        color = emerald,
                                        startAngle = start,
                                        sweepAngle = healthySweep,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                    )
                                    start += healthySweep
                                }
                                if (chronicSweep > 0f) {
                                    drawArc(
                                        color = gold,
                                        startAngle = start,
                                        sweepAngle = chronicSweep,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                    )
                                    start += chronicSweep
                                }
                                if (careSweep > 0f) {
                                    drawArc(
                                        color = crimson,
                                        startAngle = start,
                                        sweepAngle = careSweep,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = QafilahTime.toArabicDigits(totalPilgrims),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = emerald
                                )
                                Text(
                                    text = "حاج",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HealthStatRow("سليم", healthyCount, totalPilgrims, emerald)
                            HealthStatRow("مرض مزمن", chronicCount, totalPilgrims, gold)
                            HealthStatRow("رعاية خاصة", careCount, totalPilgrims, crimson)
                        }
                    }
                }
            }
        }

        // Mashaaer Locations & Groups Distribution Chart Card
        item {
            QafilahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = emerald, modifier = Modifier.size(19.dp))
                        Text("توزيع الحجاج في المشاعر والمجموعات", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(
                        onClick = onOpenMashaaerMap,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("الخريطة")
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("المواقع الحالية في المشاعر", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))

                val maxZoneCount = (zoneDistribution.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    zoneDistribution.forEach { (zone, count) ->
                        HorizontalCountBarRow(
                            label = zone.arabicLabel,
                            count = count,
                            maxCount = maxZoneCount,
                            barColor = emerald
                        )
                    }
                }

                if (workspace.groups.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Spacer(Modifier.height(10.dp))
                    Text("كثافة المجموعات", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    val maxGrpCount = (workspace.groups.maxOfOrNull { g ->
                        workspace.pilgrims.count { it.groupId == g.id }
                    } ?: 1).coerceAtLeast(1)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        workspace.groups.forEach { g ->
                            val members = workspace.pilgrims.filter { it.groupId == g.id }
                            val delayedHere = members.count { it.delayStatus == "delayed" }
                            val suffix = if (delayedHere > 0) " (${QafilahTime.toArabicDigits(delayedHere)} متأخر)" else ""
                            HorizontalCountBarRow(
                                label = "${g.name} • ${g.zoneEnum.shortLabel}$suffix",
                                count = members.size,
                                maxCount = maxGrpCount,
                                barColor = if (delayedHere > 0) gold else emerald
                            )
                        }
                    }
                }
            }
        }

        // Medications & Rituals Progress Card
        item {
            QafilahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("متابعة الجرعات والمناسك والتعميمات", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = { onOpenExportWithPreset(ReportType.DOSES, null) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("تقرير الأدوية")
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "جرعات اليوم (${QafilahTime.toArabicDigits(doseSlots.size)} جرعة)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))

                val bgTrack = QafilahTheme.extraColors.beigePanel
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    drawRoundRect(color = bgTrack, cornerRadius = CornerRadius(20f, 20f))
                    val total = doseSlots.size.coerceAtLeast(1).toFloat()
                    var xCursor = 0f
                    listOf(
                        takenDoses to emerald,
                        dueDoses to gold,
                        missedDoses to crimson,
                        upcomingDoses to Color(0xFF9E9E9E)
                    ).forEach { (cnt, col) ->
                        if (cnt > 0) {
                            val segW = (cnt / total) * size.width
                            drawRect(color = col, topLeft = Offset(xCursor, 0f), size = Size(segW, size.height))
                            xCursor += segW
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MiniLegendItem("مؤكدة: ${QafilahTime.toArabicDigits(takenDoses)}", emerald)
                    MiniLegendItem("مستحقة: ${QafilahTime.toArabicDigits(dueDoses)}", gold)
                    MiniLegendItem("فائتة: ${QafilahTime.toArabicDigits(missedDoses)}", crimson)
                    MiniLegendItem("قادمة: ${QafilahTime.toArabicDigits(upcomingDoses)}", Color(0xFF7A7A7A))
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))

                val ritualPct = if (ritualsTotal > 0) ritualsDone.toFloat() / ritualsTotal else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("إنجاز مناسك حج التمتع", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${QafilahTime.toArabicDigits(ritualsDone)} من ${QafilahTime.toArabicDigits(ritualsTotal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = emerald,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { ritualPct },
                    color = emerald,
                    trackColor = QafilahTheme.extraColors.beigePanel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        // Fast Export Shortcuts Card
        item {
            QafilahCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                SectionHeaderRow("تصدير سريع لبيانات الحجاج")
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenExportWithPreset(ReportType.PILGRIMS_LIST, ExportPilgrimPreset.ALL) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PDF كشف الحجاج")
                    }
                    OutlinedButton(
                        onClick = onQuickShareCsv,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("analytics_quick_csv_button")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Excel / CSV الحجاج")
                    }
                    if (delayedCount > 0) {
                        OutlinedButton(
                            onClick = { onOpenExportWithPreset(ReportType.PILGRIMS_LIST, ExportPilgrimPreset.DELAYED) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("المتأخرون (${QafilahTime.toArabicDigits(delayedCount)})")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private data class AnalyticsKpiData(
    val title: String,
    val value: String,
    val detail: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
private fun AnalyticsKpiCard(
    data: AnalyticsKpiData,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = data.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = data.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = data.accent,
                maxLines = 1
            )
            Text(
                text = data.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HealthStatRow(label: String, count: Int, total: Int, color: Color) {
    val pct = if (total > 0) (count * 100) / total else 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = "${QafilahTime.toArabicDigits(count)} (${QafilahTime.toArabicDigits(pct)}٪)",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun HorizontalCountBarRow(
    label: String,
    count: Int,
    maxCount: Int,
    barColor: Color
) {
    val ratio = (count.toFloat() / maxCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${QafilahTime.toArabicDigits(count)} حاج",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barColor
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            color = barColor,
            trackColor = QafilahTheme.extraColors.beigePanel,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun MiniLegendItem(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportsExportTab(
    workspace: SupervisorWorkspace,
    selectedType: ReportType,
    onSelectType: (ReportType) -> Unit,
    selectedPilgrimId: String,
    onSelectPilgrim: (String) -> Unit,
    selectedGroupId: String,
    onSelectGroup: (String) -> Unit,
    exportPreset: ExportPilgrimPreset,
    onSelectPreset: (ExportPilgrimPreset) -> Unit,
    listGroupFilterId: String,
    onSelectListGroupFilter: (String) -> Unit,
    hasPassedFilteredIds: Boolean,
    passedFilteredCount: Int,
    resolvedCount: Int,
    options: ReportOptions,
    onOptionsChange: (ReportOptions) -> Unit,
    preview: PdfReportEngine.ReportPreviewModel
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Report Type Cards Strip
        item {
            QafilahCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("١. اختر نوع التقرير", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportType.entries.forEach { rt ->
                        val selected = rt == selectedType
                        Surface(
                            onClick = { onSelectType(rt) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                QafilahTheme.extraColors.beigePanel.copy(alpha = 0.85f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(156.dp)
                                .testTag("report_type_${rt.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = reportIcon(rt),
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "محدد",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = rt.arabicLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = rt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Smart Target Scope & Pilgrim Filters
        if (
            (selectedType == ReportType.PILGRIMS_LIST && workspace.pilgrims.isNotEmpty()) ||
            (selectedType == ReportType.PILGRIM && workspace.pilgrims.isNotEmpty()) ||
            (selectedType == ReportType.GROUP && workspace.groups.isNotEmpty())
        ) {
            item {
                QafilahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("٢. تحديد النطاق والتصفية", style = MaterialTheme.typography.titleMedium)
                        if (selectedType == ReportType.PILGRIMS_LIST) {
                            StatusBadge(
                                label = "${QafilahTime.toArabicDigits(resolvedCount)} حاج",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    if (selectedType == ReportType.PILGRIMS_LIST) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExportPilgrimPreset.entries.forEach { preset ->
                                if (preset == ExportPilgrimPreset.PASSED_FILTER && !hasPassedFilteredIds) return@forEach
                                val label = if (preset == ExportPilgrimPreset.PASSED_FILTER) {
                                    "القائمة المصفّاة (${QafilahTime.toArabicDigits(passedFilteredCount)})"
                                } else {
                                    preset.label
                                }
                                FilterChip(
                                    selected = exportPreset == preset,
                                    onClick = { onSelectPreset(preset) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("export_preset_${preset.name.lowercase()}")
                                )
                            }
                        }
                        if (workspace.groups.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = listGroupFilterId.isBlank(),
                                    onClick = { onSelectListGroupFilter("") },
                                    label = { Text("كل المجموعات") }
                                )
                                workspace.groups.forEach { g ->
                                    FilterChip(
                                        selected = listGroupFilterId == g.id,
                                        onClick = { onSelectListGroupFilter(if (listGroupFilterId == g.id) "" else g.id) },
                                        label = { Text(g.name) }
                                    )
                                }
                            }
                        }
                    }

                    if (selectedType == ReportType.PILGRIM) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            workspace.pilgrims.forEach { p ->
                                FilterChip(
                                    selected = selectedPilgrimId == p.id,
                                    onClick = { onSelectPilgrim(p.id) },
                                    label = { Text("${p.fullName} (${p.refCode})") }
                                )
                            }
                        }
                    }

                    if (selectedType == ReportType.GROUP) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            workspace.groups.forEach { g ->
                                FilterChip(
                                    selected = selectedGroupId == g.id,
                                    onClick = { onSelectGroup(g.id) },
                                    label = { Text(g.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Detailed Content Options Checkboxes
        if (selectedType in listOf(ReportType.CAMPAIGN, ReportType.PILGRIMS_LIST, ReportType.PILGRIM, ReportType.GROUP)) {
            item {
                QafilahCard {
                    Text("٣. خيارات وتفاصيل التصدير", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    ReportOptionRow(
                        label = "بيانات السكن والغرف والهواتف والجواز",
                        checked = options.includeContactAndHousing,
                        onToggle = { onOptionsChange(options.copy(includeContactAndHousing = it)) },
                        tag = "report_opt_housing"
                    )
                    ReportOptionRow(
                        label = "التصنيف الصحي والأمراض والملاحظات",
                        checked = options.includeMedicalDetails,
                        onToggle = { onOptionsChange(options.copy(includeMedicalDetails = it)) },
                        tag = "report_opt_medical"
                    )
                    ReportOptionRow(
                        label = "الأدوية الفعالة وجرعات اليوم",
                        checked = options.includeMedications,
                        onToggle = { onOptionsChange(options.copy(includeMedications = it)) },
                        tag = "report_opt_meds"
                    )
                    ReportOptionRow(
                        label = "المجموعات والموقع في المشاعر وحالة التأخر",
                        checked = options.includeGroupAndDelays,
                        onToggle = { onOptionsChange(options.copy(includeGroupAndDelays = it)) },
                        tag = "report_opt_delays"
                    )
                }
            }
        }

        // 4. Live Executive Document Preview Card
        item {
            QafilahCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("معاينة صفحة التقرير", style = MaterialTheme.typography.titleMedium)
                    StatusBadge(
                        label = "تنسيق تنفيذي A4 + CSV",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            preview.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            preview.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        ) {}
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    preview.stats.forEach { (label, value) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = QafilahTheme.extraColors.beigePanel,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    value,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (preview.sampleLines.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        preview.sampleLines.forEach { (head, sub) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = QafilahTheme.extraColors.beigePanel.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(head, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ReportOptionRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    tag: String
) {
    Surface(
        onClick = { onToggle(!checked) },
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onToggle
            )
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
