---
name: encerrar
description: Encerra a sessão de trabalho no ListAnalista com um roteiro fixo: levanta pendências, verifica, atualiza PLANO/STATUS/CHANGELOG/TESTES_CAMPO e o ai-memory, faz commits atômicos, deixa o handoff da próxima sessão e oferece limpar a conversa. Use em "/encerrar", "/encerrar rapido", "vou encerrar", "fechar a sessão", "registrar tudo e commitar", ou ao atingir 80% da janela de contexto; é o que o comando /fim do plugin encerrar-sessao pede.
---

# encerrar — fim de sessão no ListAnalista

Pedir esta skill autoriza os **commits locais** do passo 4 e o **handoff** do passo 5. Não autoriza mais nada: veja "Nunca sem perguntar". Limpar a conversa (passo 7) é sempre perguntado.

Modos: `/encerrar` faz todos os passos. `/encerrar rapido` faz o passo 1, atualiza só o `STATUS.md` no passo 3, e segue para os passos 4, 5 e 6, sem o passo 2. Nesse modo, diga no relatório que nada foi verificado.

## 1. Levantar (só leitura)
```bash
git status --short
git log --oneline @{u}..HEAD
git worktree list
```
Monte a lista do que está pendente:
- **Arquivos sem commit:** para cada um, leia o diff ou o conteúdo e proponha **commitar**, **ignorar** ou **deixar como está**. Arquivo que não veio do trabalho desta sessão não entra em commit sem o usuário dizer.
- **Commits sem push.**
- **Tarefas do `PLANO.md`** concluídas nesta sessão e ainda não marcadas.
- **Sobras:** processos que você iniciou e ainda estão de pé (porta 8080, servidores de preview), worktrees e pastas temporárias. Encerre o que for seu e possa ser encerrado; o resto vai para o relatório.

Pergunte ao usuário só o destino dos arquivos que não vieram desta sessão. Numa sessão sem nada a registrar, diga isso e pare.

## 2. Verificar
- `flutter analyze --fatal-infos --fatal-warnings`.
- Os testes focados do que mudou (linha "Testes focados" da etapa no `PLANO.md`). Mudou `firestore.rules`: testes de rules também.
- Suíte completa só se esta sessão fechou release ou vai gerar APK/tag.
- Só documentação mudou: pule este passo e diga isso.

**Teste falhando:** não commite como se estivesse pronto. Corrija se for da tarefa; senão, pare e pergunte, e registre a falha no `STATUS.md`.

## 3. Registrar
Atualize só o que mudou de fato, conferindo cada afirmação contra o código e o git. Nada de marcar como feito o que não foi verificado.

| Arquivo | Quando | O quê |
| :--- | :--- | :--- |
| `.project/PLANO.md` | tarefa concluída | Marcar `[x]`; o que ficou de fora vai em nota na própria linha |
| `.project/STATUS.md` | sempre | Estado atual, último commit, bloqueios e próxima tarefa. Alvo: menos de 50 linhas; ao passar disso, condense o histórico antigo em vez de só acrescentar |
| `CHANGELOG.md` | mudou algo para o usuário | Em "Não lançado", na linguagem de quem usa o app |
| `.project/TESTES_CAMPO.md` | houve entrega ou retorno de campo | Roteiro ou retorno; retorno vira tarefa no `PLANO.md` antes de implementar |
| `.design/DESIGN.md` | mudou componente ou token | Seção correspondente |
| `.project/IDEIA.md` | mudou regra de negócio | RN correspondente |

**ai-memory:** não registre o andamento da sessão, porque os hooks já capturam isso. Se surgiu decisão do cliente, armadilha ou procedimento novo:
1. Mostre ao usuário a lista curta do que pretende gravar e por quê.
2. Grave o que ele aprovar, seguindo a skill `ai-memory-durable-pages` (`decisions/`, `gotchas/`, `procedures/`).
3. Atualize uma página existente em vez de criar outra sobre o mesmo assunto. Regra do tipo "sempre faça X" vai para o `CLAUDE.md`.
4. Página que esta sessão tornou errada: corrija.

## 4. Commitar
- Um commit por assunto, adicionando os arquivos **pelo nome**. Nunca `git add .` nem `git add -A`.
- Rode `dart format` só nos arquivos `.dart` tocados, nunca em `lib test` inteiros.
- Mensagem no padrão do projeto: `tipo(escopo): resumo [TAREFA]`. Termine com a linha de atribuição indicada pelo sistema.
- Registros da sessão: `docs: atualiza status e plano`, separado do código.
- Nunca use `--no-verify` nem `--amend` em commit já enviado. Se um hook falhar, corrija a causa.

Confira com `git status --short` e `git log --oneline -5`.

## 5. Deixar o handoff
Crie o handoff com `memory_handoff_begin`, seguindo a skill `ai-memory-handoff`: resumo de duas ou três frases, próximos passos e dúvidas abertas. O detalhe permanente fica nos documentos e nas páginas, não aqui. Crie um só, no fim, depois dos commits, para ele citar o estado real.

## 6. Relatório final
Em pt-BR e curto:
- **Commitado:** hash e assunto de cada commit.
- **Verificado:** o que rodou e o resultado; o que não rodou e por quê.
- **Registrado:** documentos, páginas do ai-memory e handoff.
- **Pendente:** cada item com o motivo.
- **Precisa de você:** uma pergunta por decisão aberta (veja abaixo).

## 7. Oferecer limpar a conversa
Só depois do relatório, e só se os commits saíram e o handoff foi criado. Pergunte uma vez se pode limpar a conversa; a resposta não vem embutida no pedido de encerramento, nem no `/fim`.
- **Sim, no app desktop:** chame `mcp__ccd_session_mgmt__clear_session` com `session_id: "self"`. O app pede a aprovação dele e limpa quando o turno termina, então escreva tudo o que tiver a dizer antes da chamada. A conversa antiga continua em "Resume previous session".
- **Sim, sem essa ferramenta** (terminal, outro cliente): peça ao usuário para digitar `/clear`.
- **Não, ou ficou algo pendente que precisa da resposta dele:** não limpe.

Na conversa nova, o hook do ai-memory entrega o handoff do passo 5.

O plugin `encerrar-sessao` (pasta de mods do usuário, fora do repositório) mostra as pendências do git acima do prompt, avisa perto de 80% do contexto e tem o comando `/fim`, que pede este roteiro. Ele só dispara; quem faz o trabalho é esta skill.

## Nunca sem perguntar
Push, tag, release, geração de APK, deploy de Web ou de rules, e exclusão de arquivo ou página. Liste no relatório o que está pendente e pergunte; mesmo que o usuário tenha aprovado na sessão anterior, a aprovação não vale para esta.

## Não commitar
`env/`, `android/key.properties`, chaves e qualquer credencial, mesmo que o usuário peça para "commitar tudo": avise e deixe de fora. Em dúvida sobre um arquivo, pergunte.
