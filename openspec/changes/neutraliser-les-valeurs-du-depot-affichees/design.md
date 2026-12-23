## Contexte

Suite d'AUD-SEC-22 (audit `docs/project/audits/2026-11-15/`), dont le change archivé
`neutraliser-le-nom-d-un-projet-affiche` ne couvre que le nom du projet. Modules touchés : `minos-application` (rendus
partagés), `minos-cli`, `minos-engine` et `minos-runtime-local` (un avertissement chacun). Aucune dépendance entre
modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `93c755827`. Méthode : relecture de chaque écriture sur la sortie et l'erreur standard des
classes de `minos-cli/src/main`, des rendus de `minos-application/src/main/java/com/minos/output` et des avertissements
(`LOGGER.log`) des modules appelés, que la configuration par défaut écrit sur l'erreur standard. Les méthodes citées
sont celles de ce commit ; les noms de classes sans module sont dans `minos-cli`.

Sorties à corriger :

| Sortie texte | Emplacement | Valeurs lues dans le dépôt ou son index |
|---|---|---|
| `project list` | `ProjectCommand.renderProjects` | chemin racine |
| `project add`, `project inspect`, `inspect` | `ProjectCommand.renderProject` | chemin racine, snapshot, provider et version |
| `index-status` | `ProjectCommand.renderIndexStatus` | snapshot, provider et version |
| `index`, `index --dry-run` | `IndexCommand.renderPlan`, `renderExecution` | chemin racine, raisons, snapshot |
| `index --scip`, `import-scip` | `IndexCommand.renderImport`, `ImportScipCommand.render` | snapshot, provider et version |
| `remote materialize`, `remote index` | `RemoteIndexCommand.renderMaterialization`, `renderIndex` | dépôt, référence, racines, périmètre de l'artefact |
| `semantic status`, `hybrid status` | `RetrievalStatusCommand.render` | snapshot, provider, modèle |
| `git-activity` | `GitActivityCommand.render` | branche, zones |
| `runtime import`, `sessions`, `report`, `symbol` | `RuntimeCommand` | snapshot, symboles observés, clé du symbole |
| `architecture` | `ArchitectureResultRenderer.render` (`minos-application`) | technologies, limitations |
| `architecture --module` | `ArchitectureResultRenderer.renderModule` | nom et chemin d'un module non racine |
| `architecture --format mermaid` ou `dot` | `ArchitectureResultRenderer.renderGraph` | snapshot, noms et chemins des modules non racine |
| `impact` | `ImpactResultRenderer.render` (`minos-application`) | noms et identifiants des symboles |
| `find-symbol` | `SymbolResultRenderer` (`minos-application`) | valeurs entre guillemets |
| `find-usages`, `find-implementations`, `find-callers`, `find-callees`, `dependencies`, `dependents` | `CodeIntelligenceResultRenderer` (`minos-application`) | valeurs entre guillemets |
| `search`, `get-source` | `CodeSearchRenderer` (`minos-application`) | valeurs entre guillemets, identifiant de relation |
| amorce Docker, `configure-project-paths` | `DockerRuntimeBootstrap.report`, `reportUnreplaced` | racines |
| échecs du lanceur et de l'amorce Docker | `MinosLauncher.failureMessage`, `DockerRuntimeBootstrap.publicMessage`, `failureMessage` | message d'une exception |
| avertissement de découverte | `ProjectIgnorePolicy.reportUnreadable` (`minos-engine`) | chemin relatif d'un fichier illisible |
| avertissement de copie | `ProviderWorkspaceFiles.skipUnreadable` (`minos-runtime-local`) | chemin relatif d'un répertoire illisible |

Vérifiés sans correction :

- Échecs des commandes et diagnostics : `CliCommandSupport.failureMessage` et `publicDiagnostic` appliquent déjà la règle.
- `semantic projection` : chaque valeur passe déjà par `publicDiagnostic`.
- Entrées dégradées de `project list` : construites neutralisées par `DegradedEntry`.
- Nom d'un montage Docker et identifiant de session runtime : refusés en entrée hors d'une liste de caractères sûrs.
- Autres avertissements : identifiants, classes d'exception, comptes, textes fixes ou noms de fichiers gérés par MINOS.
- `doctor`, `tools`, `providers` : hors nom de projet (déjà neutralisé), valeurs de l'hôte, du catalogue ou diagnostics.
- `nexus-export`, `team`, `ide` hors `handshake`, `list-project-mounts`, `migrate-project-mounts` : JSON seulement ;
  `ide handshake` n'écrit que des constantes.
