# Design

**Profil :** complet, deux gates changent.

## Contexte

Constats AUD-DOC-07 et AUD-DOC-14 (date) de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Le README raconte la 1.0.1 et en fait le titre de l'installation | `README.md:25-35`, `:77`, `:143` |
| Le README nomme déjà la 1.3.0 et sa note, à la bonne date | `README.md:15`, `:39`, `:194` |
| Le guide se date du 10 août et finit sur la release 1.0.1 | `docs/user/production-installation.md:7`, `:562-574` |
| Son exemple fixe la 1.0.1, puis fait vérifier une attestation que seules les releases à partir de la 1.3.0 portent | `docs/user/production-installation.md:67`, `:74` ; `docs/project/governance/STATUS.md:284` |
| Commandes et noms figés : sept lignes, aucune autre dans `docs/user/` | `docs/user/installation.md:89`, `:94`, `:109`, `:127` ; `docs/user/cli.md:585` ; `docs/user/mcp.md:781` ; `docs/user/production-installation.md:67` |
| Repères de la 1.0.1 exigés dans le README | `scripts/docs/check-current-docs.py:88-91` |
| Date et SHA de la 1.0.1 exigés dans les deux pages | `scripts/docs/product-facts.py:192-196` |
| Chaque section de release de l'état du projet a la même phrase de date | `docs/project/governance/STATUS.md:227`, `:242`, `:257`, `:273` |
| La feuille de route date la 1.2.0 du 30 août | `docs/project/governance/ROADMAP.md:268` |
| Ces gates passent avec ces défauts | `check-current-docs.py` et `product-facts.py --check`, code 0 |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Date de la 1.2.0 | `ROADMAP.md` : 30 août | `STATUS.md`, `README.md`, note 1.2.0 : 31 août | groupe 1 |
| Le skill de release déplace le lien « dernière release » dans la PR qui précède le tag | `.claude/skills/minos-release-promotion/SKILL.md:24` | la section de `STATUS.md` porte le SHA publié et s'écrit après | D4, groupe 2 |

## Exigences couvertes

- `chaine-de-livraison` › Le README et le guide d'installation présentent la dernière release publiée : D1, D2, D4
- `chaine-de-livraison` › Les dates de release de la feuille de route et du README sont celles de l'état du projet : D1
- `chaine-de-livraison` › Une commande de la documentation utilisateur ne fige aucune version publiée : D3

## Objectifs et non-objectifs

Objectif : ajouter une section de release à `STATUS.md` rougit la CI tant que les pages d'accueil ne suivent pas. Non-objectif : prouver que `STATUS.md` connaît le dernier tag ; la commande de « Chaque release publiée a sa note de version » s'en charge, à la main.

## Responsabilités et frontières des composants

`check-current-docs.py` gagne un validateur appelé par `evaluate`, donc aussi par `check-current-docs-vertical-extension.py`, qui rejoue cette évaluation. `product-facts.py` garde la dérivation de la date et du SHA de la 1.0.1 depuis `STATUS.md` et les compare à la note 1.0.1 au lieu des deux pages. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, sécurité, observabilité, performance : non applicables, les gates lisent des fichiers versionnés et rendent un verdict.

## Contrats d'interface

Un refus écrit sur stderr le document, la ligne s'il y en a une, la valeur lue et la valeur attendue, code 1. Forme lue dans `STATUS.md` : un titre `## Release X.Y.Z`, puis dans la section « a été publiée le **J mois AAAA** ».

## Compatibilité, migration et retour arrière

Les liens entrants vers les titres renommés sont contrôlés par `check-archived-change-links.py`. Retour arrière : annuler le commit ; aucune donnée produite.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel gate lit quelle page, et où est la référence ? | Qualité et gouvernance, documentation | les trois exigences | dossier `chaine-de-livraison` |
| Activité ou décision | flowchart (activité) | Quand une page d'accueil est-elle refusée ? | Qualité et gouvernance | les trois exigences | dossier `chaine-de-livraison` |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quel gate lit quelle page, et où est la référence ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `chaine-de-livraison` › Le README et le guide d'installation présentent la dernière release publiée ; › Les dates de release de la feuille de route et du README sont celles de l'état du projet ; › Une commande de la documentation utilisateur ne fige aucune version publiée

