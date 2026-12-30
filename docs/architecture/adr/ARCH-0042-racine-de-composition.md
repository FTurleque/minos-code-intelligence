---
id: ARCH-0042
title: "Composer l'application dans `minos-bootstrap` et n'exposer aux surfaces que des cas d'usage"
domain: architecture
rules: true
---

# Composer l'application dans `minos-bootstrap` et n'exposer aux surfaces que des cas d'usage

## Context

MINOS est un monolithe modulaire qui tourne sur le poste de l'utilisateur, avec un plugin IntelliJ externe. Son architecture est hexagonale : les règles du produit sont au centre, et les techniques (fichiers, réseau, formats) sont des adaptateurs branchés sur des ports. `minos-application` porte les cas d'usage et ne devrait connaître aucun adaptateur. Il faut donc un autre endroit où choisir et instancier les adaptateurs : la **racine de composition**.

L'audit de septembre 2026 (constat A2) la plaçait dans `minos-app`, l'assemblage final. Le graphe Maven l'interdit : les surfaces ouvrent l'application elles-mêmes, en production comme en test, et `minos-app` dépend d'elles.

```mermaid
flowchart LR
    app[minos-app] --> surfaces["surfaces : cli, api, mcp"]
    surfaces -->|"MinosApplication.open(home)"| application[minos-application]
    surfaces -.->|"cycle refusé par Maven"| app
```

Les dépendances Maven n'empêchent pas non plus un mélange de responsabilités **à l'intérieur** d'un module : une surface qui coordonne elle-même l'indexation, un calcul sémantique lié au client HTTP d'un fournisseur, un provider SCIP qui crée ses magasins de fichiers, des entrées-sorties concrètes au milieu des politiques du moteur.

Enfin, `minos-application` contient elle-même trois familles d'adaptateurs : le client HTTP d'embeddings `OllamaEmbeddingProvider`, l'analyseur de sources Java fondé sur le compilateur du JDK, et `FileProgramGraphProvider`, qui lit un graphe de programme déposé à côté du projet (le « sidecar »). Et sa façade, `MinosApplication`, tient la racine de composition et les ports du moteur : une méthode publique qui les rend donnerait un accès technique au moteur à toute surface.

Trois contraintes valent pour toutes les options : l'ordre d'initialisation et la fermeture du backend en cas d'échec ne changent pas ; les constructeurs publics `LocalMinosApi(Path)`, `LocalMinosMultiRepositoryApi(Path)`, `LocalProviderPlatformApi(Path)` et `MinosMcpTools(Path)` continuent de fonctionner ; le JAR ombré garde la fusion des fichiers `META-INF/services`.

### Critères de décision

1. `minos-application` et les surfaces ne dépendent d'aucun adaptateur, seule la racine en instancie un, et un script le vérifie. Ce critère prime.
2. Les garanties déjà qualifiées (reprise, verrouillage, confinement, publication atomique) et l'API publique ne régressent pas.
3. Un même comportement n'existe qu'une fois, quelle que soit la surface.
4. Une capacité absente se voit : elle ne se désactive jamais en silence.
5. Le coût reste proportionné à un seul langage de graphe de programme et à un seul fournisseur d'embeddings appris.

### Alternatives

Emplacement de la racine, étudié en septembre 2026 ; le détail chiffré est dans la [fiche ARCH-0042](../../project/history/adr/mise-en-oeuvre/ARCH-0042.md) :

| Critère | (a) SPI implémenté dans `minos-app` | (b) Fabrique injectée dans les surfaces | (c) Module `minos-bootstrap` | (d1) (a) et tests déplacés dans `minos-app` |
|---|---|---|---|---|
| Application sans adaptateur | oui | oui | oui | oui |
| Tests des surfaces | 21 classes échouent | environ 40 classes à modifier | inchangés | 21 classes quittent leur module |
| API publique | `new LocalMinosApi(home)` échoue hors de `minos-app` | constructeurs publics à supprimer | inchangée | même rupture que (a) |
| Emplacement voulu par l'audit | respecté | respecté | un niveau plus bas | respecté |