- `explorer serve` : textes fixes, port et adresse locale. `internal wsl-worker` : lu par le processus parent, qui
  masque et neutralise le diagnostic.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le dossier de capacité dit que les autres valeurs ne sont pas couvertes | `surfaces-publiques.md` | ce change | ligne corrigée par la tâche 1.4 |

## Exigences couvertes

- surfaces-publiques › Une valeur lue dans un dépôt n'agit pas sur le terminal : D1, D2, D4
- surfaces-publiques › Une valeur entre guillemets est échappée sans perte dans le texte : D3
- surfaces-publiques › Une erreur du lanceur n'agit pas sur le terminal : D5
- surfaces-publiques › Un avertissement n'agit pas sur le terminal : D6

## Objectifs et non-objectifs

Voir la proposition. Non-objectif de conception : aucun filtre global sur le flux de sortie, qui toucherait aussi le JSON.

## Responsabilités et frontières des composants

`DegradedEntry.printable` (`minos-domain`) reste la seule définition des caractères visés. `TerminalText`
(`minos-application`, package `com.minos.output`) l'applique à un rapport texte ; les rendus partagés et `minos-cli`
l'appellent. Le sens `domain → application → surfaces` est respecté.

## Modèle de domaine et invariants

Non applicable : aucun type du domaine ne change.

## Traitements et interactions

Non applicable : le remplacement est un calcul local, sans interaction.

## États et transitions

Non applicable : aucun état.

## Contrats d'interface

CLI texte seulement. Clés, ordre des lignes, séparateurs et codes de sortie inchangés. JSON, API Java et MCP inchangés :
`ArchitectureResultRenderer.renderGraph`, partagé avec le MCP, garde ses valeurs d'origine.

## Persistance et intégrité

Non applicable : rien n'est écrit sur disque.

## Transactions, concurrence et idempotence

Non applicable : fonctions pures. Appliquer deux fois la règle donne le même texte.

## Sécurité et isolation

Le contenu d'un dépôt n'est pas de confiance. La règle est appliquée au rendu, donc aussi aux projets et index déjà
enregistrés.

## Erreurs et reprise

Le masquage des chemins et des secrets (`PublicErrorMessages.sanitize`) précède toujours la neutralisation.

## Observabilité

Aucun journal ajouté. Deux avertissements existants citent leur chemin neutralisé ; leur nombre et leur borne ne changent
pas.

## Performance et mesure

Non mesurée. Un parcours linéaire de plus par rapport affiché ; `quote` teste chaque caractère pendant son unique parcours.

## Compatibilité, migration et retour arrière

Aucune migration. Une valeur qui contient un caractère de formatage légitime (par exemple un liant invisible dans un nom
de dossier) est affichée avec `_` : son chemin n'est alors plus copiable depuis le texte, et le JSON donne l'original.

## Diagrammes

Non applicable : une fonction appelée par des rendus existants.

## Décisions

### D1 — Neutraliser la ligne entière

[Décision] `TerminalText.lines` neutralise chaque ligne d'un rapport après son assemblage, puis pose les sauts de ligne.
Une ligne ajoutée plus tard à un rapport est couverte sans appel supplémentaire. Écarté : un appel par valeur, à
l'origine des oublis que ce change corrige.

### D2 — Neutraliser les cellules d'une ligne à colonnes

[Décision] `TerminalText.row` neutralise chaque cellule, puis pose les tabulations. Une tabulation dans une valeur ne
peut pas créer de colonne.

### D3 — Échapper les valeurs entre guillemets

[Décision] `TerminalText.quote` demande à `DeterministicJson.quote(String, IntPredicate)` d'écrire aussi `\uXXXX` pour
chaque caractère que la règle remplacerait. `DeterministicJson` reste ainsi le seul point d'échappement, ce que garde
`JsonEscapeGuardTest`. `get-source` sert à lire un fichier : un `_` y changerait le contenu. `quote(String)` garde son
résultat, car JSON et MCP en dépendent.

### D4 — Étendre la règle du graphe du terminal à tous les modules

[Décision] `renderTerminalGraph` neutralise le snapshot, le nom et le chemin de chaque module. Les identifiants de modules sont des
empreintes calculées par MINOS (`ModuleAssignmentRule.moduleId`) : ils restent tels quels.

### D5 — Un seul appel pour toute la CLI

[Décision] `CliCommandSupport.printableProjectName` est retirée : `TerminalText.value` porte la même règle pour toutes
les valeurs, messages d'échec du lanceur et de l'amorce Docker compris.

### D6 — Neutraliser le chemin dans l'avertissement

[Décision] `minos-engine` et `minos-runtime-local` appellent directement `DegradedEntry.printable` : ils ne dépendent pas
de `minos-application`, où vit `TerminalText`. Écarté : un formateur global de journaux, qui changerait tous les messages.

