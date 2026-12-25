**Profil :** complet — des chaînes rendues par un processus exécutable changent (descriptions de `tools/list`, instructions d'initialisation).

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Surfaces et contrats » (`minos-mcp`). Dépend du changement
`lister-les-projets-par-le-mcp` pour l'outil que les instructions nomment.

## État vérifié au HEAD

[Existant vérifié] au commit `26840f07f`, avant ce changement : `lister-les-projets-par-le-mcp` y est intégré et le catalogue compte 32 outils (`MinosMcpTools.java:53`).

| Fait | Preuve |
|---|---|
| `minos_module_context` : « Read the compact M6 architecture context for one module. » | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:135` |
| `minos_architecture` : « … composed M6 architecture intelligence view … » | même fichier, `:138` |
| `minos_program_graph` : « … bounded M19 program graph … » | `:144` |
| `minos_impact_v2` : « Enrich M8 impact … » | `:146` |
| `minos_semantic_index_status` : « Read optional M20 semantic index state … » | `:150` |
| `minos_hybrid_context` : « Build bounded M20 hybrid context … » | `:156` |
| `symbolId` est requis par trois schémas, employés par dix outils | `minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:23-28` (relations, sept outils), `:60-66` (impact, deux outils), `:123-128` (observation d'un symbole) |
| Aucune de ces dix descriptions ne cite `minos_find_symbols` | `MinosMcpTools.java:119-131`, `:142`, `:146`, `:162` |
| `minos_architecture_graph` annonce le voisinage d'un module pour les trois formats ; en `json`, il rend le contexte du module, sans arête ni limitation | `MinosMcpTools.java:140` ; `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#architectureGraph` ; `minos-application/src/main/java/com/minos/output/ArchitectureResultRenderer.java#renderModule` |
| `minos_runtime_report` annonce des « coverage ratios » ; la réponse porte un ratio de symboles observés, déclaré non exhaustif, et un nombre de lignes | `MinosMcpTools.java:160` ; `minos-application/src/main/java/com/minos/output/RuntimeIntelligenceRenderer.java#renderReport` |
| Les instructions disent « bounded JSON » ; `minos_architecture_graph` rend aussi du Mermaid et du DOT | `MinosMcpServer.java:58` ; `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#architectureGraph` |
| Instructions du serveur : une phrase, sans nom d'outil | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java:58` |
| Un test d'intégration initialise déjà une session réelle | `minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java:42` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Des jalons subsistent dans des textes publiés | `.claude/rules/java-production.md:33-34` (ni identifiant ni commentaire) | six descriptions d'outils | Ce changement ; la règle de rédaction n'est pas modifiée |
| Trois textes promettent plus que la réponse (graphe d'un module en `json`, « coverage ratios », « bounded JSON ») | descriptions et instructions | code cité ci-dessus | Ce changement : textes corrigés, réponses inchangées |
| `minos_impact_v2` ne rend pas les limitations de l'impact de base, dont `OCCURRENCE_REFERENCES_NOT_PROJECTED` | `docs/user/mcp.md` disait le contraire | `minos-application/src/main/java/com/minos/program/analysis/AdvancedImpactService.java#analyze`, `minos-application/src/main/java/com/minos/output/AdvancedAnalysisResultRenderer.java#renderAdvancedImpact` | Texte et page corrigés ici ; compléter la réponse est un changement à part |
| `minos_module_context` rend des nombres de dépendances sans limitation | `ArchitectureResultRenderer.java#renderModule` | `ArchitectureResultRenderer.java#render` les déclare | Texte corrigé ici ; compléter la réponse est un changement à part |

## Exigences couvertes

- surfaces-publiques › La description d'un outil MCP ne cite aucun jalon interne : D1, D2.
- surfaces-publiques › Un outil MCP qui exige un identifiant de symbole dit d'où il vient : D3.
- surfaces-publiques › Les instructions du serveur MCP nomment l'outil d'entrée : D4.

## Objectifs et non-objectifs

Objectif : qu'un agent choisisse le bon outil sans connaître l'histoire du projet. Non-objectif : changer un schéma.

## Responsabilités et frontières des composants

`MinosMcpTools` porte les descriptions ; `MinosMcpServer` porte les instructions. Aucun autre module ne change.

## Modèle de domaine et invariants

Non applicable : aucune donnée de domaine.

## Traitements et interactions

Voir la vue de séquence : les deux textes sont rendus une fois, à `initialize` et à `tools/list`.

## États et transitions

Non applicable : aucun état.

## Contrats d'interface

`tools/list` : champ `description` de chaque outil, en anglais, une à trois phrases. Forme retenue : ce que l'outil rend,
puis sa condition d'emploi. **S** désigne la phrase commune aux dix outils qui publient `symbolId` :
« The symbolId argument is the id of a symbol returned by minos_find_symbols. » (la réponse de `minos_find_symbols`
nomme ce champ `id`, `minos-application/src/main/java/com/minos/output/SymbolResultRenderer.java`).

Descriptions changées, chacune relue contre le code qui l'exécute :

| Outil | Avant | Après | Preuve |
|---|---|---|---|
| `minos_projects` | … The other tools take a listed identifier or name as their project argument. | … Every tool with a project argument takes a listed identifier, or a listed name when it is unique. | `minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java#resolveByName` (un nom partagé est refusé) ; les cinq outils `minos_team_*` n'ont pas d'argument `project` (`McpToolSchemas.java#teamWorkspaceSchema`) |
| `minos_find_usages` | Find resolved usages of a normalized symbol. | inchangée, plus **S** | `minos-engine/src/main/java/com/minos/store/InMemoryCodeKnowledgeStore.java#findUsages` (occurrences résolues, hors définitions) |
| `minos_find_implementations` | Find implementations of a normalized symbol. | inchangée, plus **S** | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#findRelationships` (`IMPLEMENTS`, entrant) |
| `minos_find_callers`, `minos_find_callees` | Find incoming (outgoing) CALLS relations when the provider exposes them. | inchangées, plus **S** | même membre (`CALLS`) ; `minos-engine/src/main/java/com/minos/query/SnapshotCoverageLimitations.java#relationshipLimitations` |
| `minos_dependencies`, `minos_dependents` | Find outgoing (incoming) derived DEPENDS_ON relations. | inchangées, plus **S** | même membre (`DEPENDS_ON`) |
| `minos_related_tests` | Find tests related to a production symbol with MINOS evidence and confidence. | inchangée, plus **S** | même membre (`RELATED_TEST`, entrant) |
| `minos_module_context` | Read the compact M6 architecture context for one module. | Read the compact architecture context of one module: its identity, languages, build systems and technologies, with counts and ranks of its incoming and outgoing dependencies. The dependency edges are in minos_architecture. | `minos-application/src/main/java/com/minos/output/ArchitectureResultRenderer.java#renderModule` : des nombres et des rangs, aucune liste de dépendances |
| `minos_architecture` | Read the composed M6 architecture intelligence view for a project, including explicit module dependency edges. | Read the composed architecture view of a project: modules, technologies, dependency counts, explicit module dependency edges and limitations. | `minos-application/src/main/java/com/minos/output/ArchitectureResultRenderer.java#render` |
| `minos_architecture_graph` | … as JSON, Mermaid or Graphviz DOT; optionally focus on one module and its direct neighbours. | … as JSON, Mermaid or Graphviz DOT. With a module, Mermaid and DOT keep that module and its direct neighbours, while JSON is the minos_module_context answer, without edges or limitations. | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#architectureGraph` ; `minos-application/src/main/java/com/minos/output/ArchitectureResultRenderer.java#selectGraph` |
| `minos_impact` | Estimate direct and indirect potential impact with deterministic explanatory paths and explicit limitations. | inchangée, plus **S** | `minos-application/src/main/java/com/minos/output/ImpactResultRenderer.java#render` |
| `minos_program_graph` | Read the bounded M19 program graph with explicit capabilities, nature, provenance and limitations. | Read the bounded program graph (call, control-flow and data-flow edges, where a provider supplies them) with explicit capabilities, nature, provenance and limitations. | `minos-domain/src/main/java/com/minos/program/ProgramEdgeKind.java` ; `minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java#withCapabilityLimitations` (une capacité absente est une limitation) |
| `minos_impact_v2` | Enrich M8 impact with bounded call/data-flow paths while reporting baseline and advanced additions separately. | Enrich minos_impact with bounded call/data-flow paths while reporting baseline and advanced additions separately: the baseline as counts, the additions as a list. The baseline items and their limitations are in minos_impact. Plus **S** | `minos-application/src/main/java/com/minos/program/analysis/AdvancedImpactService.java#analyze` ; `minos-application/src/main/java/com/minos/output/AdvancedAnalysisResultRenderer.java#renderAdvancedImpact` |
| `minos_semantic_index_status` | Read optional M20 semantic index state, … | Read optional semantic index state, … (suite inchangée) | `minos-application/src/main/java/com/minos/output/SemanticAnalysisResultRenderer.java#renderIndexStatus` |
| `minos_hybrid_context` | Build bounded M20 hybrid context under explicit document and token budgets. | Build bounded context from the documents ranked by hybrid search, under explicit document and token budgets. | `minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java#build` |
| `minos_runtime_report` | Read observed runtime coverage ratios, hot paths and calls; absence never proves non-execution. | Read the observed symbol ratio, covered line count, hot paths and calls of the imported runtime sessions; absence never proves non-execution. | `minos-application/src/main/java/com/minos/application/dynamic/RuntimeIntelligenceService.java#report` |
| `minos_runtime_symbol` | Read partial runtime observations for one static symbol without claiming exhaustive execution. | inchangée, plus **S** | même classe, `#symbolReport` |

Descriptions relues et gardées mot pour mot :

| Outil | Preuve |
|---|---|
| `minos_project_structure` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#projectStructure` |
| `minos_index_status` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#indexStatus` |
| `minos_search_code` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#searchCode` |
| `minos_find_symbols` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#findSymbols` |
| `minos_symbol_context` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#symbolContext` |
| `minos_security_paths` | `minos-application/src/main/java/com/minos/program/analysis/SecurityAnalysisService.java#analyze` |
| `minos_semantic_search` | `minos-application/src/main/java/com/minos/output/SemanticAnalysisResultRenderer.java#renderSemantic` |
| `minos_hybrid_search` | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java#search` |
| `minos_runtime_sessions` | `minos-application/src/main/java/com/minos/application/dynamic/RuntimeIntelligenceService.java#listSessions` |
| `minos_team_tenant` | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#hostedToken` |
| `minos_team_workspaces` | `minos-application/src/main/java/com/minos/output/HostedControlPlaneRenderer.java#renderWorkspaces` |
| `minos_team_workspace` | `minos-application/src/main/java/com/minos/output/HostedControlPlaneRenderer.java#renderWorkspace` |
| `minos_team_members` | `minos-application/src/main/java/com/minos/output/HostedControlPlaneRenderer.java#renderMembers` |
| `minos_team_audit` | `minos-engine/src/main/java/com/minos/hosted/HostedTenantService.java#audit` |

Les bornes et les valeurs par défaut ne sont pas recopiées dans les descriptions : les bornes sont publiées par les
schémas (`McpToolSchemas`) ; les valeurs par défaut (constantes `DEFAULT_*` de `MinosApplicationMcpBackend`) ne le sont
nulle part dans `tools/list`, et les publier relève des schémas, hors de ce changement.

`initialize` : champ `instructions`, texte fixe, sans donnée du poste :

> MINOS answers questions about locally registered code projects. Start with minos_projects: it lists the identifiers and
> names that a project argument accepts. Every tool is read-only and every result is bounded. An empty list returned with
> limitations is not proof of absence.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable : textes constants.

## Sécurité et isolation

Les textes sont des constantes du code : aucun chemin, aucun nom de projet, aucune valeur lue dans un dépôt. Les
instructions ne promettent rien que le serveur ne tienne (lecture seule : ARCH-0017).

## Erreurs et reprise

Non applicable : aucun chemin d'erreur nouveau.

## Observabilité

Non applicable.

## Performance et mesure

Non applicable : aucune exécution ajoutée. La taille de `tools/list` augmente de quelques centaines d'octets ; non
mesurée.

## Compatibilité, migration et retour arrière

Aucun nom ni schéma ne change. Un client qui compare une description à l'égalité verrait une différence : aucun
client connu ne le fait (les intégrations du setup n'écrivent que la commande de lancement). Retour arrière : rétablir
les chaînes.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelle classe porte quel texte publié ? | Surfaces et contrats | les trois exigences | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Quand un client lit-il ces textes, et que fait-il ensuite ? | Surfaces et contrats | surfaces-publiques › Les instructions du serveur MCP nomment l'outil d'entrée | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : aucune décision à l'exécution ; le contrôle est un test | | | |
| Domaine | classDiagram (UML) | Non applicable : aucun type | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance modifiée | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil ni acteur nouveau | | | |
| Déploiement | flowchart (déploiement) | Non applicable : même processus | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Quelle classe porte quel texte publié ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant · Exigences : surfaces-publiques › La description d'un outil MCP ne cite aucun jalon interne ; › Les instructions du serveur MCP nomment l'outil d'entrée

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    server["MinosMcpServer : instructions"]
    tools["MinosMcpTools : descriptions"]
    schemas["McpToolSchemas : schémas, dont symbolId requis"]
  end
  client["Client MCP"]
  client -->|"initialize"| server
  client -->|"tools/list"| tools
  tools --> schemas
```

Les deux textes vivent dans deux classes du même module ; le test de la deuxième exigence lit le schéma pour savoir
quels outils exigent `symbolId`, sans liste tenue à la main.

### Quand un client lit-il ces textes, et que fait-il ensuite ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › Les instructions du serveur MCP nomment l'outil d'entrée ; › Un outil MCP qui exige un identifiant de symbole dit d'où il vient

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant S as MinosMcpServer
  participant T as MinosMcpTools
  A->>S: initialize
  S-->>A: instructions (premier appel minos_projects, lecture seule)
  A->>T: tools/list
  T-->>A: descriptions sans jalon
  A->>T: minos_projects
  T-->>A: noms et identifiants
  A->>T: minos_find_symbols
  T-->>A: symbolId
  A->>T: minos_find_usages (symbolId)
  T-->>A: usages
```

La séquence est celle que les textes rendent lisible ; elle ne crée aucun enchaînement imposé par le serveur.

## Décisions

### D1 — Le contrôle est un test, pas un gate Python

[Proposition] Un test de `minos-mcp` lit le catalogue construit et applique le motif. Un gate littéral relirait le
source et manquerait une description assemblée par concaténation.

### D2 — Motif de jalon limité à `M` ou `S` suivi de chiffres

[Proposition] Formes couvertes : `M6`, `M19`, `S5`, délimitées comme des mots. Formes déclarées non lues : `m24` en
minuscules (absent des descriptions au HEAD), les noms de classes et les identifiants d'audit. `MCP` et `SHA-256` ne
correspondent pas.

### D3 — La provenance de `symbolId` se lit dans le schéma

[Proposition] Le test dérive la liste des outils des propriétés de leur schéma, pas de `required` : un outil ajouté
plus tard avec `symbolId` est couvert sans toucher au test, et le changement
`designer-un-symbole-par-son-nom-qualifie`, qui retire `symbolId` de `required`, ne le vide pas.

### D4 — Instructions courtes et fixes

[Proposition] Trois faits : commencer par `minos_projects`, lecture seule, sens d'une liste vide avec limitation. Écarté :
y énumérer les outils, que `tools/list` rend déjà.

## Qualification des capacités

Qualifiée sur les deux systèmes : textes constants.

## Risques et compromis

- [Risque] Une description reformulée perd une mise en garde (« never claims exhaustive… ») → la tâche 1.2 garde mot
  pour mot les mises en garde existantes des outils d'impact, de sécurité, sémantiques et d'observation.

## Vérification

`./mvnw -B -ntp -pl minos-mcp,minos-app -am test` (`MinosMcpToolsTest`, `MinosMcpServerIntegrationTest`), puis
`python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (colonne « Usage » du catalogue alignée sur les descriptions, tableau d'un seul tenant),
`docs/user/release-notes/unreleased.md`, `docs/developer/public-surfaces.md`, dossier
`docs/architecture/diagrams/capacites/surfaces-publiques.md` (V14 et V15) et son index
`docs/architecture/diagrams/capacites/README.md`. Reste à l'archivage : la ligne de traçabilité de chaque exigence.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › La description d'un outil MCP ne cite aucun jalon interne | Catalogue complet | D1, D2, composants | 1.1, 1.2 | `MinosMcpToolsTest#noToolDescriptionIsBlankOrCitesAnInternalMilestone` (rouge : six outils) |
| idem | Jalon réintroduit | D2 | 1.1 | `MinosMcpToolsTest#theMilestoneCheckNamesTheToolThatCitesOne` |
| idem | Mot qui n'est pas un jalon | D2 | 1.1 | `MinosMcpToolsTest#theMilestoneCheckAcceptsWordsThatAreNotMilestones` |
| surfaces-publiques › Un outil MCP qui exige un identifiant de symbole dit d'où il vient | Outils de relation, d'impact et d'observation ; Outil sans identifiant de symbole | D3 | 1.1, 1.2 | `MinosMcpToolsTest#everyToolThatPublishesASymbolIdNamesTheToolThatProvidesIt` (rouge : dix outils) |
| surfaces-publiques › Les instructions du serveur MCP nomment l'outil d'entrée | Initialisation d'une session ; Outil d'entrée présent au catalogue | D4, séquence | 2.1, 2.2 | `MinosMcpServerIntegrationTest#theServerInstructionsNameAListedEntryToolTheReadOnlyRuleAndTheLimitations` (rouge : `minos_projects` absent) |

## Questions ouvertes

Aucune.
