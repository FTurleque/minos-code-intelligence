## 1. Décision et mesure

- [ ] 1.1 **(manuelle)** Le propriétaire tranche le format 4 ; écrire l'ADR de données par `/minos:adr` (forme du champ, relecture des formats 1 à 3, rupture descendante) et le faire accepter avant toute tâche de code ; vérifier par `archgate check` et `python scripts/docs/check-current-docs.py`
- [ ] 1.2 Mesurer, pour chaque provider du catalogue qui s'exécute sur le poste ou en CI, la part des définitions qui portent une étendue englobante (script de décodage gardé sous `scripts/`), sur les fixtures du dépôt ; consigner le tableau par provider dans le design et dans `docs/developer/polyglot-providers.md` ; marquer « non mesuré » ce qui ne l'est pas

## 2. Ingestion et format

- [ ] 2.1 Rouge : tests de `minos-provider-scip` pour les scénarios de la première et de la troisième exigence de `persistance-snapshots`, avec des index SCIP de test construits comme dans les tests existants de `ScipIngestionAdapter` ; vérifier qu'ils échouent parce que l'étendue n'est pas lue
- [ ] 2.2 Correction selon D1 et D4 : étendue facultative sur `Symbol` avec constructeur de compatibilité, lecture et validation dans l'ingestion, compteurs dans `ScipIngestionReport` ; lister tous les constructeurs de `Symbol` avant d'écrire ; vérifier par `./mvnw -B -ntp -pl minos-domain,minos-provider-scip -am test` et `python scripts/architecture/check-module-boundaries.py`
- [ ] 2.3 Rouge : tests du codec pour l'aller-retour au format 4, la relecture des fixtures de formats 1 à 3 sans étendue, le refus du format 5 et l'absence de réécriture ; vérifier qu'ils échouent
- [ ] 2.4 Correction selon D2 et D3 : `SnapshotCodecV4`, écriture en 4, fixture `v4-well-formed.knowledge` ; tests des deux backends (PostgreSQL sur le serveur fourni, sauté sinon et compté) ; vérifier par `./mvnw -B -ntp -pl minos-storage,minos-storage-local,minos-storage-postgresql -am test`

## 3. Documents sémantiques

- [ ] 3.1 Rouge : tests de `minos-application` pour les six scénarios de `recherche-semantique` ; vérifier qu'ils échouent
- [ ] 3.2 Correction selon D5 et D6 dans `SemanticDocumentFactory` et l'état de l'index, `DOCUMENT_VERSION` à 2 ; relire puis régénérer les goldens et le classement figé concernés ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test` et `python scripts/quality/check-semantic-retrieval-consistency.py`
- [ ] 3.3 Mesurer avant et après, sur le corpus du banc : taille du snapshot, durée de `minos index` avec synchronisation sémantique, poids du corpus hybride ; consigner dans le design ; ne cocher qu'avec les trois valeurs
- [ ] 3.4 **(manuelle)** Le propriétaire juge les chiffres de 3.3

## 4. Compatibilité

- [ ] 4.1 Build complet `./mvnw -B -ntp verify` sur le poste (un seul build Maven à la fois) ; consigner le résultat
- [ ] 4.2 Écrire la note de version (rupture descendante, procédure de retour) et mettre à jour `docs/developer/indexing-and-storage.md`, `docs/developer/domain-model.md`, `docs/developer/semantic-hybrid-intelligence.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 4.3 **(manuelle)** Rejouer la qualification d'upgrade Docker A→B avec des données de format 3, sur autorisation du propriétaire pour la CI

## 5. Clôture

- [ ] 5.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 5.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/persistance-snapshots.md` et `recherche-semantique.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 5.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [ ] 5.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 5.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive lire-l-etendue-d-une-declaration -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
- Proposer ensuite : rendre le corps d'un symbole par `minos_source`, et rapprocher les lignes modifiées des symboles dans `minos change-impact`.
