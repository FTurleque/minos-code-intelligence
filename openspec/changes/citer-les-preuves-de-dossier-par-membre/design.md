# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-QUA-32 de l'audit `docs/project/audits/2026-11-15/`. Les six citations du constat ont été corrigées par
`completer-les-vues-des-capacites` ; la cause demeure.

## État vérifié au HEAD

[Existant vérifié] au commit `13af5ebb1`. Mesures lues par script, sans exécution des auto-tests.

| Fait | Preuve |
|---|---|
| Les membres ne sont lus que dans les lignes de la traçabilité | `scripts/docs/check-capability-dossiers.py:485` |
| `path:line` est une forme admise par la règle 6 | docstring de `scripts/docs/check-capability-dossiers.py` |
| Pour un fichier autre que Java, Kotlin, Python et JavaScript, le membre est cherché comme mot entier | `member_problem` du même script |
| Le guide propose encore `chemin:ligne` dans un dossier | `docs/developer/openspec-detailed-uml.md:106` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Forme d'une preuve de dossier | `openspec/config.yaml` : `chemin#membre` plutôt que `chemin:ligne` | guide et gate : les deux | groupes 1 et 3 |

## Exigences couvertes

`controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier : D1 à D4.

## Objectifs et non-objectifs

Objectif : une preuve de dossier ne périme plus par simple insertion de lignes. Non-objectif : juger ce que la preuve prouve.

## Responsabilités et frontières des composants

Deux règles dans `check-capability-dossiers.py`, qui réutilisent `CODE`, `proof_members` et `member_problem`.

## Sections non applicables

Modèle de domaine, persistance, transactions, sécurité, observabilité, performance, migration : non applicables, le gate
lit des fichiers du dépôt et rend un verdict.

## Contrats d'interface

Un refus s'écrit avec le dossier, sa ligne et la citation ; code 1. La forme `path:line` disparaît de la règle 6.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Que lit le gate dans un dossier ? | Qualité et gouvernance | `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier | dossier `controles-de-fusion` |
| Activité ou décision | flowchart (activité) | Quand une citation est-elle refusée ? | Qualité et gouvernance | idem | dossier `controles-de-fusion` |
| Séquence nominale et refus | — | Non applicable : gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Que lit le gate dans un dossier ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; pointillé : cible · Exigences : `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier

```mermaid
flowchart LR
  subgraph DOS["Dossier de capacité"]
    TR["Traçabilité"]
    VU["Vues"]
    EC["Écarts et autres sections"]
  end
  G["check-capability-dossiers.py"]
  SRC["Fichiers cités du dépôt"]
  G -->|"chemins et membres"| TR
  G -.->|"lignes interdites, membres"| VU
  G -.->|"lignes interdites, membres"| EC
  G -->|"définitions"| SRC
```

La traçabilité reçoit aussi l'interdiction des lignes ; seules les lectures nouvelles sont en pointillé.

### Quand une citation est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier

```mermaid
flowchart TD
  C(["Texte entre accents graves, hors bloc de code"]) --> F{"Nom de fichier suivi de deux-points et d'un nombre ?"}
  F -->|"oui"| KO(["Refusée, dossier et ligne"])
  F -->|"non"| M{"Forme chemin#membre ?"}
  M -->|"non"| OK(["Acceptée"])
  M -->|"oui"| D{"Une seule définition ?"}
  D -->|"oui"| OK
  D -->|"non"| KO
```

Une adresse avec port ou une étiquette d'image n'est pas un nom de fichier : elle est acceptée.

## Décisions

- **D1.** [Décision] Interdire les lignes plutôt que vérifier que la ligne existe : une ligne décalée d'un rang existe toujours, ce contrôle n'aurait refusé aucune des six citations du constat.
- **D2.** [Décision] Conversion : un membre pour Java, Kotlin, Python et JavaScript ; ailleurs (YAML, POM, PowerShell, Dockerfile, Inno Setup, Markdown), un identifiant présent dans le fichier (clé, fonction, nom d'étape, titre). Chaque citation est relue au moment d'être convertie ; une preuve devenue fausse est corrigée, pas seulement réécrite.
- **D3.** [Décision] Un nom de fichier se reconnaît à une extension qui commence par une lettre, ou à un chemin de `REPO_PATH`. Formes non lues, à écrire dans la docstring : une ligne citée sans accents graves, ou en toutes lettres (« ligne 12 »).
- **D4.** [Décision] Les blocs de code, diagrammes compris, sont hors de la règle.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Un identifiant cherché comme mot entier dans un YAML ne dit pas où il se trouve : précision moindre, stabilité meilleure.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py`, `python scripts/docs/check-capability-dossiers.py`, puis `run_gates.py --fast`.

## Documentation durable à mettre à jour

Dossiers de capacité, `docs/developer/openspec-detailed-uml.md`, `docs/developer/quality-gates.md`, `.claude/rules/documentation.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier | les quatre scénarios | D1 à D4 | 1.1 à 2.2 | à écrire |

## Questions ouvertes

Aucune.
