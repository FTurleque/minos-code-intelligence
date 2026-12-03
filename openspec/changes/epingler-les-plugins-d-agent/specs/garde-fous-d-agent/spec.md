## ADDED Requirements

### Requirement: Les marketplaces de plugins d'agent sont épinglés par commit
Chaque entrée d'`extraKnownMarketplaces` de `.claude/settings.json` SHALL porter un `ref` égal au SHA complet d'un commit (40 caractères hexadécimaux minuscules). `scripts/quality/check-agent-plugins.py` SHALL échouer sur une entrée sans `ref`, avec une branche, un tag ou un SHA abrégé, et sur un fichier de réglages absent ou illisible.

#### Scenario: Marketplace sans SHA complet
- **GIVEN** l'auto-test du gate, avec tour à tour un marketplace sans `ref`, avec `"ref": "main"`, avec `"ref": "v1.0.0"`, avec un SHA de 12 caractères et avec un SHA de 40 caractères en majuscules
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** chaque variante est refusée, message nommant le marketplace
- **AND** un marketplace dont le `ref` est un SHA de 40 caractères minuscules est accepté

#### Scenario: Réglages illisibles
- **GIVEN** l'auto-test du gate, avec un arbre sans `.claude/settings.json`, puis un fichier au JSON invalide, puis un `extraKnownMarketplaces` qui n'est pas un objet
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate

#### Scenario: Réglages du dépôt
- **WHEN** `python scripts/quality/check-agent-plugins.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: Chaque plugin d'agent activé est déclaré et documenté
Chaque valeur d'`enabledPlugins` SHALL être un booléen. Chaque clé `<plugin>@<marketplace>` activée SHALL désigner un marketplace déclaré dans `extraKnownMarketplaces` et figurer entre accents graves dans `docs/developer/ai-configuration.md` et dans `docs/developer/supply-chain.md`. Le gate SHALL échouer sinon, et sur une page absente.

#### Scenario: Plugin d'un marketplace non déclaré
- **GIVEN** l'auto-test du gate, avec `"outil@inconnu": true` dans `enabledPlugins` et aucun marketplace `inconnu`
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** le cas est refusé, message nommant `outil@inconnu`

#### Scenario: Valeur non booléenne
- **GIVEN** l'auto-test du gate, avec `"outil@epingle": "yes"` dans `enabledPlugins`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé, message nommant `outil@epingle`

#### Scenario: Plugin activé absent d'une page
- **GIVEN** l'auto-test du gate, avec un plugin activé d'un marketplace épinglé que `ai-configuration.md` ne nomme pas, puis que `supply-chain.md` ne nomme pas, puis un arbre sans l'une des deux pages
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate
- **AND** le même plugin nommé entre accents graves dans les deux pages est accepté

### Requirement: La chaîne d'approvisionnement décrit les plugins d'agent
`docs/developer/supply-chain.md` SHALL avoir une section « Plugins d'agent » qui donne, pour chaque plugin activé, sa source, le commit épinglé, ce qu'il exécute et la raison de la dépendance, et la procédure de montée d'un SHA. `docs/developer/ai-configuration.md` SHALL nommer la version minimale de Claude Code qu'exige l'épinglage.

#### Scenario: Section des plugins d'agent
- **WHEN** `git grep -n "^## Plugins d'agent" docs/developer/supply-chain.md` puis `git grep -n "2.1.324" docs/developer/ai-configuration.md` sont exécutés
- **THEN** chaque recherche rend au moins une ligne
