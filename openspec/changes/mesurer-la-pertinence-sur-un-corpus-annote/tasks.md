## 1. Contrôle du corpus et comparaison

- [ ] 1.1 Rouge : écrire l'auto-test de `scripts/quality/check-retrieval-corpus.py` sur des arbres temporaires, avec un cas accepté et une mutation par règle : taille 79 et 101, identifiant en double, catégorie inconnue, catégorie absente d'une partition, chemin attendu absolu ou avec `..`, liste vide hors de `sans-reponse`, annotation non relue, empreinte différente, version absente, aucun corpus ; dans un dépôt Git temporaire, corpus et verrou gelés modifiés ensemble, version gelée supprimée, version 2 ajoutée (acceptée), base de fusion introuvable ; pour la comparaison, catégorie dégradée en rappel seul, en rang réciproque seul, disparue, `NOT_RUN`, et un champ d'identité différent à la fois (recherche-semantique › Le corpus de pertinence est versionné et gelé par empreinte ; › Une comparaison de pertinence échoue dès qu'une catégorie est dégradée) ; vérifier que chaque cas échoue parce que la règle manque
- [ ] 1.2 Correction : écrire les règles, le JSON canonique et la lecture du verrou de la base (D2) et `--compare` avec les codes 0, 1 et 2 ; vérifier que l'auto-test passe, que retirer l'appel d'une règle dans `main()` le fait rougir, et qu'un corpus en CRLF garde son empreinte

## 2. Corpus

- [ ] 2.1 Écrire `benchmarks/retrieval/corpus-v1.json` à l'état `draft` : sources (révision de MINOS, cinq répertoires de code et `docs/developer` de D5, quatre fixtures TypeScript), 80 à 100 requêtes selon D3, chacune avec sa justification ; vérifier que chaque fichier attendu existe à la révision fixée (`git cat-file -e <révision>:<chemin>`) et que le contrôle accepte le brouillon
- [ ] 2.2 Avec ce brouillon présent, câbler le contrôle et son auto-test dans le job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `python scripts/quality/check-ci-wiring.py` et `python scripts/quality/check-comment-language.py`
- [ ] 2.3 Vérifier que chaque fichier attendu d'une catégorie autre que `documentation` porte un symbole dans l'index lu, faute de quoi la requête serait irréussissable ; consigner le nombre de requêtes vérifiées
- [ ] 2.4 **(manuelle)** Relecture de chaque annotation par le propriétaire, avant toute mesure de la partition réservée ; marquer `reviewed` requête par requête, corriger ou retirer les autres
- [ ] 2.5 Geler : état `frozen` et `corpus-v1.lock.json` ; vérifier que `python scripts/quality/check-retrieval-corpus.py` passe et qu'une annotation changée le fait échouer

## 3. Banc et référence

- [ ] 3.1 Rouge : `RetrievalReportTest` dans `minos-bootstrap`, sur le modèle de `HybridRankingEquivalenceTest` : fixtures TypeScript avec `local-hash`, réponse connue (rappel 1,0 et rang réciproque 0,75), requête sans réponse, partition par défaut, identité complète, absence de chemin absolu, `NOT_RUN` d'un modèle injoignable, `NOT_SUPPORTED` ; vérifier que les tests échouent
- [ ] 3.2 Correction : `RetrievalReport` et `RetrievalBenchmark`, projet à identifiant fixe, import limité aux répertoires de la source, refus d'un dossier de travail dans le dépôt ; ajouter un test où l'index porte un fichier hors de ces répertoires, qui ne doit pas être importé ; vérifier par `./mvnw -B -ntp -pl minos-bootstrap -am test`, puis que le rapport Surefire ne contient pas `RetrievalBenchmark`
- [ ] 3.3 Écrire `benchmarks/retrieval/README.md` : production de l'index SCIP sous Linux, WSL et Windows, commandes, lecture du rapport, règle d'usage de la partition réservée ; vérifier en suivant la procédure telle qu'écrite
- [ ] 3.4 Mesurer l'état actuel sur les deux partitions avec `local-hash` 384, puis avec `embeddinggemma` 768 ; versionner les rapports sous `benchmarks/retrieval/reports/`, relever les durées dans le design ; vérifier que deux exécutions `local-hash` donnent un rapport identique. Sans Ollama, laisser la case ouverte : `NOT_RUN` n'est pas une référence

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Reporter les quatre vues dessinées dans `docs/architecture/diagrams/capacites/recherche-semantique.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; mettre à jour `docs/developer/semantic-hybrid-intelligence.md` et `docs/developer/quality-gates.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 4.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de la capacité une ligne par exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver (`openspec archive mesurer-la-pertinence-sur-un-corpus-annote -y`), puis vérifier que la spec garde sa section `## Documentation liée`.
- Appliquer ensuite `classer-les-resultats-hybrides-par-rang`.
