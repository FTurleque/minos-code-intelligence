# Design

## Contexte

Motivation : voir `proposal.md`. Changement documentaire et d'outillage, design réduit. La direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `062da0d9` (`origin/main`).

| Fait | Preuve |
|---|---|
| Neuf fichiers de mémoire, dont cinq de type `project` | `.claude/agent-memory/archgate-developer/` |
| Une partie de leurs leçons existe déjà dans un skill (instantané apt, wrappers, verrous du plugin) | `.claude/skills/minos-dependency-update/SKILL.md:14-17` |
| Le suivi dit ouverte la tâche 2.4 d'AUD-SEC-01, alors que le plancher tiré des rapports agrégés est posé | `docs/project/audits/2026-11-15/SUIVI.md:58`, `scripts/quality/check-jacoco.py:232-234` |

## Décisions

**D1 — Garder les leçons, retirer les états.** [Décision, propriétaire, 2026-12-13] Une leçon reste vraie sans numéro de PR ni date. Ce qu'un skill ou une page dit déjà n'est pas recopié. Alternative écartée : autoriser des notes datées, qui se périment dans le contexte de l'agent.

**D2 — Un gate structurel, pas une recherche de phrases.** [Décision, propriétaire, 2026-12-13] Le format de mémoire de l'agent propose les types `project` et `user` : sans contrôle, ils reviendraient. Le gate juge l'en-tête, le nom du fichier et de ses dossiers, l'extension et la concordance avec l'index ; chercher des dates ou des numéros de PR refuserait des leçons légitimes. Un dossier de mémoire absent échoue : le gate ne passe pas à vide.

**D3 — L'index des audits ne porte plus de date d'archivage.** [Décision] L'état recopié dans l'index s'est périmé à deux vérifications de suite (AUD-QUA-18, AUD-QUA-22). Le suivi est le seul endroit qui la donne. Alternative écartée : un gate qui compare la prose à `openspec/changes/archive/`.

## Vérification

`python scripts/quality/check-agent-memory.py`, `python scripts/quality/test_check_agent_memory.py`, `python .claude/scripts/run_gates.py`, `openspec validate --all --strict`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › La mémoire d'agent versionnée ne porte que des leçons durables | Type refusé | D1, D2 | 1.1, 1.2 | `test_a_project_or_user_memory_is_refused`, `test_a_memory_named_after_a_project_is_refused_whatever_its_type` |
| idem | En-tête illisible | D2 | 1.1, 1.2 | `test_a_memory_without_a_readable_header_is_refused` |
| idem | Fichier hors format | D2 | 1.1, 1.2 | `test_a_file_that_is_no_markdown_is_refused`, `test_a_file_outside_of_an_agent_folder_is_refused`, `test_a_folder_named_after_a_project_is_refused` |
| idem | Mémoire du dépôt | D1 | 1.3 | `test_the_repository_is_accepted` |
| garde-fous-d-agent › L'index de la mémoire d'agent correspond à ses fichiers | Fichier hors de l'index | D2 | 1.1, 1.2 | `test_a_memory_absent_from_the_index_is_refused`, `test_a_file_indexed_twice_is_refused` |
| idem | Entrée sans fichier | D2 | 1.1, 1.2 | `test_an_index_entry_without_its_file_is_refused`, `test_a_link_outside_of_an_index_entry_is_refused` |
| idem | Mémoire ou index absent | D2 | 1.1, 1.2 | `test_an_agent_without_index_is_refused`, `test_an_unreadable_index_is_refused_without_a_crash`, `test_a_tree_without_agent_memory_is_refused` |

## Questions ouvertes

Aucune.
