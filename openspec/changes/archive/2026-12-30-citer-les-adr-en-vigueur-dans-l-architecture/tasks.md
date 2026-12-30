# Tasks

## 1. Gate des citations (AUD-DOC-10)

- [x] 1.1 Rouge : écrire `scripts/docs/test_check_adr_citations.py` sur arbres temporaires, un cas refusé et un cas accepté par règle selon les scénarios des deux exigences de `controles-de-fusion`, frontière du périmètre et ensembles vides compris, chacun passant par le point d'entrée du gate ; constater l'échec
- [x] 1.2 Correction : écrire `scripts/docs/check-adr-citations.py` (`--root`, `gate_cli`, exceptions de D3, limites dans l'en-tête) ; vérifier que l'auto-test passe, et que désactiver une à une les règles (archivé, inconnu, forme courte, préfixe, exception inutile, ensemble vide) fait rougir au moins un cas
- [x] 1.3 Constater le rouge réel : lancer le gate sur le dépôt et comparer sa liste au relevé du design ; expliquer tout écart

## 2. Correction des documents et câblage (AUD-DOC-10)

- [x] 2.1 Corriger les sections arc42 01 à 08, 10 et 12 : pour chaque citation d'un archivé, ouvrir l'ADR en vigueur, y retrouver l'affirmation, écrire son identifiant ; sans correspondance, retirer la référence ou citer la vraie source (CO-3, CT-7, PA-4 et les citations de 0036 et 0045 en premier)
- [x] 2.2 Même travail dans les vues de `docs/architecture/diagrams/`, puis passer les citations d'ADR en vigueur à leur identifiant complet dans tout le périmètre, `docs/architecture/README.md` compris ; ne pas toucher à `module-dependencies.md`, généré, sans corriger son générateur
- [x] 2.3 Vérifier par `python scripts/docs/check-adr-citations.py`, `python scripts/docs/check-archived-change-links.py` et `python scripts/architecture/check-module-boundaries.py` ; le premier ne nomme plus que les deux étapes de 2.4, et réussit sur une copie câblée
- [x] 2.4 Câbler le gate et son auto-test dans le job `invariants` de `.github/workflows/pr-ci.yml`, après le vert de 2.3 ; vérifier par `check-ci-wiring.py`, `check-single-execution.py` et `check-audit-remediation-v2.py`, et constater que `check-ci-wiring.py` échoue sans l'étape de l'auto-test
- [x] 2.5 Documentation : décrire le gate, ses exceptions et ses limites dans `docs/developer/quality-gates.md`, le nommer dans `.claude/rules/adr.md`, reporter les vues dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` et le nombre de diagrammes dans l'index

## 3. Clarification d'ARCH-0072 (AUD-DOC-15)

- [x] 3.1 Relire les exécuteurs de `scripts/quality/check-java-ast-provider-consistency.py` (`pr-ci.yml`, `check-post-mne.py`, scripts `run-final` des jalons), puis réécrire la ligne 170 d'ARCH-0072 sur le modèle de BE-0089, sans toucher à la décision : le job `invariants` lance le gate, par son auto-test et par `check-post-mne.py`, et les scripts `run-final` des jalons M22 à M26 le lancent aussi ; vérifier par ce gate, son `--self-test`, `python scripts/remediation/check-post-mne.py` et `archgate check`

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes
- [x] 4.2 Vérifier le dossier par `python scripts/docs/check-capability-dossiers.py` et les specs par `openspec validate --all --strict`
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py --fast` ; la série complète se lance à l'intégration
- [x] 4.4 Lister les documents restants avant archivage (STATUS, ROADMAP) et dire pour chacun fait ou sans objet : STATUS, sans objet, aucune capacité du produit ne change ; ROADMAP, sans objet, aucun jalon ne porte ce changement

## Workflow follow-up

- Archiver le changement sur la branche de campagne, avant le push (`openspec archive citer-les-adr-en-vigueur-dans-l-architecture -y`), puis vérifier que la spec garde sa section `## Documentation liée`.
- À l'archivage, ajouter au dossier `controles-de-fusion` une ligne de traçabilité par exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
