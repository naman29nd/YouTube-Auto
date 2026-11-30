package com.example.youtubeauto.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class TermsSection(
    val number: Int,
    val title: String,
    val body: String
)

val YT_AUTO_TERMS_SECTIONS = listOf(
    TermsSection(
        number = 1,
        title = "Acceptance of Terms & Consent",
        body = "By installing, opening, or using YT Auto (\"the App\") on your smartphone or vehicle infotainment system, you confirm that you have read, understood, and agree to be bound by these Terms and Conditions. This agreement constitutes your explicit consent to all limitations, safety warnings, and liability disclaimers below. If you do not agree, do not use the App and uninstall it immediately."
    ),
    TermsSection(
        number = 2,
        title = "Not Intended for Use While Driving",
        body = "We strongly advise and warn AGAINST watching, browsing, or interacting with video playback while driving or operating any moving vehicle. The App is designed strictly for stationary/parked viewing, diagnostic testing, or passenger entertainment where permitted. Watching video content while driving causes severe distraction and creates an immediate risk of collision, serious bodily injury, or death. You assume 100% responsibility for ensuring the driver's undivided attention remains on the road at all times."
    ),
    TermsSection(
        number = 3,
        title = "Zero Liability for Accidents, Injury, or Loss",
        body = "The creator, contributors, and maintainers of YT Auto shall NOT be held liable under any circumstances for any traffic accidents, vehicle collisions, property damage, personal injuries, fatalities, lost wages, or any direct, indirect, incidental, or consequential damages arising out of your use, misuse, or inability to use the App. This full exclusion of liability applies even if you enable optional developer settings (such as driving restriction overrides) or connect third-party hardware."
    ),
    TermsSection(
        number = 4,
        title = "Regional Laws, Bans & Vehicle Compliance",
        body = "Displaying video on a front dashboard or infotainment screen visible to the driver — as well as modifying or sideloading unofficial applications onto Android Auto — may be restricted, prohibited, or strictly illegal in certain countries, states, provinces, or local jurisdictions. It is solely your responsibility to verify and comply with all applicable traffic laws, road safety statutes, motor vehicle insurance terms, and manufacturer warranty conditions in your location before using the App. We accept no responsibility for fines, citations, license penalties, voided vehicle warranties, or denied insurance claims."
    ),
    TermsSection(
        number = 5,
        title = "Safety Locks & Developer Overrides",
        body = "The App includes speed-based safety checks intended to pause playback and obscure video when vehicle movement is detected. Any manual override or developer setting inside the App is provided solely for off-road testing or passenger-only scenarios where legally allowed. Bypassing safety restrictions while operating a vehicle on public roads is strictly at your own peril and legal liability."
    ),
    TermsSection(
        number = 6,
        title = "Third-Party Services & No Affiliation",
        body = "YT Auto is an independent, unofficial open-source project and is NOT affiliated with, endorsed by, sponsored by, or connected to Google LLC, YouTube, Android Auto, or any automobile manufacturer. All video streams, thumbnails, search results, and accounts accessed inside the App belong to their respective owners and remain governed by YouTube's own terms and policies."
    ),
    TermsSection(
        number = 7,
        title = "Provided \"AS IS\" Without Warranty",
        body = "The App is provided strictly \"AS IS\" and \"AS AVAILABLE\" without warranties of any kind, whether express or implied, including fitness for a particular purpose, uninterrupted operation, or compatibility with every smartphone, Android version, or vehicle head unit."
    ),
    TermsSection(
        number = 8,
        title = "Privacy & Local Consent Storage",
        body = "YT Auto does not operate backend user-tracking servers or sell personal data. Your preferences, Google session cookies, and acceptance of these Terms are stored strictly locally on your device. When you check for updates, the App connects directly to the public GitHub Releases page solely to check version availability and download updates."
    ),
    TermsSection(
        number = 9,
        title = "Indemnification",
        body = "You agree to indemnify, defend, and hold harmless the creator and contributors of YT Auto from any claims, lawsuits, regulatory penalties, traffic tickets, damages, or legal costs resulting from your violation of these Terms or any local laws while using the App."
    )
)

@Composable
fun FirstLaunchConsentDialog(
    onReadTermsClick: () -> Unit,
    onConfirmClick: () -> Unit
) {
    Dialog(
        onDismissRequest = { /* Mandatory consent before first use */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, BorderColor, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A0A0A)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(YouTubeRed.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Safety Notice",
                            tint = YouTubeRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Welcome to YT Auto",
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Safety & Legal Agreement",
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Before using YT Auto, please confirm that you understand and agree to our safety rules and legal terms:",
                    color = PrimaryText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141414))
                        .border(0.5.dp, BorderColor, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsentBullet("We do not recommend using video playback while driving.")
                    ConsentBullet("We are not responsible for any accidents, injuries, fines, or damages.")
                    ConsentBullet("Dashboard video playback may be restricted or banned in some countries — you are responsible for following local laws.")
                }

                Spacer(modifier = Modifier.height(14.dp))

                // In-app link to read the full Terms & Conditions (never opens external browser)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onReadTermsClick() }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = YouTubeRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Read Full Terms & Conditions",
                        color = YouTubeRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onConfirmClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                ) {
                    Text(
                        text = "CONFIRM & CONTINUE",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsentBullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(YouTubeRed)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = SecondaryText,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
fun FullTermsAndConditionsDialog(
    alreadyAccepted: Boolean,
    onDismiss: () -> Unit,
    onConfirmAndAccept: () -> Unit
) {
    Dialog(
        onDismissRequest = {
            if (alreadyAccepted) {
                onDismiss()
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .border(0.8.dp, BorderColor, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = AmoledBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D0D0D))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = YouTubeRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Terms & Conditions",
                            color = PrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = PrimaryText
                        )
                    }
                }

                HorizontalDivider(color = BorderColor)

                // Scrollable offline legal document
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "YT Auto — Legal Disclaimer, Safety Policy & Terms of Use",
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    YT_AUTO_TERMS_SECTIONS.forEach { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0D0D0D))
                                .border(0.5.dp, BorderColor, RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "${section.number}. ${section.title}",
                                color = PrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = section.body,
                                color = SecondaryText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderColor)

                // Bottom Action Footer
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D0D0D))
                        .padding(16.dp)
                ) {
                    if (alreadyAccepted) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            border = BorderStroke(1.dp, BorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryText)
                        ) {
                            Text("CLOSE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    } else {
                        Button(
                            onClick = onConfirmAndAccept,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                        ) {
                            Text("I AGREE & CONFIRM", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
