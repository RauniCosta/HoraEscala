package br.com.pontosync.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.MonthBalanceSummary
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.theme.AmberDebitContainerLight
import br.com.pontosync.ui.theme.AmberDebitLight
import br.com.pontosync.ui.theme.EmeraldCreditContainerLight
import br.com.pontosync.ui.theme.EmeraldCreditLight
import br.com.pontosync.ui.theme.PurpleHolidayContainerLight
import br.com.pontosync.ui.theme.PurpleHolidayLight
import br.com.pontosync.ui.theme.SlateCompensatedContainerLight
import br.com.pontosync.ui.theme.SlateCompensatedLight
import kotlin.math.max

/**
 * Identificação Tripla Obrigatória (Ícone + Rótulo + Cor) da skill /ui-ux-pro-max.
 */
data class VerbaVisualStyle(
    val icon: ImageVector,
    val badgeTitle: String,
    val containerColor: Color,
    val contentColor: Color
)

fun resolveVerbaVisualStyle(code: VerbaCode): VerbaVisualStyle {
    return when (code) {
        VerbaCode.V154 -> VerbaVisualStyle(
            icon = Icons.AutoMirrored.Filled.TrendingUp,
            badgeTitle = "V154 Extra 100%",
            containerColor = EmeraldCreditContainerLight,
            contentColor = EmeraldCreditLight
        )
        VerbaCode.D036 -> VerbaVisualStyle(
            icon = Icons.Default.WarningAmber,
            badgeTitle = "D036 Atrasos",
            containerColor = AmberDebitContainerLight,
            contentColor = AmberDebitLight
        )
        VerbaCode.C502 -> VerbaVisualStyle(
            icon = Icons.Default.CheckCircleOutline,
            badgeTitle = "C502 Compensado",
            containerColor = SlateCompensatedContainerLight,
            contentColor = SlateCompensatedLight
        )
        VerbaCode.V171 -> VerbaVisualStyle(
            icon = Icons.Default.NightsStay,
            badgeTitle = "V171 Ad. Noturno",
            containerColor = PurpleHolidayContainerLight,
            contentColor = PurpleHolidayLight
        )
        VerbaCode.V003 -> VerbaVisualStyle(
            icon = Icons.Default.AccessTime,
            badgeTitle = "V003 Salário",
            containerColor = Color(0xFFE2E8F0),
            contentColor = Color(0xFF1E293B)
        )
        VerbaCode.C300 -> VerbaVisualStyle(
            icon = Icons.Default.EventAvailable,
            badgeTitle = "C300 Abonada",
            containerColor = Color(0xFFE0E7FF),
            contentColor = Color(0xFF3730A3)
        )
        VerbaCode.C503, VerbaCode.UNKNOWN -> VerbaVisualStyle(
            icon = Icons.Default.WorkOutline,
            badgeTitle = code.code,
            containerColor = Color(0xFFE2E8F0),
            contentColor = Color(0xFF334155)
        )
    }
}

