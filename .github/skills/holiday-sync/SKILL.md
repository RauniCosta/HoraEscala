---
name: holiday-sync
description: Consulta de feriados via API (https://rodriguesfas.github.io/holidays/), cache local Room com revalidação anual e validação de dias úteis.
---

# Skill: `holiday-sync` (Sincronização de Feriados)

## 1. Contrato de Rede e Cache
- **Base URL:** `https://rodriguesfas.github.io/holidays/`
- **Endpoints e Fallback Determinístico:**
  - Busca JSON estático da API em `Dispatchers.IO` via Retrofit.
  - Armazena os feriados Nacionais, Estaduais (SP) e Municipais (Franca-SP) na tabela `holidays` do Room com `syncedYear` e `syncedAtEpochMillis`.
  - **Revalidação Anual:** Se o cache local já possuir os feriados do ano corrente e `syncedAtEpochMillis` tiver menos de 365 dias, utiliza o cache local imediatamente sem bloquear a UI; caso contrário (ou sob comando de refresh), sincroniza da API e mescla com o calendário oficial de feriados nacionais/estaduais/municipais de Franca-SP.
- **Validação de Agendamento:**
  - Ao agendar compensação em uma `LocalDate`, verifica se a data é feriado registrado, domingo (`DayOfWeek.SUNDAY` - DSR) ou sábado (`DayOfWeek.SATURDAY` - Compensado).
