package com.example.youtubeauto.ui.main

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.example.youtubeauto.data.SharedPrefManager

// Material 3 Pixel Theme Palettes
enum class PixelTheme(
    val label: String,
    val primary: Color,
    val onPrimary: Color,
    val container: Color,
    val onContainer: Color
) {
    DYNAMIC("Dynamic Material You", Color(0xFFA8C7FA), Color(0xFF04305B), Color(0xFF1E1F20), Color(0xFFE2E2E9)),
    SKY_BLUE("Pixel Blue", Color(0xFF8AB4F8), Color(0xFF042F66), Color(0xFF20252D), Color(0xFFE8F0FE)),
    BASIL_GREEN("Basil Green", Color(0xFF81C995), Color(0xFF07381A), Color(0xFF1B2620), Color(0xFFE6F4EA)),
    ORCHID_PURPLE("Orchid Purple", Color(0xFFD7AEFB), Color(0xFF320E5C), Color(0xFF251F2A), Color(0xFFF3E8FD)),
    TERRA_COTTA("Terra Cotta", Color(0xFFF28B82), Color(0xFF62100A), Color(0xFF291E1E), Color(0xFFFCE8E6)),
    CARBON_SLATE("Carbon Slate", Color(0xFFBDC1C6), Color(0xFF202124), Color(0xFF2B2D30), Color(0xFFF1F3F4))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sharedPrefManager = remember { SharedPrefManager(context) }
    
    // Manage local Pixel Theme preferences
    val prefs = remember { context.getSharedPreferences("youtube_auto_prefs", Context.MODE_PRIVATE) }
    var selectedThemeName by remember { 
        mutableStateOf(prefs.getString("pixel_theme", PixelTheme.DYNAMIC.name) ?: PixelTheme.DYNAMIC.name) 
    }
    val selectedTheme = remember(selectedThemeName) { 
        try { PixelTheme.valueOf(selectedThemeName) } catch(e: Exception) { PixelTheme.DYNAMIC }
    }

    // Material 3 / Pixel System Colors resolution
    val systemColorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        darkColorScheme()
    }
    
    val primaryColor = if (selectedTheme == PixelTheme.DYNAMIC) systemColorScheme.primary else selectedTheme.primary
    val onPrimaryColor = if (selectedTheme == PixelTheme.DYNAMIC) systemColorScheme.onPrimary else selectedTheme.onPrimary
    val containerColor = if (selectedTheme == PixelTheme.DYNAMIC) systemColorScheme.surfaceVariant else selectedTheme.container
    val onContainerColor = if (selectedTheme == PixelTheme.DYNAMIC) systemColorScheme.onSurfaceVariant else selectedTheme.onContainer
    val backgroundColor = Color(0xFF121314) // Clean Android 15 background slate

    var urlInput by remember { mutableStateOf(sharedPrefManager.streamUrl) }
    var currentTab by remember { mutableStateOf(0) }
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "YT Auto",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Pixel Companion",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryColor
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = backgroundColor
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF1E1F20),
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Control") },
                    label = { Text("Control", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = onPrimaryColor,
                        selectedTextColor = primaryColor,
                        indicatorColor = primaryColor,
                        unselectedIconColor = Color(0xFFC5C6D0),
                        unselectedTextColor = Color(0xFFC5C6D0)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Info, contentDescription = "Setup Guide") },
                    label = { Text("Setup Guide", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = onPrimaryColor,
                        selectedTextColor = primaryColor,
                        indicatorColor = primaryColor,
                        unselectedIconColor = Color(0xFFC5C6D0),
                        unselectedTextColor = Color(0xFFC5C6D0)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = onPrimaryColor,
                        selectedTextColor = primaryColor,
                        indicatorColor = primaryColor,
                        unselectedIconColor = Color(0xFFC5C6D0),
                        unselectedTextColor = Color(0xFFC5C6D0)
                    )
                )
            }
        },
        containerColor = backgroundColor
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundColor)
        ) {
            when (currentTab) {
                0 -> ControlTab(
                    urlInput = urlInput,
                    onUrlChange = { urlInput = it },
                    primaryColor = primaryColor,
                    containerColor = containerColor,
                    onContainerColor = onContainerColor,
                    sharedPrefManager = sharedPrefManager,
                    context = context,
                    focusManager = focusManager
                )
                1 -> SetupGuideTab(
                    primaryColor = primaryColor,
                    containerColor = containerColor
                )
                2 -> SettingsTab(
                    selectedTheme = selectedTheme,
                    onThemeChange = { theme ->
                        selectedThemeName = theme.name
                        prefs.edit().putString("pixel_theme", theme.name).apply()
                    },
                    primaryColor = primaryColor,
                    containerColor = containerColor,
                    onContainerColor = onContainerColor,
                    sharedPrefManager = sharedPrefManager,
                    context = context
                )
            }
        }
    }
}

