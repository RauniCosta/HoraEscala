# Índice Mestre de Agent Skills (`SKILLS_INDEX.md`)

> **Padrão:** Agent Skills Open Standard (`agentskills.io`)
> **Mecanismo:** Divulgação Progressiva de Contexto (*Progressive Disclosure* - Lazy Loading) para o projeto **PontoSync Android**.

## 1. Tabela de Roteamento de Skills

O agente consulta esta tabela para carregar o ficheiro `SKILL.md` correspondente estritamente sob demanda conforme `AGENTS.md`:

| Skill | Comando Slash | Caminho do Arquivo | Descrição / Função Principal |
| :--- | :--- | :--- | :--- |
| **`pdf-parser`** | `/pdf-parser` | `.github/skills/pdf-parser/SKILL.md` | Extração determinística de PDF/texto de espelho de ponto Senac (Cabeçalho, Escalas `P0032`/`P1383`, Marcações diárias e Verbas `V003`, `V154`, `V171`, `D036`, `C502`, `C300`, `C503`). |
| **`balance-calculator`** | `/balance-calculator` | `.github/skills/balance-calculator/SKILL.md` | Cálculo de saldo líquido mensal e acumulado (`V154 - D036 - C502`), dedução de compensações agendadas e geração de relatório para a coordenação. |
| **`holiday-sync`** | `/holiday-sync` | `.github/skills/holiday-sync/SKILL.md` | Integração com a API de feriados (`https://rodriguesfas.github.io/holidays/`), cache local em Room com revalidação anual e verificação de dias úteis/feriados. |
| **`ui-ux-pro-max`** | `/ui-ux-pro-max` | `.claude/skills/ui-ux-pro-max/SKILL.md` | Inteligência de UI/UX para Jetpack Compose: Bento Grid, Data Viz vetorial (`Canvas`), Identificação Tripla (`Ícone + Rótulo + Cor`), ergonomia *Thumb Zone*, feedback tátil e WCAG 2.1 AA. |
| **`impeccable`** | `/impeccable` | `.claude/skills/impeccable/SKILL.md` | Auditoria e polimento visual *Clean-Slate*, eliminação de anti-padrões e verificação de contraste/hierarquia. |
| **`motion-check`** | `/motion-check` | `.claude/skills/motion-check/SKILL.md` | Revisão de microinterações e transições de layout. |

## 2. Protocolo de Invocação de Skills (Lazy Load)
1. **Instrução de Boot:** O agente avalia a tarefa pendente no `.project/PLANO.md` e o estado em `.project/STATUS.md`.
2. **Carregamento Condicional:** Carrega apenas a skill do domínio ativo antes de iniciar o ciclo TDD (`RED -> GREEN -> REFACTOR`).
