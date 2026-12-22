---
id: ARCH-0042
title: "Câbler les adaptateurs dans une racine de composition dédiée, `minos-bootstrap`"
domain: architecture
rules: false
---

# Câbler les adaptateurs dans une racine de composition dédiée, `minos-bootstrap`

## Context

`minos-application` porte les cas d'usage. L'architecture hexagonale demande qu'elle n'expose que des ports et ne connaisse aucun adaptateur (stockage, exécution locale, provider SCIP, Git). Il faut donc un autre endroit où choisir et instancier les adaptateurs : la racine de composition. L'audit de septembre 2026 (constat A2) la plaçait dans `minos-app`, l'assemblage final.

Le graphe Maven l'interdit. Les surfaces ouvrent l'application elles-mêmes, en production comme en test, et `minos-app` dépend d'elles :

```mermaid
flowchart LR
    app[minos-app] --> surfaces["surfaces : cli, api, mcp"]
    surfaces -->|"MinosApplication.open(home)"| application[minos-application]
    surfaces -.->|"cycle refusé par Maven"| app
```

Tout ce que les surfaces doivent atteindre, même en portée `test`, ne peut donc pas vivre dans `minos-app`.

Trois contraintes valent pour toutes les options :

- l'ordre d'initialisation de l'application et la fermeture du backend en cas d'échec ne changent pas ;
- les constructeurs publics `LocalMinosApi(Path)`, `LocalMinosMultiRepositoryApi(Path)`, `LocalProviderPlatformApi(Path)` et `MinosMcpTools(Path)` continuent de fonctionner ;
- le JAR ombré garde la fusion des fichiers `META-INF/services`, dont dépend le backend PostgreSQL.

### Critères de décision

1. `minos-application` ne dépend d'aucun adaptateur, et un script le vérifie. Ce critère prime.
2. L'API publique et les tests des surfaces ne sont pas cassés.
3. L'ordre d'initialisation est préservé par déplacement du code, sans réécriture.
4. Le câblage n'existe qu'à un endroit.

### Alternatives

Étudiées en septembre 2026 ; le détail chiffré est dans la [fiche de mise en œuvre](../../project/history/adr/mise-en-oeuvre/ARCH-0042.md).

| Critère | (a) SPI implémenté dans `minos-app` | (b) Fabrique injectée dans les surfaces | (c) Module `minos-bootstrap` | (d1) (a) et tests déplacés dans `minos-app` |
|---|---|---|---|---|
| Application sans adaptateur | oui | oui | oui | oui |
| Tests des surfaces | 21 classes échouent | environ 40 classes à modifier | inchangés | 21 classes quittent leur module |
| API publique | `new LocalMinosApi(home)` échoue hors de `minos-app` | constructeurs publics à supprimer | inchangée | même rupture que (a) |
| Emplacement voulu par l'audit | respecté | respecté | un niveau plus bas | respecté |

Trois variantes sont aussi écartées :

- **(c′) `minos-bootstrap` appelé explicitement, sans SPI** : `MinosApplication.open` disparaîtrait de l'API de `minos-application`.
- **(d2) câblage dans `minos-application` avec des dépendances `runtime` ou `provided`** : l'assembleur instancie les classes, donc le module ne compile pas.
- **(d3) statu quo documenté** : l'application resterait la racine de composition.

Le choix s'inverserait si les surfaces cessaient d'ouvrir l'application elles-mêmes.

## Decision

**Statut : acceptée (2026-09-27).** Origine : choix de l'option (c) par le propriétaire, constat A2 de l'audit de septembre 2026.

L'option (c) est la seule qui réduit l'application à ses ports sans toucher à l'API publique ni aux tests des surfaces.

1. **Emplacement.** La racine de composition vit dans `minos-bootstrap`. Hors de `minos-app`, c'est le seul module non adaptateur qui connaît une classe concrète d'adaptateur.
2. **Découverte.** `MinosApplication.open(home)` et `Builder.build()` délèguent au port `MinosApplicationComposer`, découvert par `ServiceLoader`. Aucune implémentation : échec immédiat, avec un message qui nomme le module manquant. Plusieurs : refus, jamais un choix arbitraire. Les deux cas échouent avant tout effet sur le `MINOS_HOME`, et aucun message ne contient de chemin.
3. **Dépendances interdites.** `application → adaptateurs`, `adaptateurs → application` et `surfaces → adaptateurs`, dans toutes les portées, `test` compris. Une surface dépend de `minos-bootstrap` en portée `runtime` ou `test`, jamais `compile`.
4. **Code source.** Aucune classe de production de `minos-application`, des surfaces ni de `minos-app` ne nomme une classe d'adaptateur. `minos-app` garde ses dépendances Maven vers les adaptateurs, parce qu'il décide lesquels sont livrés dans le JAR ombré, mais son code passe par des ports.
5. **Aucune exception.** Le script de frontières n'admet pas d'exception, même temporaire : une exception temporaire dans un tel script devient permanente.
6. **Chargeur explicite.** Tout `ServiceLoader.load` du code de production reçoit le chargeur du port, jamais le chargeur de contexte du thread. Deux fournisseurs du backend de stockage demandé font échouer l'ouverture ; plus d'un fournisseur d'identité de chemin rend cette identité indisponible et le lancement local est refusé. Une extension chargée par un autre chargeur n'est pas prise en charge.
7. **Documentation.** `docs/user/java-api.md` indique que `minos-bootstrap` est requis au classpath de l'API Java embarquée.

