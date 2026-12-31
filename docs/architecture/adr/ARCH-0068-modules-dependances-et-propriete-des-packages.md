---
id: ARCH-0068
title: "Modules, dépendances déclarées et propriété des packages"
domain: architecture
rules: true
---

# Modules, dépendances déclarées et propriété des packages

## Context

MINOS est un monolithe modulaire : un seul produit livré, découpé en modules Maven. Quand une frontière ne repose que sur des noms de packages et des conventions, rien n'arrête une dépendance interdite, parce que le code compile quand même.

Découper en modules ne suffit pas, pour trois raisons :

- Si plusieurs modules déclarent le même package, la visibilité « package » de Java traverse les jars, aucun descripteur de module Java (JPMS) n'est possible, et le nom d'un package ne dit plus où vit une classe.
- Une liste de modules écrite en dur dans un garde, sans comparaison avec le reactor Maven, laisse un nouveau module échapper à toutes les règles.
- Maven laisse une classe utiliser un module atteint par une dépendance transitive : si A déclare B et si B déclare C, une classe de A compile en utilisant C. L'audit du 8 octobre 2026 (constat MINOS-AUD-H08) a trouvé de tels usages dans quatre modules. Pour deux d'entre eux, ils visaient des ports et des services du moteur que ces modules auraient dû atteindre par des cas d'usage.

Deux situations demandent un choix explicite. Les deux backends de stockage sont livrés ensemble, et celui de PostgreSQL a besoin des codecs du backend local. Le moteur contient du code concret et des racines de packages sans préfixe de module, une dette qui ne se résorbe pas en une fois.

### Critères de décision

1. Le build impose la direction des dépendances. Ce critère prime.
2. Aucun module ne reproduit un package, aucune arête interdite n'est créée, et chaque dépendance se voit.
3. Les points d'entrée et les surfaces publiques restent stables.
4. La dette ne peut pas croître sans une modification visible en revue.

### Alternatives

Comparaison des deux réponses à la dette d'emplacement, étudiées en octobre 2026 ([ADR 0062](../../project/history/adr/0062-confirmer-l-adr-0044-et-geler-les-racines-de-packages.md)) :

| Critère | Confirmer les emplacements et geler la dette | Amender les emplacements |
|---|---|---|
| Contenu | listes fermées qui ne peuvent que rétrécir | module dédié à `hosted`, module de lancement neuf, racines renommées |
| Dépendances et modules | inchangés | dépendance nouvelle du stockage, module qui reproduit un package |
| Points d'entrée documentés | inchangés | rupture de noms |
| Coût | entretien des listes | gates littéraux, portées JaCoCo, baselines SpotBugs |

Autres options écartées :

- **Un seul module contrôlé par ArchUnit** (ADR 0022) : utile en complément, insuffisant pour imposer les dépendances au build.
- **L'exécution locale générique dans `minos-provider-scip` ou dans `minos-engine`** (ADR 0022) : la CLI dépendrait de SCIP pour découvrir des commandes, ou le moteur absorberait de l'infrastructure de processus.
- **Des modules vides, créés d'avance** (ADR 0022) : un module sans responsabilité ni code ne protège aucune frontière.
- **Deux modules de stockage** (ADR 0055) : les backends resteraient isolés par Maven et livrables séparément, au prix de codecs couplés ou d'un troisième artefact.
- **Tolérer l'usage transitif du domaine, ou documenter le statu quo** (constat MINOS-AUD-H08) : des dépendances resteraient invisibles, ou la règle resterait facultative.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire du 2026-10-23, qui réunit les décisions 0022, 0044, 0055 et 0062. Réunit aussi ARCH-0058 (2026-10-09).

Maven impose la direction des dépendances, chaque module utilisé est déclaré, chaque package a un seul propriétaire, et la dette connue est gelée par des listes fermées plutôt que par des déplacements.

### 1. Reactor Maven

Le dépôt est un reactor Maven multi-module piloté par le parent `com.minos:minos-parent`.

| Famille | Modules |
|---|---|
| Domaine ; moteur et ports | `minos-domain` ; `minos-engine` |
| Adaptateurs | `minos-runtime-local` (exécution locale générique des providers), `minos-storage` (local et PostgreSQL), `minos-provider-scip`, `minos-integration-git` |
| Services applicatifs partagés ; racine de composition | `minos-application` ; `minos-bootstrap` ([ARCH-0042](ARCH-0042-racine-de-composition.md)) |
| Contrat | `minos-nexus` |
| Surfaces | `minos-cli`, `minos-api`, `minos-mcp`, `minos-explorer` ([ARCH-0082](ARCH-0082-surface-http-locale-optionnelle-de-consultation.md)) |
| Assemblage final distribué | `minos-app` |

