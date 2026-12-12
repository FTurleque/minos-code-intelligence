# Design

## Contexte

Motivation : voir `proposal.md`. Changement documentaire et d'outillage : design réduit à Contexte, état vérifié, écarts, décisions, vérification et traçabilité.

## État vérifié au HEAD

Commit `ab708c624` (`origin/main`).

| Fait | Preuve |
|---|---|
| L'index dit le sprint 13 « à archiver » et le sprint 14 « spécifié » ; les deux sont archivés | `docs/project/audits/README.md:9` ; `openspec/changes/` ne contient que `archive/` |
| Le suivi dit non corrigées trois inexactitudes de `java-api.md`, corrigées par le commit `c1196e4da` (2026-12-06) | `docs/project/audits/2026-11-15/SUIVI.md:337` ; `docs/user/java-api.md:402-407`, `:417`, `:428` |
| Le suivi laisse entendre qu'une interface du module à méthode `default` passe encore A11 ; elle est refusée, seule `FACADE_SUPERTYPES` est admise | `SUIVI.md:310` ; `docs/developer/quality-gates.md:88` |
| Versions écrites par la vue des blocs, suivies de celle du POM : PostgreSQL 42.7.14 / 42.7.15, Jackson 2.22 / 2.23.0, JGit 7.6 / 7.8.1, liaisons SCIP 0.9.0 / 0.10.0, SDK MCP 2.0.0 / 2.2.0 | `docs/architecture/arc42/05-vue-blocs.md:76`, `:84`, `:91`, `:121` ; `minos-storage/pom.xml:39` ; `pom.xml:52-63` |
| JGit 7.6 et SDK MCP 2.0 sont aussi dans la stratégie et les concepts transverses | `04-strategie-solution.md:56-57`, `08-concepts-transverses.md:46` |
| Aucun gate ne lit les liens des archives ; celui des dossiers de capacité lit les siens | `scripts/docs/check-capability-dossiers.py:143-151` |
| `openspec archive` déplace `openspec/changes/<nom>/` vers `openspec/changes/archive/<date>-<nom>/` : un niveau de plus | arborescence des archives |
| Le hook des fichiers protégés demande une confirmation avant l'édition d'une archive ou d'un workflow | `.claude/hooks/guard_paths.py:33-45` |

Mesure des liens relatifs de `openspec/changes/archive/` (879 fichiers Markdown, blocs de code et code en ligne exclus) : 18 liens relatifs, 15 cassés.

| Fichier archivé | Lignes | Cause |
|---|---|---|
| `2026-11-02-migrer-l-installation-des-outils-scip-vers-les-primitives/tasks.md` | 22 | profondeur |
| `2026-11-10-forcer-guava-dans-le-classpath-de-scip-java/design.md` | 242, 252 | texte proposé pour un autre fichier, lien relatif à celui-ci |
| `2026-11-19-trancher-la-langue-du-contrat-de-l-explorateur/design.md` | 150 | profondeur |
| `2026-11-26-aligner-la-prose-de-la-facade-apres-le-sprint-10/design.md` | 62, 63 (deux liens) | texte cité d'un ADR ; cible abrégée en `…` |
| `2026-12-06-aligner-la-documentation-courante-apres-le-sprint-12/proposal.md` | 5 | profondeur |
| `2026-12-06-aligner-la-documentation-courante-apres-le-sprint-13/proposal.md` | 5 | profondeur |
| `2026-12-06-confirmer-les-ecritures-de-configuration-git/proposal.md` | 5 | profondeur |
| `2026-12-06-epingler-les-plugins-d-agent/proposal.md` | 5 | profondeur |
| `2026-12-06-fermer-les-contournements-des-garde-fous-d-agent/proposal.md` | 5 | profondeur |
| `2026-12-06-lire-l-en-tete-et-les-throws-de-la-facade-dans-a11/proposal.md` | 5, 28 | profondeur |
| `2026-12-06-refuser-la-superclasse-et-eprouver-les-throws-de-la-facade/proposal.md` | 5 | profondeur |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit compte 12 liens cassés sur 15 ; la mesure en trouve 15 sur 18 | `ETAT-2026-12-06.md`, AUD-QUA-20 | mesure ci-dessus | Les quinze sont corrigés |
| L'audit ne cite que le pilote PostgreSQL ; quatre autres versions sont périmées | `ETAT-2026-12-06.md`, AUD-QUA-19 | `pom.xml:52-63` | Toutes retirées (D3) |
| La règle de rangement des audits et `/minos:audit-archive` interdisent toute réécriture des archives OpenSpec, liens compris | `docs/project/audits/README.md`, règle 4 ; `.claude/commands/minos/audit-archive.md:10` | `.claude/rules/documentation.md`, « liens oui, prose non » | Alignées sur la seconde : archiver un audit déplace des cibles de liens archivés |

