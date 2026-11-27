# PontoSync Android - Escopo & Regras de Negócio (`IDEIA.md`)

## 1. Contexto e Problema
Colaboradores submetidos a escalas variáveis (ex.: jornadas de 16h/30h) recebem mensalmente o **Espelho de Ponto** em PDF contendo as marcações diárias (`Entrada`, `Intervalo`, `Retorno`, `Saída`), ocorrências (`Compensado`, `Descanso`, `Feriado`, `Troca de Escala`, `Suspensão`) e o resumo de **Verbas**.

Atualmente, a conferência entre horas extras geradas, atrasos/saídas antecipadas, compensações já usufruídas e o agendamento de novas folgas compensatórias junto à coordenação é manual e propensa a divergências.

## 2. Regras de Negócio & Contrato de Verbas
Os identificadores de verbas do espelho de ponto são imutáveis no modelo de domínio:

| Código | Descrição Original | Papel no Cálculo de Saldo |
| :--- | :--- | :--- |
| **`V003`** | Salário | Horas normais trabalhadas na competência (informativo/base contratual). |
| **`V154`** | Hora Extra 100% | **Crédito (+)** de horas trabalhadas além da jornada ou em dias `COM`/`DSR`. |
| **`V171`** | Adicional Noturno | Horas noturnas computadas (informativo/auditoria de jornada após 22:00). |
| **`D036`** | Atrasos | **Débito (-)** de horas não cumpridas na jornada regular ou trocas pendentes. |
| **`C502`** | Compensação | **Débito/Baixa (-)** de horas já compensadas no período. |
| **`C300`** | Faltas Abonadas - Ponto | Horas abonadas institucionalmente (ex.: Suspensão Jogo do Brasil) — neutro no banco líquido. |
| **`C503`** | Serviço Externo | Horas de atividade externa reconhecidas — neutro/informativo no espelho. |

### 2.1 Fórmula de Balanço Mensal e Acumulado
Para cada competência (mês/ano do espelho):
- **Créditos do Mês** = `V154` (minutos)
- **Débitos do Mês** = `D036` (minutos) + `C502` (minutos)
- **Saldo Líquido da Competência** = `V154 - (D036 + C502)`
- **Saldo Acumulado Disponível** = $\sum \text{Saldo Líquido das Competências} - \sum \text{Agendamentos de Compensação Planejados/Aprovados (não lançados em C502)}$

> **Observação de Negócio (Troca de Escala vs. Atraso/HE):** Em meses como Julho/2026 (`ESPELHO_PONTO_8_2026.pdf`), o sistema de ponto lança o dia trabalhado fora da escala original (ex.: segundas-feiras `COM`) em `V154` e o dia da folga correspondente na sexta-feira como `D036` ou `C502`. O abatimento `V154 - (D036 + C502)` reflete com exatidão o saldo residual real.

## 3. Consulta de Feriados (`rodriguesfas.github.io/holidays`)
- **Fonte:** `https://rodriguesfas.github.io/holidays/`
- **Escopo:** Feriados Nacionais, Estaduais (SP) e Municipais (Franca - SP, ex.: 28/11 Fundação de Franca, 08/12 Imaculada Conceição, 09/07 Revolução Constitucionalista, Corpus Christi).
- **Regra:** Sincronizar com cache local (Room) e revalidar anualmente. Ao agendar uma compensação, impedir ou alertar caso a data escolhida já seja feriado, domingo (`DSR`) ou sábado/segunda já compensado (`COM`) na escala vigente (`P0032` ou `P1383`).

## 4. Fluxo de Agendamento com a Coordenação
1. O colaborador seleciona uma ou mais datas futuras (ou turnos parciais) para compensar horas positivas.
2. O sistema valida se a data é dia útil na escala do colaborador (consultando a escala vigente e o cache de feriados) e se há saldo suficiente.
3. O sistema gera um **Relatório Formal de Solicitação de Compensação** contendo:
   - Identificação do colaborador, matrícula/CPF mascarado, cargo e escala vigente (`P0032` / `P1383`);
   - Resumo do saldo acumulado por competência (`V154`, `D036`, `C502`);
   - Datas e horários solicitados para compensação + justificativa;
   - Saldo remanescente após a compensação solicitada.
4. O disparo ocorre via `Intent.ACTION_SEND` / `Intent.ACTION_SENDTO` (e-mail ou compartilhamento direto com a chefia/coordenação).
