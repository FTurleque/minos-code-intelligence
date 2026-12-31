# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

`LinuxCgroupJob` borne l'arbre de processus d'un provider sous Linux.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| `memory.swap.max` n'est écrit que s'il existe, sans relecture | `minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxCgroupJob.java:505` |
| Un échec de cette écriture n'est pas rapporté | `minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxCgroupJob.java:778-784` |
| L'ADR exige la configuration et la relecture | `docs/architecture/adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md:94` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Plafond d'échange facultatif dans le code | SEC-0070 | `LinuxCgroupJob` | corrigé par ce changement |

## Exigences couvertes

- confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé : voir Traitements et Décisions.

## Objectifs et non-objectifs

Tenir le plafond ou refuser. Aucun réglage pour accepter un hôte sans ce plafond.

## Responsabilités et frontières des composants

`minos-runtime-local` seul ; les exécuteurs continuent de passer par la découverte de la racine déléguée.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

La sonde de qualification configure un cgroup d'essai avec les mêmes limites que les jobs : un refus écarte la racine déléguée et journalise le fichier en cause.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

Aucune surface nouvelle. Les messages de refus du bac à sable sont ceux d'un hôte sans confinement qualifié.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Fail-closed (SEC-0070) : aucun mode dégradé.

## Erreurs et reprise

`cgroup controller file is missing: memory.swap.max`, ou l'erreur d'écriture ; le cgroup non démarré est retiré.

## Observabilité

Journal WARNING de la sonde, chemins relatifs à la racine déléguée.

## Performance et mesure

Une écriture et une lecture de plus par job.

## Compatibilité, migration et retour arrière

Un hôte sans comptabilité d'échange doit l'activer. Retour arrière : version précédente.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | exécuteur, job cgroup, noyau | confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | dossier confinement-code-non-fiable |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : la règle est une décision locale | - | - | - |
| Activité ou décision | flowchart (activité) | Quand le cgroup d'un job est-il accepté ? | exécuteur, job cgroup, noyau | confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | dossier confinement-code-non-fiable |
| Domaine | - | Non applicable : rien de tel ne change | - | - | - |
| États | - | Non applicable : rien de tel ne change | - | - | - |
| Persistance | - | Non applicable : rien de tel ne change | - | - | - |
| Packages | - | Non applicable : rien de tel ne change | - | - | - |
| Cas d'utilisation | - | Non applicable : rien de tel ne change | - | - | - |
| Déploiement | - | Non applicable : rien de tel ne change | - | - | - |
| Contexte externe | - | Non applicable : rien de tel ne change | - | - | - |

### Qui dépend de qui ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé

```mermaid
flowchart TB
  executor["minos-runtime-local : exécuteurs confinés"] --> job["minos-runtime-local : LinuxCgroupJob"]
  job --> kernel["noyau Linux : cgroup v2"]
```

Aucune dépendance nouvelle entre modules.

### Quand le cgroup d'un job est-il accepté ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé

```mermaid
flowchart TD
  debut(["Cgroup créé"]) --> present{"memory.swap.max présent ?"}
  present -->|"non"| refus["Refus, cgroup retiré"]
  present -->|"oui"| relu{"écrit puis relu à 0, autres limites relues ?"}
  relu -->|"non"| refus
  relu -->|"oui"| accepte["Job utilisable"]
```

Le refus vaut pour la sonde comme pour chaque job.

## Décisions

### D1 — Refuser plutôt que continuer

[Décision] Un hôte sans plafond d'échange est refusé (SEC-0070). Alternative écartée : continuer avec un avertissement, qui serait un mode dégradé.

## Qualification des capacités

Linux et WSL2 : qualifiée quand le noyau tient les quatre limites. Windows : inchangé.

## Risques et compromis

[Hôte sans comptabilité d'échange] → refus explicite, nommé dans les notes de version.

## Vérification

`LinuxCgroupJobFailClosedTest`, sur tout hôte avec un répertoire d'essai ; le cgroup réel est prouvé par le job Linux de la CI (`LinuxCgroupJobContainmentTest`).

## Documentation durable à mettre à jour

Dossier `confinement-code-non-fiable.md`, `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | Plafond posé et relu | Activité | 1.2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#theSwapLimitOfAJobIsZeroAndReadBack` |
| confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | Hôte sans ce contrôle | Activité | 1.2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#aHostWithoutSwapControlIsRefused` |
| confinement-code-non-fiable › Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | Écriture impossible | Activité | 1.2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#aSwapLimitThatCannotBeWrittenIsRefused` |

## Questions ouvertes

Aucune.
