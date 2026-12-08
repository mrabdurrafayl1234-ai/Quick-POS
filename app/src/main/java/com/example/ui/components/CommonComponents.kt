package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.example.R
import com.example.data.repository.DailyFinancialPoint
import com.example.data.repository.PaymentBreakdown
import com.example.data.repository.PaymentMethod
import com.example.ui.theme.ChartViolet
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.InfoSky
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.util.BarcodeGenerator
import com.example.util.Formatters
import com.example.util.ImageStorageManager
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPosTopBar(
    title: String,
    subtitle: String? = null,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onExportPdf: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (showMenuButton) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("drawer_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Open navigation menu"
                    )
                }
            }
        },
        actions = {
            if (onExportPdf != null) {
                OutlinedButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("export_pdf_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = "Export PDF",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                }
            }
            actions()
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_input",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search"
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun resolveBundledDrawableRes(imagePath: String?): Int? {
    return when (imagePath) {
        "drawable:food_beverage" -> R.drawable.img_cat_food_beverage_1796468853992
        "drawable:oils_ghee" -> R.drawable.img_cat_oils_ghee_1796468854021
        "drawable:bulk_staples" -> R.drawable.img_cat_bulk_staples_1796468854153
        "drawable:spices_dairy" -> R.drawable.img_cat_spices_dairy_1796468853943
        "drawable:household" -> R.drawable.img_cat_household_1796468854392
        else -> null
    }
}

@Composable
private fun rememberLocalFileImageBitmap(file: File?): ImageBitmap? {
    val path = file?.absolutePath
    val lastModified = file?.lastModified() ?: 0L
    val state by produceState<ImageBitmap?>(initialValue = null, path, lastModified) {
        value = if (path == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    return state
}

@Composable
fun ProductThumbnail(
    imagePath: String?,
    productName: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 52
) {
    val context = LocalContext.current
    val drawableRes = remember(imagePath) { resolveBundledDrawableRes(imagePath) }
    val file = remember(imagePath) {
        if (drawableRes != null) null
        else ImageStorageManager.resolveImageFile(context, imagePath)
    }
    val localBitmap = rememberLocalFileImageBitmap(file)

    when {
        localBitmap != null -> {
            Image(
                bitmap = localBitmap,
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(sizeDp.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
        drawableRes != null -> {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(sizeDp.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
        else -> {
            Surface(
                modifier = modifier.size(sizeDp.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = productName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size((sizeDp * 0.48f).dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProductBannerImage(
    imagePath: String?,
    productName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val drawableRes = remember(imagePath) { resolveBundledDrawableRes(imagePath) }
    val file = remember(imagePath) {
        if (drawableRes != null) null
        else ImageStorageManager.resolveImageFile(context, imagePath)
    }
    val localBitmap = rememberLocalFileImageBitmap(file)

    when {
        localBitmap != null -> {
            Image(
                bitmap = localBitmap,
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        drawableRes != null -> {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        else -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Inventory2,
                    contentDescription = productName,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
fun BarcodeCanvasView(
    code: String,
    modifier: Modifier = Modifier
) {
    val modules = remember(code) { BarcodeGenerator.encodeCode128Modules(code) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (modules.isEmpty()) return@Canvas
            val barWidth = size.width / modules.size
            modules.forEachIndexed { idx, isBar ->
                if (isBar) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(idx * barWidth, 0f),
                        size = Size(barWidth + 0.5f, size.height)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = code,
            style = MonoTextStyle.copy(color = Color.Black)
        )
    }
}

@Composable
fun RevenueProfitChartCard(
    title: String,
    points: List<DailyFinancialPoint>,
    currency: String,
    showExpensesBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot("Revenue", EmeraldPrimary)
                if (showExpensesBar) {
                    LegendDot("COGS", WarningAmber)
                    LegendDot("Expenses", ExpenseRed)
                } else {
                    LegendDot("Profit", InfoSky)
                }
            }
            Spacer(Modifier.height(14.dp))

            if (points.isEmpty() || points.all { it.revenue == 0.0 && it.expenses == 0.0 && it.grossProfit == 0.0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No activity recorded for this period",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxVal = points.maxOf {
                    maxOf(it.revenue, it.grossProfit, it.cogs, it.expenses, 1.0)
                }.toFloat()
                val gridColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val h = size.height
                    val w = size.width
                    repeat(3) { i ->
                        val y = h * (i + 1) / 4f
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                    }
                    val groupWidth = w / points.size.coerceAtLeast(1)
                    val barsPerGroup = if (showExpensesBar) 3 else 2
                    val barW = (groupWidth * 0.68f) / barsPerGroup

                    points.forEachIndexed { idx, pt ->
                        val startX = idx * groupWidth + groupWidth * 0.16f
                        val revH = ((pt.revenue.toFloat() / maxVal) * (h * 0.9f)).coerceAtLeast(2f)
                        drawRect(
                            color = EmeraldPrimary,
                            topLeft = Offset(startX, h - revH),
                            size = Size(barW - 2f, revH)
                        )
                        if (showExpensesBar) {
                            val cogsH = ((pt.cogs.toFloat() / maxVal) * (h * 0.9f)).coerceAtLeast(2f)
                            drawRect(
                                color = WarningAmber,
                                topLeft = Offset(startX + barW, h - cogsH),
                                size = Size(barW - 2f, cogsH)
                            )
                            val expH = ((pt.expenses.toFloat() / maxVal) * (h * 0.9f)).coerceAtLeast(2f)
                            drawRect(
                                color = ExpenseRed,
                                topLeft = Offset(startX + barW * 2, h - expH),
                                size = Size(barW - 2f, expH)
                            )
                        } else {
                            val profH = ((pt.grossProfit.coerceAtLeast(0.0).toFloat() / maxVal) * (h * 0.9f)).coerceAtLeast(2f)
                            drawRect(
                                color = InfoSky,
                                topLeft = Offset(startX + barW, h - profH),
                                size = Size(barW - 2f, profH)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val step = (points.size / 4).coerceAtLeast(1)
                    points.forEachIndexed { idx, pt ->
                        if (idx == 0 || idx == points.lastIndex || idx % step == 0) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                val peak = points.maxOf { it.revenue }
                Text(
                    text = "Peak day revenue: ${Formatters.currency(peak, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PaymentDonutChartCard(
    breakdown: List<PaymentBreakdown>,
    currency: String,
    modifier: Modifier = Modifier
) {
    val total = breakdown.sumOf { it.amount }
    val colors = mapOf(
        PaymentMethod.CASH to EmeraldPrimary,
        PaymentMethod.CARD to InfoSky,
        PaymentMethod.MOBILE to ChartViolet
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Payment Methods", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 22.dp.toPx()
                        if (total <= 0.0) {
                            drawArc(
                                color = emptyTrackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW)
                            )
                        } else {
                            var startAngle = -90f
                            breakdown.forEach { item ->
                                val sweep = (item.shareFraction * 360f).coerceAtLeast(0f)
                                if (sweep > 0f) {
                                    drawArc(
                                        color = colors[item.method] ?: EmeraldPrimary,
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweep
                                }
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${breakdown.sumOf { it.count }}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Orders",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    breakdown.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(colors[item.method] ?: EmeraldPrimary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${item.method.label} (${item.count})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                text = Formatters.currency(item.amount, currency),
                                style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfitTrendCard(
    points: List<DailyFinancialPoint>,
    currency: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Profit Trend (Net Profit)", style = MaterialTheme.typography.titleMedium)
                val netSum = points.sumOf { it.netProfit }
                Text(
                    text = Formatters.currency(netSum, currency),
                    style = MonoTextStyle.copy(
                        color = if (netSum >= 0) ProfitGreen else ExpenseRed,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(Modifier.height(14.dp))
            if (points.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No data in selected date range",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val minVal = points.minOf { it.netProfit }.coerceAtMost(0.0).toFloat()
                val maxVal = points.maxOf { it.netProfit }.coerceAtLeast(1.0).toFloat()
                val span = (maxVal - minVal).coerceAtLeast(1f)
                val axisColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    val h = size.height
                    val w = size.width
                    val zeroY = h - ((0f - minVal) / span) * (h * 0.85f) - h * 0.08f
                    drawLine(axisColor, Offset(0f, zeroY), Offset(w, zeroY), strokeWidth = 2f)

                    val stepX = if (points.size > 1) w / (points.size - 1) else w
                    val path = Path()
                    val coords = points.mapIndexed { i, pt ->
                        val x = if (points.size == 1) w / 2f else i * stepX
                        val y = h - ((pt.netProfit.toFloat() - minVal) / span) * (h * 0.85f) - h * 0.08f
                        Offset(x, y)
                    }
                    coords.forEachIndexed { idx, offset ->
                        if (idx == 0) path.moveTo(offset.x, offset.y)
                        else path.lineTo(offset.x, offset.y)
                    }
                    drawPath(
                        path = path,
                        color = EmeraldPrimary,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    coords.forEachIndexed { idx, ptOffset ->
                        val dotColor = if (points[idx].netProfit >= 0) ProfitGreen else ExpenseRed
                        drawCircle(dotColor, radius = 4.5.dp.toPx(), center = ptOffset)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private data class ScrollerMetrics(
    val canScroll: Boolean,
    val thumbSizeFraction: Float,
    val thumbOffsetFraction: Float
)

@Composable
fun VerticalGridScroller(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    testTag: String = "grid_scroller"
) {
    val scope = rememberCoroutineScope()
    val metrics by remember(gridState) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            val totalItems = layoutInfo.totalItemsCount
            val canScroll = gridState.canScrollBackward || gridState.canScrollForward
            if (!canScroll || totalItems == 0 || visibleItems.isEmpty()) {
                ScrollerMetrics(false, 1f, 0f)
            } else {
                val columns = (visibleItems.maxOfOrNull { it.column }?.plus(1) ?: 1).coerceAtLeast(1)
                val totalRows = ((totalItems + columns - 1) / columns).coerceAtLeast(1)
                val firstItem = visibleItems.first()
                val avgRowPitchPx = (visibleItems.groupBy { it.row }.values
                    .map { rowItems -> rowItems.maxOf { it.size.height } }
                    .average().toFloat() + layoutInfo.mainAxisItemSpacing.toFloat()).coerceAtLeast(1f)
                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                    .toFloat().coerceAtLeast(1f)
                val visibleRowSpan = (viewportHeight / avgRowPitchPx).coerceIn(0.5f, totalRows.toFloat())
                val thumbFraction = (visibleRowSpan / totalRows.toFloat()).coerceIn(0.14f, 0.92f)
                val maxScrollRows = (totalRows - visibleRowSpan).coerceAtLeast(0.01f)
                val currentTopRow = (firstItem.row + (-firstItem.offset.y.toFloat() / avgRowPitchPx))
                    .coerceIn(0f, maxScrollRows)
                val progress = when {
                    !gridState.canScrollBackward -> 0f
                    !gridState.canScrollForward -> 1f
                    else -> (currentTopRow / maxScrollRows).coerceIn(0f, 1f)
                }
                ScrollerMetrics(
                    canScroll = true,
                    thumbSizeFraction = thumbFraction,
                    thumbOffsetFraction = progress * (1f - thumbFraction)
                )
            }
        }
    }

    InteractiveVerticalScroller(
        metrics = metrics,
        isScrolling = gridState.isScrollInProgress,
        modifier = modifier,
        testTag = testTag,
        onScrollToProgress = { progress ->
            scope.launch {
                val layoutInfo = gridState.layoutInfo
                val visibleItems = layoutInfo.visibleItemsInfo
                val totalItems = layoutInfo.totalItemsCount
                if (totalItems > 0 && visibleItems.isNotEmpty()) {
                    when {
                        progress <= 0.005f -> gridState.scrollToItem(0, 0)
                        progress >= 0.995f -> gridState.scrollToItem((totalItems - 1).coerceAtLeast(0))
                        else -> {
                            val columns = (visibleItems.maxOfOrNull { it.column }?.plus(1) ?: 1).coerceAtLeast(1)
                            val totalRows = ((totalItems + columns - 1) / columns).coerceAtLeast(1)
                            val avgRowPitchPx = (visibleItems.groupBy { it.row }.values
                                .map { rowItems -> rowItems.maxOf { it.size.height } }
                                .average().toFloat() + layoutInfo.mainAxisItemSpacing.toFloat()).coerceAtLeast(1f)
                            val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                                .toFloat().coerceAtLeast(1f)
                            val visibleRowSpan = (viewportHeight / avgRowPitchPx).coerceIn(0.5f, totalRows.toFloat())
                            val maxScrollRows = (totalRows - visibleRowSpan).coerceAtLeast(0.01f)
                            val targetRowFloat = (progress * maxScrollRows).coerceIn(0f, (totalRows - 1).toFloat())
                            val targetRow = targetRowFloat.toInt().coerceIn(0, totalRows - 1)
                            val offsetPx = ((targetRowFloat - targetRow) * avgRowPitchPx).roundToInt().coerceAtLeast(0)
                            gridState.scrollToItem((targetRow * columns).coerceIn(0, totalItems - 1), offsetPx)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun VerticalListScroller(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    testTag: String = "list_scroller"
) {
    val scope = rememberCoroutineScope()
    val metrics by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            val totalItems = layoutInfo.totalItemsCount
            val canScroll = listState.canScrollBackward || listState.canScrollForward
            if (!canScroll || totalItems == 0 || visibleItems.isEmpty()) {
                ScrollerMetrics(false, 1f, 0f)
            } else {
                val firstItem = visibleItems.first()
                val avgPitchPx = (visibleItems.map { it.size }.average().toFloat() +
                    layoutInfo.mainAxisItemSpacing.toFloat()).coerceAtLeast(1f)
                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                    .toFloat().coerceAtLeast(1f)
                val visibleSpan = (viewportHeight / avgPitchPx).coerceIn(0.5f, totalItems.toFloat())
                val thumbFraction = (visibleSpan / totalItems.toFloat()).coerceIn(0.14f, 0.92f)
                val maxScrollItems = (totalItems - visibleSpan).coerceAtLeast(0.01f)
                val currentTop = (firstItem.index + (-firstItem.offset.toFloat() / avgPitchPx))
                    .coerceIn(0f, maxScrollItems)
                val progress = when {
                    !listState.canScrollBackward -> 0f
                    !listState.canScrollForward -> 1f
                    else -> (currentTop / maxScrollItems).coerceIn(0f, 1f)
                }
                ScrollerMetrics(
                    canScroll = true,
                    thumbSizeFraction = thumbFraction,
                    thumbOffsetFraction = progress * (1f - thumbFraction)
                )
            }
        }
    }

    InteractiveVerticalScroller(
        metrics = metrics,
        isScrolling = listState.isScrollInProgress,
        modifier = modifier,
        testTag = testTag,
        onScrollToProgress = { progress ->
            scope.launch {
                val layoutInfo = listState.layoutInfo
                val visibleItems = layoutInfo.visibleItemsInfo
                val totalItems = layoutInfo.totalItemsCount
                if (totalItems > 0 && visibleItems.isNotEmpty()) {
                    when {
                        progress <= 0.005f -> listState.scrollToItem(0, 0)
                        progress >= 0.995f -> listState.scrollToItem((totalItems - 1).coerceAtLeast(0))
                        else -> {
                            val avgPitchPx = (visibleItems.map { it.size }.average().toFloat() +
                                layoutInfo.mainAxisItemSpacing.toFloat()).coerceAtLeast(1f)
                            val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                                .toFloat().coerceAtLeast(1f)
                            val visibleSpan = (viewportHeight / avgPitchPx).coerceIn(0.5f, totalItems.toFloat())
                            val maxScrollItems = (totalItems - visibleSpan).coerceAtLeast(0.01f)
                            val targetFloat = (progress * maxScrollItems).coerceIn(0f, (totalItems - 1).toFloat())
                            val targetIndex = targetFloat.toInt().coerceIn(0, totalItems - 1)
                            val offsetPx = ((targetFloat - targetIndex) * avgPitchPx).roundToInt().coerceAtLeast(0)
                            listState.scrollToItem(targetIndex, offsetPx)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun VerticalScrollBar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    testTag: String = "column_scroller"
) {
    val scope = rememberCoroutineScope()
    val metrics by remember(scrollState) {
        derivedStateOf {
            val maxVal = scrollState.maxValue
            if (maxVal <= 0) {
                ScrollerMetrics(false, 1f, 0f)
            } else {
                val viewport = scrollState.viewportSize.toFloat().coerceAtLeast(1f)
                val totalContent = viewport + maxVal.toFloat()
                val thumbFraction = (viewport / totalContent).coerceIn(0.16f, 0.92f)
                val progress = (scrollState.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                ScrollerMetrics(
                    canScroll = true,
                    thumbSizeFraction = thumbFraction,
                    thumbOffsetFraction = progress * (1f - thumbFraction)
                )
            }
        }
    }

    InteractiveVerticalScroller(
        metrics = metrics,
        isScrolling = scrollState.isScrollInProgress,
        modifier = modifier,
        testTag = testTag,
        onScrollToProgress = { progress ->
            scope.launch {
                val target = (progress * scrollState.maxValue).roundToInt().coerceIn(0, scrollState.maxValue)
                scrollState.scrollTo(target)
            }
        }
    )
}

@Composable
private fun InteractiveVerticalScroller(
    metrics: ScrollerMetrics,
    isScrolling: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
    onScrollToProgress: (Float) -> Unit
) {
    if (!metrics.canScroll) return

    var isDragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging || isScrolling) 7.dp else 5.dp,
        label = "scroller_thumb_width"
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (isDragging || isScrolling) 1f else 0.78f,
        label = "scroller_alpha"
    )

    val minThumbPx = with(density) { 36.dp.toPx() }
    val rawThumbHeightPx = trackHeightPx * metrics.thumbSizeFraction
    val thumbHeightPx = rawThumbHeightPx.coerceAtLeast(minThumbPx).coerceAtMost(trackHeightPx.toFloat())
    val availableTravelPx = (trackHeightPx.toFloat() - thumbHeightPx).coerceAtLeast(1f)
    val thumbRangeDenominator = (1f - metrics.thumbSizeFraction).coerceAtLeast(0.001f)
    val normalizedOffset = (metrics.thumbOffsetFraction / thumbRangeDenominator).coerceIn(0f, 1f)
    val thumbOffsetPx = (normalizedOffset * availableTravelPx).roundToInt()

    fun yToProgress(pointerY: Float): Float {
        val centeredTop = pointerY - thumbHeightPx / 2f
        return (centeredTop / availableTravelPx).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .width(22.dp)
            .fillMaxHeight()
            .alpha(trackAlpha)
            .semantics { contentDescription = "Scroll bar" }
            .testTag(testTag)
            .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(metrics.thumbSizeFraction, trackHeightPx) {
                detectTapGestures { offset ->
                    onScrollToProgress(yToProgress(offset.y))
                }
            }
            .pointerInput(metrics.thumbSizeFraction, trackHeightPx) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onScrollToProgress(yToProgress(offset.y))
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        onScrollToProgress(yToProgress(change.position.y))
                    }
                )
            },
        contentAlignment = Alignment.TopEnd
    ) {
        // Subtle vertical track
        Box(
            modifier = Modifier
                .padding(end = 3.dp)
                .width(thumbWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        )

        // Draggable thumb pill
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbOffsetPx) }
                .padding(end = 3.dp)
                .width(thumbWidth)
                .height(with(density) { thumbHeightPx.toDp() })
                .clip(CircleShape)
                .background(
                    if (isDragging) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                )
        )
    }
}

