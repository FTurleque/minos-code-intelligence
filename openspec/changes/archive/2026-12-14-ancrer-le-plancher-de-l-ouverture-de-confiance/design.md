# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage, design réduit. La direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `062da0d9` (`origin/main`).

| Fait | Preuve |
|---|---|
| `trust_boundary_floor_problems` ne compare que le plancher de branches | `scripts/quality/check-jacoco.py:456-473` |
| L'auto-test juge la table réelle par cette fonction, dans le job `invariants` | `scripts/quality/jacoco_gate_self_test.py:217` |
| La classe est déclarée dans les préfixes et planchers de `m25-remote-distributed-indexing` | `scripts/quality/check-jacoco.py:226`, `:234` |

## Décisions

**D1 — Réutiliser `TRUST_BOUNDARY_MINIMUMS`.** [Décision] L'ouverture de confiance est une frontière de confiance au même titre que les processus de provider ; une seconde liste ferait deux mécanismes pour une règle.

**D2 — Minimums par compteur.** [Décision] Un minimum de branches seul laisserait abaisser le plancher de lignes à 0,10 sans échec. La table associe à chaque classe les compteurs qu'elle borne.

**D3 — Minimums 0,80 et 0,65, sous les planchers 0,86 et 0,68.** [Décision] L'écart laisse ajuster un plancher après un changement légitime de la classe, sans permettre de le vider. 0,65 en branches est la valeur proposée par le constat.

## Vérification

`python scripts/quality/check-jacoco.py --self-test` et `python .claude/scripts/run_gates.py`. Le gate sur un vrai rapport agrégé est exécuté par les deux jobs `Verify` de la PR.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › L'ouverture de confiance des dépôts analysés garde un plancher de couverture minimal | Plancher retiré | D1 | 1.1, 1.2 | `jacoco_gate_self_test.py`, cas « removed floor of the trusted opening is refused » |
| idem | Classe retirée de son scope | D1 | 1.1, 1.2 | cas « trusted opening removed from its scope is refused » |
| idem | Plancher abaissé | D2, D3 | 1.1, 1.2 | cas « lowered floors of the trusted opening are refused » |
| idem | Table réelle | D3 | 1.2 | cas « real table floors the trust-boundary classes » |

## Questions ouvertes

Aucune.
