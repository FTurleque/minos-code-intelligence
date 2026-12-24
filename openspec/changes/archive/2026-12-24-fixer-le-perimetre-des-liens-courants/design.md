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

Avant le changement, l'auto-test couvrait la sortie « non lu » ; le changement couvre l'autre branche dans chaque zone.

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
| `controles-de-fusion` › Les liens et ancres des documents courants mènent à leur cible | Frontière du périmètre | D1 | 1.1, 1.2 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_every_current_zone_is_read_beside_a_dated_audit_that_is_not` |

### Preuves obtenues le 2026-12-24, sous Windows

Les mutants sont joués un par un sur une copie temporaire du commit `8f940a64f`, hors du dépôt.

| Contrôle | Résultat |
|---|---|
| Auto-test d'avant le changement, sur l'original et sur chaque mutant | vert cinq fois : les quatre mutants survivent |
| Auto-test complété, sur l'original | 45 tests verts |
| `HISTORY = ("docs/project/",)` | auto-test en échec : `roadmap/`, `governance/` et `sprints/` |
| Ajout de `docs/architecture/` | auto-test en échec : `docs/architecture/adr/` |
| Ajout de `docs/user/` | auto-test en échec : `docs/user/` |
| Ajout de `.claude/agents/` | auto-test en échec : `.claude/agents/` |
| `python scripts/docs/check-archived-change-links.py` | code 0 |
| `python scripts/docs/check-capability-dossiers.py` | 23 dossiers conformes |
| `python .claude/scripts/run_gates.py --fast` | 33 gates sur 33 |
| `openspec validate --all --strict` | 29 éléments valides, 0 en échec |

L'exécution sous Linux reste à prouver par la CI.

## Questions ouvertes

Aucune.
