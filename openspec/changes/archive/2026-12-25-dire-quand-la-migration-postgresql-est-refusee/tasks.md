# Tasks

## 1. Garde précoce (AUD-QUA-33)

- [x] 1.1 Rouge : ajouter à `scripts/install/test_mcp_lifecycle_query_image.py` le scénario « Autre forme de la syntaxe Properties », cas acceptés compris, sur les définitions réelles du script ; constater son échec
- [x] 1.2 Correction selon D1 dans `docker/scripts/mcp-lifecycle.ps1` et `docker/scripts/configure-docker-mcp.ps1` (format et stockage), fins de ligne CRLF gardées ; vérifier par le même test sous Windows PowerShell 5.1 et PowerShell 7
- [x] 1.3 Vérifier que le test existant du refus tardif couvre « Racine de données illisible par l'hôte », correspondance inchangée comprise ; compléter sinon

## 2. Documentation (AUD-QUA-33)

- [x] 2.1 Écrire les deux moments du refus et la restauration depuis `backups` dans `docs/user/docker-runtime.md` et `docs/user/troubleshooting.md`, même règle pour l'inscription illisible ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 2.2 Reporter la vue dans `docs/architecture/diagrams/capacites/distribution-docker.md` et mettre à jour la ligne de l'exigence ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de l'exigence au dossier de la capacité, puis vérifier que la spec garde sa section `## Documentation liée`.
