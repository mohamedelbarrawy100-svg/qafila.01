package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.AppColorPalette
import com.example.core.AppFontScale
import com.example.core.AppSettingsStore
import com.example.core.AppThemeMode
import com.example.core.DoseNotificationHelper
import com.example.core.EmergencyAlarmHelper
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.QafilahTheme
import com.example.ui.theme.palettePreviewSwatch
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isSupervisor: Boolean,
    workspace: SupervisorWorkspace? = null,
    isBusy: Boolean = false,
    onBack: () -> Unit,
    onSaveCampaignProfile: ((title: String, hotelName: String, supervisorName: String, supervisorPhone: String) -> Unit)? = null,
    onLoadDemo: (() -> Unit)? = null,
    onClearDemo: (() -> Unit)? = null,
    onLeavePilgrimMode: (() -> Unit)? = null,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()
    val firebaseUser = remember { Firebase.auth.currentUser }

    var hasNotifPerm by remember {
        mutableStateOf(DoseNotificationHelper.hasNotificationPermission(context))
    }
    var hasLocationPerm by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }
    var cacheBytes by remember {
        mutableLongStateOf(AppSettingsStore.calculateCacheSizeBytes(context))
    }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearDemoDialog by remember { mutableStateOf(false) }
    var showLeavePilgrimDialog by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        onToast(
            if (granted) "تم تفعيل إذن الإشعارات بنجاح"
            else "تم رفض الإشعارات — يمكنك تفعيلها من إعدادات النظام"
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasLocationPerm = results.values.any { it } || hasAnyLocationPermission(context)
        onToast(
            if (hasLocationPerm) "تم تفعيل إذن الموقع لخريطة المشاعر"
            else "لم يُسمح بإذن الموقع — يمكنك استخدام التحديد اليدوي"
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "الإعدادات والتخصيص",
            subtitle = "الحساب، الألوان، الوضع الداكن، الخط، والتنبيهات",
            onBack = onBack
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Account & Mission Settings (ضبط الحساب)
                item {
                    SectionHeaderRow(title = "ضبط الحساب والبعثة")
                }
                item {
                    val userName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: workspace?.campaign?.supervisorName?.takeIf { it.isNotBlank() }
                        ?: if (isSupervisor) "مشرف القافلة" else "حاج مرتبط"
                    val userEmail = firebaseUser?.email?.takeIf { it.isNotBlank() } ?: "حساب جوجل مرتبط"
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "صورة الحساب",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = userName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusBadge(
                                        label = if (isSupervisor) "مشرف القافلة" else "وضع الحاج",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSupervisor && workspace != null) {
                                    val campaignInfo = buildString {
                                        append(workspace.campaign.title.ifBlank { "قافلتي" })
                                        if (workspace.campaign.supervisorPhone.isNotBlank()) {
                                            append(" • ")
                                            append(workspace.campaign.supervisorPhone)
                                        }
                                    }
                                    Text(
                                        text = campaignInfo,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = QafilahTheme.extraColors.sacredGold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Spacer(Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isSupervisor && workspace != null && onSaveCampaignProfile != null) {
                                OutlinedButton(
                                    onClick = { showEditProfileDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_edit_profile_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("تعديل بيانات المشرف واسم الحملة")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onSwitchAccount,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_switch_account_button")
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تبديل الحساب", maxLines = 1)
                                }
                                Button(
                                    onClick = { showSignOutDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تسجيل الخروج", maxLines = 1)
                                }
                            }

                            if (!isSupervisor && onLeavePilgrimMode != null) {
                                OutlinedButton(
                                    onClick = { showLeavePilgrimDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_leave_pilgrim_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("فك ارتباط هذا الجهاز بوضع الحاج")
                                }
                            }
                        }
                    }
                }

                // 2. Dark Mode (الوضع الداكن)
                item {
                    SectionHeaderRow(title = "الوضع الداكن والمظهر")
                }
                item {
                    QafilahCard {
                        SettingsSwitchRow(
                            icon = Icons.Default.DarkMode,
                            title = "تفعيل الوضع الداكن مباشرة",
                            subtitle = "تشغيل سريع للعرض الليلي المريح للعين في المشاعر",
                            checked = settings.themeMode == AppThemeMode.DARK,
                            testTagName = "settings_dark_mode_switch",
                            onCheckedChange = { enabled ->
                                AppSettingsStore.setThemeMode(
                                    if (enabled) AppThemeMode.DARK else AppThemeMode.LIGHT
                                )
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_theme_mode_segmented")
                        ) {
                            AppThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { AppSettingsStore.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = AppThemeMode.entries.size
                                    ),
                                    modifier = Modifier.testTag("theme_mode_${mode.wireValue}")
                                ) {
                                    Text(mode.arabicLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // 3. App Color Palettes (ألوان البرنامج)
                item {
                    SectionHeaderRow(title = "ألوان البرنامج (٦ ثيمات إسلامية)")
                }
                item {
                    QafilahCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "اختر لوحة الألوان المفضلة لتطبيقها فوراً على كل الشاشات:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppColorPalette.entries.forEach { palette ->
                                PaletteChoiceCard(
                                    palette = palette,
                                    selected = settings.colorPalette == palette,
                                    onClick = { AppSettingsStore.setColorPalette(palette) }
                                )
                            }
                        }
                    }
                }

                // 4. Font Sizes (أحجام الخط أكبر وأصغر)
                item {
                    SectionHeaderRow(title = "أحجام الخط والقراءة")
                }
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("حجم الخط العام", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusBadge(
                                label = "${settings.fontScale.arabicLabel} (${QafilahTime.toArabicDigits((settings.fontScale.multiplier * 100).toInt())}%)",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = QafilahTheme.extraColors.beigePanel,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "لَبَّيْكَ اللَّهُمَّ لَبَّيْكَ — معاينة الخط",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "هذا مثال لحجم النصوص في بطاقات الحجاج والأدوية والتنبيهات داخل التطبيق.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { AppSettingsStore.stepFontSmaller() },
                                enabled = settings.fontScale != AppFontScale.SMALL,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_font_smaller_button")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "تصغير الخط", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تصغير الخط")
                            }
                            Button(
                                onClick = { AppSettingsStore.stepFontBigger() },
                                enabled = settings.fontScale != AppFontScale.EXTRA_LARGE,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_font_bigger_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "تكبير الخط", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تكبير الخط")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppFontScale.entries.forEach { scale ->
                                FilterChip(
                                    selected = settings.fontScale == scale,
                                    onClick = { AppSettingsStore.setFontScale(scale) },
                                    label = { Text(scale.arabicLabel) },
                                    modifier = Modifier.testTag("font_scale_${scale.wireValue}")
                                )
                            }
                        }
                    }
                }

                // 5. Display, Digits & Quick Controls
                item {
                    SectionHeaderRow(title = "العرض والأرقام والأوامر السريعة")
                }
                item {
                    QafilahCard {
                        SettingsSwitchRow(
                            icon = Icons.Default.FormatSize,
                            title = "استخدام الأرقام العربية (١٢٣)",
                            subtitle = if (settings.useArabicDigits) "مثال: الساعة ٨:٣٠ ص • ٢٥ حاجاً" else "مثال: الساعة 8:30 ص • 25 حاجاً",
                            checked = settings.useArabicDigits,
                            testTagName = "settings_arabic_digits_switch",
                            onCheckedChange = { AppSettingsStore.setUseArabicDigits(it) }
                        )
                        if (isSupervisor) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                            SettingsSwitchRow(
                                icon = Icons.Default.Mic,
                                title = "إظهار زر الأوامر الصوتية العائم",
                                subtitle = "زر الميكروفون السريع أسفل الشاشة لتنفيذ الأوامر بالصوت",
                                checked = settings.showFloatingVoiceFab,
                                testTagName = "settings_voice_fab_switch",
                                onCheckedChange = { AppSettingsStore.setShowFloatingVoiceFab(it) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                            SettingsSwitchRow(
                                icon = Icons.Default.Edit,
                                title = "تنفيذ تعديلات الحجاج الصوتية فوراً",
                                subtitle = "تطبيق تعديل الغرف والهاتف والحالة بالأمر الصوتي مباشرة دون شاشة تأكيد",
                                checked = settings.voiceAutoExecuteEdits,
                                testTagName = "settings_voice_auto_edits_switch",
                                onCheckedChange = { AppSettingsStore.setVoiceAutoExecuteEdits(it) }
                            )
                        }
                    }
                }

                // 6. Notifications & Emergency Audio/Vibration
                item {
                    SectionHeaderRow(title = "الإشعارات ونغمة الطوارئ")
                }
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("حالة إشعارات النظام", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (hasNotifPerm) "الإشعارات مسموحة وتعمل في الخلفية" else "إذن الإشعارات غير مفعّل بعد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                label = if (hasNotifPerm) "مفعّلة" else "معطّلة",
                                containerColor = if (hasNotifPerm) QafilahTheme.extraColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (hasNotifPerm) QafilahTheme.extraColors.onSuccess else MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_request_notif_button")
                                ) {
                                    Text("السماح بالإشعارات", maxLines = 1)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        if (hasNotifPerm) {
                                            DoseNotificationHelper.showReminderNotification(
                                                context = context,
                                                notificationId = 7701,
                                                title = "اختبار تنبيهات قافلة",
                                                body = "تعمل إشعارات الأدوية والطوارئ بشكل سليم بإذن الله."
                                            )
                                            onToast("تم إرسال إشعار تجريبي")
                                        }
                                        if (settings.emergencySoundEnabled || settings.emergencyVibrationEnabled) {
                                            EmergencyAlarmHelper.triggerEmergencyFeedback(context)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_test_alert_button")
                                ) {
                                    Text("اختبار التنبيه", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { openAppNotificationSettings(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_system_notif_button")
                            ) {
                                Text("إعدادات النظام", maxLines = 1)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        )

                        SettingsSwitchRow(
                            icon = Icons.Default.VolumeUp,
                            title = "نغمة طوارئ المشرف الصوتية",
                            subtitle = "إصدار رنين تنبيهي فوري عند وصول نداء طوارئ صحي",
                            checked = settings.emergencySoundEnabled,
                            testTagName = "settings_emergency_sound_switch",
                            onCheckedChange = { AppSettingsStore.setEmergencySoundEnabled(it) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.Vibration,
                            title = "اهتزاز تنبيهات الطوارئ",
                            subtitle = "تشغيل الاهتزاز عند استغاثة الحاج أو تدهور حالته",
                            checked = settings.emergencyVibrationEnabled,
                            testTagName = "settings_emergency_vibration_switch",
                            onCheckedChange = { AppSettingsStore.setEmergencyVibrationEnabled(it) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Default.MedicalServices,
                            title = "تذكيرات مواعيد الأدوية",
                            subtitle = "إشعارات الجرعات المستحقة والفائتة",
                            checked = settings.doseRemindersEnabled,
                            testTagName = "settings_dose_reminders_switch",
                            onCheckedChange = { AppSettingsStore.setDoseRemindersEnabled(it) }
                        )
                        if (isSupervisor) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                            SettingsSwitchRow(
                                icon = Icons.Default.NotificationsActive,
                                title = "إشعارات تأخر وتغيّر حالة الحجاج",
                                subtitle = "تنبيه المشرف عند تأخر حاج عن المجموعة أو تغير حالته",
                                checked = settings.supervisorAlertsEnabled,
                                testTagName = "settings_supervisor_alerts_switch",
                                onCheckedChange = { AppSettingsStore.setSupervisorAlertsEnabled(it) }
                            )
                        }
                    }
                }

                // 7. Permissions, Cache & Data Management
                item {
                    SectionHeaderRow(title = "الأذونات، البيانات، والذاكرة المؤقتة")
                }
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("إذن الموقع الجغرافي (GPS)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (hasLocationPerm) "مسموح لتحديد الموقع على خريطة المشاعر" else "غير مفعّل حالياً",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!hasLocationPerm) {
                                TextButton(
                                    onClick = {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("settings_grant_location_button")
                                ) {
                                    Text("تفعيل")
                                }
                            } else {
                                StatusBadge(
                                    label = "مفعّل",
                                    containerColor = QafilahTheme.extraColors.successContainer,
                                    contentColor = QafilahTheme.extraColors.onSuccess
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { openAppDetailsSettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_app_permissions_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("فتح أذونات التطبيق (الكاميرا، الصوت، الموقع)")
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ملفات التقارير والذاكرة المؤقتة", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "الحجم الحالي: ${formatBytesArabic(cacheBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val freed = AppSettingsStore.clearLocalCache(context)
                                    cacheBytes = AppSettingsStore.calculateCacheSizeBytes(context)
                                    onToast("تم تنظيف ${formatBytesArabic(freed)} من الذاكرة المؤقتة")
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_clear_cache_button")
                            ) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("مسح المؤقت")
                            }
                        }

                        if (isSupervisor && workspace != null) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                            if (workspace.hasDemoData && onClearDemo != null) {
                                OutlinedButton(
                                    onClick = { showClearDemoDialog = true },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_clear_demo_button")
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("مسح البيانات التوضيحية التجريبية")
                                }
                            } else if (!workspace.hasDemoData && onLoadDemo != null) {
                                OutlinedButton(
                                    onClick = {
                                        onLoadDemo()
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_load_demo_button")
                                ) {
                                    Text("تحميل ١٠ حجاج تجريبيين للمعاينة")
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reset_defaults_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استعادة إعدادات التطبيق الافتراضية")
                        }
                    }
                }

                // 8. About & Cloud Sync
                item {
                    SectionHeaderRow(title = "عن التطبيق والمزامنة")
                }
                item {
                    QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("تطبيق قافلة — إدارة الحج والعمرة", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "الإصدار ${QafilahTime.toArabicDigitsStr(BuildConfig.VERSION_NAME)} • البناء ${QafilahTime.toArabicDigits(BuildConfig.VERSION_CODE)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(
                                label = "متصل سحابياً",
                                containerColor = QafilahTheme.extraColors.successContainer,
                                contentColor = QafilahTheme.extraColors.onSuccess
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "تُحفظ تفضيلات المظهر محلياً وتُزامن بيانات القافلة والأدوية والتنبيهات سحابياً بأمان لحسابك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }

    if (showEditProfileDialog && workspace != null && onSaveCampaignProfile != null) {
        EditSupervisorProfileDialog(
            initialTitle = workspace.campaign.title,
            initialHotel = workspace.campaign.hotelName,
            initialSupervisorName = workspace.campaign.supervisorName,
            initialSupervisorPhone = workspace.campaign.supervisorPhone,
            onDismiss = { showEditProfileDialog = false },
            onSave = { title, hotel, name, phone ->
                onSaveCampaignProfile(title, hotel, name, phone)
                showEditProfileDialog = false
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("تأكيد تسجيل الخروج") },
            text = { Text("هل تريد تسجيل الخروج من حسابك الحالي؟ ستبقى جميع بيانات قافلتك محفوظة في السحابة.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("تسجيل الخروج") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("استعادة الإعدادات الافتراضية") },
            text = { Text("سيتم إرجاع الألوان إلى زمرد الحرمين والخط للوضع المتوسط وتفعيل التنبيهات الافتراضية.") },
            confirmButton = {
                Button(
                    onClick = {
                        AppSettingsStore.resetAllToDefaults()
                        showResetDialog = false
                        onToast("تمت استعادة الإعدادات الافتراضية")
                    }
                ) { Text("استعادة") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showClearDemoDialog && onClearDemo != null) {
        AlertDialog(
            onDismissRequest = { showClearDemoDialog = false },
            title = { Text("مسح البيانات التوضيحية") },
            text = { Text("هل تريد حذف جميع الحجاج التجريبيين والأدوية التوضيحية؟ لن تتأثر سجلات الحجاج الحقيقيين.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDemoDialog = false
                        onClearDemo()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("مسح") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDemoDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showLeavePilgrimDialog && onLeavePilgrimMode != null) {
        AlertDialog(
            onDismissRequest = { showLeavePilgrimDialog = false },
            title = { Text("فك ارتباط الجهاز") },
            text = { Text("هل تريد الخروج من وضع الحاج والعودة لحساب المشرف أو ربط رمز جديد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeavePilgrimDialog = false
                        onLeavePilgrimMode()
                    }
                ) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showLeavePilgrimDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun PaletteChoiceCard(
    palette: AppColorPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatch = remember(palette) { palettePreviewSwatch(palette) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .width(156.dp)
            .testTag("palette_${palette.wireValue}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaletteColorDot(color = swatch.primary)
                PaletteColorDot(color = swatch.background)
                PaletteColorDot(color = swatch.accent)
            }
            Text(
                text = palette.arabicLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = palette.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaletteColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTagName)
        )
    }
}

@Composable
private fun EditSupervisorProfileDialog(
    initialTitle: String,
    initialHotel: String,
    initialSupervisorName: String,
    initialSupervisorPhone: String,
    onDismiss: () -> Unit,
    onSave: (title: String, hotelName: String, supervisorName: String, supervisorPhone: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var hotel by remember { mutableStateOf(initialHotel) }
    var name by remember { mutableStateOf(initialSupervisorName) }
    var phone by remember { mutableStateOf(initialSupervisorPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل بيانات المشرف والحملة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم القافلة / الحملة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_campaign_title_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المشرف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_supervisor_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم هاتف المشرف للطوارئ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_supervisor_phone_input")
                )
                OutlinedTextField(
                    value = hotel,
                    onValueChange = { hotel = it },
                    label = { Text("اسم الفندق في مكة / المدينة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_hotel_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title.trim().ifBlank { "قافلتي" }, hotel.trim(), name.trim(), phone.trim())
                },
                modifier = Modifier.testTag("save_profile_dialog_button")
            ) {
                Text("حفظ التعديلات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        openAppDetailsSettings(context)
    }
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    runCatching { context.startActivity(intent) }
}

private fun formatBytesArabic(bytes: Long): String {
    return when {
        bytes < 1024L -> "${QafilahTime.toArabicDigits(bytes.toInt())} بايت"
        bytes < 1024L * 1024L -> "${QafilahTime.toArabicDigits((bytes / 1024L).toInt())} ك.ب"
        else -> {
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            val rounded = "%.1f".format(java.util.Locale.US, mb)
            "${QafilahTime.toArabicDigitsStr(rounded)} م.ب"
        }
    }
}
