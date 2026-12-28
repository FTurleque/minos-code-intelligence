**Changement suspendu.** Aucune tâche des groupes 2 à 5 ne commence avant que le groupe 1 soit entièrement coché.

## 1. Conditions de reprise

- [ ] 1.1 **(manuelle)** Obtenir du propriétaire l'acceptation de DATA-0090, dont le projet est lisible par `git show b9187ca62:docs/architecture/adr/DATA-0090-port-de-connaissance-et-persistance-des-snapshots-etendue-des-declarations.md` ; vérifier ensuite que DATA-0090 est accepté dans le registre et que DATA-0085 est archivé, par `archgate check` et `python scripts/docs/check-current-docs.py`
- [ ] 1.2 Mesurer, pour chaque provider du catalogue qui s'exécute sur le poste ou en CI, la part des définitions qui portent une étendue englobante (script de décodage gardé sous `scripts/`), sur les fixtures du dépôt ; consigner le tableau par provider dans le design et dans `docs/developer/polyglot-providers.md` ; marquer « non mesuré » ce qui ne l'est pas
- [ ] 1.3 Vérifier que `mesurer-la-pertinence-sur-un-corpus-annote` est livré, corpus gelé et référence comprise, et que `classer-les-resultats-hybrides-par-rang` est tranché ; consigner le profil de classement par défaut dans le design
- [ ] 1.4 Relire l'« État vérifié au HEAD » du design au commit de reprise, corriger les lignes qui ont bougé, et décider ce qui se reprend de la branche d'essai ; vérifier par `openspec validate lire-l-etendue-d-une-declaration --strict`
- [ ] 1.5 Avant d'écrire le code, relever la référence du HEAD sur les deux partitions du corpus annoté, avec `local-hash` 384 et `embeddinggemma` 768, et reporter les seuils du propriétaire dans le design ; une mesure `NOT_RUN` laisse la case ouverte

## 2. Ingestion et format

- [ ] 2.1 Rouge : tests de `minos-provider-scip` pour les scénarios de la première et de la troisième exigence de `persistance-snapshots`, avec des index SCIP de test construits comme dans les tests existants de `ScipIngestionAdapter` ; vérifier qu'ils échouent parce que l'étendue n'est pas lue
- [ ] 2.2 Correction selon D1 et D4 : étendue facultative sur `Symbol` avec constructeur de compatibilité, lecture et validation dans l'ingestion, compteurs dans `ScipIngestionReport` ; augmenter la révision d'ingestion de l'identifiant d'import (`attribuer-les-modules-d-un-index-importe`, D3), avec un test de réimport du même artefact sur les deux stockages ; lister tous les constructeurs de `Symbol` avant d'écrire ; vérifier par `./mvnw -B -ntp -pl minos-domain,minos-provider-scip -am test` et `python scripts/architecture/check-module-boundaries.py`
- [ ] 2.3 Rouge : tests du codec pour l'aller-retour au format 4, la relecture des fixtures de formats 1 à 3 sans étendue, le repli en format 2 d'un snapshot qui porte un surrogate isolé, le refus du format 5 et l'absence de réécriture ; vérifier qu'ils échouent
- [ ] 2.4 Correction selon D2 et D3 : `SnapshotCodecV4`, écriture en 4 ou en 2 selon DATA-0090 (point 7), fixture `v4-well-formed.knowledge` ; amplification du format 4 dans `SnapshotLimits` et invariant du point 14 vérifié ; tests des deux backends (PostgreSQL sur le serveur fourni, sauté sinon et compté) ; vérifier par `./mvnw -B -ntp -pl minos-storage -am test`

## 3. Documents sémantiques

- [ ] 3.1 Rouge : tests de `minos-application` pour les six scénarios de `recherche-semantique` ; vérifier qu'ils échouent
- [ ] 3.2 Correction selon D5 et D6 dans `SemanticDocumentFactory` et l'état de l'index, `DOCUMENT_VERSION` à 2 ; relire puis régénérer les goldens et le classement figé concernés ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test` et `python scripts/quality/check-semantic-retrieval-consistency.py`
- [ ] 3.3 Mesurer avant et après, sur le corpus du banc : taille du snapshot, tas retenu par une vue de format 4 rapporté à son fichier (DATA-0090, point 13), durée de la synchronisation sémantique, poids du corpus hybride, durée de requête avec et sans index ; mesurer la pertinence contre la référence de 1.5, par catégorie, et le nombre de `CHUNK` qui perdent le nom de leur classe ; consigner dans le design et dans la fiche de mise en œuvre de DATA-0090 ; ne cocher qu'avec toutes ces valeurs
- [ ] 3.4 Comparer les chiffres de 3.3 aux seuils fixés par le propriétaire (`docs/project/sprints/campaigns/AUDIT-S31-S32.json`, `decisions`) et à la règle « aucune catégorie dégradée », puis consigner le verdict dans le design ; un seuil dépassé arrête le change, sans le livrer

## 4. Compatibilité

- [ ] 4.1 Build complet `./mvnw -B -ntp verify` sur le poste (un seul build Maven à la fois) ; consigner le résultat
- [ ] 4.2 Écrire la note de version (rupture descendante, procédure de retour) et mettre à jour `docs/developer/indexing-and-storage.md`, `docs/developer/domain-model.md`, `docs/developer/semantic-hybrid-intelligence.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 4.3 Vérifier que `python scripts/ci/docker-gate.py scope` déclare la branche concernée : le contrôle exigé « Docker upgrade evidence gate » met alors à jour le `main` d'avant (format 3) vers le candidat (format 4)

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
