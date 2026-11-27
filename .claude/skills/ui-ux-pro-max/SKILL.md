---
name: ui-ux-pro-max
description: Inteligência de UI/UX especializada para o PontoSync Android (Jetpack Compose Material 3). Use ao projetar, implementar ou auditar o Dashboard Bento Grid, gráficos vetoriais de saldo e verbas (V003, V154, V171, D036, C502), ergonomia Thumb Zone, feedback tátil (HapticFeedback), Identificação Tripla (Ícone + Rótulo + Cor) e acessibilidade WCAG 2.1 AA.
---

# UI/UX Pro Max — Diretrizes Jetpack Compose para o PontoSync Android

Adaptado de `ui-ux-pro-max` para o Design System **Precisão Editorial & Clareza Tática** do **PontoSync Android** (`DESIGN.md`).

## 1. Quando Acionar esta Skill
Acione sempre que criar, auditar ou evoluir:
- **Dashboard de Horas & Bento Grid (`DashboardScreen`):** Hero Card de Saldo Disponível, indicadores equivalentes em turnos de folga e gráficos de evolução mensal (`V154` vs `D036` + `C502`);
- **Importador de Espelho de Ponto (`ImportScreen`):** Chips rápidos de competências, extração assíncrona em `Dispatchers.IO` e tabela de inspeção de batidas;
- **Agendamento & Coordenação (`ScheduleCompensationScreen`):** Seletores rápidos de turno (`P0032` / `P1383`), alertas de feriados (`rodriguesfas.github.io/holidays/`) e preview formal para envio via `Intent.ACTION_SEND` / `ACTION_SENDTO`.

## 2. Regras Obrigatórias por Domínio

### A. Mobile Data Visualization (Jetpack Compose `Canvas`)
1. **Isolamento de Repaint:** Aplicar `Modifier.graphicsLayer()` nos gráficos vetoriais (`Canvas`) de evolução mensal e barra proporcional de composição de saldo.
2. **Densidade Cognitiva em Telas Verticais:**
   - **Gráfico de Barras Comparativas (`BalanceTrendChart`):** Máximo de **5 a 7 competências** visíveis sem scroll, contrastando Crédito `V154` com Débitos `D036 + C502` e exibindo o saldo líquido (`±HH:MM`) no topo de cada coluna.
   - **Barra Proporcional de Composição (`BalanceCompositionBar`):** Visualizar a taxa de conversão de horas extras em folgas efetivas/agendadas.
3. **Interação e Acessibilidade (`WCAG 2.1 AA`):**
   - Áreas de toque $\ge 48\times 48\text{ dp}$ (`Modifier.heightIn(min = 48.dp)`).
   - Fornecer `Modifier.semantics { contentDescription = ... }` com frase-resumo da tendência (ex.: `"Saldo acumulado disponível de +48:12 em 5 competências"`).

### B. Identificação Tripla Obrigatória (`Ícone + Rótulo + Cor`)
Nunca utilizar cor isolada para transmitir significado de verba ou ocorrência:
- **Crédito (`V154`):** `Icons.AutoMirrored.Filled.TrendingUp` + `"V154 Extra 100%"` + Esmeralda (`#0F766E` / container `#CCFBF1`).
- **Atraso/Débito (`D036`):** `Icons.Default.WarningAmber` + `"D036 Atrasos"` + Âmbar (`#B45309` / container `#FEF3C7`).
- **Compensado (`C502`):** `Icons.Default.CheckCircleOutline` + `"C502 Compensado"` + Azul Ardósia (`#1D4ED8` / container `#DBEAFE`).
- **Normal (`V003`) / Noturno (`V171`):** `Icons.Default.AccessTime` / `Icons.Default.NightsStay` + rótulo + neutro editorial.
- **Feriado / DSR (`Dom` / API Holidays):** `Icons.Default.EventBusy` + `"Feriado / DSR"` + Roxo Suave (`#6D28D9` / container `#EDE9FE`).

### C. Ergonomia One-Handed (*Thumb Zone*) e Feedback Tátil
1. Posicionar ações frequentes (alternar abas, selecionar turno padrão de compensação `04:00` / `03:56`, disparar relatório à coordenação) na metade/terço inferior da tela ou em barra de ação fixa.
2. Disparar `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.TextHandleMove)` ou `LongPress` em confirmações de importação, expansão de competência, agendamento e compartilhamento.

### D. Tipografia Tabular (`tnum`) & Bento Grid
1. Aplicar `fontFeatureSettings = "tnum"` e `FontFamily.Monospace` em todos os saldos, durações (`HH:MM`), datas (`dd/MM/yyyy`) e códigos de verba (`V003`, `V154`, `V171`, `D036`, `C502`).
2. Estruturar o topo do Dashboard como **Bento Grid**:
   - Bloco Principal: Saldo Líquido Disponível + estimativa de folgas de 4h equivalentes;
   - Blocos Secundários: Total Créditos `V154` vs. Total Abatido (`D036 + C502 + Agendado`).

### E. Estados Assíncronos e Vazios
1. **Indicadores Calmos:** Exibir estado de progresso linear e mensagem contextual durante leitura de PDF e sincronização de feriados em `Dispatchers.IO`.
2. **Empty States Acionáveis:** Ícone em destaque + título + descrição clara + CTA imediato (`"Carregar 5 Espelhos Reais"`) com alvo de toque $\ge 48\text{ dp}$.
