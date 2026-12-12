# PontoSync Android - Fila de Tarefas Atômicas (`PLANO.md`)

> **Metodologia:** Plan First & TDD Estrito (`RED -> GREEN -> REFACTOR`)

## Fase 1: Fundação, Governança & Configuração do Projeto Android
- [x] **T1.1:** Estruturar artefatos de governança (`.project/IDEIA.md`, `.project/PLANO.md`, `.project/STATUS.md`, `PATTERNS.md`, `DESIGN.md`, `SKILLS_INDEX.md` e skills em `.github/skills/`).
- [x] **T1.2:** Configurar projeto Android Nativo (Gradle Kotlin DSL, Kotlin 2.2, Jetpack Compose Material 3, Room, Retrofit, Coroutines/Flow, Koin, PDFBox, JUnit4/Coroutines-Test).

## Fase 2: Domínio & Parser Determinístico de Espelho de Ponto (`pdf-parser`)
- [x] **T2.1:** Criar modelos de domínio imutáveis (`TimeCardSheet`, `EmployeeInfo`, `WorkScheduleEntry`, `DailyPunch`, `PayrollVerba`, `VerbaCode` garantindo `V003`, `V154`, `V171`, `D036`, `C502`, `C300`, `C503`).
- [x] **T2.2:** Escrever testes unitários (TDD) para `EspelhoPontoTextParser` cobrindo os 5 espelhos reais de `.docs/ESPELHO_PONTO_6_2026.pdf` a `10_2026.pdf` (escalas `P0032` 16h e `P1383` 30h, batidas com 2 e 4 horários, feriados, trocas de escala e verbas em duas páginas).
- [x] **T2.3:** Implementar `EspelhoPontoTextParser` e extrator de PDF (`AndroidPdfBoxTextExtractor`) em `Dispatchers.IO`.

## Fase 3: Cálculo de Balanço de Horas (`balance-calculator`)
- [x] **T3.1:** Escrever testes unitários (TDD) para `CalculateHourBalanceUseCase` validando o saldo mensal (`V154 - D036 - C502`), saldo acumulado multi-mês (`+48:12` nos 5 meses reais) e dedução de agendamentos de compensação planejados.
- [x] **T3.2:** Implementar `CalculateHourBalanceUseCase` e modelos de sumário (`MonthBalanceSummary`, `OverallBalanceReport`).

## Fase 4: Sincronização de Feriados & Persistência Local (`holiday-sync`)
- [x] **T4.1:** Escrever testes unitários (TDD) para o repositório de feriados (`HolidayRepository`), API client (`https://rodriguesfas.github.io/holidays/`) e validação de dias úteis / feriados em Franca-SP / SP / Nacional.
- [x] **T4.2:** Implementar entidades Room (`TimeCardEntity`, `HolidayEntity`, `CompensationRequestEntity`), DAOs, `PontoSyncDatabase`, `HolidayApiService` (Retrofit) e `HolidayRepositoryImpl` rodando exclusivamente em `Dispatchers.IO`.

## Fase 5: Agendamento de Compensação & Exportação para Coordenação
- [x] **T5.1:** Escrever testes unitários (TDD) para `ScheduleCompensationUseCase` e `GenerateCoordinatorReportUseCase` (formatação formal de e-mail/compartilhamento com datas, justificativa e saldo remanescente).
- [x] **T5.2:** Implementar `ScheduleCompensationUseCase`, `GenerateCoordinatorReportUseCase` e helper `CoordinatorIntentHelper` (`Intent.ACTION_SEND` / `ACTION_SENDTO`) desacoplado da ViewModel.

## Fase 6: UI Jetpack Compose & ViewModels
- [x] **T6.1:** Implementar `DashboardViewModel`, `ImportViewModel` e `ScheduleCompensationViewModel` com `StateFlow` unidirecional e testes unitários (`ViewModelsTest`).
- [x] **T6.2:** Implementar telas Compose seguindo `DESIGN.md` (`DashboardScreen`, `ImportScreen`, `ScheduleCompensationScreen`).
- [x] **T6.3:** Executar suíte completa de verificação (`./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`) e atualizar `.project/STATUS.md`.

