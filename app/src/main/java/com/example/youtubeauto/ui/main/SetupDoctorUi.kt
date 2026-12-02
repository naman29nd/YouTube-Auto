package com.example.youtubeauto.ui.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.youtubeauto.data.SetupDiagnostics
import com.example.youtubeauto.data.SetupDoctor
import com.example.youtubeauto.data.SetupHealth
import com.example.youtubeauto.data.ShizukuInstallResult
import com.example.youtubeauto.data.ShizukuInstaller
import com.example.youtubeauto.data.ShizukuStatus
import com.example.youtubeauto.theme.AppColors
import com.example.youtubeauto.theme.AppRadius
import com.example.youtubeauto.theme.AppSpacing
import kotlinx.coroutines.launch

@Composable
fun SetupTab(context: Context) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var diagnostics by remember { mutableStateOf(SetupDoctor.inspectDevice(context)) }
    var isActivating by remember { mutableStateOf(false) }
    var activationError by remember { mutableStateOf<String?>(null) }
    var showManualSteps by remember { mutableStateOf(false) }

    val refreshDiagnostics = {
        diagnostics = SetupDoctor.inspectDevice(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshDiagnostics()
    }

    DisposableEffect(Unit) {
        val (received, pair) = ShizukuInstaller.registerListeners(
            onBinderChanged = { refreshDiagnostics() },
            onPermissionResult = { granted ->
                refreshDiagnostics()
                if (!granted) {
                    Toast.makeText(
                        context,
                        "Shizuku permission denied. Allow YT Auto in Shizuku to continue.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
        onDispose {
            ShizukuInstaller.unregisterListeners(received, pair.first, pair.second)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 12.dp, end = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        SetupHeader(
            diagnostics = diagnostics,
            onRefresh = refreshDiagnostics
        )

        InstallSourceActionCard(
            diagnostics = diagnostics,
            isActivating = isActivating,
            activationError = activationError,
            onActivateWithShizuku = {
                if (!isActivating) {
                    activationError = null
                    isActivating = true
                    Toast.makeText(
                        context,
                        "Activating with Google Play source. YT Auto may briefly restart.",
                        Toast.LENGTH_LONG
                    ).show()
                    coroutineScope.launch {
                        when (val result = ShizukuInstaller.activateSelfWithPlayStoreSource(context)) {
                            ShizukuInstallResult.Success -> {
                                isActivating = false
                                refreshDiagnostics()
                                Toast.makeText(
                                    context,
                                    "YT Auto activated for Android Auto!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            ShizukuInstallResult.PermissionRequired -> {
                                isActivating = false
                                ShizukuInstaller.requestPermission()
                            }
                            ShizukuInstallResult.NotReady -> {
                                isActivating = false
                                activationError = "Shizuku is not running. Start it via Wireless debugging first."
                                refreshDiagnostics()
                            }
                            is ShizukuInstallResult.Error -> {
                                isActivating = false
                                activationError = result.message
                                refreshDiagnostics()
                            }
                        }
                    }
                }
            },
            onRequestShizukuPermission = { ShizukuInstaller.requestPermission() },
            onOpenShizuku = { openAppOrStore(context, ShizukuInstaller.SHIZUKU_PACKAGE) },
            onInstallShizuku = { openPlayStore(context, ShizukuInstaller.SHIZUKU_PACKAGE) }
        )

        DeviceChecksCard(
            context = context,
            diagnostics = diagnostics
        )

        OemGuidanceCard(
            context = context,
            manufacturer = diagnostics.manufacturer
        )

        ManualStepsCard(
            expanded = showManualSteps,
            onToggle = { showManualSteps = !showManualSteps }
        )

        RemoteActionButton(
            onClick = { openAndroidAutoSettings(context) },
            modifier = Modifier.fillMaxWidth(),
            primary = false
        ) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(AppSpacing.sm))
            Text("Open Android Auto settings", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(AppSpacing.xs))
    }
}

@Composable
private fun SetupHeader(
    diagnostics: SetupDiagnostics,
    onRefresh: () -> Unit
) {
    val isReady = diagnostics.health == SetupHealth.READY
    val badgeColor = if (isReady) AppColors.StatusConnected else AppColors.StatusConnecting
    val badgeText = if (isReady) {
        "Ready for car"
    } else {
        val count = diagnostics.pendingActionCount
        "$count ${if (count == 1) "fix" else "fixes"} needed"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Setup Doctor",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextPrimary
            )
            Text(
                text = "Automatic compatibility check for all Android phones.",
                fontSize = 13.sp,
                color = AppColors.TextSecondary,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = badgeColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(AppRadius.pill),
            border = BorderStroke(0.5.dp, badgeColor.copy(alpha = 0.45f))
        ) {
            Text(
                text = badgeText,
                color = badgeColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        IconButton(onClick = onRefresh) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Refresh setup checks",
                tint = AppColors.TextSecondary
            )
        }
    }
}

@Composable
private fun InstallSourceActionCard(
    diagnostics: SetupDiagnostics,
    isActivating: Boolean,
    activationError: String?,
    onActivateWithShizuku: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
    onInstallShizuku: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelFill)
                .padding(AppSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .controlSurface(RoundedCornerShape(AppRadius.chip), primary = !diagnostics.isTrustedAaSource),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (diagnostics.isTrustedAaSource) Icons.Default.Verified else Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = AppColors.TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (diagnostics.isTrustedAaSource) {
                            "Android Auto visibility active"
                        } else {
                            "1-Tap Android Auto Activation"
                        },
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Install source: ${diagnostics.installerLabel}",
                        color = if (diagnostics.isTrustedAaSource) AppColors.StatusConnected else AppColors.StatusConnecting,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (diagnostics.isTrustedAaSource) {
                Text(
                    text = if (diagnostics.shizukuStatus == ShizukuStatus.READY) {
                        "YT Auto is verified for Android Auto, and Shizuku is connected so future OTA updates stay visible automatically."
                    } else {
                        "YT Auto has a trusted install source and should appear in your car's Android Auto launcher."
                    },
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            } else {
                Text(
                    text = "Android Auto hides apps installed via browsers, file managers, or KingInstaller on OnePlus, Oppo, Realme, Xiaomi, and newer Android versions. Use Shizuku (no PC needed) to activate YT Auto with Google Play compatibility.",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                when (diagnostics.shizukuStatus) {
                    ShizukuStatus.READY -> {
                        RemoteActionButton(
                            onClick = onActivateWithShizuku,
                            enabled = !isActivating,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true
                        ) {
                            if (isActivating) {
                                CircularProgressIndicator(
                                    color = AppColors.TextPrimary,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Activating for Android Auto…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Activate for Android Auto (Shizuku)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    ShizukuStatus.PERMISSION_REQUIRED -> {
                        Text(
                            text = "Shizuku is running! Grant permission once so YT Auto can activate itself and keep future updates working.",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        RemoteActionButton(
                            onClick = onRequestShizukuPermission,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Allow Shizuku Permission", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    ShizukuStatus.NOT_RUNNING -> {
                        Text(
                            text = "1. Open Shizuku → Start via Wireless debugging (takes ~30s on phone, no PC needed).\n2. Return here to finish activation in one tap.",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        RemoteActionButton(
                            onClick = onOpenShizuku,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Shizuku to Start Service", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    ShizukuStatus.NOT_INSTALLED -> {
                        Text(
                            text = "Install Shizuku once from Play Store and start it via Wireless debugging — works reliably on OnePlus, Oppo, Realme, Xiaomi, Samsung, and Pixel.",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        RemoteActionButton(
                            onClick = onInstallShizuku,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Get Shizuku on Play Store", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (!activationError.isNullOrBlank()) {
                    Text(
                        text = activationError,
                        color = AppColors.StatusError,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceChecksCard(
    context: Context,
    diagnostics: SetupDiagnostics
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelFill)
                .padding(vertical = 6.dp)
        ) {
            DoctorCheckRow(
                icon = Icons.Default.DirectionsCar,
                title = "Android Auto App",
                subtitle = if (diagnostics.androidAutoInstalled) {
                    "Installed (${diagnostics.androidAutoVersion ?: "ready"})"
                } else {
                    "Android Auto not found on this phone"
                },
                passed = diagnostics.androidAutoInstalled,
                actionLabel = if (diagnostics.androidAutoInstalled) null else "Install",
                onAction = { openPlayStore(context, SetupDoctor.ANDROID_AUTO_PACKAGE) }
            )

            HorizontalDivider(color = AppColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))

            DoctorCheckRow(
                icon = Icons.Default.BatteryChargingFull,
                title = "Background Activity",
                subtitle = if (diagnostics.batteryUnrestricted) {
                    "Unrestricted (won't be killed by OEM battery saver)"
                } else {
                    "Restricted — tap Allow so car service stays alive"
                },
                passed = diagnostics.batteryUnrestricted,
                actionLabel = if (diagnostics.batteryUnrestricted) null else "Allow",
                onAction = { requestIgnoreBatteryOptimizations(context) }
            )

            HorizontalDivider(color = AppColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))

            DoctorCheckRow(
                icon = Icons.Default.VerifiedUser,
                title = "Installer Compatibility",
                subtitle = if (diagnostics.isTrustedAaSource) {
                    "${diagnostics.installerLabel} (trusted by Android Auto)"
                } else {
                    "${diagnostics.installerLabel} — activate via Shizuku above"
                },
                passed = diagnostics.isTrustedAaSource,
                actionLabel = null,
                onAction = {}
            )
        }
    }
}

@Composable
private fun DoctorCheckRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    passed: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (passed) AppColors.StatusConnected else AppColors.StatusConnecting,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AppColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (actionLabel != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .controlSurface(RoundedCornerShape(AppRadius.chip), primary = true)
                    .clickable { onAction() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    color = AppColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Icon(
                imageVector = if (passed) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = if (passed) "Passed" else "Action needed",
                tint = if (passed) AppColors.StatusConnected else AppColors.StatusConnecting,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun OemGuidanceCard(
    context: Context,
    manufacturer: String
) {
    val brand = manufacturer.lowercase()
    val (heading, tip) = when {
        brand.contains("oneplus") || brand.contains("oppo") || brand.contains("realme") -> {
            "OnePlus / Oppo / Realme Tips" to
                "1. Use Shizuku above (KingInstaller's OnePlus toggle is blocked on modern OxygenOS/ColorOS).\n2. Open App Info → Battery usage → enable Allow background activity & Auto-launch.\n3. Force Stop Android Auto once after activating."
        }
        brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> {
            "Xiaomi / HyperOS Tips" to
                "Enable Autostart and set Battery saver to No restrictions in YT Auto's App Info, and ensure MIUI/System optimization isn't blocking Shizuku."
        }
        brand.contains("samsung") -> {
            "Samsung Tips" to
                "Make sure YT Auto is removed from Sleeping / Deep sleeping apps (Settings → Battery → Background usage limits)."
        }
        else -> return
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelFill)
                .padding(AppSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = heading,
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { openAppInfoSettings(context) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("App Info", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                text = tip,
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ManualStepsCard(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(200)),
        color = AppColors.BgBlack,
        shape = RoundedCornerShape(AppRadius.card),
        border = BorderStroke(1.dp, PanelRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelFill)
                .padding(AppSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manual / USB Alternative",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Developer Mode & ADB instructions if not using Shizuku",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = AppColors.TextSecondary
                )
            }

            if (expanded) {
                HorizontalDivider(color = AppColors.BorderSubtle)
                Text(
                    text = "1. Open Android Auto settings → scroll down → tap Version 10 times to unlock Developer settings.\n" +
                        "2. Tap ⋮ → Developer settings → set Application mode to Developer and turn on Unknown sources.\n" +
                        "3. On OnePlus / Oppo / Xiaomi / newer Android Auto, Unknown sources alone may not be enough — install via Shizuku above or from a computer via:\n" +
                        "   adb install -r -i com.android.shell YT-Auto.apk",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

private fun openAndroidAutoSettings(context: Context) {
    try {
        val aaIntent = context.packageManager.getLaunchIntentForPackage(SetupDoctor.ANDROID_AUTO_PACKAGE)
        if (aaIntent != null) {
            context.startActivity(aaIntent)
        } else {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (_: Exception) {
        Toast.makeText(context, "Open Phone Settings → Android Auto", Toast.LENGTH_SHORT).show()
    }
}

private fun openAppInfoSettings(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Open Phone Settings → Apps → YT Auto", Toast.LENGTH_SHORT).show()
    }
}

private fun requestIgnoreBatteryOptimizations(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
            // Fall through to battery optimization list if OEM blocks direct prompt.
        }
        try {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        } catch (_: Exception) {
            // Fall back to App Info.
        }
    }
    openAppInfoSettings(context)
}

private fun openAppOrStore(context: Context, packageName: String) {
    try {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            context.startActivity(launch)
            return
        }
    } catch (_: Exception) {
        // Fall through to Play Store.
    }
    openPlayStore(context, packageName)
}

private fun openPlayStore(context: Context, packageName: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
