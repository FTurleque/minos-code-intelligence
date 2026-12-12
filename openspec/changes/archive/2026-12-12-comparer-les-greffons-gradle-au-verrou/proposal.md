# Proposal

## Why

Deux constats de la vérification du 06/12 (`docs/project/audits/2026-11-15/ETAT-2026-12-06.md`), audit du 15 novembre 2026, sprint 15, tous deux dans `scripts/quality/check-toolchain-baseline.py` :

- **AUD-DEP-19** : la règle 11 compare les dépendances `implementation("g:a:v")` du plugin IntelliJ à `gradle.lockfile`, mais ni les greffons Gradle déclarés (`id("…") version "…"`) au verrou du script de build, ni ce verrou aux sommes SHA-256. Une montée partielle (déclaration sans verrou, verrou sans sommes) laisse le gate vert ; seul le build Gradle de la CI l'arrête. Des sommes de versions abandonnées restent acceptées.
- **AUD-QUA-21** : la règle 15 ne lit que `Temurin N`, `Temurin **N**` et `eclipse-temurin:N`, sur une ligne et avec la majuscule. Un majeur faux écrit autrement repasse le gate.

## What Changes

- Règle 11 étendue : chaque greffon déclaré avec une version dans `minos-intellij/build.gradle.kts` ou `minos-intellij/settings.gradle.kts` est verrouillé à cette version dans `minos-intellij/buildscript-gradle.lockfile`, et chaque coordonnée de ce verrou a au moins une somme SHA-256 dans `minos-intellij/gradle/verification-metadata.xml`. Greffon absent du verrou, déclaration non lisible, ligne de verrou ou métadonnées illisibles : échec.
- Les sommes des versions 6.5.12 et 6.5.13 du greffon SpotBugs, que ni verrou ni déclaration n'utilisent, sont retirées.
- Règle 15 étendue : casse, tiret, `JDK` ou `JRE`, backticks, retour à la ligne, et majeurs suivants de « Temurin 21 ou 25 ».
- La docstring du gate déclare la liste fermée de documents et ce que les deux règles ne prouvent pas.

Aucune version de dépendance, aucune baseline et aucune sortie publique ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `client-intellij` : deux exigences ajoutées (greffon déclaré égal au verrou, somme de chaque coordonnée du verrou). Cette capacité porte déjà le verrou et les sommes du plugin (règles 8 à 12).
- `socle-d-execution` : l'exigence sur le numéro de Temurin de la documentation courante (règle 15) couvre les autres formes d'écriture.

## Hors périmètre

- Étendre la liste fermée `MAVEN_DOCUMENTS` à d'autres documents : la liste reste fermée, la limite est déclarée.
- Refuser toute somme superflue des métadonnées de vérification : d'autres composants gardent légitimement plusieurs versions (métadonnées de parents, configurations détachées). Seules les sommes du greffon SpotBugs sont retirées ; la relecture du diff (étape 4 de « Montée ») reste la règle.
- Les dépendances `classpath("g:a:v")` du bloc `buildscript` (Jackson, jsoup) : le verrou strict du build les tient, la limite est déclarée dans la docstring.
- Les autres constats du sprint 15.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La règle 11 ne lit que les dépendances et `gradle.lockfile` | [Existant vérifié] | `scripts/quality/check-toolchain-baseline.py:388-403` |
| `buildscript-gradle.lockfile` n'est lu que pour son existence | [Existant vérifié] | `scripts/quality/check-toolchain-baseline.py:372-375` |
| Trois greffons sont déclarés avec une version, aucun dans `settings.gradle.kts` | [Existant vérifié] | `minos-intellij/build.gradle.kts:28-33`, `minos-intellij/settings.gradle.kts:1-8` |
| Chaque coordonnée du verrou du script de build a déjà une somme, sur un JAR, un POM ou un fichier `.module` | [Existant vérifié] | mesure décrite dans le design |
| La règle 15 lit une ligne à la fois et respecte la casse | [Existant vérifié] | `scripts/quality/check-toolchain-baseline.py:543-546`, `:558-559` |
| Les règles 8 à 12 relèvent de `client-intellij`, la règle 15 de `socle-d-execution` | [Existant vérifié] | `openspec/specs/client-intellij/spec.md:158-197`, `openspec/specs/socle-d-execution/spec.md:243-254` |

## Impact

- **Modules du reactor** : aucun. `minos-intellij` (hors reactor) : métadonnées de vérification seulement.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ; les lignes de « Compliance and Enforcement » de GEN-0077 sont complétées, la décision n'est pas réécrite.
- **Gates à rejouer** : `check-toolchain-baseline.py` et `test_check_toolchain_baseline.py`, `check-comment-language.py`, `check-ci-wiring.py`, `check-single-execution.py`, `check-current-docs.py`, `run_gates.py --fast`.
- **Plateformes** : aucune différence Windows et Linux (lecture UTF-8, fins de ligne normalisées).
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossiers `socle-d-execution.md` et `client-intellij.md` ; aucun diagramme.

## Questions ouvertes

Aucune.