## Fase 7: Elevação Visual & Ergonomia (`ui-ux-pro-max`)
- [x] **T7.1:** Adaptar `.claude/skills/ui-ux-pro-max/SKILL.md` e `DESIGN.md` para Jetpack Compose no PontoSync Android.
- [x] **T7.2:** Implementar componentes `ProMaxComponents.kt` (`SemanticVerbaBadge` com Identificação Tripla `Ícone + Rótulo + Cor`, `BentoMetricCard`, `BalanceCompositionBar` e `BalanceTrendChart` vetoriais com `Modifier.graphicsLayer()` e `semantics` WCAG 2.1 AA) + testes unitários (`ProMaxComponentsTest`).
- [x] **T7.3:** Aplicar Bento Grid, tipografia tabular (`fontFeatureSettings = "tnum"`), alvos de toque $\ge 48\text{ dp}$, inspeção em tempo real de feriados/DSR e feedback tátil (`LocalHapticFeedback`) nas 3 telas.

## Fase 8: Preparação Google Play, Assinatura APK/AAB, Ícone e Dados do Desenvolvedor
- [x] **T8.1:** Criar ícone adaptativo vetorial (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `mipmap-anydpi-v26`), mipmaps PNG (`mdpi` a `xxxhdpi`) e gráficos da Google Play (`playstore/icon-512x512.png` e `playstore/feature-graphic-1024x500.png`).
- [x] **T8.2:** Incorporar metadados do projeto (`DeveloperProfile.kt`) na TopBar, modal Sobre, rodapé do Dashboard e `AndroidManifest.xml`.
- [x] **T8.3:** Gerar keystore de upload (`keystore/pontosync-upload.jks`), corrigir `packaging.resources.excludes` (conflitos `META-INF` do PDFBox), assinar APK Release (`V1+V2+V3+V4`) e Android App Bundle (`.aab`) e consolidar em `release/`.

## Fase 9: Destilação Visual & Simplificação de Fluxos (`impeccable`)
- [x] **T9.1:** Aplicar `.claude/skills/impeccable/SKILL.md` (`normalize`, `distill`, `clarify`) removendo poluição visual e mantendo foco objetivo nas 3 abas (`Saldo`, `Importar`, `Agenda`).
- [x] **T9.2:** **Aba Saldo (`DashboardScreen`):** Destacar imediatamente o Saldo Total Disponível (`+` ou `-`) e a seção **Compensações Agendadas** (com opção de remover ou agendar no calendário), seguida pela lista enxuta de competências.
- [x] **T9.3:** **Aba Importar (`ImportScreen`):** Simplificar para um único botão principal (`"Selecionar PDF do Espelho de Ponto"`) com salvamento automático e seção **Conferência dos Espelhos Importados** (créditos/débitos e batidas diárias expansíveis).
- [x] **T9.4:** **Aba Agenda (`ScheduleCompensationScreen`):** Implementar calendário mensal interativo (`InteractiveCalendarMonth`) com seleção de múltiplos dias, resolução automática da **escala fixa por dia da semana** (`FixedScaleWeekdayResolver`: Seg `07:56`, Ter `07:56`, Qua `03:56`, Qui `04:00`, Sex `05:56` na escala `P1383`) e montagem de e-mail simples e direto informando a carga compensada de cada dia e o total.

