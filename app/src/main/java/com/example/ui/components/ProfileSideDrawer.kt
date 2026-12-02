package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AppSettingsState
import com.example.ui.theme.HelloEpsWhiteSheetTheme

@Composable
fun ProfileSideDrawerContent(
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    settings: AppSettingsState,
    groupCount: Int,
    activeGroupName: String?,
    activeStudentCount: Int,
    workingDaysCount: Int,
    currentRoute: String,
    routeGroups: String,
    routeSettings: String,
    routeInfo: String,
    onNavigateGroups: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateInfo: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onAddStudentClick: () -> Unit,
    onScanQrClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedName = remember(userDisplayName, userEmail) {
        userDisplayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: userEmail?.substringBefore('@')
                ?.replace('.', ' ')
                ?.split(Regex("\\s+"))
                ?.joinToString(" ") { part ->
                    part.replaceFirstChar { ch -> ch.uppercaseChar() }
                }
                ?.takeIf { it.isNotEmpty() }
            ?: "Institute Educator"
    }
    val initials = remember(resolvedName) {
        resolvedName.trim()
            .split(Regex("\\s+"))
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "HE" }
    }

    HelloEpsWhiteSheetTheme {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = modifier
                .widthIn(max = 328.dp)
                .fillMaxHeight()
                .testTag("profile_side_drawer")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .navigationBarsPadding()
            ) {
                // Top Editorial Profile Header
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
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .size(62.dp)
                                        .border(
                                            2.dp,
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                            CircleShape
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (!userPhotoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = userPhotoUrl,
                                                contentDescription = "Profile photo of $resolvedName",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(62.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiary)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = resolvedName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("drawer_profile_name")
                                )
                                Text(
                                    text = userEmail ?: "Signed in with Google",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("drawer_profile_email")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = settings.teacherRoleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = settings.instituteName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerMetricPill(
                                label = "Groups",
                                value = groupCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DrawerMetricPill(
                                label = "Students",
                                value = activeStudentCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DrawerMetricPill(
                                label = "Work Days",
                                value = workingDaysCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Scrollable Navigation & Quick Add Menu
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    DrawerSectionLabel("QUICK ADD & ACTIONS")
                    Spacer(modifier = Modifier.height(4.dp))

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.AddCircleOutline, contentDescription = null) },
                        label = { Text("Create New Group", fontWeight = FontWeight.SemiBold) },
                        selected = false,
                        onClick = onCreateGroupClick,
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            unselectedIconColor = MaterialTheme.colorScheme.primary,
                            unselectedTextColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .padding(vertical = 3.dp)
                            .testTag("drawer_add_group_item")
                    )

                    if (!activeGroupName.isNullOrBlank()) {
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                            label = {
                                Text(
                                    text = "Add Student ($activeGroupName)",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selected = false,
                            onClick = onAddStudentClick,
                            modifier = Modifier
                                .padding(vertical = 3.dp)
                                .testTag("drawer_add_student_item")
                        )
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                            label = { Text("Scan Student QR", fontWeight = FontWeight.SemiBold) },
                            selected = false,
                            onClick = onScanQrClick,
                            modifier = Modifier
                                .padding(vertical = 3.dp)
                                .testTag("drawer_qr_scanner_item")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    DrawerSectionLabel("WORKSPACE")
                    Spacer(modifier = Modifier.height(4.dp))

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                        label = { Text("Groups Register", fontWeight = FontWeight.SemiBold) },
                        selected = currentRoute == routeGroups,
                        onClick = onNavigateGroups,
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("drawer_groups_item")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Settings", fontWeight = FontWeight.SemiBold) },
                        selected = currentRoute == routeSettings,
                        onClick = onNavigateSettings,
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("drawer_settings_item")
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        label = { Text("App Info & License", fontWeight = FontWeight.SemiBold) },
                        selected = currentRoute == routeInfo,
                        onClick = onNavigateInfo,
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("drawer_info_item")
                    )
                }

                // Bottom Account Sign-Out & License Footer
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSignOutClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("drawer_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign Out",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "@License: Hello EPS Education Institute",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
    )
}

@Composable
private fun DrawerMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
