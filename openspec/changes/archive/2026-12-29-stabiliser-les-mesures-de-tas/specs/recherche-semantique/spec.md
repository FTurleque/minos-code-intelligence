## ADDED Requirements

### Requirement: La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe
Le test qui compare le poids estimé d'un corpus hybride au tas qu'il retient SHALL obtenir chaque mesure de tas par des collectes répétées jusqu'à ce que deux lectures consécutives soient égales, dans une limite de tours. Il SHALL NOT attendre une durée fixe entre les collectes. Si la limite est atteinte sans stabilité, la mesure MUST lever une erreur qui le dit, sans conclure sur le poids.

#### Scenario: Corpus de chaque alphabet
- **GIVEN** les corpus ASCII, latin, CJK, mêlé et à identifiants composés du test
- **WHEN** le tas est mesuré avant et après la première recherche hybride de chacun
- **THEN** chaque mesure est la valeur commune de deux lectures consécutives et le poids estimé est supérieur ou égal au tas retenu

#### Scenario: Tas jamais stable
- **GIVEN** l'aide de mesure appelée avec une source de lectures injectée dont les valeurs diffèrent à chaque tour
- **WHEN** la limite de tours est atteinte
- **THEN** elle lève une erreur d'assertion qui nomme l'instabilité, après exactement ce nombre de lectures

#### Scenario: Stabilité au dernier tour permis
- **GIVEN** une source injectée dont seules les deux dernières lectures permises sont égales
- **WHEN** le tas est mesuré
- **THEN** la mesure rend cette valeur commune
