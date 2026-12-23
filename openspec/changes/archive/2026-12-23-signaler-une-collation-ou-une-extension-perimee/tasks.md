## 1. Diagnostic (AUD-DEP-21)

- [x] 1.1 AUD-DEP-21 — Relire le stockage utilisé par `scripts/ci/qualify-docker-upgrade.ps1` et consigner dans le design ce que la qualification couvre ; vérifier par `fichier:ligne`
- [x] 1.2 AUD-DEP-21 — Rouge : écrire les tests à doublure des cinq scénarios dans un fichier de `scripts/install/` déjà exécuté par la CI (distribution-docker › Un écart de collation ou d'extension du PostgreSQL géré est signalé) ; vérifier qu'ils échouent
- [x] 1.3 AUD-DEP-21 — Correction de `docker/scripts/mcp-lifecycle.ps1` selon D1 à D3 ; vérifier que les tests passent sous PowerShell 5.1 et 7
- [x] 1.4 AUD-DEP-21 — Jouer la requête sur un conteneur PostgreSQL de test à collation altérée, puis retirer ce conteneur ; consigner la sortie dans le design
- [x] 1.5 AUD-DEP-21 — Dire dans `docs/user/docker-runtime.md` ce que `Status` et `Start` signalent et ce qu'ils ne voient pas ; vérifier par `check-current-docs.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast`, `check-capability-dossiers.py`, `check-image-pins.py`, `check-current-docs.py`, `check-comment-language.py` et les tests de `scripts/install/` qui lisent `mcp-lifecycle.ps1` ; vérifier qu'ils passent (la suite complète `run_gates.py` est rejouée par le pilote après intégration)
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste : restent au pilote `SUIVI.md`, la ligne du dossier `docs/architecture/diagrams/capacites/distribution-docker.md` et ses renvois `mcp-lifecycle.ps1:<ligne>`, décalés

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive signaler-une-collation-ou-une-extension-perimee -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