- Un module protège un invariant réel. Il est interdit de créer un module pour reproduire un package existant, ou un module vide, sans responsabilité ni code.
- `minos-application` porte les services applicatifs partagés qui ne relèvent ni du moteur pur, ni d'un transport public, ni de la composition.
- `minos-app` porte les points d'entrée de processus et l'artefact distribué. L'artefact exécutable est `com.minos:minos-code-intelligence:<version>`, produit dans le répertoire `target/` racine.
- La racine utilise la version `${revision}`. Une release passe sa version par `-Drevision=<version>`, sans POM temporaire.

### 2. Direction des dépendances

Les dépendances vont vers le domaine : le moteur dépend du domaine, les adaptateurs et les services applicatifs dépendent du moteur, les surfaces dépendent des services applicatifs, et `minos-app` assemble le tout.

- **Interdictions.** Le domaine ne dépend ni de SCIP ni du SDK MCP. Le moteur ne dépend ni de la CLI, ni du protocole MCP, ni d'un runtime de processus local concret, ni d'un adaptateur de stockage. Le runtime local générique ne dépend pas du provider SCIP. Les packages d'architecture et d'impact ne dépendent pas des couches d'exposition. L'API publique ne dépend pas d'un backend local concret quand un port stable peut servir.
- **Ensemble maximal.** La section `allowedDependencies` de `scripts/architecture/module-boundaries.json` borne les dépendances internes directes. En retirer une est permis ; en ajouter une hors de cette section est refusé.
- **Bibliothèques confinées.** `minos-integration-git` est le seul module qui déclare `org.eclipse.jgit`. `minos-provider-scip` déclare `scip-java-bindings`, et aucune couche dont il dépend ne dépend de SCIP.
- **Module de contrat.** `minos-nexus` traduit un résultat applicatif en contrat externe versionné ([ARCH-0020](ARCH-0020-minos-nexus-json-boundary.md)). Il n'est ni une surface ni un adaptateur (décision du propriétaire du 2026-11-17). Il ne dépend que de `minos-domain` et de `minos-application`, et de `minos-bootstrap` en portée `test`. Aucun adaptateur, ni `minos-bootstrap`, ni `minos-application` ne dépend de lui.
- **Surfaces séparées.** Aucune surface ne dépend d'une autre surface, dans aucune portée Maven. L'arête de `minos-mcp` vers `minos-cli` n'existe pas et ne se recrée pas. Une surface peut dépendre d'un module de contrat.
- **Lancement de processus.** `minos-domain`, `minos-engine` et `minos-application` ne lancent aucun processus, et la table `PROCESS_LAUNCHERS` reste vide. Les droits d'accès Windows (ACL) du stockage privé passent par le port `com.minos.io.PlatformAccessControl`, fourni par `minos-runtime-local`, qui contient le seul lanceur d'`icacls`. Le moteur découvre ce port avec son propre chargeur de classes, parce que le stockage privé sert avant toute composition. Sur un système de fichiers à ACL, aucune implémentation, ou plusieurs, fait échouer le durcissement.
- **Magasins du provider SCIP.** `minos-provider-scip` reçoit ses magasins par des ports et ne déclare `minos-storage` qu'en portée `test`.
- **Arêtes d'exécution.** Une arête qu'un fichier `META-INF/services` crée entre deux modules figure dans le document généré `docs/architecture/diagrams/module-dependencies.md`, dont celle de `minos-cli` vers `minos-app` par le service `McpLaunchRoute`.

### 3. Un package, un module

Chaque package Java appartient à un seul module : ses sources de production et les tests déclarés dans ce package y vivent. Aucun éclatement n'est toléré. Le répertoire d'un test déclare son package, comme pour la production. Un package parent et ses sous-packages peuvent appartenir à des modules différents ; une même déclaration de package ne le peut pas.

Un package éclaté se replie dans cet ordre :

