# Design

**Profil :** complet, parce que le texte d'aide de la CLI et le gate `scripts/docs/product-facts.py` changent.

## Contexte

Motivation : `proposal.md` (Why). L'aide générale est une constante de `MinosCli` ; `product-facts.py` en tire déjà le
catalogue des commandes. Le changement complète l'aide, puis compare trois pages aux sources déjà lues.

## État vérifié au HEAD

Commit relu : 010973bbd.

| Fait | Preuve |
|---|---|
| L'aide a 36 lignes de commande, sans `mcp` ni `semantic projection` | `minos-cli/src/main/java/com/minos/cli/MinosCli.java:58-114` |
| `mcp`, `explorer` et le worker WSL2 sont routés par le lanceur avant l'ouverture de l'application | `minos-cli/src/main/java/com/minos/cli/MinosLauncher.java:113-130` |
| `statelessHelpCommands()` ne contient ni `mcp` ni `explorer` ; sa Javadoc exclut `mcp` de l'aide | `minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java:204-213` |
| Les noms connus sont énumérés une seconde fois | `MinosCliRunner.java:169-172` |
| Le test de l'aide cherche une sous-chaîne | `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java:108-112` |
| Un test refuse déjà « internal » et « wsl-worker » dans l'aide | `minos-cli/src/test/java/com/minos/cli/WslWorkerLaunchTest.java:32-33` |
| Une ligne du catalogue porte un nom d'un ou deux mots | `scripts/docs/product-facts.py:20` |
| Codes de sortie 0 à 3 | `minos-cli/src/main/java/com/minos/cli/support/CliExitCodes.java:9-20` |
| Aucun golden ne contient l'aide générale | recherche de « Usage: minos <command> » dans `minos-app/src/test/resources` |

Relevé par script sur `docs/user/cli.md`, avec la forme de lecture de D3 : absentes, `semantic status`, `hybrid status`,
`ide handshake` et les huit opérations d'`IdeIntelligenceCommand`. Relevé des nombres d'outils : neuf occurrences, six à 36
et trois fausses. Une dixième suite de caractères, « Five M27 tools » (`docs/user/team-hosted-mode.md:57`), n'est pas un
nombre d'outils : `M27` nomme un jalon.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| 16, 23 et 26 outils | `docs/developer/architecture.md:155`, `semantic-hybrid-intelligence.md:232`, `runtime-dynamic-intelligence.md:65` | catalogue : 36 | retirer le nombre |
| Code 3 absent | `docs/developer/public-surfaces.md:115-121` | `CliExitCodes.PARTIAL_RESULT` | ajouter |
| « Dernière réconciliation : 9 août 2026 » | `docs/developer/quality-gates.md:5` | page modifiée depuis | retirer la ligne |
| Trou déclaré : « que chaque commande acceptée figure dans l'aide n'est pas vérifié » | dossier `controles-de-fusion`, `docs/developer/quality-gates.md` | ce changement le ferme | mettre à jour |

## Exigences couvertes

- `surfaces-publiques` › L'aide générale nomme chaque commande publique acceptée : D1, D2.
- `controles-de-fusion` › Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide : D3.
- `controles-de-fusion` › Un nombre d'outils MCP écrit dans un document courant est celui du catalogue : D4.
- `controles-de-fusion` › Le guide des surfaces donne les codes de sortie de la CLI : D5.

## Objectifs et non-objectifs

Objectif : trois listes publiques comparées à leur source. Non-objectif : juger la prose qui les entoure.

## Responsabilités et frontières des composants

- `minos-cli` possède l'aide, le routage et le test de leur accord : lui seul voit les deux.
- `product-facts.py` compare des documents aux sources ; il ne lit pas le routage Java.
- Aucune dépendance entre modules ne change (ARCH-0068).

## Modèle de domaine et invariants

Invariants : premier mot de chaque ligne d'aide accepté par la CLI ; chaque nom accepté et public a une ligne dont le premier
mot est ce nom ; `semantic projection` a sa propre ligne. Aucun type public nouveau.

## Traitements et interactions

Voir les vues. `MinosCliRunner` gagne une liste nommée des commandes du lanceur (`mcp`, `explorer`), utilisée par
`isKnownCommand` et par le test : une seule énumération au lieu de deux.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

Lignes ajoutées à l'aide, en anglais comme les autres :

- section « Code intelligence » : `semantic projection`, préparer ou lire la projection de l'index sémantique ;
- section « Integration » : `mcp`, démarrer le serveur MCP STDIO en lecture seule.

La sortie reste sur stdout, code 0. Aucun nom, option ni code n'est retiré (ARCH-0016).

Formes lues par `product-facts.py` :

- guide : ligne de bloc de code ou texte entre accents graves qui commence par le nom, `minos ` admis devant, et suivi d'autre
  chose qu'une lettre, un chiffre ou un tiret ;
- opérations `ide` : lignes de la section « Operations: » de l'aide d'`IdeIntelligenceCommand` ;
- nombre d'outils : chiffres non précédés d'une lettre ni d'un chiffre, puis « MCP » ou « read-only » facultatifs, puis
  « tools » ou « outils » ;
