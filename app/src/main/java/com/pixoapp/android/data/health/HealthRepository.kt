package com.pixoapp.android.data.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit

data class HealthSummary(
    val stepsToday: Long,
    val averageHeartRate: Double?,
)

@RequiresApi(Build.VERSION_CODES.O)
class HealthRepository(context: Context) {
    private val appContext = context.applicationContext

    val requiredPermissions = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    suspend fun isAvailable(): Boolean =
        HealthConnectClient.getSdkStatus(appContext) ==
            HealthConnectClient.SDK_AVAILABLE

    suspend fun readSummary(): HealthSummary {
        val client = HealthConnectClient.getOrCreate(appContext)
        val now = Instant.now()
        val startOfDay = now.truncatedTo(java.time.temporal.ChronoUnit.DAYS)
        val steps = client.readRecords(
            ReadRecordsRequest(
                StepsRecord::class,
                TimeRangeFilter.between(startOfDay, now),
            ),
        ).records.sumOf { it.count }

        val heartRates = client.readRecords(
            ReadRecordsRequest(
                HeartRateRecord::class,
                TimeRangeFilter.between(now.minus(30, ChronoUnit.DAYS), now),
            ),
        ).records.flatMap { record ->
            record.samples.map { it.beatsPerMinute }
        }

        return HealthSummary(
            stepsToday = steps,
            averageHeartRate = if (heartRates.isEmpty()) {
                null
            } else {
                heartRates.average()
            },
        )
    }
}
