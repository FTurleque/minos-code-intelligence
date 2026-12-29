## 1. Parcours sans copie de chemin (AUD-PERF-18)

- [ ] 1.1 Rouge : ajouter à `ImpactAnalysisService` l'observateur visible du package (design, D4), appelé là où un chemin est construit aujourd'hui, et le constructeur public sans argument ; écrire les tests des scénarios « Limite de résultats basse », « Tous les résultats rendus » et « Plusieurs racines » (ce dernier par `analyzeRoots`) dans `ImpactAnalysisServiceTest` (tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu) ; vérifier qu'ils échouent parce que le compte suit les relations, et que le compte n'est pas nul
- [ ] 1.2 Écrire le test « Chemins de même profondeur et de même confiance », avec un identifiant préfixe de l'autre ; vérifier qu'il passe **avant** la correction ; relire les producteurs de `Relationship` (`minos-provider-scip`, `minos-engine`) et noter dans le design si un identifiant peut contenir U+0000
- [ ] 1.3 Correction selon D1 et D3 ; vérifier que 1.1 et 1.2 passent, que `ImpactReferenceReportsTest`, `AdvancedImpactReferenceReportsTest`, `ImpactIndexReuseTest` et les goldens passent sans régénération, par `./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test`, puis `python scripts/architecture/check-module-boundaries.py`

## 2. Mesure

- [ ] 2.1 Mesurer octets alloués et durée avant et après, à profondeur 32, limites 1 et 10 000, avec la même JVM et le même tas : sur un graphe synthétique en couches produit par un programme jetable (hors dépôt), et sur le plus gros snapshot réel disponible par `SnapshotScalabilityBenchmark` (procédure : `benchmarks/scalability/run-scalability-benchmark.ps1`) ; consigner commandes, tailles et résultats dans le design, ou « snapshot réel non disponible »
- [ ] 2.2 Conclure sur D2 dans le design : écrire si un graphe admis par le budget des vues épuise encore le tas ; si oui, écrire la question dans « Questions ouvertes » du design, sans ajouter de plafond ici ni attendre la réponse

## 3. Documentation

- [ ] 3.1 Reporter les trois vues et leurs preuves (`chemin#membre`) dans `docs/architecture/diagrams/capacites/tests-lies-et-impact.md`, mettre à jour son relevé et l'index du dossier ; ajouter la note de version ; vérifier par `python scripts/docs/check-capability-dossiers.py` et `python scripts/docs/check-current-docs.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [ ] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Suivi de l'audit : statut d'AUD-PERF-18, et la question de 2.2 si elle existe, écrits une fois en fin de campagne.

## Workflow follow-up

- À l'archivage, ajouter la ligne de l'exigence nouvelle au dossier `tests-lies-et-impact`, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive alleger-le-parcours-d-impact -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
