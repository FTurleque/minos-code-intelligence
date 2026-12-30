# Dossiers durables des capacités

Un dossier par capacité OpenSpec : vues Mermaid du comportement, traçabilité exigence → preuve, écarts constatés
entre spec, code et tests. Les exigences elles-mêmes vivent dans `openspec/specs/<capacité>/spec.md`, qui renvoie
ici par sa section `## Documentation liée`. Format, conventions et commandes :
[guide du schéma detailed-uml](../../../developer/openspec-detailed-uml.md). Cohérence contrôlée par
`scripts/docs/check-capability-dossiers.py` (job `invariants`).

Un dossier décrit la spec **de référence** en vigueur. Un changement OpenSpec actif qui la modifie est signalé
dans le dossier, sans que ses exigences proposées y soient présentées comme livrées.

Sous `## Vues`, chaque dossier s'ouvre par un tableau de couverture : les dix vues de la carte UML, chacune dessinée ou
« Non applicable » avec sa raison. La colonne « Vues dessinées » reprend les premières. La colonne « Diagrammes » compte les
blocs Mermaid de la section, et le même gate refuse un nombre différent.

| Dossier | Capacité | Diagrammes | Vues dessinées |
|---|---|---|---|
| [analyse-git.md](analyse-git.md) | `analyse-git` | 18 | composants, séquence, activité, classes, états, contexte |
| [audit-qualite-code.md](audit-qualite-code.md) | `audit-qualite-code` | 7 | composants, activité, classes, contexte |
| [chaine-de-livraison.md](chaine-de-livraison.md) | `chaine-de-livraison` | 11 | composants, séquence, activité, contexte |
| [client-intellij.md](client-intellij.md) | `client-intellij` | 5 | composants, séquence, activité, packages, cas d'utilisation, déploiement |
| [confinement-code-non-fiable.md](confinement-code-non-fiable.md) | `confinement-code-non-fiable` | 8 | composants, séquence, activité, états, déploiement |
| [controle-tenant-heberge.md](controle-tenant-heberge.md) | `controle-tenant-heberge` | 6 | composants, séquence, activité, classes, persistance, cas d'utilisation |
| [controles-de-fusion.md](controles-de-fusion.md) | `controles-de-fusion` | 23 | composants, activité, contexte |
| [decouverte-et-negociation.md](decouverte-et-negociation.md) | `decouverte-et-negociation` | 6 | composants, séquence, activité, classes, états |
| [distribution-docker.md](distribution-docker.md) | `distribution-docker` | 13 | composants, séquence, activité, classes, états, déploiement, contexte |
| [exploration-semantique.md](exploration-semantique.md) | `exploration-semantique` | 12 | composants, séquence, activité, classes, états, persistance, déploiement |
| [frontieres-de-modules.md](frontieres-de-modules.md) | `frontieres-de-modules` | 10 | composants, séquence, activité, packages |
| [garde-fous-d-agent.md](garde-fous-d-agent.md) | `garde-fous-d-agent` | 6 | composants, activité, états, contexte |
| [indexation-java-via-wsl.md](indexation-java-via-wsl.md) | `indexation-java-via-wsl` | 6 | composants, séquence, activité, classes, états, déploiement |
| [installation-des-providers.md](installation-des-providers.md) | `installation-des-providers` | 6 | composants, séquence, activité, états, contexte |
| [installeur-windows.md](installeur-windows.md) | `installeur-windows` | 8 | composants, séquence, activité, états, contexte |
| [journalisation.md](journalisation.md) | `journalisation` | 6 | composants, séquence, activité, états, persistance |
| [persistance-snapshots.md](persistance-snapshots.md) | `persistance-snapshots` | 18 | composants, séquence, activité, classes, états, persistance, packages |
| [program-graph-et-architecture.md](program-graph-et-architecture.md) | `program-graph-et-architecture` | 17 | composants, séquence, activité, classes, cas d'utilisation |
| [recherche-semantique.md](recherche-semantique.md) | `recherche-semantique` | 17 | composants, séquence, activité, classes, états, persistance, contexte |
| [socle-d-execution.md](socle-d-execution.md) | `socle-d-execution` | 5 | composants, activité, déploiement |
| [stockage-prive-et-secrets.md](stockage-prive-et-secrets.md) | `stockage-prive-et-secrets` | 9 | composants, séquence, activité, classes, packages, contexte |
| [surfaces-publiques.md](surfaces-publiques.md) | `surfaces-publiques` | 39 | composants, séquence, activité, classes, états, cas d'utilisation, déploiement |
| [tests-lies-et-impact.md](tests-lies-et-impact.md) | `tests-lies-et-impact` | 12 | composants, séquence, activité, classes |

L'avancement et les décisions attendues sont suivis dans
[le suivi du chantier](../../../project/roadmap/openspec-detailed-uml-2026-11/README.md).
