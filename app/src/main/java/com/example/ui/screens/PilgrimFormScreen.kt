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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.model.Gender
import com.example.model.HealthStatus
import com.example.model.Pilgrim
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.SubScreenTopBar

@Composable
fun PilgrimFormScreen(
    existing: Pilgrim?,
    workspace: SupervisorWorkspace,
    isBusy: Boolean,
    onBack: () -> Unit,
    onVoiceError: (String) -> Unit = {},
    onSave: (
        fullName: String,
        gender: String,
        age: Long,
        phone: String,
        passportNo: String,
        visaNo: String,
        qrPayload: String,
        address: String,
        country: String,
        hotelName: String,
        roomNo: String,
        bedNo: String,
        egyptContactName: String,
        egyptContactPhone: String,
        healthStatus: String,
        conditions: String,
        habits: String,
        commitments: String,
        groupId: String,
        notes: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var gender by remember { mutableStateOf(existing?.gender ?: "male") }
    var ageText by remember { mutableStateOf((existing?.age ?: 60L).toString()) }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var passportNo by remember { mutableStateOf(existing?.passportNo ?: "") }
    var visaNo by remember { mutableStateOf(existing?.visaNo ?: "") }
    var qrPayload by remember { mutableStateOf(existing?.qrPayload ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var country by remember { mutableStateOf(existing?.country?.ifBlank { "مصر" } ?: "مصر") }
    var hotelName by remember { mutableStateOf(existing?.hotelName?.ifBlank { workspace.campaign.hotelName } ?: workspace.campaign.hotelName) }
    var roomNo by remember { mutableStateOf(existing?.roomNo ?: "") }
    var bedNo by remember { mutableStateOf(existing?.bedNo ?: "") }
    var egyptName by remember { mutableStateOf(existing?.egyptContactName ?: "") }
    var egyptPhone by remember { mutableStateOf(existing?.egyptContactPhone ?: "") }
    var healthStatus by remember { mutableStateOf(existing?.healthStatus ?: "healthy") }
    var conditions by remember { mutableStateOf(existing?.conditions ?: "") }
    var habits by remember { mutableStateOf(existing?.habits ?: "") }
    var commitments by remember { mutableStateOf(existing?.commitments ?: "") }
    var groupId by remember { mutableStateOf(existing?.groupId ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = if (existing == null) "إضافة حاج جديد" else "تعديل بيانات الحاج",
            onBack = onBack
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QafilahCard {
                    Text("البيانات الأساسية", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("الاسم الكامل *") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> fullName = appendSpokenText(fullName, spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrim_name_voice_button"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pilgrim_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Gender.entries.forEach { g ->
                            FilterChip(
                                selected = gender == g.wireValue,
                                onClick = { gender = g.wireValue },
                                label = { Text(g.arabicLabel) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it.filter { c -> c.isDigit() } },
                            label = { Text("السن") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("رقم الهاتف") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                    }
                }

                QafilahCard {
                    Text("المجموعة والسكن", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = groupId.isBlank(),
                            onClick = { groupId = "" },
                            label = { Text("بدون مجموعة") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        workspace.groups.take(4).forEach { grp ->
                            FilterChip(
                                selected = groupId == grp.id,
                                onClick = { groupId = grp.id },
                                label = { Text(grp.name) }
                            )
                        }
                    }
                    if (workspace.groups.size > 4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            workspace.groups.drop(4).forEach { grp ->
                                FilterChip(
                                    selected = groupId == grp.id,
                                    onClick = { groupId = grp.id },
                                    label = { Text(grp.name) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hotelName,
                        onValueChange = { hotelName = it },
                        label = { Text("الفندق") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = roomNo,
                            onValueChange = { roomNo = it },
                            label = { Text("رقم الغرفة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bedNo,
                            onValueChange = { bedNo = it },
                            label = { Text("السرير") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                QafilahCard {
                    Text("السفر والتواصل في الوطن", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = passportNo,
                            onValueChange = { passportNo = it },
                            label = { Text("رقم الجواز") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = visaNo,
                            onValueChange = { visaNo = it },
                            label = { Text("رقم التأشيرة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = qrPayload,
                        onValueChange = { qrPayload = it },
                        label = { Text("بيانات QR نسك (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it },
                            label = { Text("الدولة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("العنوان") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = egyptName,
                            onValueChange = { egyptName = it },
                            label = { Text("اسم قريب الحاج") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = egyptPhone,
                            onValueChange = { egyptPhone = it },
                            label = { Text("هاتف الطوارئ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                QafilahCard {
                    Text("الحالة الصحية والملاحظات", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthStatus.entries.forEach { st ->
                            FilterChip(
                                selected = healthStatus == st.wireValue,
                                onClick = { healthStatus = st.wireValue },
                                label = { Text(st.arabicLabel) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = conditions,
                        onValueChange = { conditions = it },
                        label = { Text("الأمراض والحساسية") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> conditions = appendSpokenText(conditions, spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrim_conditions_voice_button"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = habits,
                        onValueChange = { habits = it },
                        label = { Text("العادات اليومية") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> habits = appendSpokenText(habits, spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrim_habits_voice_button"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = commitments,
                        onValueChange = { commitments = it },
                        label = { Text("الالتزامات والاحتياجات") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> commitments = appendSpokenText(commitments, spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrim_commitments_voice_button"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات خاصة بالمشرف") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> notes = appendSpokenText(notes, spoken) },
                                onError = onVoiceError,
                                testTagName = "pilgrim_notes_voice_button"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        onSave(
                            fullName, gender, ageText.toLongOrNull() ?: 60L, phone,
                            passportNo, visaNo, qrPayload, address, country, hotelName,
                            roomNo, bedNo, egyptName, egyptPhone, healthStatus,
                            conditions, habits, commitments, groupId, notes
                        )
                    },
                    enabled = fullName.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_pilgrim_button")
                ) {
                    Text(if (existing == null) "حفظ وتوليد رمز الدخول" else "حفظ التعديلات")
                }
                Spacer(Modifier.height(72.dp))
            }
        }
    }
}
