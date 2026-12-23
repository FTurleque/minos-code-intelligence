---
id: ARCH-0057
title: "Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés"
domain: architecture
rules: false
---

# Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés

> **Archivé le 2026-12-23** : Superseded by [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) (points 8 à 14), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-10-05
- **Remplacé par** : [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md), points 8 à 14

## Context

MINOS est un monolithe modulaire qui tourne sur le poste de l'utilisateur, avec un plugin IntelliJ externe. Son architecture est hexagonale : les règles du produit sont au centre, et les techniques (fichiers, réseau, formats) sont des adaptateurs branchés sur des ports.

Les dépendances Maven tiennent déjà une partie de ces frontières ([ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md), [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md)). Elles n'empêchent pas un mélange de responsabilités **à l'intérieur** d'un module. Quatre mélanges sont visés :

- une surface qui coordonne elle-même l'indexation ;
- un calcul sémantique lié au client HTTP d'un fournisseur ;
- un provider SCIP qui crée ses magasins de fichiers ;
- des mécanismes d'entrée-sortie concrets au milieu des politiques du moteur.

### Critères de décision

1. Les garanties déjà qualifiées (reprise, verrouillage, confinement, publication atomique) ne régressent pas. Ce critère prime.
2. Un même comportement n'existe qu'une fois, quelle que soit la surface.
3. Les contrats publics restent stables.
4. Une frontière se vérifie par un garde, pas par une convention.

### Alternatives

- **Refondre toute l'architecture en une fois** — écarté le 2026-10-05, avec la décision : le risque de régression sur des garanties qualifiées est trop grand.
- **Copier dans l'application les records Git et les résultats de requête, ou les rendre par une classe finale** — écarté le 2026-10-26 (changement `faire-consommer-git-et-les-resultats-de-requete`, D1) : les copies doublent les modèles, et une classe finale empêche la CLI de différer l'ouverture de `MINOS_HOME`.

## Decision

**Statut : acceptée (2026-10-05).** Origine : chantier de consolidation du stockage et des frontières hexagonales.

Chaque capacité est un cas d'usage de `minos-application`, appelé par toutes les surfaces, et chaque technique passe par un port que `minos-bootstrap` alimente.

1. **Monolithe conservé.** MINOS garde son monolithe modulaire, sa racine de composition `minos-bootstrap` et son client IntelliJ externe. Aucun microservice, aucun framework serveur et aucune migration vers les modules Java (JPMS) n'est introduit.
2. **Indexation partagée.** La coordination de l'indexation est un cas d'usage applicatif, `ProjectIndexingUseCase`, et la CLI ne fait qu'afficher son résultat. Il garde les garanties de reprise, de verrouillage, d'empreinte et de synchronisation. Une empreinte de référence illisible est déclarée par un diagnostic sans chemin. L'échec de publication d'une empreinte est une erreur de la commande.
3. **SCIP adaptateur.** SCIP reste un adaptateur d'acquisition et de normalisation. Ses magasins de travail (le « staging ») et sa publication passent par des ports injectés : il reçoit le magasin actif et ouvre les autres par `StagingSnapshotStores`. Une dépendance de stockage n'est pas remplacée par une dépendance vers `minos-bootstrap`.
4. **Sémantique séparée du fournisseur.** Le calcul sémantique ne dépend pas des appels à Ollama. Le port et les modèles restent du côté du cœur et des cas d'usage. L'adaptateur HTTP et sa construction relèvent d'une frontière technique et de `minos-bootstrap`. L'emplacement exact est un choix d'implémentation à justifier, sans module imposé d'avance ; [ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) le fixe.
5. **Entrées-sorties du moteur.** Le mélange entre politiques et mécanismes d'entrée-sortie de `minos-engine` se réduit par étapes, après une cartographie. Les modules ne se multiplient pas mécaniquement, les contrats existants ne sont pas cassés, les primitives durcies ne sont pas dispersées. Une extraction qui demande une nouvelle frontière explicite son graphe et sa compatibilité avant le code.
6. **Cas d'usage par capacité.** L'API Java, la CLI, le MCP et NEXUS consomment les résultats des cas d'usage, et les contrats publics sont conservés.
   - Une surface n'appelle pas un port du moteur. La façade `MinosApplication` n'en rend aucun ([ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) § 2).
   - Un record de lecture que rend un port applicatif est un résultat de cas d'usage, même s'il est défini dans `minos-engine` (décision D4 = a du 2026-10-26). `SymbolResult`, `UsageResult` et `RelationshipResult` sont ainsi publiés aux surfaces, et aucune signature de l'API Java ne les nomme. L'usage par une surface de tout autre type du moteur est une dette, tenue par [ARCH-0058](ARCH-0058-declarer-les-usages-de-modules.md) § 3.
   - Les faits Git sont des records sans entrée-sortie de `minos-domain`, partagés plutôt que copiés.
   - Le MCP n'appelle ni la liste ni l'installation des runtimes de providers.
   - Scinder `minos-api` en deux artefacts reste une option à évaluer, que cette décision ne ratifie pas.
7. **Frontières gardées.** Les gardes existants protègent ces frontières et se complètent au niveau des packages et des classes si nécessaire. Aucun cycle de packages n'est admis, plugin IntelliJ compris. ArchUnit est un moyen possible, jamais une dépendance de production.

