package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.Project
import com.example.model.ProjectReport
import com.example.model.ReportType
import com.example.model.formatDeviation
import com.example.model.formatRupiah
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun buildWhatsAppOwnerSummary(project: Project?, report: ProjectReport): String {
        val contractor = project?.contractorName?.ifBlank { "Kontraktor" } ?: "Kontraktor"
        val location = project?.location?.ifBlank { "-" } ?: "-"
        val contractLine = if (project != null && project.contractValue > 0L) {
            "\n• Nilai Kontrak: ${formatRupiah(project.contractValue)}"
        } else {
            ""
        }

        return buildString {
            appendLine("*${report.typeEnum.label.uppercase()} PROYEK*")
            appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            appendLine("📌 *Proyek:* ${report.projectName}")
            appendLine("👤 *Kepada Yth. Owner:* ${report.clientName}")
            appendLine("🏗️ *Kontraktor:* $contractor")
            appendLine("📍 *Lokasi:* $location$contractLine")
            appendLine("🗓️ *Periode:* ${report.periodLabel} (${report.reportDate})")
            appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            appendLine()
            appendLine("*1. RINGKASAN PROGRES*")
            appendLine("• Realisasi Kumulatif: *${report.progressPercent}%*")
            appendLine("• Target Rencana: ${report.plannedPercent}% (Deviasi: ${formatDeviation(report.deviationPercent)})")
            if (report.typeEnum == ReportType.DAILY) {
                appendLine("• Kondisi Cuaca: ${report.weatherEnum.label}")
            }
            appendLine("• Tenaga Kerja: ${report.workerCount} orang")
            appendLine("• Realisasi Biaya Periode: ${formatRupiah(report.costSpent)}")
            appendLine()
            appendLine("*2. PEKERJAAN DILAKSANAKAN*")
            appendLine(report.workSummary)
            appendLine()
            if (report.materialsNote.isNotBlank()) {
                appendLine("*3. MATERIAL & LOGISTIK*")
                appendLine(report.materialsNote)
                appendLine()
            }
            if (report.issuesNote.isNotBlank()) {
                appendLine("*4. KENDALA & TINDAK LANJUT*")
                appendLine(report.issuesNote)
                appendLine()
            }
            if (report.safetyNote.isNotBlank()) {
                appendLine("*5. K3 & KESELAMATAN KERJA*")
                appendLine(report.safetyNote)
                appendLine()
            }
            if (report.nextPlan.isNotBlank()) {
                appendLine("*6. RENCANA PERIODE BERIKUTNYA*")
                appendLine(report.nextPlan)
                appendLine()
            }
            appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            appendLine("_Dikirim melalui LaporPro • Status: ${report.statusEnum.label}_")
        }.trim()
    }

    fun buildProjectRecapText(project: Project, reports: List<ProjectReport>): String {
        val totalCost = reports.sumOf { it.costSpent }
        return buildString {
            appendLine("*REKAPITULASI LAPORAN PROYEK*")
            appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            appendLine("📌 *${project.name}*")
            appendLine("👤 Owner: ${project.clientName}")
            appendLine("🏗️ Kontraktor: ${project.contractorName}")
            appendLine("📍 Lokasi: ${project.location}")
            appendLine("💰 Nilai Kontrak: ${formatRupiah(project.contractValue)}")
            appendLine("📊 Progres Saat Ini: *${project.overallProgress}%* (Target: ${project.plannedProgress}%)")
            appendLine("🧾 Total Realisasi Tercatat: ${formatRupiah(totalCost)}")
            appendLine("🗂️ Jumlah Laporan: ${project.dailyCount} Harian • ${project.weeklyCount} Mingguan • ${project.monthlyCount} Bulanan")
            appendLine()
            if (reports.isNotEmpty()) {
                appendLine("*5 LAPORAN TERBARU:*")
                reports.take(5).forEachIndexed { idx, r ->
                    appendLine("${idx + 1}. [${r.typeEnum.shortLabel}] ${r.periodLabel} — ${r.progressPercent}% (${r.statusEnum.label})")
                }
            }
            appendLine("━━━━━━━━━━━━━━━━━━━━━━")
            append("_Dibuat dengan LaporPro_")
        }.trim()
    }

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan ke Owner"))
    }

    fun exportAndSharePdf(
        context: Context,
        project: Project?,
        report: ProjectReport
    ): Result<Unit> {
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeDate = report.reportDate.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "LaporPro_${report.typeEnum.shortLabel}_$safeDate.pdf"
            val pdfFile = File(reportsDir, fileName)

            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val contentWidth = (pageWidth - margin * 2).toInt()

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            val navyPaint = Paint().apply { color = Color.parseColor("#1B3B5A") }
            val amberPaint = Paint().apply { color = Color.parseColor("#D9682B") }
            val softBgPaint = Paint().apply { color = Color.parseColor("#F4F3EE") }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#D8D4CA")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val barTrackPaint = Paint().apply { color = Color.parseColor("#E3E0D8") }
            val barFillPaint = Paint().apply { color = Color.parseColor("#1E7A56") }

            val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6E4F0")
                textSize = 10.5f
            }
            val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B3B5A")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#18222D")
                textSize = 10.5f
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5A6775")
                textSize = 9.5f
            }

            // Top Banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, navyPaint)
            canvas.drawRect(0f, 84f, pageWidth.toFloat(), 88f, amberPaint)
            canvas.drawText(report.typeEnum.label.uppercase(), margin, 36f, headerTitlePaint)
            canvas.drawText(
                "${report.projectName}  •  ${report.periodLabel}",
                margin,
                56f,
                headerSubPaint
            )
            canvas.drawText(
                "Status: ${report.statusEnum.label}  |  Tanggal: ${report.reportDate}",
                margin,
                72f,
                headerSubPaint
            )

            var y = 108f

            // Metadata Card
            val contractorName = project?.contractorName?.ifBlank { "Kontraktor" } ?: "Kontraktor"
            val location = project?.location?.ifBlank { "-" } ?: "-"
            val metaRect = RectF(margin, y, pageWidth - margin, y + 86f)
            canvas.drawRoundRect(metaRect, 8f, 8f, softBgPaint)
            canvas.drawRoundRect(metaRect, 8f, 8f, borderPaint)

            canvas.drawText("Owner / Pemberi Tugas: ${report.clientName}", margin + 12f, y + 20f, bodyPaint)
            canvas.drawText("Kontraktor Pelaksana: $contractorName", margin + 12f, y + 38f, bodyPaint)
            canvas.drawText("Lokasi Proyek: $location", margin + 12f, y + 56f, bodyPaint)
            val contractStr = if (project != null && project.contractValue > 0L) {
                "Nilai Kontrak: ${formatRupiah(project.contractValue)}"
            } else {
                "Periode Laporan: ${report.periodLabel}"
            }
            canvas.drawText(contractStr, margin + 12f, y + 74f, mutedPaint)

            y += 104f

            // KPI Metrics Box
            val kpiRect = RectF(margin, y, pageWidth - margin, y + 78f)
            canvas.drawRoundRect(kpiRect, 8f, 8f, borderPaint)
            canvas.drawText("Progres Aktual: ${report.progressPercent}%", margin + 12f, y + 20f, sectionTitlePaint)
            canvas.drawText(
                "Target Rencana: ${report.plannedPercent}%   |   Deviasi: ${formatDeviation(report.deviationPercent)}",
                margin + 170f,
                y + 20f,
                bodyPaint
            )

            val trackRect = RectF(margin + 12f, y + 30f, pageWidth - margin - 12f, y + 40f)
            canvas.drawRoundRect(trackRect, 5f, 5f, barTrackPaint)
            val fillWidth = (trackRect.width() * (report.progressPercent.coerceIn(0L, 100L) / 100f))
            if (fillWidth > 0f) {
                val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillWidth, trackRect.bottom)
                canvas.drawRoundRect(fillRect, 5f, 5f, barFillPaint)
            }

            val weatherText = if (report.typeEnum == ReportType.DAILY) "Cuaca: ${report.weatherEnum.label}  |  " else ""
            canvas.drawText(
                "${weatherText}Tenaga Kerja: ${report.workerCount} org  |  Biaya Periode: ${formatRupiah(report.costSpent)}",
                margin + 12f,
                y + 62f,
                bodyPaint
            )

            y += 98f

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 60f) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawSection(title: String, content: String) {
                val clean = content.ifBlank { "-" }
                val layout = StaticLayout.Builder.obtain(
                    clean, 0, clean.length, bodyPaint, contentWidth
                )
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .build()

                ensureSpace(28f + layout.height)
                canvas.drawText(title, margin, y, sectionTitlePaint)
                y += 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
                y += 10f
                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 18f
            }

            drawSection("1. PEKERJAAN DILAKSANAKAN", report.workSummary)
            drawSection("2. MATERIAL & LOGISTIK", report.materialsNote)
            drawSection("3. KENDALA & CATATAN LAPANGAN", report.issuesNote)
            drawSection("4. K3 & KESELAMATAN KERJA", report.safetyNote)
            drawSection("5. RENCANA KERJA BERIKUTNYA", report.nextPlan)

            ensureSpace(80f)
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 20f
            canvas.drawText("Disiapkan oleh Kontraktor,", margin, y, mutedPaint)
            canvas.drawText("Diterima oleh Owner,", pageWidth - margin - 140f, y, mutedPaint)
            y += 38f
            canvas.drawText(contractorName, margin, y, sectionTitlePaint)
            canvas.drawText(report.clientName, pageWidth - margin - 140f, y, sectionTitlePaint)

            document.finishPage(page)
            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${report.typeEnum.label} - ${report.projectName}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Terlampir ${report.typeEnum.label} untuk proyek ${report.projectName} (${report.periodLabel})."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Bagikan PDF Laporan"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
