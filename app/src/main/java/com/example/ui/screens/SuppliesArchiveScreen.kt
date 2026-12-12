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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiCaptureArchive
import com.example.model.OwnerScope
import com.example.model.Pilgrim
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.model.SupplyCategory
import com.example.model.SupplyItem
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.QafilahCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.QafilahTheme
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuppliesArchiveScreen(
    workspace: SupervisorWorkspace,
    initialTab: Int = 0,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenAiCapture: (mode: String) -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onSaveSupplyItem: (
        existing: SupplyItem?,
        name: String,
        category: String,
        specs: String,
        unitLabel: String,
        quantity: Long,
        ownerScope: String,
        pilgrimId: String,
        pilgrimName: String,
        storageLocation: String,
        status: String,
        source: String,
        notes: String
    ) -> Unit,
    onAdjustSupplyQuantity: (SupplyItem, Long) -> Unit,
    onToggleSupplyArchiveStatus: (SupplyItem) -> Unit,
    onDeleteSupplyItem: (SupplyItem) -> Unit,
    onDeleteAiArchive: (AiCaptureArchive) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showArchivedItems by rememberSaveable { mutableStateOf(false) }

    var showSupplyEditor by remember { mutableStateOf(false) }
    var editingSupply by remember { mutableStateOf<SupplyItem?>(null) }
    var deletingSupply by remember { mutableStateOf<SupplyItem?>(null) }
    var deletingArchive by remember { mutableStateOf<AiCaptureArchive?>(null) }

    val supervisorSupplies = remember(workspace.supplyItems, searchQuery, showArchivedItems) {
        workspace.supplyItems.filter { item ->
            item.ownerScope == "supervisor" &&
                (showArchivedItems || !item.isArchived) &&
                (searchQuery.isBlank() ||
                    item.name.contains(searchQuery, ignoreCase = true) ||
                    item.specs.contains(searchQuery, ignoreCase = true) ||
                    item.storageLocation.contains(searchQuery, ignoreCase = true))
        }
    }

    val pilgrimSupplies = remember(workspace.supplyItems, searchQuery, showArchivedItems) {
        workspace.supplyItems.filter { item ->
            item.ownerScope == "pilgrim" &&
                (showArchivedItems || !item.isArchived) &&
                (searchQuery.isBlank() ||
                    item.name.contains(searchQuery, ignoreCase = true) ||
                    item.pilgrimName.contains(searchQuery, ignoreCase = true) ||
                    item.storageLocation.contains(searchQuery, ignoreCase = true))
        }
    }

    val archives = remember(workspace.aiCaptureArchives, searchQuery) {
        workspace.aiCaptureArchives.filter { arch ->
            searchQuery.isBlank() ||
                arch.title.contains(searchQuery, ignoreCase = true) ||
                arch.summary.contains(searchQuery, ignoreCase = true) ||
                arch.transcript.contains(searchQuery, ignoreCase = true) ||
                arch.itemsSummary.contains(searchQuery, ignoreCase = true) ||
                arch.pilgrimName.contains(searchQuery, ignoreCase = true)
        }
    }

    val totalSupUnits = remember(workspace.supplyItems) {
        workspace.supplyItems.filter { it.ownerScope == "supervisor" && !it.isArchived }.sumOf { it.quantity }
    }
    val totalPilgrimUnits = remember(workspace.supplyItems) {
        workspace.supplyItems.filter { it.ownerScope == "pilgrim" && !it.isArchived }.sumOf { it.quantity }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "المخزن والعهدة والأرشيف",
                subtitle = "عهدة المشرف: ${QafilahTime.toArabicDigits(totalSupUnits.toInt())} • الحجاج: ${QafilahTime.toArabicDigits(totalPilgrimUnits.toInt())} • أرشيف AI: ${QafilahTime.toArabicDigits(workspace.aiCaptureArchives.size)}",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { onOpenAiCapture("image") },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("supplies_open_ai_capture_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "تحليل جديد بالكاميرا والصوت",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )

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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                                    modifier = Modifier.testTag("supplies_tab_supervisor")
                                ) {
                                    Text("عهدة المشرف", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SegmentedButton(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                                    modifier = Modifier.testTag("supplies_tab_pilgrims")
                                ) {
                                    Text("متعلقات الحجاج", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SegmentedButton(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                                    modifier = Modifier.testTag("supplies_tab_archive")
                                ) {
                                    Text("أرشيف AI", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                placeholder = { Text("ابحث في الأصناف أو الحجاج أو الأرشيف...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (selectedTab != 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = showArchivedItems,
                                        onClick = { showArchivedItems = !showArchivedItems },
                                        label = { Text(if (showArchivedItems) "عرض النشط والمؤرشف" else "إظهار المؤرشفة") }
                                    )
                                    TextButton(
                                        onClick = {
                                            editingSupply = null
                                            showSupplyEditor = true
                                        },
                                        modifier = Modifier.testTag("supplies_manual_add_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("إضافة يدوية")
                                    }
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (selectedTab) {
                            0 -> {
                                if (supervisorSupplies.isEmpty()) {
                                    item {
                                        EmptySuppliesCard(
                                            message = "لا توجد مستلزمات أو أجهزة مسجلة في عهدة المشرف حالياً.",
                                            onOpenCamera = { onOpenAiCapture("image") },
                                            onOpenAudio = { onOpenAiCapture("audio") }
                                        )
                                    }
                                } else {
                                    items(supervisorSupplies, key = { it.id }) { item ->
                                        SupplyItemCard(
                                            item = item,
                                            isBusy = isBusy,
                                            onOpenPilgrimDetail = null,
                                            onAdjustQty = { delta -> onAdjustSupplyQuantity(item, delta) },
                                            onToggleArchive = { onToggleSupplyArchiveStatus(item) },
                                            onEdit = {
                                                editingSupply = item
                                                showSupplyEditor = true
                                            },
                                            onDelete = { deletingSupply = item }
                                        )
                                    }
                                }
                            }

                            1 -> {
                                if (pilgrimSupplies.isEmpty()) {
                                    item {
                                        EmptySuppliesCard(
                                            message = "لا توجد متعلقات أو أجهزة خاصة بالحجاج مسجلة حتى الآن.",
                                            onOpenCamera = { onOpenAiCapture("image") },
                                            onOpenAudio = { onOpenAiCapture("audio") }
                                        )
                                    }
                                } else {
                                    items(pilgrimSupplies, key = { it.id }) { item ->
                                        SupplyItemCard(
                                            item = item,
                                            isBusy = isBusy,
                                            onOpenPilgrimDetail = {
                                                if (item.pilgrimId.isNotBlank()) onOpenPilgrimDetail(item.pilgrimId)
                                            },
                                            onAdjustQty = { delta -> onAdjustSupplyQuantity(item, delta) },
                                            onToggleArchive = { onToggleSupplyArchiveStatus(item) },
                                            onEdit = {
                                                editingSupply = item
                                                showSupplyEditor = true
                                            },
                                            onDelete = { deletingSupply = item }
                                        )
                                    }
                                }
                            }

                            2 -> {
                                if (archives.isEmpty()) {
                                    item {
                                        EmptySuppliesCard(
                                            message = "سجل الأرشيف الذكي فارغ. صوّر أدوية أو سجّل ملاحظة صوتية ليتم فرزها وحفظها هنا.",
                                            onOpenCamera = { onOpenAiCapture("image") },
                                            onOpenAudio = { onOpenAiCapture("audio") }
                                        )
                                    }
                                } else {
                                    items(archives, key = { it.id }) { arch ->
                                        AiArchiveRecordCard(
                                            archive = arch,
                                            onOpenPilgrim = {
                                                if (arch.pilgrimId.isNotBlank()) onOpenPilgrimDetail(arch.pilgrimId)
                                            },
                                            onDelete = { deletingArchive = arch }
                                        )
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onOpenAiCapture("image") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("supplies_fab_ai_capture")
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = "فحص جديد بالذكاء الاصطناعي")
        }
    }

    if (showSupplyEditor) {
        SupplyEditorDialog(
            existing = editingSupply,
            defaultOwnerScope = if (selectedTab == 1) "pilgrim" else "supervisor",
            pilgrims = workspace.pilgrims,
            onDismiss = { showSupplyEditor = false },
            onSave = { name, category, specs, unitLabel, qty, scope, pId, pName, location, notes ->
                showSupplyEditor = false
                onSaveSupplyItem(
                    editingSupply,
                    name,
                    category,
                    specs,
                    unitLabel,
                    qty,
                    scope,
                    pId,
                    pName,
                    location,
                    editingSupply?.status ?: "active",
                    editingSupply?.source ?: "manual",
                    notes
                )
            }
        )
    }

    deletingSupply?.let { target ->
        ConfirmDangerDialog(
            title = "حذف من العهدة",
            message = "هل تريد حذف «${target.name}» نهائياً من السجل؟",
            onConfirm = {
                deletingSupply = null
                onDeleteSupplyItem(target)
            },
            onDismiss = { deletingSupply = null }
        )
    }

    deletingArchive?.let { target ->
        ConfirmDangerDialog(
            title = "حذف سجل الأرشيف",
            message = "سيتم حذف السجل المؤرشف «${target.title}» دون التأثير على الأصناف الموزعة سابقاً.",
            onConfirm = {
                deletingArchive = null
                onDeleteAiArchive(target)
            },
            onDismiss = { deletingArchive = null }
        )
    }
}

@Composable
private fun EmptySuppliesCard(
    message: String,
    onOpenCamera: () -> Unit,
    onOpenAudio: () -> Unit
) {
    QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenCamera,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تصوير ذكي")
            }
            OutlinedButton(
                onClick = onOpenAudio,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تسجيل صوتي")
            }
        }
    }
}

@Composable
private fun SupplyItemCard(
    item: SupplyItem,
    isBusy: Boolean,
    onOpenPilgrimDetail: (() -> Unit)?,
    onAdjustQty: (Long) -> Unit,
    onToggleArchive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sourceBadge = when (item.source) {
        "ai_camera" -> "عدسة AI"
        "ai_voice" -> "صوت AI"
        else -> "يدوي"
    }
    QafilahCard(
        containerColor = if (item.isArchived) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = if (item.ownerScope == "pilgrim") Icons.Default.Person else Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildList {
                            add(item.categoryEnum.arabicLabel)
                            if (item.specs.isNotBlank()) add(item.specs)
                            if (item.storageLocation.isNotBlank()) add(item.storageLocation)
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusBadge(
                label = if (item.isArchived) "مؤرشف" else sourceBadge,
                containerColor = if (item.isArchived) MaterialTheme.colorScheme.surfaceVariant else QafilahTheme.extraColors.sacredGoldContainer,
                contentColor = if (item.isArchived) MaterialTheme.colorScheme.onSurfaceVariant else QafilahTheme.extraColors.sacredGold
            )
        }

        if (item.pilgrimName.isNotBlank() && onOpenPilgrimDetail != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenPilgrimDetail) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("الحاج: ${item.pilgrimName}")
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
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { onAdjustQty(-1L) },
                    enabled = !isBusy && item.quantity > 0L,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "إنقاص الكمية", modifier = Modifier.size(18.dp))
                }
                StatusBadge(
                    label = "${QafilahTime.toArabicDigits(item.quantity.toInt())} ${item.unitLabel}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = { onAdjustQty(1L) },
                    enabled = !isBusy,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "زيادة الكمية", modifier = Modifier.size(18.dp))
                }
            }

            Row {
                IconButton(onClick = onToggleArchive, enabled = !isBusy, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (item.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                        contentDescription = if (item.isArchived) "استعادة من الأرشيف" else "أرشفة الصنف",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onEdit, enabled = !isBusy, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, enabled = !isBusy, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "حذف",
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
private fun AiArchiveRecordCard(
    archive: AiCaptureArchive,
    onOpenPilgrim: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(archive.createdAt) {
        archive.createdAt?.toDate()?.let { d ->
            SimpleDateFormat("dd MMM • hh:mm a", Locale("ar")).format(d)
        }.orEmpty()
    }

    QafilahCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = if (archive.captureMode == "audio") Icons.Default.GraphicEq else Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Column {
                    Text(archive.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val meta = buildList {
                        add(if (archive.captureMode == "audio") "تسجيل صوتي AI" else "تصوير ذكي AI")
                        if (dateLabel.isNotBlank()) add(dateLabel)
                    }.joinToString(" • ")
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "حذف السجل",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusBadge(
                label = "${QafilahTime.toArabicDigits(archive.totalItems.toInt())} صنف • ${QafilahTime.toArabicDigits(archive.totalUnits.toInt())} وحدة",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
            )
            StatusBadge(
                label = if (archive.archivedOnly) "أرشفة فقط" else "موزّع بالأقسام",
                containerColor = QafilahTheme.extraColors.beigePanel,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }

        if (archive.pilgrimName.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onOpenPilgrim) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("مرتبط بالحاج: ${archive.pilgrimName}")
            }
        }

        if (archive.summary.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(archive.summary, style = MaterialTheme.typography.bodySmall)
        }

        if (archive.transcript.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = QafilahTheme.extraColors.beigePanel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "التفريغ الصوتي: «${archive.transcript}»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (archive.itemsSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = archive.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (archive.routedSections.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                archive.routedSections.forEach { sec ->
                    StatusBadge(
                        label = sec,
                        containerColor = QafilahTheme.extraColors.sacredGoldContainer,
                        contentColor = QafilahTheme.extraColors.sacredGold
                    )
                }
            }
        }
    }
}

@Composable
private fun SupplyEditorDialog(
    existing: SupplyItem?,
    defaultOwnerScope: String,
    pilgrims: List<Pilgrim>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        specs: String,
        unitLabel: String,
        quantity: Long,
        ownerScope: String,
        pilgrimId: String,
        pilgrimName: String,
        storageLocation: String,
        notes: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: if (defaultOwnerScope == "pilgrim") "pilgrim_belonging" else "camp_logistics") }
    var specs by remember { mutableStateOf(existing?.specs ?: "") }
    var unitLabel by remember { mutableStateOf(existing?.unitLabel ?: "قطعة") }
    var qtyText by remember { mutableStateOf((existing?.quantity ?: 1L).toString()) }
    var ownerScope by remember { mutableStateOf(existing?.ownerScope ?: defaultOwnerScope) }
    var selectedPilgrimId by remember {
        mutableStateOf(existing?.pilgrimId?.ifBlank { pilgrims.firstOrNull()?.id.orEmpty() } ?: pilgrims.firstOrNull()?.id.orEmpty())
    }
    var storageLocation by remember { mutableStateOf(existing?.storageLocation ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    val selectedPilgrim = pilgrims.firstOrNull { it.id == selectedPilgrimId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة عهدة أو متعلقات" else "تعديل بيانات الصنف") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الصنف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ownerScope == "supervisor",
                        onClick = { ownerScope = "supervisor" },
                        label = { Text("عهدة المشرف") }
                    )
                    FilterChip(
                        selected = ownerScope == "pilgrim",
                        onClick = { ownerScope = "pilgrim" },
                        enabled = pilgrims.isNotEmpty(),
                        label = { Text("خاص بحاج") }
                    )
                }
                if (ownerScope == "pilgrim" && pilgrims.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pilgrims.forEach { p ->
                            FilterChip(
                                selected = selectedPilgrimId == p.id,
                                onClick = { selectedPilgrimId = p.id },
                                label = { Text(p.fullName) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupplyCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.wireValue,
                            onClick = { category = cat.wireValue },
                            label = { Text(cat.arabicLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                        label = { Text("الكمية") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("الوحدة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = specs,
                    onValueChange = { specs = it },
                    label = { Text("المواصفات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storageLocation,
                    onValueChange = { storageLocation = it },
                    label = { Text("مكان الحفظ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = (qtyText.toLongOrNull() ?: 1L).coerceIn(0L, 100000L)
                    onSave(
                        name,
                        category,
                        specs,
                        unitLabel,
                        qty,
                        ownerScope,
                        if (ownerScope == "pilgrim") selectedPilgrim?.id.orEmpty() else "",
                        if (ownerScope == "pilgrim") selectedPilgrim?.fullName.orEmpty() else "",
                        storageLocation,
                        notes
                    )
                },
                enabled = name.isNotBlank() && (ownerScope == "supervisor" || selectedPilgrim != null)
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
