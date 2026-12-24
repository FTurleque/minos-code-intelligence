# Design

**Profil :** complet, l'auto-test d'un gate change ; le gate ne change pas.

## Contexte

Constat AUD-TST-25 de l'audit `docs/project/audits/2026-11-15/`.

## État vérifié au HEAD

[Existant vérifié] au commit `13af5ebb1`. Mutants non rejoués pour cette spécification.

| Fait | Preuve |
|---|---|
| Périmètre : `docs` et `.claude`, sans `docs/project/history/` ni `docs/project/audits/` | `scripts/docs/check-archived-change-links.py:53-54` |
| Seule l'exclusion de l'historique est testée | `scripts/docs/test_check_archived_change_links.py`, `test_history_audits_and_nested_checkouts_are_not_read` |

## Écarts

Aucun : le gate est conforme à l'exigence, sa preuve est incomplète.

## Exigences couvertes

`controles-de-fusion` › Les liens et ancres des documents courants mènent à leur cible : D1.

## Sections non applicables

Responsabilités, domaine, interactions, états, contrats, persistance, sécurité, observabilité, performance, migration :
non applicables, seul un cas de test s'ajoute.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | — | Non applicable : aucun composant ni dépendance ne change | — | — | — |
| Activité ou décision | flowchart (activité) | Quels fichiers la règle lit-elle ? | Qualité et gouvernance | `controles-de-fusion` › Les liens et ancres des documents courants mènent à leur cible | dossier `controles-de-fusion` |
| Séquence nominale et refus | — | Non applicable : gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quels fichiers la règle lit-elle ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : `controles-de-fusion` › Les liens et ancres des documents courants mènent à leur cible

```mermaid
flowchart TD
  F(["Fichier Markdown suivi par Git"]) --> D{"Sous docs/ ou .claude/ ?"}
  D -->|"non"| N(["Non lu par la règle 5"])
  D -->|"oui"| H{"Sous docs/project/history/ ou docs/project/audits/ ?"}
  H -->|"oui"| N
  H -->|"non"| L{"Cible et ancre existantes ?"}
  L -->|"oui"| OK(["Accepté"])
  L -->|"non"| KO(["Refusé : fichier, ligne, cible"])
```

L'auto-test couvre aujourd'hui la sortie « non lu » ; le changement couvre l'autre branche dans chaque zone.

## Décisions

- **D1.** [Décision] Un cas par zone, dans un test distinct de celui de l'historique, apparié au cas accepté du `SUIVI.md` d'un audit daté. Écarté : affirmer la valeur de `HISTORY`, qui recopierait le code au lieu d'éprouver son effet.

## Qualification des capacités

Sans changement : une exigence existante gagne une preuve.

## Risques et compromis

Une zone de `docs/` créée plus tard n'aura pas son cas ; l'exclusion de `docs/project/` entier reste détectée.

## Vérification

Mutants sur une copie : `HISTORY = ("docs/project/",)`, puis l'ajout de `docs/architecture/`, `docs/user/` et
`.claude/agents/`, chacun seul. L'auto-test échoue pour chacun et passe sur l'original.

## Documentation durable à mettre à jour

Dossier `controles-de-fusion` : preuve de l'exigence et vue.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Les liens et ancres des documents courants mènent à leur cible | Frontière du périmètre | D1 | 1.1, 1.2 | à écrire |

## Questions ouvertes

Aucune.
