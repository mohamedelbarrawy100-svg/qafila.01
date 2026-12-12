package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.BuildConfig
import com.example.R
import com.example.model.DoseSlotState
import com.example.model.MovementKind
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportOptions
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.interactive.viewerpreferences.PDViewerPreferences
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

object PdfReportEngine {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val TOP_MARGIN = 34f
    private const val BOTTOM_LIMIT = 790f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)

    private val EMERALD = Color.parseColor("#0B4631")
    private val EMERALD_DARK = Color.parseColor("#073122")
    private val EMERALD_SOFT = Color.parseColor("#E4EFE9")
    private val BEIGE_BG = Color.parseColor("#F5EFE2")
    private val BEIGE_BORDER = Color.parseColor("#DFD3BA")
    private val INK_DARK = Color.parseColor("#13221B")
    private val INK_MUTED = Color.parseColor("#56635A")
    private val ALERT_RED = Color.parseColor("#A92B22")
    private val ALERT_SOFT = Color.parseColor("#FDECEC")

    private val pdfBoxInitialized = AtomicBoolean(false)

    private fun ensurePdfBoxReady(context: Context) {
        if (pdfBoxInitialized.compareAndSet(false, true)) {
            runCatching {
                PDFBoxResourceLoader.init(context.applicationContext)
            }.onFailure {
                pdfBoxInitialized.set(false)
            }
        }
    }

    fun reportTitle(
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null
    ): String = when (reportType) {
        ReportType.CAMPAIGN -> "التقرير الشامل للقافلة — ${workspace.campaign.title}"
        ReportType.PILGRIMS_LIST -> "كشف بيانات الحجاج — ${workspace.campaign.title}"
        ReportType.PILGRIM -> {
            val p = workspace.pilgrims.firstOrNull { it.id == pilgrimId }
            "ملف تقرير الحاج: ${p?.fullName ?: "غير محدد"}"
        }
        ReportType.GROUP -> {
            val g = workspace.groups.firstOrNull { it.id == groupId }
            "تقرير المجموعة: ${g?.name ?: "غير محدد"}"
        }
        ReportType.DOSES -> "تقرير الأدوية ومخزون الصيدلية والصرف"
        ReportType.RITUALS -> "تقرير مناسك حج التمتع والتحركات"
        ReportType.INSTRUCTIONS -> "تقرير التعليمات ونسب قراءة الحجاج"
        ReportType.LINKING -> "تقرير حالة ربط هواتف الحجاج ورموز التحقق"
    }

    data class ReportPreviewModel(
        val title: String,
        val subtitle: String,
        val stats: List<Pair<String, String>>,
        val sampleLines: List<Pair<String, String>>
    )

    fun buildPreviewModel(
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        options: ReportOptions = ReportOptions()
    ): ReportPreviewModel {
        val today = QafilahTime.todayRiyadh()
        val nowMins = QafilahTime.nowMinutesRiyadh()
        val title = reportTitle(workspace, reportType, pilgrimId, groupId)
        val groupMap = workspace.groups.associateBy { it.id }

        return when (reportType) {
            ReportType.CAMPAIGN -> {
                val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
                val openAlerts = workspace.alerts.count { !it.resolved }
                val delayed = workspace.pilgrims.count { it.delayStatus == "delayed" }
                ReportPreviewModel(
                    title = title,
                    subtitle = "ملخص تنفيذي شامل • ${QafilahTime.formatArabicDate(today)}",
                    stats = listOf(
                        "الحجاج" to QafilahTime.toArabicDigits(workspace.pilgrims.size),
                        "رعاية خاصة" to QafilahTime.toArabicDigits(workspace.pilgrims.count { it.healthStatus == "needs_care" }),
                        "متأخرون" to QafilahTime.toArabicDigits(delayed),
                        "تنبيهات مفتوحة" to QafilahTime.toArabicDigits(openAlerts + slots.count { it.state == DoseSlotState.MISSED })
                    ),
                    sampleLines = workspace.groups.take(3).map { g ->
                        val count = workspace.pilgrims.count { it.groupId == g.id }
                        g.name to "${QafilahTime.toArabicDigits(count)} حاج • تجمع: ${g.meetingPoint.ifBlank { "لوبي الفندق" }}"
                    }
                )
            }
            ReportType.PILGRIMS_LIST -> {
                val idSet = filteredPilgrimIds?.toSet()
                val list = if (!idSet.isNullOrEmpty()) {
                    workspace.pilgrims.filter { it.id in idSet }
                } else {
                    workspace.pilgrims
                }
                ReportPreviewModel(
                    title = title,
                    subtitle = "${QafilahTime.toArabicDigits(list.size)} حاج مشمول بالكشف",
                    stats = listOf(
                        "بالكشف" to QafilahTime.toArabicDigits(list.size),
                        "رجال" to QafilahTime.toArabicDigits(list.count { it.gender == "male" }),
                        "سيدات" to QafilahTime.toArabicDigits(list.count { it.gender == "female" }),
                        "متابعة" to QafilahTime.toArabicDigits(list.count { it.healthStatus != "healthy" })
                    ),
                    sampleLines = list.take(3).map { p ->
                        val parts = buildList {
                            if (options.includeMedicalDetails) add(p.healthEnum.arabicLabel)
                            if (options.includeGroupAndDelays) {
                                add(groupMap[p.groupId]?.name ?: "بدون مجموعة")
                                if (p.delayStatus == "delayed") add("متأخر عن المجموعة")
                            }
                            if (options.includeContactAndHousing && p.roomNo.isNotBlank()) add("غرفة ${p.roomNo}")
                        }
                        p.fullName to parts.joinToString(" • ").ifBlank { p.refCode }
                    }
                )
            }
            ReportType.PILGRIM -> {
                val p = workspace.pilgrims.firstOrNull { it.id == pilgrimId } ?: workspace.pilgrims.firstOrNull()
                val pMeds = if (p != null) workspace.medications.count { it.pilgrimId == p.id && it.active } else 0
                ReportPreviewModel(
                    title = title,
                    subtitle = p?.let { "${it.refCode} • ${groupMap[it.groupId]?.name ?: "بدون مجموعة"}" } ?: "اختر حاجاً للمعاينة",
                    stats = listOf(
                        "الحالة" to (p?.healthEnum?.arabicLabel ?: "—"),
                        "الانضباط" to (p?.delayEnum?.arabicLabel ?: "—"),
                        "الأدوية" to QafilahTime.toArabicDigits(pMeds),
                        "الغرفة" to (p?.roomNo?.ifBlank { "—" } ?: "—")
                    ),
                    sampleLines = if (p == null) emptyList() else buildList {
                        if (options.includeContactAndHousing) {
                            add("السكن والهاتف" to "غرفة ${p.roomNo.ifBlank { "—" }} • ${p.phone.ifBlank { "—" }}")
                        }
                        if (options.includeMedicalDetails) {
                            add("التاريخ الطبي" to p.conditions.ifBlank { "لا توجد أمراض مسجلة" })
                        }
                        if (options.includeGroupAndDelays) {
                            add("المجموعة والتجمع" to "${groupMap[p.groupId]?.name ?: "بدون"} • ${p.delayEnum.arabicLabel}")
                        }
                    }
                )
            }
            ReportType.GROUP -> {
                val g = workspace.groups.firstOrNull { it.id == groupId } ?: workspace.groups.firstOrNull()
                val members = if (g != null) workspace.pilgrims.filter { it.groupId == g.id } else emptyList()
                ReportPreviewModel(
                    title = title,
                    subtitle = g?.meetingPoint?.let { "نقطة التجمع: $it" } ?: "اختر مجموعة للمعاينة",
                    stats = listOf(
                        "الأعضاء" to QafilahTime.toArabicDigits(members.size),
                        "رعاية" to QafilahTime.toArabicDigits(members.count { it.healthStatus == "needs_care" }),
                        "متأخرون" to QafilahTime.toArabicDigits(members.count { it.delayStatus == "delayed" }),
                        "مربوطة" to QafilahTime.toArabicDigits(members.count { it.linkedUserId.isNotBlank() })
                    ),
                    sampleLines = members.take(3).map { m ->
                        m.fullName to "${m.healthEnum.arabicLabel} • غرفة ${m.roomNo.ifBlank { "—" }}"
                    }
                )
            }
            ReportType.DOSES -> {
                val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
                val lowInv = workspace.medInventory.count { it.isOutOfStock || it.isLowStock }
                ReportPreviewModel(
                    title = title,
                    subtitle = "جرعات اليوم (${QafilahTime.formatArabicDate(today)}) ومخزون الصيدلية",
                    stats = listOf(
                        "جرعات اليوم" to QafilahTime.toArabicDigits(slots.size),
                        "فائتة/مستحقة" to QafilahTime.toArabicDigits(slots.count { it.state == DoseSlotState.MISSED || it.state == DoseSlotState.DUE }),
                        "أصناف الصيدلية" to QafilahTime.toArabicDigits(workspace.medInventory.size),
                        "عمليات الصرف" to QafilahTime.toArabicDigits(workspace.dispenseLogs.size)
                    ),
                    sampleLines = buildList {
                        if (lowInv > 0) {
                            add("تنبيهات المخزون" to "${QafilahTime.toArabicDigits(lowInv)} صنف منخفض أو نافد الرصيد")
                        }
                        workspace.medInventory.take(2).forEach { inv ->
                            add(inv.name to "${QafilahTime.toArabicDigits(inv.quantity.toInt())} ${inv.unitEnum.arabicLabel}")
                        }
                        if (isEmpty()) {
                            slots.take(3).forEach { s ->
                                add("${s.pilgrimName} — ${s.medName}" to QafilahTime.formatArabic12h(s.timeLabel))
                            }
                        }
                    }
                )
            }
            ReportType.RITUALS -> {
                val done = workspace.ritualSteps.count { it.completed }
                ReportPreviewModel(
                    title = title,
                    subtitle = "مناسك حج التمتع وجدول التحركات",
                    stats = listOf(
                        "المنجز" to QafilahTime.toArabicDigits(done),
                        "المتبقي" to QafilahTime.toArabicDigits((QafilahCopy.HAJJ_RITUALS_GUIDE.size - done).coerceAtLeast(0)),
                        "التحركات" to QafilahTime.toArabicDigits(workspace.movements.size),
                        "المجموعات" to QafilahTime.toArabicDigits(workspace.groups.size)
                    ),
                    sampleLines = workspace.movements.take(3).map { mv ->
                        mv.title to "${QafilahTime.formatArabicShortDate(mv.day)} • ${mv.place.ifBlank { "—" }}"
                    }
                )
            }
            ReportType.INSTRUCTIONS -> {
                ReportPreviewModel(
                    title = title,
                    subtitle = "سجل التعميمات ونسب اطلاع الحجاج",
                    stats = listOf(
                        "التعميمات" to QafilahTime.toArabicDigits(workspace.instructions.size),
                        "العاجلة" to QafilahTime.toArabicDigits(workspace.instructions.count { it.urgent }),
                        "القراءات" to QafilahTime.toArabicDigits(workspace.instructionReads.size),
                        "الحجاج" to QafilahTime.toArabicDigits(workspace.pilgrims.size)
                    ),
                    sampleLines = workspace.instructions.take(3).map { ins ->
                        ins.body.take(48) to if (ins.urgent) "تعميم عاجل" else "إشعار عام"
                    }
                )
            }
            ReportType.LINKING -> {
                val linked = workspace.pilgrims.count { it.linkedUserId.isNotBlank() }
                val total = workspace.pilgrims.size
                ReportPreviewModel(
                    title = title,
                    subtitle = "متابعة ربط الهواتف وأكواد ٦ أرقام",
                    stats = listOf(
                        "المجموع" to QafilahTime.toArabicDigits(total),
                        "مربوطة" to QafilahTime.toArabicDigits(linked),
                        "منتظر" to QafilahTime.toArabicDigits((total - linked).coerceAtLeast(0)),
                        "النسبة" to if (total > 0) "${QafilahTime.toArabicDigits((linked * 100) / total)}٪" else "٠٪"
                    ),
                    sampleLines = workspace.pilgrims.take(3).map { p ->
                        p.fullName to "رمز ${QafilahCopy.spacedCode(p.accessCode)} • ${if (p.linkedUserId.isNotBlank()) "متصل" else "بانتظار الربط"}"
                    }
                )
            }
        }
    }

    fun generateReportPdfFile(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        filterSummary: String? = null,
        options: ReportOptions = ReportOptions()
    ): File {
        ensurePdfBoxReady(context)
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeStamp = System.currentTimeMillis()
        val outFile = File(reportsDir, "qafilah_${reportType.name.lowercase()}_$safeStamp.pdf")

        val doc = buildPdfDocument(
            context = context,
            workspace = workspace,
            reportType = reportType,
            pilgrimId = pilgrimId,
            groupId = groupId,
            filteredPilgrimIds = filteredPilgrimIds,
            filterSummary = filterSummary,
            options = options
        )
        val rawPdfBytes = ByteArrayOutputStream().use { baos ->
            try {
                doc.writeTo(baos)
            } finally {
                doc.close()
            }
            baos.toByteArray()
        }

        val title = reportTitle(workspace, reportType, pilgrimId, groupId)
        val supervisorName = workspace.campaign.supervisorName.ifBlank { "مشرف القافلة" }

        // Finalize PDF document with pdfbox-android (official PDF metadata + R2L reading order)
        val finalizedByPdfBox = runCatching {
            PDDocument.load(ByteArrayInputStream(rawPdfBytes)).use { pdDoc ->
                val info = PDDocumentInformation().apply {
                    this.title = title
                    author = supervisorName
                    subject = reportType.arabicLabel
                    creator = "Qafilah Android App (PDFBox)"
                    producer = "Apache PDFBox for Android"
                    keywords = "حج, قافلة, تقرير, ${reportType.arabicLabel}"
                    creationDate = Calendar.getInstance()
                    modificationDate = Calendar.getInstance()
                }
                pdDoc.documentInformation = info
                val viewerPrefs = PDViewerPreferences(
                    pdDoc.documentCatalog.cosObject
                )
                viewerPrefs.setReadingDirection(PDViewerPreferences.READING_DIRECTION.R2L)
                pdDoc.documentCatalog.viewerPreferences = viewerPrefs
                pdDoc.save(outFile)
            }
        }

        if (finalizedByPdfBox.isFailure) {
            FileOutputStream(outFile).use { stream ->
                stream.write(rawPdfBytes)
            }
        }
        return outFile
    }

    fun shareReportPdf(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        filterSummary: String? = null,
        options: ReportOptions = ReportOptions()
    ) {
        val file = generateReportPdfFile(
            context = context,
            workspace = workspace,
            reportType = reportType,
            pilgrimId = pilgrimId,
            groupId = groupId,
            filteredPilgrimIds = filteredPilgrimIds,
            filterSummary = filterSummary,
            options = options
        )
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        val title = reportTitle(workspace, reportType, pilgrimId, groupId)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\nتطبيق قافلة — ${QafilahTime.formatArabicDate(QafilahTime.todayRiyadh())}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة التقرير بصيغة PDF"))
    }

    fun printReport(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredPilgrimIds: List<String>? = null,
        filterSummary: String? = null,
        options: ReportOptions = ReportOptions()
    ) {
        val pdfFile = generateReportPdfFile(
            context = context,
            workspace = workspace,
            reportType = reportType,
            pilgrimId = pilgrimId,
            groupId = groupId,
            filteredPilgrimIds = filteredPilgrimIds,
            filterSummary = filterSummary,
            options = options
        )
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = reportTitle(workspace, reportType, pilgrimId, groupId)

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("qafilah_${reportType.name.lowercase()}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "تعذرت الطباعة")
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    private fun buildPdfDocument(
        context: Context,
        workspace: SupervisorWorkspace,
        reportType: ReportType,
        pilgrimId: String?,
        groupId: String?,
        filteredPilgrimIds: List<String>?,
        filterSummary: String?,
        options: ReportOptions
    ): PdfDocument {
        val amiri = runCatching { ResourcesCompat.getFont(context, R.font.amiri) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val bodyFont = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
            ?: runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic) }.getOrNull()
            ?: Typeface.DEFAULT

        val writer = PdfReportWriter(amiri, bodyFont)
        val today = QafilahTime.todayRiyadh()
        val nowMins = QafilahTime.nowMinutesRiyadh()
        val timeNow = QafilahTime.formatArabic12h("%02d:%02d".format(nowMins / 60, nowMins % 60))

        writer.drawCoverHeader(
            campaignTitle = workspace.campaign.title.ifBlank { "قافلة الحج" },
            reportHeading = reportTitle(workspace, reportType, pilgrimId, groupId),
            metaLine = "تاريخ التقرير: ${QafilahTime.formatArabicDate(today)} • الساعة $timeNow | الفندق: ${workspace.campaign.hotelName.ifBlank { "غير محدد" }} | المشرف: ${workspace.campaign.supervisorName.ifBlank { "المشرف" }}"
        )

        when (reportType) {
            ReportType.CAMPAIGN -> writeCampaignReport(writer, workspace, today, nowMins, options)
            ReportType.PILGRIMS_LIST -> writePilgrimsListReport(writer, workspace, filteredPilgrimIds, filterSummary, options)
            ReportType.PILGRIM -> writeSinglePilgrimReport(writer, workspace, pilgrimId, today, nowMins, options)
            ReportType.GROUP -> writeGroupReport(writer, workspace, groupId, options)
            ReportType.DOSES -> writeDosesReport(writer, workspace, today, nowMins)
            ReportType.RITUALS -> writeRitualsReport(writer, workspace)
            ReportType.INSTRUCTIONS -> writeInstructionsReport(writer, workspace)
            ReportType.LINKING -> writeLinkingReport(writer, workspace)
        }

        writer.finishDocument()
        return writer.document
    }

    private fun writePilgrimsListReport(
        w: PdfReportWriter,
        workspace: SupervisorWorkspace,
        filteredPilgrimIds: List<String>?,
        filterSummary: String?,
        options: ReportOptions
    ) {
        val idOrder = filteredPilgrimIds?.withIndex()?.associate { it.value to it.index }
        val list = if (!filteredPilgrimIds.isNullOrEmpty() && idOrder != null) {
            workspace.pilgrims
                .filter { it.id in idOrder }
                .sortedBy { idOrder[it.id] ?: Int.MAX_VALUE }
        } else {
            workspace.pilgrims.sortedBy { it.fullName }
        }

        val groupMap = workspace.groups.associateBy { it.id }
        val medCountMap = workspace.medications.filter { it.active }.groupingBy { it.pilgrimId }.eachCount()

        val men = list.count { it.gender == "male" }
        val women = list.count { it.gender == "female" }
        val care = list.count { it.healthStatus != "healthy" }
        val delayed = list.count { it.delayStatus == "delayed" }

        w.drawSectionHeader("ملخص كشف الحجاج (${QafilahTime.toArabicDigits(list.size)} حاج)")
        w.drawStatStrip(
            listOf(
                "العدد بالكشف" to QafilahTime.toArabicDigits(list.size),
                "رجال / سيدات" to "${QafilahTime.toArabicDigits(men)} / ${QafilahTime.toArabicDigits(women)}",
                "متابعة طبية" to QafilahTime.toArabicDigits(care),
                "متأخرون" to QafilahTime.toArabicDigits(delayed)
            )
        )
        if (!filterSummary.isNullOrBlank()) {
            w.drawParagraph("نطاق التصدير: $filterSummary", color = INK_MUTED)
        }

        w.drawSectionHeader("بيانات الحجاج التفصيلية")
        if (list.isEmpty()) {
            w.drawParagraph("لا يوجد حجاج مطابقون للنطاق المحدد.", color = INK_MUTED)
            return
        }

        list.forEachIndexed { idx, p ->
            val grpName = groupMap[p.groupId]?.name ?: "بدون مجموعة"
            val medsCount = medCountMap[p.id] ?: 0
            val linkText = if (p.linkedUserId.isNotBlank()) "جهاز مربوط" else "بانتظار الربط"
            val hotel = p.hotelName.ifBlank { workspace.campaign.hotelName.ifBlank { "—" } }
            val delayTag = if (options.includeGroupAndDelays && p.delayStatus == "delayed") " [متأخر عن المجموعة]" else ""
            val healthPart = if (options.includeMedicalDetails) " — ${p.healthEnum.arabicLabel}" else ""
            val line1 = "${QafilahTime.toArabicDigits(idx + 1)}. ${p.fullName} (${p.refCode.ifBlank { "—" }})$healthPart$delayTag"
            val details = buildList {
                val baseRow = buildList {
                    add("${p.genderEnum.arabicLabel} • ${QafilahTime.toArabicDigits(p.age.toInt())} سنة")
                    if (options.includeGroupAndDelays) add("المجموعة: $grpName (${p.delayEnum.arabicLabel})")
                }.joinToString(" | ")
                if (baseRow.isNotBlank()) add(baseRow)

                if (options.includeContactAndHousing) {
                    add("السكن: $hotel — غرفة ${p.roomNo.ifBlank { "—" }} • سرير ${p.bedNo.ifBlank { "—" }} | الهاتف: ${p.phone.ifBlank { "—" }} | الجواز: ${p.passportNo.ifBlank { "—" }}")
                }
                val medLinkRow = buildList {
                    if (options.includeMedications) add("الأدوية الفعالة: ${QafilahTime.toArabicDigits(medsCount)}")
                    add("الربط: $linkText")
                    if (options.includeGroupAndDelays) {
                        val grp = groupMap[p.groupId]
                        add("الموقع: ${p.effectiveZone(grp).shortLabel}")
                    }
                    if (options.includeMedicalDetails && p.conditions.isNotBlank()) add("ملاحظة طبية: ${p.conditions}")
                    if (options.includeGroupAndDelays && p.delayNote.isNotBlank()) add("سبب التأخر: ${p.delayNote}")
                }.joinToString(" | ")
                if (medLinkRow.isNotBlank()) add(medLinkRow)
            }.joinToString("\n")
            w.drawStripedRow(
                index = idx,
                title = line1,
                subtitle = details.ifBlank { "الرقم المرجعي: ${p.refCode.ifBlank { "—" }}" },
                highlightAlert = p.healthStatus == "needs_care" || p.delayStatus == "delayed"
            )
        }
    }

    private fun writeLinkingReport(w: PdfReportWriter, workspace: SupervisorWorkspace) {
        val total = workspace.pilgrims.size
        val linked = workspace.pilgrims.filter { it.linkedUserId.isNotBlank() }
        val pending = workspace.pilgrims.filter { it.linkedUserId.isBlank() }
        val groupMap = workspace.groups.associateBy { it.id }

        w.drawSectionHeader("ملخص حالة ربط الأجهزة ورموز التحقق")
        w.drawStatStrip(
            listOf(
                "إجمالي الحجاج" to QafilahTime.toArabicDigits(total),
                "أجهزة مربوطة" to QafilahTime.toArabicDigits(linked.size),
                "بانتظار الربط" to QafilahTime.toArabicDigits(pending.size),
                "نسبة التغطية" to if (total > 0) "${QafilahTime.toArabicDigits((linked.size * 100) / total)}٪" else "٠٪"
            )
        )

        if (pending.isNotEmpty()) {
            w.drawSectionHeader("حجاج بانتظار ربط الهاتف (${QafilahTime.toArabicDigits(pending.size)})")
            pending.forEachIndexed { idx, p ->
                val codeFormatted = if (p.accessCode.length == 6) QafilahCopy.spacedCode(p.accessCode) else "بدون رمز"
                val grp = groupMap[p.groupId]?.name ?: "بدون مجموعة"
                w.drawStripedRow(
                    index = idx,
                    title = "${p.fullName} (${p.refCode.ifBlank { "—" }}) — رمز التحقق: $codeFormatted",
                    subtitle = "المجموعة: $grp | غرفة ${p.roomNo.ifBlank { "—" }} | هاتف: ${p.phone.ifBlank { "—" }}",
                    highlightAlert = p.accessCode.length != 6
                )
            }
        }

        if (linked.isNotEmpty()) {
            w.drawSectionHeader("حجاج مربوطون بالنظام (${QafilahTime.toArabicDigits(linked.size)})")
            linked.forEachIndexed { idx, p ->
                val grp = groupMap[p.groupId]?.name ?: "بدون مجموعة"
                w.drawStripedRow(
                    index = idx,
                    title = "${p.fullName} (${p.refCode.ifBlank { "—" }}) — ✓ جهاز متصل",
                    subtitle = "المجموعة: $grp | غرفة ${p.roomNo.ifBlank { "—" }} | رمز الدخول: ${QafilahCopy.spacedCode(p.accessCode)}"
                )
            }
        }
    }

    private fun writeCampaignReport(
        w: PdfReportWriter,
        workspace: SupervisorWorkspace,
        today: String,
        nowMins: Int,
        options: ReportOptions
    ) {
        val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
        val missed = slots.filter { it.state == DoseSlotState.MISSED }
        val due = slots.filter { it.state == DoseSlotState.DUE }
        val taken = slots.filter { it.state == DoseSlotState.TAKEN }
        val ritualsDone = workspace.ritualSteps.count { it.completed }
        val openAlerts = workspace.alerts.filter { !it.resolved }
        val delayedList = workspace.pilgrims.filter { it.delayStatus == "delayed" }

        w.drawSectionHeader("أولاً: الملخص التنفيذي للقافلة")
        w.drawStatStrip(
            listOf(
                "إجمالي الحجاج" to QafilahTime.toArabicDigits(workspace.pilgrims.size),
                "رعاية خاصة" to QafilahTime.toArabicDigits(workspace.pilgrims.count { it.healthStatus == "needs_care" }),
                "متأخرون الآن" to QafilahTime.toArabicDigits(delayedList.size),
                "مناسك منجزة" to "${QafilahTime.toArabicDigits(ritualsDone)} / ${QafilahTime.toArabicDigits(QafilahCopy.HAJJ_RITUALS_GUIDE.size)}"
            )
        )
        if (options.includeMedications) {
            w.drawParagraph(
                "الأدوية اليوم: ${QafilahTime.toArabicDigits(taken.size)} مؤكدة • ${QafilahTime.toArabicDigits(due.size)} مستحقة الآن • ${QafilahTime.toArabicDigits(missed.size)} فائتة/متأخرة.",
                color = if (missed.isNotEmpty()) ALERT_RED else INK_DARK
            )
        }

        if (options.includeGroupAndDelays && (openAlerts.isNotEmpty() || delayedList.isNotEmpty())) {
            w.drawSectionHeader("التنبيهات الفورية وحالات التأخر (${QafilahTime.toArabicDigits(openAlerts.size)})")
            openAlerts.forEachIndexed { idx, alert ->
                w.drawStripedRow(
                    index = idx,
                    title = alert.title,
                    subtitle = "${alert.message}${if (alert.groupName.isNotBlank()) " | المجموعة: ${alert.groupName}" else ""}",
                    highlightAlert = true
                )
            }
        }

        if (options.includeGroupAndDelays) {
            w.drawSectionHeader("ثانياً: المجموعات وجدول العمرة (${QafilahTime.toArabicDigits(workspace.groups.size)})")
            if (workspace.groups.isEmpty()) {
                w.drawParagraph("لا توجد مجموعات مسجلة.", color = INK_MUTED)
            } else {
                workspace.groups.forEachIndexed { idx, g ->
                    val count = workspace.pilgrims.count { it.groupId == g.id }
                    val sched = if (g.umrahDate.isNotBlank()) "${QafilahTime.formatArabicShortDate(g.umrahDate)} ${QafilahTime.formatArabic12h(g.umrahTime)}" else "غير محدد"
                    w.drawStripedRow(
                        index = idx,
                        title = "${g.name} (${QafilahTime.toArabicDigits(count)} حاج)",
                        subtitle = "العمرة: $sched | نقطة التجمع: ${g.meetingPoint.ifBlank { "لوبي الفندق" }}"
                    )
                }
            }
        }

        if (options.includeMedicalDetails) {
            val careList = workspace.pilgrims.filter { it.healthStatus != "healthy" || it.age >= 70 }
            w.drawSectionHeader("ثالثاً: حجاج المتابعة الصحية وكبار السن (${QafilahTime.toArabicDigits(careList.size)})")
            if (careList.isEmpty()) {
                w.drawParagraph("لا توجد حالات صحية خاصة مسجلة.", color = INK_MUTED)
            } else {
                val groupMap = workspace.groups.associateBy { it.id }
                careList.forEachIndexed { idx, p ->
                    val roomStr = if (options.includeContactAndHousing) " | الغرفة: ${p.roomNo.ifBlank { "—" }}" else ""
                    w.drawStripedRow(
                        index = idx,
                        title = "${p.fullName} (${p.refCode}) — ${p.healthEnum.arabicLabel}",
                        subtitle = "السن: ${QafilahTime.toArabicDigits(p.age.toInt())}$roomStr | المجموعة: ${groupMap[p.groupId]?.name ?: "بدون"} | ${p.conditions.ifBlank { p.commitments }}",
                        highlightAlert = p.healthStatus == "needs_care"
                    )
                }
            }
        }

        if (options.includeMedications && (missed.isNotEmpty() || due.isNotEmpty())) {
            w.drawSectionHeader("رابعاً: تنبيهات الأدوية الحالية (${QafilahTime.toArabicDigits(missed.size + due.size)})")
            (missed + due).forEachIndexed { idx, s ->
                val stateLabel = if (s.state == DoseSlotState.MISSED) "فائتة" else "مستحقة الآن"
                w.drawStripedRow(
                    index = idx,
                    title = "${s.pilgrimName} — ${s.medName} (${s.dose})",
                    subtitle = "الحالة: $stateLabel | الموعد: ${QafilahTime.formatArabic12h(s.timeLabel)} | الغرفة: ${s.roomNo.ifBlank { "—" }} | هاتف: ${s.pilgrimPhone.ifBlank { "—" }}",
                    highlightAlert = s.state == DoseSlotState.MISSED
                )
            }
        }

        w.drawSectionHeader("خامساً: سجل التحركات المجدولة (${QafilahTime.toArabicDigits(workspace.movements.size)})")
        if (workspace.movements.isEmpty()) {
            w.drawParagraph("لا توجد تحركات مجدولة.", color = INK_MUTED)
        } else {
            workspace.movements.forEachIndexed { idx, mv ->
                w.drawStripedRow(
                    index = idx,
                    title = "${mv.title} (${MovementKind.fromWire(mv.kind).arabicLabel})",
                    subtitle = "${QafilahTime.formatArabicDate(mv.day)} ${if (mv.timeLabel.isNotBlank()) "— ${QafilahTime.formatArabic12h(mv.timeLabel)}" else ""} | المكان: ${mv.place.ifBlank { "—" }}"
                )
            }
        }
    }

    private fun writeSinglePilgrimReport(
        w: PdfReportWriter,
        workspace: SupervisorWorkspace,
        pilgrimId: String?,
        today: String,
        nowMins: Int,
        options: ReportOptions
    ) {
        val pilgrim = workspace.pilgrims.firstOrNull { it.id == pilgrimId } ?: workspace.pilgrims.firstOrNull()
        if (pilgrim == null) {
            w.drawParagraph("لا يوجد حاج محدد لعرض بياناته.", color = ALERT_RED)
            return
        }
        val group = workspace.groups.firstOrNull { it.id == pilgrim.groupId }
        val meds = workspace.medications.filter { it.pilgrimId == pilgrim.id }
        val slots = QafilahCopy.buildPilgrimDoseSlots(
            pilgrimId = pilgrim.id,
            meds = meds.filter { it.active }.map { com.example.model.InboxMed(it.id, it.name, it.dose, it.times, it.notes) },
            todayLogs = workspace.doseLogs.filter { it.day == today && it.pilgrimId == pilgrim.id },
            today = today,
            nowMinutes = nowMins
        )

        if (options.includeContactAndHousing) {
            w.drawSectionHeader("البيانات الشخصية والسكن")
            w.drawStripedRow(0, "الاسم والرقم المرجعي", "${pilgrim.fullName} (${pilgrim.refCode})")
            w.drawStripedRow(1, "النوع والسن", "${pilgrim.genderEnum.arabicLabel} • ${QafilahTime.toArabicDigits(pilgrim.age.toInt())} سنة")
            w.drawStripedRow(0, "المجموعة والفندق", "${group?.name ?: "بدون مجموعة"} • ${pilgrim.hotelName.ifBlank { workspace.campaign.hotelName }}")
            w.drawStripedRow(1, "الغرفة والسرير", "غرفة ${pilgrim.roomNo.ifBlank { "—" }} • سرير ${pilgrim.bedNo.ifBlank { "—" }}")
            w.drawStripedRow(0, "الجواز والتأشيرة", "${pilgrim.passportNo.ifBlank { "—" }} / ${pilgrim.visaNo.ifBlank { "—" }}")
            w.drawStripedRow(1, "الهاتف وطوارئ الأهل", "الحاج: ${pilgrim.phone.ifBlank { "—" }} | الأهل: ${pilgrim.egyptContactName} (${pilgrim.egyptContactPhone.ifBlank { "—" }})")
            w.drawStripedRow(0, "الربط الإلكتروني", "رمز الدخول: ${QafilahCopy.spacedCode(pilgrim.accessCode)} | الحالة: ${if (pilgrim.linkedUserId.isNotBlank()) "جهاز مربوط" else "غير مربوط"}")
        }

        if (options.includeGroupAndDelays) {
            w.drawSectionHeader("المجموعة والموقع والالتزام بالتحرك")
            val zoneLabel = pilgrim.effectiveZone(group).arabicLabel
            val locNote = pilgrim.effectiveLocationNote(group)
            w.drawStripedRow(
                index = 0,
                title = "الحالة مع المجموعة: ${pilgrim.delayEnum.arabicLabel} • الموقع: $zoneLabel",
                subtitle = "المجموعة: ${group?.name ?: "بدون مجموعة"}${if (locNote.isNotBlank()) " | تفاصيل الموقع: $locNote" else ""}${if (pilgrim.delayNote.isNotBlank()) " | ملاحظة التأخر: ${pilgrim.delayNote}" else ""}",
                highlightAlert = pilgrim.delayStatus == "delayed"
            )
        }

        if (options.includeMedicalDetails) {
            w.drawSectionHeader("الحالة الصحية والملاحظات الميدانية")
            w.drawStripedRow(0, "التصنيف الصحي", pilgrim.healthEnum.arabicLabel, highlightAlert = pilgrim.healthStatus == "needs_care")
            w.drawStripedRow(1, "الأمراض والتاريخ المرضي", pilgrim.conditions.ifBlank { "لا توجد أمراض مسجلة" })
            w.drawStripedRow(0, "العادات والالتزامات", "${pilgrim.habits.ifBlank { "—" }} | ${pilgrim.commitments.ifBlank { "—" }}")
            w.drawStripedRow(1, "ملاحظات المشرف", pilgrim.notes.ifBlank { "لا توجد ملاحظات" })
        }

        if (options.includeMedications) {
            w.drawSectionHeader("جدول الأدوية وجرعات اليوم (${QafilahTime.toArabicDigits(meds.size)})")
            if (slots.isEmpty()) {
                w.drawParagraph("لا توجد أدوية مفعلة مسجلة لهذا الحاج.", color = INK_MUTED)
            } else {
                slots.forEachIndexed { idx, s ->
                    val st = when (s.state) {
                        DoseSlotState.TAKEN -> "تم أخذ الجرعة"
                        DoseSlotState.DUE -> "مستحقة الآن"
                        DoseSlotState.MISSED -> "فائتة / متأخرة"
                        DoseSlotState.UPCOMING -> "قادمة"
                    }
                    w.drawStripedRow(
                        index = idx,
                        title = "${s.medName} (${s.dose}) — ${QafilahTime.formatArabic12h(s.timeLabel)}",
                        subtitle = "الحالة اليوم: $st ${if (s.notes.isNotBlank()) "| ${s.notes}" else ""}",
                        highlightAlert = s.state == DoseSlotState.MISSED
                    )
                }
            }
            val pDispenses = workspace.dispenseLogs.filter { it.pilgrimId == pilgrim.id }
            if (pDispenses.isNotEmpty()) {
                w.drawSectionHeader("سجل الأدوية المصروفة للحاج (${QafilahTime.toArabicDigits(pDispenses.size)})")
                pDispenses.forEachIndexed { idx, log ->
                    w.drawStripedRow(
                        index = idx,
                        title = "${log.medicationName} — ${QafilahTime.toArabicDigits(log.quantityDispensed.toInt())} ${log.unitEnum.arabicLabel}",
                        subtitle = "التاريخ: ${QafilahTime.formatArabicDate(log.day)}${if (log.reason.isNotBlank()) " | السبب: ${log.reason}" else ""}"
                    )
                }
            }
        }
    }

    private fun writeGroupReport(
        w: PdfReportWriter,
        workspace: SupervisorWorkspace,
        groupId: String?,
        options: ReportOptions
    ) {
        val group = workspace.groups.firstOrNull { it.id == groupId } ?: workspace.groups.firstOrNull()
        if (group == null) {
            w.drawParagraph("لا توجد مجموعة محددة.", color = ALERT_RED)
            return
        }
        val members = workspace.pilgrims.filter { it.groupId == group.id }
        val groupMoves = workspace.movements.filter { it.groupId.isBlank() || it.groupId == group.id }

        w.drawSectionHeader("بيانات المجموعة: ${group.name}")
        w.drawStatStrip(
            listOf(
                "عدد الأعضاء" to QafilahTime.toArabicDigits(members.size),
                "رعاية خاصة" to QafilahTime.toArabicDigits(members.count { it.healthStatus == "needs_care" }),
                "متأخرون" to QafilahTime.toArabicDigits(members.count { it.delayStatus == "delayed" }),
                "فوق ٦٠ سنة" to QafilahTime.toArabicDigits(members.count { it.age >= 60 })
            )
        )
        w.drawParagraph("نقطة التجمع: ${group.meetingPoint.ifBlank { "لوبي الفندق" }} | موعد العمرة: ${
            if (group.umrahDate.isNotBlank()) "${QafilahTime.formatArabicDate(group.umrahDate)} ${QafilahTime.formatArabic12h(group.umrahTime)}" else "غير محدد"
        }")
        if (group.notes.isNotBlank()) {
            w.drawParagraph("ملاحظات المجموعة: ${group.notes}", color = INK_MUTED)
        }

        w.drawSectionHeader("قائمة حجاج المجموعة (${QafilahTime.toArabicDigits(members.size)})")
        if (members.isEmpty()) {
            w.drawParagraph("لا يوجد حجاج مضافون لهذه المجموعة.", color = INK_MUTED)
        } else {
            members.forEachIndexed { idx, p ->
                val medCount = workspace.medications.count { it.pilgrimId == p.id && it.active }
                val infoParts = buildList {
                    if (options.includeContactAndHousing) add("غرفة ${p.roomNo.ifBlank { "—" }} | هاتف: ${p.phone.ifBlank { "—" }}")
                    add("السن: ${QafilahTime.toArabicDigits(p.age.toInt())}")
                    if (options.includeMedications) add("أدوية: ${QafilahTime.toArabicDigits(medCount)}")
                    if (options.includeGroupAndDelays && p.delayStatus == "delayed") add("متأخر عن المجموعة")
                }.joinToString(" | ")
                val healthLabel = if (options.includeMedicalDetails) " — ${p.healthEnum.arabicLabel}" else ""
                w.drawStripedRow(
                    index = idx,
                    title = "${p.fullName} (${p.refCode})$healthLabel",
                    subtitle = infoParts,
                    highlightAlert = p.healthStatus == "needs_care" || p.delayStatus == "delayed"
                )
            }
        }

        w.drawSectionHeader("تحركات المجموعة (${QafilahTime.toArabicDigits(groupMoves.size)})")
        groupMoves.forEachIndexed { idx, mv ->
            w.drawStripedRow(
                index = idx,
                title = mv.title,
                subtitle = "${QafilahTime.formatArabicDate(mv.day)} ${if (mv.timeLabel.isNotBlank()) "• ${QafilahTime.formatArabic12h(mv.timeLabel)}" else ""} | ${mv.place}"
            )
        }
    }

    private fun writeDosesReport(w: PdfReportWriter, workspace: SupervisorWorkspace, today: String, nowMins: Int) {
        val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
        val missed = slots.filter { it.state == DoseSlotState.MISSED }
        val due = slots.filter { it.state == DoseSlotState.DUE }
        val taken = slots.filter { it.state == DoseSlotState.TAKEN }
        val upcoming = slots.filter { it.state == DoseSlotState.UPCOMING }
        val lowInvCount = workspace.medInventory.count { it.isOutOfStock || it.isLowStock }

        w.drawSectionHeader("أولاً: ملخص الالتزام الدوائي وصيدلية القافلة")
        w.drawStatStrip(
            listOf(
                "جرعات اليوم" to QafilahTime.toArabicDigits(slots.size),
                "فائتة / مستحقة" to QafilahTime.toArabicDigits(missed.size + due.size),
                "أصناف المخزون" to QafilahTime.toArabicDigits(workspace.medInventory.size),
                "نواقص / صرف" to "${QafilahTime.toArabicDigits(lowInvCount)} / ${QafilahTime.toArabicDigits(workspace.dispenseLogs.size)}"
            )
        )

        if (missed.isNotEmpty()) {
            w.drawSectionHeader("الجرعات الفائتة والمتأخرة (${QafilahTime.toArabicDigits(missed.size)})")
            missed.forEachIndexed { idx, s ->
                w.drawStripedRow(
                    index = idx,
                    title = "${s.pilgrimName} — ${s.medName} (${s.dose})",
                    subtitle = "الموعد: ${QafilahTime.formatArabic12h(s.timeLabel)} (${QafilahTime.formatRelativeMinutes(s.minutesDelta)}) | غرفة ${s.roomNo.ifBlank { "—" }} | ${s.pilgrimPhone.ifBlank { "—" }}",
                    highlightAlert = true
                )
            }
        }

        if (due.isNotEmpty()) {
            w.drawSectionHeader("الجرعات المستحقة الآن (${QafilahTime.toArabicDigits(due.size)})")
            due.forEachIndexed { idx, s ->
                w.drawStripedRow(
                    index = idx,
                    title = "${s.pilgrimName} — ${s.medName} (${s.dose})",
                    subtitle = "الموعد: ${QafilahTime.formatArabic12h(s.timeLabel)} | غرفة ${s.roomNo.ifBlank { "—" }} | ${s.pilgrimPhone.ifBlank { "—" }}"
                )
            }
        }

        if (taken.isNotEmpty()) {
            w.drawSectionHeader("الجرعات المؤكدة اليوم (${QafilahTime.toArabicDigits(taken.size)})")
            taken.forEachIndexed { idx, s ->
                val by = if (s.log?.confirmedBy == "pilgrim") "بواسطة الحاج" else "بواسطة المشرف"
                w.drawStripedRow(
                    index = idx,
                    title = "${s.pilgrimName} — ${s.medName}",
                    subtitle = "الموعد: ${QafilahTime.formatArabic12h(s.timeLabel)} • تم التأكيد ($by)"
                )
            }
        }

        if (upcoming.isNotEmpty()) {
            w.drawSectionHeader("الجرعات القادمة (${QafilahTime.toArabicDigits(upcoming.size)})")
            upcoming.take(25).forEachIndexed { idx, s ->
                w.drawStripedRow(
                    index = idx,
                    title = "${s.pilgrimName} — ${s.medName}",
                    subtitle = "الموعد: ${QafilahTime.formatArabic12h(s.timeLabel)} (${QafilahTime.formatRelativeMinutes(s.minutesDelta)})"
                )
            }
        }

        w.drawSectionHeader("ثانياً: جرد مخزون صيدلية القافلة (${QafilahTime.toArabicDigits(workspace.medInventory.size)} صنف)")
        if (workspace.medInventory.isEmpty()) {
            w.drawParagraph("لا توجد أصناف مسجلة في مخزون الصيدلية حالياً.", color = INK_MUTED)
        } else {
            workspace.medInventory.forEachIndexed { idx, inv ->
                val statusLabel = when {
                    inv.isOutOfStock -> "نفد الرصيد"
                    inv.isLowStock -> "مخزون منخفض"
                    else -> "متوفر"
                }
                w.drawStripedRow(
                    index = idx,
                    title = "${inv.name}${if (inv.strength.isNotBlank()) " (${inv.strength})" else ""} — ${QafilahTime.toArabicDigits(inv.quantity.toInt())} ${inv.unitEnum.arabicLabel} [$statusLabel]",
                    subtitle = "التصنيف: ${inv.categoryEnum.arabicLabel} | الحد الأدنى: ${QafilahTime.toArabicDigits(inv.lowThreshold.toInt())}${if (inv.expiryDate.isNotBlank()) " | الصلاحية: ${inv.expiryDate}" else ""}${if (inv.notes.isNotBlank()) "\n${inv.notes}" else ""}",
                    highlightAlert = inv.isOutOfStock || inv.isLowStock
                )
            }
        }

        w.drawSectionHeader("ثالثاً: سجل صرف الأدوية للحجاج (${QafilahTime.toArabicDigits(workspace.dispenseLogs.size)})")
        if (workspace.dispenseLogs.isEmpty()) {
            w.drawParagraph("لم يتم تسجيل عمليات صرف من الصيدلية بعد.", color = INK_MUTED)
        } else {
            workspace.dispenseLogs.take(40).forEachIndexed { idx, log ->
                w.drawStripedRow(
                    index = idx,
                    title = "${log.medicationName} — ${QafilahTime.toArabicDigits(log.quantityDispensed.toInt())} ${log.unitEnum.arabicLabel} ← ${log.pilgrimName}",
                    subtitle = "التاريخ: ${QafilahTime.formatArabicDate(log.day)}${if (log.reason.isNotBlank()) " | السبب: ${log.reason}" else ""}"
                )
            }
        }
    }

    private fun writeRitualsReport(w: PdfReportWriter, workspace: SupervisorWorkspace) {
        val progressMap = workspace.ritualSteps.associateBy { it.stepKey }
        val completedCount = QafilahCopy.HAJJ_RITUALS_GUIDE.count { progressMap[it.key]?.completed == true }

        w.drawSectionHeader("متابعة إنجاز مناسك حج التمتع (${QafilahTime.toArabicDigits(completedCount)} من ${QafilahTime.toArabicDigits(QafilahCopy.HAJJ_RITUALS_GUIDE.size)})")
        QafilahCopy.HAJJ_RITUALS_GUIDE.forEachIndexed { idx, step ->
            val st = progressMap[step.key]
            val done = st?.completed == true
            val statusStr = if (done) "✓ مكتمل" else "قيد الانتظار"
            val notePart = if (!st?.notes.isNullOrBlank()) "\nملاحظة المشرف: ${st?.notes}" else ""
            w.drawStripedRow(
                index = idx,
                title = "${step.title} [${step.ruling}] — $statusStr",
                subtitle = "${step.stageTitle} • التوقيت: ${step.timing}$notePart"
            )
        }

        w.drawSectionHeader("جدول التحركات الميدانية (${QafilahTime.toArabicDigits(workspace.movements.size)})")
        if (workspace.movements.isEmpty()) {
            w.drawParagraph("لا توجد تحركات مسجلة.", color = INK_MUTED)
        } else {
            val groupMap = workspace.groups.associateBy { it.id }
            workspace.movements.forEachIndexed { idx, mv ->
                val scope = if (mv.groupId.isBlank()) "كل القافلة" else (groupMap[mv.groupId]?.name ?: "مجموعة")
                w.drawStripedRow(
                    index = idx,
                    title = "${mv.title} ($scope)",
                    subtitle = "${QafilahTime.formatArabicDate(mv.day)} ${if (mv.timeLabel.isNotBlank()) "• ${QafilahTime.formatArabic12h(mv.timeLabel)}" else ""} | ${mv.place}"
                )
            }
        }
    }

    private fun writeInstructionsReport(w: PdfReportWriter, workspace: SupervisorWorkspace) {
        val groupMap = workspace.groups.associateBy { it.id }
        val pilgrimMap = workspace.pilgrims.associateBy { it.id }

        w.drawSectionHeader("سجل التعليمات والتعميمات (${QafilahTime.toArabicDigits(workspace.instructions.size)})")
        if (workspace.instructions.isEmpty()) {
            w.drawParagraph("لم يتم إرسال تعليمات بعد.", color = INK_MUTED)
        } else {
            workspace.instructions.forEachIndexed { idx, ins ->
                val targetName = when (ins.targetType) {
                    "group" -> groupMap[ins.targetId]?.name ?: "مجموعة"
                    "pilgrim" -> pilgrimMap[ins.targetId]?.fullName ?: "حاج"
                    else -> "جميع الحجاج"
                }
                val targetCount = when (ins.targetType) {
                    "group" -> workspace.pilgrims.count { it.groupId == ins.targetId }
                    "pilgrim" -> 1
                    else -> workspace.pilgrims.size
                }
                val readCount = workspace.instructionReads.count { it.instructionId == ins.id }
                val urgentTag = if (ins.urgent) " [عاجل]" else ""
                w.drawStripedRow(
                    index = idx,
                    title = "إلى: $targetName$urgentTag — قرأها ${QafilahTime.toArabicDigits(readCount)} من ${QafilahTime.toArabicDigits(targetCount)}",
                    subtitle = ins.body,
                    highlightAlert = ins.urgent
                )
            }
        }
    }

    private class PdfReportWriter(
        private val headingTypeface: Typeface,
        private val bodyTypeface: Typeface
    ) {
        val document = PdfDocument()
        private var pageCount = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY: Float = TOP_MARGIN

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        init {
            startNewPage()
        }

        private fun finishCurrentPageWithFooter() {
            val page = currentPage ?: return
            val c = page.canvas
            fillPaint.color = BEIGE_BORDER
            c.drawRect(MARGIN_X, 804f, PAGE_WIDTH - MARGIN_X, 805f, fillPaint)
            val footerText = "تطبيق قافلة — تقرير عربي منسق • صفحة ${QafilahTime.toArabicDigits(pageCount)}"
            val layout = buildRtlLayout(footerText, makeTextPaint(8.5f, INK_MUTED), CONTENT_WIDTH.toInt())
            c.save()
            c.translate(MARGIN_X, 810f)
            layout.draw(c)
            c.restore()
            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun startNewPage() {
            finishCurrentPageWithFooter()
            pageCount += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageCount).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas.apply {
                drawColor(Color.WHITE)
                fillPaint.color = EMERALD
                drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 8f, fillPaint)
            }
            cursorY = TOP_MARGIN
        }

        private fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > BOTTOM_LIMIT) {
                startNewPage()
            }
        }

        private fun makeTextPaint(sizeSp: Float, color: Int, bold: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizeSp
                this.color = color
                typeface = if (bold) headingTypeface else bodyTypeface
            }

        private fun buildRtlLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(2f, 1.15f)
                .setIncludePad(false)
                .build()

        fun drawCoverHeader(campaignTitle: String, reportHeading: String, metaLine: String) {
            val c = canvas ?: return
            val boxTop = cursorY
            val titleLayout = buildRtlLayout(reportHeading, makeTextPaint(16f, Color.WHITE, bold = true), (CONTENT_WIDTH - 28f).toInt())
            val subLayout = buildRtlLayout("$campaignTitle\n$metaLine", makeTextPaint(10f, Color.parseColor("#E6F3ED")), (CONTENT_WIDTH - 28f).toInt())
            val totalHeight = 26f + titleLayout.height + subLayout.height + 14f

            fillPaint.color = EMERALD
            c.drawRoundRect(RectF(MARGIN_X, boxTop, PAGE_WIDTH - MARGIN_X, boxTop + totalHeight), 12f, 12f, fillPaint)

            fillPaint.color = Color.parseColor("#D8C9A6")
            c.drawRect(MARGIN_X + 12f, boxTop + totalHeight - 5f, PAGE_WIDTH - MARGIN_X - 12f, boxTop + totalHeight - 2f, fillPaint)

            c.save()
            c.translate(MARGIN_X + 14f, boxTop + 14f)
            titleLayout.draw(c)
            c.translate(0f, titleLayout.height + 6f)
            subLayout.draw(c)
            c.restore()

            cursorY = boxTop + totalHeight + 16f
        }

        fun drawSectionHeader(title: String) {
            val layout = buildRtlLayout(title, makeTextPaint(13f, EMERALD_DARK, bold = true), (CONTENT_WIDTH - 20f).toInt())
            val h = layout.height + 14f
            ensureSpace(h + 24f)
            val c = canvas ?: return

            fillPaint.color = EMERALD_SOFT
            c.drawRoundRect(RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + h), 8f, 8f, fillPaint)
            fillPaint.color = EMERALD
            c.drawRect(PAGE_WIDTH - MARGIN_X - 5f, cursorY + 3f, PAGE_WIDTH - MARGIN_X, cursorY + h - 3f, fillPaint)

            c.save()
            c.translate(MARGIN_X + 8f, cursorY + 7f)
            layout.draw(c)
            c.restore()
            cursorY += h + 8f
        }

        fun drawStatStrip(stats: List<Pair<String, String>>) {
            ensureSpace(58f)
            val c = canvas ?: return
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * (stats.size - 1)) / stats.size
            val top = cursorY
            val bottom = top + 52f

            stats.forEachIndexed { idx, (label, value) ->
                val left = MARGIN_X + idx * (cardW + gap)
                val rect = RectF(left, top, left + cardW, bottom)
                fillPaint.color = BEIGE_BG
                c.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = BEIGE_BORDER
                c.drawRoundRect(rect, 8f, 8f, strokePaint)

                val valLayout = buildRtlLayout(value, makeTextPaint(15f, EMERALD, bold = true), (cardW - 12f).toInt())
                val lblLayout = buildRtlLayout(label, makeTextPaint(9.5f, INK_MUTED), (cardW - 12f).toInt())
                c.save()
                c.translate(left + 6f, top + 8f)
                valLayout.draw(c)
                c.translate(0f, valLayout.height + 2f)
                lblLayout.draw(c)
                c.restore()
            }
            cursorY = bottom + 10f
        }

        fun drawParagraph(text: String, color: Int = INK_DARK) {
            val layout = buildRtlLayout(text, makeTextPaint(10.5f, color), CONTENT_WIDTH.toInt())
            ensureSpace(layout.height + 8f)
            val c = canvas ?: return
            c.save()
            c.translate(MARGIN_X, cursorY)
            layout.draw(c)
            c.restore()
            cursorY += layout.height + 8f
        }

        fun drawStripedRow(index: Int, title: String, subtitle: String, highlightAlert: Boolean = false) {
            val titleLayout = buildRtlLayout(
                title,
                makeTextPaint(10.5f, if (highlightAlert) ALERT_RED else INK_DARK, bold = true),
                (CONTENT_WIDTH - 20f).toInt()
            )
            val subLayout = buildRtlLayout(
                subtitle,
                makeTextPaint(9.5f, INK_MUTED),
                (CONTENT_WIDTH - 20f).toInt()
            )
            val h = titleLayout.height + subLayout.height + 14f
            ensureSpace(h + 4f)
            val c = canvas ?: return

            val rect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + h)
            fillPaint.color = when {
                highlightAlert -> ALERT_SOFT
                index % 2 == 0 -> BEIGE_BG
                else -> Color.WHITE
            }
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            strokePaint.color = if (highlightAlert) Color.parseColor("#E6B8B5") else BEIGE_BORDER
            c.drawRoundRect(rect, 6f, 6f, strokePaint)

            c.save()
            c.translate(MARGIN_X + 10f, cursorY + 6f)
            titleLayout.draw(c)
            c.translate(0f, titleLayout.height + 2f)
            subLayout.draw(c)
            c.restore()

            cursorY += h + 5f
        }

        fun finishDocument() {
            finishCurrentPageWithFooter()
        }
    }
}
