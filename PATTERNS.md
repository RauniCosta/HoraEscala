# PontoSync Android - Arquitetura & Clean Code (`PATTERNS.md`)

## 1. Arquitetura em Camadas (Clean Architecture Pragmática)
O projeto segue separação estrita em três camadas dentro do pacote `br.com.pontosync`:

```text
br.com.pontosync
├── domain/                  # Puro Kotlin (Zero dependências de Android / Framework)
│   ├── model/               # Entidades imutáveis (TimeCardSheet, DailyPunch, PayrollVerba, VerbaCode, Holiday, CompensationRequest)
│   ├── repository/          # Contratos de repositório (TimeCardRepository, HolidayRepository, CompensationRepository)
│   ├── parser/              # EspelhoPontoTextParser (Parser determinístico de espelho de ponto Senac)
│   └── usecase/             # Casos de uso (CalculateHourBalanceUseCase, ScheduleCompensationUseCase, GenerateCoordinatorReportUseCase)
├── data/                    # Implementações de I/O (Room, Retrofit, PDF Extractor)
│   ├── local/               # Room Database, Entities, DAOs
│   ├── remote/              # HolidayApiService (Retrofit - rodriguesfas.github.io/holidays/)
│   ├── pdf/                 # PdfTextExtractor (sempre em Dispatchers.IO)
│   └── repository/          # Implementações concretas dos repositórios em Dispatchers.IO
└── ui/                      # Apresentação Jetpack Compose (MVI / Unidirectional Data Flow)
    ├── theme/               # Material 3 Design Tokens, Tipografia, Cores
    ├── dashboard/           # DashboardScreen + DashboardViewModel
    ├── importer/            # ImportScreen + ImportViewModel
    ├── schedule/            # ScheduleCompensationScreen + ScheduleCompensationViewModel
    └── share/               # CoordinatorIntentHelper (Intent.ACTION_SEND / ACTION_SENDTO)
```

## 2. Regras de Ouro (Invariantes Arquiteturais)
1. **Zero Monólitos:**
   - O `EspelhoPontoTextParser` não conhece `Context`, `Uri` nem `Room`. Recebe `String` bruta extraída do PDF/texto e retorna `Result<TimeCardSheet>`.
   - O `CalculateHourBalanceUseCase` recebe `List<TimeCardSheet>` e `List<CompensationRequest>` e retorna `OverallBalanceReport` de forma pura e determinística.
   - O disparo de `Intent.ACTION_SEND` / `ACTION_SENDTO` é isolado no `CoordinatorIntentHelper`, e a formatação de texto fica em `GenerateCoordinatorReportUseCase`.
2. **Isolamento de I/O (`Dispatchers.IO`):**
   - Toda leitura de arquivo PDF (`ContentResolver.openInputStream`), consulta Room ou chamada HTTP para `https://rodriguesfas.github.io/holidays/` executa obrigatoriamente sob `withContext(ioDispatcher)` na camada `data`.
3. **Contrato Imutável de Verbas (`VerbaCode`):**
   - Os códigos oficiais `V003`, `V154`, `V171`, `D036`, `C502`, `C300` e `C503` nunca são renomeados no modelo de domínio.
4. **Representação Temporal:**
   - Durações e saldos são armazenados e calculados internamente em **minutos inteiros (`Int`)** para evitar erros de ponto flutuante, com formatação determinística `±HH:MM` para exibição.
5. **Testabilidade Total (TDD):**
   - Todo `Parser`, `UseCase`, `Repository` e `ViewModel` possui suíte de testes unitários em `app/src/test/java/br/com/pontosync/`.
