## Contexte

Constat AUD-SEC-22 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Sortie texte | Emplacement |
|---|---|
| `doctor`, reprises possibles | `DoctorCommand.renderResumableRunsText` |
| `project`, ligne `name:` | `ProjectCommand.renderProject` |
| `index-status`, ligne `projectName:` | `ProjectCommand.renderIndexStatus` |
| plan d'indexation, ligne `project:` | `IndexCommand.renderPlan` |
| indexation distante, ligne `projectName:` | `RemoteIndexCommand` |
| architecture, ligne `project:` | `ArchitectureResultRenderer` |

La liste est à compléter par une recherche exhaustive à la tâche 1.1.

## Décisions

### D1 — Neutraliser à l'affichage

[Proposition] Appeler `DegradedEntry.printable` au point de rendu texte. Refuser le nom à l'inscription laisserait les
projets déjà inscrits sans protection et changerait un contrat d'entrée.

### D2 — Un seul endroit par surface

[Proposition] Le rendu passe par une aide unique de la CLI si plus de deux commandes l'appellent, sans nouvelle
dépendance entre modules.

## Qualification des capacités

Qualifiée pour le nom de projet dans les sorties texte de la CLI ; les autres valeurs affichées ne sont pas couvertes.

## Vérification

`mvnw -pl minos-cli,minos-application -am test`, avec un nom qui contient `\u001b`, `\n` et `\u202e`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le nom d'un projet n'agit pas sur le terminal | Séquence de contrôle dans doctor | D1 | 1.2, 1.3 | à compléter |
| idem | Autres sorties texte | D1, D2 | 1.1 à 1.3 | à compléter |
| idem | Nom ordinaire et sortie JSON | D1 | 1.2 | à compléter |

## Questions ouvertes

Aucune.
