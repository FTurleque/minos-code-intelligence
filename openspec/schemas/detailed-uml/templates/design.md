# Design

<!-- Rédiger en français. Chaque section est remplie avec des faits propres au changement ou
     porte « Non applicable : <raison> » sur une ligne. Profil court (aucun comportement
     exécutable ne change) : seuls Contexte, Décisions, Vérification et Traçabilité sont exigés.
     Les diagrammes de toutes les sections se dessinent dans « Diagrammes » ; y renvoyer.
     Étiquettes : [Exigence] [Existant vérifié] [Décision] [Proposition] [Question].
     Référencer une exigence par « capacité › titre exact ». Ne pas recopier la proposition ni
     les specs : y renvoyer. -->

**Profil :** <!-- complet | court, et le fait qui le justifie -->

## Contexte

<!-- Ce qu'il faut savoir pour comprendre l'approche ; motivation : voir proposal.md (Why).
     Composants et modules touchés, surfaces publiques, plateformes. -->

## État vérifié au HEAD

<!-- [Existant vérifié] avec chemin:ligne relus au HEAD (commit cité), tests existants,
     commandes exécutées et leur résultat. Dire ce qui n'a pas été mesuré. -->

| Fait | Preuve |
|---|---|
| <fait> | `<chemin:ligne>` |

## Écarts

<!-- Divergences entre code, tests, specs, documentation et demande. Ne jamais réécrire une
     exigence pour rendre le code conforme : nommer l'écart et la suite proposée. « Aucun »
     sinon. -->

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|

## Exigences couvertes

<!-- Une ligne par exigence des specs delta : capacité › titre, et section du design qui la
     réalise. -->

## Objectifs et non-objectifs

<!-- Frontières de conception seulement (le périmètre est dans la proposition). -->

## Responsabilités et frontières des composants

<!-- Qui fait quoi ; direction des dépendances domain → engine → runtime/storage → adapters →
     application → surfaces (ADR 0068) ; toute exception expliquée. Vue de composants si
     plusieurs modules changent. -->

## Modèle de domaine et invariants

<!-- Types, relations, cardinalités, invariants vérifiables. classDiagram si la structure ne
     tient pas en trois phrases. -->

## Traitements et interactions

<!-- Déroulé nominal et alternatives d'erreur. sequenceDiagram avec blocs alt pour les refus. -->

## États et transitions

<!-- Cycle de vie d'un objet ou d'un processus : stateDiagram-v2, états terminaux et états
     d'erreur compris. -->

## Contrats d'interface

<!-- Adapter à l'interface réelle : commande CLI (options, codes de sortie, sortie JSON), API
     Java, outil MCP STDIO (lecture seule), protocole du plugin, script, format persisté. Pour
     chaque opération : autorisations, champs requis ou facultatifs (type, contrainte), exemple
     d'entrée et de sortie, erreurs et codes, bornes ou pagination, compatibilité (additive ou
     RUPTURE), idempotence. Référencer le contrat exécutable existant (schéma, golden, test de
     contrat) au lieu de le recopier. -->

## Persistance et intégrité

<!-- Données écrites, format, emplacement, contraintes d'intégrité, version de schéma.
     erDiagram si plusieurs entités liées. -->

## Transactions, concurrence et idempotence

<!-- Verrous, atomicité, reprise après interruption, relance sans effet double. -->

## Sécurité et isolation

<!-- Fail-closed, confinement du code non fiable, secrets, environnement des processus, E/S
     privées, absence de chemin absolu dans les sorties (.claude/rules/securite.md). -->

## Erreurs et reprise

<!-- Erreurs d'usage actionnables, erreurs internes opaques, codes, état laissé après échec. -->

## Observabilité

<!-- Journaux (stderr), diagnostics, métriques ; ce qui permet de constater le comportement. -->

## Performance et mesure

<!-- Objectif chiffré seulement avec une source. Sinon : stratégie de mesure (commande,
     jeu de données, plateforme) et seuil en [Question]. -->

## Compatibilité, migration et retour arrière

<!-- Surfaces versionnées et additives ; migration d'une installation existante ; retour
     arrière et ce qu'il laisse. -->