Trois variantes sont aussi écartées : (c′) `minos-bootstrap` appelé sans SPI, qui ferait disparaître `MinosApplication.open` ; (d2) des dépendances `runtime` ou `provided`, qui ne compilent pas ; (d3) le statu quo documenté. Le choix s'inverserait si les surfaces cessaient d'ouvrir l'application elles-mêmes.

Autres options écartées :

- **Refondre toute l'architecture en une fois** (2026-10-05) — le risque de régression sur des garanties qualifiées est trop grand.
- **Copier dans l'application les records Git et les résultats de requête, ou les rendre par une classe finale** (2026-10-26, changement `faire-consommer-git-et-les-resultats-de-requete`, D1) — les copies doublent les modèles, et une classe finale empêche la CLI de différer l'ouverture de `MINOS_HOME`.
- **Déplacer les adaptateurs embarqués dans un ou deux modules** (2026-11-19, changement `cabler-les-adaptateurs-embarques-par-la-racine-de-composition`, D1) — il faudrait descendre trois ports et `DeterministicJson` dans `minos-engine`, porter le reactor à quinze ou seize modules, déplacer les tests et les portées JaCoCo. **Les ranger dans des packages gardés** — mêmes gates cassés, sans frontière plus forte.
- **Une valeur par défaut pour les fabriques du port** (D2) — elle désactiverait une capacité en silence.
- **Déprécier les accesseurs de la façade pendant une version, ou les garder sous une liste fermée** (2026-11-24, changement `retirer-la-racine-de-composition-de-la-facade`) — double travail pour un appelant tiers que rien n'atteste, ou surface publique qui ne se réduit pas. **Laisser les tests ouvrir eux-mêmes le stockage** — ils ne prouveraient plus le câblage réel.

## Decision

**Statut : acceptée (2026-09-27).** Origine : choix de l'option (c) par le propriétaire, constat A2 de l'audit de septembre 2026. Réunit aussi ARCH-0057 (2026-10-05) et ARCH-0087 (2026-11-24, constats AUD-ARC-01 et AUD-ARC-02).

La racine de composition est le seul endroit qui choisit les adaptateurs. Chaque capacité est un cas d'usage de `minos-application`, appelé par toutes les surfaces, et chaque technique passe par un port.

### Racine de composition

1. **Emplacement.** La racine de composition vit dans `minos-bootstrap`. Hors de `minos-app`, c'est le seul module non adaptateur qui connaît une classe concrète d'adaptateur.
2. **Découverte.** `MinosApplication.open(home)` et `Builder.build()` délèguent au port `MinosApplicationComposer`, découvert par `ServiceLoader`. Aucune implémentation : échec immédiat, avec un message qui nomme le module manquant. Plusieurs : refus, jamais un choix arbitraire. Les deux cas échouent avant tout effet sur le `MINOS_HOME`, et aucun message ne contient de chemin.
3. **Dépendances interdites.** `application → adaptateurs`, `adaptateurs → application` et `surfaces → adaptateurs`, dans toutes les portées, `test` compris. Une surface dépend de `minos-bootstrap` en portée `runtime` ou `test`, jamais `compile`.
4. **Code source.** Aucune classe de production de `minos-application`, des surfaces ni de `minos-app` ne nomme une classe d'un module adaptateur. Les surfaces et `minos-app` ne nomment pas non plus un adaptateur embarqué dans `minos-application` (point 15). `minos-app` garde ses dépendances Maven vers les adaptateurs, parce qu'il décide lesquels sont livrés dans le JAR ombré, mais son code passe par des ports.
5. **Aucune exception.** Le script de frontières n'admet pas d'exception, même temporaire : une exception temporaire dans un tel script devient permanente.
6. **Chargeur explicite.** Tout `ServiceLoader.load` du code de production reçoit le chargeur du port, jamais le chargeur de contexte du thread. Deux fournisseurs du backend de stockage demandé font échouer l'ouverture ; plus d'un fournisseur d'identité de chemin rend cette identité indisponible et le lancement local est refusé. Une extension chargée par un autre chargeur n'est pas prise en charge. Le pilote PostgreSQL suit la même règle : le backend appelle celui que le chargeur de MINOS a chargé, sans `DriverManager`.
7. **Documentation.** `docs/user/java-api.md` indique que `minos-bootstrap` est requis au classpath de l'API Java embarquée.

