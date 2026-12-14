# Design

## Contexte

Changement d'outillage : un hook de l'agent, son auto-test et une page (motivation : `proposal.md`).

[Existant vérifié] à `0b829679` : `check_git` (`.claude/hooks/guard_bash.py:467-470`) refuse un `git rebase` dont un argument contient `commit.gpgsign=false`, casse ignorée. `check_signing_value` (`:322-330`) porte la lecture unique d'une valeur (`GIT_TRUE`, `GIT_FALSE`, `:61-62`), employée par `git config` et par `-c`, pas par ce texte.

## Décisions

### D1 — Extraire chaque valeur écrite et la juger par `check_signing_value`

[Décision] Dans chaque argument d'un `git rebase`, chaque occurrence de `commit.gpgsign=` (casse ignorée) donne une valeur : le contenu des guillemets qui l'entourent entièrement, sinon les caractères jusqu'à la fin du mot du shell (blanc, guillemet, `;`, `&`, `|`, `(`, `)`, `<`, `>`, `\`, accent grave, `}`). Un premier caractère `\` ou accent grave reste dans la valeur, qui devient illisible. Chaque occurrence est jugée : une valeur ne masque pas la suivante. La valeur suit `check_signing_value` : fausse, refus ; illisible ou rejetée par git, confirmation ; vraie, passe.

Alternatives écartées : énumérer les valeurs dans le texte cherché (deuxième grammaire à maintenir) ; juger le texte exécuté comme une commande entière (push, alias et autres commandes de `--exec` sont déclarés non suivis).

Compromis : le texte n'est pas analysé comme le ferait le shell. `commit.gpgsign=` cherché par une commande exécutée (`grep 'commit.gpgsign=' f`) est lu comme une valeur vide et refusé, comme l'était déjà la recherche de `commit.gpgsign=false`.

### D2 — Effets sur les décisions antérieures

[Décision] `=falsey` et les autres valeurs qui commencent par `false` sans être un booléen (contenu entre guillemets compris) passent de refus à confirmation : git les rejette, et `-c` les traite déjà ainsi.

## Vérification

`python scripts/quality/test_guard_bash_hook.py` (Bash et PowerShell, rejoué en CRLF, textes aléatoires), `test_claude_hooks_worktree.py`, `python .claude/scripts/run_gates.py --fast`, `openspec validate --all --strict`. Comparaison avant et après sur un lot de commandes et des textes aléatoires, sans commande exécutée. Aucun shell n'exécute les cas jugés : seule la lecture du garde est éprouvée.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée | Même lecture dans le texte exécuté par `git rebase` | D1, D2 | 1.1, 1.2 | `test_guard_bash_hook.py` : `SIGNING_TURNED_OFF`, `SIGNING_UNREADABLE`, `SIGNING_KEPT`, `test_the_text_run_by_rebase_reads_a_value_like_the_command_line` |
| Même exigence | Scénarios existants, inchangés | D1 | 1.2 | `test_a_configuration_that_turns_commit_signing_off_is_refused` |
