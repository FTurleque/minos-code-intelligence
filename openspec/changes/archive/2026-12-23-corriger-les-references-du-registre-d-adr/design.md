## Contexte

Constat AUD-QUA-29 et AUD-QUA-30 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Fichier | Référence fausse | Référence juste |
|---|---|---|
| `docs/developer/milestone-artifacts.md` | ancre de la garde des numéros de jalon | ancre du titre réel |
| `BE-0031…md`, « Écarts » | `SemanticSearchService.java:20` | ligne de la constante de 8 Mio |
| `ARCH-0082…md`, « Écarts » | `docs/user/docker-runtime.md:400` | section du service `minos-explorer` |
| `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md` | `docs/architecture/adr/archive/0046-…` | `docs/project/history/adr/0046-…` |
| `.claude/agents/minos-architecture-reviewer.md` | ADR 0058, ADR 0018 | ARCH-0068 § 6, ARCH-0016 points 4 à 6 |
| `.claude/rules/java-production.md` | ADR 0058 | ARCH-0068 § 6 |
| `.claude/commands/minos/adr.md` | ARCH-0020 (light) | gabarit `adr-light.md`, sans exemple au registre |

## Décisions

### D1 — Étendre le gate existant

[Proposition] `check-archived-change-links.py` et son auto-test sont déjà exécutés par la CI : les étendre évite un
gate jumeau et une modification du workflow. Périmètre ajouté : `docs/` et `.claude/`, hors historique, audits, worktrees et
fichiers non suivis.

La liste vient de `git ls-files` quand la racine porte un `.git`, sinon de `gate_cli.repository_files`, ce qui garde
l'auto-test sur arbres temporaires. Un `git` en erreur ou une liste vide est un échec. `TOLERATED_LINKS` ne vaut que
pour les archives : un document courant se corrige.

### D2 — Vérifier les ancres comme GitHub les calcule

[Proposition] Minuscules, ponctuation retirée, espaces en tirets, suffixe des doublons. Les ancres sont lues dans les
documents courants ; dans les archives, la règle actuelle ne change pas.

Une ancre pure (`#section`) est contrôlée dans son propre document. Un `id` ou un `name` HTML explicite est une ancre.
Pour une cible hors Markdown (`A.java#L12`), seule l'existence du fichier compte. Le calcul suit la règle de GitHub sans
être comparé à son service.

### D3 — Citer une section plutôt qu'une ligne

[Proposition] Dans ARCH-0082, la preuve vise un document : elle nomme la section, qui ne se décale pas.
[Décision] Propriétaire, 2026-12-23 : la correction de BE-0031 et d'ARCH-0082 part avec la PR du sprint 19.

## Qualification des capacités

Le gate prouve qu'une cible existe, non que son texte dit ce que le lien annonce. Un chemin, un `fichier:ligne` ou un
numéro d'ADR cité sans lien n'est pas lu : les références du tableau autres que l'ancre sont vérifiées par relecture.

## Vérification

- `python scripts/docs/test_check_archived_change_links.py`, puis le gate sur le dépôt.
- `python .claude/scripts/run_gates.py --fast` et `python scripts/docs/check-capability-dossiers.py`. La suite complète
  `run_gates.py`, qui ajoute les auto-tests des gates, dépasse dix minutes : elle se rejoue après intégration du sprint.
- `archgate check --adr GEN-0088 --base <commit>` : les règles de GEN-0088 ne s'exécutent que si un fichier de leur
  périmètre diffère de la base. Sans base antérieure à la dernière modification du registre, le contrôle rend un succès
  sur zéro règle. La base `19798319d~1`, qui précède la correction de BE-0031 et d'ARCH-0082, en exécute neuf.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Les liens et ancres des documents courants mènent à leur cible | Ancre sans titre | D1, D2 | 1.1, 1.2 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_an_anchor_without_heading_is_refused` |
| idem | Document visé absent | D1 | 1.1, 1.2 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_a_moved_document_is_refused` |
| idem | Ancres valides | D2 | 1.1, 1.2 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_valid_anchors_are_accepted` |
| idem | Historique | D1 | 1.1 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_history_audits_and_nested_checkouts_are_not_read` |
| idem | Dépôt réel | D1, D3 | 2.1, 2.2 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_the_archives_of_the_repository_hold_no_broken_link` |

## Questions ouvertes

Aucune.
