## Contexte

Changement d'outillage limité au hook `.claude/hooks/guard_bash.py`, à son auto-test et à sa documentation. Aucun
module du reactor n'est touché. Motivation : voir `proposal.md`.

## Décisions

### D1 — Juger le `+` sur les refspecs, avec le push forcé

[Décision] `check_git_push` cherche le `+` en tête des arguments positionnels qui suivent le dépôt distant, dans la
condition qui juge déjà `--force` et `-f` : un seul message, et un refus rendu avant la confirmation de
`--force-with-lease`. Chercher un `+` dans tous les arguments est écarté : `-o +x` serait un faux refus.

### D2 — Chaîne `$'…'` de Bash

[Décision] Le découpage garde le `$` d'une chaîne `$'+a:b'` : `$+` en tête est donc jugé comme `+`.

### D3 — Limite déclarée

[Décision] Un `+` produit par une expansion dans la source (`$S:fix/x`, `{+a,b}:fix/x`, `"$(…):fix/x"`) n'est pas suivi : la
spec veut qu'une accolade en source passe, et une source tenue par une variable est d'usage courant. La limite est
écrite sous « Non suivis ».

## Vérification

- Rouge : `test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push` sur le hook d'origine, 38 échecs (19 formes
  dans chacun des deux shells) ; les cas sans `+` passaient déjà. La forme `$'+a:b'` (D2) a été ajoutée ensuite, après
  avoir constaté que le hook l'acceptait.
- Vert après correction. Le test est rejoué avec des fins de ligne CRLF par `NEW_CASE_TESTS`.
- L'auto-test juge des commandes écrites et n'exécute aucun push.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Un push forcé est refusé, par option comme par refspec | Refspec simple préfixée par un plus | D1 | 1.1, 1.2 | `scripts/quality/test_guard_bash_hook.py#OptionCases.test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push` |
| idem | Refspec source:destination préfixée par un plus | D1, D2 | 1.1, 1.2 | même test |
| idem | Le refus l'emporte sur la confirmation du bail | D1 | 1.1, 1.2 | même test |
| idem | Push sans plus devant la refspec | D1 | 1.1, 1.2 | même test (`UNFORCED_REFSPECS`) |
