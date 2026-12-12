package com.example.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.model.DoseSlotState
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportOptions
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import java.io.File
import java.io.FileOutputStream

object CsvExportEngine {

    private fun csvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ").replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    private fun writeCsvRow(sb: StringBuilder, cells: List<String>) {
        sb.append(cells.joinToString(",") { csvCell(it) }).append("\r\n")
    }

    fun generateCsvFile(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        options: ReportOptions = ReportOptions()
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(reportsDir, "qafilah_${reportType.name.lowercase()}_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()

        val groupMap = workspace.groups.associateBy { it.id }
        val today = QafilahTime.todayRiyadh()
        val nowMins = QafilahTime.nowMinutesRiyadh()

        when (reportType) {
            ReportType.PILGRIMS_LIST, ReportType.CAMPAIGN, ReportType.GROUP, ReportType.PILGRIM, ReportType.LINKING -> {
                val pilgrims = when (reportType) {
                    ReportType.PILGRIM -> workspace.pilgrims.filter { it.id == pilgrimId }
                    ReportType.GROUP -> workspace.pilgrims.filter { it.groupId == groupId }
                    ReportType.PILGRIMS_LIST -> {
                        val idOrder = filteredPilgrimIds?.withIndex()?.associate { it.value to it.index }
                        if (!filteredPilgrimIds.isNullOrEmpty() && idOrder != null) {
                            workspace.pilgrims.filter { it.id in idOrder }.sortedBy { idOrder[it.id] ?: Int.MAX_VALUE }
                        } else {
                            workspace.pilgrims.sortedBy { it.fullName }
                        }
                    }
                    else -> workspace.pilgrims.sortedBy { it.fullName }
                }

                val headers = buildList {
                    add("الرقم المرجعي")
                    add("الاسم الكامل")
                    add("النوع")
                    add("السن")
                    if (options.includeGroupAndDelays) {
                        add("المجموعة")
                        add("حالة التجمع")
                        add("الموقع في المشاعر")
                        add("ملاحظة الموقع")
                    }
                    if (options.includeContactAndHousing) {
                        add("الهاتف")
                        add("الفندق")
                        add("الغرفة")
                        add("السرير")
                        add("رقم الجواز")
                        add("رقم التأشيرة")
                        add("هاتف الأهل")
                    }
                    if (options.includeMedicalDetails) {
                        add("الحالة الصحية")
                        add("الأمراض والتاريخ الطبي")
                        add("ملاحظات المشرف")
                    }
                    if (options.includeMedications) {
                        add("عدد الأدوية الفعالة")
                    }
                    add("رمز التحقق ٦ أرقام")
                    add("حالة ربط الهاتف")
                }
                writeCsvRow(sb, headers)

                val medCounts = workspace.medications.filter { it.active }.groupingBy { it.pilgrimId }.eachCount()
                pilgrims.forEach { p ->
                    val grp = groupMap[p.groupId]
                    val row = buildList {
                        add(p.refCode)
                        add(p.fullName)
                        add(p.genderEnum.arabicLabel)
                        add(p.age.toString())
                        if (options.includeGroupAndDelays) {
                            add(grp?.name ?: "بدون مجموعة")
                            add(p.delayEnum.arabicLabel)
                            add(p.effectiveZone(grp).arabicLabel)
                            add(p.effectiveLocationNote(grp))
                        }
                        if (options.includeContactAndHousing) {
                            add(p.phone)
                            add(p.hotelName.ifBlank { workspace.campaign.hotelName })
                            add(p.roomNo)
                            add(p.bedNo)
                            add(p.passportNo)
                            add(p.visaNo)
                            add(p.egyptContactPhone)
                        }
                        if (options.includeMedicalDetails) {
                            add(p.healthEnum.arabicLabel)
                            add(p.conditions)
                            add(p.notes)
                        }
                        if (options.includeMedications) {
                            add((medCounts[p.id] ?: 0).toString())
                        }
                        add(p.accessCode)
                        add(if (p.linkedUserId.isNotBlank()) "مربوط" else "بانتظار الربط")
                    }
                    writeCsvRow(sb, row)
                }
            }

            ReportType.DOSES -> {
                val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
                writeCsvRow(
                    sb,
                    listOf("الحاج", "الغرفة", "الهاتف", "الدواء", "الجرعة", "الموعد", "الحالة اليوم")
                )
                slots.forEach { s ->
                    val st = when (s.state) {
                        DoseSlotState.TAKEN -> "تم التأكيد"
                        DoseSlotState.DUE -> "مستحقة الآن"
                        DoseSlotState.MISSED -> "فائتة"
                        DoseSlotState.UPCOMING -> "قادمة"
                    }
                    writeCsvRow(sb, listOf(s.pilgrimName, s.roomNo, s.pilgrimPhone, s.medName, s.dose, s.timeLabel, st))
                }
            }

            ReportType.RITUALS -> {
                val progressMap = workspace.ritualSteps.associateBy { it.stepKey }
                writeCsvRow(sb, listOf("المرحلة", "المنسك", "الحكم", "التوقيت", "الحالة", "ملاحظات المشرف"))
                QafilahCopy.HAJJ_RITUALS_GUIDE.forEach { step ->
                    val st = progressMap[step.key]
                    writeCsvRow(
                        sb,
                        listOf(
                            step.stageTitle,
                            step.title,
                            step.ruling,
                            step.timing,
                            if (st?.completed == true) "مكتمل" else "قيد الانتظار",
                            st?.notes.orEmpty()
                        )
                    )
                }
            }

            ReportType.INSTRUCTIONS -> {
                writeCsvRow(sb, listOf("نص التعميم", "النوع", "الفئة المستهدفة", "عدد القراءات"))
                workspace.instructions.forEach { ins ->
                    val readCount = workspace.instructionReads.count { it.instructionId == ins.id }
                    writeCsvRow(
                        sb,
                        listOf(
                            ins.body,
                            if (ins.urgent) "عاجل" else "عام",
                            ins.targetType,
                            readCount.toString()
                        )
                    )
                }
            }
        }

        // Write UTF-8 with BOM (\uFEFF) so Microsoft Excel & Google Sheets display Arabic correctly
        FileOutputStream(outFile).use { fos ->
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            fos.write(sb.toString().toByteArray(Charsets.UTF_8))
        }
        return outFile
    }

    fun shareCsvFile(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        options: ReportOptions = ReportOptions()
    ) {
        val file = generateCsvFile(
            context = context,
            workspace = workspace,
            reportType = reportType,
            pilgrimId = pilgrimId,
            groupId = groupId,
            filteredPilgrimIds = filteredPilgrimIds,
            options = options
        )
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "بيانات ${reportType.arabicLabel} (Excel CSV)")
            putExtra(Intent.EXTRA_TEXT, "ملف بيانات ${reportType.arabicLabel} من تطبيق قافلة (جاهز للفتح في Excel).")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "تصدير ملف Excel / CSV"))
    }
}
