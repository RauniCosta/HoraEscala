# PontoSync (HoraEscala) — Android

Aplicativo Android nativo para **importação de espelhos de ponto em PDF/texto**, cálculo automático e auditável de **banco de horas por verbas**, consulta offline-first de **feriados** e **agendamento de compensações** com geração de relatório formal pronto para envio por e-mail ou compartilhamento.

## Principais Funcionalidades

- **Importação Determinística de Espelho de Ponto (PDF/Texto):** lê documentos PDF selecionados diretamente no dispositivo via `OpenDocument` e `PDFBox`, extraindo batidas diárias (`Entrada`, `Intervalo`, `Retorno`, `Saída`), ocorrências (`TRA`, `COM`, `DSR`, trocas de escala) e resumo de verbas.
- **Auditoria de Verbas e Saldo Líquido:**
  - `V003` — Horas normais trabalhadas (informativo)
  - `V154` — Hora Extra 100% (**crédito `+`**)
  - `V171` — Adicional Noturno (informativo)
  - `D036` — Atrasos / saídas antecipadas (**débito `-`**)
  - `C502` — Compensações já lançadas (**baixa `-`**)
  - `C300` / `C503` — Faltas abonadas e serviço externo (neutros/informativos)
  - **Fórmula:** `Saldo da Competência = V154 - (D036 + C502)` e `Saldo Disponível = ∑ Competências - ∑ Compensações Agendadas`.
- **Calendário Interativo de Compensações:** seleção de múltiplos dias com cálculo automático da carga horária conforme a escala ativa e bloqueio de datas inválidas (domingos `DSR` ou feriados).
- **Feriados Nacionais, Estaduais e Municipais:** sincronização via API pública com cache local em **Room** para operação offline.
- **Relatório Formal para Aprovação:** montagem em um toque do resumo por competência, datas solicitadas, carga compensada e saldo remanescente via `Intent.ACTION_SEND` / `ACTION_SENDTO`, com perfil configurável (nome, cargo/setor, e-mail da coordenação, e-mail do RH e saudação).
- **Justificativa de Ponto (`RVE0202R`):** importação do PDF enviado pelo RH com controle de **1ª e 2ª quinzenas** (salvando o último dia justificado na 1ª quinzena para destravar a 2ª), validação automática das regras (`Crédito`/`Débito` exigem motivo; `Ímpar` exige motivo + marcação faltante e, se gerar Crédito ou Débito acima da tolerância de 10 min, solicita também o motivo do saldo; `Falta` apenas para datas anteriores à data de preenchimento), preenchimento vetorial direto nas células originais do PDF e compartilhamento/salvamento local.
- **Controle de Marcação & Pré-Justificativas (`Ponto`):** notificações nos intervalos da escala (`Entrada`, `Intervalo`, `Retorno`, `Saída`) com antecedência configurável, portal PontoWeb integrado (`WebView` corporativo corrigido + atalho **Abrir no Chrome**) com coleta automática de comprovantes Portaria 671 (`NSR`, data/hora, `INPI`, hash SHA-256) e preparo de **pré-justificativas no mesmo dia** para pré-preencher o relatório do RH.
- **Banco de Horas com Previsão & Homologação (`Banco`):** exibe **Saldo Projetado** decomposto em **Homologado** (espelhos oficiais `V154 - (D036 + C502)`), **Previsão** (mês em aberto via comprovantes coletados) e **Agendado**, homologando automaticamente ao importar o Espelho de Ponto.
- **Cartas Oficiais ao Gerente (`Cartas`):** gera **PDF A4 formal para assinatura** e rascunho de e-mail para os **3 Modelos Oficiais** (1 — Compensação a Crédito; 2 — Compensação a Débito com validação contra uso de intervalo de refeição; 3 — Lançamento de Faltas/Atrasos `> 15 min` a débito com período de compensação quando saldo insuficiente).
- **Central Unificada (`Central`):** tela única de importação de PDFs com **detecção automática** (Espelho de Ponto, Justificativa `RVE0202R` ou Comprovantes PontoWeb), configuração de alertas, sincronização de feriados e perfil completo (`Nome`, `ID`, `Cidade`, `Unidade/Gerência`, e-mails).
- **Novo Layout Editorial (`Impeccable`):** tema Claro/Escuro (Papel Alabastro & Tinta Carbono / Obsidiana & Giz), superfícies *hairline* `1.dp`, tipografia tabular (`tnum`) e fluxo contínuo em 5 abas (`Ponto`, `Justificar`, `Banco`, `Cartas`, `Central`).
- **Privacidade & Offline-First (LGPD):** todos os espelhos de ponto e justificativas são processados e armazenados exclusivamente no dispositivo.

## Stack Tecnológica

- **Linguagem:** Kotlin 2.x
- **UI:** Jetpack Compose + Material 3
- **Assincronismo:** Kotlin Coroutines & StateFlow
- **Persistência Local:** Room Database
- **Rede & PDF:** Retrofit + Apache PDFBox (Android)
- **Qualidade:** JUnit, Android Lint e Detekt

## Arquitetura

O projeto segue separação estrita em camadas (`data` → `domain` → `ui`):

```text
app/src/main/java/br/com/pontosync/
├── data/          # Room DAOs, entidades, Retrofit API e implementações de Repository
├── domain/
│   ├── model/     # Entidades imutáveis, escalas, verbas e relatórios de saldo
│   ├── parser/    # Parser determinístico de PDF/texto do espelho de ponto
│   ├── repository/# Contratos de repositório
│   └── usecase/   # Cálculo de saldo, validação de agendamento e geração de relatório
└── ui/            # Telas Compose (Saldo, Importar, Agenda), ViewModels e componentes
```

## Pré-requisitos

- **JDK 21** (ou compatível com o Gradle do projeto)
- **Android SDK** (`compileSdk` / `targetSdk` 35, `minSdk` 26)
- Arquivo `local.properties` apontando para o caminho local do Android SDK (`sdk.dir=...`)

## Como Compilar e Testar

```bash
# Compilar APK de depuração
./gradlew assembleDebug

# Executar suíte de testes unitários
./gradlew testDebugUnitTest

# Rodar Android Lint
./gradlew lintDebug

# Rodar análise estática Detekt
./gradlew detekt
```

## Assinatura de Release

As chaves e propriedades de assinatura (`keystore/` e `keystore.properties`) ficam fora do controle de versão por segurança. Para gerar builds assinados, crie `keystore.properties` localmente conforme o padrão do Gradle com seu próprio keystore.
