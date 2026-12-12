# Proposal

## Why

Sprint 13 de l'audit du 15 novembre 2026 (vérification [`ETAT-2026-11-29.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-11-29.md)) :

- AUD-QUA-13 : deux documents courants présentent `ProjectIndexingUseCase.viaWsl`, fabrique que le code ne déclare plus ;
- AUD-QUA-14 : le suivi du sprint 12 ne nomme pas le changement archivé `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres`.

## What Changes

- La page développeur et le dossier de la voie WSL désignent `MinosApplication.projectIndexingViaWsl(distribution)` : texte, vue de composants et séquence.
- Les références `fichier:ligne` du dossier de la voie WSL désignent le code qu'elles décrivent.
- Une exigence interdit qu'un document courant présente une fabrique retirée des cas d'usage.
- `SUIVI.md` nomme le changement omis, dit la portée de son inventaire des exigences `MODIFIED`, et liste les PR #839 à #852 hors constat.
- L'index des audits désigne la vérification du 29/11.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : une exigence ajoutée sur les fabriques retirées dans la documentation courante.

## Hors périmètre

- La table de rupture de `docs/user/java-api.md` et les notes de version, qui nomment les anciennes fabriques à dessein.
- Les ADR, les relevés figés et les audits.
- Les références `fichier:ligne` des autres dossiers de capacité : non contrôlées par ce changement.
- L'état de publication de la version 1.3.0 écrit par `README.md` et `STATUS.md` (design, « Écarts ») : traité par la PR #859, consigné dans la section « Sprint 13 » de `SUIVI.md`.
- AUD-ARC-19 et AUD-SEC-16, chacun dans son changement.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La façade déclare `projectIndexingViaWsl(Optional<String>)` | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/MinosApplication.java:386` |
| Quatre lignes de documentation courante présentent la fabrique retirée | [Existant vérifié] | commande du scénario, au commit `b635b9bd` |
| Un seul changement archivé depuis le 15/11 manque à `SUIVI.md` | [Existant vérifié] | comparaison des dossiers d'`openspec/changes/archive/` au texte du suivi |
| Ce changement a été fusionné par la PR #844 et archivé par la PR #848 | [Existant vérifié] | `gh pr view 844`, `gh pr view 848` |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-current-docs.py`, `product-facts.py --check`, `check-capability-dossiers.py`, `run_gates.py --fast`.
- **Plateformes** : Windows et Linux — documentation seule.
- **Documentation durable et diagrammes** : `docs/developer/java-indexing-via-wsl.md`, dossiers `indexation-java-via-wsl.md` et `frontieres-de-modules.md`, index et suivi des audits.

## Questions ouvertes

Non bloquante : versionner avec ce changement les fichiers du vérificateur présents dans l'arbre de travail et non commités (`ETAT-2026-11-29.md`, `findings.*`, `sprints*`, `README.md` du dossier d'audit). Recommandation : oui, l'index ne peut pas désigner un fichier non suivi.
