package com.pixoapp.android.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import com.pixoapp.android.data.health.HealthRepository
import com.pixoapp.android.data.health.HealthSummary
import kotlinx.coroutines.launch

@Composable
@RequiresApi(Build.VERSION_CODES.O)
fun HealthConnectPanel() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { HealthRepository(context) }
    val permissions = remember {
        setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
        )
    }
    var summary by remember { mutableStateOf<HealthSummary?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        if (granted.containsAll(permissions)) {
            coroutineScope.launch {
                error = null
                summary = try {
                    repository.readSummary()
                } catch (_: Exception) {
                    error = "تعذر قراءة بيانات الصحة من Health Connect."
                    null
                }
            }
        } else {
            error = "لم تمنح إذن قراءة بيانات الصحة."
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "بيانات الصحة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            val currentSummary = summary
            if (currentSummary != null) {
                Text("خطوات اليوم: ${currentSummary.stepsToday}")
                Text(
                    currentSummary.averageHeartRate?.let {
                        "متوسط نبض القلب خلال 30 يوماً: ${it.toInt()} نبضة/دقيقة"
                    } ?: "لا تتوفر قراءات نبض القلب.",
                )
            } else {
                Text("اقرأ الخطوات ونبض القلب من Health Connect بعد موافقتك.")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    coroutineScope.launch {
                        if (repository.isAvailable()) {
                            permissionLauncher.launch(permissions)
                        } else {
                            error = "Health Connect غير مثبت أو غير متاح على هذا الجهاز."
                        }
                    }
                },
            ) {
                Text("اتصال Health Connect")
            }
        }
    }
}