## Fase 10: Redesign Editorial Impeccable & Módulo de Justificativa do RH (`RVE0202R`)
- [x] **T10.1:** Aplicar redesign visual **Impeccable (Caderno de Ponto — Papel & Tinta)** com suporte completo a modo Claro/Escuro, superfícies planas *hairline*, tipografia tabular proporcional e navegação minimalista.
- [x] **T10.2:** Implementar parser determinístico (`JustificationReportTextParser`), motor de regras (`JustificationRulesEngine`: `Crédito`/`Débito` -> Motivo, `Ímpar` -> Motivo + marcação faltante `1ªMar`..`8ªMar`, `Falta` -> apenas anteriores à data de preenchimento) e geometria vetorial `RVE0202R` (`JustificationPdfLayout`).
- [x] **T10.3:** Implementar preenchimento vetorial no PDF original (`AndroidPdfBoxJustificationPdfService` em `Dispatchers.IO`), compartilhamento via `FileProvider` e salvamento SAF, nova aba **Justificar** (`JustificationScreen` + `JustificationViewModel`) e suíte TDD completa (`JustificationFeatureTest`).
- [x] **T10.4:** Implementar controle de **2 quinzenas** (`JustificationFortnight`, `JustificationHistoryRepository` / `SharedPreferencesJustificationHistoryRepository`) salvando o corte da 1ª quinzena por período do RH para destravar a 2ª quinzena, e avaliação automática de **Crédito/Débito gerado em marcações faltantes (`Ímpar`)** exigindo e gravando também o motivo do saldo no PDF.

## Fase 11: Lembretes de Escala & Coleta Automática de Comprovantes do PontoWeb
- [x] **T11.1:** Criar modelos (`PunchReceipt`, `PunchReminderConfig`, `DailyPunchTrackingSummary`, `NextPunchReminder`), parser determinístico Portaria 671 (`PunchReceiptParser` para comprovantes individuais e PDFs em grade multi-página) e motor de cálculo de próximo alerta (`ComputeNextPunchReminderUseCase`).
- [x] **T11.2:** Adicionar tabela Room `punch_receipts` (`version = 2` com `MIGRATION_1_2`), `PunchReceiptRepositoryImpl` (PDFBox em `Dispatchers.IO`), `SharedPreferencesPunchReminderConfigRepository`, `AndroidPunchReminderScheduler` (`AlarmManager`), `PunchReminderReceiver` e `PunchReminderBootReceiver`.
- [x] **T11.3:** Implementar portal integrado do PontoWeb (`PontoWebPortalDialog` com captura automática via DOM/PDF/`blob:` e geolocalização confiável), nova aba **Ponto** (`PunchTrackerScreen` + `PunchTrackerViewModel`), suporte a compartilhamento `ACTION_SEND` e suíte TDD completa (`PunchTrackerFeatureTest`).

## Fase 12: Fluxo Integrado `v2.0` (Pré-Justificativas, Homologação, Cartas Oficiais e Central Unificada)
- [x] **T12.1:** Corrigir carregamento do PontoWeb no `WebView` (User-Agent Chrome sem `; wv`, `onCreateWindow`, `MIXED_CONTENT_COMPATIBILITY_MODE`, botão Recarregar e atalho **Abrir no Chrome**).
- [x] **T12.2:** Integrar marcações → pré-justificativas (`PreJustificationEntity` Room `v3` com `MIGRATION_2_3`, `BuildPreJustificationsAndForecastUseCase`) com pré-preenchimento automático ao importar `RVE0202R`, e previsão em tempo real do Banco homologada ao importar Espelho de Ponto.
- [x] **T12.3:** Implementar nova aba **Cartas** (`LettersScreen`, `LettersViewModel`, `GenerateOfficialLetterUseCase`, `AndroidPdfBoxOfficialLetterPdfService` A4) cobrindo os **3 Modelos Oficiais** (Crédito, Débito sem uso de intervalo de refeição e Faltas/Atrasos `> 15 min` com período de compensação se saldo insuficiente) e nova aba **Central** (`CentralHubScreen`, `CentralHubViewModel`, `PdfDocumentTypeDetector`) unificando importações com auto-detecção, alertas de escala e perfil completo.
