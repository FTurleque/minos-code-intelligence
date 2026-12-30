# Tasks

## 1. Contrôle des réglages (AUD-DOC-13)

- [x] 1.1 Rouge : ajouter à `scripts/docs/test_product_facts.py`, sur des arbres temporaires, les sept scénarios d'auto-test de `surfaces-publiques` › Chaque réglage de configuration lu par MINOS est documenté, avec un cas par forme lue (littéral `minos.…`, constante `static final` ou `final static`, `getenv`, `getProperty`, littéral `MINOS_…_TOKEN` dans un `Set.of`) et un arbre conforme accepté ; constater l'échec
- [x] 1.2 Correction : ajouter le relevé, la liste fermée de D3 et la comparaison dans `scripts/docs/product-facts.py`, appelés par `render` ; vérifier que 1.1 passe, puis que l'auto-test échoue quand l'appel est retiré, quand une des deux directions de comparaison est retirée et quand un relevé vide est accepté

## 2. Page de référence

- [x] 2.1 Constater que `product-facts.py --check` refuse le dépôt et relever la liste des noms ; écrire `docs/user/configuration.md` selon D4 ; vérifier par `python scripts/docs/product-facts.py --check`
- [x] 2.2 Relire chaque ligne contre la classe qui lit le réglage (source, défaut, valeurs admises), et la section PostgreSQL contre `StorageBackendConfiguration`, `MinosRuntimeSettings` et `PostgresJdbcUrlPolicy` : `sslmode=verify-full`, identifiants hors de l'URL, extension `vector`, fichier de secret relatif confiné à `MINOS_HOME`, cas refusés après `nommer-un-mot-de-passe-postgresql-indisponible` ; consigner dans `design.md`, section « Défauts trouvés », ce que la relecture a corrigé ; le pilote la reprend dans la pull request
- [x] 2.3 Ajouter la page au tableau « Je veux… » de `docs/user/README.md` et y renvoyer depuis « Le stockage ne s'ouvre pas » de `troubleshooting.md` et depuis `production-installation.md` ; vérifier par `git grep -n configuration.md docs/user` et `python scripts/docs/check-current-docs.py`
- [x] 2.4 Décrire la règle et sa limite dans `docs/developer/quality-gates.md` ; reporter les deux premières vues et les deux exigences dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, en-tête « Relevé au commit » et nombre de l'index compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité avec les noms de tests, preuves manquantes nommées
- [x] 3.2 Lancer les contrôles ciblés (`product-facts.py --check` et son auto-test, `check-current-docs.py`, `check-post-mne.py`, `check-p0-p2.py`, `check-capability-dossiers.py`, `check-archived-change-links.py`), puis `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 3.3 Écrire dans `design.md`, section « Pour le suivi de l'audit », la ligne à reporter : AUD-DOC-13, implémenté et archivé par ce changement, ou ce qui reste. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` la reporte dans le suivi ; vérifier que chaque preuve citée existe

## Workflow follow-up

- Lancer `python .claude/scripts/run_gates.py` en entier sur le résultat intégré, avant le push : le pilote le fait.
- À l'archivage, déplacer sous « Traçabilité » les deux lignes de « Exigences à rattacher à l'archivage » du dossier `surfaces-publiques`, retirer cette section, puis rejouer `check-capability-dossiers.py`.
- Archiver sur la branche de campagne, avant le push, puis vérifier que la spec garde sa section `## Documentation liée`.
