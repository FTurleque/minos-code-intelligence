# Design

**Profil :** complet, une classe de production et des tests changent.

## Contexte

Tâche SH-10, issue #344. Motivation : voir `proposal.md`. La règle vient d'ARCH-0042, point 6 : chaque découverte reçoit
le chargeur de MINOS, jamais celui du thread.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Aucun test Maven exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| Le backend est découvert par le chargeur du port, un absent et un doublon sont refusés | `minos-bootstrap/src/main/java/com/minos/bootstrap/StorageBackendSelection.java:38-59` |
| La racine de composition suit la même règle | `minos-application/src/main/java/com/minos/application/MinosApplicationComposers.java:31-36` |
| L'identité de chemin et le contrôle d'accès aussi | `minos-engine/src/main/java/com/minos/orchestration/StableFileSystemIdentity.java:64`, `minos-engine/src/main/java/com/minos/io/PlatformAccessControlDiscovery.java:41` |
| La connexion passe par `DriverManager::getConnection` | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:69` |
| Un état SQL de classe `08` est un serveur injoignable | même fichier, lignes 599 à 601 |
| Le test de découverte du JAR pose le chargeur du JAR comme chargeur de contexte : il passerait si la découverte lisait ce dernier | `minos-app/src/test/java/com/minos/packaging/ShadedJarCompositionRootIT.java:58-69` |
| Le JAR ombré est donné aux tests par la propriété `minos.shaded.jar` | `minos-app/pom.xml`, configuration de Failsafe |

Essai du 2026-12-28, hors dépôt (Java 21, pilote 42.7.15, port local fermé, classe appelante et pilote dans un chargeur
isolé dont le parent est celui de la plateforme). `DriverManager` ne cherche les pilotes qu'une fois par JVM, à son premier
emploi : le résultat dépend donc de l'ordre des appels, pas du seul chargeur de contexte.

| Situation (une JVM neuve par ligne) | Cause rendue par `DriverManager.getConnection` |
|---|---|
| premier emploi, contexte de la plateforme | `java.sql.SQLException`, « No suitable driver found » |
| premier emploi avec la plateforme, puis contexte du chargeur isolé, même JVM | `java.sql.SQLException` : la recherche n'est pas refaite |
| premier emploi, contexte du chargeur isolé | `org.postgresql.util.PSQLException`, connexion refusée |
| premier emploi avec le chargeur isolé, puis contexte de la plateforme, même JVM et même chargeur | `org.postgresql.util.PSQLException` |
| premier emploi avec le chargeur isolé, puis un second chargeur isolé et son contexte, même JVM | `java.sql.SQLException` |
| JDBC déjà employé par l'hôte, puis contexte du chargeur isolé | `java.sql.SQLException` |
| JDBC déjà employé, pilote chargé explicitement par le chargeur isolé, contexte de la plateforme | `org.postgresql.util.PSQLException` |

Même un hôte qui donne au thread le chargeur du JAR échoue donc s'il a déjà employé JDBC. Un état `08001` a été relevé avec
le pilote comme sans lui : un test qui ne regarde que `POSTGRES_UNREACHABLE` passerait avec le défaut.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le pilote échappe à la règle du chargeur | ARCH-0042, point 6 | `PostgresConnectionFactory.java:69` | D1, groupe 1 |
| Découverte dans le JAR distribué non prouvée | `stockage-prive-et-secrets` › Le mécanisme d'ACL Windows est un port découvert, fail-closed | dossier de la capacité, ligne « partielle » | groupe 2 |

## Exigences couvertes

- `frontieres-de-modules` › Le pilote PostgreSQL est celui du chargeur de MINOS : D1.
- `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS : D2, D3.
- `frontieres-de-modules` › Des fournisseurs en double sont refusés : D3.
- `stockage-prive-et-secrets` › Le mécanisme d'ACL Windows est un port découvert, fail-closed, scénario « JAR distribué » :
  preuve seulement.

## Objectifs et non-objectifs

Objectif : le JAR distribué se comporte de la même façon lancé par `java -jar` ou chargé par un hôte. Non-objectif :
prendre en charge des fournisseurs apportés par l'hôte depuis un autre chargeur.

## Responsabilités et frontières des composants

`PostgresConnectionFactory` garde la seule ouverture physique de connexion. Le pilote reste nommé dans le seul package
`com.minos.storage.postgresql`, ce que les règles R1, R2 et celles des packages de stockage permettent. `minos-app` porte
les tests, parce que lui seul produit le JAR distribué.

## Contrats d'interface

Aucune signature ni aucun code d'erreur nouveau. Le contrat de `ConnectionSource` est inchangé :
`connect(String, Properties)`.

## Sections non applicables

