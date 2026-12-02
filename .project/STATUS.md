# PontoSync Android - Status da Sessão (`STATUS.md`)

- **Última Atualização:** 2026-12-02
- **Estado Global:** AJUSTES DE QUINZENAS E SALDO EM MARCAÇÃO FALTANTE (`ÍMPAR`) NA JUSTIFICATIVA DE PONTO IMPLEMENTADOS E VALIDADOS (`BUILD SUCCESSFUL`)
- **Redesign Visual & Nova Função Aplicados:**
  1. **Sistema Visual & Tema (`Theme.kt`, `ImpeccableComponents.kt`):** Paleta editorial Papel Alabastro & Tinta Carbono (com Modo Escuro Obsidiana & Giz), superfícies *hairline* `1.dp` e tipografia Sans-Serif tabular (`tnum`).
  2. **Chrome & Navegação (`MainActivity.kt`):** `enableEdgeToEdge()`, TopBar limpa e barra inferior com 4 abas (`Saldo`, `Importar`, `Agenda`, `Justificar`).
  3. **Nova Aba `Justificar` (`JustificationScreen`, `JustificationViewModel`, `JustificationReportTextParser`, `JustificationRulesEngine`, `AndroidPdfBoxJustificationPdfService`):**
     - Lê o PDF enviado pelo RH (`RVE0202R`, testado no arquivo real `docs/JUSTIFICATIVA PONTO_11.pdf`).
     - Aplica automaticamente as regras: `Crédito`/`Débito` exigem `Motivo`; `Ímpar` exige `Motivo` + marcação(ões) faltante(s) (`1ªMar`..`8ªMar` com sugestão automática baseada na escala) e, caso o total trabalhado resultante gere `Crédito` ou `Débito` (> 10 min de tolerância), solicita e grava também o motivo do saldo (`balanceReason`); `Falta` exige `Motivo` somente quando **anterior** à data de preenchimento (faltas futuras são ignoradas automaticamente).
     - Controle de **1ª e 2ª Quinzenas** (`SharedPreferencesJustificationHistoryRepository`): salva o último dia justificado na 1ª quinzena por período do RH (`periodKey`), abrindo a 2ª quinzena automaticamente sem travar com dias já justificados e sem regravar esses dias no PDF.
     - Sobrepõe os textos e marcações diretamente nas células originais do PDF do RH em `Dispatchers.IO` e permite **Compartilhar PDF preenchido** (`FileProvider`) ou **Salvar no aparelho** (`CreateDocument`).
  4. **E-mails Multi-Usuário & Perfil Configurável (`UserEmailProfile`, `SharedPreferencesUserProfileRepository`, `GenerateCoordinatorReportUseCase`, `GenerateJustificationEmailUseCase`):**
     - Removidos cargo/dados fixos de um colaborador específico; qualquer usuário pode configurar localmente seu **Nome**, **Cargo/Setor**, **E-mail da Coordenação**, **E-mail do RH** e **Saudação padrão** pelo ícone de perfil na barra superior ou diretamente no compositor das abas `Agenda` e `Justificar`.
- **Artefatos Gerados e Assinados (`release/`):**
  - **Instalador Direto para Celular (APK Release Assinado V1-V4):** `release/PontoSync-v1.2.0-release-instalador.apk`
  - **Publicado em GitHub Releases:** tag `v1.2.0` (`RauniCosta/HoraEscala`)
- **Bloqueios:** Nenhum.
