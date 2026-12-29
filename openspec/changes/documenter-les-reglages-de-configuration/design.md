# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DOC-13 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Ordre : propriété JVM, variable, fichier ; une valeur vide passe à la source suivante | `MinosRuntimeSettings.java:94-99` |
| Réglages lus par cet ordre : stockage et PostgreSQL | `minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java:26-39` |
| Idem : sémantique et mode équipe | `minos-application/src/main/java/com/minos/application/MinosApplication.java:75-86` |
| Idem : dépôt Maven et JDK de scip-java | `ScipJavaMavenOffline.java:40-42`, `ScipJavaProjectJdk.java:21-23` |
| Propriété ou variable, jamais le fichier | `MinosHome.java:11-12`, `QueryViewMemoryBudget.java:44-46`, `InternalFailureJournal.java:33-34`, `ToolsNetworkPolicy.java:15-16`, `EmbeddedToolsPayload.java:29-30` |
| Jetons propres à un hôte Git, déclarés dans un `Set.of` | `RemoteRepositoryRequest.java:189-190` |
| Variable seule | `LinuxCgroupJob.java:38`, `ListeningPolicy.java:24`, jetons et clés du mode équipe et des dépôts distants |
| Absents de `docs/user/` : 13 noms, dont `MINOS_STORAGE_BACKEND`, cinq `MINOS_POSTGRES_*`, `minos.semantic.model` | recherche littérale, hors notes de version |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Réglages sans documentation | code ci-dessus | `docs/user/` | groupes 1 et 2 |
| Documentation dispersée des autres réglages | `cli.md`, `troubleshooting.md`, `production-installation.md`, `team-hosted-mode.md` | aucune page de référence | D1 : la page référence, les autres gardent leur mode d'emploi |

## Exigences couvertes

- `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté : D2, D3
- `surfaces-publiques` › La documentation dit d'où chaque réglage est lu : D1, D4

## Objectifs et non-objectifs

Objectif : un nouveau réglage rougit la CI tant qu'il n'est ni documenté ni déclaré interne. Non-objectif : prouver par script le défaut ou la plage d'un réglage.

## Responsabilités et frontières des composants

`product-facts.py` gagne une fonction de relevé et une fonction de comparaison, appelée par `render`, donc par le mode `--check` déjà câblé dans la CI. Le relevé lit `*/src/main/java` des modules Maven, plugin IntelliJ exclu.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, migration, performance : non applicables, aucun comportement de MINOS ne change.

## Contrats d'interface

Le relevé lit trois formes :

- une constante `static final String` dont toute la valeur est un nom `minos.…` ou `MINOS_…` ;
- un nom littéral passé à `getenv` ou `getProperty` ;
- un littéral entier `"MINOS_…_TOKEN"`, où qu'il soit : `MINOS_GITHUB_TOKEN` et `MINOS_GITLAB_TOKEN` ne sont déclarés que dans un `Set.of`.

Les autres littéraux `MINOS_…` ne sont pas lus : ce sont surtout des codes de diagnostic. `minos.properties` est ignoré dans le code et dans la page. Limite déclarée : un nom construit par morceaux n'est pas vu, son préfixe l'est.

Dans la page, une famille s'écrit `MINOS_TEAM_KEY_<…>` ou `MINOS_REMOTE_TOKEN_<…>`. Un nom suivi de `<` est comparé à la déclaration avec, puis sans son `_` final. `MINOS_REMOTE_TOKEN` seul est aussi documenté.

## Sécurité, secrets et confidentialité

La page ne montre aucun secret réel, recommande le fichier de secret plutôt que la variable, et dit qu'une variable d'environnement n'est pas transmise aux providers. Elle ne décrit aucune faille.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui compare les réglages du code à leur documentation ? | Noyau, qualité et gouvernance | `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté | dossier `surfaces-publiques` |
| Activité ou décision | flowchart (activité) | Quand un nom de réglage est-il refusé ? | Qualité et gouvernance | la même | dossier `surfaces-publiques` |
| Activité (existant) | flowchart (activité) | Dans quelle source MINOS lit-il un réglage ? | Noyau | `surfaces-publiques` › La documentation dit d'où chaque réglage est lu | page `docs/user/configuration.md` |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Qui compare les réglages du code à leur documentation ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté

```mermaid
flowchart LR
  subgraph code["Code principal du reactor"]
    SBC["StorageBackendConfiguration"]
    APP["MinosApplication"]
    AUTRES["autres classes qui déclarent un nom"]
  end
  subgraph gate["product-facts.py --check"]
    REL["relevé des noms"]
    EXC["liste fermée des noms internes"]
    CMP["comparaison"]
  end
  PAGE["docs/user/configuration.md"]
  SBC --> REL
  APP --> REL
  AUTRES --> REL
  REL --> CMP
  EXC --> CMP
  PAGE --> CMP
```

