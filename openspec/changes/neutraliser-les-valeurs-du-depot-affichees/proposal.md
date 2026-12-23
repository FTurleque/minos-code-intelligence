## Why

La CLI neutralise le nom d'un projet dans ses sorties texte (**AUD-SEC-22**), mais pas les autres valeurs lues dans un
dépôt analysé : chemin racine, branche et zones Git, noms et chemins de modules, symboles. Sans `--name`, le nom du projet
vient de son dossier : les caractères retirés du nom restent alors dans le chemin affiché à côté.

## What Changes

- Toute valeur lue dans un dépôt ou dans son index est neutralisée dans les sorties texte de la CLI, erreurs comprises :
  un caractère de contrôle, de formatage ou de séparation de ligne devient `_`.
- Une valeur écrite entre guillemets (`find-symbol`, `find-usages`, relations, `search`, `get-source`) garde son contenu :
  ces caractères y sont écrits sous leur forme échappée `\uXXXX`.
- Le nom d'un fichier ou d'un répertoire illisible, cité par un avertissement sur l'erreur standard, suit la même règle.
- Une valeur ordinaire, chemin Windows compris, s'affiche à l'identique et reste copiable.
- JSON, API Java et MCP ne changent pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : quatre exigences ajoutées. L'exigence sur le nom d'un projet reste en vigueur, sans changement.

## Hors périmètre

- Le contrat JSON et son échappement.
- Le refus de ces caractères à l'inscription ou à l'indexation : un registre et un index existants peuvent les contenir.
- Les valeurs de l'hôte ou de l'installation (`MINOS_HOME`, chemins des outils dans `doctor` et `tools`, distribution WSL)
  et l'écho des arguments tapés par l'utilisateur dans une erreur d'usage : elles ne viennent pas du dépôt.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le chemin racine est écrit brut | [Existant vérifié] | `ProjectCommand.renderProjects`, `IndexCommand.renderPlan` |
| Les valeurs entre guillemets n'échappent pas tous ces caractères | [Existant vérifié] | `DeterministicJson.quote` |
| `DegradedEntry.printable` porte déjà la règle | [Existant vérifié] | `minos-domain/src/main/java/com/minos/domain/registry/DegradedEntry.java` |
| Liste complète des sorties | [Existant vérifié] | table du design |

## Impact

- **Modules du reactor** : `minos-application` (rendus partagés), `minos-cli`, `minos-engine` et `minos-runtime-local` (un
  avertissement chacun)
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI texte et erreur standard seulement
- **ADR** : aucun nouveau (ARCH-0016 : formats et codes de sortie inchangés ; ARCH-0068 : aucune dépendance ajoutée)
- **Gates à rejouer** : `check-module-boundaries.py`, `check-comment-language.py`, scopes JaCoCo des modules touchés
- **Plateformes** : Windows et Linux — même règle
- **Documentation durable et diagrammes** : `docs/user/cli.md`, dossier `surfaces-publiques`

## Questions ouvertes

Aucune question bloquante.
