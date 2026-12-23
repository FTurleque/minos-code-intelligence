## Contexte

Constat AUD-SEC-22 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `67023d002`, base de la branche. Relevé exhaustif de la tâche 1.1 : recherche de
`projectName()`, `displayName()` et `name()` dans `minos-cli` et `minos-application`, puis relecture de chaque écriture
sur la sortie et l'erreur standard. Les lignes sont celles d'avant la correction ; les chemins de commande partent de
`minos-cli/src/main/java/com/minos/cli/`.

| Sortie texte | Emplacement | Dans la proposition |
|---|---|---|
| `doctor`, reprises possibles | `command/DoctorCommand.java:306` (`renderResumableRunsText`) | oui |
| `project list`, deuxième colonne | `command/ProjectCommand.java:180` (`renderProjects`) | non, trouvée |
| `project add`, `project inspect`, `inspect`, ligne `name:` | `command/ProjectCommand.java:195` (`renderProject`) | oui |
| `index-status`, ligne `projectName:` | `command/ProjectCommand.java:218` (`renderIndexStatus`) | oui |
| `index` et `index --dry-run`, ligne `project:` | `command/IndexCommand.java:119` (`renderPlan`) | oui |
| `remote index`, ligne `projectName:` | `command/RemoteIndexCommand.java:125` (`renderIndex`) | oui |
| `semantic status` et `hybrid status`, ligne `projectName:` | `command/RetrievalStatusCommand.java:91` (`render`) | non, trouvée |
| `architecture`, ligne `project:` | `minos-application/src/main/java/com/minos/output/ArchitectureResultRenderer.java:61` | oui |
| `architecture --module`, ligne `module:` du module racine | même fichier, ligne 99 | non, trouvée |
| `architecture --format mermaid`, commentaire et libellé du module racine | même fichier, lignes 163 et 171 | non, trouvée |
| `architecture --format dot`, titre et libellé du module racine | même fichier, lignes 190 et 196 | non, trouvée |
| amorce Docker, `remove-project-mount` | `DockerRuntimeBootstrap.java:143` (`remove`) | non, trouvée |

Le module racine porte le nom du dossier du projet (`ProjectDiscoveryService.moduleName`) : c'est la même valeur.

Vérifiés sans correction :

- Messages d'erreur qui citent un nom de projet (`ProjectResolver`, `SemanticIndexService`, `HybridSearchService`,
  `RuntimeIntelligenceService`) : ils passent par `CliCommandSupport.failureMessage`, qui applique déjà la règle.
- `git-activity`, `import-scip`, `runtime`, `impact`, `find-symbol`, `search-code`, `semantic projection` : leur texte
  n'affiche pas de nom de projet.
- `nexus-export`, `ide` et `migrate-project-mounts` : JSON seulement.

## Décisions

### D1 — Neutraliser à l'affichage

[Proposition] Appeler `DegradedEntry.printable` au point de rendu texte. Refuser le nom à l'inscription laisserait les
projets déjà inscrits sans protection et changerait un contrat d'entrée.

### D2 — Un seul endroit par surface

[Décision] Dans `minos-cli`, six classes passent par `CliCommandSupport.printableProjectName`, qui délègue à
`DegradedEntry.printable`. `ArchitectureResultRenderer`, dans `minos-application`, appelle `DegradedEntry.printable`
directement. Aucune dépendance entre modules n'est ajoutée et la règle n'est pas copiée.

### D3 — Le graphe partagé avec le MCP ne change pas

[Décision] `ArchitectureResultRenderer.renderGraph` sert à la CLI et au serveur MCP, dont le contrat ne change pas. La
CLI appelle une entrée voisine, `renderTerminalGraph`, qui rend le même graphe avec le nom neutralisé. Les rendus
texte `render` et `renderModule` n'ont que la CLI pour appelant : le MCP ne les demande qu'en JSON.

### D4 — Le module racine suit la règle du nom de projet

[Décision] Le module racine porte le nom du projet ; sans cette règle, le nom resterait actif dans les mêmes sorties.
Le nom des autres modules est une autre valeur affichée, hors périmètre.

## Qualification des capacités

Qualifiée pour le nom de projet dans les sorties texte de la CLI ; les autres valeurs affichées ne sont pas couvertes.

## Vérification

`mvnw -pl minos-cli,minos-application -am test`, avec un nom qui contient `\u001b`, `\n` et `\u202e`.

Rouge avant correction : les 15 sorties de `ProjectNameTextOutputTest`, 3 tests de
`ArchitectureResultRendererProjectNameTest`, 1 de `DoctorCommandResumableRunsTest` et 1 de `DockerRuntimeBootstrapTest`
échouaient ; les cas « nom ordinaire » et « JSON » passaient déjà.

Les gates statiques sont joués ici par `python .claude/scripts/run_gates.py --fast`. La suite complète, avec les
auto-tests des gates, est rejouée par le pilote après intégration.

La ligne de `remove-project-mount` est testée sur sa méthode de rendu : au HEAD, la commande ne l'écrit jamais, car
`LocalProjectPathMappings.registeredRoots` refuse une table de montages et `remove` ignore ce refus. Ce défaut est
antérieur et hors périmètre.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le nom d'un projet n'agit pas sur le terminal | Séquence de contrôle dans doctor | D1 | 1.2, 1.3 | `minos-cli/src/test/java/com/minos/cli/command/DoctorCommandResumableRunsTest.java#theNameOfAProjectCannotDriveTheTerminalNorForgeAVerdict` |
| idem | Autres sorties texte | D1 à D4 | 1.1 à 1.3 | `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#aControlSequenceInTheNameIsReplacedInEveryTextOutput`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#theTextReportsNeutraliseTheNameOfTheProjectAndOfItsRootModule`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#aGraphForATerminalNeutralisesTheNameAndTheSharedGraphIsUnchanged`, `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#theNameOfAProjectLeftByARemovedMountCannotDriveTheTerminal` |
| idem | Nom ordinaire et sortie JSON | D1, D3 | 1.2 | `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#anOrdinaryNameIsShownUnchangedInEveryTextOutput`, `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#theJsonOutputKeepsTheOriginalNameEscaped`, `minos-cli/src/test/java/com/minos/cli/command/DoctorCommandResumableRunsTest.java#anOrdinaryNameWithAccentsAndSpacesIsShownUnchanged`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#anOrdinaryNameIsShownUnchanged`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#theJsonReportsKeepTheOriginalNameEscaped`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#aGraphForATerminalIsTheSharedGraphForAnOrdinaryName` |

## Questions ouvertes

Aucune.