## Diagrammes

<!-- Profil court : « Non applicable : <raison> », et supprimer tout ce qui suit dans cette section.
     Profil complet : une ligne par vue, dessinée ou « Non applicable : <fait> ». Les vues exigées
     sont fixées par les règles `design` de openspec/config.yaml ; les parties sont celles de sa
     carte. -->

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | | | | |
| Activité ou décision | flowchart (activité) | | | | |
| Domaine | classDiagram (UML) | | | | |
| États | stateDiagram-v2 (UML) | | | | |
| Persistance | erDiagram (entité-relation) | | | | |
| Packages | flowchart (packages) | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | | | | |
| Déploiement | flowchart (déploiement) | | | | |
| Contexte externe | flowchart (contexte) | | | | |

<!-- Une sous-section par vue dessinée. Remplacer le titre par la question traitée, chaque nom
     « Exemple… » par un nom réel, et garder la ligne « Type », le bloc et l'explication (deux à cinq
     lignes) ; ce format est celui des dossiers de capacité, où la vue sera reportée. Supprimer les
     squelettes des vues non applicables. Trait plein : existant ; pointillé : cible. Une quinzaine de
     nœuds au plus, libellés spéciaux entre guillemets. -->

### <Quelles parties le changement touche-t-il, et qui dépend de qui ?>

Type : flowchart (vue de composants, adaptation UML) · Portée : <existant et cible> · Exigences : <capacité › titre>

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    exempleSurface["minos-cli : ExempleCommand"]
  end
  subgraph application["Intelligence de code"]
    exempleService["minos-application : ExempleService"]
    exempleNouveau["minos-application : ExempleNouveau (cible)"]
  end
  subgraph moteur["Persistance et secrets"]
    exemplePort["minos-engine : ExemplePort"]
    exempleAdaptateur["minos-storage : ExempleStore"]
  end
  exempleSurface --> exempleService
  exempleService --> exemplePort
  exempleAdaptateur -->|"implémente"| exemplePort
  exempleService -.->|"cible"| exempleNouveau
```

<!-- explication -->

### <Que se passe-t-il de la commande au résultat, et quand est-ce refusé ?>

Type : sequenceDiagram (UML, séquence) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
sequenceDiagram
  autonumber
  actor U as Exemple utilisateur
  participant S as CLI, API Java ou MCP
  participant A as ExempleService
  participant P as ExemplePort
  U->>S: demande
  S->>A: requête validée
  alt cas nominal
    A->>P: lecture ou publication atomique
    P-->>A: résultat
    A-->>S: résultat et limites déclarées
    S-->>U: sortie et code 0
  else refus fail-closed
    A-->>S: erreur typée
    S-->>U: code et message actionnable, aucun état modifié
  end
```

<!-- explication -->

### <Comment la décision est-elle prise ?>

Type : flowchart (activité, adaptation UML) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
flowchart TD
  debut(["Exemple : entrée"]) --> lisible{"Entrée lisible ?"}
  lisible -->|"non"| refus["Refus et diagnostic"]
  lisible -->|"oui"| conforme{"Règle respectée ?"}
  conforme -->|"non"| refus
  conforme -->|"oui"| accepte["Exemple : traitement"]
  refus --> echec(["Code différent de 0"])
  accepte --> succes(["Code 0"])
```

<!-- explication -->

### <Quels types portent la règle, et avec quels invariants ?>

Type : classDiagram (UML, classes) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
classDiagram
  class ExempleAgregat {
    <<record>>
    +UUID id
    +ExempleStatut statut
  }
  class ExempleStatut {
    <<enumeration>>
    ACTIF
    REFUSE
  }
  class ExemplePort {
    <<interface>>
    +charger(UUID id) ExempleAgregat
  }
  ExempleAgregat --> "1" ExempleStatut
  ExemplePort ..> ExempleAgregat
```

<!-- explication -->

### <Par quels états passe l'objet, échecs compris ?>

Type : stateDiagram-v2 (UML, états) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
stateDiagram-v2
  [*] --> ExempleEnCours
  ExempleEnCours --> ExemplePromu: preuve complète
  ExempleEnCours --> ExempleEchec: provider ou ingestion en échec
  ExempleEchec --> ExempleEnCours: reprise
  ExemplePromu --> [*]
