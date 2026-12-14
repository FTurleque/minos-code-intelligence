# Design

## Contexte

Motivation : voir `proposal.md`. Changement de tests, design réduit. La direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `0b829679` (`origin/main`).

| Fait | Preuve |
|---|---|
| Absence affirmée après 200 ms | `RemoteIndexLeaseTest.java:29`, `SnapshotProjectLeaseTest.java:44`, `ProjectMutationIndexStateStoreTest.java:219` |
| Même motif à 250 ms, non cité par l'audit | `ProjectMutationSemanticVectorStoreInvariantTest.java:85` |
| Aide d'observation existante | `minos-engine/src/test/java/com/minos/testsupport/ParkedThreads.java` |

## Décisions

**D1 — Observer le fil du concurrent.** [Décision] Les trois baux de fichier se prennent par `BoundedFileLease` : `ParkedThreads.awaitParkedIn` voit l'attente. Le test PostgreSQL réutilise `awaitParkedInStore` de sa classe : le second bail attend la porte locale du même store.

**D2 — Aucune horloge injectée.** [Décision] Un signal de fil suffit ; le code de production ne change pas.

## Vérification

Chaque test réécrit rejoué 50 fois, puis une fois par répétition avec son verrou neutralisé localement, sans commit. PostgreSQL : conteneur de `scripts/dev/start-test-postgres.sh`, mode requis.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| persistance-snapshots › L'attente d'un verrou de mutation est prouvée par un signal observé | Bail d'indexation distante | D1 | 1.2 | `RemoteIndexLeaseTest` |
| idem | Verrou retiré | D1 | 1.3 | neutralisation locale |

## Questions ouvertes

Aucune.
