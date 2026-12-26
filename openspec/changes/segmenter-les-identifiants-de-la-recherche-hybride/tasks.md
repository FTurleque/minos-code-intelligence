## 0. Reprise

- [ ] 0.1 Reprendre par `git cherry-pick` les commits de code, de tests et de documentation de la branche locale `fury/AUDIT-S23-S29-segmenter-les-identifiants-de-la-recherche-hybride` (sans ses commits de suivi) ; résoudre les conflits, puis rejouer les tests de `minos-application`, `minos-bootstrap` et `minos-app` : les cases déjà cochées ci-dessous ne valent qu'après cette reprise

## 1. Mesure de départ

- [x] 1.1 Inscrire dans le design que D1 (segmentation par défaut, sans réglage) est décidé par le propriétaire (`decisions` de la campagne)
- [x] 1.2 Ajouter au corpus de `SemanticHybridIntelligenceTest` des requêtes en mots courants qui visent des identifiants composés, et relever par `SemanticSearchEvaluator` le rappel et le rang réciproque de la base lexicale au HEAD ; consigner les valeurs dans le design (« État vérifié au HEAD ») avec la commande et le commit ; vérifier que le relevé est reproductible par `./mvnw -B -ntp -pl minos-bootstrap -am test`
- [x] 1.3 Poser l'oracle : copier dans un test de `minos-application` le calcul lexical actuel et vérifier qu'il rend, sur le corpus de classement, exactement les valeurs du service (recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé) ; vérifier que le corpus réduit sans identifiant composé n'est pas vide

## 2. Segmentation

- [ ] 2.1 Rouge puis correction : tests des six scénarios de « Le signal lexical hybride reconnaît les mots d'un identifiant composé » et des scénarios « Mot d'un caractère » et « Accents et écritures sans casse » ; vérifier qu'ils échouent, puis corriger selon D2 à D4 dans `HybridSearchService` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test`, `python scripts/remediation/check-mnd.py`, `python scripts/remediation/check-mne.py` et le scope JaCoCo de `HybridSearchService`
- [x] 2.2 Mesure après correction : rejouer le relevé 1.2 et `HybridCorpusWeightTest`, puis `benchmarks/scalability/run-semantic-benchmark.ps1` avant et après sur le même corpus ; consigner rappel, rang réciproque, poids du corpus et temps de requête dans le design ; ne cocher qu'avec les quatre valeurs
- [x] 2.3 Régénérer, après relecture de chaque différence, le classement figé de `HybridRankingEquivalenceTest` et les goldens de `minos-app/src/test/resources/characterization/` qui portent un score hybride ; vérifier si `nexus-export.golden` change et le dire ; vérifier par `./mvnw -B -ntp -pl minos-bootstrap,minos-app -am test`
- [x] 2.4 Comparer les chiffres de 2.2 aux seuils fixés par le propriétaire (`decisions` de la campagne) et consigner le verdict dans le design ; un seuil dépassé arrête le change, sans le livrer

## 3. Documentation

- [x] 3.1 Décrire la règle et ses formes non lues dans `docs/developer/semantic-hybrid-intelligence.md`, ajuster `docs/user/mcp.md`, noter le changement de scores dans `docs/user/release-notes/unreleased.md` ; reporter les trois vues du design dans `docs/architecture/diagrams/capacites/recherche-semantique.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » ; vérifier par `python scripts/docs/check-current-docs.py`, `python scripts/quality/check-semantic-retrieval-consistency.py` et `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [x] 4.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `recherche-semantique` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive segmenter-les-identifiants-de-la-recherche-hybride -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
