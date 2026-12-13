package com.nogorpay.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nogorpay.app.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Server and network codes, as a short sentence in the phone's language. */
@Composable
fun errorText(code: String): String = when (code) {
    "OFFLINE" -> stringResource(R.string.err_offline)
    "CLOCK_SKEW" -> stringResource(R.string.err_clock)
    "DEVICE_REVOKED" -> stringResource(R.string.err_revoked)
    "UNAUTHORIZED" -> stringResource(R.string.err_unauthorized)
    "TOO_MANY_ATTEMPTS" -> stringResource(R.string.err_too_many)
    "INVALID_CODE" -> stringResource(R.string.err_bad_code)
    "CODE_EXPIRED" -> stringResource(R.string.err_code_expired)
    "PAIR_UNSUPPORTED" -> stringResource(R.string.err_pair_unsupported)
    "BAD_RESPONSE" -> stringResource(R.string.err_bad_response)
    else -> stringResource(R.string.err_unknown, code)
}

fun formatDateTime(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()).format(Date(ms))

fun relativeTime(ms: Long): String =
    DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** Phone brands whose battery managers also kill background apps unless auto-start is allowed. */
private val AggressiveBrands = setOf(
    "xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "vivo", "iqoo",
    "huawei", "honor", "tecno", "infinix", "itel", "samsung",
)

fun needsBrandStep(): Boolean = Build.MANUFACTURER.lowercase(Locale.ROOT) in AggressiveBrands

class SetupActions(
    val requestSms: () -> Unit,
    val requestInbox: () -> Unit,
    val requestNotifications: () -> Unit,
    val openBattery: () -> Unit,
    val openTime: () -> Unit,
    val openAppInfo: () -> Unit,
)

@Composable
fun rememberSetupActions(onChanged: () -> Unit): SetupActions {
    val context = LocalContext.current
    val sms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    val inbox = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    return remember(sms, inbox, notifications, context) {
        SetupActions(
            requestSms = { sms.launch(Manifest.permission.RECEIVE_SMS) },
            requestInbox = { inbox.launch(Manifest.permission.READ_SMS) },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            openBattery = {
                val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                try {
                    context.startActivity(direct)
                } catch (e: Exception) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            },
            openTime = { runCatching { context.startActivity(Intent(Settings.ACTION_DATE_SETTINGS)) } },
            openAppInfo = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }
            },
        )
    }
}
