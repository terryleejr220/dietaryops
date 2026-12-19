package com.dietaryops.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dietaryops.manager.CameraXBarcodeScanner
import com.dietaryops.manager.data.SettingsManager

/**
 * First-run facility setup (universal phase 1).
 *
 * A fresh install lands here and cannot reach the main app, seed a catalog,
 * or sync anything until a facility is configured one of three ways:
 * scan/paste a DOPS-SETUP QR payload, enter the facility values manually,
 * or explicitly opt in to the existing Century Villa preset. Until then
 * scans stay local and unsynced; nothing points at another facility.
 */
@Composable
fun FacilitySetupScreen(
    settingsManager: SettingsManager,
    onConfigured: () -> Unit,
    modifier: Modifier = Modifier
) {
    var qrInput by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var companyCodeInput by remember { mutableStateOf("") }
    var companyNameInput by remember { mutableStateOf("") }
    var sheetIdInput by remember { mutableStateOf("") }
    var webAppUrlInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun applyQr(payload: String) {
        if (settingsManager.applyFacilitySetupQr(payload)) {
            errorMessage = null
            showScanner = false
            onConfigured()
        } else {
            errorMessage =
                "That setup code did not parse. Expected format: " +
                        "DOPS-SETUP:<CODE>:<NAME>:<SHEET_ID>:<WEB_APP_URL>"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Set up your facility",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "DietaryOps is not connected to any facility yet. Scan your " +
                    "facility setup code or enter its details below. Nothing " +
                    "syncs anywhere until setup is complete.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = errorMessage ?: "",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // --- Setup QR: scan or paste ---
        Text(
            text = "Facility setup code",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (showScanner) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                CameraXBarcodeScanner(
                    modifier = Modifier.fillMaxSize(),
                    isScanningEnabled = true,
                    isCameraActive = true,
                    onBarcodeFound = { rawPayload, _ ->
                        qrInput = rawPayload
                        applyQr(rawPayload)
                    }
                )
            }
            OutlinedButton(
                onClick = { showScanner = false },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Cancel scan")
            }
        } else {
            Button(
                onClick = { showScanner = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.height(18.dp)
                )
                Spacer(modifier = Modifier.height(0.dp))
                Text("  Scan setup QR code", fontWeight = FontWeight.Bold)
            }
        }
        OutlinedTextField(
            value = qrInput,
            onValueChange = { qrInput = it },
            label = { Text("Or paste setup code") },
            placeholder = {
                Text("DOPS-SETUP:<CODE>:<Facility Name>:<SHEET_ID>:https://...")
            },
            singleLine = false,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = { applyQr(qrInput) },
            enabled = qrInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Apply setup code")
        }

        HorizontalDivider()

        // --- Manual entry ---
        Text(
            text = "Enter facility details manually",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            value = companyCodeInput,
            onValueChange = { companyCodeInput = it.uppercase() },
            label = { Text("Facility code") },
            placeholder = { Text("e.g. your facility code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = companyNameInput,
            onValueChange = { companyNameInput = it },
            label = { Text("Facility name") },
            placeholder = { Text("e.g. Your Facility Healthcare") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = sheetIdInput,
            onValueChange = { sheetIdInput = it },
            label = { Text("Google Sheet ID") },
            placeholder = { Text("Your facility spreadsheet ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = webAppUrlInput,
            onValueChange = { webAppUrlInput = it },
            label = { Text("Google Web App URL") },
            placeholder = { Text("https://script.google.com/macros/s/.../exec") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val configured = settingsManager.configureFacility(
                    code = companyCodeInput,
                    name = companyNameInput,
                    sheetIdValue = sheetIdInput,
                    webAppUrlValue = webAppUrlInput
                )
                if (configured) {
                    errorMessage = null
                    onConfigured()
                } else {
                    errorMessage =
                        "Fill in facility code, name, sheet ID, and a web app " +
                                "URL starting with http, then save again."
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Save facility and continue", fontWeight = FontWeight.Bold)
        }

        HorizontalDivider()

        // --- Existing facility opt-in ---
        Text(
            text = "Already a DietaryOps facility?",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Only use this on a device that belongs to the existing " +
                    "Century Villa facility. Every other facility must use its " +
                    "own setup code or manual details above.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = {
                settingsManager.loadCenturyVillaPreset()
                errorMessage = null
                onConfigured()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Existing Century Villa facility")
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
