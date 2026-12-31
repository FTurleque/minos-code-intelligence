## ADDED Requirements

### Requirement: Une seule case Codex est présentée comme déjà configurée
Quand Codex CLI et Codex Desktop sont détectés, le préflight SHALL déclarer déjà configuré le seul Codex que nomme le mode enregistré par MINOS (`cli`, ou `toml` pour Desktop). Sans mode connu, il SHALL n'en déclarer aucun. La page « Clients IA » SHALL alors décocher et désactiver l'autre case Codex, avec sa raison. Elle SHALL NOT s'ouvrir avec les deux cases cochées.

#### Scenario: Codex CLI déjà configuré
- **GIVEN** Codex CLI et Codex Desktop détectés, et un état Codex de mode `cli` pour cette installation
- **WHEN** `powershell -File scripts/install/verify-mcp-client-preflight.ps1` est exécuté
- **THEN** `CodexCli` porte `AlreadyManaged=1`, `CodexDesktop` porte `AlreadyManaged=0`, et les deux restent disponibles

#### Scenario: Codex Desktop déjà configuré
- **GIVEN** les deux Codex détectés, et un état Codex de mode `toml` pour cette installation
- **WHEN** le même script est exécuté
- **THEN** `CodexDesktop` porte `AlreadyManaged=1` et `CodexCli` porte `AlreadyManaged=0`

#### Scenario: État sans mode connu
- **GIVEN** les deux Codex détectés, et un état Codex géré dont le mode est absent ou inconnu
- **WHEN** le même script est exécuté
- **THEN** les deux Codex portent `AlreadyManaged=0`, et le préflight réussit

#### Scenario: Aucun Codex configuré
- **GIVEN** les deux Codex détectés, sans fichier d'état Codex
- **WHEN** le même script est exécuté
- **THEN** les deux Codex portent `AlreadyManaged=0`

#### Scenario: Codex CLI configuré mais commande inutilisable
- **GIVEN** un état Codex de mode `cli`, Codex Desktop détecté, et une commande `codex` absente ou qui ne répond pas dans le délai
- **WHEN** le même script est exécuté
- **THEN** `CodexCli` est indisponible, `CodexDesktop` reste disponible, et les deux portent `AlreadyManaged=0`

#### Scenario: Autre case réservée dans le gabarit
- **GIVEN** le gabarit de l'installeur
- **WHEN** `powershell -File scripts/install/verify-installer-template.ps1` est exécuté
- **THEN** il constate qu'après le préflight, la case Codex configurée décoche et désactive l'autre, et que le refus de deux cases Codex cochées demeure

### Requirement: Configurer Codex Desktop enregistre son mode
Quand Codex Desktop est choisi et que le bloc MINOS marqué de `config.toml` est déjà conforme, `configure-codex-mcp.ps1` SHALL enregistrer le mode `toml` si l'état manque, nomme un autre mode ou n'en nomme aucun, sans modifier `config.toml`. Une section MINOS sans marqueurs SHALL être refusée, sans modifier l'état.

#### Scenario: Bloc conforme, état d'un autre mode ou sans mode
- **GIVEN** un bloc MINOS conforme, et un état de mode `cli` ou sans mode
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` est exécuté
- **THEN** l'état porte le mode `toml` et l'empreinte du bloc, et `config.toml` est inchangé

#### Scenario: Bloc périmé, état sans mode
- **GIVEN** un bloc MINOS marqué qui n'est plus conforme, et un état sans mode
- **WHEN** le même script est exécuté
- **THEN** le bloc est réparé, sans erreur de lecture de l'état

#### Scenario: Section sans marqueurs
- **GIVEN** une section `[mcp_servers.minos]` sans marqueurs, et un état de mode `cli` ou sans mode
- **WHEN** le même script est exécuté
- **THEN** la configuration est refusée ; `config.toml` et l'état sont inchangés

### Requirement: Un nom de serveur MCP personnalisé vaut pour toute la configuration
Sous un nom de serveur MCP personnalisé, la configuration des clients SHALL n'ajouter et ne retirer que des entrées de ce nom. Pour Codex Desktop, les deux tables du bloc SHALL porter ce nom, et une section utilisateur de ce nom sans marqueurs SHALL être refusée, sans modifier `config.toml`.

#### Scenario: Tables Codex sous un nom personnalisé
- **GIVEN** un `config.toml` avec une section utilisateur d'un autre nom, et les noms `perso`, `per-so` et `minos`
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` installe puis retire l'intégration sous chaque nom
- **THEN** le bloc ne contient que `[mcp_servers.<nom>]` et `[mcp_servers.<nom>.env]`, et le retrait rend le fichier d'origine

#### Scenario: Section utilisateur du même nom
- **GIVEN** une section `[mcp_servers.<nom>]` sans marqueurs, pour chacun des trois noms
- **WHEN** le même script lance l'installation sous ce nom
- **THEN** elle est refusée et `config.toml` est inchangé

#### Scenario: Client à configuration JSON
- **GIVEN** une configuration Claude Desktop qui porte déjà un serveur `minos` de l'utilisateur
- **WHEN** `powershell -File scripts/install/verify-mcp-client-backend-routing.ps1` installe puis retire MINOS sous le nom `per-so`
- **THEN** seule l'entrée `per-so` est ajoutée puis retirée, et le serveur `minos` reste intact

## MODIFIED Requirements

### Requirement: La désinstallation retire le bloc Codex borné par les marqueurs MINOS
`configure-codex-mcp.ps1 -Action Uninstall` SHALL retirer, après sauvegarde, le bloc borné par `# BEGIN/END MINOS MANAGED MCP SERVER`, même adopté, et même si son état est absent ou sans mode connu, sans modifier le reste du fichier. Un bloc modifié depuis l'installation SHALL être conservé, avec un avertissement. Un état sans mode connu SHALL être signalé. Une section MINOS sans marqueurs SHALL NOT être modifiée. Un avertissement de retrait SHALL atteindre le journal de désinstallation.

#### Scenario: Fichier d'état absent
- **GIVEN** un `config.toml` avec un autre serveur, le bloc MINOS, une section qui le suit, et aucun fichier d'état
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` est exécuté
- **THEN** le bloc MINOS a disparu, les deux autres sections sont intactes et une sauvegarde existe

#### Scenario: Bloc modifié par l'utilisateur
- **GIVEN** un `config.toml` dont le bloc MINOS diffère de l'empreinte du fichier d'état
- **WHEN** l'action `Uninstall` est exécutée
- **THEN** le fichier est inchangé et un avertissement dit que la configuration de l'utilisateur est conservée

#### Scenario: Section non gérée
- **GIVEN** un `config.toml` contenant seulement `[mcp_servers.minos]` sans marqueurs, et aucun fichier d'état
- **WHEN** l'action `Uninstall` est exécutée
- **THEN** le fichier est inchangé

#### Scenario: État sans mode connu
- **GIVEN** un `config.toml` avec le bloc MINOS et un autre réglage, et un état dont le mode est absent ou inconnu
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` appelle l'action `Uninstall`
- **THEN** le bloc a disparu, l'autre réglage reste, et l'avertissement signale qu'une entrée Codex CLI peut rester

#### Scenario: État sans mode, bloc modifié
- **GIVEN** un bloc MINOS modifié, et un état sans mode qui porte l'empreinte du bloc d'origine
- **WHEN** le même script appelle l'action `Uninstall`
- **THEN** `config.toml` est inchangé et un avertissement le dit
