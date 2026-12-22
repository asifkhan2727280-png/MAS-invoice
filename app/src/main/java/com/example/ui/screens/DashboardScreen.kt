package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MonthlyStat
import com.example.ui.components.MetricCard
import com.example.ui.theme.AmberPartial
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onNavigateNewInvoice: () -> Unit,
    onNavigateNewQuotation: () -> Unit,
    onNavigateAllInvoices: () -> Unit,
    onNavigateAllQuotations: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigatePayments: () -> Unit,
) {
    var periodFilter by remember { mutableStateOf("Monthly") }
    val stats = state.stats
    val currentMonth = PakistanTime.currentMonthKey()
    val currentYear = PakistanTime.currentYear()

    val periodInvoices = remember(state.invoices, periodFilter) {
        if (periodFilter == "Monthly") {
            state.invoices.filter { it.monthKey == currentMonth || it.issueDate.startsWith(currentMonth) }
        } else {
            state.invoices.filter { it.yearKey == currentYear || it.issueDate.startsWith(currentYear) }
        }
    }
    val periodSales = periodInvoices.sumOf { it.netAmount }
    val periodReceived = periodInvoices.sumOf { it.amountPaid }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Hero Financial Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(NavyDeep, NavyPrimary, Color(0xFF1E3A8A)))
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = state.companySettings.companyName.ifBlank { "MAS ENGINEERING" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                                Text(
                                    text = "PKR Financial Overview  •  Asia/Karachi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBAE6FD),
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = state.activeRole.roleName,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.totalSales, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    CurrencyFormatter.pkrShort(stats.totalSales),
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.totalReceived, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    CurrencyFormatter.pkrShort(stats.totalReceived),
                                    color = Color(0xFF6EE7B7),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.totalOutstanding, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    CurrencyFormatter.pkrShort(stats.totalOutstanding),
                                    color = Color(0xFFFCA5A5),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.activeRole.canManageInvoices) {
                                Button(
                                    onClick = onNavigateNewInvoice,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = NavyPrimary),
                                    modifier = Modifier.testTag("dash_new_invoice_btn"),
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.newInvoice)
                                }
                            }
                            if (state.activeRole.canManageQuotations) {
                                OutlinedButton(
                                    onClick = onNavigateNewQuotation,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.testTag("dash_new_quotation_btn"),
                                ) {
                                    Icon(Icons.Default.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.newQuotation)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly / Yearly Toggle & Stats
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Sales vs Collection Trend", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (periodFilter == "Monthly") "Month ($currentMonth)" else "Year ($currentYear)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = periodFilter == "Monthly",
                                onClick = { periodFilter = "Monthly" },
                                label = { Text("Monthly") },
                            )
                            FilterChip(
                                selected = periodFilter == "Yearly",
                                onClick = { periodFilter = "Yearly" },
                                label = { Text("Yearly") },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("$periodFilter Sales", style = MaterialTheme.typography.labelSmall)
                                Text(CurrencyFormatter.pkr(periodSales), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            color = EmeraldPaid.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("$periodFilter Received", style = MaterialTheme.typography.labelSmall)
                                Text(CurrencyFormatter.pkr(periodReceived), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                            }
                        }
                    }

                    MonthlyTrendChart(stats.monthlyStats.take(6).reversed())
                }
            }
        }

        // KPI Grid - Invoices & Quotations
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = strings.totalInvoices,
                        value = stats.totalInvoices.toString(),
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accent = NavyPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllInvoices,
                    )
                    MetricCard(
                        title = strings.totalQuotations,
                        value = stats.totalQuotations.toString(),
                        icon = Icons.Default.Description,
                        accent = BlueAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllQuotations,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = strings.paidInvoices,
                        value = stats.paidInvoices.toString(),
                        icon = Icons.Default.CheckCircle,
                        accent = EmeraldPaid,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllInvoices,
                    )
                    MetricCard(
                        title = strings.partialPayments,
                        value = stats.partialInvoices.toString(),
                        icon = Icons.Default.Schedule,
                        accent = AmberPartial,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigatePayments,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = strings.unpaidInvoices,
                        value = "${stats.unpaidInvoices + stats.overdueInvoices} (${stats.overdueInvoices} due)",
                        icon = Icons.Default.Warning,
                        accent = CrimsonUnpaid,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllInvoices,
                    )
                    MetricCard(
                        title = strings.acceptedQuotations,
                        value = stats.acceptedQuotations.toString(),
                        icon = Icons.Default.ThumbUp,
                        accent = EmeraldPaid,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllQuotations,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = strings.pendingQuotations,
                        value = stats.pendingQuotations.toString(),
                        icon = Icons.Default.HourglassTop,
                        accent = AmberPartial,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllQuotations,
                    )
                    MetricCard(
                        title = strings.rejectedQuotations,
                        value = stats.rejectedQuotations.toString(),
                        icon = Icons.Default.TrendingUp,
                        accent = CrimsonUnpaid,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAllQuotations,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = strings.customers,
                        value = state.customers.size.toString(),
                        icon = Icons.Default.People,
                        accent = CyanHighlight,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateCustomers,
                    )
                    MetricCard(
                        title = strings.payments,
                        value = state.payments.size.toString(),
                        icon = Icons.Default.Payments,
                        accent = EmeraldPaid,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigatePayments,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MonthlyTrendChart(months: List<MonthlyStat>) {
    if (months.isEmpty()) {
        Text(
            text = "Create your first invoice to view monthly sales vs collection bars.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val maxVal = months.maxOfOrNull { maxOf(it.totalSales, it.totalReceived) }?.coerceAtLeast(1.0) ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            val groupW = size.width / months.size.coerceAtLeast(1)
            val barW = (groupW * 0.28f).coerceAtMost(28.dp.toPx())
            months.forEachIndexed { idx, stat ->
                val centerX = (idx + 0.5f) * groupW
                val salesH = ((stat.totalSales / maxVal).toFloat() * (size.height - 12f)).coerceAtLeast(4f)
                val recvH = ((stat.totalReceived / maxVal).toFloat() * (size.height - 12f)).coerceAtLeast(4f)
                drawRoundRect(
                    color = NavyPrimary,
                    topLeft = Offset(centerX - barW - 3f, size.height - salesH),
                    size = Size(barW, salesH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    color = EmeraldPaid,
                    topLeft = Offset(centerX + 3f, size.height - recvH),
                    size = Size(barW, recvH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            months.forEach { stat ->
                Text(
                    text = stat.monthKey.takeLast(5),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(NavyPrimary, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text("Sales", style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(EmeraldPaid, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text("Received", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
