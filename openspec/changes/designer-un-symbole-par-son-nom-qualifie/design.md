**Profil :** complet — le schéma publié de dix outils MCP change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Surfaces et contrats » (`minos-mcp`) et la résolution de symbole de
`minos-application`. S'applique après `decrire-les-outils-mcp-sans-jalon`, dont les descriptions citent
`minos_find_symbols` comme source de `symbolId` : elles y ajoutent alors « ou `qualifiedName` ».

## État vérifié au HEAD

[Existant vérifié] au commit `561319bb9`, avant ce changement. Lecture du code.

| Fait | Preuve |
|---|---|
| Trois schémas exigent `symbolId` | `minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:23-28`, `:60-66`, `:123-128` |
| Le MCP lit `symbolId` par `requiredSymbolId` | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:429-431` |
| `RelationRequest` et `ImpactRequest` portent un `symbolId` | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:44`, `:64` |
| Le filtre de recherche compare le nom qualifié à l'égalité | `minos-engine/src/main/java/com/minos/store/InMemoryCodeKnowledgeStore.java:205-206` |
| `Symbol` porte `qualifiedName` et `external` | `minos-domain/src/main/java/com/minos/domain/Symbol.java:21`, `:27` |
| Le MCP classe en erreur d'argument la seule `UsageException` | `MinosMcpTools.java:217-220` |
| Un message d'erreur de l'application est commun à la CLI, à l'API et au MCP ; le MCP y remplace la commande de la CLI par le nom de son outil | `MinosMcpTools.java:262-268` |

## Écarts

Aucun écart constaté entre code, spec, ADR et documentation sur ce périmètre.

## Exigences couvertes

- surfaces-publiques › Un outil MCP qui désigne un symbole accepte son nom qualifié : D1, D2.
- surfaces-publiques › Un nom qualifié absent ou ambigu est refusé sans exécuter l'outil : D3, D4.

## Objectifs et non-objectifs

Objectif : un appel au lieu de deux quand le nom est connu et sans ambiguïté. Non-objectif : deviner.

## Responsabilités et frontières des composants

- `minos-mcp` : une seule fonction lit « exactement un de `symbolId`, `qualifiedName` » pour les dix outils et rend un
  identifiant ; les requêtes du backend (`RelationRequest`, `ImpactRequest`, `RuntimeSymbolRequest`) ne changent pas.
  `MinosMcpBackend` gagne `symbolIdOf`, qui exige un candidat unique et lève `UsageException` sinon.
- `minos-application` : `ProjectQueryService.localSymbolIds` rend les identifiants des symboles non externes qui portent
  exactement le nom. Aucune lecture n'est ajoutée au port `CodeKnowledgeReader` (ARCH-0056).

## Modèle de domaine et invariants

Non applicable.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Schéma des dix outils : `symbolId` et `qualifiedName` sont deux propriétés facultatives ; `required` ne garde que
`project`. La contrainte « exactement un » est écrite dans la description de chaque propriété et vérifiée par le
serveur (JSON Schema `oneOf` écarté : mal rendu par plusieurs clients). Erreurs d'argument, textes fixes :
`error: pass exactly one of symbolId and qualifiedName`,
`error: no symbol has this qualified name; use minos_find_symbols`,
`error: <n> symbols have this qualified name; use minos_find_symbols and pass a symbolId`.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

La résolution et l'opération lisent le snapshot actif chacune de leur côté ; si une indexation s'intercale, l'identifiant résolu peut ne plus exister et l'outil rend sa réponse habituelle pour un identifiant inconnu.

## Sécurité et isolation

La valeur reçue n'est jamais recopiée dans une erreur, comme pour tout argument MCP. Aucune donnée nouvelle n'est rendue.

## Erreurs et reprise

Voir « Contrats d'interface ».

## Observabilité

Non applicable.

## Performance et mesure

Une recherche par clé de nom qualifié en plus par appel ; non mesurée.

## Compatibilité, migration et retour arrière

Les appels existants sont inchangés. Le schéma publié change : un client qui génère des appels à partir de `required` ne fournira plus `symbolId` d'office, d'où la description explicite. Retour arrière : rétablir `required`.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui résout le nom, et que reçoit le backend ? | Surfaces et contrats | les deux exigences | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un seul appel interne ; la vue d'activité montre tous les refus |  |  |  |
| Activité ou décision | flowchart (activité) | Comment les deux arguments deviennent-ils un identifiant ou un refus ? | Surfaces et contrats | les deux exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil nouveau |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Qui résout le nom, et que reçoit le backend ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les deux exigences du delta

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    tools["MinosMcpTools : dix outils"]
    resolve["exactement un de symbolId, qualifiedName (cible)"]
    backend["MinosApplicationMcpBackend"]
  end
  subgraph application["minos-application"]
    query["ProjectQueryService"]
    unique["nom qualifié vers symbole unique (cible)"]
  end
  tools -.->|"cible"| resolve
  resolve -.-> unique
  resolve --> backend
  backend --> query
