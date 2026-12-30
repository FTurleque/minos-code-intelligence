## 1. Détection (`scripts/install/detect-mcp-clients.ps1`)

- [x] 1.1 (installeur-windows › Une seule case Codex est présentée comme déjà configurée) Ajouter à `scripts/install/verify-mcp-client-preflight.ps1` les cas où les deux Codex sont détectés : état `cli`, état `toml`, état sans mode, mode inconnu, aucun état ; les voir rouges avant la correction
- [x] 1.2 Lire le mode enregistré (D1, D3) ; vérifier par le même script sous `powershell.exe` 5.1 et `pwsh` 7, dossiers utilisateur redirigés vers un dossier temporaire
- [x] 1.3 Couvrir un état `cli` dont la commande `codex` est absente ou dont la sonde expire (D5) ; vérifier par le même script

## 2. Page « Clients IA » (`packaging/windows/minos-installer.iss.template`)

- [x] 2.1 Exiger dans `scripts/install/verify-installer-template.ps1` que l'autre case Codex soit décochée et désactivée juste après le préflight ; le voir rouge
- [x] 2.2 Ajouter `ReserveCodexRow` (D2) ; vérifier par `verify-installer-template.ps1`, `verify-mcp-client-backend-routing.ps1` (5.1 et 7) et `python scripts/docs/check-current-docs.py`

## 3. Configuration de Codex Desktop (`scripts/install/configure-codex-mcp.ps1`)

- [x] 3.1 (installeur-windows › Configurer Codex Desktop enregistre son mode) Ajouter à `scripts/install/verify-codex-mcp-integration.ps1` les cas d'un état `cli` ou sans mode : bloc conforme, bloc périmé, section sans marqueurs, retrait ; voir rouges la réécriture du mode et les lectures non protégées
- [x] 3.2 Lire le mode par `Get-StateMode` et réécrire l'état d'un bloc conforme (D4) ; vérifier par le même script sous 5.1 et 7, et par `python scripts/install/test_mcp_client_backups.py`
- [x] 3.3 (installeur-windows › La désinstallation retire le bloc Codex borné par les marqueurs MINOS) Retirer le bloc marqué quand l'état n'a pas de mode connu, en gardant l'avertissement et un bloc modifié (D4) ; vérifier par le même script, vu rouge
- [x] 3.4 (installeur-windows › Un nom de serveur MCP personnalisé vaut pour toute la configuration) Corriger les remplacements de `scripts/install/invoke-named-mcp-script.ps1` (D6) ; vérifier par le même script sous `perso`, `per-so` et `minos`, vu rouge, et par `scripts/install/verify-mcp-client-backend-routing.ps1`

## 4. Documentation

- [x] 4.1 Compléter `docs/user/mcp.md` (« Préflight », « Passer d'un Codex à l'autre ») et le dossier `docs/architecture/diagrams/capacites/installeur-windows.md` (vue de décision, exigences à rattacher à l'archivage) ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 5. Clôture

- [x] 5.1 Remplir la matrice de traçabilité et consigner les résultats dans design.md
- [x] 5.2 Rejouer `python scripts/quality/check-twin-script-functions.py`, `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict`

## À vérifier avant la prochaine release

Hors des tâches, par décision du pilote : la page n'a pas été vue dans un installeur lancé. Sur une machine Windows jetable où Codex CLI et Codex Desktop sont détectés :

1. construire l'installeur par `scripts/release/build-local-windows-candidate.ps1` ;
2. installer avec le backend natif et Codex CLI coché, puis relancer l'installeur : la case CLI est cochée et grisée, la case Desktop décochée et grisée avec sa raison, et « Suivant » passe ;
3. retirer l'intégration selon `docs/user/mcp.md`, « Passer d'un Codex à l'autre », relancer, cocher Codex Desktop : l'installation réussit, et une nouvelle relance montre les cases inversées ;
4. relancer avec `/VERYSILENT /LOG` : l'installation se termine avec le code 0.
