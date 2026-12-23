## Contexte

Constat AUD-SEC-21 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Écriture | Décision actuelle | Décision attendue |
|---|---|---|
| `versions/<date existante>/etat.md` existant | `ask` | `ask` |
| `versions/<date existante>/nouveau.md` | passe | `ask` |
| `versions/<date existante>/sous/nouveau.md` | passe | `ask` |
| `versions/<date nouvelle>/etat.md` | passe | passe |
| `audits/archive/versions/x.md` | passe | `ask` |

## Décisions

### D1 — Juger l'existence du dossier daté

[Proposition] Pour un chemin `docs/project/audits/<audit>/versions/<AAAA-MM-JJ>/…`, la création est libre seulement si
le dossier daté n'existe pas dans l'arbre de travail du fichier. Conséquence assumée : le deuxième fichier d'une nouvelle
vérification écrit par l'outil d'édition demande confirmation, sauf si le dossier est composé hors de l'arbre puis copié.

### D2 — Exclure `archive/` de la création libre

[Proposition] Le motif de création libre refuse `archive` comme nom d'audit. Les ADR gardent leur règle : l'existence
du fichier.

## Qualification des capacités

Sans changement : la garde reste une défense en profondeur sur les outils d'édition.

## Vérification

`python scripts/quality/test_claude_hooks_worktree.py`, rouge avant la correction sur les trois cas nouveaux.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Un dossier daté d'audit est figé dès qu'il existe | Fichier ajouté à un dossier daté existant | D1 | 1.1, 1.2 | à compléter |
| idem | Dossier daté nouveau | D1 | 1.1 | à compléter |
| idem | Dossier d'archive | D2 | 1.1, 1.2 | à compléter |

## Questions ouvertes

Aucune.
