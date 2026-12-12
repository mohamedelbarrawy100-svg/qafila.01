package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.model.DoseSlotState
import com.example.model.MedCategory
import com.example.model.MedUnit
import com.example.model.MedicationDispenseLog
import com.example.model.MedicationInventoryItem
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.dialPhone
import com.example.ui.theme.QafilahTheme
import java.text.SimpleDateFormat
import java.util.Locale

private enum class DoseFilterOption(val label: String) {
    ALL("الكل"),
    ATTENTION("متأخرة ومستحقة"),
    UPCOMING("قادمة"),
    TAKEN("تم أخذها")
}

@Composable
fun PharmacyScreen(
    workspace: SupervisorWorkspace,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onSaveInventoryItem: (
        existing: MedicationInventoryItem?,
        name: String,
        category: String,
        strength: String,
        unit: String,
        quantity: Long,
        lowThreshold: Long,
        expiryDate: String,
        notes: String
    ) -> Unit,
    onAdjustInventoryQuantity: (MedicationInventoryItem, Long) -> Unit,
    onDeleteInventoryItem: (MedicationInventoryItem) -> Unit,
    onDispenseFromStock: (stockItem: MedicationInventoryItem, pilgrim: Pilgrim, quantity: Long, reason: String) -> Unit,
    onDispenseCustom: (pilgrim: Pilgrim, medicationName: String, quantity: Long, unit: String, reason: String) -> Unit,
    onDeleteDispenseLog: (MedicationDispenseLog, Boolean) -> Unit,
    onOpenAiCapture: () -> Unit = {},
    onOpenReport: (ReportType) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val today = QafilahTime.todayRiyadh()
    val nowMin = QafilahTime.nowMinutesRiyadh()

    val slots = remember(workspace, today, nowMin) {
        val weights = mapOf(
            DoseSlotState.MISSED to 0,
            DoseSlotState.DUE to 1,
            DoseSlotState.UPCOMING to 2,
            DoseSlotState.TAKEN to 3
        )
        QafilahCopy.buildDoseSlots(workspace, today, nowMin)
            .sortedWith(compareBy({ weights[it.state] ?: 9 }, { it.timeLabel }, { it.pilgrimName }))
    }
    val pilgrimMap = remember(workspace.pilgrims) { workspace.pilgrims.associateBy { it.id } }

    val missedCount = remember(slots) { slots.count { it.state == DoseSlotState.MISSED } }
    val dueCount = remember(slots) { slots.count { it.state == DoseSlotState.DUE } }
    val takenCount = remember(slots) { slots.count { it.state == DoseSlotState.TAKEN } }
    val lowStockCount = remember(workspace.medInventory) {
        workspace.medInventory.count { it.isOutOfStock || it.isLowStock }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var doseSearch by rememberSaveable { mutableStateOf("") }
    var doseFilter by rememberSaveable { mutableStateOf(DoseFilterOption.ALL) }

    var stockSearch by rememberSaveable { mutableStateOf("") }
    var onlyLowStock by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    var logSearch by rememberSaveable { mutableStateOf("") }

    var showStockEditor by remember { mutableStateOf(false) }
    var editingStock by remember { mutableStateOf<MedicationInventoryItem?>(null) }
    var deletingStock by remember { mutableStateOf<MedicationInventoryItem?>(null) }

    var showDispenseDialog by remember { mutableStateOf(false) }
    var dispenseInitialStock by remember { mutableStateOf<MedicationInventoryItem?>(null) }

    var deletingLog by remember { mutableStateOf<MedicationDispenseLog?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "إدارة وصرف الأدوية",
            subtitle = "الأصناف: ${QafilahTime.toArabicDigits(workspace.medInventory.size)} • جرعات اليوم: ${QafilahTime.toArabicDigits(slots.size)} • صرف: ${QafilahTime.toArabicDigits(workspace.dispenseLogs.size)}",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onOpenAiCapture,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pharmacy_ai_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "فحص وتصوير الأدوية بالذكاء الاصطناعي",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.DOSES) },
                    testTagName = "pharmacy_report_button"
                )
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                // Header KPI Summary + Segmented Tabs
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PharmacyKpiChip(
                                label = "أصناف الصيدلية",
                                value = QafilahTime.toArabicDigits(workspace.medInventory.size),
                                highlightAlert = false,
                                modifier = Modifier.weight(1f)
                            )
                            PharmacyKpiChip(
                                label = "نواقص / منخفضة",
                                value = QafilahTime.toArabicDigits(lowStockCount),
                                highlightAlert = lowStockCount > 0,
                                modifier = Modifier.weight(1f)
                            )
                            PharmacyKpiChip(
                                label = "متابعة الجرعات",
                                value = QafilahTime.toArabicDigits(missedCount + dueCount),
                                highlightAlert = missedCount > 0,
                                modifier = Modifier.weight(1f)
                            )
                            PharmacyKpiChip(
                                label = "عمليات الصرف",
                                value = QafilahTime.toArabicDigits(workspace.dispenseLogs.size),
                                highlightAlert = false,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val segColors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            inactiveContainerColor = QafilahTheme.extraColors.beigePanel,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        )
                        val tabLabels = listOf(
                            "جرعات اليوم (${QafilahTime.toArabicDigits(slots.size)})",
                            "المخزون (${QafilahTime.toArabicDigits(workspace.medInventory.size)})",
                            "سجل الصرف (${QafilahTime.toArabicDigits(workspace.dispenseLogs.size)})"
                        )
                        val tabTags = listOf(
                            "pharmacy_tab_doses",
                            "pharmacy_tab_inventory",
                            "pharmacy_tab_dispense_logs"
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            tabLabels.forEachIndexed { index, title ->
                                SegmentedButton(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    shape = SegmentedButtonDefaults.itemShape(index, tabLabels.size),
                                    colors = segColors,
                                    modifier = Modifier.testTag(tabTags[index])
                                ) {
                                    Text(
                                        text = title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        val filteredSlots = remember(slots, doseSearch, doseFilter) {
                            val q = doseSearch.trim()
                            slots.filter { slot ->
                                val matchesFilter = when (doseFilter) {
                                    DoseFilterOption.ALL -> true
                                    DoseFilterOption.ATTENTION -> slot.state == DoseSlotState.MISSED || slot.state == DoseSlotState.DUE
                                    DoseFilterOption.UPCOMING -> slot.state == DoseSlotState.UPCOMING
                                    DoseFilterOption.TAKEN -> slot.state == DoseSlotState.TAKEN
                                }
                                val matchesSearch = q.isBlank() ||
                                    slot.pilgrimName.contains(q, ignoreCase = true) ||
                                    slot.medName.contains(q, ignoreCase = true) ||
                                    slot.roomNo.contains(q, ignoreCase = true)
                                matchesFilter && matchesSearch
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                OutlinedTextField(
                                    value = doseSearch,
                                    onValueChange = { doseSearch = it },
                                    label = { Text("ابحث باسم الحاج أو الدواء أو الغرفة") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        FieldVoiceMicButton(
                                            onAppendText = { spoken -> doseSearch = appendSpokenText(doseSearch, spoken) },
                                            onError = onToast,
                                            testTagName = "pharmacy_dose_search_voice"
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pharmacy_dose_search_input")
                                )
                            }

                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(DoseFilterOption.entries) { opt ->
                                        val count = when (opt) {
                                            DoseFilterOption.ALL -> slots.size
                                            DoseFilterOption.ATTENTION -> missedCount + dueCount
                                            DoseFilterOption.UPCOMING -> slots.count { it.state == DoseSlotState.UPCOMING }
                                            DoseFilterOption.TAKEN -> takenCount
                                        }
                                        FilterChip(
                                            selected = doseFilter == opt,
                                            onClick = { doseFilter = opt },
                                            label = { Text("${opt.label} (${QafilahTime.toArabicDigits(count)})") },
                                            modifier = Modifier.testTag("pharmacy_dose_filter_${opt.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            if (filteredSlots.isEmpty()) {
                                item {
                                    QafilahCard {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (slots.isEmpty()) {
                                                    "لا توجد جرعات مجدولة حالياً. أضف الأدوية من ملف كل حاج."
                                                } else {
                                                    "لا توجد جرعات مطابقة للتصفية الحالية."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = filteredSlots,
                                    key = { "pd_${it.pilgrimId}_${it.medicationId}_${it.timeLabel}" }
                                ) { slot ->
                                    val p = pilgrimMap[slot.pilgrimId]
                                    DoseSlotCard(
                                        slot = slot,
                                        showPilgrimName = true,
                                        onConfirm = {
                                            onConfirmDose(
                                                slot.pilgrimId,
                                                p?.linkedUserId.orEmpty(),
                                                slot.medicationId,
                                                slot.timeLabel
                                            )
                                        },
                                        onUndo = { slot.log?.let { onUndoDose(it.id) } },
                                        onCallPilgrim = { dialPhone(context, slot.pilgrimPhone) },
                                        onOpenPilgrim = { onOpenPilgrimDetail(slot.pilgrimId) }
                                    )
                                }
                            }

                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }

                    1 -> {
                        val filteredStock = remember(workspace.medInventory, stockSearch, onlyLowStock, selectedCategory) {
                            val q = stockSearch.trim()
                            workspace.medInventory.filter { item ->
                                val matchesLow = !onlyLowStock || item.isOutOfStock || item.isLowStock
                                val matchesCat = selectedCategory == null || item.category == selectedCategory
                                val matchesQ = q.isBlank() ||
                                    item.name.contains(q, ignoreCase = true) ||
                                    item.strength.contains(q, ignoreCase = true) ||
                                    item.notes.contains(q, ignoreCase = true)
                                matchesLow && matchesCat && matchesQ
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = stockSearch,
                                        onValueChange = { stockSearch = it },
                                        label = { Text("ابحث في أصناف الصيدلية") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        trailingIcon = {
                                            FieldVoiceMicButton(
                                                onAppendText = { spoken -> stockSearch = appendSpokenText(stockSearch, spoken) },
                                                onError = onToast,
                                                testTagName = "pharmacy_stock_search_voice"
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pharmacy_stock_search_input")
                                    )
                                    Button(
                                        onClick = {
                                            editingStock = null
                                            showStockEditor = true
                                        },
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("add_inventory_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("صنف جديد")
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = onlyLowStock,
                                        onClick = { onlyLowStock = !onlyLowStock },
                                        leadingIcon = if (lowStockCount > 0) {
                                            {
                                                Icon(
                                                    Icons.Default.Warning,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Text("نواقص فقط (${QafilahTime.toArabicDigits(lowStockCount)})")
                                        },
                                        modifier = Modifier.testTag("filter_low_stock_chip")
                                    )
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("كل الفئات") }
                                    )
                                    MedCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat.wireValue,
                                            onClick = {
                                                selectedCategory = if (selectedCategory == cat.wireValue) null else cat.wireValue
                                            },
                                            label = { Text(cat.arabicLabel) }
                                        )
                                    }
                                }
                            }

                            if (filteredStock.isEmpty()) {
                                item {
                                    QafilahCard {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Inventory2,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text("لا توجد أصناف مطابقة في المخزون", style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "أضف أصناف الأدوية المتوفرة في عهدة القافلة لمتابعة الرصيد والصرف للحجاج.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(filteredStock, key = { it.id }) { item ->
                                    InventoryItemCard(
                                        item = item,
                                        isBusy = isBusy,
                                        canDispense = workspace.pilgrims.isNotEmpty(),
                                        onAdjust = { delta -> onAdjustInventoryQuantity(item, delta) },
                                        onEdit = {
                                            editingStock = item
                                            showStockEditor = true
                                        },
                                        onDelete = { deletingStock = item },
                                        onDispense = {
                                            dispenseInitialStock = item
                                            showDispenseDialog = true
                                        }
                                    )
                                }
                            }

                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }

                    else -> {
                        val filteredLogs = remember(workspace.dispenseLogs, logSearch) {
                            val q = logSearch.trim()
                            workspace.dispenseLogs.filter { log ->
                                q.isBlank() ||
                                    log.pilgrimName.contains(q, ignoreCase = true) ||
                                    log.medicationName.contains(q, ignoreCase = true) ||
                                    log.reason.contains(q, ignoreCase = true)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                OutlinedTextField(
                                    value = logSearch,
                                    onValueChange = { logSearch = it },
                                    label = { Text("ابحث في سجل الصرف باسم الحاج أو الدواء") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        FieldVoiceMicButton(
                                            onAppendText = { spoken -> logSearch = appendSpokenText(logSearch, spoken) },
                                            onError = onToast,
                                            testTagName = "pharmacy_log_search_voice"
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pharmacy_log_search_input")
                                )
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            dispenseInitialStock = workspace.medInventory.firstOrNull { it.quantity > 0L }
                                            showDispenseDialog = true
                                        },
                                        enabled = !isBusy && workspace.pilgrims.isNotEmpty(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("quick_dispense_from_log_button")
                                    ) {
                                        Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تسجيل صرف دواء لحاج")
                                    }
                                }
                            }

                            if (filteredLogs.isEmpty()) {
                                item {
                                    QafilahCard {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "لا توجد عمليات صرف مسجلة بعد.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredLogs, key = { it.id }) { log ->
                                    DispenseLogCard(
                                        log = log,
                                        onOpenPilgrim = {
                                            if (pilgrimMap.containsKey(log.pilgrimId)) {
                                                onOpenPilgrimDetail(log.pilgrimId)
                                            }
                                        },
                                        onDelete = { deletingLog = log }
                                    )
                                }
                            }

                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showStockEditor) {
        InventoryEditorDialog(
            existing = editingStock,
            onDismiss = { showStockEditor = false },
            onToast = onToast,
            onSave = { name, category, strength, unit, qty, threshold, expiry, notes ->
                showStockEditor = false
                onSaveInventoryItem(editingStock, name, category, strength, unit, qty, threshold, expiry, notes)
            }
        )
    }

    deletingStock?.let { item ->
        ConfirmDangerDialog(
            title = "حذف صنف من الصيدلية",
            message = "هل تريد حذف «${item.name}» من مخزون الصيدلية نهائياً؟",
            onConfirm = {
                deletingStock = null
                onDeleteInventoryItem(item)
            },
            onDismiss = { deletingStock = null }
        )
    }

    if (showDispenseDialog) {
        DispenseMedicationDialog(
            pilgrims = workspace.pilgrims,
            inventory = workspace.medInventory,
            preselectedStock = dispenseInitialStock,
            preselectedPilgrim = null,
            onDismiss = { showDispenseDialog = false },
            onToast = onToast,
            onDispenseStock = { stockItem, pilgrim, qty, reason ->
                showDispenseDialog = false
                onDispenseFromStock(stockItem, pilgrim, qty, reason)
            },
            onDispenseCustom = { pilgrim, medName, qty, unit, reason ->
                showDispenseDialog = false
                onDispenseCustom(pilgrim, medName, qty, unit, reason)
            }
        )
    }

    deletingLog?.let { log ->
        DeleteDispenseLogDialog(
            log = log,
            onDismiss = { deletingLog = null },
            onConfirmDelete = { restore ->
                deletingLog = null
                onDeleteDispenseLog(log, restore)
            }
        )
    }
}

@Composable
private fun PharmacyKpiChip(
    label: String,
    value: String,
    highlightAlert: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlightAlert) MaterialTheme.colorScheme.errorContainer else QafilahTheme.extraColors.beigePanel,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlightAlert) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlightAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InventoryItemCard(
    item: MedicationInventoryItem,
    isBusy: Boolean,
    canDispense: Boolean,
    onAdjust: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDispense: () -> Unit
) {
    val isOut = item.isOutOfStock
    val isLow = item.isLowStock
    val badgeLabel = when {
        isOut -> "نفد الرصيد"
        isLow -> "رصيد منخفض"
        else -> "متوفر"
    }
    val badgeBg = when {
        isOut -> MaterialTheme.colorScheme.errorContainer
        isLow -> QafilahTheme.extraColors.warningContainer
        else -> QafilahTheme.extraColors.successContainer
    }
    val badgeFg = when {
        isOut -> MaterialTheme.colorScheme.error
        isLow -> QafilahTheme.extraColors.onWarning
        else -> QafilahTheme.extraColors.onSuccess
    }

    QafilahCard(
        borderColor = when {
            isOut -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            isLow -> QafilahTheme.extraColors.sacredGold.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outline
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalPharmacy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(item.name)
                            if (item.strength.isNotBlank()) append(" • ${item.strength}")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.categoryEnum.arabicLabel +
                            if (item.expiryDate.isNotBlank()) " • الصلاحية: ${item.expiryDate}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusBadge(label = badgeLabel, containerColor = badgeBg, contentColor = badgeFg)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${QafilahTime.toArabicDigits(item.quantity.toInt())} ${item.unitEnum.arabicLabel}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "(تنبيه عند ${QafilahTime.toArabicDigits(item.lowThreshold.toInt())})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_stock_${item.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل الصنف", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_stock_${item.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف الصنف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (item.notes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onAdjust(-1L) },
                enabled = !isBusy && item.quantity > 0L,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dec_stock_${item.id}")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "إنقاص ١", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("١")
            }
            OutlinedButton(
                onClick = { onAdjust(10L) },
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("inc10_stock_${item.id}")
            ) {
                Icon(Icons.Default.Add, contentDescription = "توريد ١٠", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("١٠")
            }
            Button(
                onClick = onDispense,
                enabled = !isBusy && item.quantity > 0L && canDispense,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dispense_stock_${item.id}")
            ) {
                Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (item.quantity > 0L) "صرف لحاج" else "الرصيد صفر")
            }
        }
    }
}

@Composable
private fun DispenseLogCard(
    log: MedicationDispenseLog,
    onOpenPilgrim: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(log.dispensedAt) {
        log.dispensedAt?.toDate()?.let { date ->
            SimpleDateFormat("HH:mm", Locale("ar")).format(date)
        }.orEmpty()
    }
    QafilahCard(onClick = onOpenPilgrim) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.medicationName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = log.pilgrimName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val dateLine = buildList {
                    if (log.day.isNotBlank()) add(QafilahTime.formatArabicShortDate(log.day))
                    if (timeText.isNotBlank()) add("الساعة $timeText")
                }.joinToString(" • ")
                if (dateLine.isNotBlank()) {
                    Text(
                        text = dateLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (log.reason.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "السبب: ${log.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    label = "${QafilahTime.toArabicDigits(log.quantityDispensed.toInt())} ${log.unitEnum.arabicLabel}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_dispense_${log.id}")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "حذف سجل الصرف",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InventoryEditorDialog(
    existing: MedicationInventoryItem?,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onSave: (
        name: String,
        category: String,
        strength: String,
        unit: String,
        quantity: Long,
        lowThreshold: Long,
        expiryDate: String,
        notes: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: MedCategory.CHRONIC.wireValue) }
    var strength by remember { mutableStateOf(existing?.strength ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: MedUnit.TABLET.wireValue) }
    var qtyText by remember { mutableStateOf((existing?.quantity ?: 30L).toString()) }
    var thresholdText by remember { mutableStateOf((existing?.lowThreshold ?: 10L).toString()) }
    var expiryDate by remember { mutableStateOf(existing?.expiryDate ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    val parsedQty = qtyText.trim().toLongOrNull()
    val parsedThreshold = thresholdText.trim().toLongOrNull() ?: 10L
    val expiryValid = expiryDate.isBlank() || expiryDate.trim().length == 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة صنف لصيدلية القافلة" else "تعديل بيانات الصنف") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الدواء") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> name = appendSpokenText(name, spoken) },
                            onError = onToast,
                            testTagName = "inv_name_voice"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inv_name_input")
                )
                OutlinedTextField(
                    value = strength,
                    onValueChange = { strength = it },
                    label = { Text("التركيز (مثال: ٥٠٠ مجم)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("التصنيف:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.wireValue,
                            onClick = { category = cat.wireValue },
                            label = { Text(cat.arabicLabel) }
                        )
                    }
                }

                Text("وحدة الصرف:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u.wireValue,
                            onClick = { unit = u.wireValue },
                            label = { Text(u.arabicLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("الكمية المتوفرة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_qty_input")
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("حد التنبيه") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_threshold_input")
                    )
                }

                OutlinedTextField(
                    value = expiryDate,
                    onValueChange = { expiryDate = it.take(10) },
                    label = { Text("تاريخ الانتهاء (اختياري YYYY-MM-DD)") },
                    placeholder = { Text("2027-06-30") },
                    isError = !expiryValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات وإرشادات الاستخدام") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> notes = appendSpokenText(notes, spoken) },
                            onError = onToast,
                            testTagName = "inv_notes_voice"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        category,
                        strength,
                        unit,
                        parsedQty ?: 0L,
                        parsedThreshold,
                        expiryDate,
                        notes
                    )
                },
                enabled = name.isNotBlank() && parsedQty != null && expiryValid,
                modifier = Modifier.testTag("save_inventory_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DispenseMedicationDialog(
    pilgrims: List<Pilgrim>,
    inventory: List<MedicationInventoryItem>,
    preselectedStock: MedicationInventoryItem? = null,
    preselectedPilgrim: Pilgrim? = null,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onDispenseStock: (stockItem: MedicationInventoryItem, pilgrim: Pilgrim, quantity: Long, reason: String) -> Unit,
    onDispenseCustom: (pilgrim: Pilgrim, medicationName: String, quantity: Long, unit: String, reason: String) -> Unit
) {
    val availableStock = remember(inventory) { inventory.filter { it.quantity > 0L } }
    var useStock by remember {
        mutableStateOf(preselectedStock != null || availableStock.isNotEmpty())
    }
    var selectedStock by remember {
        mutableStateOf(preselectedStock ?: availableStock.firstOrNull())
    }
    var selectedPilgrim by remember {
        mutableStateOf(preselectedPilgrim ?: pilgrims.firstOrNull())
    }
    var pilgrimSearch by remember { mutableStateOf("") }
    var customMedName by remember { mutableStateOf("") }
    var customUnit by remember { mutableStateOf(MedUnit.TABLET.wireValue) }
    var quantity by remember { mutableLongStateOf(1L) }
    var reason by remember { mutableStateOf("") }

    val filteredPilgrims = remember(pilgrims, pilgrimSearch) {
        val q = pilgrimSearch.trim()
        if (q.isBlank()) pilgrims else pilgrims.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.roomNo.contains(q, ignoreCase = true) ||
                it.refCode.contains(q, ignoreCase = true)
        }
    }

    val maxStockQty = selectedStock?.quantity ?: 10000L
    val canSubmit = selectedPilgrim != null && quantity >= 1L && if (useStock) {
        selectedStock != null && quantity <= (selectedStock?.quantity ?: 0L)
    } else {
        customMedName.isNotBlank()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("صرف دواء لحاج") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (preselectedPilgrim == null) {
                    Text("اختر الحاج:", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = pilgrimSearch,
                        onValueChange = { pilgrimSearch = it },
                        label = { Text("بحث بالاسم أو الغرفة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredPilgrims.take(25).forEach { p ->
                            FilterChip(
                                selected = selectedPilgrim?.id == p.id,
                                onClick = { selectedPilgrim = p },
                                label = { Text("${p.fullName}${if (p.roomNo.isNotBlank()) " (${p.roomNo})" else ""}") }
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "الحاج: ${preselectedPilgrim.fullName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (availableStock.isNotEmpty() && preselectedStock == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = useStock,
                            onClick = {
                                useStock = true
                                if (selectedStock == null) selectedStock = availableStock.firstOrNull()
                            },
                            label = { Text("من مخزون الصيدلية") }
                        )
                        FilterChip(
                            selected = !useStock,
                            onClick = { useStock = false },
                            label = { Text("دواء خارج المخزون") }
                        )
                    }
                }

                if (useStock) {
                    if (availableStock.isEmpty()) {
                        Text(
                            "لا توجد أصناف متوفرة بالمخزون حالياً، يمكنك التسجيل كصرف حر.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text("الصنف الدوائي:", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableStock.forEach { st ->
                                FilterChip(
                                    selected = selectedStock?.id == st.id,
                                    onClick = {
                                        selectedStock = st
                                        if (quantity > st.quantity) quantity = st.quantity.coerceAtLeast(1L)
                                    },
                                    label = {
                                        Text("${st.name} (${QafilahTime.toArabicDigits(st.quantity.toInt())} ${st.unitEnum.arabicLabel})")
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customMedName,
                        onValueChange = { customMedName = it },
                        label = { Text("اسم الدواء المصروف") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> customMedName = appendSpokenText(customMedName, spoken) },
                                onError = onToast,
                                testTagName = "dispense_custom_name_voice"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MedUnit.entries.forEach { u ->
                            FilterChip(
                                selected = customUnit == u.wireValue,
                                onClick = { customUnit = u.wireValue },
                                label = { Text(u.arabicLabel) }
                            )
                        }
                    }
                }

                // Quantity Stepper
                val activeUnitLabel = if (useStock) {
                    selectedStock?.unitEnum?.arabicLabel ?: "وحدة"
                } else {
                    MedUnit.fromWire(customUnit).arabicLabel
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الكمية المصروفة ($activeUnitLabel):",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (quantity > 1L) quantity-- },
                            enabled = quantity > 1L,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "إنقاص الكمية", modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = QafilahTime.toArabicDigits(quantity.toInt()),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { if (!useStock || quantity < maxStockQty) quantity++ },
                            enabled = !useStock || quantity < maxStockQty,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "زيادة الكمية", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الصرف / الملاحظة الطبية (اختياري)") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> reason = appendSpokenText(reason, spoken) },
                            onError = onToast,
                            testTagName = "dispense_reason_voice"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dispense_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetPilgrim = selectedPilgrim ?: return@Button
                    if (useStock) {
                        val stock = selectedStock ?: return@Button
                        onDispenseStock(stock, targetPilgrim, quantity, reason)
                    } else {
                        onDispenseCustom(targetPilgrim, customMedName, quantity, customUnit, reason)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("confirm_dispense_button")
            ) {
                Text("تأكيد الصرف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun DeleteDispenseLogDialog(
    log: MedicationDispenseLog,
    onDismiss: () -> Unit,
    onConfirmDelete: (restoreToStock: Boolean) -> Unit
) {
    var restoreToStock by remember { mutableStateOf(log.stockItemId.isNotBlank()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف سجل الصرف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "هل تريد حذف سجل صرف «${log.medicationName}» للحاج «${log.pilgrimName}»؟",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (log.stockItemId.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = restoreToStock,
                            onCheckedChange = { restoreToStock = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "إرجاع الكمية (${QafilahTime.toArabicDigits(log.quantityDispensed.toInt())} ${log.unitEnum.arabicLabel}) إلى مخزون الصيدلية",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(restoreToStock) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("تأكيد الحذف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