```

<!-- explication -->

### <Quelles données sont écrites, et comment sont-elles liées ?>

Type : erDiagram (entité-relation) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
erDiagram
  EXEMPLE_PROJET ||--o{ EXEMPLE_SNAPSHOT : possede
  EXEMPLE_SNAPSHOT {
    uuid id PK
    uuid projet_id FK
    int version_schema "NOT NULL"
  }
```

<!-- explication -->

### <Quels modules ou packages dépendent l'un de l'autre, et ARCH-0068 le permet-il ?>

Type : flowchart (packages, adaptation UML) · Portée : <existant et cible> · Exigences : <capacité › titre>

```mermaid
flowchart LR
  subgraph moduleA["minos-exemple-a"]
    pkgA["com.minos.exemple.a"]
  end
  subgraph moduleB["minos-exemple-b"]
    pkgB["com.minos.exemple.b"]
    pkgC["com.minos.exemple.b.nouveau (cible)"]
  end
  pkgA --> pkgB
  pkgA -.->|"cible"| pkgC
```

<!-- explication -->

### <Qui peut faire quoi, par quelle surface ?>

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
flowchart LR
  acteur["Exemple : agent IA"]
  subgraph minos["MINOS Code Intelligence"]
    cas1(["Exemple : interroger"])
    cas2(["Exemple : vérifier le snapshot actif"])
  end
  acteur -->|"MCP, lecture seule"| cas1
  cas1 -.->|"include"| cas2
```

<!-- explication -->

### <Où s'exécute chaque processus, et derrière quelle frontière ?>

Type : flowchart (déploiement, adaptation UML) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
flowchart TB
  subgraph poste["Poste Windows ou Linux"]
    exempleJvm["JVM Java 21 : Exemple"]
    exempleHome[("MINOS_HOME : stockage privé")]
    subgraph sandbox["Bac à sable de l'OS"]
      exempleProvider["Exemple : provider"]
    end
  end
  exempleJvm -->|"lit et écrit"| exempleHome
  exempleJvm -->|"lance sous confinement"| exempleProvider
```

<!-- explication -->

### <Quel système externe intervient, par quel protocole et avec quelle borne ?>

Type : flowchart (contexte, adaptation C4) · Portée : <existant | cible> · Exigences : <capacité › titre>

```mermaid
flowchart LR
  minos["MINOS Code Intelligence"]
  exterieur[["Exemple : système externe optionnel"]]
  minos -->|"protocole, délai, borne"| exterieur
```

<!-- explication -->

## Décisions

<!-- Une sous-section par décision : D<n> — titre. Statut ([Décision] ou [Proposition]),
     choix, alternatives écartées et raison, compromis. Décision structurante : ADR à écrire
     ou à amender (numéro), planifié en tâche. -->

## Qualification des capacités

<!-- Chaque capacité nouvelle ou modifiée : qualifiée, partielle ou non supportée, avec la
     preuve ou la limite. Comportement propre à Windows ou à Linux. -->

## Risques et compromis

<!-- [Risque] → atténuation. -->

## Vérification

<!-- Tests (nom de la classe ou du script), gates check-*.py, scopes JaCoCo, commandes
     locales, plateformes ; ce qui ne peut pas être vérifié localement et pourquoi. -->

## Documentation durable à mettre à jour

<!-- Dossier de capacité (docs/architecture/diagrams/capacites/<capacité>.md), pages
     docs/user/ et docs/developer/, vues arc42, ADR, STATUS et ROADMAP. La synchronisation
     des specs ne les met pas à jour. -->

## Traçabilité

<!-- Une ligne par scénario. Colonnes Tâche et Test ou preuve : identifiant réel, ou
     « à écrire » / « manquante » ; jamais une couverture affirmée sans preuve. -->

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|

## Questions ouvertes

<!-- Seulement ce qui peut être tranché plus tard sans changer specs, approche ni tâches.
     Une décision du propriétaire attendue porte une recommandation. « Aucune » sinon. -->
