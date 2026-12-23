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

### D2 — Vérifier les ancres comme GitHub les calcule

[Proposition] Minuscules, ponctuation retirée, espaces en tirets, suffixe des doublons. Les ancres sont lues dans les
documents courants ; dans les archives, la règle actuelle ne change pas.

### D3 — Citer une section plutôt qu'une ligne

[Proposition] Dans ARCH-0082, la preuve vise un document : elle nomme la section, qui ne se décale pas.
[Décision] Propriétaire, 2026-12-23 : la correction de BE-0031 et d'ARCH-0082 part avec la PR du sprint 19.

## Qualification des capacités

Le gate prouve qu'une cible existe, non que son texte dit ce que le lien annonce.

## Vérification

`python scripts/docs/test_check_archived_change_links.py`, le gate sur le dépôt, `archgate check --adr GEN-0088`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Les liens et ancres des documents courants mènent à leur cible | Ancre sans titre | D1, D2 | 1.1, 1.2 | à compléter |
| idem | Document visé absent | D1 | 1.1, 1.2 | à compléter |
| idem | Ancres valides | D2 | 1.1, 1.2 | à compléter |
| idem | Historique | D1 | 1.1 | à compléter |
| idem | Dépôt réel | D1, D3 | 2.1, 2.2 | à compléter |

## Questions ouvertes

Aucune.
