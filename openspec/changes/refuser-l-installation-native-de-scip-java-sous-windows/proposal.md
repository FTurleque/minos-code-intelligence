## Why

Sous Windows natif, `minos tools install scip-java` acquiert et pose tous les outils, puis échoue toujours avec
« scip-java installation is incomplete », alors que les fichiers sont complets. L'ADR SEC-0074 (décision 1) impose ce
refus, mais avant tout travail et avec un message exact.

## What Changes

- Sous Windows natif, l'installation de scip-java est refusée avant tout téléchargement, et sans
  rien poser ni lancer elle-même.
- Le refus dit que l'exécution sous le bac à sable n'est pas qualifiée et nomme `minos index <project> --via-wsl`.
- La documentation et le script du corpus de scalabilité ne proposent plus la commande native.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `installation-des-providers` : nouvelle exigence, l'installation native de scip-java sous Windows est refusée avant tout travail.

## Hors périmètre

- L'exigence « scip-java sous Windows n'est pas déclaré prêt sans exécution qualifiée sous le bac à sable », inchangée.
- L'amorçage sans réseau des outils embarqués, qui a lieu dès que la CLI compose les providers, `tools install` comprise.
- Linux, et l'installation de scip-java dans la distribution WSL.
- La qualification de scip-java sous AppContainer (SEC-0074, décision 2).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'installation pose 76 fichiers scip-java (90 Mo) puis sort en code 1 | [Existant vérifié] | MINOS 1.3.0, `MINOS_HOME` jetable, `MINOS_TOOLS_OFFLINE=1`, 2026-12-23 |
| Le diagnostic non qualifié est toujours ajouté et l'installation exige `READY` | [Existant vérifié] | `ManagedScipProviderRuntimeManager.java`, `addJavaWindowsPrerequisiteDiagnostics` et `installJava`, commit `1b44da718` |
| Le refus est décidé | [Existant vérifié] | ADR SEC-0074, décision 1 et premier « Do » |

## Impact

- **Modules du reactor** : `minos-provider-scip`
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, texte de l'erreur de `tools install scip-java` sous Windows ; code de sortie 1 inchangé
- **ADR** : aucun nouveau ; SEC-0074 appliqué sans modification
- **Gates à rejouer** : `python .claude/scripts/run_gates.py`
- **Plateformes** : comportement modifié sous Windows seulement
- **Documentation durable et diagrammes** : pages utilisateur, vue d'exécution arc42, dossier `installation-des-providers` (à l'archivage)

## Questions ouvertes

Aucune question bloquante.
