## ADDED Requirements

### Requirement: Les liens relatifs des changements archivés mènent à un fichier du dépôt
Dans les fichiers Markdown de `openspec/changes/archive/`, la cible de tout lien relatif SHALL exister dans le dépôt, à la casse près. `scripts/docs/check-archived-change-links.py` SHALL échouer en nommant le fichier, la ligne et la cible sinon, et SHALL échouer si le dossier des archives manque ou ne contient aucun fichier Markdown. Les blocs de code, le code en ligne, les URL et les ancres pures SHALL NOT être lus comme des liens.

#### Scenario: Archivage sans recalcul de la profondeur
- **GIVEN** un changement archivé dont la proposition garde `../../../docs/x.md`, cible valide avant l'archivage
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il se termine avec le code 1, nomme le fichier, la ligne et la cible
- **AND** il propose `../../../../docs/x.md`, qui existe

#### Scenario: Cible qui ne diffère que par la casse
- **GIVEN** un lien archivé vers `SUIVI.MD` alors que le fichier s'appelle `SUIVI.md`
- **WHEN** le gate est exécuté, sous Windows comme sous Linux
- **THEN** il se termine avec le code 1

#### Scenario: Cible séparée par des barres obliques inverses
- **GIVEN** un lien archivé vers un fichier existant, écrit avec `\` au lieu de `/`
- **WHEN** le gate est exécuté, sous Windows comme sous Linux
- **THEN** il se termine avec le code 1

#### Scenario: Cible hors du dépôt
- **GIVEN** un lien archivé dont les `..` remontent au-dessus de la racine du dépôt
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 1

#### Scenario: Texte qui n'est pas un lien relatif
- **GIVEN** un fichier archivé où une cible absente n'apparaît que dans un bloc de code ou du code en ligne, à côté d'une URL et d'une ancre pure
- **WHEN** le gate est exécuté
- **THEN** il ne signale aucune de ces formes

#### Scenario: Archives absentes
- **GIVEN** une racine sans `openspec/changes/archive/`, ou dont ce dossier n'a aucun fichier Markdown
- **WHEN** le gate est exécuté avec `--root` sur cette racine
- **THEN** il se termine avec le code 1

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des liens
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 0 et affiche le nombre de fichiers et de liens lus

### Requirement: Un lien archivé sans cible n'est toléré que par une liste nominative
Un lien relatif archivé dont la cible n'existe plus nulle part SHALL être toléré seulement par une entrée de `TOLERATED_LINKS` qui nomme le fichier, la cible et la raison. `check-archived-change-links.py` SHALL échouer sur une entrée sans raison et sur une entrée qui ne correspond plus à aucun lien cassé.

#### Scenario: Lien toléré
- **GIVEN** une entrée motivée pour le fichier et la cible exacts d'un lien cassé
- **WHEN** `python scripts/docs/test_check_archived_change_links.py` évalue ce cas
- **THEN** le gate ne signale pas ce lien, et signale toujours la même cible dans un autre fichier

#### Scenario: Entrée obsolète
- **GIVEN** une entrée dont le lien est corrigé, ou n'existe plus
- **WHEN** le même auto-test évalue ce cas
- **THEN** le gate échoue en nommant l'entrée à retirer

#### Scenario: Entrée sans raison
- **GIVEN** une entrée dont la raison est vide
- **WHEN** le même auto-test évalue ce cas
- **THEN** le gate échoue en nommant l'entrée

### Requirement: Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java
Les pages de `docs/architecture/arc42/` SHALL nommer le pilote PostgreSQL et les bibliothèques Java du produit sans leur numéro de version, et SHALL renvoyer au POM qui le porte.

#### Scenario: Vues sans version recopiée
- **GIVEN** le dépôt après correction
- **WHEN** `git grep -niE "(postgresql|pgjdbc|jackson|jgit|bindings|mcp) [0-9]+\.[0-9]" -- docs/architecture/arc42` est exécuté
- **THEN** la commande ne rend aucune ligne et se termine avec le code 1

#### Scenario: Version réintroduite
- **GIVEN** une copie de travail où `05-vue-blocs.md` écrit de nouveau `postgresql 42.7.14`
- **WHEN** la même commande est exécutée
- **THEN** elle rend cette ligne et se termine avec le code 0, ce que la revue refuse
