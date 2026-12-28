# Tasks

## 1. Pages utilisateur (AUD-DOC-02)

- [ ] 1.1 Rouge : lancer les deux commandes `git grep` des scénarios de `distribution-docker` › Le guide utilisateur décrit un seul backend MCP actif et aucune racine des projets, et relever les lignes trouvées
- [ ] 1.2 Relire les pages « Mode MCP » et suivantes de `packaging/windows/minos-installer.iss.template`, puis réécrire la section de configuration de `docs/user/mcp.md` (titre, écran, suite de chaque choix, phrase sur Codex) et le paragraphe Docker de `docs/user/README.md` ; vérifier par la première commande, qui ne rend plus rien
- [ ] 1.3 Corriger les trois mentions de `docs/user/production-installation.md` en gardant les littéraux de l'assistant exigés par `check-current-docs.py`, et renvoyer aux projets exposés un par un ; laisser `docker-runtime.md` et `troubleshooting.md` ; vérifier par la seconde commande et par `python scripts/docs/check-current-docs.py`

## 2. Clôture

- [ ] 2.1 Ajouter l'exigence à la traçabilité de `docs/architecture/diagrams/capacites/distribution-docker.md`, en-tête « Relevé au commit » compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 2.2 Remplir la matrice de traçabilité, preuves manquantes nommées
- [ ] 2.3 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 2.4 Vérifier que le suivi de l'audit dit AUD-DOC-02 corrigé, ou nommer le reste

## Workflow follow-up

- Archiver après fusion, puis vérifier que la spec garde sa section `## Documentation liée`.
