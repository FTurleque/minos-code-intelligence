# Tasks

## 1. Dernière release, dates et versions figées (AUD-DOC-07, AUD-DOC-14)

- [x] 1.1 Rouge : dans `scripts/docs/check-current-docs.py`, écrire le validateur des trois règles de `chaine-de-livraison` et l'appeler depuis `evaluate` ; constater que le gate refuse le dépôt sur le titre `README.md:77`, sur la date de la 1.2.0 dans `ROADMAP.md`, puis sur les sept versions figées (corriger une cause à la fois pour voir la suivante)
- [x] 1.2 Rouge : retirer des deux gates les repères de la 1.0.1 exigés dans `README.md` et `docs/user/production-installation.md` (`check-current-docs.py`, `product-facts.py`), et faire comparer la date et le SHA de la 1.0.1 à `docs/user/release-notes/1.0.1.md` ; vérifier par `scripts/docs/test_product_facts.py`, avec un cas où la note porte un autre SHA, refusé, et un cas conforme, accepté
- [x] 1.3 Déclarer dans `STRUCTURED_MUTATIONS` une mutation par branche : version, date ou note retirée de chaque page ; titre d'une autre version dans chaque page ; `STATUS.md` sans release, puis sans date ; date fausse dans la feuille de route et dans le README ; ligne absente, puis en double ; une version figée par forme lue. Vérifier par `python scripts/docs/check-current-docs.py --self-test`, puis retirer l'appel depuis `evaluate` et constater que l'auto-test échoue
- [x] 1.4 Correction des pages : `README.md` (récit, titre d'installation, runtime Windows, capacités livrées sur `main` après la 1.3.0 : explorateur, carte 2D, pgAdmin, `change-impact`, `architecture-check`, `hotspots`, chacune avec son état de qualification et la mention « pas encore dans une version publiée »), `docs/user/production-installation.md` (`:7`, `:67`, phrase sur les attestations, section 15), `docs/user/installation.md`, `docs/user/cli.md`, `docs/user/mcp.md`, date de la 1.2.0 dans `docs/project/governance/ROADMAP.md` ; vérifier par `check-current-docs.py`, `product-facts.py --check`, `check-post-mne.py`, `check-post228-hardening.py` et `check-archived-change-links.py`

## 2. Documentation des gates et de la release

- [x] 2.1 Décrire les trois règles et leurs limites dans `docs/developer/quality-gates.md` ; corriger `.claude/skills/minos-release-promotion/SKILL.md` selon D4 ; vérifier par relecture contre `evaluate` et par `python scripts/docs/check-archived-change-links.py`
- [x] 2.2 Reporter les deux vues et les trois exigences dans `docs/architecture/diagrams/capacites/chaine-de-livraison.md`, mettre à jour son en-tête « Relevé au commit » et le nombre de l'index ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité avec les mutations écrites, preuves manquantes nommées
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, les auto-tests des scripts touchés (`check-current-docs.py --self-test`, `check-current-docs-vertical-extension.py --self-test`, `test_product_facts.py`, `test_literal_gate.py`), `check-ci-wiring.py`, `check-single-execution.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 3.3 Écrire dans `design.md`, section « Pour le suivi de l'audit », la ligne à reporter : AUD-DOC-07 et la part « pages d'accueil » d'AUD-DOC-14, implémenté et archivé par ce changement, ou ce qui reste. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` la reporte dans le suivi ; vérifier que chaque preuve citée existe

## Workflow follow-up

- Archiver sur la branche de campagne, avant le push, puis vérifier que la spec garde sa section `## Documentation liée`.

## À vérifier après la fusion

- `windows-installer.yml`, que déclenche une modification de `docs/user/production-installation.md`, est vert sur la pull request.
