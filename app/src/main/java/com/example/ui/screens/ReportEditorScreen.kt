package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.Project
import com.example.model.ProjectReport
import com.example.model.ReportStatus
import com.example.model.ReportType
import com.example.model.WeatherCondition
import com.example.model.currentDisplayDate
import com.example.model.currentIsoDate
import com.example.model.currentMonthYear
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportEditorScreen(
    project: Project,
    initialType: ReportType,
    editingReport: ProjectReport?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        reportType: ReportType,
        periodLabel: String,
        reportDate: String,
        weather: WeatherCondition,
        workerCount: Long,
        progressPercent: Long,
        plannedPercent: Long,
        costSpent: Long,
        workSummary: String,
        materialsNote: String,
        issuesNote: String,
        nextPlan: String,
        safetyNote: String,
        status: ReportStatus,
        localPhotoUri: String?
    ) -> Unit
) {
    var reportType by remember {
        mutableStateOf(editingReport?.typeEnum ?: initialType)
    }

    fun suggestedPeriodLabel(type: ReportType): String = when (type) {
        ReportType.DAILY -> "Harian • ${currentDisplayDate()}"
        ReportType.WEEKLY -> "Minggu ke-${project.weeklyCount + 1} (${currentDisplayDate()})"
        ReportType.MONTHLY -> "Bulan ${currentMonthYear()}"
    }

    var periodLabel by remember {
        mutableStateOf(editingReport?.periodLabel ?: suggestedPeriodLabel(initialType))
    }
    var reportDate by remember {
        mutableStateOf(editingReport?.reportDate ?: currentIsoDate())
    }
    var weather by remember {
        mutableStateOf(
            editingReport?.weatherEnum
                ?: if (initialType == ReportType.DAILY) WeatherCondition.CERAH else WeatherCondition.TIDAK_ADA
        )
    }
    var workerCountText by remember {
        mutableStateOf(editingReport?.workerCount?.toString() ?: "8")
    }
    var costSpentText by remember {
        mutableStateOf(editingReport?.costSpent?.takeIf { it > 0 }?.toString() ?: "")
    }
    var progressPercent by remember {
        mutableFloatStateOf((editingReport?.progressPercent ?: project.overallProgress).toFloat())
    }
    var plannedPercent by remember {
        mutableFloatStateOf((editingReport?.plannedPercent ?: project.plannedProgress).toFloat())
    }
    var workSummary by remember { mutableStateOf(editingReport?.workSummary ?: "") }
    var materialsNote by remember { mutableStateOf(editingReport?.materialsNote ?: "") }
    var issuesNote by remember { mutableStateOf(editingReport?.issuesNote ?: "") }
    var safetyNote by remember { mutableStateOf(editingReport?.safetyNote ?: "") }
    var nextPlan by remember { mutableStateOf(editingReport?.nextPlan ?: "") }
    var localPhotoUri by remember { mutableStateOf(editingReport?.localPhotoUri) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            localPhotoUri = uri.toString()
        }
    }

    fun submit(targetStatus: ReportStatus) {
        val cleanPeriod = periodLabel.trim()
        val cleanWork = workSummary.trim()
        if (cleanPeriod.length < 2) {
            validationError = "Periode laporan minimal 2 karakter."
            return
        }
        if (cleanWork.length < 2) {
            validationError = "Uraian pekerjaan yang dilaksanakan wajib diisi."
            return
        }
        validationError = null
        val workers = workerCountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
        val cost = costSpentText.filter { it.isDigit() }.toLongOrNull() ?: 0L
        onSave(
            reportType,
            cleanPeriod,
            reportDate.trim().ifBlank { currentIsoDate() },
            if (reportType == ReportType.DAILY) weather else WeatherCondition.TIDAK_ADA,
            workers,
            progressPercent.toLong(),
            plannedPercent.toLong(),
            cost,
            cleanWork,
            materialsNote.trim(),
            issuesNote.trim(),
            nextPlan.trim(),
            safetyNote.trim(),
            targetStatus,
            localPhotoUri
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (editingReport == null) "Buat Laporan Baru" else "Edit Draf Laporan")
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("report_editor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { submit(ReportStatus.DRAFT) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_draft_report_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.save_draft))
                        }
                        Button(
                            onClick = { submit(ReportStatus.SENT) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("send_final_report_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onTertiary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan & Kirim")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (editingReport == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Jenis Laporan", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ReportType.entries.forEachIndexed { idx, type ->
                                SegmentedButton(
                                    selected = reportType == type,
                                    onClick = {
                                        reportType = type
                                        periodLabel = suggestedPeriodLabel(type)
                                        if (type == ReportType.DAILY && weather == WeatherCondition.TIDAK_ADA) {
                                            weather = WeatherCondition.CERAH
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ReportType.entries.size)
                                ) {
                                    Text(type.shortLabel)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = periodLabel,
                        onValueChange = { periodLabel = it },
                        label = { Text("Periode Laporan *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("report_period_input")
                    )
                    OutlinedTextField(
                        value = reportDate,
                        onValueChange = { reportDate = it },
                        label = { Text("Tanggal") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (reportType == ReportType.DAILY) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Cuaca di Lokasi", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                WeatherCondition.CERAH,
                                WeatherCondition.BERAWAN,
                                WeatherCondition.HUJAN_RINGAN,
                                WeatherCondition.HUJAN_DERAS
                            ).forEach { w ->
                                FilterChip(
                                    selected = weather == w,
                                    onClick = { weather = w },
                                    label = { Text(w.label) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = workerCountText,
                        onValueChange = { workerCountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Tenaga Kerja (org)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costSpentText,
                        onValueChange = { costSpentText = it.filter { c -> c.isDigit() } },
                        label = { Text("Biaya Periode (Rp)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Progres Kumulatif Aktual", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${progressPercent.toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Slider(
                            value = progressPercent,
                            onValueChange = { progressPercent = it },
                            valueRange = 0f..100f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Target Rencana", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${plannedPercent.toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = plannedPercent,
                            onValueChange = { plannedPercent = it },
                            valueRange = 0f..100f
                        )
                    }
                }

                OutlinedTextField(
                    value = workSummary,
                    onValueChange = { workSummary = it },
                    label = {
                        Text(
                            when (reportType) {
                                ReportType.DAILY -> "Pekerjaan Dilaksanakan Hari Ini *"
                                ReportType.WEEKLY -> "Ringkasan Pencapaian Minggu Ini *"
                                ReportType.MONTHLY -> "Ringkasan Eksekutif & Milestone Bulan Ini *"
                            }
                        )
                    },
                    placeholder = { Text("Uraikan item pekerjaan, volume, atau area yang dikerjakan...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_work_summary_input")
                )

                OutlinedTextField(
                    value = materialsNote,
                    onValueChange = { materialsNote = it },
                    label = { Text("Material Masuk / Terpakai") },
                    placeholder = { Text("Misal: Semen 50 sak, besi 13mm 30 batang, pasir 1 rit") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = issuesNote,
                    onValueChange = { issuesNote = it },
                    label = { Text("Kendala & Tindak Lanjut") },
                    placeholder = { Text("Misal: Hujan sore hari, pengecoran dialihkan ke pekerjaan interior") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = safetyNote,
                    onValueChange = { safetyNote = it },
                    label = { Text("Catatan K3 & Kualitas") },
                    placeholder = { Text("Misal: APD lengkap, zero accident, uji slump beton tercapai") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nextPlan,
                    onValueChange = { nextPlan = it },
                    label = { Text("Rencana Periode Berikutnya") },
                    placeholder = { Text("Target pekerjaan untuk periode selanjutnya...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                // Zero-permission Android Photo Picker
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Foto Dokumentasi Lapangan", style = MaterialTheme.typography.titleSmall)
                            if (localPhotoUri != null) {
                                TextButton(onClick = { localPhotoUri = null }) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hapus")
                                }
                            }
                        }
                        if (localPhotoUri != null) {
                            AsyncImage(
                                model = localPhotoUri,
                                contentDescription = "Foto dokumentasi progres proyek",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_photo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (localPhotoUri == null) "Pilih Foto Lapangan" else "Ganti Foto Lapangan")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
