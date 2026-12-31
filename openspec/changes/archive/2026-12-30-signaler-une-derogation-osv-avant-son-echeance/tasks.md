# Tasks

Toutes les tâches portent AUD-DEP-23. Préalable : `reevaluer-les-derogations-osv` intégré à la branche de campagne, sinon le gate refuse les dérogations du dépôt.

## 1. Client OSV partagé

- [x] 1.1 Relever que `python scripts/quality/check-embedded-tools-advisories.py --self-test` passe, chercher `Query`, `ServiceUnavailable`, `fetch_json` et `query_advisories` dans `scripts/` (skill `minos-literal-gates`), puis les déplacer avec leurs constantes dans `scripts/quality/osv_client.py`, sans changer un cas de l'auto-test ; vérifier que le même nombre de tests passe

## 2. Forme d'une dérogation

- [x] 2.1 Rouge : écrire dans `scripts/quality/test_check_osv_waivers.py` les cas de `audit-qualite-code` › Une dérogation OSV mal formée est refusée à chaque pull request, chaque refus apparié à une dérogation acceptée ; constater leur échec
- [x] 2.2 Correction selon D1 et D2 : `scripts/quality/check-osv-waivers.py`, docstring comprise (formes lues, verrous non lus, ce que le gate ne prouve pas), fichiers cherchés par `gate_cli.repository_files` ; vérifier que 2.1 passe et qu'un appel réseau pendant le mode statique ferait échouer le test
- [x] 2.3 Câbler le gate et son auto-test dans le job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `python scripts/quality/check-ci-wiring.py`, `python scripts/quality/check-workflow-pins.py` et `python scripts/quality/check-osv-waivers.py`
- [x] 2.4 Preuve : sur copie, retirer tour à tour chaque règle (échéance, raison, avis répété, autre table, verrou voisin, TOML illisible) puis son appel depuis `main()` ; vérifier que chaque mutation fait échouer l'auto-test

## 3. Veille planifiée

- [x] 3.1 Rouge : ajouter au même auto-test les cas de `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile, à 21 et à 22 jours, avec une date fixée et des réponses simulées, pour chacune des quatre formes de verrou ; constater leur échec
- [x] 3.2 Correction selon D3 et D4 : mode `--watch` ; vérifier que 3.1 passe
- [x] 3.3 Ajouter l'étape à `.github/workflows/embedded-tools-advisories.yml` selon D5 et compléter son en-tête ; vérifier le YAML par `yaml.safe_load` et `python scripts/quality/check-workflow-pins.py`
- [x] 3.4 Preuve : sur copie, passer la borne à 20 puis à 22 jours, chercher l'avis dans tous les verrous du dépôt, traiter un service injoignable comme une réponse vide ; vérifier que chaque mutation fait échouer l'auto-test. Lancer une fois `python scripts/quality/check-osv-waivers.py --watch` contre l'API réelle et dater sa sortie
- [x] 3.5 Documentation : compléter `docs/developer/supply-chain.md` et `docs/developer/quality-gates.md` ; compléter la vue des contrôles et ajouter la vue d'activité dans `docs/architecture/diagrams/capacites/audit-qualite-code.md`, avec le nombre de diagrammes dans l'index ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict` ; vérifier qu'ils passent. Le pilote lance la série complète (`python .claude/scripts/run_gates.py`) avant le push
- [x] 4.3 Consigner le résultat dans design.md

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Lancer `.github/workflows/embedded-tools-advisories.yml` par `workflow_dispatch` et relever la sortie des deux étapes.
- Suivi de l'audit : résultat écrit une fois en fin de campagne.

## Workflow follow-up

- Dans le commit d'archivage, ajouter les lignes des deux exigences au dossier `audit-qualite-code` et vérifier que la spec garde sa section `## Documentation liée`.
