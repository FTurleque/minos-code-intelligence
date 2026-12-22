# Backlog — consolidation storage et frontières hexagonales

Date : 2026-10-05. **Décisions acceptées.** L'avancement de chaque tâche est dans [TASKS.md](TASKS.md) et dans le tableau « Suivi GitHub » ci-dessous.

## Reprendre le chantier

1. Partir de la tête à jour de `main`, seule branche d'intégration. Ouvrir une branche d'implémentation distincte.
2. Lire les ADR [0055](../../history/adr/0055-unifier-les-adaptateurs-de-stockage.md), [0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md), [0057](../../../architecture/adr/ARCH-0057-finaliser-les-frontieres-hexagonales.md), puis [TASKS.md](TASKS.md).
3. Livrées : **SH-02 à SH-07**. Ouvertes : **SH-01, SH-11, SH-12**, et ce qui reste de **SH-08, SH-09, SH-10**.
4. Traiter les tâches ouvertes selon leurs dépendances. SH-11 accompagne chaque PR ; ce n'est pas une permission de différer les tests à la fin.
5. Utiliser [START-WITH-CLAUDE.md](START-WITH-CLAUDE.md). Les issues GitHub servent au suivi quotidien ; ce dossier porte le plan versionné. Synchroniser leurs états dans chaque PR.

## Écart entre main et develop : travaux déjà faits

L'analyse de conversation portait sur `main@730b760`. L'inspection de préparation utilise `develop@c9a339088f81b6b31c65c7ad12bc718be2a98a7b`. La PR de promotion #322 est ouverte lors de la préparation : les changements develop ne sont pas supposés intégrés à main.

| Décision ou constat | État sur develop | Suite |
|---|---|---|
| Bootstrap réutilisable | minos-bootstrap existe, ADR 0042/0045 | Conserver et tester, ne pas recréer |
| Application sans dépendance Maven vers adaptateurs | Déjà contrôlé | Protéger contre les régressions |
| Ports de snapshots dans le cœur | Déjà dans minos-engine | SH-04 traite le type concret exposé, pas un déplacement déjà fait |
| Un package par module | ADR 0044 et checker en place | Maintenir pendant la fusion |
| Stockage local/PostgreSQL | Deux modules, codec local utilisé par PostgreSQL | SH-02/03 |
| Workflow d'indexation en CLI | Résolu le 2026-10-21 : cas d'usage `ProjectIndexingUseCase` (minos-application), la CLI délègue | SH-05 |
| Ollama dans application | Résolu le 2026-11-19 : construit par `minos-bootstrap` seul ; l'adaptateur reste dans `minos-application`, sous garde ([ARCH-0087](../../../architecture/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md)) | SH-07 |
| I/O dans engine | Mécanismes concrets, protections existantes | SH-08, relié à A5 |
| Chargement SPI contextuel | Résidu signalé ADR 0042 / ARCHI-SUIVI | SH-10, relié à A8 |

Le chantier ne clôture aucun audit global.

## Entrées de l'audit 2026-10 à intégrer avant d'exécuter les tâches

