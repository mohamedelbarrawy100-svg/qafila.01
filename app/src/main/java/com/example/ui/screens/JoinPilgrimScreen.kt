package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.QrCameraScannerCard
import com.example.model.QafilahCopy
import com.example.ui.components.QafilahCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.VerificationCodeOtpInput
import com.example.ui.theme.QafilahTheme

@Composable
fun JoinPilgrimScreen(
    isBusy: Boolean,
    onBack: () -> Unit,
    onClaimCode: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var code by rememberSaveable { mutableStateOf("") }
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Camera QR, 1 = Manual 6-digit OTP
    var scannedBannerCode by rememberSaveable { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "ربط هاتف الحاج",
            subtitle = "كاميرا مسح QR ورمز التحقق من ٦ أرقام",
            onBack = onBack
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedMode == 0,
                        onClick = { selectedMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("join_mode_camera_tab")
                    ) {
                        Text("مسح QR بالكاميرا", maxLines = 1)
                    }
                    SegmentedButton(
                        selected = selectedMode == 1,
                        onClick = { selectedMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                Icons.Default.Dialpad,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("join_mode_code_tab")
                    ) {
                        Text("إدخال ٦ أرقام", maxLines = 1)
                    }
                }

                if (selectedMode == 0) {
                    QrCameraScannerCard(
                        title = "مسح رمز QR للربط الفوري",
                        instructionText = "وجّه كاميرا الهاتف نحو رمز QR الظاهر على شاشة مشرف القافلة للربط خلال ثانية.",
                        onCodeDetected = { detectedCode ->
                            code = detectedCode
                            scannedBannerCode = detectedCode
                            selectedMode = 1
                            if (!isBusy) {
                                onClaimCode(detectedCode)
                            }
                        },
                        onClose = { selectedMode = 1 },
                        showCloseButton = true
                    )
                }

                if (!scannedBannerCode.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = QafilahTheme.extraColors.successContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = QafilahTheme.extraColors.onSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تمت قراءة رمز التحقق بنجاح: ${QafilahCopy.spacedCode(scannedBannerCode.orEmpty())}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = QafilahTheme.extraColors.onSuccess
                            )
                        }
                    }
                }

                QafilahCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("رمز التحقق المكون من ٦ أرقام", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "يمتلئ الرمز تلقائياً عند مسح QR بالكاميرا أو يمكنك كتابته يدوياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    VerificationCodeOtpInput(
                        code = code,
                        onCodeChange = {
                            code = it
                            if (it != scannedBannerCode) {
                                scannedBannerCode = null
                            }
                        },
                        enabled = !isBusy,
                        testTagName = "join_code_input"
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = { onClaimCode(code) },
                        enabled = code.length == 6 && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("join_submit_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جاري التحقق والربط...")
                        } else {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("تأكيد الرمز وتفعيل شاشة الحاج")
                        }
                    }
                }

                QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                    Text("خطوات الربط السريع", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "١. يفتح مشرف القافلة شاشة «ربط الحجاج ورموز التحقق» ويختار الحاج لعرض رمز QR ورمز ٦ أرقام.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "٢. يمسح هاتف الحاج رمز QR بكاميرا هذه الشاشة أو يدخل الأرقام الستة لتصل الأدوية والتنبيهات فوراً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
