---
name: impeccable
description: Auditoria e redesign visual "Clean-Slate / Destilar" das telas Jetpack Compose do PontoSync Android. Remove ruído visual, caixas de texto técnicas e excesso de cartões, priorizando uma única ação primária por tela, hierarquia cristalina de Saldo (+ / -) + Agendados, importação em 1 botão e agendamento por Calendário Interativo com períodos da escala.
---

# impeccable — Design Limpo, Objetivo e Intencional no PontoSync Android

## 1. Diagnóstico de Destilação (`auditar` -> `destilar`)
| Tela | Problema Identificado no Teste de Campo | Correção `impeccable` Aplicada |
| :--- | :--- | :--- |
| **1. Saldo (`DashboardScreen`)** | Excesso de chips técnicos, gráficos densos e textos secundários competindo com o número principal; faltava ver de imediato o que já está agendado. | **Foco em 2 blocos:** (1) Card limpo com **Saldo Total Disponível (`+` ou `-`)**, barra simples de resumo (`Espelhos` vs `Agendado`) e botão direto; (2) Lista clara **"Compensações Agendadas"** logo abaixo + lista enxuta de competências importadas. |
| **2. Importar (`ImportScreen`)** | Formulário confuso com `OutlinedTextField` de texto bruto, 5 chips de teste e múltiplos botões. | **Simplificação para 1 Botão Primário:** `"Importar PDF do Espelho de Ponto"` + Card de **Conferência do Espelho Importado** (Competência, Escala, Créditos, Débitos, Saldo do Mês e batidas expansíveis). |
| **3. Compensar (`ScheduleCompensationScreen`)** | Campo de texto manual `AAAA-MM-DD`, campos separados de hora/minuto e relatório extenso demais. | **Calendário Mensal Interativo + Período da Escala:** Grade de calendário onde o usuário toca nos dias desejados, escolhe o turno da escala em pílulas (`13:30–17:30`, `18:30–22:26`, `16:15–22:26`, `Dia Inteiro`) e gera um **e-mail simples e objetivo** com os dias selecionados e a carga compensada. |

## 2. Regras Visuais Impeccable no PontoSync
1. **Máximo de 3 níveis tipográficos por tela:** Número de destaque (`displayMedium` tabular), título de seção (`titleMedium`) e linha de apoio (`bodyMedium`).
2. **Uma única ação primária por tela:** Botão cheio (`Button`) apenas para a tarefa principal da aba.
3. **Sem jargão desnecessário na superfície:** Mostrar nomes claros (`Horas Extras +`, `Atrasos / Saídas -`, `Compensado -`) mantendo os códigos (`V154`, `D036`, `C502`) discretos na conferência.