### Quand un nom de réglage est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : la même

```mermaid
flowchart TD
  S(["Relevé et page"]) --> V{"Page présente et relevé non vide ?"}
  V -->|"non"| KO(["Refus nommé"])
  V -->|"oui"| N["Pour chaque nom du relevé, de la page ou de la liste fermée"]
  N --> C{"Déclaré dans le code ?"}
  C -->|"non"| KO
  C -->|"oui"| I{"Documenté, interne, ou les deux ?"}
  I -->|"aucun des deux"| KO
  I -->|"les deux"| KO
  I -->|"un seul"| OK(["Accepté"])
```

### Dans quelle source MINOS lit-il un réglage ?

Type : flowchart (activité, adaptation UML) · Portée : existant · Exigences : `surfaces-publiques` › La documentation dit d'où chaque réglage est lu

```mermaid
flowchart TD
  D(["Lecture d'un réglage"]) --> P{"Propriété JVM non vide ?"}
  P -->|"oui"| R(["Valeur retenue"])
  P -->|"non"| E{"Variable d'environnement non vide ?"}
  E -->|"oui"| R
  E -->|"non"| L{"Réglage lu par MinosRuntimeSettings ?"}
  L -->|"non"| F(["Défaut"])
  L -->|"oui"| M{"Présent dans config/minos.properties ?"}
  M -->|"oui"| R
  M -->|"non"| F
```

## Décisions

- **D1.** [Décision] Une page de référence, les pages existantes gardent leur mode d'emploi et y renvoient. Écarté : compléter chaque page, ce qui laisse l'ordre des sources sans place.
- **D2.** [Décision] Relevé par motif plutôt que table fermée des constantes : une table devrait être complétée à la main et ne verrait pas un nouveau réglage. C'est un écart avec l'exploration, qui prévoyait la table.
- **D3.** [Décision] Noms internes : `minos.tools.platform` (tests), `MINOS_EXPLORER_CONTAINER_LISTEN`, `MINOS_RUNTIME_LOCATION` et `minos.runtime.location` (posés par le lanceur Docker), `MINOS_MCP_SCRATCH_SIZE` (lue par Compose, nommée par le code dans un message) et la phrase de contrat de `NexusSemanticSignalService`, qui n'est pas un réglage.
- **D4.** [Décision] La page distingue trois familles : fichier admis ; propriété ou variable ; variable seule. Elle ne nomme aucune variable propre à Compose et renvoie à `docker-runtime.md`.

Primitives cherchées : `product-facts.py` lit déjà des sources Java et des énumérations ; aucune dépendance nouvelle.

## Qualification des capacités

Aucune capacité de MINOS n'est requalifiée. La page dit d'un réglage propre à Linux ou à Windows qu'il l'est.

## Risques et compromis

- Le motif lit une constante qui ressemble à un réglage sans en être un → refus nommé, une ligne de liste fermée avec sa raison.
- La page et le code divergent sur un défaut → relecture seule, limite déclarée dans l'exigence.

## Vérification

`python scripts/docs/test_product_facts.py`, `python scripts/docs/product-facts.py --check`, puis `python .claude/scripts/run_gates.py`. Relecture de chaque ligne de la page contre la classe qui lit le réglage.

## Documentation durable à mettre à jour

`docs/user/configuration.md` (créée), `docs/user/README.md`, `docs/user/troubleshooting.md`, `docs/user/production-installation.md`, `docs/developer/quality-gates.md`, dossier `docs/architecture/diagrams/capacites/surfaces-publiques.md` et son index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté | Réglage non documenté ; Jeton déclaré dans un ensemble ; Famille de variables ; Réglage documenté que le code ne déclare plus ; Exception inutile ; Page absente ou relevé vide | D2, D3, activité | 1.1, 1.2 | à écrire dans `scripts/docs/test_product_facts.py` |
| idem | Dépôt après correction | composants | 2.1 | `python scripts/docs/product-facts.py --check` |
| `surfaces-publiques` › La documentation dit d'où chaque réglage est lu | Réglage que le fichier ne porte pas ; Mot de passe PostgreSQL | D4, activité de lecture | 2.1, 2.2 | relecture consignée dans ce design, « Défauts trouvés » |
| idem | Page trouvée depuis le guide | D1 | 2.3 | `git grep -n configuration.md docs/user` |

## Questions ouvertes

Aucune.
