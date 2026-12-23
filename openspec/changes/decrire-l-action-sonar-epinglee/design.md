## Contexte

Constat AUD-DEP-20 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Élément | Workflow | `supply-chain.md` |
|---|---|---|
| Version | v9.0.0 | v8.5.1 |
| Commit | `df8fcbf6…` | `70bad232…` |

Changement majeur annoncé par la v9.0.0 : retrait de la dépendance à `unzip` sous Windows. Le job `sonar` tourne sous Ubuntu.

## Décisions

### D1 — Réécrire la relecture

[Proposition] Remplacer le paragraphe par l'état de la v9.0.0, à la forme présente, chaque valeur relue à la source.

### D2 — Lier la page au workflow

[Proposition] Étendre `check-workflow-pins.py`, déjà exécuté par la CI : le commit et la version de l'action qui reçoit
`SONAR_TOKEN` doivent figurer dans la section « Jeton SonarCloud ». Une montée Dependabot échoue alors tant que la relecture n'est pas écrite.

## Qualification des capacités

Le gate prouve l'accord des deux textes, non la qualité de la relecture.

## Vérification

`python scripts/quality/test_check_workflow_pins.py` et `python scripts/quality/check-workflow-pins.py`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › La relecture écrite porte sur l'action qui reçoit le jeton d'analyse | Action montée sans relecture | D2 | 1.1, 1.2 | à compléter |
| idem | Version fausse à côté du bon commit | D2 | 1.1, 1.2 | à compléter |
| idem | Section absente | D2 | 1.1, 1.2 | à compléter |
| idem | Dépôt réel | D1 | 1.3 | à compléter |

## Questions ouvertes

Aucune.
