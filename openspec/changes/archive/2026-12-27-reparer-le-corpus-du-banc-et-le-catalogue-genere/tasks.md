## 1. Catalogue généré

- [x] 1.1 Rouge : `scripts/docs/test_product_facts.py`, une aide de test par scénario ; vérifier que « Un seul espace après le nom » échoue
- [x] 1.2 Correction selon D1 et D2 ; vérifier que l'étape de l'auto-test est dans `pr-ci.yml`, puis rejouer les gates cités par la proposition

## 2. Corpus du banc

- [x] 2.1 Rouge puis correction selon D3 dans `ShadedJarExplorerEntryPointIT` : lancer le test depuis un dossier de travail sans `target/`, relever l'échec, corriger ; vérifier par `./mvnw -B -ntp -pl minos-app -am verify`
- [x] 2.2 Exécuter `benchmarks/scalability/prepare-corpus.ps1` sur le correctif déjà committé en local (le script lit `HEAD`), dans le dossier temporaire de la session ; consigner dans le design le nombre de tests, la taille de l'index et la durée ; un autre échec se consigne avec sa cause

## 3. Documentation

- [x] 3.1 Mettre à jour le dossier `controles-de-fusion.md` et `docs/developer/quality-gates.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [x] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `controles-de-fusion` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive reparer-le-corpus-du-banc-et-le-catalogue-genere -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
