# PontoSync Android - Agent Router

## 1. Stack & Comandos Rápidos
- **Stack:** Android Nativo (Kotlin 2.x, Jetpack Compose, Coroutines, Flow, Room, Retrofit, Koin/Hilt)
- **Build / Assemble:** `./gradlew assembleDebug`
- **Unit Tests:** `./gradlew testDebugUnitTest`
- **Android Lint:** `./gradlew lintDebug`
- **Detekt / Static Analysis:** `./gradlew detekt`

---

## 2. Visão do Projeto
Aplicativo Android para importação e extração de dados de espelho de ponto (PDF/texto com marcações, verbas V003, V154, V171, D036, C502), balanço automático de saldo de horas, consulta de feriados via API (`https://rodriguesfas.github.io/holidays/`), agendamento de compensações e exportação formal de relatório para aprovação da coordenação via e-mail/compartilhamento.

---

## 3. Mapa de Contexto (PROGRESSIVE DISCLOSURE)
Consulte os artefatos estritamente sob demanda. Não carregue arquivos sem necessidade imediata:

| Contexto / Domínio | Arquivo Obrigatório | Gatilho de Leitura |
| :--- | :--- | :--- |
| **Escopo & Regras de Negócio** | `.project/IDEIA.md` | Dúvidas de cálculo de saldo, verbas (V154, D036, C502) ou fluxo com coordenador |
| **Fila de Tarefas Atômicas** | `.project/PLANO.md` | Antes de qualquer implementação (`Plan First`) |
| **Handoff & Sessão Ativa** | `.project/STATUS.md` | Início e término de cada sessão de trabalho |
| **Arquitetura & Clean Code** | `PATTERNS.md` | Criação de UseCases, Repositories, DAOs Room e Parsers |
| **UI Compose & Motion** | `DESIGN.md` | Telas de dashboard de horas, importador e formulário de agendamento |
| **Catálogo de Skills** | `SKILLS_INDEX.md` | Localizar comandos e habilidades pontuais (`.github/skills/*`) |

---

## 4. Integrações & Contratos Externos
- **Feriados API (Nacionais / Estaduais / Municipais):**
  - Base URL: `https://rodriguesfas.github.io/holidays/`
  - Uso: Cache local (Room) com revalidação anual para cálculo preciso de dias úteis e DSR/feriados trabalhados.
- **Parser de Espelho de Ponto:**
  - Extração determinística de PDF/texto de marcações (`Entrada`, `Intervalo`, `Retorno`, `Saída`, verbas `V003`, `V154`, `V171`, `D036`, `C502`).
- **Disparo de Agendamento:**
  - `Intent.ACTION_SEND` / `ACTION_SENDTO` gerando resumo formatado com datas, justificativa e saldo restante para o coordenador.

---

## 5. Fluxo de Trabalho Obrigatório
1. **Verificação de Estado:** Ler `.project/STATUS.md` e selecionar a próxima tarefa do `.project/PLANO.md`.
2. **Isolamento de Capacidade:** Carregar a skill relevante em `.github/skills/` (ex: `pdf-parser`, `balance-calculator`, `holiday-sync`).
3. **Loop TDD:** Escrever teste de unidade que falha -> implementar código mínimo -> validar aprovação -> refatorar.
4. **Verificação de Qualidade:** Executar `./gradlew testDebugUnitTest` e `./gradlew lintDebug`.
5. **Encerramento:** Atualizar `.project/STATUS.md` com status atômico e resetar contexto.

---

## 6. Restrições Globais (Never Do)
- **Zero Monólitos:** Proibido agrupar parser de PDF, cálculo de horas e envio de intent na mesma ViewModel ou Composable.
- **Sem Dependência de I/O na UI:** Toda manipulação de arquivo de ponto e chamada de rede da API de feriados deve rodar em `Dispatchers.IO` via Repository.
- **Zero Quebra de Contrato de Verbas:** Não alterar identificadores das verbas de ponto (`V003`, `V154`, `D036`, `C502`) no modelo de domínio.
- **Sem Código Sem Teste:** Proibido subir lógica de balanço de horas ou cálculo de compensação sem cobertura unitária prévia.