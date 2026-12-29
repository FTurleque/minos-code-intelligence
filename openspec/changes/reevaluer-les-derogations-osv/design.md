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

Non mesuré : OSV-Scanner n'a pas été exécuté pour cette spécification ; la fiche Red Hat de CVE-2026-3260 n'était pas lisible.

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

Forme retenue, celle d'OSV-Scanner : `[[IgnoredVulns]]` avec `id`, `ignoreUntil`, `reason`.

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

## Qualification des capacités

Qualifié en local quand le scan de l'arbre passe et que les trois copies dégradées ont échoué ; `osv-scan` le confirme sur la PR.

## Risques et compromis

- [Un nouvel avis sur `undertow-core` bloque les PR] → effet voulu ; la dérogation se décide avis par avis.
- [L'avis de `glob` est de nouveau élargi] → `osv-scan` le dira ; le mécanisme reste documenté.
- [Fusion après le 14 janvier] → toute PR est rouge entre-temps ; celle-ci reste fusionnable, puisqu'elle corrige la cause.

## Vérification

OSV-Scanner v2.7.0 en local, par Docker, avec les `scan-args` de `pr-ci.yml`, sur l'arbre et sur trois copies ; puis `osv-scan`
sur la PR. L'état de la base OSV change sans prévenir : dater chaque relevé.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md` (« Verrous npm », puce « OSV » des verrous Gradle), dossier `audit-qualite-code`, suivi de l'audit.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance | Avis dérogé | D2, D4, vue d'activité | 1.3, 1.5 | manquante : sortie d'OSV-Scanner |
| même exigence | Autre avis de la même version | D2, vue d'activité | 1.3 | manquante : copie dégradée |
| même exigence | Échéance atteinte | vue d'activité | 1.3 | manquante : copie dégradée |
| même exigence | Dérogation devenue inutile | D1, vue de composants | 1.2, 1.5 | manquante : sortie d'OSV-Scanner |

## Questions ouvertes

Aucune.
