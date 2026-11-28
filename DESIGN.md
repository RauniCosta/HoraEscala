# PontoSync Android - UI Compose & Motion (`DESIGN.md`)

## 1. Direção Visual (`Impeccable` — Caderno de Ponto / Papel & Tinta)
O **PontoSync** abandona padrões genéricos de templates Material/Tailwind (caixas pastéis grandes, pilhas de cards iguais, excesso de monospace e botões coloridos concorrentes) em favor de uma estética **editorial tátil** inspirada em cadernetas de controle e relojoaria suíça:

- **Superfícies (Claro — Papel Alabastro & Algodão / Escuro — Obsidiana & Giz):**
  - **Canvas:** `#F6F4EF` (claro) / `#121110` (escuro)
  - **Superfície plana (`EditorialSheet`):** `#FFFDF9` / `#1C1B18` com borda *hairline* `1.dp` (`#DFDAD0` / `#2E2C27`) e zero sombra artificial (`shadowElevation = 0.dp`).
  - **Ação primária (`PrimaryInkButton`):** Tinta Carbono `#171614` com texto `#FFFDF9` (claro) e Marfim `#F2EFE9` com texto `#141311` (escuro) — **uma única ação primária por tela**.
- **Cores Semânticas de Tinta (WCAG 2.1 AA $\ge 4.5:1$ em Claro e Escuro):**
  - **Crédito / Saldo Positivo (`V154`):** Pinho Botânico `#165B43` (wash `#E5F0EB`) | Dark `#6EE7B7` (`#132E24`)
  - **Débito / Alerta (`D036`):** Terracota `#A13D22` (wash `#F8EAE5`) | Dark `#F29B82` (`#351B14`)
  - **Agendado / Compensado (`C502`):** Azul Prússia `#1E4470` (wash `#E6EDF5`) | Dark `#8CB8E8` (`#16263A`)
  - **Feriado / Ad. Noturno (`V171`):** Ameixa `#5B3A7A` (wash `#EFEAF4`) | Dark `#C3A6E0` (`#271C33`)
- **Tipografia & Linguagem Humana:**
  - Números de destaque em **Sans-Serif proporcional com algarismos tabulares** (`fontFeatureSettings = "tnum"`), *tracking* negativo (`-1.8.sp` no `displayLarge`), reservando `FontFamily.Monospace` apenas para a coluna de batidas diárias (`PunchLogList`).
  - Datas e competências humanizadas em português (`Setembro 2026`, `17 nov`), sem códigos ISO crus (`Mês 2026-09`) nem títulos robotizados numerados.
- **Navegação & Motion (`motion-check`):**
  - `enableEdgeToEdge()`, barra superior limpa no próprio canvas e barra inferior minimalista com filete superior `1.dp`, ícones `Outlined`/`Filled` e indicador superior discreto (`22.dp × 2.5.dp`).
  - Transições rápidas e contidas (`150ms` crossfade entre abas, `200ms` `FastOutSlowInEasing` em expansões inline).

---

## 2. Anatomia das 3 Telas

### 2.1 Aba 1: Saldo (`DashboardScreen`)
1. **Hero Editorial Direto no Canvas:** Indicador semântico discreto (`Saldo disponível` / `Saldo a repor`) + escala ativa, valor monumental em `displayLarge` (`+48:12`), filete proporcional de `5.dp` (`EditorialProportionStrip`), linha aberta em 2 colunas (`Nos espelhos` | `Agendado`) e botão primário único (`Agendar compensação` ou `Importar primeiro espelho`).
2. **Compensações Agendadas:** Lista única em `EditorialSheet` com selo de data (`17 nov`), dia da semana/turno, débito tabular (`-07:56`) e remoção tátil.
3. **Competências:** Tabela agrupada em uma única `EditorialSheet` com divisórias *hairline* (sem pilha de cards soltos), expansão inline suave com resumo das verbas (`V003`, `V154`, `D036`, `C502`), batidas (`PunchLogList`) e ação discreta de remoção.

### 2.2 Aba 2: Importar (`ImportScreen`)
1. **Dropzone Tátil com Borda Tracejada (`PdfImportDropzone`):** Superfície em papel algodão com traço fino (`PathEffect.dashPathEffect`), botão primário único (`Selecionar PDF`) e atalho discreto para os 5 espelhos de exemplo quando vazio.
2. **Conferência dos Espelhos:** Lista agrupada em `EditorialSheet` com grade **2×2** de verbas (evita quebras de texto em telas estreitas) e conferência expansível das batidas diárias.

### 2.3 Aba 3: Agenda (`ScheduleCompensationScreen`)
1. **Topo Aberto no Canvas:** Título + escala à esquerda e `Saldo livre` tabular à direita.
2. **Calendário Suíço Mensal (`EditorialCalendarMonth`):** Cabeçalho limpo (`Novembro 2026` à esquerda, setas à direita), células leves com carga horária discreta, dia selecionado em Tinta Carbono (`actionPrimary`), já agendados em Azul Prússia e feriados em Ameixa.
3. **Faixa Semanal Fixa + Dias Selecionados + Prévia Recolhível:** Tira compacta de referência da escala (`Seg` a `Sex`), lista de dias escolhidos com **saldo estimado após compensar**, prévia recolhível do e-mail com filete lateral e **uma única ação primária** (`Confirmar e enviar e-mail`) + ação secundária textual (`Apenas salvar na agenda`).

### 2.4 Aba 4: Justificar (`JustificationScreen`)
1. **Importação do Relatório do RH (`RVE0202R`):** Dropzone tátil tracejada (`Selecionar PDF do RH`) e resumo claro das regras oficiais (`Crédito / Débito` → Motivo; `Ímpar` → Motivo + Marcação faltante `1ªMar`..`8ªMar`; `Falta` → apenas anteriores à data de preenchimento).
2. **Data de Preenchimento & Progresso:** Seletor editorial de data (`< 28/11/2026 >`) que recalcula automaticamente quais faltas são anteriores (obrigatórias) e quais são futuras (ignoradas em seção separada), acompanhado de barra fina de progresso (`completed/required`).
3. **Preenchimento Inline & Exportação no PDF Original:** Lista única em `EditorialSheet` com edição expansível (chips de motivo rápido, sugestão automática do slot faltante em `Ímpar` baseada na escala do documento e máscara `HH:MM`), gerando o PDF oficial preenchido via PDFBox com ação primária `Compartilhar PDF preenchido` (`FileProvider`) + `Salvar PDF no aparelho`.
