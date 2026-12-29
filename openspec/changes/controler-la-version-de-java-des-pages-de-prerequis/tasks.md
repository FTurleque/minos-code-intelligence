# Tasks

## 1. Version de Java des pages de prérequis (AUD-DOC-06)

- [ ] 1.1 Rouge : ajouter à `scripts/quality/test_check_toolchain_baseline.py` les cas des trois scénarios d'auto-test de `socle-d-execution` › La version majeure de Java écrite dans les pages de prérequis est celle de la baseline, chaque refus apparié à la même écriture avec 21 ; compléter les arbres temporaires avec les pages de la liste ; constater l'échec des refus
- [ ] 1.2 Correction : ajouter la règle 16 et sa liste dans `scripts/quality/check-toolchain-baseline.py`, docstring comprise (formes non lues), et l'appeler depuis `check` ; vérifier que 1.1 passe, puis que l'auto-test échoue quand l'appel est retiré, quand une page sort de la liste quand la comparaison accepte tout majeur et quand la garde de gauche admet un tiret
- [ ] 1.3 Constater que le gate refuse le dépôt sur `docs/user/installation.md:8` et `docs/developer/semantic-hybrid-intelligence.md:270`, corriger ces deux lignes, puis vérifier par `python scripts/quality/check-toolchain-baseline.py`
- [ ] 1.4 Documentation : décrire la règle 16 dans `docs/developer/quality-gates.md`, compléter les deux vues existantes et la traçabilité de `docs/architecture/diagrams/capacites/socle-d-execution.md`, en-tête « Relevé au commit » compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 1.5 GEN-0077, « Automated Enforcement » : ajouter la règle 16 à la liste des règles de `check-toolchain-baseline.py`, après la règle 15 ; constatation, la décision ne change pas. Vérifier par `archgate check` et par relecture contre la docstring du gate

## 2. Clôture

- [ ] 2.1 Remplir la matrice de traçabilité avec les noms de tests, preuves manquantes nommées
- [ ] 2.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 2.3 Écrire dans `design.md`, section « Pour le suivi de l'audit », la ligne à reporter : AUD-DOC-06, implémenté et archivé par ce changement, ou ce qui reste. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` la reporte dans le suivi ; vérifier que chaque preuve citée existe

## Workflow follow-up

- Archiver sur la branche de campagne, avant le push, puis vérifier que la spec garde sa section `## Documentation liée`.
