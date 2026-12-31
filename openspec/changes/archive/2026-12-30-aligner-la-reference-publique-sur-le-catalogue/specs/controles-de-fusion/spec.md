# Spec Delta

## ADDED Requirements

### Requirement: Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide
`product-facts.py` SHALL échouer quand `docs/user/cli.md` ne montre pas, dans un bloc de code ou entre accents graves, une commande de l'aide générale ou une opération de l'aide de `ide`. L'erreur SHALL nommer chaque absente. Un nom plus long qui commence par le même mot SHALL NOT compter. Une aide de `ide` sans opération lisible SHALL être un échec.

#### Scenario: Commande absente
- **GIVEN** un guide de test sans `hybrid status`
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme `hybrid status`

#### Scenario: Préfixe d'un autre nom
- **GIVEN** un guide de test qui montre `index-status` mais pas `index`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme `index`

#### Scenario: Opération ide absente ou illisible
- **GIVEN** un guide sans `ide program-graph`, puis une source de l'aide de `ide` sans liste d'opérations
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Guide du dépôt
- **GIVEN** le guide et les sources du dépôt
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il réussit

### Requirement: Un nombre d'outils MCP écrit dans un document courant est celui du catalogue
`product-facts.py` SHALL échouer quand un document courant écrit un nombre en chiffres, non précédé d'une lettre, suivi de « outils » ou « tools », avec « MCP » ou « read-only » admis entre les deux, et que ce nombre n'est pas celui du catalogue. L'erreur SHALL nommer le fichier, la ligne et le nombre. Les plans datés, l'historique, les ADR et les notes de version numérotées SHALL rester hors de cette lecture.

#### Scenario: Nombre périmé
- **GIVEN** une page développeur de test qui annonce un outil de moins que le catalogue
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme le fichier, la ligne et le nombre

#### Scenario: Numéro collé à une lettre
- **GIVEN** une page de test qui écrit « Five M27 tools », puis la même page avec « 27 tools »
- **WHEN** le même auto-test est exécuté
- **THEN** la première est acceptée, parce que `M27` n'est pas un nombre d'outils, et la seconde est refusée

#### Scenario: Document hors du périmètre
- **GIVEN** le même texte dans une note de version numérotée, puis dans un plan de `docs/project/roadmap/`
- **WHEN** le même auto-test est exécuté
- **THEN** aucun des deux n'est lu, et le même texte dans la note de la version à venir est refusé

#### Scenario: Aucun document lu
- **GIVEN** un arbre de test sans document courant
- **WHEN** le même auto-test est exécuté
- **THEN** le contrôle échoue ; un ensemble vide n'est jamais une réussite

### Requirement: Le guide des surfaces donne les codes de sortie de la CLI
La liste des codes de sortie de `docs/developer/public-surfaces.md` SHALL porter les mêmes valeurs que les constantes de codes de sortie de la CLI. `product-facts.py` SHALL échouer en nommant toute valeur absente ou en trop, et quand la liste ou les constantes ne sont pas lisibles.

#### Scenario: Code absent
- **GIVEN** un guide de test qui liste les codes 0, 1 et 2 pour une CLI qui a aussi le code 3
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme 3

#### Scenario: Code en trop
- **GIVEN** un guide de test qui liste un code que la CLI n'a pas
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme ce code

#### Scenario: Liste ou constantes illisibles
- **GIVEN** un guide sans la liste, puis une source sans constante lisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé
