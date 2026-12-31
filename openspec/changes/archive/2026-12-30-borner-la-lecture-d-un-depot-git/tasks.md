# Tasks

## 1. Limites et chemins (`minos-integration-git`)

- [x] 1.1 Configuration, arbres et renommages dans leurs limites, tests d'abord — preuve (2026-12-30) : `DeclaredConfigurationTest`, `OpenTreesTest`, `RenameSearchTest`, tests verts
- [x] 1.2 État du dossier de travail calculé dans ses limites, `WORK_TREE_STATUS_NOT_ESTABLISHED`, refus d'une extraction distante non établie — preuve : `WorkTreeStateTest` (même réponse que JGit), `IndexFileLimitsTest`, `RemoteMaterializationFilterTest` ; `GitIntelligenceTrustTest` inchangé et vert
- [x] 1.3 Chemins désignés par le dépôt jugés avant d'être suivis, listes bornées — preuve : `RepositoryPlacesTest`, tests verts ; worktree lié, sous-module, clone partagé et dépôt nu créés par l'exécutable Git
- [x] 1.4 Sorties comparées sur l'historique de MINOS, avant (`6e4ca116b`) et après ce changement — preuve, au commit `0ca49620a` : 38 rapports `git-activity`, `hotspots` et `health` identiques octet pour octet
- [x] 1.5 `scripts/quality/check-remote-distributed-consistency.py` refuse le statut de JGit hors de `WorkTreeState` — preuve : gate vert, auto-test qui mute chaque fait
- [x] 1.6 Fichiers internes ordinaires et dans leurs limites, format `reftable` refusé — preuve : `ObjectFilesTest`, `RepositoryPlacesTest`, tests verts sous Windows et Linux

## 2. Documentation

- [x] 2.1 Vues V1, V2, V13, V14 et V16 relues, V18 ajoutée, exigences à rattacher dans `docs/architecture/diagrams/capacites/analyse-git.md` ; `docs/developer/multi-repo-git.md`, `docs/user/cli.md`, `docs/user/mcp.md`, `docs/user/release-notes/unreleased.md` — preuve : `check-capability-dossiers.py` et `check-current-docs.py` verts

## 3. Clôture

- [x] 3.1 `openspec validate --all --strict`, `run_gates.py --fast`, `archgate check`, `check-private-io.py`, `check-module-boundaries.py` — preuve : tous verts

## À vérifier après la fusion

- Les tests propres à Linux (`DeclaredConfigurationTest`, `RepositoryPlacesTest`, `ObjectFilesTest`, `WorkTreeStateTest`) passent sur le job Linux de la CI.
- À l'archivage, déplacer les quatre lignes de « Exigences à rattacher à l'archivage » dans la traçabilité du dossier, puis rejouer `check-capability-dossiers.py`.
