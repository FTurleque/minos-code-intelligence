# Proposal

## Why

Trois constats documentaires Faibles de la vérification du 06/12 (`docs/project/audits/2026-11-15/ETAT-2026-12-06.md`), audit du 15 novembre 2026, sprint 15 :

- **AUD-QUA-18** : l'index des audits dit le sprint 13 « à archiver » et le sprint 14 « spécifié » ; le suivi dit non corrigées trois inexactitudes de `docs/user/java-api.md` qui le sont. Un lecteur referait un travail déjà fait.
- **AUD-QUA-19** : la vue des blocs arc42 cite le pilote PostgreSQL 42.7.14, le POM est en 42.7.15. La dérive revient à chaque montée Dependabot.
- **AUD-QUA-20** : huit liens relatifs des propositions archivées le 2026-12-06 sont cassés, car l'archivage ajoute un niveau de dossier sans recalculer les liens. Aucun gate ne lit les archives.

## What Changes

- L'index des audits et `SUIVI.md` décrivent l'état du 2026-12-12 : sprints 1 à 14 fusionnés et archivés, sprint 15 implémenté et en attente de fusion.
- Les vues arc42 n'écrivent plus la version d'un pilote ou d'une bibliothèque Java ; elles renvoient aux POM.
- Les quinze liens relatifs cassés de `openspec/changes/archive/` mènent à leur cible. Seule la cible du lien change, jamais la prose ni le libellé.
- Un gate nouveau, `scripts/docs/check-archived-change-links.py`, refuse tout lien relatif cassé des changements archivés, donc un archivage qui ne recalcule pas la profondeur.
- La règle de recalcul est écrite là où l'archivage est décrit : `.claude/rules/openspec.md`, `openspec/config.yaml`, guide `docs/developer/openspec-detailed-uml.md`, commande `/minos:audit-archive` et règle de rangement des audits.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : trois exigences ajoutées (liens des changements archivés, tolérance nominative, versions dans les vues arc42).

## Hors périmètre

- Les statuts de l'auditeur dans `findings.json` et `findings.md` : seule sa prochaine vérification les change.
- Les liens des autres relevés figés (`docs/project/history/`, `docs/project/audits/archive/`) et de la documentation courante : non lus par le gate.
- Les ancres (`#section`) : le gate vérifie le fichier, pas le titre.
- Les versions écrites dans des relevés datés (`docs/developer/quality/code-audit-*.md`, audits archivés) : elles datent leur mesure.
- AUD-SEC-19, AUD-TST-17, AUD-DEP-19 et AUD-QUA-21 : trois autres changements du sprint 15.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'index des audits décrit les sprints 13 et 14 comme non archivés | [Existant vérifié] | `docs/project/audits/README.md:9` |
| Le suivi dit non corrigées les trois inexactitudes de `java-api.md` | [Existant vérifié] | `docs/project/audits/2026-11-15/SUIVI.md:337` |
| Elles sont corrigées | [Existant vérifié] | `docs/user/java-api.md:402-407`, `:417`, `:428` ; commit `c1196e4da` |
| La vue des blocs cite quatre autres versions périmées (Jackson, JGit, liaisons SCIP, SDK MCP) | [Existant vérifié] | `docs/architecture/arc42/05-vue-blocs.md:76`, `:84`, `:91`, `:121` ; `pom.xml:52-63` |
| Quinze liens relatifs sur dix-huit sont cassés dans les archives | [Existant vérifié] | mesure au commit `ab708c624`, détaillée dans le design |
| Tous les liens cassés sont corrigés et un gate les tient | [Décision] | propriétaire, 2026-12-12 |
| Les fichiers de la vérification du 06/12 sont versés au dépôt | [Décision] | propriétaire, 2026-12-12 |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ni amendé. Le gate suit GEN-0043 (il ancre sur la structure).
- **Gates à rejouer** : `check-archived-change-links.py` et son auto-test, `check-ci-wiring.py`, `check-single-execution.py`, `check-workflow-pins.py`, `check-audit-remediation-v2.py`, `check-module-boundaries.py` (règle A9), `check-current-docs.py`, `run_gates.py --fast`.
- **Plateformes** : même verdict sous Windows et Linux ; la casse des chemins est comparée à l'identique, même sur un système de fichiers qui l'ignore.
- **Documentation durable et diagrammes** : `docs/developer/quality-gates.md`, `docs/developer/openspec-detailed-uml.md`, vues arc42 4, 5 et 8 ; dossier `controles-de-fusion.md` à l'archivage.

## Questions ouvertes

Aucune.
