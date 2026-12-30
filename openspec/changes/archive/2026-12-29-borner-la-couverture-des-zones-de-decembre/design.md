**Profil :** complet — la décision d'un gate change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : Qualité et gouvernance. Le mécanisme du gate ne change pas, seulement ses tables et son auto-test.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| `NewFileOwner` et `ProcessAccount` sont dans un scope, sans plancher de classe | `scripts/quality/check-jacoco.py:229`, `:233-246` |
| Les zones gardées par l'auto-test s'arrêtent à novembre | même fichier, `ZONE_SCOPES` `:416-432` |
| Les minimums de frontière ne citent pas ces classes | même fichier, `TRUST_BOUNDARY_MINIMUMS` `:456-463` |
| Un plancher de classe est un nombre unique, valable sur les deux systèmes | même fichier, `:664-675` |
| Les deux tables ne sont contrôlées que par l'auto-test, joué dans `invariants` | `.github/workflows/pr-ci.yml:267` |
| `python scripts/quality/check-jacoco.py --self-test` : 31 scénarios verts | exécuté le 28 décembre 2026 |
| Le rapport agrégé de chaque système est publié 14 jours | `.github/workflows/pr-ci.yml:620-628` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Des zones postérieures à la mesure de référence n'ont que `global` | table des scopes | esprit de l'exigence, dont le texte n'énumère que trois zones | Étendre l'énumération et la table |
| L'audit propose un plancher pour quatre classes | constat AUD-TST-30 | `NetworkRemote`, livré ensuite, décide quel remote est rendu | L'ajouter |

## Exigences couvertes

- controles-de-fusion › Les zones créées après la mesure de référence sont sous un scope nominatif : D1, D2.
- controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal : D3, D4.

## Objectifs et non-objectifs

Objectif : que la perte des tests d'une de ces zones rougisse la CI. Non-objectif : relever la couverture.

## Responsabilités et frontières des composants

`check-jacoco.py` porte les tables, `jacoco_gate_self_test.py` les éprouve. Aucun nouveau script, aucun câblage nouveau.

## Modèle de domaine et invariants

Contenu des scopes ; un préfixe sans classe dans le rapport fait échouer le gate, donc aucune interface sans code n'y figure.

| Scope | Préfixes (`com/minos/…`) | Planchers de classe |
|---|---|---|
| `snapshot-change-analysis` | `application/SnapshotFreshness`, `impact/ChangeImpact`, `output/SnapshotFreshnessRenderer`, `output/ChangeImpactResultRenderer`, `cli/command/ChangeImpactCommand` | aucun |
| `architecture-rules` | `architecture/ArchitectureRule`, `architecture/ArchitectureRulesReader`, `architecture/ArchitectureCheckReport`, `architecture/ArchitectureViolation`, `architecture/ModuleCycles`, `application/ProjectHotspot`, `output/ArchitectureCheckResultRenderer`, `output/HotspotResultRenderer`, `cli/command/ArchitectureCheckCommand`, `cli/command/HotspotsCommand` | `ArchitectureRulesReader` |
| `git-activity-rendering` | `output/GitActivityRenderer`, `output/IdentityMask` | `IdentityMask` |
| `m25-remote-distributed-indexing` (existant) | ajout de `integration/git/NetworkRemote` | `NetworkRemote`, `NewFileOwner`, `ProcessAccount` |

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable : un verdict par exécution.

## Contrats d'interface

`jacoco-gate.json` gagne trois entrées de scope, au format existant.

## Persistance et intégrité

Non applicable : aucun état conservé.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Les quatre classes de la seconde exigence décident de ce qui sort d'un dépôt non fiable, ou de la confiance accordée à son propriétaire. Leur minimum est contrôlé comme celui de `TrustedRepositoryOpening`.

## Erreurs et reprise

Messages existants : scope non déclaré, classe absente des préfixes, plancher absent, plancher sous le minimum.

## Observabilité

La mesure de chaque scope et de chaque classe est écrite dans `jacoco-gate.json`.

