# Proposal

## Why

La page d'installation depuis les sources exige « JDK 24.x uniquement », alors que le build refuse tout JDK autre que 21 et que la même page le dit six lignes plus bas (**AUD-DOC-06**). Un développeur qui suit la première ligne n'arrive pas à construire MINOS. Le gate de la baseline ne lit pas cette page, et sa règle sur la documentation ne lit que le mot Temurin.

## What Changes

Changement d'outillage et de documentation, partie « Qualité et gouvernance ».

- `check-toolchain-baseline.py` lit la version majeure écrite après « JDK » ou « Java » dans une liste fermée de pages qui donnent un prérequis, et la compare à la baseline du produit.
- Les deux mentions périmées sont corrigées : la page d'installation et une page développeur que le constat ne citait pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `socle-d-execution` : une exigence ajoutée sur la version de Java des pages de prérequis

## Hors périmètre

- La baseline elle-même : Java 21 ne change pas.
- Les pages qui citent une version de Java comme fait daté (`quality-gates.md`, audits, historique, notes de version).
- La version de Java du plugin IntelliJ et celle des projets analysés.
- Les versions de Maven, de Gradle et de Temurin, déjà contrôlées sur la liste `MAVEN_DOCUMENTS`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La page exige un JDK 24, puis un JDK 21 | [Existant vérifié] | `docs/user/installation.md:8`, `:14` |
| Une seconde page courante cite Java 24 pour le reactor | [Existant vérifié] | `docs/developer/semantic-hybrid-intelligence.md:270` |
| Le build n'accepte que Java 21 | [Existant vérifié] | `pom.xml`, plage `[21,22)`, comparée par la règle 4 du gate |
| Lire une liste fermée distincte de `MAVEN_DOCUMENTS` | [Décision] | D1 du design, réversible |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun nouveau. `docs/architecture/adr/GEN-0077-socle-d-execution-java-21-et-maven.md` fixe déjà la baseline ; sa liste des contrôles automatiques reçoit la règle 16, sans changer la décision
- **Gates à rejouer** : `check-toolchain-baseline.py`, `test_check_toolchain_baseline.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : dossier `socle-d-execution`, `docs/developer/quality-gates.md`
- **Ordre** : après `presenter-la-derniere-release-dans-les-pages-d-accueil`, qui modifie `docs/user/installation.md`

## Questions ouvertes

Aucune.
