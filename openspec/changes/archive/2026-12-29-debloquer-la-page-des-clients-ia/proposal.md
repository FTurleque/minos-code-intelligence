## Why

Défaut constaté pendant la campagne AUDIT-S33-S39, sans identifiant d'audit. À la mise à jour d'un poste où Codex CLI et Codex Desktop sont détectés et où MINOS a déjà configuré l'un des deux, la page « Clients IA » coche et verrouille les deux cases Codex. « Suivant » refuse deux cases Codex cochées : l'utilisateur ne peut ni décocher, ni avancer. Le cas est courant : `~/.codex/config.toml` suffit à détecter Codex Desktop, et Codex CLI enregistre ses serveurs MCP dans ce fichier.

## What Changes

Type : fonctionnel (correctif). Partie touchée : Distribution.

- Le préflight ne déclare « déjà configuré » que le Codex nommé par le mode enregistré dans `codex-mcp-integration.json`.
- La page décoche et désactive l'autre case Codex, avec sa raison.
- Un état sans mode connu ne verrouille aucune case : « Suivant » passe, et l'utilisateur peut choisir.
- Cocher Codex Desktop enregistre le mode `toml` même si `config.toml` est déjà conforme ; sinon, la vérification finale du setup signalait un échec.
- Le retrait avec un état sans mode connu retire le bloc MINOS marqué, comme sans état, et garde l'avertissement.
- Sous un nom de serveur personnalisé, une section Codex de l'utilisateur sans marqueurs est détectée, et la table `.env` du bloc porte ce nom. Avant, une section en double était ajoutée, et `MINOS_HOME` allait à `[mcp_servers.minos.env]`.
- La documentation dit comment passer d'un Codex à l'autre.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `installeur-windows` : trois exigences ajoutées, « Une seule case Codex est présentée comme déjà configurée », « Configurer Codex Desktop enregistre son mode » et « Un nom de serveur MCP personnalisé vaut pour toute la configuration » ; une modifiée, « La désinstallation retire le bloc Codex borné par les marqueurs MINOS ».

## Hors périmètre

- La compilation d'un installeur, une release, une installation réelle.
- Changer de mode Codex depuis l'assistant quand l'un est déjà configuré.
- Le champ « Données Docker persistantes ».
- La réparation d'un état auquel il manque autre chose que le mode.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le préflight donnait la même valeur aux deux Codex | [Existant vérifié] | cas ajouté à `scripts/install/verify-mcp-client-preflight.ps1`, vu rouge |
| La page se bloque | [Existant vérifié] par lecture | gabarit Inno Setup ; jamais reproduit dans un installeur compilé |
| Codex CLI enregistre ses serveurs dans `~/.codex/config.toml` | [Proposition] | comportement connu de Codex, non vérifié sur le poste |
| Aucune version livrée n'a écrit d'état sans mode | [Existant vérifié] | historique Git de `scripts/install/configure-codex-mcp.ps1` : chaque écriture porte `mode` depuis sa création |

## Impact

- **Modules du reactor** : aucun. Scripts d'installation et gabarit Inno Setup.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/install/verify-mcp-client-preflight.ps1`, `scripts/install/verify-installer-template.ps1`, `scripts/install/verify-codex-mcp-integration.ps1`, `scripts/install/verify-mcp-client-backend-routing.ps1`, `scripts/install/test_mcp_client_backups.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-twin-script-functions.py`, `scripts/docs/check-capability-dossiers.py`.
- **Plateformes** : Windows seulement, comme l'installeur ; Linux non concerné.
- **Documentation durable et diagrammes** : dossier `installeur-windows.md`, `docs/user/mcp.md`.

## Questions ouvertes

Aucune.
