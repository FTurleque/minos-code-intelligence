# Design

**Profil :** complet, le verdict d'un contrôle exigé change.

## Contexte

Constat AUD-DEP-23 de l'audit `docs/project/audits/2026-11-15/`, relevé le 2026-12-27. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, sources en ligne lues le 2026-12-28.

| Fait | Preuve |
|---|---|
| `glob` 7.2.3 verrouillé, demandé en `^7.2.0` par scip-python | `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/scip-python-package-lock.json:64`, `:535-536` |
| Dérogation de `glob` par avis, celle d'`undertow-core` par version (`[[PackageOverrides]]`, `vulnerability.ignore`) | les trois `osv-scanner.toml` ; les deux copies de `minos-intellij` sont identiques |
| `undertow-core` 2.4.4.Final, classpath du script de build du plugin seulement | `minos-intellij/buildscript-gradle.lockfile:39`, `minos-intellij/gradle/verification-metadata.xml:679` ; absent de `minos-intellij/gradle.lockfile` |
| `osv-scan` est un contrôle exigé et lit les quatre verrous concernés | `.github/required-checks.json`, `.github/workflows/pr-ci.yml:19-38` |
| Le build de `minos-provider-scip` exclut `osv-scanner.toml` du jar | `minos-provider-scip/pom.xml:58-62` |

Relevé en ligne :

| | `glob` 7.2.3 | `undertow-core` 2.4.4.Final |
|---|---|---|
| Avis | GHSA-c6wh-w8c3-cv3g | GHSA-3x3v-w654-m28m (CVE-2026-3260), sévérité moyenne |
| Plage déclarée | de 14.0.0 inclus à 14.0.6 exclu | GitHub : `< 2.4.0.Beta1`, sans version corrigée ; OSV : toutes les versions, sans borne de fin |
| Rendu par OSV pour la version verrouillée | aucun avis | cet avis, et lui seul |
| Version plus récente utilisable | sans objet ; scip-python 0.6.8, la dernière, demande toujours `^7.2.0` | aucune ; le greffon IntelliJ Platform 2.20.1, qui l'apporte, est aussi le dernier |

Les autres coordonnées des deux verrous npm (61 et 5 paquets), de `gradle.lockfile` (13), de `buildscript-gradle.lockfile` (77)
et de `verification-metadata.xml` (281) n'ont aucun avis.

Dans OSV-Scanner v2.7.0 (`internal/config/config.go`, `shouldIgnoreTimestamp`), une dérogation agit tant que sa date est
postérieure à l'instant présent : au premier instant du 2027-01-15, elle n'agit plus.

Relus le 2026-12-30 au commit `109de59e3` : mêmes faits, mêmes versions. Non lu : la fiche Red Hat de CVE-2026-3260, qui n'était pas lisible le 2026-12-28.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une dérogation dite « en vigueur » n'a plus d'objet | `docs/developer/supply-chain.md:185` | plage actuelle de l'avis | tâches 1.2 et 1.4 |
| « aucune version corrigée » laisse croire que 2.4.4.Final est touchée | raison des deux fichiers, `docs/developer/supply-chain.md:329` | plage de GitHub, qui s'arrête avant 2.4.0.Beta1 | D3 |
| Une seule des deux dérogations est au suivi | `docs/project/audits/2026-11-15/SUIVI.md:372` | trois fichiers `osv-scanner.toml` | tâche 1.4 |

## Exigences couvertes

`audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance : D1, D2, D3.

## Objectifs et non-objectifs

Objectif : aucune PR bloquée le 15 janvier par ces avis, et aucun avis futur masqué. Non-objectif : établir si le code
d'Undertow 2.4.x contient le correctif.

## Responsabilités et frontières des composants

OSV-Scanner lit le `osv-scanner.toml` du dossier de chaque verrou. Aucun script du dépôt ne lit ces fichiers.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, observabilité, performance : non applicables, seuls des fichiers de
configuration et de la prose changent.

## Contrats d'interface

Forme retenue, celle d'OSV-Scanner : `[[IgnoredVulns]]` avec `id`, `ignoreUntil` (D7), `reason`.

## Sécurité et isolation

`undertow-core` s'exécute au plus dans le build du plugin, sur le poste ou le runner ; il n'est pas livré. La nouvelle forme
réduit ce qui est ignoré : un avis publié demain sur 2.4.4.Final fera échouer `osv-scan`.

## Compatibilité, migration et retour arrière

Revenir en arrière consiste à rétablir les fichiers ; rien n'est persisté.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel fichier de dérogation agit sur quel verrou ? | Qualité et gouvernance, Providers, Plugin IntelliJ | `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance | dossier `audit-qualite-code` |
| Activité ou décision | flowchart (activité) | Quand un avis fait-il échouer `osv-scan` ? | Qualité et gouvernance | même exigence | dossier `audit-qualite-code` |
| Séquence nominale et refus | — | Non applicable : décision d'un contrôle, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucun acteur, processus ni service nouveau ; `osv-scan` interroge déjà OSV | — | — | — |

