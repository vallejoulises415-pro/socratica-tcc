package com.example.impulse.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ImpulseModuleData
import com.example.impulse.model.SobrietyDayStatus
import com.example.impulse.model.TokenEconomyStats
import com.example.impulse.model.TokenReward
import com.example.ui.theme.LocalPersonaColors

@Composable
fun TokenEconomyTab(
    data: ImpulseModuleData,
    stats: TokenEconomyStats,
    todayKey: String,
    discreetMode: Boolean,
    onSetDayStatus: (String, SobrietyDayStatus?) -> Unit,
    onUpdateTargetBehavior: (String) -> Unit,
    onAddReward: (title: String, description: String, costTokens: Int, onSuccess: () -> Unit) -> Unit,
    onDeleteReward: (String) -> Unit,
    onRedeemReward: (String) -> Unit,
    onOpenThoughtLogFromRelapse: () -> Unit
) {
    val personaColors = LocalPersonaColors.current
    val initialMonth = remember(todayKey) {
        val parsed = ImpulseDateUtils.parseDateKey(todayKey)
        Pair(parsed?.first ?: 2026, parsed?.second ?: 12)
    }
    var displayYear by remember { mutableIntStateOf(initialMonth.first) }
    var displayMonth by remember { mutableIntStateOf(initialMonth.second) }
    var selectedDateForDialog by remember { mutableStateOf<String?>(null) }
    var showAddRewardDialog by remember { mutableStateOf(false) }
    var showEditBehaviorDialog by remember { mutableStateOf(false) }
    var revealTarget by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Conducta que estás superando",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    data.targetBehavior.isBlank() -> "Aún sin definir — toca editar"
                                    discreetMode && !revealTarget -> "Conducta objetivo (oculta)"
                                    else -> data.targetBehavior
                                },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            if (discreetMode && data.targetBehavior.isNotBlank()) {
                                IconButton(onClick = { revealTarget = !revealTarget }) {
                                    Icon(
                                        imageVector = if (revealTarget) Icons.Outlined.VisibilityOff
                                        else Icons.Outlined.Visibility,
                                        contentDescription = "Mostrar u ocultar conducta"
                                    )
                                }
                            }
                            IconButton(onClick = { showEditBehaviorDialog = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Editar conducta objetivo"
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Racha actual",
                            value = "${stats.currentStreakDays}d",
                            accentColor = personaColors.sealGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Mejor racha",
                            value = "${stats.bestStreakDays}d",
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Días sobrios",
                            value = "${stats.totalSoberDays}",
                            accentColor = personaColors.elenaAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Fichas listas",
                            value = "${stats.availableTokens}",
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tokens_available_metric")
                        )
                    }

                    if (stats.nextMilestoneDays != null) {
                        val progress = stats.currentStreakDays.toFloat() / stats.nextMilestoneDays.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Próximo hito: ${stats.nextMilestoneDays} días",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "+${TokenEconomyStats.milestoneBonusFor(stats.nextMilestoneDays)} fichas extra",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = personaColors.sealGreen
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = personaColors.sealGreen,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Text(
                                text = "Te faltan ${stats.daysToNextMilestone} día(s) para el bono. 1 día sobrio = 1 ficha · 1 intervención TCC al día = +1 ficha bonus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "¡Has alcanzado todos los hitos de racha! Cada día sobrio sigue sumando fichas.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = personaColors.sealGreen
                        )
                    }
                }
            }
        }

        // Daily check-in
        item {
            Surface(
                color = personaColors.sealGreenContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, personaColors.sealGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Check-in de hoy (${ImpulseDateUtils.formatShortDateEs(todayKey)})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = {
                            val next = if (stats.todayStatus == SobrietyDayStatus.SOBER) null else SobrietyDayStatus.SOBER
                            onSetDayStatus(todayKey, next)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = personaColors.sealGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tokens_mark_sober_today")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (stats.todayStatus == SobrietyDayStatus.SOBER) {
                                "Día sobrio confirmado (+1 ficha)"
                            } else {
                                "Hoy me mantuve sobrio (+1 ficha)"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = { onSetDayStatus(todayKey, SobrietyDayStatus.RELAPSE) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("tokens_mark_relapse_today")
                    ) {
                        Text("Registrar tropiezo (sin culpa)")
                    }

                    if (stats.todayStatus == SobrietyDayStatus.RELAPSE) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Tus fichas ganadas no se borran. Un tropiezo es información valiosa, no un fracaso.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(onClick = onOpenThoughtLogFromRelapse) {
                                    Icon(
                                        imageVector = Icons.Outlined.Psychology,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analizar en Pensamientos Automáticos")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive monthly calendar
        item {
            MonthlySobrietyCalendar(
                year = displayYear,
                month1Based = displayMonth,
                todayKey = todayKey,
                dayStatuses = data.dayStatuses,
                onPrevMonth = {
                    val (y, m) = ImpulseDateUtils.shiftMonth(displayYear, displayMonth, -1)
                    displayYear = y
                    displayMonth = m
                },
                onNextMonth = {
                    val (y, m) = ImpulseDateUtils.shiftMonth(displayYear, displayMonth, 1)
                    displayYear = y
                    displayMonth = m
                },
                onSelectDay = { dateKey -> selectedDateForDialog = dateKey }
            )
        }

        // Rewards header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CardGiftcard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Recompensas sanas",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                TextButton(
                    onClick = { showAddRewardDialog = true },
                    modifier = Modifier.testTag("tokens_add_reward_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva")
                }
            }
        }

        items(data.rewards, key = { it.id }) { reward ->
            RewardCard(
                reward = reward,
                availableTokens = stats.availableTokens,
                onRedeem = { onRedeemReward(reward.id) },
                onDelete = if (reward.isCustom) ({ onDeleteReward(reward.id) }) else null
            )
        }

        if (data.redemptions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Últimos canjes",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(data.redemptions.take(5), key = { it.id }) { red ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(red.rewardTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = ImpulseDateUtils.formatCurrentMomentEs(red.redeemedAtMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "-${red.costTokens} fichas",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    selectedDateForDialog?.let { dateKey ->
        AlertDialog(
            onDismissRequest = { selectedDateForDialog = null },
            title = { Text(ImpulseDateUtils.formatShortDateEs(dateKey)) },
            text = {
                Text("Elige cómo quieres registrar este día en tu economía de fichas. Las fichas ya ganadas nunca se quitan por un tropiezo.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetDayStatus(dateKey, SobrietyDayStatus.SOBER)
                        selectedDateForDialog = null
                    }
                ) {
                    Text("Día sobrio")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            onSetDayStatus(dateKey, SobrietyDayStatus.RELAPSE)
                            selectedDateForDialog = null
                        }
                    ) {
                        Text("Tropiezo")
                    }
                    TextButton(
                        onClick = {
                            onSetDayStatus(dateKey, null)
                            selectedDateForDialog = null
                        }
                    ) {
                        Text("Quitar")
                    }
                }
            }
        )
    }

    if (showAddRewardDialog) {
        AddRewardDialog(
            onDismiss = { showAddRewardDialog = false },
            onConfirm = { title, desc, cost ->
                onAddReward(title, desc, cost) {
                    showAddRewardDialog = false
                }
            }
        )
    }

    if (showEditBehaviorDialog) {
        var text by remember(data.targetBehavior) { mutableStateOf(data.targetBehavior) }
        AlertDialog(
            onDismissRequest = { showEditBehaviorDialog = false },
            title = { Text("Conducta objetivo") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Conducta sexual impulsiva a superar") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTargetBehavior(text)
                        showEditBehaviorDialog = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditBehaviorDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accentColor.copy(alpha = 0.09f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthlySobrietyCalendar(
    year: Int,
    month1Based: Int,
    todayKey: String,
    dayStatuses: Map<String, SobrietyDayStatus>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (String) -> Unit
) {
    val personaColors = LocalPersonaColors.current
    val daysCount = ImpulseDateUtils.daysInMonth(year, month1Based)
    val startOffset = ImpulseDateUtils.firstWeekdayMondayBased(year, month1Based)
    val weekHeaders = listOf("L", "M", "X", "J", "V", "S", "D")
    val totalCells = startOffset + daysCount
    val rows = (totalCells + 6) / 7

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Mes anterior")
                }
                Text(
                    text = ImpulseDateUtils.monthTitleEs(year, month1Based),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Mes siguiente")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekHeaders.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val dayNum = cellIndex - startOffset + 1
                        if (dayNum !in 1..daysCount) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val dateKey = ImpulseDateUtils.formatDateKey(year, month1Based, dayNum)
                            val isFuture = dateKey > todayKey
                            val isToday = dateKey == todayKey
                            val status = dayStatuses[dateKey]

                            val bgColor = when (status) {
                                SobrietyDayStatus.SOBER -> personaColors.sealGreen
                                SobrietyDayStatus.RELAPSE -> MaterialTheme.colorScheme.tertiaryContainer
                                null -> MaterialTheme.colorScheme.surfaceContainerLow
                            }
                            val textColor = when {
                                status == SobrietyDayStatus.SOBER -> MaterialTheme.colorScheme.onPrimary
                                status == SobrietyDayStatus.RELAPSE -> MaterialTheme.colorScheme.onTertiaryContainer
                                isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(bgColor)
                                    .clickable(enabled = !isFuture) { onSelectDay(dateKey) }
                            ) {
                                Surface(
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    shape = CircleShape,
                                    border = if (isToday) {
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isToday || status != null) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = personaColors.sealGreen, label = "Sobrio")
                LegendDot(color = MaterialTheme.colorScheme.tertiaryContainer, label = "Tropiezo")
                LegendDot(color = MaterialTheme.colorScheme.surfaceContainerLow, label = "Toca un día para editar")
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RewardCard(
    reward: TokenReward,
    availableTokens: Int,
    onRedeem: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val canRedeem = availableTokens >= reward.costTokens
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (canRedeem) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (canRedeem) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Stars,
                        contentDescription = null,
                        tint = if (canRedeem) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${reward.costTokens}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (canRedeem) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(reward.title, style = MaterialTheme.typography.titleSmall)
                if (reward.description.isNotBlank()) {
                    Text(
                        text = reward.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Button(
                    onClick = onRedeem,
                    enabled = canRedeem,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Canjear", style = MaterialTheme.typography.labelMedium)
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Eliminar recompensa",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRewardDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, costTokens: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("5") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva recompensa sana") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("Nombre de la recompensa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Detalle (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Costo en fichas (1–365)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = costText.toIntOrNull()
                    when {
                        title.isBlank() -> error = "Escribe un nombre para la recompensa."
                        cost == null || cost !in 1..365 -> error = "El costo debe ser entre 1 y 365."
                        else -> onConfirm(title.trim(), description.trim(), cost)
                    }
                }
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