- Modèle de domaine, états, persistance, transactions : aucun type métier, statut ni format ne change ; le pool est intact.
- Performance : la recherche dans `DriverManager` disparaît, l'effet n'est pas mesuré et rien n'est annoncé.

## Sécurité et isolation

La politique d'URL (`PostgresJdbcUrlPolicy`) reste appliquée avant toute connexion. Si le parent du chargeur de MINOS ne voit pas de pilote PostgreSQL, un hôte ne peut plus substituer son
propre pilote PostgreSQL par `DriverManager`. Aucun message public ne gagne d'URL : la cause du pilote reste une cause.

## Erreurs et reprise

`Driver.connect` rend `null` pour une URL qu'il ne reconnaît pas, là où `DriverManager` lève une erreur. L'ouverture doit
alors lever une `SQLException` sans état de classe `08`, qui devient `POSTGRES_OPEN_FAILED`.

## Compatibilité et retour arrière

Sur un classpath ordinaire, le même pilote ouvre la même connexion. Retour arrière : annuler le commit, sans donnée à migrer.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel chargeur rend quel service ? | Composition et frontières, Persistance et secrets | `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS ; Le pilote PostgreSQL est celui du chargeur de MINOS | dossier `frontieres-de-modules` |
| Séquence nominale et refus | sequenceDiagram (UML) | Que se passe-t-il quand un hôte ouvre PostgreSQL ? | Surfaces et contrats, Composition et frontières, Persistance et secrets | les trois exigences | dossier `frontieres-de-modules`, vue d'ouverture existante à compléter |
| Activité ou décision | — | Non applicable : les refus sont dans la séquence | — | — | — |
| Domaine, États, Persistance | — | Non applicable : aucun type, statut ni schéma ne change | — | — | — |
| Packages | — | Non applicable : aucune arête de module ni de package nouvelle ; `minos-storage` déclare déjà le pilote (`minos-storage/pom.xml:37-39`) | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quel chargeur rend quel service ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; pointillé : cible · Exigences : `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS, Le pilote PostgreSQL est celui du chargeur de MINOS

```mermaid
flowchart LR
  subgraph HOTE["Application Java hôte"]
    TCCL["Chargeur de contexte : ne voit pas MINOS"]
  end
  subgraph JAR["Chargeur isolé : JAR distribué"]
    API["minos-api : LocalMinosApi"]
    COMP["MinosApplicationComposers"]
    SEL["StorageBackendSelection"]
    PG["PostgresStorageBackendProvider"]
    FAB["PostgresConnectionFactory"]
    PIL["org.postgresql.Driver"]
    ACL["PlatformAccessControlDiscovery"]
    IDE["StableFileSystemIdentity"]
  end
  DM["JDK : DriverManager"]
  API --> COMP
  COMP -->|"chargeur de MINOS"| SEL
  SEL -->|"chargeur de MINOS"| PG
  PG --> FAB
  FAB -->|"existant, à retirer"| DM
  DM -->|"cherche les pilotes une fois par JVM, par"| TCCL
  FAB -.->|"cible : appel direct"| PIL
```

Les quatre découvertes de MINOS restent dans le chargeur isolé ; `ACL` et `IDE` interrogent leur propre chargeur, sans
arête vers l'hôte. Seul le détour par `DriverManager` en sort. Le changement le supprime.

### Que se passe-t-il quand un hôte ouvre le backend PostgreSQL ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : `frontieres-de-modules` › Le pilote PostgreSQL est celui du chargeur de MINOS, Les fournisseurs optionnels sont découverts par le chargeur de MINOS, Des fournisseurs en double sont refusés

```mermaid
sequenceDiagram
  autonumber
  participant H as Hôte Java
  participant S as StorageBackends
  participant B as StorageBackendSelection
  participant F as PostgresConnectionFactory
  participant D as org.postgresql.Driver
  H->>S: open(configuration)
  S->>B: openStorageBackend(configuration)
  alt un seul fournisseur du JAR
    B->>F: ouverture par PostgresStorageBackendProvider
    F->>D: connect(url, propriétés)
    alt serveur joint
      D-->>F: connexion
      B-->>H: StorageBackend
    else port fermé
      D-->>F: PSQLException, état 08001
      B-->>H: StorageOpenFailure, POSTGRES_UNREACHABLE
    end
  else aucun fournisseur
    B-->>H: IOException, fournisseur indisponible
  else deux fournisseurs
    B-->>H: IOException qui nomme les deux classes
  end
```

Aucun refus n'ouvre le backend local à la place. Le retour par `StorageBackends` est raccourci dans la vue.

## Décisions

### D1 — Appeler le pilote directement

