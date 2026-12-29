# Proposal

## Why

Deux frontières tiennent au code sans qu'aucun contrôle les garde (étape 7 de la feuille de route, tâches SH-08 et SH-11 de
`docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md`, issues #342 et #345).

- Les primitives d'entrée-sortie du moteur (`com.minos.io`) ne dépendent aujourd'hui d'aucune politique. Rien n'empêche
  une classe future d'y faire entrer le registre ou les ports de stockage. SH-08 demande aussi une cartographie, jamais écrite pour `com.minos.io`.
- `minos-integration-git` est le seul module qui déclare JGit. ARCH-0068 le range dans ses contrôles manuels :
  « aucun contrôle automatique ne le vérifie ». Or la règle d'ouverture de confiance d'un dépôt analysé (SEC-0083) n'est
  contrôlée que dans ce module.

Aucune violation n'existe au HEAD : il manque des gardes, pas une correction.

## What Changes

Changement d'outillage et de documentation, parties « Composition et frontières », « Persistance et secrets », « Git et
indexation distante ».

- `check-module-boundaries.py` refuse qu'une source de production de `com.minos.io` nomme un type MINOS hors d'une liste
  fermée de deux types.
- Il refuse JGit dans le POM ou les sources de production d'un autre module que `minos-integration-git`.
- La cartographie des primitives (rôle, consommateurs, destination) entre dans le dossier `stockage-prive-et-secrets`.
- ARCH-0042 constate que la cartographie est faite, et ARCH-0068 que ces deux points sont contrôlés. Leurs décisions ne
  changent pas.

Aucune classe n'est déplacée et aucun module n'est créé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : deux exigences ajoutées, sur `com.minos.io` et sur JGit

## Hors périmètre

- Un module `minos-io` : ARCH-0068 § 1 refuse un module qui reproduit un package, et la part de code concret du moteur
  est acceptée sans plafond.
- Tout déplacement de classe hors de `com.minos.io`, et toute entrée nouvelle de `private-io-allowlist.json`.
- JGit dans les tests : ceux de `minos-api`, `minos-app` et `minos-mcp` s'en servent pour créer des dépôts.
- Le plugin `minos-intellij`, hors du reactor, sans dépendance vers MINOS ni JGit.
- Un second contrôle sur le bytecode.

## Dépendances

Aucun changement requis pour le contenu. `eprouver-le-jar-distribue-dans-un-hote-java` écrit aussi ARCH-0042 et passe avant. `clore-le-chantier-stockage-et-frontieres` vient après et cite ses preuves.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `com.minos.io` ne nomme que `Preconditions` et `DiagnosticEntry` hors de lui-même | [Existant vérifié] | lecture des 23 sources par `forbidden_names`, 2026-12-28 |
| JGit n'est déclaré que dans un POM | [Existant vérifié] | `minos-integration-git/pom.xml:29-31` |
| Six sources de production nomment JGit, toutes dans ce module | [Existant vérifié] | même lecture, 2026-12-28 |
| Pas de module `minos-io`, pas de déplacement | [Décision] | ARCH-0068 § 1 |
| Règles sans étiquette `A<n>` | [Proposition] | choix de rédaction, réversible (design, D3) |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : ARCH-0042 (« Écarts constatés », point 12) et ARCH-0068 (contrôles) à mettre à jour, sans changer la décision
- **Gates à rejouer** : `check-module-boundaries.py` et ses auto-tests, `check-private-io.py`, `check-capability-dossiers.py`,
  `check-current-docs.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : `docs/developer/quality-gates.md`, dossiers `frontieres-de-modules` et
  `stockage-prive-et-secrets`

## Questions ouvertes

Aucune.
