# Tasks

## 1. Vues des dossiers

- [x] 1.1 Ajouter le tableau de couverture des dix vues aux 23 dossiers et dessiner les vues manquantes à partir du code relu
- [x] 1.2 Contrôler la syntaxe des 161 diagrammes et l'existence dans les sources des noms de code qu'ils citent
- [x] 1.3 Mettre à jour l'index `docs/architecture/diagrams/capacites/README.md` et le guide `docs/developer/openspec-detailed-uml.md`

## 2. Exigences périmées

- [x] 2.1 Éprouver sur une copie temporaire les scénarios du garde de frontières (`frontieres-de-modules`), avant et après correction
- [x] 2.2 Écrire les deltas des exigences listées dans la traçabilité du design ; vérifier par `openspec validate completer-les-vues-des-capacites --strict`
- [x] 2.3 Retirer du Purpose de `installation-des-providers` la phrase sur Coursier, contredite par l'exigence sur le classpath revérifié
- [x] 2.4 Relier dans les dossiers chaque écart corrigé à ce changement

## 3. Clôture

- [ ] 3.1 **(manuelle)** Relecture par le propriétaire de la configuration, des dossiers et des deltas
- [x] 3.2 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py`, `check-current-docs.py`, `product-facts.py --check` et `run_gates.py --fast`
- [ ] 3.3 À l'archivage, ajouter au dossier `decouverte-et-negociation` la ligne de traçabilité de l'exigence nouvelle et clore les écarts corrigés, puis rejouer `check-capability-dossiers.py`

## Workflow follow-up

- Archiver après revue (`openspec archive completer-les-vues-des-capacites -y`), puis vérifier que les specs gardent leur section `## Documentation liée`.