## Décisions

**D1 — Corriger tous les liens, cible seule, et tenir par un gate.** [Décision] Retenue par le propriétaire le 2026-12-12. La prose et les libellés ne changent pas. Les liens cités de `forcer-guava-…` et d'`aligner-la-prose-…` mènent au même ADR que leur libellé nomme, depuis le fichier archivé. Aucune cible n'a disparu : la liste de tolérance naît vide.

**D2 — Un gate à part, `scripts/docs/check-archived-change-links.py`.** [Décision] Alternative écartée : étendre `check-capability-dossiers.py`, dont l'objet (dossiers et spécifications) et l'expression de lien (sans retrait du code) diffèrent. Le gate réutilise `gate_cli.py` (racine en paramètre, rapport, câblage au job `invariants`). Il compare la casse composant par composant et n'admet que `/` comme séparateur, pour un verdict identique sous Windows et Linux. Quand la même cible précédée d'un `../` existe, le message la propose : c'est le cas de l'archivage.

**D3 — Retirer les versions plutôt que les corriger.** [Décision] Une version recopiée dérive à chaque montée ; le POM fait foi. Tenue par la commande du scénario, sans gate, comme les décomptes d'auto-test des documents d'état.

**D4 — Aucune exigence pour AUD-QUA-18.** [Décision] L'état du suivi est de la prose datée : aucune commande locale ne le vérifie. La correction est relue contre `openspec/changes/` et l'historique Git, comme pour AUD-QUA-15.

## Vérification

`python scripts/docs/test_check_archived_change_links.py`, `python scripts/docs/check-archived-change-links.py`, commande du scénario des vues arc42, `check-ci-wiring.py`, `check-single-execution.py`, `check-workflow-pins.py`, `check-module-boundaries.py`, `run_gates.py --fast`, `openspec validate --all --strict`. Non vérifiable avant la PR : l'exécution du gate par le job `invariants` sous Linux.

Ce que le gate ne prouve pas : qu'une ancre existe, que la cible dit ce que le lien annonce, ni qu'une cible présente sur le poste est suivie par Git. Il lit ligne à ligne : un code en ligne coupé par un retour à la ligne ou un bloc de code indenté reste lu. Les liens HTML ne le sont pas.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Les liens relatifs des changements archivés mènent à un fichier du dépôt | Archivage sans recalcul de la profondeur | D1, D2 | 1.1, 1.2 | `test_check_archived_change_links.py` : `test_an_archiving_without_depth_recomputation_is_refused_with_the_right_target` |
| idem | Cible qui ne diffère que par la casse | D2 | 1.1, 1.2 | `test_a_target_in_another_case_is_refused` (constaté sous Windows ; Linux par le job `invariants`) |
| idem | Cible séparée par des barres obliques inverses | D2 | 1.1, 1.2 | `test_a_backslash_is_not_a_separator` |
| idem | Cible hors du dépôt | D2 | 1.1, 1.2 | `test_a_target_above_the_repository_is_refused` |
| idem | Texte qui n'est pas un lien relatif | D2 | 1.1, 1.2 | `test_code_blocks_and_code_spans_are_not_links`, `test_a_code_block_of_a_list_item_ends_at_its_own_fence`, `test_urls_and_pure_anchors_are_ignored` |
| idem | Archives absentes | D2 | 1.1, 1.2 | `test_a_missing_or_empty_archive_is_refused` |
| idem | Dépôt réel | D1 | 1.3, 1.4 | `check-archived-change-links.py` (code 0) ; `test_the_archives_of_the_repository_hold_no_broken_link` |
| controles-de-fusion › Un lien archivé sans cible n'est toléré que par une liste nominative | Lien toléré | D1, D2 | 1.1, 1.2 | `test_a_tolerated_link_is_accepted_in_its_file_only` |
| idem | Entrée obsolète | D1, D2 | 1.1, 1.2 | `test_an_obsolete_tolerance_is_refused` |
| idem | Entrée sans raison | D1, D2 | 1.1, 1.2 | `test_a_tolerance_without_reason_is_refused` |
| controles-de-fusion › Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java | tous | D3 | 2.1 | commande du scénario : sept lignes avant correction, aucune après |

## Questions ouvertes

Aucune.
