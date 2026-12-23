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

[Réalisé] `run_entry_point` écrit l'arbre et capture les deux flux : les échecs attendus n'apparaissent pas dans le journal
de la CI. L'appel ne passe pas `--self-test`, il n'y a donc pas de récursion. Les deux arbres contiennent aussi un `pr-ci.yml`
sans jalon, car un arbre sans aucun workflow est refusé.

### D2 — Couvrir aussi `check(root)`

[Réalisé] Retirer l'appel de `check(root)`, la règle des noms de production, survivait de la même façon. Un troisième arbre,
fautif par son seul `Catalog.java`, le couvre. C'est un arbre distinct, pour que celui des deux règles ne porte que ses deux
fautes. L'exigence ne cite que ces deux règles ; ce cas va au-delà, sans changer le comportement du gate.

Limite : `main()` lit la liste `KNOWN_MILESTONE_IDENTIFIERS` réelle, vide aujourd'hui. Une entrée ajoutée serait périmée sur
les arbres temporaires et ferait échouer ces cas ; la liste ne fait que diminuer.

## Qualification des capacités

Sans changement : une règle existante gagne une preuve.

## Vérification

Mutants sur des copies de `scripts/quality`, joués sous Windows le 2026-12-23 (code de sortie de `--self-test`) :

| Appel retiré de `main()` | Avant | Après |
|---|---|---|
| aucun (original) | 0 | 0 |
| `check(root)` | 0 (survit) | 1 |
| `check_permanent_gates(root)` | 0 (survit) | 1 |
| `check_milestone_workflows(root)` | 0 (survit) | 1 |
| les deux derniers ensemble | 0 (survit) | 1 |

Contrôles joués, tous à 0 : le gate et son `--self-test`, `check-ci-wiring.py`, `check-single-execution.py`,
`check-comment-language.py`, `run_gates.py --fast` (33 gates sur 33), `check-capability-dossiers.py` et
`openspec validate --all --strict`. La suite complète `run_gates.py` (avec les auto-tests des autres gates, plus de 10 min)
n'est pas jouée dans ce changement : elle l'est après l'intégration du sprint. Linux n'est prouvé que par le job `invariants`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| audit-qualite-code › Le point d'entrée du gate des jalons exécute chacune de ses règles | Arbre qui enfreint les deux règles | D1 | 1.1 | `--self-test`, `entry_point_problems` : code 1, deux messages |
| idem | Arbre conforme | D1 | 1.1 | `--self-test`, `entry_point_problems` : code 0, aucun message |
| idem | Appel retiré | D1, D2 | 1.2 | mutants manuels, tableau de la section Vérification |

## Questions ouvertes

Aucune.