[Proposition] La source de connexion par défaut appelle `org.postgresql.Driver#connect` sur une instance créée par MINOS.
Écartés : charger la classe du pilote puis garder `DriverManager`, qui laisse un registre partagé avec l'hôte ; changer le
chargeur de contexte pendant l'appel, qui contredit ARCH-0042 ; documenter la limite, alors que le correctif est local.

### D2 — Un hôte simulé par un chargeur isolé

[Proposition] Le test charge le JAR dans un `URLClassLoader` dont le parent est celui de la plateforme, avec ce même
parent comme chargeur de contexte. Les appels passent par réflexion. Le test vérifie que l'objet rendu vient du chargeur
isolé, sinon les classes du classpath de test masqueraient le JAR. Écarté : un projet Maven hôte, long et sans gain.

### D3 — Absence et doublon sans réécrire le JAR

[Proposition] L'absence est obtenue par un chargeur de test qui ne rend aucune ressource pour la déclaration du service.
Le doublon est un répertoire temporaire ajouté au même chargeur : une déclaration de service et une classe de test
copiée. Le JAR distribué n'est jamais modifié.

### D4 — La cause fait foi, pas le code

[Proposition] Le test PostgreSQL exige la classe `org.postgresql.util.PSQLException` chargée par le chargeur isolé. Le
code `POSTGRES_UNREACHABLE` seul ne distingue pas le défaut. Chaque test crée un chargeur isolé neuf, garde le contexte de
la plateforme et juge la première ouverture : un pilote déjà chargé dans ce chargeur cacherait le défaut.

## Qualification des capacités

L'usage du JAR distribué dans un hôte Java devient qualifié pour le backend local, sous Windows par la preuve locale et sous Linux une fois la CI passée. Pour PostgreSQL,
la découverte et le pilote sont qualifiés ; une session complète contre un serveur depuis un hôte isolé ne l'est pas. OSGi
et serveurs d'applications restent non qualifiés, et la documentation le dit.

## Risques et compromis

- Une différence entre `Driver.connect` et `DriverManager` : les tests PostgreSQL stricts de `Verify (ubuntu-24.04)` la verraient.
- Un JAR verrouillé sous Windows : le test ferme le chargeur et l'API avant la fin.
- Le pilote s'inscrit de lui-même dans `DriverManager` quand sa classe est chargée, avant comme après ce changement. MINOS ne l'en retire pas : ce registre appartient à la JVM. Un hôte qui recharge MINOS avec ce backend garde l'ancien chargeur en mémoire ; `docs/user/java-api.md` le dit.

## Vérification

- Tests du package `com.minos.storage.postgresql` sur la base de test ; `ShadedJarEmbeddedHostIT` et `ShadedJarCompositionRootIT` par `./mvnw -pl minos-app -am verify` : le JAR ombré est construit puis lu par Failsafe. Résultats dans « Réalisation ».
- Les suites complètes reviennent au pilote de la campagne, avant le push.
- Les tests PostgreSQL réels se jouent sur la base de test locale avec `minos.postgresql.tests.required=true`, puis dans `Verify (ubuntu-24.04)` après le push.

## Documentation durable à mettre à jour

`docs/user/java-api.md`, `docs/user/troubleshooting.md` si sa ligne `POSTGRES_UNREACHABLE` change de sens,
`docs/user/release-notes/unreleased.md`, ARCH-0042 (point 6), dossiers `frontieres-de-modules` et
`stockage-prive-et-secrets`.

## Réalisation

Faits de « État vérifié au HEAD » relus au commit `0ab7d78b9` : inchangés, sauf les lignes de `PostgresConnectionFactory.java` (appel en ligne 71, classe `08` en lignes 601 à 603).

Comparaison de `DriverManager.getConnection` et de `Driver.connect` : le pilote lit lui-même le délai `DriverManager.getLoginTimeout()`, reçoit les mêmes propriétés et rend la même exception. Seul l'appel direct peut rendre `null`, ce que `openRawConnection` refuse sans état SQL.

| Preuve | Résultat, sous Windows, Java 21 |
|---|---|
| Rouge de 1.1 | `java.sql.SQLException`, « No suitable driver found », au lieu de `PSQLException` ; le contrôle positif passait déjà |
| Rouge de 1.2 | `NullPointerException` au lieu de `StorageOpenFailure` |
| Tests du package `com.minos.storage.postgresql`, base réelle, mode strict | 454 réussis, aucun sauté ; puis les six classes de connexion, avec les deux tests ajoutés ensuite : 189 réussis, aucun sauté |
| `ShadedJarEmbeddedHostIT` | 7 réussis, aucun sauté |
| Mutation : contexte du thread dans `StorageBackendSelection#minosClassLoader` | 2 tests rouges sur 7 : « provider is not available » au lieu du refus attendu |
| Mutation : contexte du thread dans `MinosApplicationComposers#resolve` | 4 tests rouges sur 7 : « composition root is missing » |
| Mutation : retour à `DriverManager` | 1 test rouge sur 7 : `java.sql.SQLException`, « No suitable driver found », au lieu de `PSQLException`, sous le même code `POSTGRES_UNREACHABLE` |

