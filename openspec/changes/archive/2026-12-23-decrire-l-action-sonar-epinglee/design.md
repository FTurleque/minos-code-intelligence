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

Relu le 2026-12-23 par `gh api` : commit du tag, avis publiés, `action.yml` et `src/main/` au commit épinglé, fichiers de la
pull request amont 320. Deux précisions par rapport au constat : `GHSA-f79p-9c5r-xg88` touche les versions ≥ 4 et ≤ 5.3.0 ;
le retrait de `unzip` porte sur `install-build-wrapper` et `deprecated-c-cpp`, que le job n'appelle pas.

### D2 — Lier la page au workflow

[Proposition] Étendre `check-workflow-pins.py`, déjà exécuté par la CI : le commit et la version de l'action qui reçoit
`SONAR_TOKEN` doivent figurer dans la section « Jeton SonarCloud ». Une montée Dependabot échoue alors tant que la relecture n'est pas écrite.

Précisions retenues à la réalisation :

- l'action est trouvée par structure : l'étape de `pr-ci.yml` dont l'`env:` ou le `with:` porte `secrets.SONAR_TOKEN` et dont `uses:` est une action externe. Son nom n'est écrit nulle part dans le gate ;
- la page est lue sous la forme `` `vX.Y.Z`, commit `<sha>` ``. L'ensemble des couples de la section doit égaler celui du workflow : une bonne version citée ailleurs dans la section, ou un ancien couple laissé en place, ne passe pas ;
- aucune action trouvée, `pr-ci.yml` absent ou page absente : refus. L'arbre minimal de l'auto-test porte donc un `pr-ci.yml` et une page conformes, ce qui change ses compteurs attendus ;
- le numéro de version des commandes `gh api` citées dans le paragraphe n'est pas contrôlé.

## Qualification des capacités

Le gate prouve l'accord des deux textes, non la qualité de la relecture.

## Vérification

`python scripts/quality/test_check_workflow_pins.py` et `python scripts/quality/check-workflow-pins.py`, puis
`check-ci-wiring.py`, `check-single-execution.py`, `check-current-docs.py`, `check-comment-language.py`,
`python .claude/scripts/run_gates.py --fast`, `python scripts/docs/check-capability-dossiers.py` et
`openspec validate --all --strict`. La suite complète `run_gates.py` (auto-tests de tous les gates, plus de dix minutes)
n'est pas jouée dans ce change : le pilote du sprint la rejoue après intégration.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › La relecture écrite porte sur l'action qui reçoit le jeton d'analyse | Action montée sans relecture | D2 | 1.1, 1.2 | `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_another_commit_in_the_workflow_is_refused_and_names_both_commits` |
| idem | Version fausse à côté du bon commit | D2 | 1.1, 1.2 | `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_another_version_beside_the_right_commit_is_refused` |
| idem | Section absente | D2 | 1.1, 1.2 | `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_a_page_without_the_section_is_refused` |
| idem | Dépôt réel | D1 | 1.3 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_the_repository_passes_the_gate` |

## Questions ouvertes

Aucune.
