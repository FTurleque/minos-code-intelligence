# Tasks

## 1. Ports publiés

- [x] 1.1 Test de `test_mcp_lifecycle_pgadmin.py` : les profils `pgadmin` et `explorer` ensemble publient un port chacun sur `127.0.0.1`, et aucun autre service (`distribution-docker` › pgAdmin est un service optionnel publié sur la seule boucle locale)
- [x] 1.2 Corriger le commentaire de `docker/compose-mcp.connected.yaml` et la phrase de `docs/user/inspecter-postgresql-avec-pgadmin.md` ; ajouter le test à la ligne de l'exigence dans le dossier `distribution-docker`

## 2. Citations

- [x] 2.1 `openspec/config.yaml` : une preuve de dossier se cite par `chemin#membre`, jamais par ligne ; en-tête du dossier `indexation-java-via-wsl` ; vérifier par `check-capability-dossiers.py`

## 3. Corpus du banc

- [x] 3.1 Rouge : exécuter une copie de `prepare-corpus.ps1` dans un faux dépôt ; le dossier voisin est refusé et l'aide manque quand un dossier d'outil est absent
- [x] 3.2 Corriger la comparaison de chemins et la recherche des trois outils ; rejouer les six cas sous PowerShell 7 et Windows PowerShell 5.1

## 4. Clôture

- [x] 4.1 `python .claude/scripts/run_gates.py`, `openspec validate --all --strict`, `archgate check`