1. **Déplacer** les classes dans le module le plus bas capable de les accueillir toutes sans violer `allowedDependencies` ni les rôles du § 2. Le nom pleinement qualifié ne change pas.
2. Un **adaptateur ne descend jamais** dans `minos-engine` ou `minos-domain`.
3. Quand les deux côtés sont épinglés, **renommer le côté interne**, jamais un point d'entrée documenté. Le package renommé prend l'espace de noms de son module (`<espace-du-module>.<ancien-suffixe>`).

Un accès « package » entre jars se résout en déplaçant le code ou le test. Toute visibilité élargie est justifiée par écrit dans le commit et dans le suivi.

`PACKAGE_ROOTS_BY_MODULE` (§ 5) liste toutes les racines de chaque module. Un module dont le nom suit son espace de noms (`com.minos.runtime.local`, `com.minos.integration.git`, `com.minos.application`, `com.minos.bootstrap`, `com.minos.nexus`, `com.minos.cli`, `com.minos.api`, `com.minos.mcp`) le possède. Les autres emplacements fixés par cette décision sont :

| Package | Module |
|---|---|
| `com.minos.domain` (dont `registry` et ses types `UnreadableRegistryException`, `DegradedEntry`, `ProjectPathMapping`), `com.minos.semantic` (types du domaine), `com.minos.diagnostics` | `minos-domain` |
| `com.minos.query`, ports `com.minos.store` (dont `CodeKnowledgeStore`), ports `com.minos.registry`, `com.minos.git`, `com.minos.runtime` (dont `MinosVersion`), `com.minos.storage`, `com.minos.discovery`, `com.minos.incremental`, `com.minos.orchestration` (dont `ScipSymbolSnapshotRequest` et `ScipSymbolSnapshotReport`), `com.minos.hosted`, `com.minos.dynamic` | `minos-engine` |
| `com.minos.storage.local` (dont `store`, `registry`, `orchestration`, `incremental`), `com.minos.storage.postgresql`, `com.minos.storage.codec`, `com.minos.storage.home` | `minos-storage` |
| `com.minos.adapter.scip` | `minos-provider-scip` |
| `dynamic`, `semantic` et `StorageBackends` de `com.minos.application` | `minos-application` |
| `MinosLauncher`, `DockerRuntimeBootstrap` et le port `McpLaunchRoute` de `com.minos.cli` | `minos-cli` |
| `com.minos.app` (`McpBackend*`, `DockerMcpTransport`, `McpLaunchRouteProvider`), `com.minos.integration.nexus.NexusExportBridgeMain` | `minos-app` |

- Les points d'entrée de processus gardent leur nom : `com.minos.cli.MinosLauncher`, `com.minos.cli.DockerRuntimeBootstrap`, `com.minos.integration.nexus.NexusExportBridgeMain`, `com.minos.mcp.MinosMcpServer`, `com.minos.adapter.scip.runtime.install.StampManagedProviderMarkers`.
- La commande `minos mcp` passe par le port `com.minos.cli.McpLaunchRoute`, déclaré dans `minos-cli` et fourni par `minos-app`. `MinosLauncher` le résout dans le seul chargeur de classes de MINOS. Zéro ou plusieurs fournisseurs donnent un échec explicite, sans chemin. Le JAR ombré en déclare exactement un.
- `com.minos.hosted` reste dans `minos-engine` tant qu'une cartographie n'a pas montré un meilleur emplacement. Le transport MCP Docker et le pont NEXUS restent dans `minos-app`, sous leurs noms.

### 4. Adaptateurs de stockage réunis dans `minos-storage`

- Un seul artefact Maven, `com.minos:minos-storage`, contient les deux backends. Il dépend de `minos-domain` et de `minos-engine` seulement.
- Les codecs partagés vivent dans `com.minos.storage.codec`, et le fichier de correspondance des chemins de `MINOS_HOME` dans `com.minos.storage.home`. Aucune classe de production de ce module n'est déclarée dans `com.minos.storage`, qui appartient au moteur.
- Les deux backends ne dépendent pas l'un de l'autre. Ils peuvent dépendre des packages partagés et du cœur. Les packages partagés ne nomment aucun backend, ni `org.postgresql`, ni `java.sql`.
- Les ports `StorageBackend`, `StorageBackendProvider`, `CodeKnowledgeSnapshotStore` et les modèles neutres restent dans le cœur. L'assemblage et la sélection, dont `StorageBackendSelection`, restent dans `minos-bootstrap` : l'application ne dépend d'aucun stockage concret, et `minos-storage` n'a pas de second bootstrap.
- Les identifiants de configuration, les fichiers de services, la sélection explicite du backend, le contrat Java public et les formats persistés sont conservés. Le raccourci de sélection locale l'est aussi ; toute uniformisation est séparée et testée.
- PostgreSQL reste optionnel. Le mode local n'ouvre aucune connexion PostgreSQL et n'exige ni serveur ni Docker. `minos-bootstrap` et `minos-provider-scip` ne nomment ni le backend PostgreSQL ni son pilote. Seul `minos-app` déclare son service.

