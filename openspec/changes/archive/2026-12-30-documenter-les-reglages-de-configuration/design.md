# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DOC-13 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, relu au commit `0ab7d78b9`.

| Fait | Preuve |
|---|---|
| Ordre : propriété JVM, variable, fichier ; une valeur vide passe à la source suivante | `MinosRuntimeSettings.java:94-99` |
| Exception : une valeur vide du budget de mémoire est refusée, elle ne passe pas à la source suivante | `QueryViewMemoryBudget.java:101-105` |
| Réglages lus par cet ordre : stockage et PostgreSQL | `minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java:29-42` |
| Idem : sémantique et mode équipe | `minos-application/src/main/java/com/minos/application/MinosApplication.java:75-86` |
| Idem : dépôt Maven et JDK de scip-java | `ScipJavaMavenOffline.java:40-42`, `ScipJavaProjectJdk.java:21-23` |
| Propriété ou variable, jamais le fichier | `MinosHome.java:11-12`, `QueryViewMemoryBudget.java:44-46`, `InternalFailureJournal.java:33-34`, `ToolsNetworkPolicy.java:15-16`, `EmbeddedToolsPayload.java:29-30` |
| Jetons propres à un hôte Git, déclarés dans un `Set.of` | `RemoteRepositoryRequest.java:189-190` |
| Variable seule | `LinuxCgroupJob.java:38`, `ListeningPolicy.java:24`, jetons et clés du mode équipe et des dépôts distants |
| Absents de `docs/user/` avant la page : 12 noms hors noms internes, dont `MINOS_STORAGE_BACKEND`, `MINOS_POSTGRES_URL`, `minos.semantic.model` | relevé du script comparé aux pages, hors notes de version |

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

`product-facts.py` gagne une fonction de relevé et une fonction de comparaison, appelée par `render`, donc par le mode `--check` déjà câblé dans la CI. Le relevé lit `src/main/java` des modules nommés par le `pom.xml` racine : le plugin IntelliJ n'y est pas.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, migration, performance : non applicables, aucun comportement de MINOS ne change.

## Contrats d'interface

Le relevé lit quatre formes :

- un littéral entier `"minos.…"`, où qu'il soit : une propriété passée à une méthode de lecture est vue sans constante ;
- une constante `static final String`, ou `final static String`, dont toute la valeur est un nom `MINOS_…` ;
- un nom littéral passé à `getenv` ou `getProperty` ;
- un littéral entier `"MINOS_…_TOKEN"`, où qu'il soit : `MINOS_GITHUB_TOKEN` et `MINOS_GITLAB_TOKEN` ne sont déclarés que dans un `Set.of`.

Les autres littéraux `MINOS_…` ne sont pas lus : ce sont surtout des codes de diagnostic. `minos.properties` est ignoré dans le code et dans la page. Les commentaires, du code comme de la page, ne comptent pas. Limites déclarées : un nom construit par morceaux n'est pas vu, son préfixe l'est ; une variable `MINOS_…` lue par une autre méthode ou déclarée sous une autre forme non plus.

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

`python scripts/docs/test_product_facts.py`, `python scripts/docs/product-facts.py --check`, puis `python .claude/scripts/run_gates.py --fast` ; la suite entière est lancée par le pilote sur le résultat intégré. Relecture de chaque ligne de la page contre la classe qui lit le réglage.

## Documentation durable à mettre à jour

Faits : `docs/user/configuration.md` (créée), `docs/user/README.md`, `docs/README.md`, `docs/user/troubleshooting.md`, `docs/user/production-installation.md`, `docs/developer/quality-gates.md`, dossier `docs/architecture/diagrams/capacites/surfaces-publiques.md` et son index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté | Réglage non documenté ; Propriété écrite hors d'une constante ; Jeton déclaré dans un ensemble ; Famille de variables ; Réglage documenté que le code ne déclare plus ; Exception inutile ; Page absente ou relevé vide | D2, D3, activité | 1.1, 1.2 | `scripts/docs/test_product_facts.py`, dans l'ordre : `test_a_setting_absent_from_the_page_is_refused_with_its_source`, `test_a_whole_property_literal_is_a_setting_wherever_it_stands`, `test_a_token_declared_in_a_set_is_a_setting_and_a_diagnostic_code_is_not`, `test_a_family_is_compared_with_and_without_its_last_underscore`, `test_a_documented_name_that_the_code_does_not_declare_is_refused`, `test_an_internal_name_is_accepted_and_a_useless_exception_is_refused`, `test_an_absent_page_is_refused` et `test_sources_without_any_setting_are_refused` |
| idem | Formes lues, arbre conforme, commentaires, périmètre | contrats d'interface | 1.1, 1.2 | `test_a_name_given_to_getenv_or_get_property_is_a_setting`, `test_a_final_static_constant_is_a_setting`, `test_a_documented_tree_is_accepted`, `test_a_name_in_a_comment_neither_declares_nor_documents`, `test_a_property_on_a_command_line_is_read_and_a_package_name_is_not`, `test_only_the_main_code_of_the_maven_modules_is_read` |
| idem | Dépôt après correction | composants | 2.1 | `python scripts/docs/product-facts.py --check` ; `test_the_real_help_is_read_and_the_catalogue_is_current` ; appel gardé par `test_the_catalogue_is_not_rendered_when_a_real_setting_is_undocumented` |
| `surfaces-publiques` › La documentation dit d'où chaque réglage est lu | Réglage que le fichier ne porte pas ; Mot de passe PostgreSQL | D4, activité de lecture | 2.1, 2.2 | aucun test : relecture consignée dans ce design, « Défauts trouvés » |
| idem | Page trouvée depuis le guide | D1 | 2.3 | `git grep -n configuration.md docs/user` |

