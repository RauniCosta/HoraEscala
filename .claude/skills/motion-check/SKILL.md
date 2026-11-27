---
name: motion-check
description: Revisa as animações e transições das telas Flutter do ListAnalista com os princípios do motion.dev (duração, easing, springs, animações de layout e de saída, interrupção, stagger, reduced motion) traduzidos para Flutter. Use ao criar ou alterar animações, transições de tela, listas que reordenam (corredores, carrinho), feedback de toque, ou ao auditar movimento e acessibilidade (prefers-reduced-motion) antes de um commit ou APK.
---

# motion-check — movimento no ListAnalista

Referência: <https://motion.dev/docs> (biblioteca JS/React; aqui só os **princípios**, aplicados com as APIs do Flutter). Regras do projeto: `.design/DESIGN.md` (curva `Curves.easeOutQuart` 220 ms na reordenação de corredores e no check do item; `prefers-reduced-motion`) e `.project/COMPLIANCE.md` §3.

## 1. Levantar
1. Liste o que anima no escopo: `Animated*`, `*Transition`, `AnimationController`, `Hero`, `PageRouteBuilder`, `AnimatedList`, `AnimatedSwitcher`, `Curves.`, `Duration(milliseconds`.
2. Liste também as **mudanças de estado sem animação** que o DESIGN pede animadas (reordenar corredores, marcar no carrinho, item que some da lista).

## 2. Verificar (motion.dev → Flutter)
| Princípio | Como conferir no Flutter |
| :--- | :--- |
| **Propósito** | Toda animação comunica estado (entrou, saiu, mudou de lugar). Nunca é o único sinal: sempre `Ícone + Rótulo + Cor`. |
| **Duração** | Feedback 100–200 ms; transições 200–300 ms; nada de resposta a toque acima de 400 ms. A saída é mais curta que a entrada. Use as constantes do tema, sem números soltos repetidos. |
| **Easing** | Entrada: `Curves.easeOutQuart`/`easeOut`. Saída: `easeIn`. Nunca `linear` em UI (só em progresso indeterminado). |
| **Springs** | Gesto, arrasto e reordenação usam física (`SpringSimulation`/`SpringDescription`, `animateWith`) e herdam a velocidade do gesto. `easeOutBack` com moderação. |
| **Transform/opacity** | Anime `FadeTransition`, `SlideTransition`, `ScaleTransition`, `AnimatedOpacity`. Evite animar largura/altura/padding de listas grandes a cada frame. Use `RepaintBoundary` em itens animados pesados. |
| **Layout** (`layout`) | Item que muda de posição usa `AnimatedList`/`SliverAnimatedList` ou `AnimatedSwitcher` com `Key` estável. Mudança de tamanho usa `AnimatedSize`. |
| **Saída** (`AnimatePresence`) | O que sai da tela (item comprado, snackbar, sheet) anima a saída: `AnimatedList.removeItem` ou `AnimatedSwitcher`. Não remova direto do `setState`. |
| **Interrupção** | Um toque novo redireciona a animação a partir do valor atual (`controller.animateTo`), sem `reset()` nem salto. |
| **Stagger** | 30–50 ms por item com `Interval`; total ≤ 300 ms; só nos primeiros itens visíveis. |
| **Reduced motion** | `MediaQuery.disableAnimationsOf(context)` → `Duration.zero` ou só crossfade; nada de deslocamento, escala ou parallax. |
| **Recursos** | `AnimationController` criado em `initState`, `dispose()` chamado, `TickerProviderStateMixin`. Nenhuma animação infinita bloqueia `pumpAndSettle`. |

## 3. Testar (TDD)
- Teste de widget do estado final com `pumpAndSettle`, e de um quadro intermediário com `pump(const Duration(milliseconds: 110))` quando a animação for o comportamento pedido.
- Mesmo teste com `MediaQuery(data: MediaQueryData(disableAnimations: true))`: o estado final aparece sem esperar a duração.
- Mantenha os guidelines WCAG já usados nos testes de tela (`textContrastGuideline`, `labeledTapTargetGuideline`, `androidTapTargetGuideline`).

## 4. Relatar
Para cada achado: `arquivo:linha`, o princípio violado, a correção sugerida e a gravidade (**bloqueia**: acessibilidade/reduced motion ou estado só por movimento; **ajustar**: duração/easing; **sugestão**: polimento). Termine dizendo o que não foi possível verificar (por exemplo, fluidez real só no aparelho).
