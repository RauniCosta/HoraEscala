---
name: balance-calculator
description: Cálculo determinístico de balanço de horas mensais e acumuladas (V154, D036, C502), agendamento de compensações e geração de relatório para coordenação.
---

# Skill: `balance-calculator` (Balanço de Horas & Compensação)

## 1. Regras de Cálculo
- Todas as durações são convertidas de `HH : MM` para total de minutos (`hours * 60 + minutes`).
- Para cada competência (`YearMonth` extraído das datas do espelho):
  - `creditMinutes` = soma da verba `V154` (Hora Extra 100%).
  - `delayDebitMinutes` = soma da verba `D036` (Atrasos).
  - `compensatedMinutes` = soma da verba `C502` (Compensação).
  - `workedNormalMinutes` = soma da verba `V003` (Salário).
  - `nightAdditionalMinutes` = soma da verba `V171` (Adicional Noturno).
  - `netBalanceMinutes` = `creditMinutes - delayDebitMinutes - compensatedMinutes`.
- No consolidado multi-mês (`OverallBalanceReport`):
  - `totalAccumulatedNetMinutes` = soma dos `netBalanceMinutes` de todas as competências importadas.
  - `plannedCompensationMinutes` = soma dos minutos de agendamentos com status `PENDING` ou `APPROVED` ainda não refletidos em espelho fechado.
  - `availableMinutesToSchedule` = `totalAccumulatedNetMinutes - plannedCompensationMinutes`.

## 2. Exportação Formal para Coordenação
- Gera assunto e corpo de texto prontos para `Intent.ACTION_SEND` / `Intent.ACTION_SENDTO`:
  - Colaborador, Cargo e Escala Atual;
  - Discriminação das competências e verbas (`V154`, `D036`, `C502`);
  - Datas solicitadas para compensação, carga horária abatida e justificativa;
  - Saldo remanescente após aprovação.
