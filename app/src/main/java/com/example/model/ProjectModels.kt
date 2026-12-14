package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProjectStatus(val label: String) {
    ACTIVE("Berjalan"),
    DELAYED("Terlambat"),
    COMPLETED("Selesai");

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ReportType(val label: String, val shortLabel: String) {
    DAILY("Laporan Harian", "Harian"),
    WEEKLY("Laporan Mingguan", "Mingguan"),
    MONTHLY("Laporan Bulanan", "Bulanan");

    companion object {
        fun fromRaw(raw: String): ReportType =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class WeatherCondition(val label: String) {
    CERAH("Cerah"),
    BERAWAN("Berawan"),
    HUJAN_RINGAN("Hujan Ringan"),
    HUJAN_DERAS("Hujan Deras"),
    TIDAK_ADA("Rekap Periode");

    companion object {
        fun fromRaw(raw: String): WeatherCondition =
            entries.firstOrNull { it.name == raw } ?: CERAH
    }
}

enum class ReportStatus(val label: String) {
    DRAFT("Draf"),
    SENT("Terkirim ke Owner");

    companion object {
        fun fromRaw(raw: String): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contractorName: String = "",
    val name: String = "",
    val clientName: String = "",
    val ownerEmail: String = "",
    val location: String = "",
    val contractValue: Long = 0L,
    val overallProgress: Long = 0L,
    val plannedProgress: Long = 0L,
    val status: String = ProjectStatus.ACTIVE.name,
    val startDate: String = "",
    val targetEndDate: String = "",
    val dailyCount: Long = 0L,
    val weeklyCount: Long = 0L,
    val monthlyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ProjectStatus get() = ProjectStatus.fromRaw(status)
    val totalReportCount: Long get() = dailyCount + weeklyCount + monthlyCount
    val deviationPercent: Long get() = overallProgress - plannedProgress
}

@Keep
@IgnoreExtraProperties
data class ProjectReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerEmail: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val clientName: String = "",
    val reportType: String = ReportType.DAILY.name,
    val periodLabel: String = "",
    val reportDate: String = "",
    val weather: String = WeatherCondition.CERAH.name,
    val workerCount: Long = 0L,
    val progressPercent: Long = 0L,
    val plannedPercent: Long = 0L,
    val costSpent: Long = 0L,
    val workSummary: String = "",
    val materialsNote: String = "",
    val issuesNote: String = "",
    val nextPlan: String = "",
    val safetyNote: String = "",
    val status: String = ReportStatus.DRAFT.name,
    val localPhotoUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: ReportType get() = ReportType.fromRaw(reportType)
    val weatherEnum: WeatherCondition get() = WeatherCondition.fromRaw(weather)
    val statusEnum: ReportStatus get() = ReportStatus.fromRaw(status)
    val deviationPercent: Long get() = progressPercent - plannedPercent
}

fun formatRupiah(amount: Long): String {
    val localeId = Locale("in", "ID")
    val formatter = NumberFormat.getNumberInstance(localeId)
    return "Rp ${formatter.format(amount)}"
}

fun formatDeviation(deviation: Long): String = when {
    deviation > 0 -> "+$deviation%"
    deviation < 0 -> "$deviation%"
    else -> "0% (Sesuai)"
}

fun currentIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun currentDisplayDate(): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale("in", "ID"))
    return sdf.format(Date())
}

fun currentMonthYear(): String {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale("in", "ID"))
    return sdf.format(Date())
}
