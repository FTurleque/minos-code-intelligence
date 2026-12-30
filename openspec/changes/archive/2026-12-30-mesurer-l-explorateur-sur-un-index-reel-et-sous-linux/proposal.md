# Proposal

## Why

L'étape 8 de la feuille de route attend des mesures de l'explorateur sous Linux et sur un index réel. L'outil ne sait pas les produire : le lanceur du banc sémantique n'emploie que des commandes de Windows, et le harnais ne mesure que des jeux synthétiques qu'il écrit lui-même. Les parcours dans un navigateur ne sont, eux, faits qu'en partie, et seulement sous Windows.

## What Changes

Type : outillage, avec des relevés manuels. Partie touchée : « Sémantique et explorateur » (tests et banc, aucun code de production).

- Le lanceur `run-semantic-benchmark.ps1` fonctionne aussi sous Linux avec PowerShell 7, sans perdre Windows PowerShell 5.1.
- Le harnais mesure les routes de l'explorateur sur un index existant, sans y écrire, ce qui est prouvé en stockage local et dit « non éprouvé » pour PostgreSQL ; préparer une projection dans ce répertoire demande une option explicite.
- Les résultats d'un index existant ne nomment ni projet, ni chemin, ni contenu.
- Un relevé réduit est fait sous Windows ; les relevés complets et les parcours restent au propriétaire, après la fusion, et sont nommés comme écarts.
- Le plan `docs/project/roadmap/explorateur-vectoriel-2026-11/README.md`, périmé, est corrigé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `exploration-semantique` : l'exigence sur la référence du banc couvre les deux systèmes ; deux exigences ajoutées sur l'index existant.

## Hors périmètre

- Automatiser un vrai navigateur : une dépendance de plus à maintenir pour des parcours ponctuels.
- Toute correction de performance, tout seuil nouveau.
- Le banc de l'impact et de la mémoire (`run-scalability-benchmark.ps1`), qui reste propre à Windows.
- La qualification du service Docker, dans `qualifier-le-service-docker-de-l-explorateur`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le lanceur appelle `mvnw.cmd`, `bin\java.exe` et `Get-CimInstance` | [Existant vérifié] | `benchmarks/scalability/run-semantic-benchmark.ps1:69`, `:118`, `:125-127` |
| Le harnais ne connaît que des jeux `storage:documents` qu'il écrit | [Existant vérifié] | `SemanticExplorerBenchmark.java:168-206`, `:624-648` |
| Six états sur 24 restent à parcourir dans un navigateur, et aucun sous Linux | [Existant vérifié] | `docs/project/governance/STATUS.md:222` |
| Les mesures complètes de référence n'ont pas été faites | [Existant vérifié] | tâches 2.3, 3.1 et 3.2 non cochées de `openspec/changes/archive/2026-11-15-mesurer-la-projection-et-l-explorateur-au-banc/tasks.md` |
| Le plan de novembre dit qu'aucun lot n'est implémenté | [Existant vérifié] | `docs/project/roadmap/explorateur-vectoriel-2026-11/README.md:3` |
| Une distribution Linux avec un navigateur est disponible chez le propriétaire | [Question] | à constater au moment de la tâche ; sinon l'écart reste écrit |

## Impact

- **Modules du reactor** : `minos-explorer`, sources de test seulement.
- **Surfaces publiques** : aucune.
- **ADR** : aucun. ARCH-0082 (surface en lecture seule) est respecté.
- **Gates à rejouer** : `scripts/quality/check-ci-wiring.py` (test du lanceur ajouté au job des invariants), `scripts/docs/check-capability-dossiers.py`, `scripts/quality/check-jacoco.py` (zone `explorer-surface`).
- **Plateformes** : c'est l'objet du changement ; Windows PowerShell 5.1, PowerShell 7 sous Windows et sous Linux.
- **Documentation durable et diagrammes** : `benchmarks/scalability/README.md`, dossier `exploration-semantique.md`, `STATUS.md`, `ROADMAP.md`, plan de novembre.
- **Autres changements** : indépendant. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` écrit aussi dans `STATUS.md` et `ROADMAP.md` ; le second intégré reprend le texte du premier.

## Questions ouvertes

Aucune qui bloque : les relevés impossibles à faire restent des écarts nommés.