### Quel fichier de dérogation agit sur quel verrou ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance

```mermaid
flowchart LR
  subgraph gouv["Qualité et gouvernance"]
    scan["pr-ci.yml, vulnerability-scan : osv-scan"]
  end
  subgraph prov["Providers : minos-provider-scip"]
    npm["scip-python-package-lock.json, scip-typescript-package-lock.json"]
  end
  subgraph plug["Plugin IntelliJ : minos-intellij"]
    locks["gradle.lockfile, buildscript-gradle.lockfile"]
    w1["osv-scanner.toml"]
    meta["gradle/verification-metadata.xml"]
    w2["gradle/osv-scanner.toml"]
  end
  scan --> npm
  scan --> locks
  scan --> meta
  w1 -->|"GHSA-3x3v-w654-m28m"| locks
  w2 -->|"GHSA-3x3v-w654-m28m"| meta
```

Une dérogation ne vaut que pour les verrous de son dossier, d'où les deux copies. Les verrous npm n'en ont plus : le fichier
qui les accompagnait disparaît.

### Quand un avis fait-il échouer osv-scan ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance

```mermaid
flowchart TD
  A(["OSV rend un avis pour une version verrouillée"]) --> F{"Dérogation dans le dossier du verrou ?"}
  F -->|"non"| KO(["Échec : paquet et avis nommés"])
  F -->|"oui"| I{"Même identifiant d'avis ?"}
  I -->|"non"| KO
  I -->|"oui"| D{"Échéance encore à venir ?"}
  D -->|"non"| KO
  D -->|"oui"| OK(["Avis ignoré, raison affichée"])
```

La deuxième question est ce que le changement ajoute pour `undertow-core` : la forme par version répondait oui pour tout avis.

## Décisions

- **D1.** [Décision] Retirer la dérogation de `glob` sans toucher au verrou. Même cas que `minimatch` le 2026-11-11 (commit `193f8edca`) : l'avis a été restreint après sa publication. Écarté : la renouveler « au cas où », ce qui masquerait un retour de l'avis.
- **D2.** [Proposition] Remplacer `[[PackageOverrides]]` par `[[IgnoredVulns]]` dans les deux copies. Écarté : garder la forme par version, qui ignore tout avis futur sur la même version.
- **D3.** [Proposition] Écrire la raison telle qu'elle est : outil de build non livré ; la plage de GitHub s'arrête avant 2.4.0.Beta1 et OSV, faute de version corrigée déclarée, signale toutes les versions. Ne pas écrire que 2.4.4.Final est corrigée : aucune source lue ne le dit.
- **D4.** [Décision] Échéance au 2027-04-15 (propriétaire, 2026-12-28), trois mois comme la précédente.
- **D5.** [Proposition] Garder l'exclusion `**/osv-scanner.toml` de `minos-provider-scip/pom.xml` : elle évite de livrer une future dérogation.
- **D6.** [Proposition] Juger le scan local sur les avis restants, pas sur le seul code de sortie : avec les `scan-args` exacts, il vaut 127 sans aucun avis, avant comme après le changement (voir « Relevé du 2026-12-30 »). Écarté : ajouter `--no-resolve` à `pr-ci.yml`, hors périmètre.

- **D7.** [Décision] Garder `ignoreUntil` : les deux versions le lisent, et l'échéance est prouvée en v2.7.0. Le passage à `effectiveUntil` se fera dans un changement ultérieur, prouvé en v2.7.1. Écarté : changer de clé sans pouvoir l'essayer, une échéance ignorée rendrait la dérogation sans fin ou sans effet.

## Qualification des capacités

Qualifié en local le 2026-12-30 : aucun avis restant sur l'arbre, échec des trois copies dégradées, en v2.7.0. `osv-scan`, en v2.7.1, reste à constater sur la PR.

## Risques et compromis

