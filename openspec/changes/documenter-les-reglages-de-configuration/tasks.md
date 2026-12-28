# Tasks

## 1. Contrôle des réglages (AUD-DOC-13)

- [ ] 1.1 Rouge : ajouter à `scripts/docs/test_product_facts.py`, sur des arbres temporaires, les six scénarios d'auto-test de `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté, avec un cas par forme lue (constante, `getenv`, `getProperty`, littéral `MINOS_…_TOKEN` dans un `Set.of`) et un arbre conforme accepté ; constater l'échec
- [ ] 1.2 Correction : ajouter le relevé, la liste fermée de D3 et la comparaison dans `scripts/docs/product-facts.py`, appelés par `render` ; vérifier que 1.1 passe, puis que l'auto-test échoue quand l'appel est retiré, quand une des deux directions de comparaison est retirée et quand un relevé vide est accepté

## 2. Page de référence

- [ ] 2.1 Constater que `product-facts.py --check` refuse le dépôt et relever la liste des noms ; écrire `docs/user/configuration.md` selon D4 ; vérifier par `python scripts/docs/product-facts.py --check`
- [ ] 2.2 Relire chaque ligne contre la classe qui lit le réglage (source, défaut, valeurs admises), et la section PostgreSQL contre `StorageBackendConfiguration`, `MinosRuntimeSettings` et `PostgresJdbcUrlPolicy` : `sslmode=verify-full`, identifiants hors de l'URL, extension `vector`, fichier de secret relatif confiné à `MINOS_HOME` ; consigner dans la PR les défauts trouvés
- [ ] 2.3 Ajouter la page au tableau « Je veux… » de `docs/user/README.md` et y renvoyer depuis « Le stockage ne s'ouvre pas » de `troubleshooting.md` et depuis `production-installation.md` ; vérifier par `git grep -n configuration.md docs/user` et `python scripts/docs/check-current-docs.py`
- [ ] 2.4 Décrire la règle et sa limite dans `docs/developer/quality-gates.md` ; reporter les deux premières vues et les deux exigences dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, en-tête « Relevé au commit » et nombre de l'index compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité avec les noms de tests, preuves manquantes nommées
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 3.3 Vérifier que le suivi de l'audit dit AUD-DOC-13 corrigé, ou nommer le reste

## Workflow follow-up

- Archiver après fusion, puis vérifier que la spec garde sa section `## Documentation liée`.