## Performance et mesure

[Existant vérifié] Rapport agrégé `target/site/jacoco-aggregate/jacoco.xml` des artefacts `pr-validation-Linux-1` et `pr-validation-Windows-1` du run 52184076518 (`main`, commit `010973bbd`, 28 décembre 2026), lignes et branches couvertes sur total, classes imbriquées comprises :

| Scope ou classe | Linux, lignes | Linux, branches | Windows, lignes | Windows, branches | Plancher lignes / branches |
|---|---:|---:|---:|---:|---:|
| `snapshot-change-analysis` | 277/278 (0,996) | 117/124 (0,944) | 277/278 | 117/124 | 0,97 / 0,92 |
| `architecture-rules` | 424/429 (0,988) | 133/134 (0,993) | 424/429 | 133/134 | 0,96 / 0,97 |
| `git-activity-rendering` | 70/70 (1,000) | 31/32 (0,969) | 70/70 | 31/32 | 0,98 / 0,93 |
| `ArchitectureRulesReader` | 83/87 (0,954) | 48/48 (1,000) | 83/87 | 48/48 | 0,90 / 0,95 |
| `IdentityMask` | 20/20 (1,000) | 21/22 (0,955) | 20/20 | 21/22 | 0,95 / 0,90 |
| `NetworkRemote` | 113/113 (1,000) | 166/168 (0,988) | 113/113 | 166/168 | 0,95 / 0,93 |
| `NewFileOwner` | 29/30 (0,967) | 6/10 (0,600) | 29/30 | 6/10 | 0,91 / 0,50 |
| `ProcessAccount` | 17/25 (0,680) | 11/14 (0,786) | 20/25 (0,800) | 12/14 (0,857) | 0,63 / 0,71 |

- Les 18 préfixes ajoutés désignent chacun au moins une classe dans les deux rapports ; `NewFileOwner` et `ProcessAccount` étaient déjà déclarés.
- Ce run précède les tests ajoutés par `prouver-les-bornes-et-le-masque-des-sorties` et `prouver-la-lecture-du-compte-sous-windows`, intégrés depuis. Entre les deux, le seul code de production mesuré qui change est la visibilité de `ProcessAccount#token` : les planchers sont prudents.
- Minimums de frontière, sous le plancher de classe : `IdentityMask` 0,90 / 0,85, `NetworkRemote` 0,90 / 0,88, `NewFileOwner` 0,85 / 0,45, `ProcessAccount` 0,58 / 0,65.
- Avec `NetworkRemote`, `m25-remote-distributed-indexing` mesure 0,878 / 0,766 sous Linux et 0,879 / 0,766 sous Windows ; ses planchers ne bougent pas.
- Gate rejoué sur ces rapports, chacun sur son système : `MINOS JACOCO GATE SUCCESS` sous Windows (Python 3.13, `--skip-scope m29-backend-routing`, et `--skip-scope m30-postgresql-pgvector` comme dans la CI) et sous Linux (image `python:3.13-slim`, `--skip-scope m29-backend-routing`) ; les trois scopes et les cinq classes sont `PASS`.

## Compatibilité, migration et retour arrière

Aucune. Un plancher ne s'abaisse ensuite qu'avec une raison écrite dans le suivi de l'audit en cours.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel scope juge quelle zone, et qui garde la table ? | Qualité et gouvernance | les deux exigences | aucune : la liste des scopes vit dans `docs/developer/quality-gates.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : gate ; sa vue d'activité la remplace | | | |
| Activité ou décision | flowchart (activité) | Quand la table des scopes est-elle refusée ? | Qualité et gouvernance | controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal | `docs/architecture/diagrams/capacites/controles-de-fusion.md`, vue V21, à côté de « Comment un scope de couverture est-il jugé sur le système courant ? » |
| Domaine | classDiagram (UML) | Non applicable : aucun type public, port ni record n'est ajouté ou modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ni schéma n'est touché | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance entre modules ou packages ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande, opération ni outil MCP n'est ajouté | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus, conteneur ni port réseau | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Quel scope juge quelle zone, et qui garde la table ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible (pointillés) · Exigences : controles-de-fusion › Les zones créées après la mesure de référence sont sous un scope nominatif ; controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal

