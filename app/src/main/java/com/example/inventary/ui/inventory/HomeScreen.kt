package com.example.inventary.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.ui.theme.*
import com.example.inventary.ui.util.LocalCurrency
import com.example.inventary.ui.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: InventoryViewModel,
    onOpenDrawer: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToLotes: () -> Unit,
    onNavigateToAddProduct: () -> Unit = {},
    onNavigateToAddLote: () -> Unit = {},
    onNavigateToSales: () -> Unit = {},
    onNavigateToStatistics: () -> Unit,
    onNavigateToExpenses: () -> Unit = {},
    onNavigateToTeamBusiness: () -> Unit = {},
    onNavigateToScanner: () -> Unit,
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToProductDetail: (Long) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val activeNegocioNombre by viewModel.activeNegocioNombre.collectAsStateWithLifecycle()
    val canViewFinancialCosts by viewModel.canViewFinancialCosts.collectAsStateWithLifecycle()
    val valorInventario by viewModel.valorTotalInventario.collectAsStateWithLifecycle()
    val ingresosHoy by viewModel.ingresosHoy.collectAsStateWithLifecycle()
    val cantidadVentasHoy by viewModel.cantidadVentasHoy.collectAsStateWithLifecycle()
    val gananciaHoy by viewModel.gananciaHoy.collectAsStateWithLifecycle()
    val productosAgotados by viewModel.productosAgotados.collectAsStateWithLifecycle()
    val productosBajoStock by viewModel.productosBajoStock.collectAsStateWithLifecycle()
    val lotesPorVencer by viewModel.lotesPorVencer.collectAsStateWithLifecycle()
    val ultimosDiasBalance by viewModel.ultimosDiasBalance.collectAsStateWithLifecycle()

    val totalAlertas = productosAgotados.size + productosBajoStock.size + lotesPorVencer.size
    val hasOutOfStock = productosAgotados.isNotEmpty()

    val currency = LocalCurrency.current
    val dateFormat = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()) }
    val dayItemFormat = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }
    val todayFormatted = dateFormat.format(Date()).replaceFirstChar { it.uppercase() }

    val (todayStartMillis, yesterdayStartMillis) = remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, -1)
        val yesterday = cal.timeInMillis
        today to yesterday
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.home_greeting, currentUser?.nombre_usuario ?: stringResource(R.string.default_user)),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!activeNegocioNombre.isNullOrBlank()) {
                                Text(
                                    text = activeNegocioNombre ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = " • ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = todayFormatted,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.drawer_open_cd))
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToScanner) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = stringResource(R.string.home_action_scan),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onNavigateToNotifications) {
                        BadgedBox(
                            badge = {
                                if (totalAlertas > 0) {
                                    Badge(
                                        containerColor = if (hasOutOfStock) StockEmpty else StockLow,
                                        contentColor = Color.White
                                    ) {
                                        Text(if (totalAlertas > 99) "99+" else totalAlertas.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = stringResource(R.string.notifications_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Tarjeta Principal: Resumen de Hoy (Hero Card / UI-07 sin doble tono)
            item {
                val heroBgColor = MaterialTheme.colorScheme.primaryContainer
                    .copy(alpha = 0.32f)
                    .compositeOver(MaterialTheme.colorScheme.surface)

                Card(
                    onClick = onNavigateToStatistics,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = heroBgColor),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PointOfSale,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.home_today_summary),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.home_reports_link),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = formatMoney(ingresosHoy, currency),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.home_tickets_today, cantidadVentasHoy),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canViewFinancialCosts && ingresosHoy > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StockGoodBg
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_profit_badge, formatMoney(gananciaHoy, currency)),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = StockGood,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Resumen Operativo (UI-08: solo Inversión en Lotes para PROPIETARIO/ADMIN; oculto para VENDEDOR/VISITANTE)
            if (canViewFinancialCosts) {
                item {
                    Text(
                        text = stringResource(R.string.home_operational_summary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KpiCard(
                        title = stringResource(R.string.home_kpi_investment),
                        value = formatMoney(valorInventario, currency),
                        caption = stringResource(R.string.home_kpi_total_valuation),
                        icon = Icons.Filled.Paid,
                        iconColor = AmberTertiaryLight,
                        backgroundColor = AmberTertiaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateToLotes
                    )
                }
            }

            // 3. Accesos Complementarios (sin repetir destinos de la barra inferior / UI-06)
            item {
                Text(
                    text = stringResource(R.string.home_complementary_actions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickActionButton(
                        icon = Icons.Filled.BarChart,
                        label = stringResource(R.string.home_action_reports),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onNavigateToStatistics
                    )
                    QuickActionButton(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        label = stringResource(R.string.home_action_expenses),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onNavigateToExpenses
                    )
                    QuickActionButton(
                        icon = Icons.Filled.QrCodeScanner,
                        label = stringResource(R.string.home_action_scan),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onNavigateToScanner
                    )
                    QuickActionButton(
                        icon = Icons.Filled.Groups,
                        label = stringResource(R.string.home_action_team),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onNavigateToTeamBusiness
                    )
                }
            }

            // 4. Últimos días (DASH-01: Flujo neto diario minimalista)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_days),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToStatistics) {
                        Text(stringResource(R.string.home_view_all))
                    }
                }
            }

            if (ultimosDiasBalance.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_no_daily_activity_msg),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(ultimosDiasBalance, key = { it.dayStartMillis }) { item ->
                    val dayLabel = when (item.dayStartMillis) {
                        todayStartMillis -> stringResource(R.string.day_today)
                        yesterdayStartMillis -> stringResource(R.string.day_yesterday)
                        else -> dayItemFormat.format(Date(item.dayStartMillis))
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    }

                    val precisionFactor = if (currency.decimales > 0) 10.0.pow(currency.decimales) else 1.0
                    val roundedNet = round(item.flujoNeto * precisionFactor) / precisionFactor

                    val (amountText, amountColor, trendIcon, trendBg) = when {
                        roundedNet > 0.0 -> Tuple4(
                            "+${formatMoney(roundedNet, currency)}",
                            StockGood,
                            Icons.AutoMirrored.Filled.TrendingUp,
                            StockGoodBg
                        )
                        roundedNet < 0.0 -> Tuple4(
                            "-${formatMoney(-roundedNet, currency)}",
                            StockEmpty,
                            Icons.AutoMirrored.Filled.TrendingDown,
                            StockEmptyBg
                        )
                        else -> Tuple4(
                            formatMoney(0.0, currency),
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            Icons.Filled.Remove,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToStatistics() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(trendBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = trendIcon,
                                        contentDescription = null,
                                        tint = amountColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = amountText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = amountColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    iconColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(backgroundColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
