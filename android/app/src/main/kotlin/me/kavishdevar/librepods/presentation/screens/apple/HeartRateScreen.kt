package me.kavishdevar.librepods.presentation.screens.apple

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.flow.debounce
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.data.apple.BuddyState
import me.kavishdevar.librepods.core.data.heartrate.HeartRateSample
import me.kavishdevar.librepods.core.devices.AppleSettings
import me.kavishdevar.librepods.presentation.components.primitives.StyledIconButton
import me.kavishdevar.librepods.presentation.components.primitives.StyledListItem
import me.kavishdevar.librepods.presentation.components.primitives.StyledListItemOrientation
import me.kavishdevar.librepods.presentation.components.primitives.StyledScaffold
import me.kavishdevar.librepods.presentation.components.primitives.StyledSlider
import me.kavishdevar.librepods.presentation.components.primitives.StyledToggle
import me.kavishdevar.librepods.presentation.icons.LocalIcons
import me.kavishdevar.librepods.data.app.DesignSystem
import me.kavishdevar.librepods.presentation.design.LocalDesign
import me.kavishdevar.librepods.presentation.viewmodel.AppleUiState
import me.kavishdevar.librepods.presentation.viewmodel.AppleViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HeartRateRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()

    HeartRateScreen(
        uiState = uiState,
        navigateBack = navigateBack,
        startHr = viewModel::startHr,
        stopHr = viewModel::stopHr,
        setHrRange = viewModel::setHrRange,
        updateSettings = viewModel::updateSettings
    )
}

