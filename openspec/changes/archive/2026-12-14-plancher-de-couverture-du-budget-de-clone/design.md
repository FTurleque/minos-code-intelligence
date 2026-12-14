# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage, design réduit. La direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `0b829679` (`origin/main`).

| Fait | Preuve |
|---|---|
| La classe est dans les préfixes, sans plancher de classe | `scripts/quality/check-jacoco.py:224`, `:230-239` avant ce changement |
| Mécanisme des minimums des frontières de confiance | `scripts/quality/check-jacoco.py`, `TRUST_BOUNDARY_MINIMUMS` |

## Décisions

**D1 — Plancher à la mesure moins environ 5 points.** [Décision] 0,82 et 0,76, sous 0,874 et 0,813.

**D2 — Minimums 0,75 et 0,70.** [Décision] Même écart que pour `TrustedRepositoryOpening` : ajuster reste possible, vider ne l'est pas.

**D3 — Mesure Windows assumée.** [Décision] Si Linux mesure moins que le plancher, `Verify (ubuntu-24.04)` échoue et le plancher se règle sur la mesure la plus basse, sans passer sous les minimums.

## Vérification

`check-jacoco.py --self-test` (rouge sur trois cas avant la table, puis 30 scénarios verts) et `run_gates.py`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Le budget d'un clone distant garde un plancher de couverture minimal | Plancher retiré | D1 | 1.2, 1.3 | cas « removed floor of the clone budget is refused » |
| idem | Classe retirée de son scope | D1 | 1.2, 1.3 | cas « clone budget removed from its scope is refused » |
| idem | Plancher abaissé | D2 | 1.2, 1.3 | cas « lowered floors of the clone budget are refused » |

## Questions ouvertes

Aucune.
