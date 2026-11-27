# PontoSync — Ficha da Loja Google Play (`PLAY_STORE_METADATA.md`)

## 1. Dados do Desenvolvedor (Google Play Console)
- **Nome do Projeto / Desenvolvedor:** PontoSync Project
- **E-mail de Suporte:** `contato@pontosync.example` *(substitua pelo e-mail de suporte na loja)*
- **Website / Repositório:** `https://github.com/RauniCosta/HoraEscala`
- **Localização:** Brasil
- **Application ID (Package Name):** `br.com.pontosync`
- **Versão Inicial:** `1.0.0` (`versionCode = 1`)
- **SDK Alvo:** Android 15 (`targetSdk = 35`, `minSdk = 26`)

---

## 2. Textos da Ficha da Loja (Português - Brasil `pt-BR`)

### Nome do App (máx. 30 caracteres)
`PontoSync: Escala e Horas`

### Breve Descrição (máx. 80 caracteres)
`Importe espelhos de ponto PDF, calcule saldo (V154/D036/C502) e agende folgas.`

### Descrição Completa (máx. 4000 caracteres)
O **PontoSync** é o assistente definitivo para colaboradores e monitores que precisam conferir seu espelho de ponto em PDF, acompanhar o saldo real de banco de horas e formalizar pedidos de compensação junto à coordenação.

**Principais Recursos:**
- **Extração Determinística de Espelho de Ponto (PDF e Texto):** Importe o PDF mensal do seu espelho de ponto e visualize automaticamente as batidas diárias (`Entrada`, `Intervalo`, `Retorno`, `Saída`), ocorrências (`TRA`, `COM`, `DSR`, trocas de escala) e verbas.
- **Auditoria Completa de Verbas:** Cálculo automático e transparente das verbas:
  • `V003` — Salário (Horas Normais)
  • `V154` — Hora Extra 100% (Crédito +)
  • `V171` — Adicional Noturno
  • `D036` — Atrasos / Saídas Antecipadas (Débito -)
  • `C502` — Compensação já usufruída (Baixa -)
- **Dashboard Visual Bento Grid & Gráficos Vetoriais:** Visualize seu saldo líquido acumulado em destaque, sua equivalência em turnos de 4 horas e o gráfico comparativo mês a mês.
- **Sincronização de Feriados (Nacionais, Estaduais e Municipais):** Integração com API de feriados e cache offline para impedir agendamentos em domingos (DSR), sábados compensados ou feriados locais (incluindo SP e Franca-SP).
- **Relatório Formal para a Coordenação:** Gere em 1 toque a mensagem estruturada com todo o histórico por competência, datas solicitadas, justificativa e saldo remanescente para envio por e-mail ou WhatsApp.
- **100% Privado e Offline-First (LGPD):** Todos os PDFs e dados do espelho de ponto são processados exclusivamente na memória e banco local do seu aparelho.

---

## 3. Ativos Gráficos Gerados (Pasta `playstore/`)
- **Ícone de Alta Resolução (512 x 512 px, PNG 32-bit):** `playstore/icon-512x512.png`
- **Imagem de Destaque / Feature Graphic (1024 x 500 px, PNG):** `playstore/feature-graphic-1024x500.png`
- **Política de Privacidade (LGPD):** `playstore/PRIVACY_POLICY.md`

---

## 4. Respostas para o Formulário "Segurança dos Dados" (Data Safety)
- **O app coleta ou compartilha algum dos tipos de dados obrigatórios do usuário?** `Não`
- **Processamento Local:** Os documentos PDF selecionados pelo usuário via `OpenDocument` do Android são lidos localmente via `PDFBox` no próprio aparelho e armazenados apenas no banco local (`Room`).
- **Permissão `INTERNET`:** Utilizada exclusivamente para consultar a lista pública de feriados (`https://rodriguesfas.github.io/holidays/`).