```mermaid
flowchart LR
  subgraph reference["Référence"]
    STATUS["STATUS.md : sections Release X.Y.Z"]
  end
  subgraph gates["Job invariants"]
    CCD["check-current-docs.py"]
    PF["product-facts.py --check"]
  end
  subgraph pages["Pages contrôlées"]
    README["README.md"]
    GUIDE["production-installation.md"]
    ROADMAP["ROADMAP.md : tableau Livré"]
    USER["docs/user/*.md"]
    N101["release-notes/1.0.1.md"]
  end
  CCD -.->|"cible : dernière release et dates"| STATUS
  PF -->|"date et SHA de la 1.0.1"| STATUS
  CCD -.->|"cible : version, date, note, titres"| README
  CCD -.->|"cible : version, date, note, titres"| GUIDE
  CCD -.->|"cible : dates"| ROADMAP
  CCD -.->|"cible : aucune version figée"| USER
  CCD -->|"repères de la 1.0.1"| N101
  PF -.->|"cible : date et SHA de la 1.0.1"| N101
```

Trait pointillé : lecture ajoutée. Les lectures de la 1.0.1 dans `README.md` et `production-installation.md` disparaissent.

### Quand une page d'accueil est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les mêmes

```mermaid
flowchart TD
  S(["STATUS.md"]) --> R{"Au moins une section Release, chacune datée ?"}
  R -->|"non"| KO(["Refus : document, valeur lue, valeur attendue"])
  R -->|"oui"| L["Dernière release : version la plus haute"]
  L --> P{"README et guide : version, date et note présentes ?"}
  P -->|"non"| KO
  P -->|"oui"| T{"Aucun titre ni ligne « dernière release » d'une autre version ?"}
  T -->|"non"| KO
  T -->|"oui"| D{"Dates du README et du tableau Livré égales, une ligne par release ?"}
  D -->|"non"| KO
  D -->|"oui"| V{"Aucune version figée dans docs/user et le README ?"}
  V -->|"non"| KO
  V -->|"oui"| OK(["Accepté"])
```

Les versions se comparent comme des triplets d'entiers : 1.10.0 suit 1.9.0.

## Décisions

- **D1.** [Décision] La dernière release se lit dans `STATUS.md`, déjà déclaré synthèse de l'état courant. Écarté : `git tag`, qui dépend d'un clone avec ses tags et ne donne pas la date écrite.
- **D2.** [Décision] Les repères de la 1.0.1 restent exigés dans `STATUS.md`, la feuille de route et la note 1.0.1, où ils sont de l'historique. Le README garde sa liste de versions datées, qui n'est pas un titre.
- **D3.** [Décision] La règle des versions figées lit des formes fermées et non toute version : « Depuis 1.0.1 » en prose est un fait daté légitime. Limite déclarée : une version figée sous une autre forme n'est pas vue.
- **D4.** [Décision] Le lien et la version du README se mettent à jour dans la même PR que la section de `STATUS.md`, après la publication. Le skill de release est corrigé en ce sens.
- **D5.** [Décision] La date retenue est celle de Paris, comme dans trois documents sur quatre.

Primitives cherchées : `literal_gate.check` et `STRUCTURED_MUTATIONS` portent déjà les règles structurées et leurs mutations ; aucune dépendance nouvelle.

## Qualification des capacités

Qualifiée quand l'auto-test est vert sous Linux par la CI et sous Windows en local.

## Risques et compromis

- Une PR de release oubliée laisse les pages d'accueil justes mais en retard d'un tag → limite déclarée, contrôle manuel existant.
- Le guide est aussi modifié par `decrire-le-choix-exclusif-du-backend-mcp`, `documenter-les-reglages-de-configuration` et `relire-arc42-contre-le-code` → sections différentes, rebase simple.