## Défauts trouvés

Relecture de chaque ligne de la page contre la classe qui lit le réglage, au commit `0ab7d78b9`.

| Trouvé | Preuve | Suite |
|---|---|---|
| « Une valeur vide compte comme absente » est faux pour le budget de mémoire | `QueryViewMemoryBudget.java:101-105` | la page le dit, dans l'ordre des sources et à la ligne du réglage |
| Le fichier de mot de passe est lu même quand le stockage est local | `StorageBackendConfiguration.java`, `resolve` | la page le dit |
| `sslmode=verify-full` n'est pas exigé en bouclage | `PostgresJdbcUrlPolicy.java`, `validateJdbcHostPolicy` | la page nomme les formes admises |
| Les dimensions et le délai du modèle ont des bornes, écrites dans aucune page de `docs/user/` | `OllamaEmbeddingProvider.java:72-79` | la page les donne : 32 à 16384, 1 à 300 secondes |
| Une clé inconnue du fichier est ignorée sans message | `MinosRuntimeSettings.java:94-99` lit par nom | la page le dit |
| L'installateur Windows remplace tout `config/minos.properties` à chaque passage. `production-installation.md` (§13) disait que la mise à jour préserve tout `MINOS_HOME` | `scripts/install/configure-runtime-settings.ps1:77-85` et `:327-328`, appelé après la copie des fichiers par `packaging/windows/minos-installer.iss.template:1920-1925` | §6 et §13 corrigés ; la page le dit |
| Le stockage peut revenir à `local` par ce remplacement | `minos-installer.iss.template:252-256` (mode Standard) et `:1354-1356` (dernier choix de l'assistant, lu dans le registre) | la page le dit |
| Une mise à jour ne garde pas l'URL, le compte ni le schéma PostgreSQL dans l'assistant ; le §13 parlait d'un choix durable | `minos-installer.iss.template:855-868` et `:1369-1371` | §13 précisé |
| `verify-full` exige un certificat racine à un emplacement fixe ; aucune page ne le donnait | pilote pgjdbc 42.7.15, `LibPQFactory.java:155-201` ; `PostgresJdbcUrlPolicy.java` refuse `sslrootcert` | la page et `troubleshooting.md` le disent |
| Le compte PostgreSQL doit avoir `CREATE` sur la base même si le schéma existe ; `troubleshooting.md` disait que sa création par un administrateur suffit | `PostgresSchemaMigrator.java:55-58` ; essai du pilote de la campagne sur PostgreSQL 17 | les deux pages corrigées |
| Un dossier d'outils sans manifeste valide n'est pas ignoré : les outils livrés sont refusés | `PinnedArtifactSource.java:61-67` | la page le dit |
| Un JDK ou un dépôt Maven de scip-java non admis n'arrête pas le démarrage | `ScipJavaProjectJdk.java:58`, `ScipJavaMavenOffline.java:164` | la page le dit |
| Le runtime Docker ne transmet pas la part de mémoire des vues | aucun fichier de `docker/` ne nomme `MINOS_VIEW_HEAP_PERCENT` | la page le dit |
| `production-installation.md` renvoyait à une rubrique « à traiter plus tard » qui n'existe pas | relecture | phrase remplacée |

Le message `PostgresUrl contains unsupported parameter` de `docs/user/production-installation.md` est celui de l'installateur (`scripts/install/configure-runtime-settings.ps1`), pas celui de MINOS : il est juste.

## Pour le suivi de l'audit

AUD-DOC-13 : implémenté par `documenter-les-reglages-de-configuration` (`docs/user/configuration.md`, `scripts/docs/product-facts.py`, `scripts/docs/test_product_facts.py`) ; à archiver avec la campagne. Reste une limite acceptée : le script prouve la présence d'un réglage dans la page, pas l'exactitude de son défaut ni de ses valeurs.

## Questions ouvertes

Aucune.
