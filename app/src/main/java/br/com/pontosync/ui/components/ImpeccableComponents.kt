package br.com.pontosync.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DailyPunch
import br.com.pontosync.domain.model.DayType
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularMonospaceStyle
import br.com.pontosync.ui.theme.TabularNumberStyle
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

object ImpeccableMotion {
    const val FAST_MS = 150
    const val STANDARD_MS = 200
    val StandardEasing = FastOutSlowInEasing
}

object HumanDateFormatter {
    private val ptBr = Locale("pt", "BR")
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", ptBr)
    private val brFullFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBr)
    private val shortDayMonthFmt = DateTimeFormatter.ofPattern("dd MMM", ptBr)
    private val dayOfWeekShortFmt = DateTimeFormatter.ofPattern("EEE", ptBr)

    fun formatYearMonth(yearMonthIso: String): String {
        val parsed = runCatching { YearMonth.parse(yearMonthIso) }.getOrNull() ?: return yearMonthIso
        return parsed.atDay(1).format(monthYearFmt).replaceFirstChar { it.uppercase(ptBr) }
    }

    fun formatBrDate(isoDate: String): String {
        return runCatching { LocalDate.parse(isoDate).format(brFullFmt) }.getOrDefault(isoDate)
    }

    fun formatShortDate(isoDate: String): String {
        return runCatching {
            LocalDate.parse(isoDate).format(shortDayMonthFmt).replace(".", "")
        }.getOrDefault(isoDate)
    }

    fun formatShortWeekday(isoDate: String): String {
        return runCatching {
            LocalDate.parse(isoDate).format(dayOfWeekShortFmt)
                .replace(".", "")
                .replaceFirstChar { it.uppercase(ptBr) }
        }.getOrDefault("")
    }
}

/**
 * Superfície editorial plana em papel algodão com borda hairline de 1dp e zero sombra artificial.
 */
@Composable
fun EditorialSheet(
    modifier: Modifier = Modifier,
    containerColor: Color = PontoSyncThemeDefaults.palette.surface,
    borderColor: Color = PontoSyncThemeDefaults.palette.hairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun EditorialHairline(
    modifier: Modifier = Modifier,
    color: Color = PontoSyncThemeDefaults.palette.hairline
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = color
    )
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = PontoSyncThemeDefaults.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.inkPrimary
        )
        trailing?.invoke()
    }
}

/**
 * Botão primário tátil em tinta carbono (Light) / marfim (Dark) — única ação principal da tela.
 */
@Composable
fun PrimaryInkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val palette = PontoSyncThemeDefaults.palette
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.actionPrimary,
            contentColor = palette.onActionPrimary,
            disabledContainerColor = palette.surfaceSubtle,
            disabledContentColor = palette.inkMuted
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/**
 * Aviso inline sóbrio com filete lateral de acento, sem blocos pastéis saturados.
 */
@Composable
fun EditorialStatusBanner(
    message: String,
    isError: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val palette = PontoSyncThemeDefaults.palette
    val accent = if (isError) palette.debit else palette.credit
    val wash = if (isError) palette.debitWash else palette.creditWash

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = wash,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = accent,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Filete proporcional discreto (5dp) para leitura instantânea da composição do banco de horas.
 */
@Composable
fun EditorialProportionStrip(
    report: OverallBalanceReport,
    modifier: Modifier = Modifier
) {
    val palette = PontoSyncThemeDefaults.palette
    val totalPool = max(1, report.totalCreditMinutesV154).toFloat()
    val delayFraction = (report.totalDelayMinutesD036 / totalPool).coerceIn(0f, 1f)
    val compFraction = ((report.totalCompensatedMinutesC502 + report.plannedCompensationMinutes) / totalPool)
        .coerceIn(0f, 1f - delayFraction)
    val availFraction = (1f - delayFraction - compFraction).coerceIn(0f, 1f)

    val semanticsLabel = "Composição das horas extras: " +
        "${DurationFormatter.formatUnsignedMinutes(report.availableMinutesToSchedule)} livres, " +
        "${DurationFormatter.formatUnsignedMinutes(report.totalCompensatedMinutesC502 + report.plannedCompensationMinutes)} compensadas ou agendadas, " +
        "${DurationFormatter.formatUnsignedMinutes(report.totalDelayMinutesD036)} em atrasos."

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .graphicsLayer()
            .semantics { contentDescription = semanticsLabel }
    ) {
        val w = size.width
        val h = size.height
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = palette.surfaceSubtle, size = Size(w, h), cornerRadius = r)

        val availW = w * availFraction
        val compW = w * compFraction
        val delayW = w * delayFraction

        if (availW > 0f) {
            drawRoundRect(color = palette.credit, topLeft = Offset(0f, 0f), size = Size(availW, h), cornerRadius = r)
        }
        if (compW > 0f) {
            drawRect(color = palette.scheduled, topLeft = Offset(availW, 0f), size = Size(compW, h))
        }
        if (delayW > 0f) {
            drawRoundRect(
                color = palette.debit,
                topLeft = Offset(availW + compW, 0f),
                size = Size(delayW, h),
                cornerRadius = r
            )
        }
    }
}

/**
 * Tabela enxuta de batidas diárias com alinhamento tabular limpo.
 */
@Composable
fun PunchLogList(
    punches: List<DailyPunch>,
    modifier: Modifier = Modifier
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        punches.forEach { punch ->
            val shortDay = punch.date.take(5)
            val isHolidayObs = punch.observation.contains("feriado", ignoreCase = true)
            val tag = when {
                isHolidayObs -> "FER"
                punch.dayType == DayType.DSR -> "DSR"
                punch.dayType == DayType.COM -> "COM"
                else -> null
            }
            val punchTimes = punch.allPunches.joinToString("  ").ifEmpty { "—" }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = shortDay,
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Medium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = punch.dayOfWeek.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                        modifier = Modifier.width(30.dp)
                    )
                    if (tag != null) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isHolidayObs) palette.holidayWash else palette.surfaceSubtle,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHolidayObs) palette.holiday else palette.inkSecondary
                            )
                        }
                    }
                }
                Text(
                    text = punchTimes,
                    style = MaterialTheme.typography.bodySmall.merge(TabularMonospaceStyle),
                    color = if (punch.allPunches.isEmpty()) palette.inkMuted else palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