@Composable
fun HeartRateScreen(
    uiState: AppleUiState,
    navigateBack: (() -> Unit)?,
    startHr: () -> Unit,
    stopHr: () -> Unit,
    setHrRange: (ClosedRange<Long>) -> Unit,
    updateSettings: (transform: (AppleSettings) -> AppleSettings) -> Unit,
) {
    val design = LocalDesign.current

    val state = uiState.state
    val settings = uiState.settings

    val scrollState = rememberScrollState()

    StyledScaffold(
        title = stringResource(R.string.heart_rate),
        navigateBack = navigateBack,
        actionButtons = listOf(
            { hazeInput ->
                val icon = when (state.hrmState) {
                    BuddyState.INACTIVE -> LocalIcons.current.Play
                    BuddyState.WAITING -> LocalIcons.current.Circle
                    BuddyState.ACTIVE -> LocalIcons.current.Pause
                }
                if (design.system == DesignSystem.Material) {
                    FilledTonalIconToggleButton(
                        checked = state.hrmState != BuddyState.INACTIVE,
                        onCheckedChange = { if (it) startHr() else stopHr() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(IconButtonDefaults.mediumContainerSize(IconButtonDefaults.IconButtonWidthOption.Uniform)),
                        shape = IconButtonDefaults.mediumRoundShape,
                    ) {
                        AnimatedContent(
                            icon
                        ) {
                            Icon(
                                imageVector = it,
                                contentDescription = "Start/Stop",
                                modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
                            )
                        }
                    }
                } else {
                    StyledIconButton(
                        onClick = { if (state.hrmState == BuddyState.INACTIVE) startHr() else stopHr() },
                        hazeInput = hazeInput,
                    ) {
                        AnimatedContent(
                            icon
                        ) {
                            Icon(
                                imageVector = it,
                                contentDescription = "Start/Stop",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        )
    ) { topPadding, bottomPadding ->
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(topPadding))

            val healthPermissions = rememberPermissionState(HealthPermission.getWritePermission(HeartRateRecord::class))

            val defaultSpatialSpecFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

            val fastSpatialSpecFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            val fastSpatialSpecIntOffset = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()

            AnimatedContent(
                targetState = state.hrmState,
                transitionSpec = { fadeIn(defaultSpatialSpecFloat) togetherWith fadeOut(defaultSpatialSpecFloat) },
                label = "hrm_state"
            ) { buddyState ->
                when (buddyState) {
                    BuddyState.INACTIVE -> {}
                    BuddyState.WAITING -> {
                        Text(
                            text = stringResource(R.string.waiting_ellipsis),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }

                    BuddyState.ACTIVE -> {
                        StyledListItem(
                            onClick = null,
                            content = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val bpm = state.currentHeartRate?.bpm ?: 0

                                    // make this reusable
                                    bpm.toString().forEachIndexed { index, digit ->
                                        AnimatedContent(
                                            targetState = digit,
                                            transitionSpec = {
                                                (
                                                    slideInVertically(
                                                        animationSpec = fastSpatialSpecIntOffset,
                                                        initialOffsetY = { it }
                                                    ) + fadeIn(fastSpatialSpecFloat)
                                                ) togetherWith
                                                 (
                                                     slideOutVertically(
                                                        animationSpec = fastSpatialSpecIntOffset,
                                                        targetOffsetY = { -it }
                                                    ) + fadeOut(fastSpatialSpecFloat)
                                                 )
                                            },
                                            label = "bpm_digit_$index"
                                        ) { value ->
                                            Text(
                                                text = value.toString(),
                                                style = MaterialTheme.typography.headlineMediumEmphasized
                                            )
                                        }
                                    }

                                    Text(
                                        text = " bpm",
                                        style = MaterialTheme.typography.headlineMediumEmphasized
                                    )
                                }
                            },
                            supportingContent = {
                                val locale = LocalLocale.current.platformLocale
                                val timePattern = DateFormat.getBestDateTimePattern(
                                    locale,
                                    "jms"
                                )
                                val formatter = DateTimeFormatter.ofPattern(timePattern)

                                val timeString = formatter.format(
                                    Instant.ofEpochMilli(
                                        state.currentHeartRate?.timestamp?.toEpochMilliseconds()
                                            ?: 0
                                    )
                                        .atZone(ZoneId.systemDefault())
                                )

                                Text(
                                    text = timeString,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialShapes.SoftBurst.normalized()
                                                .toShape()
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LocalIcons.current.VitalSigns,
                                        contentDescription = "vital signs",
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            },
                            orientation = StyledListItemOrientation.Vertical
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !healthPermissions.status.isGranted) {
                StyledListItem(
                    contentText = stringResource(R.string.permission_healthconnect),
                    onClick = { healthPermissions.launchPermissionRequest() },
                    supportingText = stringResource(R.string.permission_description_healthconnect),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                    MaterialShapes.SoftBurst.normalized()
                                        .toShape()
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LocalIcons.current.VitalSigns,
                                contentDescription = "vital signs",
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    orientation = StyledListItemOrientation.Vertical
                )
            }

            var selectedRange by remember { mutableStateOf(HeartRateHistoryRange.TODAY) }

            LaunchedEffect(selectedRange) {
                setHrRange(computeHeartRateRange(selectedRange))
            }

            HeartRateHistorySection(
                samples = uiState.heartRateSamples,
                selectedRange = selectedRange,
                onSelectRange = { selectedRange = it }
            )

            StyledToggle(
                label = stringResource(R.string.heart_rate_alert),
                description = stringResource(R.string.hrm_alert_description),
                checked = settings.hrmAlertEnabled,
                onCheckedChange = { enabled ->
                    updateSettings {
                        it.copy(hrmAlertEnabled = enabled)
                    }
                    if (enabled && state.hrmState == BuddyState.INACTIVE) {
                        startHr()
                    }
                },
            )

            AnimatedVisibility(
                visible = settings.hrmAlertEnabled && state.hrmState == BuddyState.INACTIVE
            ) {
                Text(
                    text = stringResource(R.string.heart_rate_alerts_disabled_warning),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            val sliderValue = remember { mutableFloatStateOf(settings.hrmAlertThreshold.toFloat()) }

            LaunchedEffect(sliderValue) {
                snapshotFlow { sliderValue.floatValue }
                    .debounce(250.milliseconds)
                    .collect { value ->
                        updateSettings {
                            it.copy(hrmAlertThreshold = value.toInt())
                        }
                    }
            }

            StyledSlider(
                label = stringResource(R.string.heart_rate_alert_threshold),
                value = sliderValue.floatValue,
                onValueChange = { sliderValue.floatValue = it },
                valueRange = 120f..200f,
                description = "${sliderValue.floatValue.roundToInt()} bpm",
                independent = true
            )

            Text(
                text = stringResource(R.string.hrm_alert_warning),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(bottomPadding))
        }
    }
}

private enum class HeartRateHistoryRange(@StringRes val labelRes: Int) {
    THIRTY_MIN(R.string.hr_range_30m),
    ONE_HOUR(R.string.hr_range_1h),
    TODAY(R.string.hr_range_today),
    SEVEN_DAYS(R.string.hr_range_7d),
}

private data class ChartPoint(
    val timestampMs: Long,
    val bpm: Int,
)

private fun computeHeartRateRange(range: HeartRateHistoryRange): LongRange {
    val nowMs = System.currentTimeMillis()
    // 预留 24 小时上界，确保监测开启后新写入的实时样本始终落在查询窗口内
    val endMs = nowMs + 24L * 60L * 60L * 1000L
    val startMs = when (range) {
        HeartRateHistoryRange.THIRTY_MIN -> nowMs - 30L * 60L * 1000L
        HeartRateHistoryRange.ONE_HOUR -> nowMs - 60L * 60L * 1000L
        HeartRateHistoryRange.TODAY -> LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        HeartRateHistoryRange.SEVEN_DAYS -> nowMs - 7L * 24L * 60L * 60L * 1000L
    }
    return startMs..endMs
}

private fun downsampleHeartRate(samples: List<HeartRateSample>, maxPoints: Int = 240): List<ChartPoint> {
    if (samples.isEmpty()) return emptyList()
    if (samples.size <= maxPoints) {
        return samples.map { ChartPoint(it.timestamp.toEpochMilliseconds(), it.bpm) }
    }
    val step = samples.size.toDouble() / maxPoints
    return List(maxPoints) { i ->
        val start = (i * step).toInt()
        val end = (((i + 1) * step).toInt()).coerceIn(start + 1, samples.size)
        val bucket = samples.subList(start, end)
        val avgTs = bucket.map { it.timestamp.toEpochMilliseconds() }.average().toLong()
        val avgBpm = bucket.map { it.bpm }.average().roundToInt()
        ChartPoint(avgTs, avgBpm)
    }
}

@Composable
private fun HeartRateHistorySection(
    samples: List<HeartRateSample>,
    selectedRange: HeartRateHistoryRange,
    onSelectRange: (HeartRateHistoryRange) -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val timeFormatter = remember(locale, selectedRange) {
        val skeleton = if (selectedRange == HeartRateHistoryRange.SEVEN_DAYS) "MMMdHm" else "Hm"
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val detailFormatter = remember(locale, selectedRange) {
        val skeleton = if (selectedRange == HeartRateHistoryRange.SEVEN_DAYS) "MMMdHms" else "Hms"
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val zoneId = remember { ZoneId.systemDefault() }

    val displayPoints = remember(samples) { downsampleHeartRate(samples) }
    var selectedIndex by remember(displayPoints) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.heart_rate_history),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeartRateHistoryRange.entries.forEach { range ->
                val isSelected = range == selectedRange
                Surface(
                    onClick = { onSelectRange(range) },
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(range.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                    )
                }
            }
        }

        if (samples.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_heart_rate_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val minBpm = remember(samples) { samples.minOf { it.bpm } }
            val maxBpm = remember(samples) { samples.maxOf { it.bpm } }
            val avgBpm = remember(samples) { samples.map { it.bpm }.average().roundToInt() }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeartRateStatTile(
                    label = stringResource(R.string.hr_stat_min),
                    value = minBpm,
                    modifier = Modifier.weight(1f)
                )
                HeartRateStatTile(
                    label = stringResource(R.string.hr_stat_avg),
                    value = avgBpm,
                    modifier = Modifier.weight(1f)
                )
                HeartRateStatTile(
                    label = stringResource(R.string.hr_stat_max),
                    value = maxBpm,
                    modifier = Modifier.weight(1f)
                )
            }

            val firstTs = samples.first().timestamp.toEpochMilliseconds()
            val lastTs = samples.last().timestamp.toEpochMilliseconds()
            val inspectedPoint = selectedIndex?.let { displayPoints.getOrNull(it) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (inspectedPoint != null) {
                    val timeText = detailFormatter.format(
                        Instant.ofEpochMilli(inspectedPoint.timestampMs).atZone(zoneId)
                    )
                    Text(
                        text = "${inspectedPoint.bpm} bpm · $timeText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.hr_sample_count, samples.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val rawMinY = ((minBpm - 5) / 10) * 10
            val rawMaxY = ((maxBpm + 14) / 10) * 10
            val minY = rawMinY.coerceAtLeast(0)
            val maxY = rawMaxY.coerceAtLeast(minY + 20)
            val midY = (minY + maxY) / 2
            val ySpan = (maxY - minY).coerceAtLeast(1)

            val domainStart = displayPoints.first().timestampMs
            val domainEnd = displayPoints.last().timestampMs
            val domainSpan = (domainEnd - domainStart).coerceAtLeast(1L)
            val gapThresholdMs = if (selectedRange == HeartRateHistoryRange.SEVEN_DAYS) {
                30L * 60L * 1000L
            } else {
                3L * 60L * 1000L
            }

            val segments = remember(displayPoints, gapThresholdMs) {
                val result = mutableListOf<MutableList<ChartPoint>>()
                for (pt in displayPoints) {
                    val lastSeg = result.lastOrNull()
                    if (lastSeg == null || pt.timestampMs - lastSeg.last().timestampMs > gapThresholdMs) {
                        result.add(mutableListOf(pt))
                    } else {
                        lastSeg.add(pt)
                    }
                }
                result
            }

            val lineColor = MaterialTheme.colorScheme.primary
            val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            val highlightBgColor = MaterialTheme.colorScheme.surfaceContainerHigh

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(34.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = maxY.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = midY.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = minY.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp)
                        .pointerInput(displayPoints, domainStart, domainSpan) {
                            fun pickNearest(x: Float) {
                                if (displayPoints.isEmpty() || size.width <= 0) return
                                if (displayPoints.size == 1) {
                                    selectedIndex = 0
                                    return
                                }
                                val targetTs = domainStart + ((x / size.width).coerceIn(0f, 1f) * domainSpan).toLong()
                                var bestIdx = 0
                                var bestDist = Long.MAX_VALUE
                                for (i in displayPoints.indices) {
                                    val dist = abs(displayPoints[i].timestampMs - targetTs)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestIdx = i
                                    }
                                }
                                selectedIndex = bestIdx
                            }

                            detectTapGestures { offset ->
                                val previous = selectedIndex
                                pickNearest(offset.x)
                                if (previous != null && previous == selectedIndex) {
                                    selectedIndex = null
                                }
                            }
                        }
                        .pointerInput(displayPoints, domainStart, domainSpan) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    if (displayPoints.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                                    change.consume()
                                    if (displayPoints.size == 1) {
                                        selectedIndex = 0
                                        return@detectHorizontalDragGestures
                                    }
                                    val targetTs = domainStart + ((change.position.x / size.width).coerceIn(0f, 1f) * domainSpan).toLong()
                                    var bestIdx = 0
                                    var bestDist = Long.MAX_VALUE
                                    for (i in displayPoints.indices) {
                                        val dist = abs(displayPoints[i].timestampMs - targetTs)
                                        if (dist < bestDist) {
                                            bestDist = dist
                                            bestIdx = i
                                        }
                                    }
                                    selectedIndex = bestIdx
                                }
                            )
                        }
                ) {
                    val chartW = size.width
                    val chartH = size.height
                    if (chartW <= 0f || chartH <= 0f) return@Canvas

                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = chartH * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(chartW, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    fun xFor(ts: Long): Float = if (displayPoints.size == 1) {
                        chartW / 2f
                    } else {
                        ((ts - domainStart).toFloat() / domainSpan.toFloat()) * chartW
                    }

                    fun yFor(bpm: Int): Float = ((maxY - bpm).toFloat() / ySpan.toFloat()) * chartH

                    val strokeSpec = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.25f),
                            lineColor.copy(alpha = 0.0f)
                        ),
                        startY = 0f,
                        endY = chartH
                    )

                    for (segment in segments) {
                        if (segment.size == 1) {
                            val pt = segment.first()
                            drawCircle(
                                color = lineColor,
                                radius = 3.5.dp.toPx(),
                                center = Offset(xFor(pt.timestampMs), yFor(pt.bpm))
                            )
                            continue
                        }
                        val linePath = Path()
                        val fillPath = Path()
                        segment.forEachIndexed { idx, pt ->
                            val x = xFor(pt.timestampMs)
                            val y = yFor(pt.bpm)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, chartH)
                                fillPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }
                        val lastX = xFor(segment.last().timestampMs)
                        fillPath.lineTo(lastX, chartH)
                        fillPath.close()

                        drawPath(path = fillPath, brush = fillBrush)
                        drawPath(path = linePath, color = lineColor, style = strokeSpec)
                    }

                    if (inspectedPoint != null) {
                        val sx = xFor(inspectedPoint.timestampMs)
                        val sy = yFor(inspectedPoint.bpm)
                        drawLine(
                            color = lineColor.copy(alpha = 0.55f),
                            start = Offset(sx, 0f),
                            end = Offset(sx, chartH),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawCircle(
                            color = highlightBgColor,
                            radius = 6.dp.toPx(),
                            center = Offset(sx, sy)
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 4.5.dp.toPx(),
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 42.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = timeFormatter.format(Instant.ofEpochMilli(firstTs).atZone(zoneId)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeFormatter.format(Instant.ofEpochMilli(lastTs).atZone(zoneId)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeartRateStatTile(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "bpm",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
