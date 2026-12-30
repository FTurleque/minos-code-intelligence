## ADDED Requirements

### Requirement: Une commande ou un outil MCP ajouté depuis la dernière release est annoncé
Toute entrée du catalogue généré absente du catalogue au tag de la dernière release de `STATUS.md` SHALL être nommée, en code en ligne, dans `docs/user/release-notes/unreleased.md` ou dans la note d'une version plus haute que cette release. `product-facts.py --check` SHALL échouer sinon, en nommant l'entrée, et quand ce tag ou son catalogue ne se lit pas, en indiquant comment récupérer les tags. Une commande déjà livrée mais nouvelle au catalogue SHALL être dite telle.

#### Scenario: Ajout non annoncé
- **GIVEN** l'auto-test du générateur, avec un dépôt temporaire étiqueté, puis une commande `explorer serve` et un outil `minos_source` ajoutés au catalogue sans être nommés dans les notes
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** les deux entrées sont refusées par leur nom
- **AND** une entrée nommée seulement en prose, ou comme partie d'un nom plus long, reste refusée

#### Scenario: Note renommée avant le tag
- **GIVEN** le même auto-test, avec les ajouts nommés dans la note de la version suivante et un `unreleased.md` réduit à son en-tête
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est accepté
- **AND** les mêmes ajouts nommés seulement dans la note de la dernière release sont refusés

#### Scenario: Tag illisible
- **GIVEN** le même auto-test, avec un dépôt sans le tag de la dernière release, puis un tag sans catalogue
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, le premier avec la commande `git fetch --tags`

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, dont les notes nomment `minos explorer serve`
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté dans un clone qui porte `v1.3.0`
- **THEN** il se termine avec le code 0

### Requirement: Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles
Avant qu'une release soit étiquetée, les notes de sa version SHALL annoncer chaque comportement visible d'un utilisateur livré depuis la release précédente, avec ses limites de qualification et l'action de mise à jour s'il en faut une. Elles SHALL NOT présenter comme nouveau ce que la release précédente contenait déjà. La liste vient d'un rapprochement avec les changements archivés, consigné dans la conception du changement et repris dans sa pull request.

#### Scenario: Explorateur sémantique
- **GIVEN** l'explorateur livré après la 1.3.0, dont `docs/user/semantic-explorer.md` donne les limites
- **WHEN** un utilisateur lit les notes de la prochaine version
- **THEN** il y trouve `minos explorer serve`, la carte 2D et ce qui n'est pas qualifié

#### Scenario: Livraison déjà publiée
- **GIVEN** `AddProject`, présent dans l'arbre du tag `v1.3.0`
- **WHEN** le rapprochement est fait
- **THEN** les notes ne l'annoncent pas comme nouveau

#### Scenario: Commande ancienne, nouvelle au catalogue
- **GIVEN** `minos mcp`, exécutable en 1.3.0 mais absent de l'aide et du catalogue de ce tag
- **WHEN** l'aide et le catalogue la listent
- **THEN** les notes disent que `minos --help` liste désormais `minos mcp`, sans la présenter comme une fonction nouvelle