- codes : bloc de code qui suit « Codes de sortie stables : », et constantes `public static final int` de `CliExitCodes`.

Erreur : `PRODUCT FACTS ERROR: …`, code 2, comme les autres dérivations du script.

## Persistance et intégrité

Non applicable : seul le catalogue généré est réécrit, sur demande.

## Transactions, concurrence et idempotence

Non applicable : lecture seule avec `--check`.

## Sécurité et isolation

L'aide ne nomme pas la commande interne du worker WSL2. Aucun chemin absolu dans les messages.

## Erreurs et reprise

Une source ou une liste illisible échoue ; elle n'est jamais lue comme « rien à comparer ».

## Observabilité

Les messages nomment la commande, le code ou le fichier et la ligne.

## Performance et mesure

Non applicable : quelques documents lus de plus.

## Compatibilité, migration et retour arrière

Un script qui lirait l'aide ligne à ligne verrait deux lignes de plus. Le plugin IntelliJ n'utilise pas l'aide générale.
Retour arrière : annuler le commit, sans effet sur les données.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | D'où viennent les listes publiques, et qui les compare ? | Surfaces et contrats, qualité et gouvernance, documentation | les quatre exigences | vue existante « Quels fichiers le générateur du catalogue et son auto-test relient-ils ? » du dossier `controles-de-fusion`, complétée |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment l'aide générale est-elle rendue ? | Surfaces et contrats | `surfaces-publiques` › L'aide générale nomme chaque commande publique acceptée | nouvelle vue du dossier `surfaces-publiques` |
| Activité ou décision | flowchart (activité) | Quand la référence publique est-elle refusée ? | Qualité et gouvernance | `controles-de-fusion` › les trois exigences | nouvelle vue du dossier `controles-de-fusion` |
| Domaine | classDiagram (UML) | Non applicable : aucun type public ni port | — | — | — |
| États | stateDiagram-v2 (UML) | Non applicable : aucun statut | — | — | — |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est persisté | — | — | — |
| Packages | flowchart (packages) | Non applicable : aucune dépendance nouvelle | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle ; la vue durable montre déjà `mcp` et `semantic` | — | — | — |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus | — | — | — |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | — | — | — |

### D'où viennent les listes publiques, et qui les compare ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les quatre exigences du
changement

```mermaid
flowchart LR
  subgraph SURF["Surfaces et contrats"]
    USAGE["MinosCli : USAGE"]
    RUN["MinosCliRunner : commandes connues"]
    IDE["IdeIntelligenceCommand : USAGE"]
    CODES["CliExitCodes"]
    TOOLS["MinosMcpTools : TOOL_COUNT"]
  end
  subgraph QG["Qualité et gouvernance"]
    TEST["StableCliHelpTest"]
    PF["product-facts.py"]
    CAT["product-facts.md"]
  end
  subgraph DOC["Documentation"]
    CLI["docs/user/cli.md"]
    PUB["public-surfaces.md"]
    PAGES["documents courants"]
  end
  TEST -.->|"une ligne par commande"| USAGE
  TEST -.-> RUN
  PF -->|"commandes"| USAGE
  PF -->|"outils"| TOOLS
  PF -->|"génère"| CAT
  PF -.->|"opérations"| IDE
  PF -.->|"codes"| CODES
  PF -.->|"commandes et opérations montrées"| CLI
  PF -.->|"codes listés"| PUB
  PF -.->|"nombres d'outils"| PAGES
```

Les traits pointillés sont la cible. Le test Java ferme le maillon que le script ne peut pas lire : du routage vers l'aide.

### Comment l'aide générale est-elle rendue ?

Type : sequenceDiagram (UML, séquence) · Portée : existant, texte d'aide cible · Exigences : `surfaces-publiques` › L'aide
générale nomme chaque commande publique acceptée

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur du terminal
  participant L as MinosLauncher
  participant C as MinosCli
  participant R as MinosCliRunner
  alt minos --help
    U->>L: --help
    L->>C: usage()
    C-->>L: texte, avec mcp et semantic projection
    L-->>U: stdout, code 0
  else minos mcp --help
    U->>L: mcp --help
    L->>R: isStatelessHelpRequest, runStatelessHelp
    R-->>L: usage de mcp
    L-->>U: stdout, code 0
  else commande inconnue
    U->>L: nom inconnu
    L->>R: run
    R->>C: run
    C-->>U: erreur d'usage sur stderr, code 2
  end
```

Aucune des deux aides n'ouvre `MINOS_HOME`. Seul le texte rendu par `usage()` change.

### Quand la référence publique est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › les trois exigences

```mermaid
flowchart TD
  S(["product-facts.py --check"]) --> L{"Aides, codes et catalogue lisibles, documents trouvés ?"}
  L -->|"non"| KO(["Échec : élément nommé, code 2"])
  L -->|"oui"| G{"Chaque commande et opération ide montrée dans cli.md ?"}
  G -->|"non"| KO
  G -->|"oui"| N{"Chaque nombre d'outils égal au catalogue ?"}
  N -->|"non"| KO
  N -->|"oui"| E{"Mêmes codes de sortie des deux côtés ?"}
  E -->|"non"| KO
  E -->|"oui"| C{"Catalogue généré à jour ?"}
  C -->|"non"| KO1(["Échec : régénérer, code 1"])
  C -->|"oui"| OK(["Conforme"])
