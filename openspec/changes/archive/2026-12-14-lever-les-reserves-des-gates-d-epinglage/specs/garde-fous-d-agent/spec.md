## MODIFIED Requirements

### Requirement: Les marketplaces de plugins d'agent sont épinglés par commit
Chaque entrée d'`extraKnownMarketplaces` de `.claude/settings.json` SHALL porter un `ref` égal au SHA complet d'un commit (40 caractères hexadécimaux minuscules, rien avant ni après). `scripts/quality/check-agent-plugins.py` SHALL échouer sur une entrée sans `ref`, avec une branche, un tag ou un SHA abrégé, et sur un fichier de réglages absent ou illisible.

#### Scenario: Marketplace sans SHA complet
- **GIVEN** l'auto-test du gate, avec tour à tour un marketplace sans `ref`, avec `"ref": "main"`, avec `"ref": "v1.0.0"`, avec un SHA de 12, de 39 et de 41 caractères, avec un SHA de 40 caractères en majuscules et avec un SHA de 40 caractères suivi d'un saut de ligne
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