Preuves de SH-10 à citer par `clore-le-chantier-stockage-et-frontieres` : `PostgresDriverLoadingTest` et `ShadedJarEmbeddedHostIT`, commits `f23480e37` et `22fe8c01e` de la branche de travail (la campagne les réunit en un commit : citer celui de la fusion), sous Windows. **Linux n'est pas prouvé avant la CI.** Statut proposé pour SH-10 : faite, sous réserve du passage de `Verify (ubuntu-24.04)`. Non éprouvés et déclarés comme tels : une session complète sur un serveur depuis un hôte isolé, OSGi, un serveur d'applications.

Documentation : faite (`java-api.md`, `unreleased.md`, ARCH-0042 point 6, dossiers des deux capacités). `troubleshooting.md` relu, inchangé : `POSTGRES_UNREACHABLE` garde son sens. Reste à l'archivage : la ligne de « Exigences à rattacher à l'archivage » du dossier `frontieres-de-modules`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `frontieres-de-modules` › Le pilote PostgreSQL est celui du chargeur de MINOS | Hôte dont le chargeur de contexte ne voit pas le pilote | D1, D4 | 1.1, 1.2 | `PostgresDriverLoadingTest#theFirstConnectionUsesTheDriverOfTheLoaderOfMinos` |
| `frontieres-de-modules` › Le pilote PostgreSQL est celui du chargeur de MINOS | Pilote qui ne reconnaît pas l'URL | Erreurs et reprise | 1.2 | `PostgresDriverLoadingTest#aDriverThatDoesNotRecognizeTheUrlIsNotAnUnreachableServer` |
| `frontieres-de-modules` › Le pilote PostgreSQL est celui du chargeur de MINOS | Connexion sur le classpath ordinaire | D1 | 1.3 | `PostgresConnectionFactoryPoolTest#aSessionOfTheProductionDriverHasTheTimeoutTheSchemaAndTheNameOfMinos`, `PostgresDriverLoadingTest#theDriverReceivesTheUrlAndThePropertiesOfTheConfiguration` ; tests PostgreSQL de `minos-storage` rejoués |
| `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS | Chargeur de contexte vide, backend PostgreSQL ; Fournisseur absent | — | — | `minos-bootstrap/src/test/java/com/minos/bootstrap/StorageBackendSelectionTest.java`, inchangé |
| `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS | Chargeur de contexte vide, identité de chemin | — | — | `minos-engine/src/test/java/com/minos/orchestration/StableFileSystemIdentityDiscoveryTest.java`, inchangé |
| `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS | JAR distribué dans un hôte Java, backend local ; backend PostgreSQL | D2, D4 | 2.1 | `ShadedJarEmbeddedHostIT#theLocalApiOpensANewHomeListsNothingAndReleasesIt`, `#thePostgresqlBackendReportsTheRefusalOfTheDriverOfTheJar` |
| `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS | JAR distribué dans un hôte Java sous Windows, identité de chemin | D2 | 2.2 | `ShadedJarEmbeddedHostIT#thePathIdentityIsCapturedByTheProviderOfTheJar`, `#theJarDeclaresOnePathIdentityProvider` |
| `frontieres-de-modules` › Les fournisseurs optionnels sont découverts par le chargeur de MINOS | JAR distribué privé de son fournisseur | D3 | 2.3 | `ShadedJarEmbeddedHostIT#aJarWithoutItsProviderRefusesPostgresqlAndOpensNoOtherBackend` |
| `frontieres-de-modules` › Des fournisseurs en double sont refusés | Doublon ajouté à côté du JAR distribué | D3 | 2.3 | `ShadedJarEmbeddedHostIT#aProviderAddedBesideTheJarIsRefusedByNameAndTheLocalBackendStillOpens` |
| `frontieres-de-modules` › Des fournisseurs en double sont refusés | les trois scénarios repris | — | — | `StorageBackendSelectionTest`, `StableFileSystemIdentityDiscoveryTest`, inchangés |
| `stockage-prive-et-secrets` › Le mécanisme d'ACL Windows est un port découvert, fail-closed | JAR distribué | D2 | 2.2 | `ShadedJarEmbeddedHostIT#theAccessControlOfTheJarIsTheOnlyOneDiscovered` |

## Questions ouvertes

Aucune.
