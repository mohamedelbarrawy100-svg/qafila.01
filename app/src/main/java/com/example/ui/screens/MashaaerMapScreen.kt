package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.LocationHelper
import com.example.core.appendSpokenText
import com.example.model.Group
import com.example.model.MashaaerZone
import com.example.model.Pilgrim
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.dialPhone
import com.example.ui.theme.QafilahTheme
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class MapStatusFilter(val label: String) {
    ALL("الكل"),
    NEEDS_CARE("رعاية / طوارئ"),
    DELAYED("متأخرون"),
    CHRONIC("مرض مزمن"),
    ON_TIME("منتظمون")
}

private enum class PinVisualTier(val priority: Int, val label: String) {
    EMERGENCY_CARE(0, "رعاية / طوارئ"),
    DELAYED(1, "متأخر عن المجموعة"),
    CHRONIC(2, "مرض مزمن"),
    HEALTHY(3, "سليم ومنتظم")
}

private data class PlottedPilgrim(
    val pilgrim: Pilgrim,
    val group: Group?,
    val zone: MashaaerZone,
    val lat: Double,
    val lng: Double,
    val tier: PinVisualTier,
    val hasOpenEmergency: Boolean,
    val clusterIndex: Int,
    val clusterTotal: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MashaaerMapScreen(
    workspace: SupervisorWorkspace,
    initialSelectedPilgrimId: String = "",
    isBusy: Boolean = false,
    onBack: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onUpdatePilgrimLocation: (
        pilgrim: Pilgrim,
        zone: MashaaerZone,
        lat: Double,
        lng: Double,
        note: String,
        source: String
    ) -> Unit,
    onUpdateGroupLocation: (
        groupId: String,
        groupName: String,
        zone: MashaaerZone,
        lat: Double,
        lng: Double,
        note: String,
        syncMembers: Boolean
    ) -> Unit,
    onOpenReport: (ReportType) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val groupsById = remember(workspace.groups) { workspace.groups.associateBy { it.id } }
    val emergencyPilgrimIds = remember(workspace.alerts) {
        workspace.alerts.filter { it.isEmergencyHealthAlert }.map { it.pilgrimId }.toSet()
    }

    var statusFilter by remember { mutableStateOf(MapStatusFilter.ALL) }
    var selectedGroupId by remember { mutableStateOf("") }
    var selectedPilgrimId by remember(initialSelectedPilgrimId) {
        mutableStateOf(initialSelectedPilgrimId)
    }

    var showUpdatePilgrimDialog by remember { mutableStateOf<Pilgrim?>(null) }
    var showUpdateGroupDialog by remember { mutableStateOf(false) }

    val allPlotted = remember(workspace.pilgrims, groupsById, emergencyPilgrimIds) {
        val raw = workspace.pilgrims.map { p ->
            val grp = groupsById[p.groupId]
            val zone = p.effectiveZone(grp)
            val (lat, lng) = p.effectiveCoordinates(grp)
            val hasEmergency = p.id in emergencyPilgrimIds
            val tier = when {
                hasEmergency || p.healthStatus == "needs_care" -> PinVisualTier.EMERGENCY_CARE
                p.delayStatus == "delayed" -> PinVisualTier.DELAYED
                p.healthStatus == "chronic" -> PinVisualTier.CHRONIC
                else -> PinVisualTier.HEALTHY
            }
            Triple(p, Triple(grp, zone, lat to lng), tier to hasEmergency)
        }.sortedWith(compareBy({ it.third.first.priority }, { it.first.fullName }))

        val clusters = raw.groupBy {
            val zone = it.second.second
            if (zone == MashaaerZone.MADINAH) "madinah"
            else "${(it.second.third.first * 1000).roundToInt()}_${(it.second.third.second * 1000).roundToInt()}"
        }
        val clusterIndexLookup = mutableMapOf<String, Pair<Int, Int>>()
        clusters.values.forEach { itemsInCluster ->
            val total = itemsInCluster.size
            itemsInCluster.forEachIndexed { idx, entry ->
                clusterIndexLookup[entry.first.id] = idx to total
            }
        }

        raw.map { (p, locTriple, tierPair) ->
            val (grp, zone, coords) = locTriple
            val (idx, total) = clusterIndexLookup[p.id] ?: (0 to 1)
            PlottedPilgrim(
                pilgrim = p,
                group = grp,
                zone = zone,
                lat = coords.first,
                lng = coords.second,
                tier = tierPair.first,
                hasOpenEmergency = tierPair.second,
                clusterIndex = idx,
                clusterTotal = total
            )
        }
    }

    val filteredPlotted = remember(allPlotted, statusFilter, selectedGroupId) {
        allPlotted.filter { item ->
            val groupMatch = selectedGroupId.isBlank() || item.pilgrim.groupId == selectedGroupId
            val statusMatch = when (statusFilter) {
                MapStatusFilter.ALL -> true
                MapStatusFilter.NEEDS_CARE -> item.tier == PinVisualTier.EMERGENCY_CARE
                MapStatusFilter.DELAYED -> item.pilgrim.delayStatus == "delayed"
                MapStatusFilter.CHRONIC -> item.pilgrim.healthStatus == "chronic"
                MapStatusFilter.ON_TIME -> item.pilgrim.delayStatus != "delayed" && item.tier == PinVisualTier.HEALTHY
            }
            groupMatch && statusMatch
        }
    }

    LaunchedEffect(filteredPlotted, initialSelectedPilgrimId) {
        if (selectedPilgrimId.isNotBlank() && filteredPlotted.none { it.pilgrim.id == selectedPilgrimId }) {
            selectedPilgrimId = filteredPlotted.firstOrNull()?.pilgrim?.id.orEmpty()
        } else if (selectedPilgrimId.isBlank() && filteredPlotted.isNotEmpty()) {
            selectedPilgrimId = filteredPlotted.first().pilgrim.id
        }
    }

    val selectedPlotted = filteredPlotted.firstOrNull { it.pilgrim.id == selectedPilgrimId }
        ?: allPlotted.firstOrNull { it.pilgrim.id == selectedPilgrimId }

    val careCount = allPlotted.count { it.tier == PinVisualTier.EMERGENCY_CARE }
    val delayedCount = allPlotted.count { it.pilgrim.delayStatus == "delayed" }
    val chronicCount = allPlotted.count { it.pilgrim.healthStatus == "chronic" }
    val healthyOnTimeCount = allPlotted.count { it.pilgrim.delayStatus != "delayed" && it.tier == PinVisualTier.HEALTHY }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "خريطة المشاعر المقدسة",
            subtitle = "${QafilahTime.toArabicDigits(filteredPlotted.size)} من ${QafilahTime.toArabicDigits(allPlotted.size)} حاج على الخريطة",
            onBack = onBack,
            actions = {
                if (workspace.groups.isNotEmpty()) {
                    IconButton(
                        onClick = { showUpdateGroupDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_update_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "تحديث موقع مجموعة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.PILGRIMS_LIST) },
                    testTagName = "map_report_button"
                )
            }
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 720.dp

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MapFilterSection(
                            statusFilter = statusFilter,
                            onStatusFilterChange = { statusFilter = it },
                            groups = workspace.groups,
                            selectedGroupId = selectedGroupId,
                            onGroupChange = { selectedGroupId = it },
                            totalCount = allPlotted.size,
                            careCount = careCount,
                            delayedCount = delayedCount,
                            chronicCount = chronicCount,
                            healthyCount = healthyOnTimeCount
                        )
                        MashaaerInteractiveCanvas(
                            plottedPilgrims = filteredPlotted,
                            groups = workspace.groups,
                            selectedPilgrimId = selectedPilgrimId,
                            onSelectPilgrim = { selectedPilgrimId = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (selectedPlotted != null) {
                            item {
                                SelectedPilgrimMapCard(
                                    item = selectedPlotted,
                                    onUpdateLocation = { showUpdatePilgrimDialog = selectedPlotted.pilgrim },
                                    onOpenDetail = { onOpenPilgrimDetail(selectedPlotted.pilgrim.id) },
                                    onCall = { dialPhone(context, selectedPlotted.pilgrim.phone) },
                                    onOpenMaps = {
                                        LocationHelper.openExternalMaps(
                                            context = context,
                                            lat = selectedPlotted.lat,
                                            lng = selectedPlotted.lng,
                                            label = "${selectedPlotted.pilgrim.fullName} — ${selectedPlotted.zone.shortLabel}"
                                        )
                                    }
                                )
                            }
                        }

                        if (workspace.groups.isNotEmpty()) {
                            item {
                                GroupZonesBar(
                                    groups = workspace.groups,
                                    pilgrims = workspace.pilgrims,
                                    onOpenUpdateGroup = { showUpdateGroupDialog = true },
                                    onFilterGroup = { gid ->
                                        selectedGroupId = if (selectedGroupId == gid) "" else gid
                                    },
                                    selectedGroupId = selectedGroupId
                                )
                            }
                        }

                        item {
                            SectionHeaderRow("الحجاج حسب الموقع والحالة (${QafilahTime.toArabicDigits(filteredPlotted.size)})")
                        }

                        items(filteredPlotted, key = { it.pilgrim.id }) { item ->
                            MapPilgrimListCard(
                                item = item,
                                isSelected = item.pilgrim.id == selectedPilgrimId,
                                onSelect = { selectedPilgrimId = item.pilgrim.id },
                                onOpenDetail = { onOpenPilgrimDetail(item.pilgrim.id) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        MapFilterSection(
                            statusFilter = statusFilter,
                            onStatusFilterChange = { statusFilter = it },
                            groups = workspace.groups,
                            selectedGroupId = selectedGroupId,
                            onGroupChange = { selectedGroupId = it },
                            totalCount = allPlotted.size,
                            careCount = careCount,
                            delayedCount = delayedCount,
                            chronicCount = chronicCount,
                            healthyCount = healthyOnTimeCount
                        )
                    }

                    item {
                        MashaaerInteractiveCanvas(
                            plottedPilgrims = filteredPlotted,
                            groups = workspace.groups,
                            selectedPilgrimId = selectedPilgrimId,
                            onSelectPilgrim = { selectedPilgrimId = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        )
                    }

                    if (selectedPlotted != null) {
                        item {
                            SelectedPilgrimMapCard(
                                item = selectedPlotted,
                                onUpdateLocation = { showUpdatePilgrimDialog = selectedPlotted.pilgrim },
                                onOpenDetail = { onOpenPilgrimDetail(selectedPlotted.pilgrim.id) },
                                onCall = { dialPhone(context, selectedPlotted.pilgrim.phone) },
                                onOpenMaps = {
                                    LocationHelper.openExternalMaps(
                                        context = context,
                                        lat = selectedPlotted.lat,
                                        lng = selectedPlotted.lng,
                                        label = "${selectedPlotted.pilgrim.fullName} — ${selectedPlotted.zone.shortLabel}"
                                    )
                                }
                            )
                        }
                    }

                    if (workspace.groups.isNotEmpty()) {
                        item {
                            GroupZonesBar(
                                groups = workspace.groups,
                                pilgrims = workspace.pilgrims,
                                onOpenUpdateGroup = { showUpdateGroupDialog = true },
                                onFilterGroup = { gid ->
                                    selectedGroupId = if (selectedGroupId == gid) "" else gid
                                },
                                selectedGroupId = selectedGroupId
                            )
                        }
                    }

                    item {
                        SectionHeaderRow("توزيع الحجاج (${QafilahTime.toArabicDigits(filteredPlotted.size)})")
                    }

                    if (filteredPlotted.isEmpty()) {
                        item {
                            QafilahCard {
                                Text(
                                    "لا يوجد حجاج مطابقون للتصفية الحالية.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filteredPlotted, key = { it.pilgrim.id }) { item ->
                            MapPilgrimListCard(
                                item = item,
                                isSelected = item.pilgrim.id == selectedPilgrimId,
                                onSelect = { selectedPilgrimId = item.pilgrim.id },
                                onOpenDetail = { onOpenPilgrimDetail(item.pilgrim.id) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    showUpdatePilgrimDialog?.let { target ->
        val grp = groupsById[target.groupId]
        UpdatePilgrimLocationDialog(
            pilgrim = target,
            initialZone = target.effectiveZone(grp),
            initialNote = target.locationNote,
            isBusy = isBusy,
            onDismiss = { showUpdatePilgrimDialog = null },
            onSave = { zone, lat, lng, note, source ->
                showUpdatePilgrimDialog = null
                onUpdatePilgrimLocation(target, zone, lat, lng, note, source)
            },
            onToast = onToast
        )
    }

    if (showUpdateGroupDialog && workspace.groups.isNotEmpty()) {
        UpdateGroupLocationDialog(
            groups = workspace.groups,
            initialGroupId = selectedGroupId.ifBlank { workspace.groups.first().id },
            isBusy = isBusy,
            onDismiss = { showUpdateGroupDialog = false },
            onSave = { grp, zone, lat, lng, note, syncMembers ->
                showUpdateGroupDialog = false
                onUpdateGroupLocation(grp.id, grp.name, zone, lat, lng, note, syncMembers)
            },
            onToast = onToast
        )
    }
}

@Composable
private fun MapFilterSection(
    statusFilter: MapStatusFilter,
    onStatusFilterChange: (MapStatusFilter) -> Unit,
    groups: List<Group>,
    selectedGroupId: String,
    onGroupChange: (String) -> Unit,
    totalCount: Int,
    careCount: Int,
    delayedCount: Int,
    chronicCount: Int,
    healthyCount: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val counts = mapOf(
                MapStatusFilter.ALL to totalCount,
                MapStatusFilter.NEEDS_CARE to careCount,
                MapStatusFilter.DELAYED to delayedCount,
                MapStatusFilter.CHRONIC to chronicCount,
                MapStatusFilter.ON_TIME to healthyCount
            )
            MapStatusFilter.entries.forEach { f ->
                val cnt = counts[f] ?: 0
                val selected = statusFilter == f
                FilterChip(
                    selected = selected,
                    onClick = { onStatusFilterChange(f) },
                    label = {
                        Text("${f.label} (${QafilahTime.toArabicDigits(cnt)})", maxLines = 1)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = when (f) {
                            MapStatusFilter.NEEDS_CARE -> MaterialTheme.colorScheme.error
                            MapStatusFilter.DELAYED -> QafilahTheme.extraColors.sacredGold
                            else -> MaterialTheme.colorScheme.primary
                        },
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("map_filter_${f.name.lowercase()}")
                )
            }
        }

        if (groups.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedGroupId.isBlank(),
                    onClick = { onGroupChange("") },
                    label = { Text("كل المجموعات") }
                )
                groups.forEach { grp ->
                    FilterChip(
                        selected = selectedGroupId == grp.id,
                        onClick = { onGroupChange(if (selectedGroupId == grp.id) "" else grp.id) },
                        label = { Text("${grp.name} • ${grp.zoneEnum.shortLabel}") }
                    )
                }
            }
        }
    }
}

private fun projectCoordinatesNormalized(lat: Double, lng: Double, zone: MashaaerZone): Offset {
    // Madinah sits far north of Makkah, rendered inside a dedicated sanctuary inset card
    if (zone == MashaaerZone.MADINAH || lat > 22.5) {
        return Offset(0.81f, 0.21f)
    }
    // Makkah & Mashaaer corridor bounding box:
    // West: Masjid al-Haram / Ajyad (~39.812) -> East: Arafat (~40.002)
    // South: Arafat (~21.340) -> North: Haram/Mina hills (~21.438)
    val minLng = 39.812
    val maxLng = 40.002
    val minLat = 21.340
    val maxLat = 21.438

    val nx = ((lng - minLng) / (maxLng - minLng)).toFloat().coerceIn(0.05f, 0.95f)
    val ny = (1f - ((lat - minLat) / (maxLat - minLat)).toFloat()).coerceIn(0.08f, 0.92f)
    // Map into visual margins [0.11..0.89] x [0.16..0.86]
    return Offset(
        x = 0.11f + nx * 0.78f,
        y = 0.16f + ny * 0.70f
    )
}

@Composable
private fun MashaaerInteractiveCanvas(
    plottedPilgrims: List<PlottedPilgrim>,
    groups: List<Group>,
    selectedPilgrimId: String,
    onSelectPilgrim: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val density = LocalDensity.current
    val pulseTransition = rememberInfiniteTransition(label = "emergency_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    val zoneCounts = remember(plottedPilgrims) {
        plottedPilgrims.groupingBy { it.zone }.eachCount()
    }

    val parchmentBg = QafilahTheme.extraColors.beigePanel
    val parchmentDeep = QafilahTheme.extraColors.beigeCanvasDeep
    val emeraldPrimary = MaterialTheme.colorScheme.primary
    val sacredGold = QafilahTheme.extraColors.sacredGold
    val errorRed = MaterialTheme.colorScheme.error
    val outlineColor = MaterialTheme.colorScheme.outline

    fun transformPoint(base: Offset, width: Float, height: Float): Offset {
        val cx = width / 2f
        val cy = height / 2f
        return Offset(
            x = cx + (base.x - cx) * zoom + pan.x,
            y = cy + (base.y - cy) * zoom + pan.y
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = parchmentBg,
        border = BorderStroke(1.2.dp, outlineColor),
        modifier = modifier.testTag("mashaaer_map_canvas_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            val newZoom = (zoom * zoomChange).coerceIn(1f, 3.2f)
                            zoom = newZoom
                            val maxPanX = size.width * 0.45f * newZoom
                            val maxPanY = size.height * 0.45f * newZoom
                            pan = Offset(
                                x = (pan.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                y = (pan.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Warm Haramain Valley gradient background
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFFCF7), parchmentBg, parchmentDeep),
                            center = Offset(w * 0.45f, h * 0.45f),
                            radius = w.coerceAtLeast(h) * 0.85f
                        )
                    )

                    // Subtle coordinate grid lines
                    val gridStep = 44.dp.toPx()
                    var gx = gridStep
                    while (gx < w) {
                        drawLine(
                            color = emeraldPrimary.copy(alpha = 0.055f),
                            start = Offset(gx, 0f),
                            end = Offset(gx, h),
                            strokeWidth = 1.dp.toPx()
                        )
                        gx += gridStep
                    }
                    var gy = gridStep
                    while (gy < h) {
                        drawLine(
                            color = emeraldPrimary.copy(alpha = 0.055f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                        gy += gridStep
                    }

                    // Makkah-Mashaaer ritual corridor path: Haram -> Hotel -> Jamarat -> Mina -> Muzdalifah -> Arafat
                    val corridorZones = listOf(
                        MashaaerZone.HARAM,
                        MashaaerZone.HOTEL,
                        MashaaerZone.JAMARAT,
                        MashaaerZone.MINA,
                        MashaaerZone.MUZDALIFAH,
                        MashaaerZone.ARAFAT
                    )
                    val corridorPts = corridorZones.map { z ->
                        val n = projectCoordinatesNormalized(z.centerLat, z.centerLng, z)
                        transformPoint(Offset(n.x * w, n.y * h), w, h)
                    }

                    val roadPath = Path().apply {
                        corridorPts.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = roadPath,
                        color = emeraldPrimary.copy(alpha = 0.16f),
                        style = Stroke(width = 14.dp.toPx() * zoom.coerceAtMost(1.8f), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = roadPath,
                        color = sacredGold.copy(alpha = 0.75f),
                        style = Stroke(
                            width = 2.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                            cap = StrokeCap.Round
                        )
                    )

                    // Madinah Al-Munawwarah inset sanctuary frame at top-right
                    val madinahCenter = transformPoint(
                        Offset(0.81f * w, 0.21f * h),
                        w,
                        h
                    )
                    val insetW = 104.dp.toPx()
                    val insetH = 66.dp.toPx()
                    drawRoundRect(
                        color = Color(0xFFFFFFFF).copy(alpha = 0.90f),
                        topLeft = Offset(madinahCenter.x - insetW / 2f, madinahCenter.y - insetH / 2f),
                        size = Size(insetW, insetH),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                    drawRoundRect(
                        color = emeraldPrimary.copy(alpha = 0.45f),
                        topLeft = Offset(madinahCenter.x - insetW / 2f, madinahCenter.y - insetH / 2f),
                        size = Size(insetW, insetH),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    )

                    // Highlight active Holy Site base circles
                    MashaaerZone.entries.forEach { z ->
                        val n = projectCoordinatesNormalized(z.centerLat, z.centerLng, z)
                        val pt = transformPoint(Offset(n.x * w, n.y * h), w, h)
                        val hasPilgrimsHere = (zoneCounts[z] ?: 0) > 0
                        drawCircle(
                            color = if (hasPilgrimsHere) emeraldPrimary.copy(alpha = 0.14f) else sacredGold.copy(alpha = 0.09f),
                            radius = (if (hasPilgrimsHere) 22.dp else 16.dp).toPx(),
                            center = pt
                        )
                        if (z == MashaaerZone.HARAM) {
                            // Kaaba emblem at Masjid al-Haram
                            val kSize = 11.dp.toPx()
                            drawRect(
                                color = Color(0xFF1A1A1A),
                                topLeft = Offset(pt.x - kSize / 2f, pt.y - kSize / 2f),
                                size = Size(kSize, kSize)
                            )
                            drawLine(
                                color = Color(0xFFD6A84E),
                                start = Offset(pt.x - kSize / 2f, pt.y - kSize * 0.18f),
                                end = Offset(pt.x + kSize / 2f, pt.y - kSize * 0.18f),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    }

                    // Pulse ring for emergency / needs_care pins
                    plottedPilgrims.forEach { item ->
                        if (item.tier == PinVisualTier.EMERGENCY_CARE) {
                            val pt = computePinScreenOffset(
                                item = item,
                                canvasSize = IntSize(w.roundToInt(), h.roundToInt()),
                                zoom = zoom,
                                pan = pan,
                                spreadPx = 20.dp.toPx()
                            )
                            drawCircle(
                                color = errorRed.copy(alpha = (1.7f - pulseScale).coerceIn(0.08f, 0.45f)),
                                radius = 14.dp.toPx() * pulseScale,
                                center = pt
                            )
                        }
                    }
                }

                // Landmark labels & group count chips
                if (canvasSize.width > 0 && canvasSize.height > 0) {
                    MashaaerZone.entries.forEach { zone ->
                        val n = projectCoordinatesNormalized(zone.centerLat, zone.centerLng, zone)
                        val baseX = n.x * canvasSize.width
                        val baseY = n.y * canvasSize.height
                        val pt = transformPoint(Offset(baseX, baseY), canvasSize.width.toFloat(), canvasSize.height.toFloat())
                        val cnt = zoneCounts[zone] ?: 0
                        val yLabelOffsetPx = with(density) {
                            if (zone == MashaaerZone.HOTEL) 14.dp.toPx() else (-24).dp.toPx()
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, if (cnt > 0) emeraldPrimary.copy(alpha = 0.55f) else outlineColor),
                            modifier = Modifier.offset {
                                val xPx = (pt.x - with(density) { 38.dp.toPx() }).roundToInt()
                                val yPx = (pt.y + yLabelOffsetPx).roundToInt()
                                IntOffset(xPx, yPx)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = zone.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = emeraldPrimary
                                )
                                if (cnt > 0) {
                                    Text(
                                        text = QafilahTime.toArabicDigits(cnt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sacredGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Individual clickable Pilgrim Status Pins
                    val spreadPx = with(density) { 21.dp.toPx() }
                    val pinTouchPx = with(density) { 48.dp.toPx() }
                    plottedPilgrims.forEach { item ->
                        val pt = computePinScreenOffset(
                            item = item,
                            canvasSize = canvasSize,
                            zoom = zoom,
                            pan = pan,
                            spreadPx = spreadPx
                        )
                        val isSelected = item.pilgrim.id == selectedPilgrimId
                        val pinColor = when (item.tier) {
                            PinVisualTier.EMERGENCY_CARE -> errorRed
                            PinVisualTier.DELAYED -> Color(0xFFD96B14)
                            PinVisualTier.CHRONIC -> sacredGold
                            PinVisualTier.HEALTHY -> emeraldPrimary
                        }
                        val pinIcon = when (item.tier) {
                            PinVisualTier.EMERGENCY_CARE -> Icons.Default.LocalHospital
                            PinVisualTier.DELAYED -> Icons.Default.Schedule
                            PinVisualTier.CHRONIC -> Icons.Default.HealthAndSafety
                            PinVisualTier.HEALTHY -> Icons.Default.Person
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (pt.x - pinTouchPx / 2f).roundToInt(),
                                        (pt.y - pinTouchPx / 2f).roundToInt()
                                    )
                                }
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectPilgrim(item.pilgrim.id) }
                                .testTag("map_pin_${item.pilgrim.id}")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pinColor,
                                border = BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.5.dp,
                                    color = if (isSelected) Color(0xFFFFE082) else Color.White
                                ),
                                shadowElevation = if (isSelected) 6.dp else 2.dp,
                                modifier = Modifier.size(if (isSelected) 30.dp else 24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = pinIcon,
                                        contentDescription = "${item.pilgrim.fullName} — ${item.tier.label}",
                                        tint = Color.White,
                                        modifier = Modifier.size(if (isSelected) 16.dp else 13.dp)
                                    )
                                }
                            }
                        }

                        if (isSelected) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = emeraldPrimary,
                                border = BorderStroke(1.dp, Color.White),
                                shadowElevation = 4.dp,
                                modifier = Modifier.offset {
                                    IntOffset(
                                        (pt.x - with(density) { 52.dp.toPx() }).roundToInt(),
                                        (pt.y - with(density) { 46.dp.toPx() }).roundToInt()
                                    )
                                }
                            ) {
                                Text(
                                    text = item.pilgrim.fullName.split(" ").take(2).joinToString(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Map Zoom & Reset Overlay Controls
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, outlineColor)
                    ) {
                        Column {
                            IconButton(
                                onClick = { zoom = (zoom + 0.35f).coerceAtMost(3.2f) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("map_zoom_in")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "تكبير الخريطة", tint = emeraldPrimary)
                            }
                            HorizontalDivider(color = outlineColor)
                            IconButton(
                                onClick = { zoom = (zoom - 0.35f).coerceAtLeast(1f) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("map_zoom_out")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "تصغير الخريطة", tint = emeraldPrimary)
                            }
                            HorizontalDivider(color = outlineColor)
                            IconButton(
                                onClick = {
                                    zoom = 1f
                                    pan = Offset.Zero
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("map_reset_view")
                            ) {
                                Icon(Icons.Default.CenterFocusStrong, contentDescription = "إعادة التمركز", tint = emeraldPrimary)
                            }
                        }
                    }
                }

                // Active Groups Counter Badge top-start
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, outlineColor),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Mosque, contentDescription = null, tint = emeraldPrimary, modifier = Modifier.size(15.dp))
                        Text(
                            text = "محور مكة — المشاعر • ${QafilahTime.toArabicDigits(groups.size)} مجموعات",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = emeraldPrimary
                        )
                    }
                }
            }

            // Legend Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, outlineColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("رعاية/طوارئ", errorRed)
                    LegendDot("متأخر", Color(0xFFD96B14))
                    LegendDot("مرض مزمن", sacredGold)
                    LegendDot("سليم ومنتظم", emeraldPrimary)
                }
            }
        }
    }
}

private fun computePinScreenOffset(
    item: PlottedPilgrim,
    canvasSize: IntSize,
    zoom: Float,
    pan: Offset,
    spreadPx: Float
): Offset {
    val w = canvasSize.width.toFloat()
    val h = canvasSize.height.toFloat()
    val norm = projectCoordinatesNormalized(item.lat, item.lng, item.zone)
    val base = Offset(norm.x * w, norm.y * h)
    val cx = w / 2f
    val cy = h / 2f
    val transformed = Offset(
        x = cx + (base.x - cx) * zoom + pan.x,
        y = cy + (base.y - cy) * zoom + pan.y
    )
    if (item.clusterTotal <= 1) return transformed

    // Deterministic golden-angle spiral so co-located pilgrims never hide each other
    val angleRad = item.clusterIndex * 2.39996f
    val radius = spreadPx * (0.75f + (item.clusterIndex / 6) * 0.65f)
    return Offset(
        x = transformed.x + cos(angleRad) * radius,
        y = transformed.y + sin(angleRad) * radius
    )
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SelectedPilgrimMapCard(
    item: PlottedPilgrim,
    onUpdateLocation: () -> Unit,
    onOpenDetail: () -> Unit,
    onCall: () -> Unit,
    onOpenMaps: () -> Unit
) {
    val p = item.pilgrim
    val note = p.effectiveLocationNote(item.group)
    val borderColor = when (item.tier) {
        PinVisualTier.EMERGENCY_CARE -> MaterialTheme.colorScheme.error
        PinVisualTier.DELAYED -> QafilahTheme.extraColors.sacredGold
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    }

    QafilahCard(borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = p.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${p.refCode} • ${item.group?.name ?: "بدون مجموعة"} • غرفة ${p.roomNo.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                label = item.tier.label,
                containerColor = when (item.tier) {
                    PinVisualTier.EMERGENCY_CARE -> MaterialTheme.colorScheme.errorContainer
                    PinVisualTier.DELAYED, PinVisualTier.CHRONIC -> QafilahTheme.extraColors.warningContainer
                    PinVisualTier.HEALTHY -> QafilahTheme.extraColors.successContainer
                },
                contentColor = when (item.tier) {
                    PinVisualTier.EMERGENCY_CARE -> MaterialTheme.colorScheme.error
                    PinVisualTier.DELAYED, PinVisualTier.CHRONIC -> QafilahTheme.extraColors.onWarning
                    PinVisualTier.HEALTHY -> QafilahTheme.extraColors.onSuccess
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = "الموقع الحالي: ${item.zone.arabicLabel}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (note.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = "تفاصيل الموقع: $note",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        val sourceLabel = if (p.hasExplicitGps) "إحداثيات GPS دقيقة" else "تحديد ميداني للمشعر"
        val updatedSuffix = if (p.locationUpdatedAtMillis > 0L) {
            val mins = ((System.currentTimeMillis() - p.locationUpdatedAtMillis).coerceAtLeast(0L) / 60_000L)
            " • منذ ${QafilahTime.toArabicDigits(mins.toInt())} د"
        } else ""
        Text(
            text = "$sourceLabel (${String.format("%.4f, %.4f", item.lat, item.lng)})$updatedSuffix",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (p.conditions.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "الحالة: ${p.conditions}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onUpdateLocation,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("map_update_pilgrim_location_button")
            ) {
                Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("تحديث الموقع")
            }
            OutlinedButton(
                onClick = onOpenDetail,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("map_open_pilgrim_detail_button")
            ) {
                Text("الملف")
            }
            if (p.phone.isNotBlank()) {
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("map_call_pilgrim_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "اتصال بالحاج", modifier = Modifier.size(17.dp))
                }
            }
            OutlinedButton(
                onClick = onOpenMaps,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("map_open_external_maps_button")
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = "فتح في خرائط جوجل", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun GroupZonesBar(
    groups: List<Group>,
    pilgrims: List<Pilgrim>,
    selectedGroupId: String,
    onFilterGroup: (String) -> Unit,
    onOpenUpdateGroup: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeaderRow(
            title = "مواقع المجموعات",
            trailing = {
                TextButton(
                    onClick = onOpenUpdateGroup,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("نقل مجموعة")
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            groups.forEach { grp ->
                val members = pilgrims.filter { it.groupId == grp.id }
                val delayedHere = members.count { it.delayStatus == "delayed" }
                val active = selectedGroupId == grp.id
                Surface(
                    onClick = { onFilterGroup(grp.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("map_group_card_${grp.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(grp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${grp.zoneEnum.shortLabel} • ${QafilahTime.toArabicDigits(members.size)} حاج",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (delayedHere > 0) {
                            Text(
                                text = "متأخر: ${QafilahTime.toArabicDigits(delayedHere)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapPilgrimListCard(
    item: PlottedPilgrim,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val p = item.pilgrim
    val accent = when (item.tier) {
        PinVisualTier.EMERGENCY_CARE -> MaterialTheme.colorScheme.error
        PinVisualTier.DELAYED -> Color(0xFFD96B14)
        PinVisualTier.CHRONIC -> QafilahTheme.extraColors.sacredGold
        PinVisualTier.HEALTHY -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("map_roster_card_${p.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = when (item.tier) {
                        PinVisualTier.EMERGENCY_CARE -> Icons.Default.Warning
                        PinVisualTier.DELAYED -> Icons.Default.Schedule
                        PinVisualTier.CHRONIC -> Icons.Default.HealthAndSafety
                        PinVisualTier.HEALTHY -> Icons.Default.LocationOn
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = p.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.zone.shortLabel} • ${item.group?.name ?: "بدون مجموعة"} • ${item.tier.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onOpenDetail,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("تفاصيل")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdatePilgrimLocationDialog(
    pilgrim: Pilgrim,
    initialZone: MashaaerZone,
    initialNote: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (zone: MashaaerZone, lat: Double, lng: Double, note: String, source: String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedZone by remember { mutableStateOf(initialZone) }
    var lat by remember { mutableStateOf(initialZone.centerLat) }
    var lng by remember { mutableStateOf(initialZone.centerLng) }
    var note by remember { mutableStateOf(initialNote) }
    var source by remember { mutableStateOf("manual") }
    var fetchingGps by remember { mutableStateOf(false) }

    fun captureGpsNow() {
        scope.launch {
            fetchingGps = true
            val sample = LocationHelper.fetchCurrentDeviceLocation(context)
            fetchingGps = false
            if (sample != null) {
                lat = sample.latitude
                lng = sample.longitude
                selectedZone = sample.nearestZone
                source = "gps"
                onToast("تم التقاط إحداثيات GPS (${sample.nearestZone.shortLabel})")
            } else {
                onToast("تعذر الحصول على إشارة GPS حالياً — يمكنك اختيار المشعر يدوياً")
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }
        if (granted) {
            captureGpsNow()
        } else {
            onToast("لم يتم منح إذن الموقع، اختر المشعر يدوياً")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("تحديث موقع ${pilgrim.fullName}", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اختر المشعر أو الموقع:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MashaaerZone.entries.forEach { z ->
                        FilterChip(
                            selected = selectedZone == z,
                            onClick = {
                                selectedZone = z
                                lat = z.centerLat
                                lng = z.centerLng
                                source = "manual"
                            },
                            label = { Text(z.shortLabel) },
                            modifier = Modifier.testTag("zone_chip_${z.wireValue}")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (LocationHelper.hasLocationPermission(context)) {
                            captureGpsNow()
                        } else {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !fetchingGps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("dialog_capture_gps_button")
                ) {
                    if (fetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("جاري تحديد الموقع...")
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("التقاط GPS الجهاز الحالي")
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة مكانية (مثلاً: مخيم ٤٥ بمنى)") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> note = appendSpokenText(note, spoken) },
                            onError = onToast,
                            testTagName = "location_note_voice_button"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedZone, lat, lng, note.trim(), source) },
                enabled = !isBusy && !fetchingGps,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_pilgrim_location_save")
            ) {
                Text("حفظ الموقع")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إلغاء")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateGroupLocationDialog(
    groups: List<Group>,
    initialGroupId: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (group: Group, zone: MashaaerZone, lat: Double, lng: Double, note: String, syncMembers: Boolean) -> Unit,
    onToast: (String) -> Unit
) {
    var selectedGroup by remember {
        mutableStateOf(groups.firstOrNull { it.id == initialGroupId } ?: groups.first())
    }
    var selectedZone by remember(selectedGroup.id) { mutableStateOf(selectedGroup.zoneEnum) }
    var note by remember(selectedGroup.id) { mutableStateOf(selectedGroup.locationNote) }
    var syncMembers by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديث موقع مجموعة كاملة", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("المجموعة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.forEach { grp ->
                        FilterChip(
                            selected = selectedGroup.id == grp.id,
                            onClick = { selectedGroup = grp },
                            label = { Text(grp.name) }
                        )
                    }
                }

                Text("المشعر الحالي:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MashaaerZone.entries.forEach { z ->
                        FilterChip(
                            selected = selectedZone == z,
                            onClick = { selectedZone = z },
                            label = { Text(z.shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("وصف التجمع (مثلاً: باص ٢ — بوابة ٤)") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> note = appendSpokenText(note, spoken) },
                            onError = onToast,
                            testTagName = "group_location_note_voice"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "تحديث موقع الحجاج المنتظمين بهذه المجموعة تلقائياً",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = syncMembers,
                        onCheckedChange = { syncMembers = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedGroup,
                        selectedZone,
                        selectedZone.centerLat,
                        selectedZone.centerLng,
                        note.trim(),
                        syncMembers
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_group_location_save")
            ) {
                Text("حفظ موقع المجموعة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إلغاء")
            }
        }
    )
}
