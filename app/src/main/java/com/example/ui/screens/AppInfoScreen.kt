package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.HelloEpsWhiteSheetTheme

@Composable
fun AppInfoScreen(
    modifier: Modifier = Modifier
) {
    HelloEpsWhiteSheetTheme {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            val minViewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minViewportHeight)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Hero Info Card
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    )
                                    .padding(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Hello E-Attendance",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = "Smart Attendance Register · v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "A fast, reliable digital attendance register built for daily roll calls, QR code check-ins, monthly paper-style register sheets, custom columns, and instant PDF/CSV reporting.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    // Key Features Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "App Features",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                            InfoFeatureRow(
                                icon = Icons.Default.Groups,
                                iconBg = MaterialTheme.colorScheme.primaryContainer,
                                iconFg = MaterialTheme.colorScheme.onPrimaryContainer,
                                title = "Groups & Custom Columns",
                                description = "Create, rename, or delete class groups anytime and add extra columns like Phone, Shift, Course, or Remarks."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.QrCode2,
                                iconBg = MaterialTheme.colorScheme.secondaryContainer,
                                iconFg = MaterialTheme.colorScheme.onSecondaryContainer,
                                title = "Auto Student IDs & QR Cards",
                                description = "Automatically assigns unique sequential Student IDs & QR codes per group, with one-tap missing ID generation and PNG QR card downloads."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.QrCodeScanner,
                                iconBg = MaterialTheme.colorScheme.primaryContainer,
                                iconFg = MaterialTheme.colorScheme.onPrimaryContainer,
                                title = "In-Group QR Attendance Scanner",
                                description = "Scan student QR codes using the camera (or enter IDs manually) inside any group to mark attendance Present automatically."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.TableChart,
                                iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                                iconFg = MaterialTheme.colorScheme.onTertiaryContainer,
                                title = "Monthly Paper-Style Register",
                                description = "Crisp white attendance grid with slanted date headers, auto-detected months, 3-letter weekdays, and bulk day actions."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.EventBusy,
                                iconBg = MaterialTheme.colorScheme.errorContainer,
                                iconFg = MaterialTheme.colorScheme.onErrorContainer,
                                title = "Saturday Holiday & Live %",
                                description = "Saturdays default to weekly holidays (HOL) and working-day attendance percentages update live (configurable in Settings)."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.PictureAsPdf,
                                iconBg = MaterialTheme.colorScheme.secondaryContainer,
                                iconFg = MaterialTheme.colorScheme.onSecondaryContainer,
                                title = "PDF Sheet Download & CSV Export",
                                description = "Download formatted landscape PDF monthly sheets directly to Downloads or share complete CSV attendance reports."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.ManageAccounts,
                                iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                                iconFg = MaterialTheme.colorScheme.onTertiaryContainer,
                                title = "Side Profile Drawer & Settings",
                                description = "Open the slide-out profile drawer for workspace stats, quick-add actions, institute profile labels, and custom register settings."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.CloudDone,
                                iconBg = MaterialTheme.colorScheme.primaryContainer,
                                iconFg = MaterialTheme.colorScheme.onPrimaryContainer,
                                title = "Real-Time Cloud Sync",
                                description = "All groups, student IDs, and attendance records sync securely with your signed-in account."
                            )
                        }
                    }

                    // Quick Gesture & Lock Guide Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Quick Controls",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                            InfoFeatureRow(
                                icon = Icons.Default.TouchApp,
                                iconBg = MaterialTheme.colorScheme.secondaryContainer,
                                iconFg = MaterialTheme.colorScheme.onSecondaryContainer,
                                title = "Single Tap",
                                description = "Tap any unlocked cell in the Sheet or Daily tab to tick Present or untick Absent."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.Lock,
                                iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                                iconFg = MaterialTheme.colorScheme.onTertiaryContainer,
                                title = "Long Press (Lock / Unlock)",
                                description = "1st long press ticks Present & locks the cell. 2nd long press unticks Absent & unlocks it. Tap a locked cell to view quick options."
                            )
                            InfoFeatureRow(
                                icon = Icons.Default.QrCode2,
                                iconBg = MaterialTheme.colorScheme.primaryContainer,
                                iconFg = MaterialTheme.colorScheme.onPrimaryContainer,
                                title = "Tap Student ID Badge",
                                description = "Tap any student's ID badge in Daily Attendance to view or save their printable QR attendance pass."
                            )
                        }
                    }
                }

                // Bottom Attribution Footer at the very end of the Info Page
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_info_footer")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "@License: Hello EPS Education Institute",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Developer: Andy Scope",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoFeatureRow(
    icon: ImageVector,
    iconBg: Color,
    iconFg: Color,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconBg)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconFg,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