```

La dernière question est l'existant ; les trois précédentes s'y ajoutent.

## Décisions

### D1 — `mcp` et `semantic projection` entrent dans l'aide

[Proposition], retenue et réversible. L'utilisateur les lance ; les taire n'a pas de raison écrite autre que la Javadoc.
Écarté : déclarer deux exceptions dans le test.

### D2 — L'accord aide et routage se prouve en Java

[Proposition], retenue. Écarté : faire lire le routage Java par `product-facts.py`, fragile à chaque déplacement de code.

### D3 — Une commande est « montrée » dans du code

[Proposition], retenue. Un mot de la prose (« impact », « search ») ne compte pas. Vérifié : cette forme ne signale au HEAD
que les absences réelles.

### D4 — Retirer les nombres faux, contrôler les justes

[Décision] « Document courant » est une liste fermée de racines, écrite dans le script : `README.md`, `docs/user/` sauf les notes
de version numérotées, `docs/developer/` sauf `generated/`, `docs/architecture/` sauf `adr/`, et `docs/project/governance/`.
Tout le reste, plans datés et historique compris, n'est pas lu. Au HEAD, ces racines portent neuf nombres : six à 36 et les
trois périmés que la tâche 3.3 retire.

[Proposition], retenue. Un fait chiffré s'écrit une fois. Limites déclarées : nombre en toutes lettres et sous-ensemble en
lettres non lus ; un sous-ensemble écrit en chiffres serait refusé, il s'écrit donc en lettres ou sans nombre.

### D5 — Comparer des valeurs, pas des libellés

[Proposition], retenue : les libellés français et anglais diffèrent légitimement.

## Qualification des capacités

Aucune capacité nouvelle. `semantic projection` garde ses limites déclarées dans `docs/user/cli.md`.

## Risques et compromis

- Un changement voisin ajoute une commande et le gate rougit → message explicite, et ligne écrite dans la proposition.
- Un profil d'outils MCP réduit (`choisir-les-outils-exposes-par-le-mcp`) écrirait un autre nombre → l'écrire en lettres ou
  renvoyer au catalogue ; ce changement ne préjuge pas de sa forme.

- `annoncer-les-commandes-livrees-depuis-la-derniere-release` exige qu'une entrée ajoutée au catalogue soit nommée dans les
  notes. Or `mcp` existait déjà en 1.3.0 : seule sa ligne d'aide est nouvelle → la note dit « `minos --help` liste désormais
  `minos mcp` et `minos semantic projection` », sans présenter `mcp` comme une commande nouvelle. Ce changement l'écrit dans
  la même PR que l'aide, quel que soit l'ordre de fusion.

## Vérification

`./mvnw -B -ntp -pl minos-cli -am test`, `python scripts/docs/test_product_facts.py -v`,
`python scripts/docs/product-facts.py --check`, `python .claude/scripts/run_gates.py`. Aucun test n'a été exécuté pour cette
spécification.

## Documentation durable à mettre à jour

Pages de la proposition, note de version, dossiers `surfaces-publiques` et `controles-de-fusion`, nombre de diagrammes de
l'index des dossiers.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `surfaces-publiques` › L'aide générale nomme chaque commande publique acceptée | Commandes traitées par le lanceur | D1, séquence | 1.1, 1.2 | `StableCliHelpTest`, à écrire |
| idem | Commande acceptée sans ligne propre | D2 | 1.1 | `StableCliHelpTest`, à écrire |
| idem | Ligne sans commande | D2 | 1.1 | `StableCliHelpTest`, à écrire |
| idem | Commande interne | Sécurité | 1.2 | `WslWorkerLaunchTest`, existant, à rejouer |
| `controles-de-fusion` › Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide | Commande absente | D3, activité | 2.1, 2.2 | à écrire |
| idem | Préfixe d'un autre nom | D3 | 2.1, 2.2 | à écrire |
| idem | Opération ide absente ou illisible | Erreurs et reprise | 2.1, 2.2 | à écrire |
| idem | Guide du dépôt | composants | 2.3 | commande, à exécuter |
| `controles-de-fusion` › Un nombre d'outils MCP écrit dans un document courant est celui du catalogue | Nombre périmé | D4, activité | 3.1, 3.2 | à écrire |
| idem | Numéro collé à une lettre | Contrats d'interface | 3.1, 3.2 | à écrire |
| idem | Document hors du périmètre | D4 | 3.1, 3.2 | à écrire |
| idem | Aucun document lu | Erreurs et reprise | 3.1, 3.2 | à écrire |
| `controles-de-fusion` › Le guide des surfaces donne les codes de sortie de la CLI | Code absent ; Code en trop | D5, activité | 3.1, 3.2 | à écrire |
| idem | Liste ou constantes illisibles | Erreurs et reprise | 3.1, 3.2 | à écrire |

## Questions ouvertes

Aucune.
