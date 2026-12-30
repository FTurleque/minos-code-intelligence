# Tasks

## 1. Pages utilisateur (AUD-DOC-02)

- [x] 1.1 Rouge : lancer les deux commandes `git grep` des scénarios de `distribution-docker` › Le guide utilisateur décrit un seul backend MCP actif et aucune racine des projets, et relever les lignes trouvées
- [x] 1.2 Relire les pages « Mode MCP » et suivantes de `packaging/windows/minos-installer.iss.template`, puis réécrire la section de configuration de `docs/user/mcp.md` (titre, écran, suite de chaque choix, phrase sur Codex), « Le setup 1.0.1 » (`mcp.md:242`) et « Le candidat 1.0.1 » (`mcp.md:337`) compris, sans écrire de version publiée et le paragraphe Docker de `docs/user/README.md` ; vérifier par la première commande, qui ne rend plus rien
- [x] 1.3 Corriger les trois mentions de `docs/user/production-installation.md` en gardant les littéraux de l'assistant exigés par `check-current-docs.py`, et renvoyer aux projets exposés un par un ; laisser `docker-runtime.md` et `troubleshooting.md` ; vérifier par la seconde commande et par `python scripts/docs/check-current-docs.py`

## 2. Clôture

- [x] 2.1 Ajouter l'exigence à la traçabilité de `docs/architecture/diagrams/capacites/distribution-docker.md`, en-tête « Relevé au commit » compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 2.2 Remplir la matrice de traçabilité, preuves manquantes nommées
- [x] 2.3 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/docs/check-current-docs.py --self-test` et `openspec validate --all --strict` ; vérifier qu'ils passent. Aucun script n'est touché : pas d'autre auto-test. La série complète des gates est lancée en fin de sprint, sur le résultat intégré
- [x] 2.4 Écrire dans `design.md`, section « Pour le suivi de l'audit », la ligne à reporter : AUD-DOC-02, implémenté et archivé par ce changement, ou ce qui reste. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` la reporte dans le suivi ; vérifier que chaque preuve citée existe

## Workflow follow-up

- Archiver sur la branche de campagne, avant le push, puis vérifier que la spec garde sa section `## Documentation liée`.

## À vérifier après la fusion

- `windows-installer.yml`, que déclenche une modification de `docs/user/production-installation.md`, est vert sur la pull request.
