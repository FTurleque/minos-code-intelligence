## 1. Attribution

- [x] 1.1 Rouge : tests des scénarios de « Un import SCIP explicite renseigne le module de chaque symbole local » et « Un import sans découverte possible reste publié et le dit », sur un projet de deux modules et un artefact construit comme dans `ScipProjectSnapshotLifecycleTest` ; vérifier qu'ils échouent parce que le module est absent, et que « Module imposé » passe déjà ; adapter les tests qui importent sans module (`ArchitectureCheckSurfaceTest`, `HotspotsSurfaceTest`, `A2SurfaceCharacterizationTest`, `LocalProjectOperationsRetentionTest`) en gardant la preuve du refus par un projet sans module découvert
- [x] 1.2 Correction selon D1, D2 et D4, sans copie de la règle ; vérifier par `./mvnw -B -ntp -pl minos-provider-scip,minos-application,minos-app -am test` et `python scripts/architecture/check-module-boundaries.py` et `python scripts/remediation/check-post-mne.py` ; relire chaque différence de golden, puis régénérer

## 2. Identité

- [x] 2.1 Rouge : tests de « Réimporter un artefact ne crée pas de conflit d'identité » pour les deux stockages, PostgreSQL sur le serveur de test (démarré par `scripts/dev/start-test-postgres.ps1` ; un test sauté laisse la tâche ouverte) ; vérifier que le réimport échoue sous PostgreSQL une fois 1.2 appliquée
- [x] 2.2 Correction selon D3 ; l'importeur garde la vérification de l'artefact figé pour les deux formes d'identifiant ; vérifier par `./mvnw -B -ntp -pl minos-provider-scip,minos-application,minos-storage,minos-app -am test`, goldens relus puis régénérés, enveloppe d'exécution du test de caractérisation à jour ; relire l'import de `scripts/ci/qualify-docker-release.sh`

## 3. Documentation

- [x] 3.1 Mettre à jour les pages citées par le design et le dossier `program-graph-et-architecture.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [x] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `program-graph-et-architecture` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive attribuer-les-modules-d-un-index-importe -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