Périmètre : tous les modules du reactor. Hors périmètre : le plugin `minos-intellij`, client externe ; les adaptateurs que l'application embarque, réglés par [ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md).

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

- Placer tout nouveau câblage d'adaptateur dans `minos-bootstrap`.
- Faire passer un besoin d'adaptateur par un port de `minos-engine` ou de `minos-application`, implémenté derrière la composition.
- Échouer vite quand la racine de composition manque ou existe en double, sans chemin dans le message.
- Passer un chargeur explicite à tout `ServiceLoader.load` de `src/main`.
- Couvrir le JAR livré par un test de contrat de packaging.

### Don't

- Ne pas introduire de dépendance `application → adaptateurs`, `adaptateurs → application` ni `surfaces → adaptateurs`, dans aucune portée.
- Ne pas faire dépendre une surface de `minos-bootstrap` en portée `compile`.
- Ne nommer aucune classe d'adaptateur dans le code de production de `minos-application`, des surfaces ou de `minos-app`.
- N'inscrire aucune exception dans le script de frontières.

## Consequences

### Positive

- Les frontières hexagonales sont vérifiées par un script et par un test sur le bytecode.
- Un adaptateur se remplace sans recompiler l'application.
- L'API publique et les tests des surfaces restent inchangés.

### Negative

- Le reactor compte un module de plus.
- L'absence de la racine de composition se découvre à l'exécution, pas à la compilation.
- La racine n'est pas à l'emplacement demandé par l'audit, à cause du graphe Maven.
- `MinosApplication.gitIntelligence()` rend le port `GitIntelligence` au lieu de la classe concrète : rupture pour un appelant de `minos-application`.

### Risks

- `RemoteIndexingRuntime` transporte le verdict « bac à sable qualifié » sous forme de booléen. Un runtime qui rendrait `true` à tort passerait le refus anticipé de `remote index`. Seuls des points d'injection non publics le permettent, le JAR de production sonde l'hôte réel, et le worker isolé refuse de toute façon un bac à sable non qualifié.
- Le script ne contrôle que les dépendances directes des POM et les sources de production. Les tests des surfaces voient encore des types d'adaptateurs par transitivité, ce qui est admis.
- Une arête implicite `minos-engine` → `minos-runtime-local` subsiste par SPI, pour l'identité de chemin. L'injecter depuis la composition changerait le constructeur public d'`IndexingExecutionRequest`.
- La distribution `jpackage` n'est couverte que par transitivité : elle empaquette le JAR ombré testé, et aucun test n'exécute son runtime.

### Réversibilité

Le retour arrière consiste à rapatrier le câblage dans `minos-application`, donc à rétablir les dépendances que le gate refuse. Il n'y a ni donnée à restaurer ni point de non-retour, mais les tests d'application déplacés devraient suivre le câblage. Un ADR qui remplace celui-ci est nécessaire.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/architecture/check-module-boundaries.py` (job `invariants`) : politique hexagonale des POM (A2), contrôle des sources et chargeur explicite (A16). Auto-tests : `scripts/architecture/test_check_module_boundaries.py` et les fichiers de même préfixe.
- `ModuleArchitectureTest` (`minos-app`) : `applicationOnlyKnowsPorts`, `surfacesDoNotCompileAgainstTheCompositionRootOrAdapters`, `adaptersDoNotReachBackIntoUpperLayers`.
- `MinosApplicationComposersTest` (`minos-application`) : zéro ou plusieurs racines de composition.
- `ShadedJarCompositionRootIT` (`minos-app`) : contrat du JAR ombré.
- `A2CompositionCharacterizationTest` (`minos-app`) : ordre d'initialisation.
- `LocalRemoteIndexingRuntimeInjectionTest` (`minos-bootstrap`) : le runtime de production sonde l'hôte réel.

### Manual Enforcement

- Un nouveau câblage d'adaptateur vit dans `minos-bootstrap`, et un nouveau port n'expose aucun type d'adaptateur.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Exceptions dans le script de frontières | une seule | à chaque PR | relecteur de la PR | refuser l'exception et passer par un port |
| Surfaces qui ouvrent elles-mêmes l'application | aucune | non datée | propriétaire | réexaminer l'emplacement dans `minos-app` |

## References

- Changements OpenSpec : `decouvrir-les-fournisseurs-par-chargeur-explicite` (point 6), `cabler-les-adaptateurs-embarques-par-la-racine-de-composition`.
- Vues arc42 : [section 5](../arc42/05-vue-blocs.md) ; [dépendances entre modules](../diagrams/module-dependencies.md).
- Audit : [`AUDIT-2026-09.md`](../../project/audits/archive/2026-09/AUDIT-2026-09.md) (constat A2).
- Mise en œuvre, options détaillées et arbitrages : [fiche ARCH-0042](../../project/history/adr/mise-en-oeuvre/ARCH-0042.md).
- Décisions liées : [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) (modules et packages), [ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) (adaptateurs embarqués et façade).
