# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage et de documentation, design réduit. La direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `0b8296793` (`origin/main`).

| Fait | Preuve |
|---|---|
| Le SHA est lu par `re.match` avec `^[0-9a-f]{40}$` | `scripts/quality/check-agent-plugins.py:49` |
| La limite « through a glob » est écrite dans le gate des outils | docstring de `scripts/quality/check-tools-manifest.py` |
| Le buildscript est verrouillé strictement et ne nomme que 2.20.1 | `minos-intellij/build.gradle.kts:6-13,28`, `minos-intellij/buildscript-gradle.lockfile:58-59` |
| 2.20.0 n'est resté que dans les sommes après la montée | commits `b581f76cd` (montée) et `88b578d81` (sommes ajoutées à côté) |
| L'exigence des cycles attend quatre cycles, la table est vide | `openspec/specs/frontieres-de-modules/spec.md:58`, `scripts/architecture/module_boundary_packages.py:275` |
| Les trois inexactitudes de `java-api.md` sont dites corrigées par le suivi | `docs/project/audits/2026-11-15/SUIVI.md:350` |

## Décisions

**D1 — Refuser tout motif, non le reconnaître.** [Décision] Savoir si `node-v*.tar.xz` désigne le fichier vérifié demanderait d'émuler le shell et le contenu de `/tmp`. Aucune des instructions de l'image n'emploie de motif : le gate le refuse, avant comme après le contrôle. Alternative écartée : exiger qu'une commande nomme le fichier après le contrôle ; le paquet NuGet de scip-dotnet est consommé par son dossier.

**D2 — `fullmatch`, sans ancres.** [Décision] `$` accepte un saut de ligne final.

**D3 — Retirer les sommes sur preuve statique.** [Décision] Le verrou du buildscript est strict et seule la version 2.20.1 est demandée : rien ne peut résoudre 2.20.0. Si une résolution la demandait, la vérification Gradle échouerait (fail-closed) dans les jobs du plugin. Aucun Gradle n'est lancé ici.

## Vérification

`python scripts/quality/test_check_agent_plugins.py`, `python scripts/quality/test_check_tools_manifest.py`, `python scripts/quality/check-toolchain-baseline.py`, `python .claude/scripts/run_gates.py --fast`, `openspec validate --all --strict` ; jobs du plugin IntelliJ à la PR.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Les marketplaces de plugins d'agent sont épinglés par commit | Marketplace sans SHA complet | D2 | 1.1, 1.2 | `test_a_marketplace_on_a_sha_of_39_or_41_characters_is_refused`, `test_a_marketplace_on_a_sha_followed_by_a_line_break_is_refused` |
| socle-d-execution › Aucun motif de shell ne désigne une archive vérifiée de l'image | Archive désignée par un motif | D1 | 2.1, 2.2 | `test_an_archive_named_through_a_glob_is_refused`, `test_a_glob_before_the_check_is_refused`, `test_the_shipped_dockerfile_extracting_the_node_archive_through_a_glob_is_refused` |
| idem | Motif entre guillemets | D1 | 2.1, 2.2 | `test_a_quoted_pattern_and_a_test_bracket_are_no_glob` |
| frontieres-de-modules › Un cycle de packages absent de la table des cycles connus est refusé | Cycle connu inchangé, Dépôt analysé | — | 4.1 | `test_a_known_cycle_unchanged_is_accepted`, `check-module-boundaries.py` |

## Questions ouvertes

Aucune.
