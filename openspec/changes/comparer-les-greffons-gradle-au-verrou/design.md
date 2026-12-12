# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage : design réduit à Contexte, état vérifié, écarts, décisions, vérification et traçabilité. Aucun module du reactor n'est touché, la direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `ab708c62` (`origin/main`).

| Fait | Preuve |
|---|---|
| Règle 11 : `DECLARED_DEPENDENCY` lit les configurations `implementation`, `testImplementation`, … et compare à `gradle.lockfile` | `scripts/quality/check-toolchain-baseline.py:324-326`, `:388-403` |
| `buildscript-gradle.lockfile` n'est contrôlé que pour son existence | `scripts/quality/check-toolchain-baseline.py:372-375` |
| Règle 12 : une seule somme SHA-256 dans tout le fichier suffit | `scripts/quality/check-toolchain-baseline.py:351-352` |
| Greffons déclarés : `java` et `jacoco` (cœur de Gradle, sans version), `org.jetbrains.intellij.platform`, `com.github.spotbugs`, `info.solidsoft.pitest` (forme `id("…") version "…"`) | `minos-intellij/build.gradle.kts:24-34` |
| `settings.gradle.kts` ne déclare aucun greffon (dépôts de `pluginManagement` seulement) | `minos-intellij/settings.gradle.kts:1-8` |
| Le verrou nomme chaque greffon par son marqueur `<id>:<id>.gradle.plugin` et, à côté, l'artefact d'implémentation, dont le groupe et le nom ne se déduisent pas de l'identifiant (`com.github.spotbugs.snom:spotbugs-gradle-plugin`) | `minos-intellij/buildscript-gradle.lockfile:11-12` |
| Toutes les coordonnées du verrou du script de build ont une somme ; onze n'ont pas de JAR (boms, marqueurs, modules multiplateformes Kotlin) mais portent la somme de leur POM ou de leur `.module` | mesure du 2026-12-12 : composants de `verification-metadata.xml` lus par un analyseur XML, comparés ligne à ligne au verrou, aucune coordonnée manquante |
| Les composants 6.5.12 et 6.5.13 du greffon SpotBugs (marqueur et implémentation) ne sont cités que par les métadonnées de vérification | `minos-intellij/gradle/verification-metadata.xml:218-227`, `:265-280` ; `git grep` de ces versions dans le dépôt hors audits et archives : aucun autre résultat |
| Règle 15 : deux expressions sensibles à la casse, appliquées ligne à ligne | `scripts/quality/check-toolchain-baseline.py:543-546`, `:558-559` |
| Les documents de la liste fermée n'écrivent le majeur que sous les formes `Temurin N`, `Temurin **N**` et `eclipse-temurin:N` | `docs/project/governance/STATUS.md:38`, `:324` ; `docs/project/governance/ROADMAP.md:136` ; `docs/developer/TOOLCHAIN_POLICY.md:10` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit propose de traiter les coordonnées sans somme ; il n'y en a aucune | fiche AUD-DEP-19 | mesure ci-dessus | Aucune exception dans la règle : une somme sur n'importe quel artefact suffit |
| La consigne du sprint range les deux constats sous `socle-d-execution` ; les exigences du verrou et des sommes du plugin sont dans `client-intellij` | `openspec/specs/client-intellij/spec.md:158-197` | `openspec/specs/socle-d-execution/spec.md:243-254` | Deux deltas, un par capacité propriétaire |

## Décisions

**D1 — Lire tout le bloc `plugins`, pas seulement les lignes reconnues.** [Décision] Le gate isole chaque bloc `plugins { … }` (accolades comptées hors chaînes et commentaires) et exige que chaque instruction soit reconnue : greffon du cœur sans version, ou `id("…")` / `kotlin("…")` avec une version littérale. Le reste (alias de catalogue, variable, greffon tiers sans version) échoue avec sa ligne. Alternative écartée : une expression qui cherche `id("…") version "…"` et ignore ce qu'elle ne reconnaît pas ; une autre écriture ferait disparaître le contrôle en silence.

**D2 — Comparer par le marqueur.** [Décision] Le marqueur se déduit de l'identifiant, l'implémentation non. Un verrou dont seule l'implémentation est retouchée à la main n'est donc pas vu par la comparaison ; le verrou strict du build l'arrête. Limite écrite dans la docstring.

**D3 — `settings.gradle.kts` comparé au même verrou.** [Décision] Une version de greffon écrite dans `pluginManagement` s'applique au script de build. Un greffon appliqué aux réglages eux-mêmes n'entre pas dans ce verrou : il serait refusé, ce qui oblige à décider de son verrouillage au lieu de l'ajouter sans contrôle.

**D4 — Sommes lues par un analyseur XML.** [Décision] `xml.etree` de la bibliothèque standard : un composant en commentaire ne compte pas et un fichier mal formé échoue. Le fichier est versionné et relu, ce n'est pas une entrée hostile.

**D5 — Retirer les sommes périmées du greffon SpotBugs, marqueur et implémentation.** [Décision] Les quatre composants 6.5.12 et 6.5.13 partent ensemble. Les sommes de l'outil `spotbugs` et des autres composants ne sont pas touchées : des configurations détachées peuvent les résoudre, et la preuve exigerait un build Gradle.

**D6 — Règle 15 : une position après le mot Temurin, pas un nombre de la ligne.** [Décision] Le majeur est le nombre d'un ou deux chiffres qui suit « Temurin », séparé au plus par un tiret, un deux-points de tag, des blancs, un seul retour à la ligne, des marques de gras ou de code et `JDK` ou `JRE`. Les majeurs suivants sont lus tant qu'ils sont joints par `,`, `/`, `ou`, `et`, `or` ou `and`. Un nombre suivi d'un mois, d'une unité de durée, de `bits` ou de `%`, une date et, pour les majeurs suivants, un nombre à décimales ne sont pas lus. Alternative écartée : lire tout nombre de la ligne, refusée pour les faux positifs (dates, Ubuntu 24.04, Maven).

**D7 — La liste de documents reste fermée.** [Décision] Les documents hors liste (dont les relevés datés) peuvent citer un autre majeur à bon droit. La docstring le dit.

## Vérification

`python scripts/quality/check-toolchain-baseline.py` et `python scripts/quality/test_check_toolchain_baseline.py` ; trois mutations de la fiche AUD-DEP-19 rejouées sur une copie ; `openspec validate --all --strict` ; `python scripts/docs/check-capability-dossiers.py` ; `python .claude/scripts/run_gates.py --fast` ; `archgate check`. Le retrait des sommes n'est pas éprouvé par un build Gradle local : les jobs du plugin de la CI le feront sous Linux et Windows.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| client-intellij › Chaque greffon Gradle déclaré par le plugin est verrouillé à sa version | tous | D1, D2, D3 | 1.1, 1.2 | `test_check_toolchain_baseline.py`, classe `GradlePluginLockTest` |
| client-intellij › Chaque coordonnée du verrou des greffons a une somme SHA-256 | tous | D4, D5 | 1.1, 1.2, 1.3 | `test_check_toolchain_baseline.py`, classe `GradlePluginLockTest` |
| socle-d-execution › Le numéro de Temurin écrit dans la documentation courante est celui de la baseline | tous | D6, D7 | 2.1, 2.2 | `test_check_toolchain_baseline.py`, classe `TemurinMentionTest` |

## Questions ouvertes

Aucune.