L'[audit d'octobre 2026](../../audits/archive/2026-10-06/README.md) relève des écarts entre ce plan et le code (aucun n'est encore corrigé ici) :

- **MINOS-AUD-E04** : `PostgresProjectRegistry` dépend du magasin de correspondances de chemins local (pas seulement des codecs) ; le pointeur de snapshot partage des primitives de portée paquet avec le codec ; fusionner les modules perdrait le garde-fou « `minos-bootstrap` ne dépend pas de PostgreSQL en compilation » ; un chemin cité dans SH-10 est inexact ; les préfixes JaCoCo sont des littéraux de packages. À corriger avant SH-02, SH-03, SH-10 et SH-11.
- **MINOS-AUD-E02** : les règles « application ↛ adaptateurs » de `scripts/architecture/check-module-boundaries.py` n'ont pas d'auto-test (contrairement à l'ADR 0042 §8.4) et trois contournements ont été reproduits sur une copie. À traiter avant SH-02 : SH-02 et SH-11 modifient ce garde en profondeur.
- **MINOS-AUD-E01** : le backend PostgreSQL ne persiste jamais `resumableRunId` (reprise ADR 0039 inopérante) ; la migration de schéma v5 est à coordonner avec SH-02.
- **MINOS-AUD-B07, B08, B13, B09** : le changement `durcir-configuration-postgresql-et-secrets` touche `minos-storage-postgresql` ; le livrer avant SH-02 ou le rebaser.

Plan d'ensemble : [plan de remédiation](../../audits/archive/2026-10-06/plan-de-remediation.md).
 Les PR #331/#332 sur les résultats partiels ne doivent pas être écrasées. La PR #333, fusionnée le 6 octobre 2026 (merge `bc1d3421`), a ajouté les ADR 0048–0054 (Proposed) : les numéros 0055–0057 ont été choisis ici pour éviter une collision avec eux. Les améliorations Semble/Serena restent un chantier distinct.

## Backlog ordonné

| ID | Travail | Priorité | Prérequis |
|---|---|---|---|
| SH-01 | Établir la baseline et la cartographie de migration | P1 | — |
| SH-02 | Fusionner les artefacts local et PostgreSQL dans minos-storage | P1 | SH-01 |
| SH-03 | Extraire le codec commun et interdire les dépendances entre backends | P1 | SH-02 |
| SH-04 | Introduire un port de lecture neutre pour SnapshotQueryView | P1 | SH-01 |
| SH-05 | Déplacer le workflow d'indexation de la CLI dans un cas d'usage | P1 | SH-01 |
| SH-06 | Découpler le cycle SCIP de la persistance locale concrète | P2 | SH-03, SH-05 |
| SH-07 | Isoler l'adaptateur Ollama de la configuration applicative | P2 | SH-01 |
| SH-08 | Séparer progressivement politiques et mécanismes I/O du moteur | P2 | SH-01 |
| SH-09 | Clarifier les capacités applicatives et les façades publiques | P2 | SH-04, SH-05 |
| SH-10 | Aligner la découverte SPI dans les hôtes Java embarqués | P2 | SH-02 |
| SH-11 | Renforcer les règles d'architecture et intégrer les nouveaux chemins CI | P1 | SH-01 |
| SH-12 | Qualifier la migration complète et livrer le guide de reprise | P1 | SH-02, SH-03, SH-04, SH-05, SH-06, SH-07, SH-08, SH-09, SH-10, SH-11 |

Chaque tâche possède actions, fichiers, critères et vérifications dans [TASKS.md](TASKS.md). La clôture SH-11 nécessite les contrôles des lots exécutés, même si sa préparation démarre après SH-01. SH-12 ferme le chantier seulement quand les lots ont leurs preuves ; un lot différé reste explicitement ouvert.

## Ordre de spécification issu du sprint 10 de l'audit du 10 octobre 2026

Décisions du propriétaire du 2026-10-22 : [ADR 0062](../../history/adr/0062-confirmer-l-adr-0044-et-geler-les-racines-de-packages.md) et ordre de l'[ADR 0047](../../history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md). En attendant chaque chantier, la dette qu'il résorbe est figée par les règles A11 à A14 de `scripts/architecture/check-module-boundaries.py`. A11 et A13 comptent les fichiers qui utilisent chaque type, A12 les sites de lancement de chaque classe, et A11 a une seconde table sur le bytecode (`ModuleArchitectureTest`) : changement `rendre-les-cliquets-d-architecture-etanches`, préparation de SH-11. Chaque lot livré baisse un compteur ou retire une ligne de ces tables ; un `var` ou un chaînage n'en retire aucune. Compteurs de départ des lots : [suivi de l'audit](../../audits/archive/2026-10-10/SUIVI.md), section « Résorption de la dette d'architecture figée ».

| Chantier | Constat | Prérequis | État du prérequis | À spécifier |
|---|---|---|---|---|
| Surfaces consommant des cas d'usage (suite de SH-05, puis SH-09) | AUD-ARC-01 | AUD-ARC-02 | fait (SH-05, 2026-10-21) | lot 1 fusionné (PR #548) et archivé le 2026-10-24 : `faire-consommer-l-indexation-aux-surfaces` (indexation locale et distante dans `minos-application`, 60 → 39 entrées de `ENGINE_TYPES_NAMED_BY_SURFACE`, A11) ; lot 2 fusionné (PR #565) et archivé le 2026-10-25 : `faire-consommer-le-diagnostic-de-l-hote` (`HostDiagnosticsService`, 43 → 41 types après l'élargissement de la mesure aux accesseurs) ; lot 6 fusionné (PR #566) et archivé le 2026-10-26 : `descendre-le-noyau-transverse` (quatre types dans `minos-domain`, 41 → 33 types ; `ProjectPathMappings` et `MinosVersion` gardés et justifiés) ; lot 3 fusionné (PR #573) et archivé le 2026-10-26 : `faire-consommer-le-controle-heberge` (façade `TeamControlPlane`, 33 → 20 types) ; lot 4 fusionné (PR #574) et archivé le 2026-10-26 : `faire-consommer-git-et-les-resultats-de-requete` (requête applicative `ProjectGitQuery`, 20 → 16 types ; résultats de requête justifiés comme modèles de lecture publiés) ; lot 5 fusionné (PR #575) et archivé le 2026-10-26 : `faire-consommer-l-export-nexus` (cas d'usage `KnowledgeExportUseCase`, arête `minos-nexus` → `minos-engine` retirée, 16 → 9 types) |
| Port d'ACL de plateforme (SH-08) | AUD-ARC-05 | AUD-SEC-06 | fusionné (PR #491) ; objets durcis mesurés le 2026-10-25 (80 au premier index, 33 à la réindexation) | fusionné (PR #564, `47c02b89`) et archivé le 2026-10-25 : changement `extraire-le-port-d-acl-de-plateforme` (port `com.minos.io.PlatformAccessControl`, implémentation dans `com.minos.runtime.local.acl`, `PROCESS_LAUNCHERS` vide, chemins longs acceptés) |
| Port de lecture des snapshots (SH-04) | AUD-ARC-07 | AUD-PERF-03 | fait (ADR 0047, option A mesurée sur corpus réel) | implémenté le 2026-10-23 : changement OpenSpec `exposer-un-port-de-lecture-de-snapshot` (règle A18) |
| Fusion `minos-storage`, codec commun (SH-02, SH-03), staging injecté (SH-06) | AUD-ARC-08 | SH-05 pour SH-06 | SH-05 fait | SH-02 fusionné (PR #581, `b87c97ef`) et archivé le 2026-10-27 : changement `fusionner-les-adaptateurs-de-stockage` (A13 de 14 à 10 types ; PostgreSQL → local au cliquet de packages D4) ; SH-03 fusionné (PR #585, `1407c5ca`) et archivé le 2026-10-27 : changement `extraire-le-codec-commun-du-stockage` (D4 vidé puis remplacé par des règles strictes entre packages) ; SH-06 fusionné (PR #591, `8d3e9c5a`) et archivé le 2026-10-28 : changement `injecter-le-staging-du-cycle-scip` (A13 sans entrée stockage, un seul couple justifié) |
| Arête d'exécution et nommage des packages | AUD-ARC-11, AUD-ARC-12 | — | couverts par le document généré et la règle A14 | rien d'autre sans nouvelle décision |

Chaque chantier déplace des classes : sa spécification écrit le coût en couverture du nouveau code par module (SonarCloud, 80 %), en tests déplacés avec leur classe, en portées de `scripts/quality/check-jacoco.py`, en gates littéraux et en baselines SpotBugs.

## Architecture cible — dépendances de code

```mermaid
flowchart TB
    S["CLI, API, MCP, NEXUS"] --> A["minos-application : cas d'usage"]
    A --> E["minos-engine : ports et règles"]
    E --> D["minos-domain"]
    B["minos-bootstrap existant"] --> A
    B --> ST
    subgraph ST["Module Maven minos-storage"]
        L["com.minos.storage.local"] --> C["com.minos.storage.codec"]
        P["com.minos.storage.postgresql"] --> C
    end
    L -. "implémente les ports" .-> E
    P -. "implémente les ports" .-> E
    C --> E
```

Vue partielle volontaire : les autres adaptateurs restent câblés par bootstrap. Les packages racines `com.minos.storage` et `com.minos.store` existants du cœur restent leur propriété. Le diagramme généré actuel dans `docs/architecture/diagrams` n'est pas modifié avant le code : il décrit l'existant, pas cette cible.

## Couverture des modules

| Modules | Action |
|---|---|
| domain | Préserver le modèle ; aucune dépendance technique ajoutée |
| engine | SH-04 lecture, SH-08 I/O, SH-10 chargeur |
| application | SH-05 orchestration, SH-07 adaptateur, SH-09 façades |
| storage-local / storage-postgresql | SH-02/03 consolidation |
| provider-scip | SH-06 ports de staging |
| runtime-local / integration-git | Préserver les frontières et qualifier les consommateurs après déplacements |
| bootstrap | Adapter le câblage existant dans chaque lot, SH-10 SPI |
| cli / api / mcp / nexus | SH-05/09 et tests de compatibilité |
| app | Mise à jour packaging/SPI/JaCoCo et smoke SH-02/12 |
| intellij | Client externe maintenu ; protocole, annulation et tâches de fond protégés |

## Règles de livraison et non-objectifs

- Une PR par lot cohérent, vers `main` ; aucune release dans ce chantier documentaire.
- Ne pas changer les formats disque, le schéma PostgreSQL, les IDs backend, la licence, les capacités MCP ou les scores hybrides pour réaliser un déplacement.
- Ne pas régénérer les golden pour rendre un test vert. Chaque incompatibilité doit être expliquée et décidée avant modification du contrat.
- Préserver ADR 0041 (remote non fiable fermé), les primitives I/O durcies, la portée des baux, la récupération après interruption et les résultats partiels.
- Le module storage unique embarque les dépendances PostgreSQL : mesurer taille et SBOM ; serveur PostgreSQL facultatif pour le mode local.
- Pas de microservices, Event Sourcing, broker, nouveau framework ou fragmentation systématique des modules.
- Aucun délai chiffré garanti : SH-01 permet d'estimer les lots sur la tête réellement utilisée.

## Validation et retour arrière

Les commandes de TASKS sont des prescriptions futures, pas des résultats annoncés. Utiliser le wrapper et la toolchain du dépôt ([politique de toolchain](../../../developer/TOOLCHAIN_POLICY.md)), puis la matrice Windows/Linux pour les garanties OS. La qualification PostgreSQL s'exécute avec Docker et `-Dminos.postgresql.tests.required=true` ; ne pas assimiler des tests sautés à un succès PostgreSQL.

Après implémentation, consigner dans `VALIDATION.md` : SHA, environnement, commandes, sorties synthétiques, preuves de compatibilité, écarts et rollback. Aucun rapport d'implémentation n'est créé comme réussi à l'avance. Le rollback d'une PR de déplacement doit préserver les données grâce à l'absence de changement de format. Examiner séparément la compatibilité des coordonnées Maven et des records publics.


## Suivi GitHub

Chantier parent : [#334](https://github.com/FTurleque/minos-code-intelligence/issues/334).

| Tâche | Issue | État |
|---|---|---|
| SH-01 | [#335](https://github.com/FTurleque/minos-code-intelligence/issues/335) | À faire |
| SH-02 | [#336](https://github.com/FTurleque/minos-code-intelligence/issues/336) | Fait (2026-10-27, PR #581 et #582) : un seul module `minos-storage`, backends séparés par des règles de packages |
| SH-03 | [#337](https://github.com/FTurleque/minos-code-intelligence/issues/337) | Fait (2026-10-27, PR #585) : codec dans `com.minos.storage.codec`, mapping de chemins dans `com.minos.storage.home`, backends isolés par des règles strictes |
| SH-04 | [#338](https://github.com/FTurleque/minos-code-intelligence/issues/338) | Implémenté (2026-10-23) |
| SH-05 | [#339](https://github.com/FTurleque/minos-code-intelligence/issues/339) | Fait (2026-10-21) |
| SH-06 | [#340](https://github.com/FTurleque/minos-code-intelligence/issues/340) | Fait (2026-10-28, PR #591) : staging du cycle SCIP par le port `StagingSnapshotStores`, `minos-storage` en portée `test` dans le provider |
| SH-07 | [#341](https://github.com/FTurleque/minos-code-intelligence/issues/341) | Fait (2026-11-19, PR #785) : construction par `minos-bootstrap` ; adaptateur gardé dans `minos-application` par décision (ARCH-0087 § 1) |
| SH-08 | [#342](https://github.com/FTurleque/minos-code-intelligence/issues/342) | Port d'ACL de plateforme fait (2026-10-25, PR #564) ; les autres mécanismes d'E/S du moteur ne sont pas traités |
| SH-09 | [#343](https://github.com/FTurleque/minos-code-intelligence/issues/343) | Export NEXUS fait (2026-10-26, cas d'usage `KnowledgeExportUseCase`, traduction du contrat dans `minos-nexus`) ; les façades des autres capacités ne sont pas traitées |
| SH-10 | [#344](https://github.com/FTurleque/minos-code-intelligence/issues/344) | Chargeur explicite fait (2026-10-21) ; les tests des services dans le JAR ombré et d'un hôte embarqué restent |
| SH-11 | [#345](https://github.com/FTurleque/minos-code-intelligence/issues/345) | À faire |
| SH-12 | [#346](https://github.com/FTurleque/minos-code-intelligence/issues/346) | À faire |

Ces états suivent ceux de [TASKS.md](TASKS.md) ; les synchroniser avec les issues dans les PR d'implémentation.
