---
name: pdf-parser
description: Extração determinística de PDF/texto de espelho de ponto com marcações diárias, escalas e verbas (V003, V154, V171, D036, C502, C300, C503).
---

# Skill: `pdf-parser` (Parser de Espelho de Ponto)

## 1. Estrutura Esperada do Espelho de Ponto
Com base no formato padrão de espelho de ponto PDF:

1. **Cabeçalho do Colaborador:**
   - `Empregador`: ex. `Instituicao Exemplo Ltda`
   - `CNPJ`: ex. `00.000.000/0001-00`
   - `Colaborador`: ex. `Colaborador Exemplo`
   - `Cargo`: ex. `Monitor de Educacao Profissional - 16h` ou `30h`
   - `CPF`: ex. `000.000.000-00`
   - `Local`: ex. `UNID01 - Tecnologia e Infra Estrutura`
2. **Tabela de Escalas (`Escala`):**
   - Formato com vigência (início e fim) ou apenas início:
     - `P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório`
     - `P1383 - Escala P1383 - Mensalista 1 01/09/2026 20033 13:30 17:30 18:30 22:26 Não`
3. **Tabela de Marcações (`DATA`):**
   - Começa com data `dd/MM/yyyy`, dia da semana (`Seg`, `Ter`, `Qua`, `Qui`, `Sex`, `Sáb`, `Dom`), tipo (`TRA`, `COM`, `DSR`), de 0 a 4 horários (`HH:mm`) e observações/ocorrências (`Compensado`, `Descanso`, `Compensação`, `CORPUS CHRISTI`, `REVOLUCAO CONSTITUCIO`, `INDEPENDENCIA DO`, `Suspensão Jogo Brasil`, `Troca de Escala...`).
   - Atenção: Em alguns PDFs, o texto da ocorrência (como `CORPUS CHRISTI` ou `Troca de Escala/Horari`) pode aparecer quebrado em 2 linhas ou antes do dia da semana na extração de texto do PDF. O parser deve normalizar linhas quebradas antes de extrair os tokens.
4. **Tabela de Verbas (`Verba` / `Horas`):**
   - Padrão: `<CODIGO> - <Descricao> <HH> : <MM>` (com espaços opcionais ao redor de `:`).
   - Pode continuar na página 2 (ex.: `ESPELHO_PONTO_8_2026.pdf` traz `C503 - Servico Externo 07 : 55` na página 2).
   - Códigos obrigatórios do domínio: `V003`, `V154`, `V171`, `D036`, `C502` (além de suportar `C300`, `C503`).
5. **Rodapé de Aceite Digital:**
   - `CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM dd/MM/yyyy HH:mm:ss`