### Cas d'usage partagés

8. **Monolithe conservé.** MINOS garde son monolithe modulaire et son client IntelliJ externe. Aucun microservice, aucun framework serveur et aucune migration vers les modules Java (JPMS) n'est introduit.
9. **Indexation partagée.** La coordination de l'indexation est un cas d'usage applicatif, `ProjectIndexingUseCase`, et la CLI ne fait qu'afficher son résultat. Il garde les garanties de reprise, de verrouillage, d'empreinte et de synchronisation. Une empreinte de référence illisible est déclarée par un diagnostic sans chemin. L'échec de publication d'une empreinte est une erreur de la commande.
10. **SCIP adaptateur.** SCIP reste un adaptateur d'acquisition et de normalisation. Ses magasins de travail (le « staging ») et sa publication passent par des ports injectés : il reçoit le magasin actif et ouvre les autres par `StagingSnapshotStores`. Une dépendance de stockage n'est pas remplacée par une dépendance vers `minos-bootstrap`.
11. **Sémantique séparée du fournisseur.** Le calcul sémantique ne dépend pas des appels à Ollama. Le port et les modèles restent du côté du cœur et des cas d'usage ; les points 15 à 18 fixent l'adaptateur HTTP et sa construction.
12. **Entrées-sorties du moteur.** Le mélange entre politiques et mécanismes d'entrée-sortie de `minos-engine` se réduit par étapes, après une cartographie. Les modules ne se multiplient pas mécaniquement, les contrats existants ne sont pas cassés, les primitives durcies ne sont pas dispersées. Une extraction qui demande une nouvelle frontière explicite son graphe et sa compatibilité avant le code.
13. **Cas d'usage par capacité.** L'API Java, la CLI, le MCP et NEXUS consomment les résultats des cas d'usage, et les contrats publics sont conservés.
    - Une surface n'appelle pas un port du moteur, et la façade `MinosApplication` n'en rend aucun (point 20).
    - Un record de lecture que rend un port applicatif est un résultat de cas d'usage, même s'il est défini dans `minos-engine` (décision D4 = a du 2026-10-26). `SymbolResult`, `UsageResult` et `RelationshipResult` sont ainsi publiés aux surfaces, et aucune signature de l'API Java ne les nomme. L'usage par une surface de tout autre type du moteur est une dette, tenue par [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 6.3.
    - Les faits Git sont des records sans entrée-sortie de `minos-domain`, partagés plutôt que copiés.
    - Le MCP n'appelle ni la liste ni l'installation des runtimes de providers.
    - Scinder `minos-api` en deux artefacts reste une option à évaluer, que cette décision ne ratifie pas.
14. **Frontières gardées.** Les gardes existants protègent ces frontières et se complètent au niveau des packages et des classes si nécessaire. Aucun cycle de packages n'est admis, plugin IntelliJ compris. ArchUnit est un moyen possible, jamais une dépendance de production.

Chaque étape conserve le comportement, reste réversible et se valide avant la suivante. Restent invariants : le refus de `remote index` sur du code non fiable sans confinement ([SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)), le MCP en lecture seule, les limites de ressources, les contrôles d'entrées-sorties privées, les résultats partiels et l'isolation des secrets.

### Adaptateurs embarqués

15. **Restent à leur place, câblés par la racine.** Les adaptateurs embarqués gardent leur chemin dans `minos-application`. `minos-bootstrap` seul les instancie, par trois fabriques du port `MinosApplicationComposer` :
    - `embeddingProvider(EmbeddingProviderSettings)` rend le fournisseur appris pour des réglages déjà lus et validés par l'application. Le résultat est vide quand la racine ne fournit pas l'identifiant demandé ; l'application refuse alors le réglage (« unsupported semantic provider »), sans repli.
    - `programGraphProviders(ProjectFingerprintSnapshotStore)` rend la liste de production des fournisseurs du graphe de programme, fournisseur de relations compris.
    - `completeProgramGraphProviders(List<ProgramGraphProvider>)` complète une liste : l'analyseur Java s'ajoute à côté du fournisseur de relations quand aucun analyseur Java n'est donné, et le lecteur de sidecar quand il manque. Les fournisseurs reçus gardent leur ordre et passent en premier. L'assembleur refuse une liste vide avant de demander la complétion.
16. **Fabriques abstraites**, sans valeur par défaut.
17. **Deux listes fermées**, qui ne font que rétrécir, tiennent la frontière. Elles sont des sections de `scripts/architecture/module-boundaries.json`, lues par la règle A19 du garde :
    - `infrastructureApiUsers` (table `INFRASTRUCTURE_API_USERS`) liste les fichiers de `minos-application` qui nomment `java.net.HttpURLConnection` ou un type de `java.net.http`, `javax.tools` ou `com.sun.source` ;
    - `embeddedAdapterClasses` (table `EMBEDDED_ADAPTER_CLASSES`) liste les classes d'adaptateur embarquées avec leur justification. Aucune autre source de production de `minos-application` ne les nomme ;
    - la première liste est incluse dans la seconde, par le nom simple des classes. Une entrée ne quitte la seconde qu'après que sa classe a cessé de nommer l'API ou a quitté `minos-application`.
18. **Cible conditionnelle.** Le déplacement dans un ou deux modules adaptateurs s'ouvre par un changement dédié quand arrive un second langage de graphe de programme ou un second fournisseur appris.

### Façade réduite

19. Les cas d'usage reçoivent leurs collaborateurs (`Dependencies`) et non l'application. La façade `MinosApplication` expose les cas d'usage, construits à la première demande.
20. `MinosApplication` ne déclare aucune méthode publique d'instance qui rend un type de `minos-engine` ou `MinosApplicationComposer`. Sa racine de composition et ses ports sont privés au package `com.minos.application`, et la façade seule les lit. Retirer ces accesseurs rompt une classe interne, sans période de dépréciation, et `docs/user/java-api.md` documente la rupture.
21. Les tests des autres modules lisent un port d'une application ouverte par `MinosApplicationTestAccess`. C'est la seule classe du `test-jar` de `minos-application`, admis en portée `test` seulement. Aucun jar livré ne la contient.

Périmètre : tous les modules du reactor et, pour les cycles de packages, `minos-intellij`. Hors périmètre : la direction des dépendances, la propriété des packages et le stockage ([ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md)) ; le port de lecture des snapshots ([ARCH-0056](ARCH-0056-ports-de-lecture-des-snapshots.md)) ; l'API Java versionnée `com.minos.api` et les paramètres du `Builder` de la façade ; les signatures des services que la façade rend, tenues chez leurs consommateurs par ARCH-0068 § 6.

### Architecture et migration

```mermaid
flowchart TB
    app["minos-app : assemblage livré"] --> surfaces["surfaces : cli, api, mcp, explorer"]
    app --> bootstrap
    surfaces -->|compile| application["minos-application : cas d'usage et ports"]
    surfaces -.->|"runtime ou test"| bootstrap["minos-bootstrap : racine de composition"]
    bootstrap --> application
    bootstrap --> adapters["adaptateurs : runtime-local, storage, provider-scip, integration-git"]
    application -.->|ServiceLoader| bootstrap
```

La migration déplace les ports dans `minos-engine`, puis le câblage dans `minos-bootstrap`, et n'active le script de frontières qu'une fois toutes les arêtes interdites retirées. Elle ne touche aucune donnée persistée et n'impose aucune coexistence de versions.

## Do's and Don'ts

### Do

- Placer tout nouveau câblage d'adaptateur dans `minos-bootstrap`, et demander à `MinosApplicationComposer` tout adaptateur embarqué.
- Faire passer un besoin d'adaptateur par un port de `minos-engine` ou de `minos-application`, et donner à un adaptateur ses magasins par un port du moteur.
- Écrire un comportement commun à plusieurs surfaces dans un cas d'usage de `minos-application`, testable sans la CLI.
- Lire et valider les réglages dans `minos-application` avant d'appeler une fabrique du port.
- Échouer vite quand la racine de composition manque ou existe en double, et passer un chargeur explicite à tout `ServiceLoader.load` de `src/main`.
- Cartographier les primitives d'entrée-sortie et leurs consommateurs avant d'en déplacer une.
- Relire les méthodes `default` d'une interface avant de l'ajouter à `FACADE_SUPERTYPES`.
- Couvrir le JAR livré par un test de contrat de packaging.
- Garder une façade temporaire quand un consommateur public dépend de l'ancien contrat.
- Retirer des deux listes du point 17 toute entrée qui ne correspond plus aux sources.

### Don't

- Ne pas introduire de dépendance `application → adaptateurs`, `adaptateurs → application` ni `surfaces → adaptateurs`, ni d'exception dans le script de frontières.
- Ne pas coordonner une indexation, une reprise ou une promotion dans une surface, ni lui exposer un port du moteur.
- Ne pas ajouter de `module-info.java` à un module du reactor, ni ArchUnit en dépendance de production.
- Ne pas excuser un cycle de packages par une entrée dans `KNOWN_PACKAGE_CYCLES`, ni inscrire d'entrée dans `MINOS_APPLICATION_ENGINE_ACCESSORS`.
- Ne pas instancier une classe d'`EMBEDDED_ADAPTER_CLASSES` dans une autre source de production de `minos-application`.
- Ne pas nommer une API d'infrastructure surveillée dans un nouveau fichier de `minos-application` sans l'inscrire dans la table, avec la décision qui le justifie.
- Ne pas donner de valeur par défaut aux fabriques du port.
- Ne pas déclarer le `test-jar` de `minos-application` hors de la portée `test`, ni y publier une autre classe ou une déclaration de service.

## Consequences

### Positive

- Les frontières hexagonales sont vérifiées par un script et par un test sur le bytecode, adaptateurs embarqués compris.
- La CLI, l'API Java et le MCP donnent le même résultat, parce qu'ils appellent le même code, testable sans la CLI.
- Un adaptateur se remplace sans recompiler l'application, et un provider SCIP se teste avec des doubles de ses ports.

### Negative

- L'absence de la racine de composition se découvre à l'exécution, pas à la compilation.
- Des adaptateurs restent dans un module applicatif : leur emplacement ne dit pas leur rôle, la liste du garde le dit.
- Des classes internes changent de façon incompatible (`ProgramGraphService`, `MinosApplicationComposer`, accesseurs de `MinosApplication`, port `GitIntelligence`). `docs/user/java-api.md` donne les remplacements.
- La réduction des entrées-sorties du moteur passe par plusieurs étapes et peut garder des façades temporaires. Aucun gain de performance n'est démontré.

### Risks

- `RemoteIndexingRuntime` transporte le verdict « bac à sable qualifié » sous forme de booléen. Un runtime qui rendrait `true` à tort passerait le refus anticipé de `remote index`. Seuls des points d'injection non publics le permettent, le JAR de production sonde l'hôte réel, et le worker isolé refuse de toute façon un bac à sable non qualifié.
- Le script ne contrôle que les dépendances directes des POM et l'état courant des sources. Quelques écritures lui échappent : une méthode héritée d'une interface de `FACADE_SUPERTYPES`, un type hérité nommé sans import, un identificateur qui contient un caractère ignoré par le compilateur, un type nommé dans une annotation. `FileProgramGraphProvider` ne nomme aucune API surveillée : seule la revue protège son entrée.
- Une arête implicite `minos-engine` → `minos-runtime-local` subsiste par SPI, pour l'identité de chemin.
- Déplacer une primitive d'entrée-sortie peut affaiblir une garantie de sécurité. La cartographie préalable et `scripts/architecture/check-private-io.py` réduisent ce risque ; une rupture inévitable demande un nouvel ADR avant le code.
- Une implémentation tierce du port doit fournir les trois fabriques.
- Les tests des surfaces voient encore des types d'adaptateurs par transitivité, ce qui est admis.
- La distribution `jpackage` n'est couverte que par transitivité : elle empaquette le JAR ombré testé, et aucun test n'exécute son runtime.

### Réversibilité

Aucune étape n'a de donnée à restaurer ni de point de non-retour. Rapatrier le câblage dans `minos-application` rétablirait les dépendances que le gate refuse ; abandonner les cas d'usage partagés remettrait la coordination dans les surfaces ; tout accesseur de façade rendu public deviendrait un contrat à retirer de nouveau. Chacun de ces retours demande un ADR qui remplace celui-ci. Déplacer les adaptateurs embarqués dans un module reste prévu par le point 18.

## Compliance and Enforcement

### Automated Enforcement

`scripts/architecture/check-module-boundaries.py` (job `invariants`), avec ses auto-tests `scripts/architecture/test_check_module_boundaries*.py` :

- **A2** : politique hexagonale des POM et des sources. **A8** : aucun cycle de packages. **A16** : chargeur explicite.
- **A11** : aucun type de `minos-engine` ni `MinosApplicationComposer` dans une signature publique de la façade (retour, paramètre, champ, déclaration, `throws`, bornes de type), aucun type imbriqué public autre que `Builder`, aucune clause `extends`, seules les interfaces de `FACADE_SUPERTYPES`, aucun type du moteur hors liste dans une surface. Un en-tête public que le garde ne sait pas lire le fait échouer.
- **A19** : les deux listes d'adaptateurs embarqués, leur inclusion, les imports par joker des API surveillées.
- **Test-jar** : `check_application_test_jar_scope` et `check_application_test_jar_content`.

Tests lancés par `./mvnw verify` :

- `minos-app` : `ModuleArchitectureTest` (dépendances sur le bytecode, `onlyTheFacadeReadsItsPorts`), `ShadedJarCompositionRootIT` (JAR ombré), `A2CompositionCharacterizationTest` (ordre d'initialisation), `ApplicationTestAccessPackagingIT`.
- `minos-application` : `MinosApplicationComposersTest` (zéro ou plusieurs racines), `ProgramGraphProviderAssemblyTest`, `LearnedEmbeddingProviderSettingsTest`, `MinosApplicationTestAccessTest`.
- `minos-bootstrap` : `LocalRemoteIndexingRuntimeInjectionTest` (le runtime de production sonde l'hôte réel), `ProgramGraphProviderCompositionTest`, `DefaultMinosApplicationComposerTest`.

Autres contrôles :

- Les gates `check-semantic-retrieval-consistency.py`, `check-p0-p2.py`, `check-advanced-provider-consistency.py` et `check-java-ast-provider-consistency.py` exigent l'instanciation dans `DefaultMinosApplicationComposer.java`.
- Règle Archgate `no-jpms-module-descriptor` (`ARCH-0042-racine-de-composition.rules.ts`) : refuse tout `module-info.java` d'un module du reactor (point 8). Elle se lance par `archgate check`, hors CI, et aucun gate Python ne fait ce contrôle.

### Manual Enforcement

- Un nouveau câblage vit dans `minos-bootstrap`, un nouveau port n'expose aucun type d'adaptateur, et un nouveau cas d'usage ne laisse aucune coordination dans la surface qui l'appelle.
- Une nouvelle classe d'adaptateur dans `minos-application` passe par la liste du garde avec sa justification, ou va dans un module adaptateur. Le retrait de l'entrée `FileProgramGraphProvider` correspond à un vrai départ de la classe.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Exceptions dans le script de frontières | une seule | à chaque PR | relecteur de la PR | refuser l'exception et passer par un port |
| Surfaces qui ouvrent elles-mêmes l'application | aucune | non datée | propriétaire | réexaminer l'emplacement dans `minos-app` |
| Second langage de graphe de programme ou second fournisseur appris | un seul | à son arrivée | propriétaire | ouvrir le changement du point 18 |

### Écarts constatés

Relevés au 2026-12-30 ; la décision reste celle ci-dessus.

- **Point 12, partiel.** Le lancement d'`icacls` a quitté le moteur, mais les autres mécanismes concrets y restent, par exemple `minos-engine/src/main/java/com/minos/io/PrivateLocalStorage.java` et `DurableAtomicFile.java`. La cartographie de `com.minos.io`, relevée le 2026-12-30, est faite ([dossier `stockage-prive-et-secrets`](../diagrams/capacites/stockage-prive-et-secrets.md)) et ne montre aucun déplacement utile à ce jour : plusieurs modules partagent ces primitives, et un module ne se crée pas pour reproduire un package (ARCH-0068, § 1). À réexaminer si un consommateur de ces primitives ne doit pas dépendre du moteur (tâche SH-08, `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md`).
- **Point 13, option ouverte.** Relevé le 2026-12-30 : les surfaces et `minos-nexus` ne nomment du moteur que les types de la liste fermée d'A11, chacun avec sa raison, et la façade n'en rend aucun. L'option de scinder `minos-api` en deux artefacts est évaluée, et aucun besoin n'est relevé : dans le reactor, seul `minos-app` dépend de `minos-api`, et aucun module n'est publié dans un dépôt Maven. Hors de leur package, les interfaces publiques nomment seulement `UsageException` et `Preconditions` (`minos-domain`), et `DocumentSearchService` (`minos-application`) pour deux bornes. L'option reste ouverte. À réexaminer si les modules sont publiés dans un dépôt Maven (tâche SH-09, `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md`).

## References

- Changements OpenSpec : `decouvrir-les-fournisseurs-par-chargeur-explicite` (point 6), `unifier-l-orchestration-d-indexation` (point 9), `injecter-le-staging-du-cycle-scip` (point 10), `faire-consommer-l-indexation-aux-surfaces` et `faire-consommer-git-et-les-resultats-de-requete` (point 13), `casser-les-cycles-de-packages` (point 14), `cabler-les-adaptateurs-embarques-par-la-racine-de-composition` (points 15 à 18), `injecter-les-collaborateurs-des-cas-d-usage` et `injecter-les-ports-des-operations-locales` (point 19), `retirer-la-racine-de-composition-de-la-facade` et `tenir-le-contrat-de-la-facade-par-le-garde` (points 20 et 21).
- Vues arc42 : [section 5](../arc42/05-vue-blocs.md) ; [dépendances entre modules](../diagrams/module-dependencies.md).
- Audit : [`AUDIT-2026-09.md`](../../project/audits/archive/2026-09/AUDIT-2026-09.md) (constat A2) ; plan : [tâches SH-05 à SH-12](../../project/roadmap/storage-hexagonal-2026-10/README.md).
- Mise en œuvre et mesures datées : fiches [ARCH-0042](../../project/history/adr/mise-en-oeuvre/ARCH-0042.md), [ARCH-0057](../../project/history/adr/mise-en-oeuvre/ARCH-0057.md), [ARCH-0087](../../project/history/adr/mise-en-oeuvre/ARCH-0087.md).
- Lectures : [Cockburn, Ports and Adapters](https://alistair.cockburn.us/hexagonal-architecture) ; [ArchUnit](https://www.archunit.org/userguide/html/000_Index.html).
- Remplace : [ARCH-0057](../../project/history/adr/ARCH-0057-finaliser-les-frontieres-hexagonales.md) (points 8 à 14), [ARCH-0087](../../project/history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) (points 15 à 21).
