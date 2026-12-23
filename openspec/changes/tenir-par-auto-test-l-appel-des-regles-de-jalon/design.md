## Contexte

Constat AUD-TST-24 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

`main()` additionne `check(root)`, `check_permanent_gates(root)` et `check_milestone_workflows(root)`. L'auto-test
appelle ces fonctions une à une et n'exécute jamais `main()` sur un arbre.

## Décisions

### D1 — Exécuter le point d'entrée

[Proposition] L'auto-test appelle `main(["--root", <arbre>])` et capture la sortie. L'arbre fautif contient
`scripts/quality/check-m24-x.py` et un workflow `m0-x.yml` déclenché par `push`, et rien d'autre de fautif : chaque message
prouve l'appel de sa règle.

## Qualification des capacités

Sans changement : une règle existante gagne une preuve.

## Vérification

Mutants sur une copie : chaque appel retiré à son tour fait échouer `--self-test`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| audit-qualite-code › Le point d'entrée du gate des jalons exécute chacune de ses règles | Arbre qui enfreint les deux règles | D1 | 1.1 | à compléter |
| idem | Arbre conforme | D1 | 1.1 | à compléter |
| idem | Appel retiré | D1 | 1.2 | à compléter |

## Questions ouvertes

Aucune.