```mermaid
flowchart LR
  verify["jobs Verify : rapport agrégé"] --> gate["check-jacoco.py"]
  gate --> glob["global"]
  gate --> m25["m25-remote-distributed-indexing"]
  gate -.-> s1["snapshot-change-analysis"]
  gate -.-> s2["architecture-rules"]
  gate -.-> s3["git-activity-rendering"]
  m25 -.->|"planchers de classe"| c1["NetworkRemote, NewFileOwner, ProcessAccount"]
  s2 -.->|"plancher de classe"| c2["ArchitectureRulesReader"]
  s3 -.->|"plancher de classe"| c3["IdentityMask"]
  inv["job invariants : jacoco_gate_self_test.py"] --> tables["ZONE_SCOPES et TRUST_BOUNDARY_MINIMUMS"]
  tables --> gate
```

### Quand la table des scopes est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible, même règle qu'aujourd'hui sur plus de classes · Exigences : controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal ; controles-de-fusion › Les zones créées après la mesure de référence sont sous un scope nominatif

```mermaid
flowchart TB
  e["entrée de ZONE_SCOPES ou de TRUST_BOUNDARY_MINIMUMS"] --> s{"scope déclaré ?"}
  s -->|"non"| ko["refus : scope nommé, et la classe s'il y en a une"]
  s -->|"oui"| c{"classe nommée par l'entrée ?"}
  c -->|"non"| ok["entrée acceptée"]
  c -->|"oui"| p{"classe dans les préfixes ?"}
  p -->|"non"| ko
  p -->|"oui"| f{"plancher de classe présent ?"}
  f -->|"non"| ko
  f -->|"oui"| m{"minimum déclaré et plancher inférieur ?"}
  m -->|"oui"| ko
  m -->|"non"| ok
```

## Décisions

### D1 — Trois scopes par fonction

[Décision de conception] Un scope unique laisserait une zone se cacher derrière une autre ; un scope par classe ferait trop de seuils. Les rendus et les commandes suivent la fonction qu'ils servent.

### D2 — Une liste explicite, pas de règle générale

[Décision de conception] Exiger un scope pour toute classe nouvelle imposerait un seuil à des classes triviales. Une zone nouvelle continue d'entrer dans `ZONE_SCOPES` par une décision relue. Réversible.

### D3 — Quatre classes au rang de frontière de confiance

[Décision de conception] `IdentityMask`, `NetworkRemote`, `NewFileOwner` et `ProcessAccount` entrent dans `TRUST_BOUNDARY_MINIMUMS`. `ArchitectureRulesReader` lit un fichier de l'opérateur : un plancher de classe par `ZONE_SCOPES` suffit.

### D4 — Aucun chiffre avant la mesure

[Décision de conception] Planchers tirés du rapport agrégé des deux systèmes, sur le run vert 52184076518 de `main` (commit `010973bbd`). Il précède les tests des deux changements préalables, qui ne peuvent qu'élever la mesure : les planchers sont prudents. Règle : scope = mesure moins 2 points, par système si les mesures diffèrent, ou moins une branche entière si elle pèse plus (`git-activity-rendering`, 32 branches) ; classe = plus basse des deux mesures moins environ 5 points. Le minimum de frontière se place sous le plancher de classe, comme pour les classes déjà gardées. `ProcessAccount` a du code propre à chaque système : la plus basse mesure est la seule valable partout.

## Qualification des capacités

Le gate est qualifié sur les deux systèmes ; les planchers le seront par le premier run de la PR.

## Risques et compromis

Une petite classe varie beaucoup pour une ligne : la marge de 5 points par classe est gardée, et élargie à une ligne ou une branche entière si 5 points pèsent moins.

