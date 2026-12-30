# Design

**Profil :** complet, le verdict d'un hook change.

## Contexte

Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876` : `.claude/hooks/_common.py:24-30` (`read_event`) rend `{}` sur une entrée
illisible, donc l'écriture passe ; `.claude/hooks/guard_paths.py` n'attrape aucune exception, et un hook qui sort
avec le code 1 ne bloque pas l'action.

## Écarts

La règle de conduite de `_common.py` (« une erreur interne laisse passer l'action ») reste celle des autres hooks.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | Que rend la garde quand elle échoue ? | Qualité et gouvernance | `garde-fous-d-agent` › La garde des chemins demande confirmation quand elle échoue | dossier `garde-fous-d-agent` |
| Composants, Séquence, Domaine, États, Persistance, Packages, Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : même script, même branchement | — | — | — |

### Que rend la garde quand elle échoue ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `garde-fous-d-agent` › La garde des chemins demande confirmation quand elle échoue

```mermaid
flowchart TD
  A(["Écriture à juger"]) --> I{"Modules voisins importés ?"}
  I -->|"non"| Q(["ask : type de l'erreur"])
  I -->|"oui"| L{"Événement lu et jugé sans exception ?"}
  L -->|"non"| Q
  L -->|"oui"| V(["Verdict habituel : deny, ask ou silence"])
```

## Décisions

- **D1.** [Décision] Confirmation, pas refus (propriétaire, 2026-12-30).
- **D2.** La fonction qui demande vit dans `guard_paths.py` et n'emploie aucun module voisin. Écarté : changer
  `_common.py`, qui modifierait les autres hooks.

## Qualification des capacités

Non supportée tant que le fichier protégé n'est pas posé ; prouvée sur une copie.

## Risques et compromis

- [Une panne du hook fait confirmer chaque écriture] → voulu : la panne se voit et se corrige.
- [Un hook absent, ou Python absent, laisse toujours passer] → limite du branchement, hors périmètre.

## Vérification

`python scripts/quality/test_claude_hooks_worktree.py`.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md`, dossier `garde-fous-d-agent`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `garde-fous-d-agent` › La garde des chemins demande confirmation quand elle échoue | Événement illisible | vue d'activité | 1.1 | `test_an_event_that_cannot_be_read_asks` |
| même exigence | Module voisin qui ne s'importe pas | D2 | 1.1 | `test_a_module_that_cannot_be_imported_asks` |
| même exigence | Exception pendant le jugement | D1 | 1.1 | `test_an_exception_while_judging_asks` |
| même exigence | Écriture ordinaire | vue d'activité | 1.1 | `test_an_ordinary_write_and_an_event_without_a_path_still_pass` |

## Questions ouvertes

Aucune.
