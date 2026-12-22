package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CompanySettings
import com.example.ui.theme.AmberPartial
import com.example.ui.theme.AmberPartialBg
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.CrimsonUnpaidBg
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.EmeraldPaidBg
import com.example.ui.theme.IndigoConverted
import com.example.ui.theme.IndigoConvertedBg
import com.example.ui.theme.NavyPrimary
import com.example.util.DocumentThemeUtils
import com.example.util.ImageEncodingUtils

@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val norm = status.lowercase()
    val (bg, fg) = when (norm) {
        "paid", "accepted" -> EmeraldPaidBg to EmeraldPaid
        "partial", "pending", "sent" -> AmberPartialBg to AmberPartial
        "unpaid", "overdue", "rejected" -> CrimsonUnpaidBg to CrimsonUnpaid
        "converted" -> IndigoConvertedBg to IndigoConverted
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = status.uppercase(),
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_input",
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = "Search")
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        },
        placeholder = { Text(placeholder) },
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = CrimsonUnpaid, contentColor = Color.White)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("confirm_dialog_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun DocumentLogoView(
    logoBase64: String,
    companyName: String = "MAS ENGINEERING",
    size: Dp = 64.dp,
) {
    val bitmap = remember(logoBase64) { ImageEncodingUtils.decodeBase64ToImageBitmap(logoBase64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "$companyName Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(width = size * 1.35f, height = size)
                .clip(RoundedCornerShape(6.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(width = size * 1.4f, height = size * 0.9f)
                .background(NavyPrimary, RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "MAS",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                )
                Text(
                    text = "ENGINEERING",
                    color = Color(0xFF38BDF8),
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.sp,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}

@Composable
fun SignatureImageView(signatureBase64: String, modifier: Modifier = Modifier) {
    val bitmap = remember(signatureBase64) { ImageEncodingUtils.decodeBase64ToImageBitmap(signatureBase64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Authorized Signature",
            contentScale = ContentScale.Fit,
            modifier = modifier.height(42.dp),
        )
    }
}

@Composable
fun StampImageView(
    stampBase64: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 56.dp,
) {
    val bitmap = remember(stampBase64) { ImageEncodingUtils.decodeBase64ToImageBitmap(stampBase64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Company Official Stamp",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}

fun resolveComposeFontFamily(familyName: String): androidx.compose.ui.text.font.FontFamily = when (familyName) {
    "Serif" -> androidx.compose.ui.text.font.FontFamily.Serif
    "Monospace" -> com.example.ui.theme.MonoFontFamily
    "PlusJakarta" -> com.example.ui.theme.DisplayFontFamily
    "Inter" -> com.example.ui.theme.BodyFontFamily
    else -> androidx.compose.ui.text.font.FontFamily.SansSerif
}

fun resolveComposeFontWeight(weightName: String): FontWeight = when (weightName) {
    "Normal" -> FontWeight.Normal
    "Medium" -> FontWeight.Medium
    "ExtraBold" -> FontWeight.ExtraBold
    else -> FontWeight.Bold
}

fun parseHexColorSafe(hex: String, fallback: Color = NavyPrimary): Color {
    return try {
        val clean = hex.trim()
        if (clean.isEmpty()) fallback else Color(android.graphics.Color.parseColor(clean))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun CompanyTitleHeaderView(
    company: CompanySettings,
    modifier: Modifier = Modifier,
    overrideColor: Color? = null,
) {
    val bannerBitmap = remember(company.titleBannerBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(company.titleBannerBase64)
    }
    if (bannerBitmap != null) {
        Image(
            bitmap = bannerBitmap,
            contentDescription = "${company.companyName} Title Banner",
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp),
        )
    } else {
        Text(
            text = company.companyName.ifBlank { "MAS Engineering" },
            fontSize = company.titleFontSize.coerceIn(14.0, 40.0).sp,
            fontWeight = resolveComposeFontWeight(company.titleFontWeight),
            fontFamily = resolveComposeFontFamily(company.titleFontFamily),
            color = overrideColor ?: parseHexColorSafe(company.titleColorHex),
            lineHeight = (company.titleFontSize.coerceIn(14.0, 40.0) + 4.0).sp,
            modifier = modifier,
        )
    }
}

@Composable
fun DocumentWatermarkBackground(
    company: CompanySettings,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (!company.watermarkEnabled) return
    val logoBitmap = remember(company.logoBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(company.logoBase64)
    }
    // Non-interactive centered background watermark at 20% opacity (0.2f) and 45-degree angle
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = DocumentThemeUtils.WATERMARK_OPACITY
                rotationZ = DocumentThemeUtils.WATERMARK_ANGLE_DEGREES
            }
            .testTag("document_watermark_logo"),
        contentAlignment = Alignment.Center,
    ) {
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(210.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(width = 200.dp, height = 130.dp)
                    .border(3.dp, accentColor, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "MAS",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                    )
                    Text(
                        text = "ENGINEERING",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp,
                        color = accentColor,
                    )
                }
            }
        }
    }
}

@Composable
fun PaginationFooter(
    currentCount: Int,
    totalCount: Int,
    onLoadMore: () -> Unit,
) {
    if (currentCount < totalCount) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = onLoadMore) {
                Text("Load More ($currentCount / $totalCount)")
            }
        }
    }
}