### 5. Racines de packages et cliquets

Un cliquet est une liste fermée qui ne peut que rétrécir : une entrée ajoutée se voit en revue, une entrée inutile fait échouer le garde.

- Aucun package existant n'est renommé. Un nouveau package se crée sous une racine `com.minos.<x>` que son module possède déjà (`PACKAGE_ROOTS_BY_MODULE`), de préférence sous l'espace de noms propre au module quand il en a un.
- Seul `minos-storage` déclare un package sous `com.minos.storage.`, en production comme en test. Pour cette racine, la règle restreint la liberté laissée au § 3.
- Une nouvelle racine est une décision d'architecture : elle s'ajoute à la table dans une modification relue qui cite sa raison.
- Les usages des surfaces et des modules de contrat vers le moteur (§ 6.3) et ceux entre adaptateurs sont tenus par des listes fermées. Chaque couple d'adaptateurs porte sa raison écrite.
- La part de code concret de `minos-engine` est mesurée à chaque exécution du garde, sans jamais le faire échouer (décision du propriétaire du 2026-10-28). Un plafond refuserait le découpage d'une grande classe et accepterait qu'une classe devienne un record sans rien retirer au moteur.
- Sortir `hosted` du moteur ou renommer une racine demande un ADR qui remplace le point concerné.

### 6. Chaque module utilisé est déclaré

1. **Tout module utilisé est déclaré**, dans le POM et dans la politique de frontières. Cette politique a une seule source, `scripts/architecture/module-boundaries.json`. Le garde `check-module-boundaries.py` et le test `ModuleArchitectureTest` la lisent tous les deux, sans copie. Chacun refuse un fichier absent, illisible, à clé inconnue, en double ou manquante, à famille ou module inconnu, ou à entrée de dette sans raison.
2. **La règle stricte est obligatoire.** `ModuleArchitectureTest.everyModuleOnlyUsesItsAllowedModules` s'exécute dans `clean verify`. Une classe qui utilise un module que son module ne déclare pas fait échouer le build.
3. **Pour une surface, l'arête vers `minos-engine` est un constat, pas un droit.** L'objectif reste le point 13 d'ARCH-0042 : les surfaces consomment des cas d'usage de `minos-application`. Les types du moteur qu'une surface ou un module de contrat utilise encore figurent dans une liste fermée, qui ne peut que rétrécir. En ajouter un demande la même justification qu'une nouvelle arête : une ligne avec sa raison, relue.

Périmètre : les modules du reactor, leurs POM, leurs packages de production et de test. Le § 6 ne porte que sur les sources de production et leurs classes compilées. Hors périmètre : la composition, les cas d'usage et les ports ([ARCH-0042](ARCH-0042-racine-de-composition.md)), le plugin `minos-intellij`.

### Architecture et migration

```mermaid
flowchart BT
    engine["minos-engine : moteur et ports"] --> domain["minos-domain"]
    adapters["adaptateurs : runtime-local, storage, provider-scip, integration-git"] --> engine
    application["minos-application"] --> engine
    nexus["minos-nexus : contrat"] --> application
    bootstrap["minos-bootstrap : composition"] --> adapters
    bootstrap --> application
    surfaces["surfaces : cli, api, mcp, explorer"] --> application
    surfaces -->|cli| nexus
    app["minos-app : assemblage"] --> surfaces
    app --> bootstrap
```

Le graphe exact, arêtes d'exécution comprises, est dans [`module-dependencies.md`](../diagrams/module-dependencies.md).

`minos-storage` remplace les artefacts `minos-storage-local` et `minos-storage-postgresql`. Les signatures Java et les octets persistés ne changent pas. Des POM de relocation, sans duplication de classes, sont proposés et validés séparément si d'anciennes coordonnées sont encore consommées.

## Do's and Don'ts

### Do

