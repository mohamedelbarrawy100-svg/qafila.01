package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.QrCameraScannerCard
import com.example.core.QrCodeCanvas
import com.example.core.extractPilgrimMatchFromQr
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.VerificationCodeBoxesRow
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareText
import com.example.ui.theme.QafilahTheme
import kotlinx.coroutines.launch

private enum class LinkingFilterTab(val label: String) {
    ALL("الكل"),
    PENDING("بانتظار الربط"),
    LINKED("مربوط")
}

@Composable
fun LinkingCenterScreen(
    workspace: SupervisorWorkspace,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRotateCode: (Pilgrim, (String) -> Unit) -> Unit,
    onEnsureAllCodes: (List<Pilgrim>) -> Unit,
    onUnlinkDevice: (Pilgrim) -> Unit,
    onOpenJoinAsPilgrim: () -> Unit,
    onOpenPhonePreview: (String) -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onOpenNewPilgrim: () -> Unit,
    onOpenReport: (ReportType) -> Unit = {},
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showCameraScanner by rememberSaveable { mutableStateOf(false) }
    var unmatchedQrText by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val activeFilter = LinkingFilterTab.entries.getOrElse(filterIndex) { LinkingFilterTab.ALL }

    var selectedPilgrimId by rememberSaveable {
        mutableStateOf(
            workspace.pilgrims.firstOrNull { it.linkedUserId.isBlank() }?.id
                ?: workspace.pilgrims.firstOrNull()?.id.orEmpty()
        )
    }

    LaunchedEffect(workspace.pilgrims) {
        if (workspace.pilgrims.none { it.id == selectedPilgrimId }) {
            selectedPilgrimId = workspace.pilgrims.firstOrNull { it.linkedUserId.isBlank() }?.id
                ?: workspace.pilgrims.firstOrNull()?.id.orEmpty()
        }
    }

    val selectedPilgrim = remember(workspace.pilgrims, selectedPilgrimId) {
        workspace.pilgrims.firstOrNull { it.id == selectedPilgrimId }
    }
    val groupMap = remember(workspace.groups) { workspace.groups.associateBy { it.id } }

    val totalCount = workspace.pilgrims.size
    val linkedCount = remember(workspace.pilgrims) {
        workspace.pilgrims.count { it.linkedUserId.isNotBlank() }
    }
    val pendingCount = (totalCount - linkedCount).coerceAtLeast(0)
    val missingCodeCount = remember(workspace.pilgrims) {
        workspace.pilgrims.count { it.accessCode.length != 6 || !it.accessCode.all(Char::isDigit) }
    }

    val filteredPilgrims = remember(workspace.pilgrims, searchQuery, activeFilter) {
        val q = searchQuery.trim()
        workspace.pilgrims.filter { p ->
            val matchesFilter = when (activeFilter) {
                LinkingFilterTab.ALL -> true
                LinkingFilterTab.PENDING -> p.linkedUserId.isBlank()
                LinkingFilterTab.LINKED -> p.linkedUserId.isNotBlank()
            }
            val matchesQuery = q.isBlank() ||
                p.fullName.contains(q, ignoreCase = true) ||
                p.roomNo.contains(q, ignoreCase = true) ||
                p.refCode.contains(q, ignoreCase = true) ||
                p.accessCode.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "ربط الحجاج ورموز التحقق",
            subtitle = "كاميرا QR ونظام توليد رمز ٦ أرقام",
            onBack = onBack,
            actions = {
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.LINKING) },
                    testTagName = "linking_report_button"
                )
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Overview + Camera Scan Trigger Card
                item {
                    QafilahCard(containerColor = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("مركز الربط الفوري", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "امسح بطاقة الحاج بالكاميرا أو ولّد رمز تحقق من ٦ أرقام ورمز QR للمسح من هاتف الحاج.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(24.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(
                                label = "الإجمالي: ${QafilahTime.toArabicDigits(totalCount)}",
                                containerColor = QafilahTheme.extraColors.beigePanel,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                            StatusBadge(
                                label = "مربوط: ${QafilahTime.toArabicDigits(linkedCount)}",
                                containerColor = QafilahTheme.extraColors.successContainer,
                                contentColor = QafilahTheme.extraColors.onSuccess
                            )
                            StatusBadge(
                                label = "بانتظار الربط: ${QafilahTime.toArabicDigits(pendingCount)}",
                                containerColor = QafilahTheme.extraColors.warningContainer,
                                contentColor = QafilahTheme.extraColors.onWarning
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                unmatchedQrText = null
                                showCameraScanner = !showCameraScanner
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("linking_scan_pilgrim_qr_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (showCameraScanner) "إغلاق كاميرا المسح" else "مسح QR الخاص بالحاج بالكاميرا")
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenJoinAsPilgrim,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("linking_open_join_screen_button")
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("ربط هذا الهاتف كحاج (مسح QR / إدخال ٦ أرقام)")
                        }
                    }
                }

                // Inline Camera QR Scanner (Supervisor scans pilgrim badge / Nusuk QR / Join QR)
                if (showCameraScanner) {
                    item {
                        QrCameraScannerCard(
                            title = "مسح رمز QR الخاص بالحاج",
                            instructionText = "وجّه الكاميرا نحو بطاقة نسك أو رمز QR الخاص بالحاج لتحديد ملفه وتوليد رمز التحقق فوراً.",
                            onCodeDetected = {},
                            onRawQrDetected = { rawQr ->
                                showCameraScanner = false
                                val matched = extractPilgrimMatchFromQr(rawQr, workspace.pilgrims)
                                if (matched != null) {
                                    unmatchedQrText = null
                                    selectedPilgrimId = matched.id
                                    if (matched.accessCode.length != 6 || !matched.accessCode.all(Char::isDigit)) {
                                        onRotateCode(matched) { newCode ->
                                            onToast("تم تحديد ${matched.fullName} وتوليد رمز ${QafilahCopy.spacedCode(newCode)}")
                                        }
                                    } else {
                                        onToast("تم تحديد الحاج: ${matched.fullName}")
                                    }
                                    scope.launch {
                                        listState.animateScrollToItem(1)
                                    }
                                } else {
                                    unmatchedQrText = rawQr
                                }
                            },
                            onClose = { showCameraScanner = false }
                        )
                    }
                }

                // Unmatched QR feedback card
                if (!unmatchedQrText.isNullOrBlank()) {
                    item {
                        QafilahCard(
                            containerColor = QafilahTheme.extraColors.warningContainer,
                            borderColor = QafilahTheme.extraColors.onWarning.copy(alpha = 0.35f)
                        ) {
                            Text(
                                "لم يطابق الرمز الممسوح حاجاً مسجلاً حالياً",
                                style = MaterialTheme.typography.titleMedium,
                                color = QafilahTheme.extraColors.onWarning
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "محتوى الرمز: ${unmatchedQrText.orEmpty().take(80)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        unmatchedQrText = null
                                        onOpenNewPilgrim()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("linking_add_pilgrim_from_qr_button")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة حاج جديد")
                                }
                                OutlinedButton(
                                    onClick = {
                                        unmatchedQrText = null
                                        showCameraScanner = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("إعادة المسح")
                                }
                            }
                        }
                    }
                }

                // Batch generator notice if any pilgrim lacks a 6-digit code
                if (missingCodeCount > 0) {
                    item {
                        QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "توجد ملفات بدون رمز تحقق (${QafilahTime.toArabicDigits(missingCodeCount)})",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        "ولّد رموز تحقق من ٦ أرقام لجميع الحجاج دفعة واحدة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onEnsureAllCodes(workspace.pilgrims) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("linking_generate_all_codes_button")
                                ) {
                                    Text("توليد للكل")
                                }
                            }
                        }
                    }
                }

                // Selected Pilgrim 6-Digit Verification & QR Generator Card
                if (selectedPilgrim != null) {
                    item {
                        val grpName = groupMap[selectedPilgrim.groupId]?.name?.ifBlank { "بدون مجموعة" } ?: "بدون مجموعة"
                        val isLinked = selectedPilgrim.linkedUserId.isNotBlank()

                        QafilahCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedPilgrim.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "$grpName • غرفة ${selectedPilgrim.roomNo.ifBlank { "—" }} • ${selectedPilgrim.refCode.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = if (isLinked) "مربوط بجهاز" else "بانتظار الربط",
                                    containerColor = if (isLinked) QafilahTheme.extraColors.successContainer else QafilahTheme.extraColors.beigePanel,
                                    contentColor = if (isLinked) QafilahTheme.extraColors.onSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            if (selectedPilgrim.accessCode.length == 6) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = QafilahTheme.extraColors.beigePanel,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Box(modifier = Modifier.padding(14.dp)) {
                                            QrCodeCanvas(
                                                payload = "QAFILAH_JOIN:${selectedPilgrim.accessCode}",
                                                modifier = Modifier
                                                    .size(168.dp)
                                                    .testTag("linking_active_qr_code"),
                                                description = "رمز QR لربط ${selectedPilgrim.fullName}"
                                            )
                                        }
                                    }

                                    Text(
                                        text = "رمز التحقق المكون من ٦ أرقام",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    VerificationCodeBoxesRow(code = selectedPilgrim.accessCode)
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = QafilahTheme.extraColors.beigePanel
                                ) {
                                    Text(
                                        text = "لم يتم توليد رمز تحقق لهذا الحاج بعد. اضغط «توليد رمز ٦ أرقام جديد» أدناه.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            // Primary action: Generate / Rotate 6-digit code
                            Button(
                                onClick = { onRotateCode(selectedPilgrim) {} },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("linking_generate_code_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("جاري التوليد...")
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (selectedPilgrim.accessCode.length == 6) {
                                            "توليد رمز ٦ أرقام جديد"
                                        } else {
                                            "توليد رمز تحقق من ٦ أرقام"
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "رمز تحقق قافلة", selectedPilgrim.accessCode)
                                        onToast("تم نسخ رمز التحقق: ${QafilahCopy.spacedCode(selectedPilgrim.accessCode)}")
                                    },
                                    enabled = selectedPilgrim.accessCode.length == 6,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("linking_copy_code_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("نسخ الرمز")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val msg = """
                                            السلام عليكم ${QafilahCopy.greetingName(selectedPilgrim.fullName, selectedPilgrim.gender)}
                                            تم تجهيز بطاقتك في تطبيق قافلة لحملة «${workspace.campaign.title}».
                                            رمز التحقق الخاص بك (٦ أرقام): ${selectedPilgrim.accessCode}
                                            افتح التطبيق واختر «ربط هاتف الحاج» ثم امسح رمز QR أو أدخل الأرقام الستة.
                                        """.trimIndent()
                                        shareText(context, msg, "دعوة ربط حاج بتطبيق قافلة")
                                    },
                                    enabled = selectedPilgrim.accessCode.length == 6,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("linking_share_invite_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مشاركة")
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onOpenPhonePreview(selectedPilgrim.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("معاينة شاشة الحاج")
                                }
                                if (isLinked) {
                                    TextButton(
                                        onClick = { onUnlinkDevice(selectedPilgrim) },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("linking_unlink_device_button")
                                    ) {
                                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("فصل الجهاز")
                                    }
                                } else {
                                    TextButton(
                                        onClick = { onOpenPilgrimDetail(selectedPilgrim.id) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("فتح الملف الكامل")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                            Text("لا يوجد حجاج في القافلة بعد", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "أضف حاجاً أولاً ليتم توليد رمز تحقق من ٦ أرقام ورمز QR خاص به تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onOpenNewPilgrim,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إضافة حاج جديد")
                            }
                        }
                    }
                }

                // Pilgrims Quick Directory for Selecting & Viewing 6-Digit Codes
                if (workspace.pilgrims.isNotEmpty()) {
                    item {
                        SectionHeaderRow(title = "قائمة رموز التحقق (${QafilahTime.toArabicDigits(filteredPilgrims.size)})")
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("ابحث بالاسم أو الغرفة أو رمز ٦ أرقام") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("linking_search_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LinkingFilterTab.entries.forEachIndexed { idx, tab ->
                                    FilterChip(
                                        selected = filterIndex == idx,
                                        onClick = { filterIndex = idx },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = filteredPilgrims,
                        key = { it.id }
                    ) { pilgrim ->
                        val isSelected = pilgrim.id == selectedPilgrimId
                        val isLinked = pilgrim.linkedUserId.isNotBlank()
                        QafilahCard(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                            borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            onClick = {
                                selectedPilgrimId = pilgrim.id
                                scope.launch { listState.animateScrollToItem(1) }
                            },
                            modifier = Modifier.testTag("linking_pilgrim_item_${pilgrim.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isLinked) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "مربوط",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = pilgrim.fullName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    Text(
                                        text = "${pilgrim.refCode.ifBlank { "—" }} • غرفة ${pilgrim.roomNo.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (pilgrim.accessCode.length == 6) {
                                        QafilahTheme.extraColors.beigePanel
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (pilgrim.accessCode.length == 6) {
                                                QafilahCopy.spacedCode(pilgrim.accessCode)
                                            } else {
                                                "بدون رمز"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}