[Existant vérifié] Limite acceptée : retirer de la table un préfixe sans plancher de classe, par exemple `output/HotspotResultRenderer`, n'est pas détecté. `missing_zone_declarations` (`scripts/quality/check-jacoco.py:435`) ne contrôle que l'existence du scope et les classes à plancher ; la classe retirée retombe sous le seul `global`. Ce retrait est une édition visible de la table, à la charge de la relecture. La classe renommée ou supprimée, elle, reste détectée comme préfixe mort.

## Vérification

Preuve par mutation de la tâche 3.3, sur `scripts/quality/check-jacoco.py`, chaque cas joué seul sur le fichier d'origine, restauré à l'octet à la fin : 21 retraits, 21 auto-tests rouges.

| Retrait | Cas | Premier refus |
|---|---|---|
| Un scope ôté de `SCOPES` | `snapshot-change-analysis`, `architecture-rules`, `git-activity-rendering` | table réelle : `scope not declared` |
| Une classe à plancher ôtée des préfixes | `ArchitectureRulesReader`, `IdentityMask`, `NetworkRemote`, `NewFileOwner`, `ProcessAccount` | table réelle : `not declared in prefixes` |
| Une classe ôtée de `prefixMinimums` | les cinq mêmes | table réelle : `has no class floor` |
| Une entrée ôtée de `ZONE_SCOPES` | les trois scopes, puis `ArchitectureRulesReader` | la copie privée du scope ou du plancher n'est plus refusée |
| Une entrée ôtée de `TRUST_BOUNDARY_MINIMUMS` | `IdentityMask`, `NetworkRemote`, `NewFileOwner`, `ProcessAccount` | la copie sans plancher n'est plus refusée |

`python scripts/quality/check-jacoco.py --self-test`, puis le gate sur les deux rapports agrégés téléchargés, chacun sur son système. La série complète des gates est lancée par le pilote de la campagne sur le résultat intégré. Les jobs « Verify » le confirment après le push.

## Documentation durable à mettre à jour

`docs/developer/quality-gates.md`, sections « Frontières de confiance » et « Couverture globale et planchers par système » ; dossier `controles-de-fusion.md`.

Bilan de la tâche 5.3 : `docs/developer/quality-gates.md`, `controles-de-fusion.md` (vue V21, traçabilité, exigence à rattacher) et le nombre de vues de l'index des dossiers sont à jour. Reste à l'archivage : déplacer la ligne de l'exigence nouvelle dans la traçabilité du dossier.

## Statut du constat d'audit

| Constat | Statut | Preuve |
|---|---|---|
| AUD-TST-30 | Traité par ce changement, à confirmer par les jobs « Verify » de la pull request | tableau des mesures, auto-test à 48 scénarios, 21 mutations refusées |

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Les zones créées après la mesure de référence sont sous un scope nominatif | Les zones de décembre 2026 sont évaluées | D1, D4 | 1.1, 2.2 | `jacoco-gate.json` des deux rapports de 1.1 : trois scopes `PASS` sur chaque système (« Performance et mesure ») |
| même exigence | Une zone de décembre perd son scope ; Le lecteur de règles perd son plancher | D2, activité | 2.1, 2.2, 3.3 | `scripts/quality/jacoco_gate_self_test.py#run_self_test`, scénarios 32 à 35 |
| controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal | Table réelle ; Plancher retiré ; Classe retirée du scope ; Plancher abaissé | D3, activité | 3.1, 3.2, 3.3 | `scripts/quality/jacoco_gate_self_test.py#run_self_test`, scénarios 21 (table réelle) et 36 à 47 |
| même exigence | Érosion cachée par le scope | D3 | 3.1, 3.2 | `scripts/quality/jacoco_gate_self_test.py#run_self_test`, scénario 48 : rapport synthétique jugé par le scope de la table réelle |

Les scénarios repris sans changement gardent leurs preuves dans le dossier de capacité.

## Questions ouvertes

Aucune : la valeur des planchers est fixée par la mesure de la tâche 1.1 selon D4.