@Composable
fun ControlTab(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    primaryColor: Color,
    containerColor: Color,
    onContainerColor: Color,
    sharedPrefManager: SharedPrefManager,
    context: Context,
    focusManager: androidx.compose.ui.focus.FocusManager
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status indicator
        StatusCard(primaryColor = primaryColor)

        Spacer(modifier = Modifier.height(20.dp))

        // Main input panel card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Search YouTube & Send to Car",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    textStyle = LocalTextStyle.current.copy(color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = Color(0xFF3F4043),
                        focusedLabelColor = primaryColor,
                        unfocusedLabelColor = Color(0xFF94A3B8),
                        cursorColor = primaryColor
                    ),
                    placeholder = { Text("Search YouTube or enter custom URL...", color = Color(0xFF888A90)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (urlInput.isNotBlank()) {
                                val formatted = formatStreamInput(urlInput)
                                sharedPrefManager.streamUrl = formatted
                                Toast.makeText(context, "Search query sent to car!", Toast.LENGTH_SHORT).show()
                                focusManager.clearFocus()
                            }
                        }
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Presets Title
                Text(
                    text = "Quick Shortcuts:",
                    fontSize = 12.sp,
                    color = Color(0xFFBDC1C6),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetButton(label = "YouTube Mobile", url = "https://m.youtube.com", onUrlChange = onUrlChange, primaryColor = primaryColor)
                    PresetButton(label = "Netflix", url = "https://www.netflix.com", onUrlChange = onUrlChange, primaryColor = primaryColor)
                    PresetButton(label = "Twitch", url = "https://m.twitch.tv", onUrlChange = onUrlChange, primaryColor = primaryColor)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            val formatted = formatStreamInput(urlInput)
                            sharedPrefManager.streamUrl = formatted
                            Toast.makeText(context, "Sent to car screen successfully!", Toast.LENGTH_SHORT).show()
                            focusManager.clearFocus()
                        } else {
                            Toast.makeText(context, "Please enter a search query or URL", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = Color(0xFF0F172A)
                    )
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SEARCH & PLAY ON CAR",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Remote Controller Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "In-Car Playback Remote",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Start).padding(bottom = 16.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RemoteButton(
                        icon = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        onClick = {
                            sharedPrefManager.streamUrl = "javascript:window.history.back();"
                            Toast.makeText(context, "Remote: Go Back", Toast.LENGTH_SHORT).show()
                        },
                        primaryColor = primaryColor
                    )

                    RemoteButton(
                        icon = Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        onClick = {
                            sharedPrefManager.streamUrl = "javascript:(function(){ var v=document.querySelector('video'); if(v){ v.paused ? v.play() : v.pause(); } })()"
                            Toast.makeText(context, "Remote: Play/Pause Toggle", Toast.LENGTH_SHORT).show()
                        },
                        primaryColor = primaryColor,
                        isLarge = true
                    )

                    RemoteButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        onClick = {
                            sharedPrefManager.streamUrl = "javascript:window.location.reload();"
                            Toast.makeText(context, "Remote: Refresh Page", Toast.LENGTH_SHORT).show()
                        },
                        primaryColor = primaryColor
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
fun SetupGuideTab(
    primaryColor: Color,
    containerColor: Color
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        Text(
            text = "Setup Instructions",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "Follow these simple steps to project the app onto your car dashboard.",
            fontSize = 13.sp,
            color = Color(0xFFBDC1C6),
            modifier = Modifier.padding(bottom = 20.dp)
        )

        InstructionStepCard(
            number = 1,
            title = "Unlock AA Developer Settings",
            description = "Open Settings app on your phone, search for 'Android Auto', scroll to the bottom, and tap the 'Version' field 10 times consecutively until you get the developer popup.",
            primaryColor = primaryColor
        )

        Spacer(modifier = Modifier.height(12.dp))

        InstructionStepCard(
            number = 2,
            title = "Enable Unknown Sources",
            description = "Tap the three-dot menu in Android Auto's settings panel. Choose 'Developer settings', scroll down, and check the box for 'Unknown sources'.",
            primaryColor = primaryColor
        )

        Spacer(modifier = Modifier.height(12.dp))

        InstructionStepCard(
            number = 3,
            title = "Launch and Interact",
            description = "Plug your phone into your vehicle's Android Auto port. Select the 'YT Auto' app from your car display's launcher. Tap 'Pan' on your dashboard to control touch!",
            primaryColor = primaryColor
        )

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
fun SettingsTab(
    selectedTheme: PixelTheme,
    onThemeChange: (PixelTheme) -> Unit,
    primaryColor: Color,
    containerColor: Color,
    onContainerColor: Color,
    sharedPrefManager: SharedPrefManager,
    context: Context
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        Text(
            text = "Preferences",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Pixel Palette Theme Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Themes",
                        tint = primaryColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Pixel Palette Theme",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                PixelTheme.values().forEach { theme ->
                    ThemeSelectionRow(
                        theme = theme,
                        isSelected = selectedTheme == theme,
                        onClick = { onThemeChange(theme) },
                        primaryColor = primaryColor
                    )
                    if (theme != PixelTheme.CARBON_SLATE) {
                        Divider(color = Color(0xFF2F3033), thickness = 0.5.dp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Diagnostic / Settings Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(28.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "System Diagnostics",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                DiagnosticRow(label = "Active URL Target", value = sharedPrefManager.streamUrl)
                Divider(color = Color(0xFF2F3033), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 10.dp))
                DiagnosticRow(label = "Android Version", value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                Divider(color = Color(0xFF2F3033), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 10.dp))
                DiagnosticRow(label = "App Packaging ID", value = context.packageName)

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedButton(
                    onClick = {
                        sharedPrefManager.streamUrl = "https://m.youtube.com"
                        Toast.makeText(context, "Preferences Reset Successfully!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = primaryColor
                    ),
                    border = BorderStroke(1.dp, Color(0xFF3F4043))
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RESET DEFAULT URL PREFERENCES")
                }
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
fun ThemeSelectionRow(
    theme: PixelTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
    primaryColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Color dot indicator
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(theme.primary)
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = theme.label,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.White else Color(0xFFC5C6D0),
            modifier = Modifier.weight(1f)
        )

        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "Selected",
                tint = primaryColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun DiagnosticRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color(0xFF94A3B8),
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
fun StatusCard(primaryColor: Color) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34A853)) // Material Green
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "Companion Status Active",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Phone is synced and broadcasting to head unit",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
fun PresetButton(
    label: String,
    url: String,
    onUrlChange: (String) -> Unit,
    primaryColor: Color
) {
    Card(
        modifier = Modifier
            .clickable { onUrlChange(url) }
            .border(0.5.dp, Color(0xFF3F4043), RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2D31)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun InstructionStepCard(
    number: Int,
    title: String,
    description: String,
    primaryColor: Color
) {
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
            .border(0.5.dp, Color(0xFF2F3033), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number.toString(),
                        color = primaryColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expand",
                    tint = Color(0xFF94A3B8)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = Color(0xFFBDC1C6),
                    modifier = Modifier.padding(top = 12.dp, start = 42.dp)
                )
            }
        }
    }
}

@Composable
fun RemoteButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    primaryColor: Color,
    isLarge: Boolean = false
) {
    val size = if (isLarge) 64.dp else 48.dp
    val iconSize = if (isLarge) 32.dp else 24.dp
    
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isLarge) primaryColor else Color(0xFF2D3035))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isLarge) Color(0xFF0F172A) else Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

fun formatStreamInput(input: String): String {
    val trimmed = input.trim()
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return trimmed
    }
    // Check if it's a domain name (like youtube.com or google.com)
    if (trimmed.contains(".") && !trimmed.contains(" ")) {
        return "https://$trimmed"
    }
    // Otherwise, treat strictly as a YouTube search query!
    val encodedQuery = java.net.URLEncoder.encode(trimmed, "UTF-8")
    return "https://m.youtube.com/results?search_query=$encodedQuery"
}

