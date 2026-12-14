package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Project
import com.example.model.ProjectStatus
import com.example.model.currentIsoDate
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectFormScreen(
    existingProject: Project?,
    defaultContractorName: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        contractorName: String,
        name: String,
        clientName: String,
        ownerEmail: String,
        location: String,
        contractValue: Long,
        overallProgress: Long,
        plannedProgress: Long,
        status: ProjectStatus,
        startDate: String,
        targetEndDate: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(existingProject?.name ?: "") }
    var clientName by remember { mutableStateOf(existingProject?.clientName ?: "") }
    var ownerEmail by remember { mutableStateOf(existingProject?.ownerEmail ?: "") }
    var contractorName by remember {
        mutableStateOf(existingProject?.contractorName ?: defaultContractorName)
    }
    var location by remember { mutableStateOf(existingProject?.location ?: "") }
    var contractValueText by remember {
        mutableStateOf(existingProject?.contractValue?.takeIf { it > 0 }?.toString() ?: "")
    }
    var actualProgress by remember {
        mutableFloatStateOf((existingProject?.overallProgress ?: 0L).toFloat())
    }
    var plannedProgress by remember {
        mutableFloatStateOf((existingProject?.plannedProgress ?: 10L).toFloat())
    }
    var status by remember {
        mutableStateOf(existingProject?.statusEnum ?: ProjectStatus.ACTIVE)
    }
    var startDate by remember {
        mutableStateOf(existingProject?.startDate ?: currentIsoDate())
    }
    var targetEndDate by remember {
        mutableStateOf(existingProject?.targetEndDate ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existingProject == null) "Proyek Baru" else "Edit Proyek")
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("project_form_back")) {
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
                Column(modifier = Modifier.padding(16.dp)) {
                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val cleanClient = clientName.trim()
                            val cleanLocation = location.trim()
                            if (cleanName.length < 2) {
                                validationError = "Nama proyek minimal 2 karakter."
                                return@Button
                            }
                            if (cleanClient.length < 2) {
                                validationError = "Nama Owner / klien minimal 2 karakter."
                                return@Button
                            }
                            if (cleanLocation.isBlank()) {
                                validationError = "Lokasi proyek wajib diisi."
                                return@Button
                            }
                            validationError = null
                            val parsedValue = contractValueText.filter { it.isDigit() }.toLongOrNull() ?: 0L
                            onSave(
                                contractorName.trim().ifBlank { "Kontraktor" },
                                cleanName,
                                cleanClient,
                                ownerEmail.trim().lowercase(),
                                cleanLocation,
                                parsedValue,
                                actualProgress.toLong(),
                                plannedProgress.toLong(),
                                status,
                                startDate.trim().ifBlank { currentIsoDate() },
                                targetEndDate.trim().ifBlank { "-" }
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_project_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        } else {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        }
                        Text(
                            text = if (existingProject == null) "Simpan Proyek" else "Perbarui Proyek",
                            modifier = Modifier.padding(start = 8.dp)
                        )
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
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Proyek *") },
                    placeholder = { Text("Misal: Renovasi Rumah Bpk. Hendra") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input")
                )

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Nama Owner / Pemberi Tugas *") },
                    placeholder = { Text("Misal: Bpk. Hendra Wijaya") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_client_input")
                )

                OutlinedTextField(
                    value = ownerEmail,
                    onValueChange = { ownerEmail = it },
                    label = { Text("Email Google Owner (Opsional)") },
                    placeholder = { Text("owner@gmail.com — agar Owner bisa pantau langsung") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_owner_email_input")
                )

                OutlinedTextField(
                    value = contractorName,
                    onValueChange = { contractorName = it },
                    label = { Text("Nama Kontraktor / Perusahaan *") },
                    placeholder = { Text("Misal: CV Bangun Jaya Mandiri") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_contractor_input")
                )

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi Proyek *") },
                    placeholder = { Text("Misal: Kemang, Jakarta Selatan") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_location_input")
                )

                OutlinedTextField(
                    value = contractValueText,
                    onValueChange = { contractValueText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nilai Kontrak (Rp)") },
                    placeholder = { Text("Misal: 750000000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_contract_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Tanggal Mulai") },
                        placeholder = { Text("2026-12-14") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetEndDate,
                        onValueChange = { targetEndDate = it },
                        label = { Text("Target Selesai") },
                        placeholder = { Text("2027-04-30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Progres Aktual Saat Ini", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${actualProgress.toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Slider(
                            value = actualProgress,
                            onValueChange = { actualProgress = it },
                            valueRange = 0f..100f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Target Rencana Saat Ini", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${plannedProgress.toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = plannedProgress,
                            onValueChange = { plannedProgress = it },
                            valueRange = 0f..100f
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Status Proyek", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