Chaque étape conserve le comportement, reste réversible et se valide avant la suivante. Restent invariants : le refus de `remote index` sur du code non fiable sans confinement ([SEC-0070](../../../architecture/adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)), le MCP en lecture seule, les limites de ressources, les contrôles d'entrées-sorties privées, les résultats partiels et l'isolation des secrets.

Périmètre : les modules du reactor et, pour les cycles de packages, `minos-intellij`. Hors périmètre : la réunion des adaptateurs de stockage ([ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4), le port de lecture des snapshots ([ARCH-0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md)).

## Do's and Don'ts

### Do

- Écrire un comportement commun à plusieurs surfaces dans un cas d'usage de `minos-application`, testable sans la CLI.
- Donner à un adaptateur ses magasins par un port du moteur, câblé dans `minos-bootstrap`.
- Cartographier les primitives d'entrée-sortie et leurs consommateurs avant d'en déplacer une.
- Garder une façade temporaire quand un consommateur public dépend de l'ancien contrat.

### Don't

- Ne pas coordonner une indexation, une reprise ou une promotion dans une surface.
- Ne pas ajouter de `module-info.java` à un module du reactor.
- Ne pas créer un module pour chaque package, ni éparpiller les primitives d'entrée-sortie durcies.
- Ne pas ajouter ArchUnit en dépendance de production.
- Ne pas excuser un nouveau cycle de packages par une entrée dans `KNOWN_PACKAGE_CYCLES`.

## Consequences

### Positive

- L'indexation, locale ou distante, se teste et s'appelle sans la CLI.
- La CLI, l'API Java et le MCP donnent le même résultat, parce qu'ils appellent le même code.
- Un provider SCIP se teste avec des doubles de ses ports.

### Negative

- La transition passe par plusieurs étapes et peut garder des façades temporaires.
- Aucun gain de performance n'est démontré.

### Risks

- Déplacer une primitive d'entrée-sortie peut affaiblir une garantie de sécurité. La cartographie préalable et le garde `scripts/architecture/check-private-io.py` réduisent ce risque ; une rupture inévitable demande un nouvel ADR avant le code.

### Réversibilité

Chaque étape s'annule séparément, sans donnée à restaurer, puisqu'aucun format persisté ne change. Abandonner le principe des cas d'usage partagés remettrait la coordination dans les surfaces et demanderait un ADR qui remplace celui-ci. Aucun point de non-retour.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/architecture/check-module-boundaries.py` (job `invariants`) : règle A2 (frontières hexagonales, POM et sources), règle A8 (aucun cycle de packages, `KNOWN_PACKAGE_CYCLES` vide, plugin compris), règle A11 (aucun type du moteur hors liste dans une surface, aucun accesseur public de la façade typé moteur). Auto-tests : `scripts/architecture/test_check_module_boundaries*.py`.
- `ModuleArchitectureTest` (`minos-app`) : dépendances autorisées entre modules, sur le bytecode.
- `ARCH-0057-finaliser-les-frontieres-hexagonales.rules.ts`, règle `no-jpms-module-descriptor` : refuse tout `module-info.java` d'un module du reactor (décision 1). Elle se lance par `archgate check`, hors CI, et aucun gate Python ne fait ce contrôle.

### Manual Enforcement

- Chaque étape conserve le comportement, reste réversible et est validée avant la suivante.
- Un nouveau cas d'usage ne laisse aucune coordination dans la surface qui l'appelle.

### Écarts constatés

Relevés au 2026-12-22 ; la décision reste celle ci-dessus.

- **Point 5, partiel.** Le lancement d'`icacls` a quitté le moteur, mais les autres mécanismes concrets y restent, par exemple `minos-engine/src/main/java/com/minos/io/PrivateLocalStorage.java` et `DurableAtomicFile.java`. La cartographie n'est pas faite (tâche SH-08, `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md:175`).
- **Point 6, partiel.** Les façades de certaines capacités et l'évaluation d'un artefact de contrats pour l'API ne sont pas traitées (tâche SH-09, `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md:198`).

## References

- Changements OpenSpec : `unifier-l-orchestration-d-indexation` (point 2), `injecter-le-staging-du-cycle-scip` (point 3), `faire-consommer-l-indexation-aux-surfaces` et `faire-consommer-git-et-les-resultats-de-requete` (point 6), `casser-les-cycles-de-packages` (point 7).
- Vues arc42 : [section 5](../../../architecture/arc42/05-vue-blocs.md).
- Plan : [tâches SH-05 à SH-12](../../roadmap/storage-hexagonal-2026-10/README.md).
- Mise en œuvre et mesures datées : [fiche ARCH-0057](mise-en-oeuvre/ARCH-0057.md).
- Lectures : [Cockburn, Ports and Adapters](https://alistair.cockburn.us/hexagonal-architecture) ; [ArchUnit](https://www.archunit.org/userguide/html/000_Index.html) ; JetBrains, [services](https://plugins.jetbrains.com/docs/intellij/plugin-services.html) et [threading](https://plugins.jetbrains.com/docs/intellij/threading-model.html) ; [MCP, transports](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports).
