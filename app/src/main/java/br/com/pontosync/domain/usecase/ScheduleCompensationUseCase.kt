package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CompensationStatus
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import java.time.DayOfWeek
import java.time.LocalDate

class ScheduleCompensationUseCase(
    private val holidayRepository: HolidayRepository,
    private val compensationRepository: CompensationRepository
) {
    suspend operator fun invoke(
        targetDate: String,
        requestedMinutes: Int,
        availableBalanceMinutes: Int,
        justification: String,
        coordinatorEmail: String = ""
    ): Result<CompensationRequest> = runCatching {
        require(requestedMinutes > 0) {
            "A carga horária solicitada para compensação deve ser maior que zero."
        }
        require(justification.isNotBlank()) {
            "Informe uma justificativa para o agendamento de compensação."
        }

        val parsedDate = runCatching { LocalDate.parse(targetDate.trim()) }.getOrElse {
            throw IllegalArgumentException("Data inválida ($targetDate). Use o formato AAAA-MM-DD.")
        }

        require(parsedDate.dayOfWeek != DayOfWeek.SUNDAY) {
            "Não é permitido agendar compensação em domingo (DSR)."
        }

        val holiday = holidayRepository.getHolidayOnDate(parsedDate.toString())
        require(holiday == null) {
            "A data ${parsedDate} coincide com o feriado '${holiday?.name}' (${holiday?.scope}). Escolha um dia útil."
        }

        require(requestedMinutes <= availableBalanceMinutes) {
            "Saldo disponível insuficiente ($availableBalanceMinutes min) para compensar $requestedMinutes min."
        }

        val request = CompensationRequest(
            targetDate = parsedDate.toString(),
            requestedMinutes = requestedMinutes,
            justification = justification.trim(),
            coordinatorEmail = coordinatorEmail.trim(),
            status = CompensationStatus.PENDING,
            createdAtEpochMillis = System.currentTimeMillis()
        )
        val generatedId = compensationRepository.scheduleCompensation(request)
        request.copy(id = generatedId)
    }
}
