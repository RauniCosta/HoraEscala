# Política de Privacidade — PontoSync (`br.com.pontosync`)

**Última atualização:** 10 de novembro de 2026  
**Responsável:** PontoSync Project (`https://github.com/RauniCosta/HoraEscala`)

## 1. Visão Geral e Compromisso com a LGPD
O aplicativo **PontoSync** (`br.com.pontosync`) foi projetado sob o princípio de *Privacy by Design* e em conformidade com a Lei Geral de Proteção de Dados Pessoais (Lei nº 13.709/2018 — LGPD). O aplicativo **não coleta, não armazena em nuvem e não compartilha** dados pessoais, documentos de ponto ou informações trabalhistas com servidores externos.

## 2. Processamento Local de Arquivos PDF
Quando o usuário seleciona um arquivo PDF de espelho de ponto por meio do seletor oficial do sistema Android (`Storage Access Framework`), o arquivo é lido exclusivamente na memória local do dispositivo para extração das marcações e verbas (`V003`, `V154`, `V171`, `D036`, `C502`) e salvo unicamente no banco de dados interno do aparelho (`SQLite / Room`).

## 3. Uso da Conexão com a Internet
A permissão `android.permission.INTERNET` é utilizada exclusivamente para consultar o calendário público de feriados em `https://rodriguesfas.github.io/holidays/`, sem envio de qualquer identificador pessoal.

## 4. Compartilhamento Iniciado pelo Usuário
O envio do relatório de agendamento de compensação para a coordenação ocorre exclusivamente por ação voluntária do usuário através do seletor nativo do Android (`Intent.ACTION_SEND` / `ACTION_SENDTO`), utilizando o cliente de e-mail ou mensageiro de sua escolha.

## 5. Contato
Em caso de dúvidas sobre esta Política de Privacidade, abra uma issue ou utilize o contato oficial do projeto:
- **Repositório:** `https://github.com/RauniCosta/HoraEscala`
