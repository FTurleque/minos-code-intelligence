## 1. Projets nommés au retrait d'un montage

- [x] 1.1 Rouge : ajouter à `DockerRuntimeBootstrapTest` les tests des trois scénarios (distribution-docker › Le retrait d'un montage nomme les projets encore inscrits) ; vérifier qu'ils échouent
- [x] 1.2 Correction selon D1 à D4, avec les tests de `minos-application` et `minos-storage`
- [x] 1.3 Vérifier par `mvnw -pl minos-cli,minos-application -am test`
- [x] 1.4 Documenter les noms affichés et la ligne neutre dans `docs/user/docker-runtime.md`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast` ; vérifier qu'il passe
- [x] 2.3 Valider les spécifications par `openspec validate --all --strict`

## Workflow follow-up

- Dans le commit d'archivage, ajouter l'exigence au dossier `docs/architecture/diagrams/capacites/distribution-docker.md`, puis rejouer `check-capability-dossiers.py`.
- Retirer alors la limite correspondante du sprint 20 dans `docs/project/audits/2026-11-15/SUIVI.md`.
