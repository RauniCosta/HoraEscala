# PontoSync Android - UI Compose & Motion (`DESIGN.md`)

## 1. Diretriz Visual (`Impeccable` — Destilado, Limpo e Objetivo)
O **PontoSync** segue o princípio **Clean-Slate / Destilado**: zero poluição visual, no máximo 3 tamanhos de fonte por tela, agrupamento por proximidade e **uma única ação primária por tela**.

- **Cores Semânticas Diretas:**
  - **Saldo Positivo (`+`):** Verde Esmeralda (`#0F766E` / fundo `#CCFBF1`)
  - **Saldo Negativo (`-`):** Âmbar / Vermelho Alerta (`#B45309` / fundo `#FEF3C7`)
  - **Agendado / Escala:** Azul Ardósia (`#1D4ED8` / fundo `#DBEAFE`)
  - **Feriado / DSR (Bloqueado no Calendário):** Cinza/Roxo suave (`#6D28D9` / `#EDE9FE`)

---

## 2. Estrutura Simplificada das 3 Telas

### 2.1 Aba 1: Saldo (`DashboardScreen`)
Responde imediatamente a duas perguntas: **"Qual meu saldo total (+ ou -)?"** e **"O que tenho agendado?"**
1. **Card Principal de Saldo:**
   - Exibe o **Saldo Disponível (`+48:12` ou `-02:00`)** em fonte grande tabular e um rótulo claro (`SALDO POSITIVO PARA COMPENSAR` ou `SALDO NEGATIVO`).
   - Linha resumo em duas colunas: `Saldo nos Espelhos` vs. `Total Agendado`.
2. **Seção "Agendado para Compensar":**
   - Lista direta de cada data agendada, turno da escala, horas abatidas e botão de excluir.
3. **Seção "Espelhos Importados" (Compacta):**
   - Lista enxuta por mês (`09/2026 • Saldo +10:41`), expansível ao toque para conferência de verbas (`V003`, `V154`, `D036`, `C502`) e batidas.

### 2.2 Aba 2: Importar (`ImportScreen`)
1. **Um Único Botão Primário:**
   - Botão grande `"Selecionar PDF do Espelho de Ponto"` (que lê, extrai e já salva automaticamente a competência).
   - Atalho discreto para carregar os 5 PDFs de demonstração caso a lista esteja vazia.
2. **Conferência do que foi Importado:**
   - Card limpo mostrando o último espelho processado e a lista de todas as competências importadas com resumo de `Horas Extras (V154)`, `Atrasos (D036)`, `Compensado (C502)` e `Saldo Líquido`, mais conferência das marcações diárias.

### 2.3 Aba 3: Calendário de Compensação (`ScheduleCompensationScreen`)
1. **Calendário Mensal Interativo:**
   - Grade visual (`Dom` a `Sáb`) com navegação entre meses (`< Novembro 2026 >`).
   - Toque simples para selecionar um ou mais dias úteis de compensação.
   - Domingos (`DSR`), Sábados (`COM`) e Feriados aparecem marcados e desabilitados.
2. **Período seguindo a Escala:**
   - Seleção em 1 toque do período conforme a escala do colaborador (`P0032` / `P1383`):
     - `Tarde: 13:30 às 17:30 (04:00)`
     - `Noite: 18:30 às 22:26 (03:56)`
     - `Sexta: 16:15 às 22:26 (05:56)`
     - `Integral: 13:30 às 22:26 (07:56)`
3. **Montagem do E-mail Simples:**
   - Card objetivo mostrando o texto curto e direto com os **dias selecionados**, o **período da escala** e a **carga horária total compensada**, acompanhado do botão único `"Salvar Agendamento e Enviar E-mail"`.