## Qualification des capacités

Qualifiée pour les sorties de la table ci-dessus, sous Windows et Linux. Les valeurs de l'hôte ne sont pas couvertes.

## Risques et compromis

- [Une commande future écrit une valeur sans `TerminalText`] → aucun gate ne le détecte ; les tests couvrent les sorties
  listées, pas celles à venir.
- [Fausse impression sur un chemin neutralisé] → `docs/user/cli.md` indique que le JSON donne la valeur d'origine.

## Vérification

`mvnw -pl minos-cli,minos-application -am test`, `python .claude/scripts/run_gates.py --fast`,
`openspec validate --all --strict`.

Rouge avant correction : 10 cas de `RepositoryValueTextOutputTest` dans `minos-application`, 13 dans `minos-cli`, 1 dans
`PublicCliDiagnosticTest` et 1 dans `DockerRuntimeBootstrapTest`. Les cas « valeur ordinaire » et « JSON » passaient déjà.
Le premier passage a aussi montré que deux valeurs supposées libres (nom de montage, identifiant de session) sont refusées
en entrée : elles sont sorties de la table. Vus rouges ensuite, chacun sur le caractère brut : les cas
Docker et runtime dans leur version corrigée (ancien rendu remis le temps du constat), les deux tests d'avertissement et
les deux cas du graphe avec un snapshot non sûr.

Non vérifié : un terminal réel et l'exécution sous Linux (portée par la CI).

## Documentation durable à mettre à jour

`docs/user/cli.md` (faite) ; ligne du nom de projet dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`
(faite). Lignes des quatre exigences nouvelles dans ce dossier : au commit d'archivage.

## Traçabilité

Classes de test : `A` = `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java`,
`C` = `minos-cli/src/test/java/com/minos/cli/command/RepositoryValueTextOutputTest.java`,
`P` = `minos-cli/src/test/java/com/minos/cli/PublicCliDiagnosticTest.java`,
`K` = `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java`,
`E` = `minos-engine/src/test/java/com/minos/discovery/UnreadableMarkerDiscoveryTest.java`,
`W` = `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWorkspaceFilesUnreadableDirectoryTest.java`.

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Une valeur lue dans un dépôt n'agit pas sur le terminal | Chemin, branche et métadonnées | D1, D2 | 1.2, 1.3 | `C#aControlSequenceInAValueIsReplacedInEveryTextOutput`, `C#theRuntimeReportsNeutraliseTheObservedSymbol`, `A#aControlSequenceInABareValueIsReplaced`, `K#theRootsOfTheMappingCannotDriveTheTerminal` |
| idem | Chemin Windows ordinaire | D1 | 1.2 | `C#anOrdinaryPathIsShownUnchangedInEveryTextOutput`, `A#anOrdinaryValueIsShownUnchanged` |
| idem | Sortie JSON | D1 | 1.2 | `C#theJsonOutputKeepsTheOriginalValueEscaped`, `A#jsonKeepsTheOriginalValue` |
| idem | Graphe partagé avec le MCP | D4 | 1.2, 1.3 | `A#aGraphForATerminalNeutralisesEveryModuleAndTheSharedGraphIsUnchanged`, `A#aGraphForATerminalIsTheSharedGraphForOrdinaryModules` |
| surfaces-publiques › Une valeur entre guillemets est échappée sans perte dans le texte | Symbole, relation et source | D3 | 1.2, 1.3 | `A#aControlSequenceInAQuotedValueIsEscaped` |
| idem | Caractère hors du plan de base | D3 | 1.2, 1.3 | `A#aSupplementaryFormatCharacterIsEscapedAsItsSurrogatePair`, `DeterministicJsonEncodingTest#moreCharactersCanBeEscapedWithoutChangingTheValue` |
| idem | Valeur ordinaire | D3 | 1.2 | `A#anOrdinaryValueIsShownUnchanged` |
| surfaces-publiques › Une erreur du lanceur n'agit pas sur le terminal | Caractère de formatage dans un message d'échec | D5 | 1.2, 1.3 | `P#aFormatCharacterInAFailureIsReplacedByTheLauncherAndTheDockerBootstrap` |
| idem | Message sensible | D5 | 1.2 | `P#launcherAndDockerBootstrapUseTheSharedPublicRedactionPolicy` |
| surfaces-publiques › Un avertissement n'agit pas sur le terminal | Fichier ou répertoire illisible | D6 | 1.5 | `E#aControlCharacterInTheNameOfAnUnreadableFileIsReplacedInTheTrace`, `W#aControlCharacterInTheNameOfASkippedDirectoryIsReplacedInTheTrace` |

## Questions ouvertes

Aucune.
