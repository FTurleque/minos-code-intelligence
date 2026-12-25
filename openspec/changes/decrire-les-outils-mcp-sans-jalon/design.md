**Profil :** complet — des chaînes rendues par un processus exécutable changent (descriptions de `tools/list`, instructions d'initialisation).

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Surfaces et contrats » (`minos-mcp`). Dépend du changement
`lister-les-projets-par-le-mcp` pour l'outil que les instructions nomment.

## État vérifié au HEAD

[Existant vérifié] au commit `d1eae9cc1` (code identique à `origin/main` `641f638a2` : aucun fichier de `minos-*`, `openspec/specs`, `scripts` ni `.claude` ne diffère). Lecture du code ; aucun test lancé.

| Fait | Preuve |
|---|---|
| `minos_module_context` : « Read the compact M6 architecture context for one module. » | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:131` |
| `minos_architecture` : « … composed M6 architecture intelligence view … » | même fichier, `:134` |
| `minos_program_graph` : « … bounded M19 program graph … » | `:140` |
| `minos_impact_v2` : « Enrich M8 impact … » | `:142` |
| `minos_semantic_index_status` : « Read optional M20 semantic index state … » | `:146` |
| `minos_hybrid_context` : « Build bounded M20 hybrid context … » | `:152` |
| `symbolId` est requis par trois schémas, employés par dix outils | `minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:23-28` (relations, sept outils), `:60-66` (impact, deux outils), `:123-128` (observation d'un symbole) |
| Aucune de ces dix descriptions ne cite `minos_find_symbols` | `MinosMcpTools.java:115-128`, `:138`, `:142`, `:158` |
| Instructions du serveur : une phrase, sans nom d'outil | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java:58` |
| Un test d'intégration initialise déjà une session réelle | `minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java:42` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Des jalons subsistent dans des textes publiés | `.claude/rules/java-production.md:33-34` (ni identifiant ni commentaire) | six descriptions d'outils | Ce changement ; la règle de rédaction n'est pas modifiée |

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

`tools/list` : champ `description` de chaque outil, en anglais, une à deux phrases. Forme retenue (D2) : ce que l'outil
rend, puis sa condition d'emploi. Exemples cibles, à relire par le propriétaire :

| Outil | Description cible |
|---|---|
| `minos_module_context` | Read one module's architecture context: its technologies, dependencies and dependents. |
| `minos_program_graph` | Read the bounded program graph (calls, control flow, data flow) with its capabilities and limitations. |
| `minos_impact_v2` | Extend minos_impact with call and data-flow paths, reported separately. Get symbolId from minos_find_symbols. |
| `minos_find_usages` | Find resolved usages of a symbol. Get symbolId from minos_find_symbols. |

`initialize` : champ `instructions`, texte fixe, sans donnée du poste.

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

`docs/user/mcp.md` (colonne « Usage » du catalogue alignée sur les descriptions), dossier
`docs/architecture/diagrams/capacites/surfaces-publiques.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › La description d'un outil MCP ne cite aucun jalon interne | Catalogue complet | D1, D2 | 1.1, 1.2 | à écrire |
| idem | Jalon réintroduit ; Mot qui n'est pas un jalon | D2 | 1.1 | à écrire |
| surfaces-publiques › Un outil MCP qui exige un identifiant de symbole dit d'où il vient | Outils de relation, d'impact et d'observation ; Outil sans identifiant de symbole | D3 | 1.1, 1.2 | à écrire |
| surfaces-publiques › Les instructions du serveur MCP nomment l'outil d'entrée | Initialisation d'une session ; Outil d'entrée présent au catalogue | D4, séquence | 2.1, 2.2 | à écrire |

## Questions ouvertes

Aucune.
