## ADDED Requirements

### Requirement: La mémoire d'agent versionnée ne porte que des leçons durables
Chaque fichier de `.claude/agent-memory/<agent>/` autre que `MEMORY.md` SHALL être un `.md` dont l'en-tête donne un nom, une description et un seul type, `feedback` ou `reference`. `scripts/quality/check-agent-memory.py` SHALL échouer sur un autre type, un fichier ou un dossier nommé `project_*` ou `user_*`, un en-tête absent ou illisible et un fichier hors d'un dossier d'agent.

#### Scenario: Type refusé
- **GIVEN** l'auto-test du gate, avec une mémoire de type `project`, puis `user`, puis un fichier `project_sprint.md` de type `feedback`
- **WHEN** `python scripts/quality/test_check_agent_memory.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier
- **AND** la même mémoire de type `feedback` ou `reference`, sous un autre nom, est acceptée

#### Scenario: En-tête illisible
- **GIVEN** l'auto-test du gate, avec un fichier sans en-tête, un en-tête non fermé, sans type, avec deux types, sans nom, sans description ou avec une valeur non citée que YAML lirait autrement, puis un fichier qui n'est pas en UTF-8
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Fichier hors format
- **GIVEN** l'auto-test du gate, avec un fichier `.txt` ou `.MD` dans un dossier d'agent, un fichier posé à la racine de `.claude/agent-memory/` et une leçon rangée dans un dossier `project_sprint/`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Mémoire du dépôt
- **WHEN** `python scripts/quality/check-agent-memory.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: L'index de la mémoire d'agent correspond à ses fichiers
Chaque dossier d'agent SHALL avoir un `MEMORY.md` qui lie exactement une fois chaque fichier de mémoire du dossier et aucun fichier absent, par des entrées `- [titre](fichier)` seulement. Le gate SHALL échouer sinon, et quand `.claude/agent-memory/` ne contient aucun dossier d'agent.

#### Scenario: Fichier hors de l'index
- **GIVEN** l'auto-test du gate, avec une mémoire que l'index ne lie pas, puis une mémoire qu'il lie deux fois
- **WHEN** `python scripts/quality/test_check_agent_memory.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la mémoire

#### Scenario: Entrée sans fichier
- **GIVEN** l'auto-test du gate, avec une entrée d'index vers un fichier absent, puis le même lien écrit hors d'une entrée (`* `, en retrait, dans une phrase)
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la cible

#### Scenario: Mémoire ou index absent
- **GIVEN** l'auto-test du gate, avec un dossier d'agent sans `MEMORY.md`, un index qui n'est pas en UTF-8, puis un arbre sans mémoire d'agent
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate
