## MODIFIED Requirements

### Requirement: La désinstallation retire le bloc Codex borné par les marqueurs MINOS
`configure-codex-mcp.ps1 -Action Uninstall` SHALL retirer, après sauvegarde, le bloc borné par `# BEGIN/END MINOS MANAGED MCP SERVER`, que son fichier d'état soit absent ou que le bloc ait été adopté, sans modifier le reste du fichier. Un bloc modifié depuis l'installation SHALL être conservé, avec un avertissement. Il SHALL NOT modifier une section `[mcp_servers.minos]` sans marqueurs. Un avertissement de retrait SHALL atteindre le journal de désinstallation.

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

### Requirement: Un échec de retrait Docker est journalisé et annoncé
Chaque appel Docker du retrait SHALL être vérifié par son code de sortie. Un échec SHALL produire une ligne qui nomme l'objet, un verdict d'échec et un code de sortie non nul ; Docker indisponible SHALL donner un code distinct. Le désinstalleur SHALL recopier ces lignes dans son journal, toujours écrit, et annoncer l'échec hors mode silencieux, sauf Docker indisponible quand l'installation n'utilisait pas Docker.

#### Scenario: Volume refusé par le démon
- **GIVEN** un démon simulé qui refuse `docker volume rm`
- **WHEN** le script de retrait est exécuté avec `-Purge`
- **THEN** il sort en code 1, écrit `step=volume result=failed name=minos-mcp-prod-postgres-data` puis `MINOS DOCKER INSTANCE REMOVAL FAILED`

#### Scenario: Démon arrêté
- **GIVEN** un démon simulé qui ne répond pas
- **WHEN** le script de retrait est exécuté
- **THEN** il sort en code 3 et écrit `step=docker result=unavailable`

#### Scenario: Docker absent sans backend Docker
- **GIVEN** une installation dont le backend enregistré n'est pas `docker`, sur un poste sans Docker
- **WHEN** le désinstalleur reçoit le code 3 du script de retrait
- **THEN** le code est journalisé et aucun message n'est affiché

#### Scenario: Aucune redirection qui masque
- **GIVEN** le gabarit de l'installeur
- **WHEN** `powershell -File scripts/install/verify-installer-template.ps1` est exécuté
- **THEN** il exige `UninstallLogging=yes` et `LogScriptOutput`, et refuse `docker volume rm` dans le gabarit