## Vérification

`python scripts/docs/check-current-docs.py --self-test`, `python scripts/quality/check-current-docs-vertical-extension.py --self-test`, `python scripts/docs/test_product_facts.py`, puis `python .claude/scripts/run_gates.py`. Non vérifiable localement : la commande `gh attestation verify` sur un livrable téléchargé, que ce changement ne modifie pas.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/chaine-de-livraison.md` et son index, `docs/developer/quality-gates.md`, `.claude/skills/minos-release-promotion/SKILL.md`, `README.md`, `docs/project/governance/ROADMAP.md`, les pages citées de `docs/user/`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `chaine-de-livraison` › Le README et le guide d'installation présentent la dernière release publiée | Page restée sur une release antérieure | D1, activité | 1.1, 1.3 | `check-current-docs.py`, mutations de `LATEST_RULE` : version, date, puis note retirée de chaque page ; 99.10.0 après 99.9.0 dans `STATUS.md` |
| idem | Titre d'une autre version | D2, activité | 1.1, 1.3 | `check-current-docs.py`, mutations de `TITLE_RULE` : un titre 1.0.1 par page |
| idem | Autre version annoncée comme dernière release | D2, activité | 1.1, 1.3 | `check-current-docs.py`, mutations de `ANNOUNCED_RULE` : les deux lignes du README, une ligne du guide |
| idem | Release de l'état du projet illisible | D1, activité | 1.1, 1.3 | `check-current-docs.py`, mutations de `STATUS_RULE` : aucune section, sans date, en double, version illisible, titre presque juste |
| idem | Dépôt après correction | composants | 1.2, 1.4 | `check-current-docs.py`, `product-facts.py --check`, `test_product_facts.py` (`FirstPublishedReleaseTest`) |
| `chaine-de-livraison` › Les dates de release de la feuille de route et du README sont celles de l'état du projet | Date différente ; Release absente ou en double | D1, D5 | 1.1, 1.3 | `check-current-docs.py`, mutations de `DATES_RULE` : 30 août dans chaque document ; ligne 1.3.0 absente, puis en double |
| idem | Release sans section | D1 | 1.4 | `check-current-docs.py` sur le dépôt : la 1.0.0 n'a pas de section |
| `chaine-de-livraison` › Une commande de la documentation utilisateur ne fige aucune version publiée | Version figée | D3 | 1.1, 1.3 | `check-current-docs.py`, mutations de `FROZEN_RULE`, une par forme |
| idem | Ligne de développement ; Note d'une version publiée | D3 | 1.4 | `check-current-docs.py` sur le dépôt |

Chaque mutation déclare la page, la ligne ou la version que le refus doit nommer ; le numéro de ligne est calculé pour les titres, les annonces et les versions figées : `literal_gate.py` le contrôle, couvert par `test_literal_gate.py`. Aucune preuve manquante.

## Pour le suivi de l'audit

| Constat | Statut à reporter | Preuve |
|---|---|---|
| AUD-DOC-07 | implémenté ; archivage par le pilote de la campagne | `scripts/docs/check-current-docs.py`, règles `LATEST_RULE`, `TITLE_RULE`, `ANNOUNCED_RULE` et `FROZEN_RULE` ; `README.md`, `docs/user/production-installation.md`, `docs/user/installation.md`, `docs/user/cli.md`, `docs/user/mcp.md` |
| AUD-DOC-14, part « pages d'accueil » (date de la 1.2.0) | implémenté ; archivage par le pilote de la campagne. Reste : le plan de l'explorateur, porté par `reconcilier-l-etat-du-projet-et-le-registre-des-risques` | `scripts/docs/check-current-docs.py`, règle `DATES_RULE` ; `docs/project/governance/ROADMAP.md`, tableau « Livré » |

## Questions ouvertes

Aucune.