@Composable
fun SemanticVerbaBadge(
    verbaCode: VerbaCode,
    rawCode: String,
    formattedDuration: String,
    modifier: Modifier = Modifier
) {
    val style = resolveVerbaVisualStyle(verbaCode)
    val label = if (verbaCode == VerbaCode.UNKNOWN) rawCode else style.badgeTitle

    Surface(
        color = style.containerColor,
        contentColor = style.contentColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, style.contentColor.copy(alpha = 0.25f)),
        modifier = modifier.semantics {
            contentDescription = "Verba $label: $formattedDuration"
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "$label • $formattedDuration",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

@Composable
fun BentoMetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "$title: $value ($subtitle)"
        },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Barra vetorial proporcional de composição do banco de horas com isolamento de repaint (graphicsLayer).
 */
@Composable
fun BalanceCompositionBar(
    report: OverallBalanceReport,
    modifier: Modifier = Modifier
) {
    val totalPool = max(1, report.totalCreditMinutesV154).toFloat()
    val delayFraction = (report.totalDelayMinutesD036 / totalPool).coerceIn(0f, 1f)
    val compFraction = ((report.totalCompensatedMinutesC502 + report.plannedCompensationMinutes) / totalPool)
        .coerceIn(0f, 1f - delayFraction)
    val availFraction = (1f - delayFraction - compFraction).coerceIn(0f, 1f)

    val summarySemantics = "Composição das horas extras V154: " +
        "${DurationFormatter.formatUnsignedMinutes(report.availableMinutesToSchedule)} disponíveis, " +
        "${DurationFormatter.formatUnsignedMinutes(report.totalCompensatedMinutesC502 + report.plannedCompensationMinutes)} compensadas ou agendadas, " +
        "${DurationFormatter.formatUnsignedMinutes(report.totalDelayMinutesD036)} em atrasos D036."

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = summarySemantics },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .graphicsLayer()
        ) {
            val totalWidth = size.width
            val barHeight = size.height
            val availWidth = totalWidth * availFraction
            val compWidth = totalWidth * compFraction
            val delayWidth = totalWidth * delayFraction

            // Fundo neutro
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                size = Size(totalWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2, barHeight / 2)
            )
            // Disponível (Esmeralda)
            if (availWidth > 0f) {
                drawRoundRect(
                    color = EmeraldCreditLight,
                    topLeft = Offset(0f, 0f),
                    size = Size(availWidth, barHeight),
                    cornerRadius = CornerRadius(barHeight / 2, barHeight / 2)
                )
            }
            // Compensado / Agendado (Azul)
            if (compWidth > 0f) {
                drawRect(
                    color = SlateCompensatedLight,
                    topLeft = Offset(availWidth, 0f),
                    size = Size(compWidth, barHeight)
                )
            }
            // Atrasos D036 (Âmbar)
            if (delayWidth > 0f) {
                drawRoundRect(
                    color = AmberDebitLight,
                    topLeft = Offset(availWidth + compWidth, 0f),
                    size = Size(delayWidth, barHeight),
                    cornerRadius = CornerRadius(barHeight / 2, barHeight / 2)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendDot(color = EmeraldCreditLight, text = "Livre (${(availFraction * 100).toInt()}%)")
            LegendDot(color = SlateCompensatedLight, text = "C502/Agend. (${(compFraction * 100).toInt()}%)")
            LegendDot(color = AmberDebitLight, text = "D036 (${(delayFraction * 100).toInt()}%)")
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

/**
 * Gráfico vetorial de barras comparativas por competência (Data Viz /ui-ux-pro-max):
 * - Isolamento de repaint com Modifier.graphicsLayer()
 * - Máximo de 6 competências visíveis sem poluição visual
 * - Semantics descritiva (WCAG 2.1 AA)
 */
@Composable
fun BalanceTrendChart(
    months: List<MonthBalanceSummary>,
    modifier: Modifier = Modifier
) {
    if (months.isEmpty()) return

    val visibleMonths = months.takeLast(6)
    val maxMinutes = max(
        60,
        visibleMonths.maxOf { max(it.overtimeCreditMinutesV154, it.delayDebitMinutesD036 + it.compensatedMinutesC502) }
    ).toFloat()

    val chartSemantics = buildString {
        append("Gráfico comparativo de ${visibleMonths.size} competências. ")
        visibleMonths.forEach { m ->
            append("${m.referenceYearMonth}: saldo líquido ${m.formattedNetBalance}. ")
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartSemantics },
        shape = RoundedCornerShape(16.dp)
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
                Text(
                    text = "Evolução por Competência (V154 vs D036+C502)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = EmeraldCreditLight, text = "V154 (+)")
                    LegendDot(color = AmberDebitLight, text = "D036+C502 (-)")
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .graphicsLayer()
            ) {
                val count = visibleMonths.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceAtMost(24.dp.toPx())
                val chartHeight = size.height

                visibleMonths.forEachIndexed { index, item ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val creditRatio = (item.overtimeCreditMinutesV154 / maxMinutes).coerceIn(0.04f, 1f)
                    val debitTotal = item.delayDebitMinutesD036 + item.compensatedMinutesC502
                    val debitRatio = (debitTotal / maxMinutes).coerceIn(0.02f, 1f)

                    val creditHeight = chartHeight * creditRatio
                    val debitHeight = chartHeight * debitRatio

                    // Barra Crédito V154 (Esmeralda)
                    drawRoundRect(
                        color = EmeraldCreditLight,
                        topLeft = Offset(centerX - barWidth - 3.dp.toPx(), chartHeight - creditHeight),
                        size = Size(barWidth, creditHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )

                    // Barra Débito D036 + C502 (Âmbar)
                    drawRoundRect(
                        color = AmberDebitLight,
                        topLeft = Offset(centerX + 3.dp.toPx(), chartHeight - debitHeight),
                        size = Size(barWidth, debitHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                visibleMonths.forEach { item ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = item.formattedNetBalance,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (item.netBalanceMinutes >= 0) EmeraldCreditLight else AmberDebitLight
                        )
                        Text(
                            text = item.referenceYearMonth.removePrefix("20"),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }
    }
}