```

Le backend continue de recevoir un identifiant : rien ne change en aval de la résolution.

### Comment les deux arguments deviennent-ils un identifiant ou un refus ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux exigences du delta

```mermaid
flowchart TD
  debut(["Appel d'un des dix outils"]) --> combien{"symbolId et qualifiedName : combien sont présents ?"}
  combien -->|"zéro ou deux"| e1["Erreur : exactement un des deux"]
  combien -->|"symbolId seul"| run(["Exécuter avec cet identifiant"])
  combien -->|"qualifiedName seul"| cherche["Chercher les symboles non externes de ce nom"]
  cherche --> n{"Combien ?"}
  n -->|"0"| e2["Erreur : aucun symbole, voir minos_find_symbols"]
  n -->|"1"| run
  n -->|"2 ou plus"| e3["Erreur : n symboles, voir minos_find_symbols"]
```

Aucune branche d'erreur n'exécute l'opération. Les autres arguments sont validés avant la recherche du nom.

## Décisions

### D1 — La résolution vit avant le port

[Décision] Les records du backend MCP gardent un `symbolId` : les dix opérations et leurs tests ne changent pas. Le refus
de zéro ou plusieurs candidats vit dans `minos-mcp`, parce que son texte nomme un outil MCP ; écarté : le lever dans
`minos-application`, dont les messages sont communs aux trois surfaces.

### D2 — « Exactement un », vérifié par le serveur

[Décision] Écarté : `oneOf` dans le schéma, que tous les clients ne rendent pas ; écarté : donner la priorité à l'un
des deux, qui masquerait une erreur de l'appelant. Une valeur JSON `null` vaut absence.

### D3 — Les symboles externes ne comptent pas

[Décision] Un nom de dépendance n'est pas une cible d'analyse du projet ; le scénario « Symbole local et symbole
externe » prouve que le filtre garde le symbole local.

### D4 — L'erreur donne un nombre, pas une liste

[Décision] Lister des candidats dans un message d'erreur en ferait un second outil de recherche.

## Qualification des capacités

Qualifiée pour les langages dont le provider produit un nom qualifié. Partielle : un symbole sans nom qualifié ne peut être désigné que par son identifiant.

## Risques et compromis

- [Risque] Un client construit ses appels depuis `required` → descriptions explicites et note de version.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-mcp,minos-app -am test` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (arguments des outils de relation), dossier `surfaces-publiques.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Un outil MCP qui désigne un symbole accepte son nom qualifié | Nom qualifié unique ; Appel par identifiant inchangé | D1, composants | 1.1, 1.2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#aUniqueQualifiedNameGivesTheAnswerOfTheIdentifier`, `#everyToolThatPublishesASymbolIdAnswersTheSameByQualifiedName` ; STDIO réel : `minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java#standardStdioClientDiscoversAndCallsRealMinosTools` ; `mcp.golden` et `mcp-all-tools.golden` inchangés |
| idem | Les dix outils ; Les deux arguments ; Aucun des deux | D2, activité | 1.1, 1.2, 1.3 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#everyToolThatPublishesASymbolIdPublishesTheQualifiedNameAndRequiresNeither`, `#bothArgumentsAreRefusedWithoutRunningTheTool`, `#noneOfTheTwoArgumentsIsRefusedWithoutRunningTheTool` |
| surfaces-publiques › Un nom qualifié absent ou ambigu est refusé sans exécuter l'outil | Nom absent ; Surcharges | D4, activité | 1.1, 1.2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#anUnknownNameIsRefusedWithoutItsValue`, `#anOverloadedNameIsRefusedWithTheNumberOfSymbols` |
| idem | Symbole externe seul ; Symbole local et symbole externe | D3 | 1.1, 1.2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#aNameCarriedByAnExternalSymbolOnlyIsRefusedAsUnknown`, `#aNameSharedWithAnExternalSymbolDesignatesTheLocalOne` ; `minos-application/src/test/java/com/minos/application/ProjectQueryServiceQualifiedNameTest.java#onlyTheSymbolsOfTheProjectThatCarryTheExactNameAreReturned` |

## Questions ouvertes

Aucune question bloquante.
