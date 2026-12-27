## ADDED Requirements

### Requirement: Un import SCIP explicite renseigne le module de chaque symbole local
Après `import-scip`, `index --scip` ou l'import de l'API Java sans module imposé, chaque symbole local SHALL porter l'identifiant du module découvert qui contient son fichier, selon la règle de l'indexation autonome. Un symbole externe ou hors de tout module SHALL rester sans module. Un module imposé par `--module` SHALL être appliqué à tous les symboles, sans découverte.

#### Scenario: Même attribution que l'indexation autonome
- **GIVEN** un projet de deux modules et un artefact SCIP qui couvre les deux
- **WHEN** il est publié par l'import explicite, puis par le chemin autonome
- **THEN** les symboles locaux portent les mêmes identifiants de module, et les deux modules sont représentés

#### Scenario: Vérification d'architecture sur un index importé
- **GIVEN** le même projet, importé sans `--module`
- **WHEN** `minos architecture-check` puis `minos hotspots` sont exécutés
- **THEN** le premier rend un verdict et le second une ligne par module, sans `NO_MODULE_IN_SNAPSHOT`

#### Scenario: Module imposé
- **GIVEN** le même artefact, importé avec `--module equipe-a`
- **WHEN** ses symboles sont lus
- **THEN** ils portent tous `equipe-a`

#### Scenario: Fichier hors de tout module
- **GIVEN** un artefact dont un symbole local est hors de tout module découvert et dont un autre est externe
- **WHEN** il est importé
- **THEN** ces deux symboles restent sans module et l'import réussit

### Requirement: Un import sans découverte possible reste publié et le dit
Si la découverte du projet échoue ou ne trouve aucun module, l'import explicite SHALL publier le snapshot sans module et SHALL le dire dans le diagnostic de son résultat, sans chemin absolu ni cause interne. Il SHALL NOT publier une attribution partielle.

#### Scenario: Découverte en échec
- **GIVEN** un service de découverte qui échoue
- **WHEN** un artefact valide est importé
- **THEN** le snapshot est actif, aucun symbole n'a de module et le diagnostic dit que les modules n'ont pas été attribués
- **AND** le diagnostic ne contient aucun chemin absolu

### Requirement: Réimporter un artefact ne crée pas de conflit d'identité
L'identifiant de snapshot par défaut d'un import SHALL dépendre du contenu de l'artefact et de ce que MINOS y ajoute : module imposé, provider et version, attribution des modules, révision de l'ingestion. Deux imports du même artefact dans le même état SHALL garder le même identifiant. Un artefact modifié après le calcul de l'identifiant SHALL rester refusé.

#### Scenario: Artefact déjà importé sans module
- **GIVEN** un stockage, fichier puis PostgreSQL, qui contient un artefact importé sous son identifiant antérieur, sans module
- **WHEN** le même artefact est importé de nouveau
- **THEN** l'import réussit, le nouveau snapshot est actif et ses symboles portent leur module

#### Scenario: Module imposé après un import sans découverte
- **GIVEN** un stockage PostgreSQL qui contient un artefact importé sans découverte possible
- **WHEN** le même artefact est importé avec `--module equipe-a`
- **THEN** l'import réussit sous un autre identifiant et ses symboles portent `equipe-a`

#### Scenario: Import répété
- **GIVEN** un artefact importé, sans changement du projet
- **WHEN** il est importé une seconde fois
- **THEN** l'identifiant est le même et l'import réussit

#### Scenario: Artefact modifié pendant l'import
- **GIVEN** un artefact remplacé entre le calcul de l'identifiant et sa lecture
- **WHEN** l'import le lit
- **THEN** il échoue et le snapshot actif ne change pas
