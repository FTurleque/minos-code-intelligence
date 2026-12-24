# Tasks

## 1. Page des sprints (AUD-QUA-31)

- [x] 1.1 Écrire `docs/project/sprints/README.md` : générateur (plugin FURY, hors du dépôt), sens de « Intégré localement », suivi qui fait foi, rôle de `campaigns/` ; vérifier par la commande du scénario « Page présente et reliée »
- [x] 1.2 Relier la page depuis `docs/project/README.md` et `.claude/rules/documentation.md` (arbre et générateur nommé) ; vérifier par `python scripts/docs/check-archived-change-links.py`, vert sur le dépôt et rouge sur une copie au renvoi cassé

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict`

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier `controles-de-fusion`, puis rejouer `check-capability-dossiers.py`.