- [Un nouvel avis sur `undertow-core` bloque les PR] → effet voulu ; la dérogation se décide avis par avis.
- [L'avis de `glob` est de nouveau élargi] → `osv-scan` le dira ; le mécanisme reste documenté.
- [Fusion après le 14 janvier] → toute PR est rouge entre-temps ; celle-ci reste fusionnable, puisqu'elle corrige la cause.

## Vérification

OSV-Scanner v2.7.0 en local, par Docker, avec les `scan-args` de `pr-ci.yml`, sur l'arbre et sur trois copies ; puis `osv-scan`
sur la PR. L'état de la base OSV change sans prévenir : dater chaque relevé.

### Relevé du 2026-12-30

API OSV et Maven Central, 09:45 UTC : GHSA-c6wh-w8c3-cv3g vise `glob` de 14.0.0 inclus à 14.0.6 exclu (fiche modifiée le
2026-12-21), aucun avis pour 7.2.3 ; GHSA-3x3v-w654-m28m est le seul avis rendu pour `undertow-core` 2.4.4.Final (fiche modifiée
le 2026-09-10, `last_known_affected_version_range` `< 2.4.0.Beta1`, aucune borne de fin) ; 2.4.4.Final est la dernière version publiée.

OSV-Scanner v2.7.0 (`ghcr.io/google/osv-scanner`, digest `sha256:4f3b7e2c64b9d38a5febc5a7e4a3dfef1d1362f726dea7a2ef4762b46469fcd0`),
`scan source` avec les `scan-args` de `pr-ci.yml`, arbre extrait par `git archive` et monté en lecture seule, 09:46 à 09:50 UTC :

| Arbre | Résultat | Code |
|---|---|---|
| Origine, dérogations actuelles | aucun avis restant ; « has unused ignores: GHSA-c6wh-w8c3-cv3g » pour le fichier du provider | 127 |
| Sans aucun `osv-scanner.toml` | GHSA-3x3v-w654-m28m seul, sur `buildscript-gradle.lockfile` et `verification-metadata.xml` | 1 |
| Corrigé | aucun avis restant ; « GHSA-3x3v-w654-m28m and 1 alias have been filtered out because: » suivi de la raison, deux fois | 127 |
| Corrigé, avec `--no-resolve` en plus | « No issues found », même avis filtré | 0 |
| Dérogation nommant un autre avis | `undertow-core` 2.4.4.Final et GHSA-3x3v-w654-m28m, deux fois | 1 |
| Échéance au 2026-12-30 | `undertow-core` 2.4.4.Final et GHSA-3x3v-w654-m28m, deux fois | 1 |

Sources lues dans les six cas : `scip-python-package-lock.json` (61 paquets), `scip-typescript-package-lock.json` (5),
`gradle.lockfile` (13), `buildscript-gradle.lockfile` (77), `verification-metadata.xml` (281) et les `pom.xml`.

Le code 127 ne vient pas d'un avis : la résolution transitive des `pom.xml` cherche les modules `com.minos` en version de
développement, qui ne sont pas publiés, et l'analyse se dit incomplète. Il existait avant ce changement.

### Ce que montre la CI

Journal du run 52534134921 (job 162534903138, `main` au commit `cf07f733a`, 2026-12-29), relu le 2026-12-30, avant ce changement :

- La CI lance OSV-Scanner **v2.7.1** (image `osv-scanner-action:v2.7.1`), comme le dit le commentaire de `pr-ci.yml:21`. Les essais locaux sont en v2.7.0.
- v2.7.1 lit `ignoreUntil`, mais le déclare déprécié au profit d'`effectiveUntil`, que `[[IgnoredVulns]]` ne connaît pas en v2.7.0 : voir D7.
- La résolution transitive y échoue pour les 13 mêmes modules et le scanner sort aussi en 127. L'étape continue, le rapporteur lit le JSON et rend « No issues found », le job est vert.

Ce que le job juge dans le reactor :

- **Établi.** Les `pom.xml` sont lus sans les dépendances transitives de 13 modules. « Filtered 6 local/unscannable package/s » figure dans le journal de la CI et en local. En v2.7.0, `--all-packages` montre exactement six entrées sans version, toutes des dépendances directes dont la version vient d'un BOM importé ; écrire la version de l'une d'elles dans une copie fait tomber le compte à cinq. Trois autres dépendances directes, dont le module donne la version par une propriété du POM parent, n'apparaissent pas du tout ; écrite en clair dans une copie, la version de l'une d'elles la fait apparaître.
- **Non établi.** La CI ne nomme pas les six entrées filtrées : leur identité y est déduite du même compte et du même nombre de paquets par `pom.xml`. La cause dans le code d'OSV-Scanner n'a pas été lue.

Ces dépendances relèvent d'OWASP Dependency-Check, lancé à la demande par `code-audit.yml` sur le classpath que Maven résout. Étendre
le contrôle de PR est hors périmètre. Aucun des verrous que visent les dérogations n'est concerné : ils sont lus en entier.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md` (« Verrous npm », puce « OSV » des verrous Gradle), dossier `audit-qualite-code`, suivi de l'audit.

Bilan du 2026-12-30 : `supply-chain.md`, le dossier et le commentaire de `.github/workflows/pr-ci.yml` sont faits. Restent le
suivi de l'audit, écrit en fin de campagne, et, à l'archivage, le déplacement dans « Traçabilité » de la ligne de « Exigences à
rattacher à l'archivage ».

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance | Avis dérogé | D2, D4, D6, vue d'activité | 1.3, 1.5 | « Relevé du 2026-12-30 », lignes « Corrigé » ; verdict d'`osv-scan` à constater sur la PR |
| même exigence | Autre avis de la même version | D2, vue d'activité | 1.3 | « Relevé du 2026-12-30 », « Dérogation nommant un autre avis » |
| même exigence | Échéance atteinte | vue d'activité | 1.3 | « Relevé du 2026-12-30 », « Échéance au 2026-12-30 » |
| même exigence | Dérogation devenue inutile | D1, vue de composants | 1.2, 1.5 | « Relevé du 2026-12-30 », ligne « Corrigé » et sources lues |

## Questions ouvertes

Aucune.