- Ajouter une dépendance interne en modifiant le POM et `module-boundaries.json` dans le même changement, avec sa raison ; la retirer des deux quand plus aucune classe ne l'utilise.
- Faire passer un besoin nouveau d'une surface par un cas d'usage de `minos-application`, et baisser le compteur d'un type du moteur, dans les deux vues du fichier, dès qu'une surface cesse de l'utiliser.
- Déclarer un test dans le module qui possède son package, et créer un package sous une racine de `PACKAGE_ROOTS_BY_MODULE` de son module.
- Régénérer `module-dependencies.md` quand un fichier `META-INF/services` crée une arête entre modules.
- Écrire le coût de tout déplacement de classe : couverture du nouveau code par module, tests déplacés avec la classe, portées de `check-jacoco.py`, gates littéraux, baselines SpotBugs.

### Don't

- Ne pas utiliser, dans une source de production, un module atteint seulement par une dépendance transitive.
- Ne pas créer un module vide ou qui reproduit un package, ni déplacer un adaptateur dans `minos-engine` ou `minos-domain`.
- Ne renommer ni un package existant ni un point d'entrée documenté.
- Ne lancer aucun processus dans `minos-domain`, `minos-engine` ou `minos-application`.
- Ne pas faire nommer un backend de stockage par l'autre, ni par `codec` ou `home`.
- Ne pas recopier une table de la politique dans un test ou un script.
- Ne pas allonger une liste fermée du garde sans raison écrite et relue, ni pour corriger une erreur de compilation ou de garde.

## Consequences

### Positive

- Maven refuse une dépendance interdite, et une dépendance indirecte ne sert plus en silence : la règle nomme la classe et la dépendance.
- Le nom d'un package dit quel module le possède, et la visibilité « package » ne traverse aucun jar.
- La dette des surfaces se lit dans les POM et dans une liste.
- Aucun point d'entrée, aucune signature publique ni aucun nom qualifié ne change pour tenir ces règles.

### Negative

- `minos-engine` concentre les ports, l'orchestration, `hosted` et `MinosVersion` : c'est le prix de déplacer plutôt que renommer.
- Les POM portent des arêtes entre surfaces et moteur que l'architecture cible n'a pas, et un nouvel usage légitime demande d'éditer une liste.
- Tout consommateur de `minos-storage` reçoit le pilote JDBC et Jackson dans son graphe de dépendances. PostgreSQL n'est donc jamais présenté comme absent du classpath local, et l'effet sur l'API embarquée, la taille, l'inventaire des composants (SBOM) et les avis tiers est inventorié.
- Les coordonnées Maven du stockage changent : les consommateurs sont vérifiés avant suppression et la migration est documentée.
- `FileFingerprint.requireSha256` et `IndexingRun.portable` sont publiques. Ces règles de format sur disque, partagées entre un port et ses adaptateurs, sont exposées plutôt que copiées, et leur Javadoc le dit.

### Risks

- Entre les packages de stockage, la frontière est tenue par un garde et des tests, pas par Maven.
- La lecture des sources et celle du bytecode ne voient pas exactement les mêmes usages : un appel chaîné n'apparaît que dans le bytecode, un argument générique que dans les sources. Les deux vues sont donc tenues.
- Le contrôle de propriété lit la déclaration `package` des sources. Une ressource placée sous un chemin de package suit sa classe par convention, sans contrôle.
- Le contrôle des lancements de processus est lexical : il ne suit pas un `Runtime` obtenu par un appel de méthode intermédiaire.

### Réversibilité

Séparer de nouveau les backends ou déplacer un package ne touche aucune donnée persistée, mais casse des coordonnées Maven, des chemins lus par les gates et parfois des noms publics. Le coût croît avec le nombre de consommateurs. Un ADR qui remplace le point concerné est nécessaire. Revenir sur la déclaration stricte (§ 6) se limite à retirer la règle. Il n'y a pas de point de non-retour.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/architecture/check-module-boundaries.py` et ses auto-tests `scripts/architecture/test_check_module_boundaries*.py` (job `invariants`). [`quality-gates.md`](../../developer/quality-gates.md) décrit chaque règle :
  - dépendances : A2 (POM, portées, familles, sources), A10 (types exportés de `minos-runtime-local`), A11 (types du moteur nommés par une surface ou un module de contrat), A13 (couples d'adaptateurs), A17 (politique lue sans copie) ;
  - packages : A3 (un seul module), A7 (modules du reactor), A8 (aucun cycle), A14 (racines), A15 (types publics nommés) ;
  - primitives d'entrée-sortie du moteur (`com.minos.io` ne nomme aucun type MINOS hors du package et d'une liste fermée) et JGit (déclaré par le POM de `minos-integration-git` seul, nommé en production par ce seul module) ;
  - A9 (`05-vue-blocs.md` égal au code), A12 (aucun lancement de processus), A16 (chargeur explicite), isolation des packages de stockage et du backend PostgreSQL, mise à jour de `module-dependencies.md`, mesure du code concret du moteur.
