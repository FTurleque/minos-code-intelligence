# Design

**Profil :** complet, un gate change.

## Contexte

Tâches SH-08 (issue #342) et SH-11 (issue #345). Motivation : voir `proposal.md`. Le premier pas de SH-08, le port d'ACL,
est livré depuis le 2026-10-25. Restaient une cartographie et une décision sur les autres mécanismes.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Les deux règles proposées ont été lues sur l'arbre réel par un script
temporaire qui réutilise `forbidden_names` ; elles n'ont pas été jouées sur un arbre muté.

| Fait | Preuve |
|---|---|
| `com.minos.io` compte 23 sources, toutes dans `minos-engine` | `minos-engine/src/main/java/com/minos/io/` |
| Il ne nomme hors de lui que `com.minos.domain.Preconditions` et `com.minos.diagnostics.DiagnosticEntry` | `DurableAtomicFile.java`, `SharedCacheLeaseRegistry.java`, `InternalFailureJournal.java` |
| Le reste du moteur n'écrit aucun fichier par un appel brut non listé | `scripts/architecture/check-private-io.py`, vert au HEAD |
| Le contrôle des cycles ne refuse pas `com.minos.io` vers un package qui ne l'atteint pas | déduit du graphe de packages, non joué |
| JGit est déclaré par un seul POM | `minos-integration-git/pom.xml:29-31` |
| `minos-bootstrap` et `minos-app` le voient par transitivité | `minos-bootstrap/pom.xml:66`, `minos-app/pom.xml:24` |
| L'ouverture de confiance n'est contrôlée que dans `minos-integration-git` | `scripts/quality/check-remote-distributed-consistency.py:74` et `:102` |
| Le garde a déjà une règle de packages à liste fermée | `scripts/architecture/module_boundary_adapters.py#check_storage_package_isolation` |
| L'auto-test du câblage couvre toute fonction `check_*` nouvelle | `scripts/architecture/test_check_module_boundaries.py`, `MainWiringTest` |

### Cartographie des primitives

Nombre de fichiers de production qui emploient les principales, relevé en phase d'exploration :

| Primitive | Rôle | Consommateurs principaux | Destination |
|---|---|---|---|
| `PrivateLocalStorage` | création, écriture et permissions privées | provider SCIP, runtime local, stockage, moteur, application | reste |
| `ConfinedFileOpener` | ouverture sans suivre de lien | provider SCIP, stockage, moteur, application, runtime local | reste |
| `DurableAtomicFile` | publication atomique et durable | stockage, runtime local, provider SCIP, Git, `minos-app` | reste |
| `BoundedFileLease`, `SharedCacheLeaseRegistry`, `LeaseDeadline` | verrous bornés | stockage surtout | reste |
| `BoundedInputStream`, `BoundedOutputStream`, `BoundedLineReader`, `BoundedFileDigest`, `BoundedProperties`, `FixedTsv` | lecture et écriture bornées | provider SCIP, application, moteur, stockage | reste |
| `PlatformAccessControl`, `PlatformAccessControlDiscovery` | port d'ACL et sa découverte | moteur ; implémenté par `minos-runtime-local` | déjà extrait |
| `FileTreeOperations`, `StaleScratchReclamation` | arbres et répertoires de travail | runtime local, provider SCIP, moteur, Git | reste |
| `Sha256`, `PrivateProperties`, `CapabilityProbe`, `ProcessOwner`, `WriteDenyDiagnosis`, `CommitUncertainException`, `InternalFailureJournal` | soutien des précédentes | divers | reste |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Cartographie non faite | ARCH-0042, « Écarts constatés », point 12 | tableau ci-dessus | tâche 3.1 |
| JGit confiné sans contrôle | ARCH-0068, « Manual Enforcement » | aucun gate | groupe 2 |

## Exigences couvertes

- `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique : D1 à D3.
- `frontieres-de-modules` › JGit n'est nommé en production que par le module d'intégration Git : D3, D4.

## Objectifs et non-objectifs

Objectif : qu'une régression de ces deux frontières rougisse la CI. Non-objectif : réduire le code concret du moteur.

## Responsabilités et frontières des composants

Deux fonctions `check_*` de plus dans `scripts/architecture/module_boundary_adapters.py`, appelées par `run_rules` de
`check-module-boundaries.py`. La lecture des POM réutilise `parse_pom`. Aucun gate ni étape de CI nouveau.

## Contrats d'interface

Un refus suit le format du garde : une ligne sur stderr qui nomme fichier et type, code 1. Le rapport de réussite gagne
une ligne par règle sur stdout.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, observabilité, migration : non applicables, le gate lit des fichiers
et rend un verdict. Performance : une lecture de sources de plus, non mesurée. Sécurité : la règle JGit garde le périmètre
du contrôle de l'ouverture de confiance ; elle ne lit aucun secret.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui contrôle quoi ? | Composition et frontières, Persistance et secrets, Git et indexation distante, Qualité et gouvernance | les deux exigences | dossier `frontieres-de-modules` |
| Activité ou décision | flowchart (activité) | Quand une source est-elle refusée ? | Qualité et gouvernance | les deux exigences | dossier `frontieres-de-modules`, vue d'ordre des règles à compléter |
| Packages | flowchart (packages) | De quoi `com.minos.io` peut-il dépendre ? | Persistance et secrets | Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | dossier `stockage-prive-et-secrets` |
| Séquence nominale et refus | — | Non applicable : gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance | — | Non applicable : aucun type, statut ni schéma ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Qui contrôle quoi ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; pointillé : cible · Exigences : `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique, JGit n'est nommé en production que par le module d'intégration Git

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    GARDE["check-module-boundaries.py"]
    PRIV["check-private-io.py"]
    DIST["check-remote-distributed-consistency.py"]
  end
  subgraph ENG["minos-engine"]
    IO["com.minos.io"]
  end
  subgraph GIT["minos-integration-git"]
    OUV["TrustedRepositoryOpening"]
  end
  AUTRES["Les autres modules du reactor"]
  JGIT["org.eclipse.jgit"]
  OUV --> JGIT
  PRIV -->|"appels bruts comptés"| AUTRES
  DIST -->|"ouverture de confiance"| OUV
  GARDE -.->|"cible : liste fermée de types"| IO
  GARDE -.->|"cible : ni POM ni source de production"| AUTRES
```

La seconde flèche pointillée assure que le contrôle de l'ouverture de confiance lit tout le code qui emploie JGit.

### Quand une source ou un POM est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique, JGit n'est nommé en production que par le module d'intégration Git

```mermaid
flowchart TD
  D(["run_rules"]) --> V{"Sources de com.minos.io trouvées ?"}
  V -->|"non"| KO(["Code 1, cause nommée"])
  V -->|"oui"| T{"Type com.minos hors package et hors liste ?"}
  T -->|"oui"| KO
  T -->|"non"| P{"Entrée de la liste sans emploi ?"}
  P -->|"oui"| KO
  P -->|"non"| M{"JGit dans le POM d'un autre module ?"}
  M -->|"oui"| KO
  M -->|"non"| S{"JGit dans une source de production d'un autre module ?"}
  S -->|"oui"| KO
  S -->|"non"| W{"JGit encore nommé par minos-integration-git ?"}
  W -->|"non"| KO
  W -->|"oui"| OK(["Règles suivantes"])
```

Les deux contrôles « encore nommé » et « trouvées » évitent qu'un renommage rende la règle muette.

### De quoi com.minos.io peut-il dépendre, et ARCH-0068 le permet-il ?

Type : flowchart (packages, adaptation UML) · Portée : existant ; pointillé : refusé par la règle cible · Exigences : `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique

```mermaid
flowchart LR
  subgraph DOM["minos-domain"]
    PRE["com.minos.domain.Preconditions"]
    DIA["com.minos.diagnostics.DiagnosticEntry"]
  end
  subgraph MOT["minos-engine"]
    IO["com.minos.io"]
    POL["com.minos.storage, registry, orchestration et les autres"]
  end
  IO --> PRE
  IO --> DIA
  POL --> IO
  IO -.->|"refusé"| POL
```

Le sens `minos-engine` vers `minos-domain` est celui d'ARCH-0068. À l'intérieur du moteur, l'ADR n'interdit que les
cycles ; la règle ajoute le sens entre politiques et mécanismes.

## Décisions

### D1 — Aucun déplacement utile à ce jour

[Décision] Constat de ce changement, non fin du point 12 d'ARCH-0042, qui reste ouvert : la cartographie ne montre aucun
déplacement utile à ce jour. ARCH-0068 § 1 : un module ne se crée pas pour reproduire un package. Sept modules partagent ces
primitives, et les disperser affaiblirait leur contrôle. Écarté : un module `minos-io`. Condition de
réexamen : un consommateur de ces primitives qui ne doit pas dépendre du moteur.

### D2 — Une liste de types, pas de packages

[Proposition] La liste contient `com.minos.domain.Preconditions` et `com.minos.diagnostics.DiagnosticEntry`. Permettre
`com.minos.domain` entier laisserait entrer le modèle métier. Un import joker est donc toujours refusé.

### D3 — Deux règles sans étiquette A

[Proposition] Comme R1, R2 et l'isolation des packages de stockage, les règles portent un nom et non un numéro. Une étiquette
`A21` obligerait à réécrire le scénario et l'auto-test qui s'en servent comme règle fictive. Compromis : l'auto-test des
documents ne lit que les étiquettes ; la tâche 3.2 et la revue tiennent donc leur description.

### D4 — JGit : production seulement, sans exception

[Proposition] Aucun autre module n'a besoin de déclarer JGit, même en test : la portée n'est pas lue. Les sources de test
restent libres. Limite à écrire dans la docstring : un type JGit obtenu sans être nommé, par `var`, échappe à la lecture
des sources.

## Qualification des capacités

Qualifié quand les auto-tests sont verts sous Windows et Linux.

## Risques et compromis

Un besoin légitime d'un nouveau type du domaine dans `com.minos.io` demande une édition visible de la liste : c'est l'effet voulu.

## Vérification

`python scripts/architecture/test_check_module_boundaries.py`, `python scripts/architecture/test_check_module_boundaries_adapters.py`,
`python scripts/architecture/test_check_module_boundaries_documents.py`, `python scripts/architecture/check-module-boundaries.py`,
puis `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/quality-gates.md` (tableau des fichiers et liste des règles), dossiers `frontieres-de-modules` et
`stockage-prive-et-secrets`, ARCH-0042, ARCH-0068.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | Une primitive nomme un port de stockage | D1, D2 | 1.1 à 1.3 | à écrire |
| `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | Import joker d'un package dont un type est permis | D2 | 1.1 à 1.3 | à écrire |
| `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | Sous-package de com.minos.io | D2 | 1.1 à 1.3 | à écrire |
| `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | Entrée périmée | D2 | 1.1 à 1.3 | à écrire |
| `frontieres-de-modules` › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | Package introuvable | activité | 1.1 à 1.3 | à écrire |
| `frontieres-de-modules` › JGit n'est nommé en production que par le module d'intégration Git | JGit déclaré par un autre module | D4 | 2.1 à 2.3 | à écrire |
| `frontieres-de-modules` › JGit n'est nommé en production que par le module d'intégration Git | JGit nommé par une source de la racine de composition | D4 | 2.1 à 2.3 | à écrire |
| `frontieres-de-modules` › JGit n'est nommé en production que par le module d'intégration Git | JGit dans un test | D4 | 2.1 à 2.3 | à écrire |
| `frontieres-de-modules` › JGit n'est nommé en production que par le module d'intégration Git | Règle devenue aveugle | activité | 2.1 à 2.3 | à écrire |

## Questions ouvertes

Aucune.