- Dans les listes d'A8 et d'A10 à A15, une entrée morte fait aussi échouer le garde.
- `ModuleArchitectureTest` (`minos-app`, jobs `Verify`) vérifie sur le bytecode la propriété des packages, les familles de modules, les surfaces sans arête entre elles, les dépendances déclarées (`everyModuleOnlyUsesItsAllowedModules`), les types du moteur listés (`surfacesUseOnlyListedEngineTypes`, appels chaînés compris) et l'isolation des backends de stockage.
- `LocalCompositionLoadsNoPostgresqlClassTest` : le mode local ne charge aucune classe du backend PostgreSQL.
- `ARCH-0068-modules-dependances-et-propriete-des-packages.rules.ts`, lancée par `archgate check`, hors CI : `governed-modules-match-reactor` (A7), `one-package-one-module` (A3), `package-roots-owned-by-module` (A14) et `allowed-dependency-tables-identical` (A17) sont les seconds exécutants du garde et lisent ses tables.

### Manual Enforcement

- Un module nouveau protège un invariant réel.
- Toute arête et toute ligne ajoutées à la politique ou à une liste fermée citent une raison qui tient.
- `minos-storage` ne contient ni classe de production dans `com.minos.storage`, ni second bootstrap, et le mode local s'utilise sans PostgreSQL.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Entrées des listes A11, A12 et A13 | une entrée ajoutée | à chaque PR | relecteur de la PR | refuser, ou exiger la raison écrite |
| Code concret de `minos-engine`, affiché par le garde | aucun plafond | non datée | propriétaire | réexaminer l'emplacement si une cartographie le justifie |
| Emplacement de `hosted` | une cartographie montre un meilleur module | non datée | propriétaire | écrire l'ADR qui remplace le point du § 3 |

## References

- Changements OpenSpec : `fusionner-les-adaptateurs-de-stockage` et `extraire-le-codec-commun-du-stockage` (§ 4), `extraire-le-port-d-acl-de-plateforme`, `injecter-le-staging-du-cycle-scip` et `reclasser-minos-nexus-en-module-de-contrat` (§ 2), `descendre-le-noyau-transverse` (§ 3), `cloturer-les-frontieres-du-moteur-et-du-stockage` (§ 5), `figer-la-dette-de-frontieres-par-des-cliquets`, `rendre-les-cliquets-d-architecture-etanches` et `donner-une-source-unique-aux-tables-du-garde-de-frontieres` (§ 6).
- Constat : [`code-audit-constats.md`](../../developer/quality/code-audit-constats.md), MINOS-AUD-H08.
- Vues arc42 : [section 5](../arc42/05-vue-blocs.md).
- Plan : [chantier stockage et frontières hexagonales](../../project/roadmap/storage-hexagonal-2026-10/README.md) ; ruptures : [`java-api.md`](../../user/java-api.md).
- Mise en œuvre et mesures datées : fiches [ARCH-0068](../../project/history/adr/mise-en-oeuvre/ARCH-0068.md) (détail des règles) et [ARCH-0058](../../project/history/adr/mise-en-oeuvre/ARCH-0058.md).
- Historique : [`ARCHI-SUIVI.md`](../../project/audits/archive/2026-09/ARCHI-SUIVI.md) (repli des packages, classe par classe), [baseline de M15](../../project/history/milestones/m15/M15_S1_BASELINE.md).
- Remplace : [ADR 0022](../../project/history/adr/0022-maven-reactor-and-module-boundaries.md) (reactor et direction), [ADR 0044](../../project/history/adr/0044-un-package-un-module.md) (un package, un module), [ADR 0055](../../project/history/adr/0055-unifier-les-adaptateurs-de-stockage.md) (stockage), [ADR 0062](../../project/history/adr/0062-confirmer-l-adr-0044-et-geler-les-racines-de-packages.md) (emplacements et cliquets), [ARCH-0058](../../project/history/adr/ARCH-0058-declarer-les-usages-de-modules.md) (§ 6).
