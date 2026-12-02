# Tasks

## 1. Gate des plugins d'agent (AUD-SEC-17)

- [ ] 1.1 Rouge : écrire `scripts/quality/test_check_agent_plugins.py` (arbres temporaires, gate importé par chemin) avec les cas des scénarios de garde-fous-d-agent › Les marketplaces de plugins d'agent sont épinglés par commit et › Chaque plugin d'agent activé est déclaré et documenté, et un `scripts/quality/check-agent-plugins.py` réduit au squelette `gate_cli.py` (`--root`) sans règle ; constater que les refus attendus échouent faute de règle
- [ ] 1.2 Correction : implémenter les règles (D3, D4) ; vérifier que `test_check_agent_plugins.py` passe et que `python scripts/quality/check-agent-plugins.py` sur le dépôt réel rend 1 (deux marketplaces sans `ref`, plugins absents de `supply-chain.md`) tant que les tâches 2.3 et 3.2 ne sont pas faites
- [ ] 1.3 Brancher le gate et son auto-test au job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `check-ci-wiring.py`, `check-single-execution.py` et `scripts/remediation/check-audit-remediation-v2.py`

## 2. Épinglage (AUD-SEC-17)

- [ ] 2.1 **(manuelle)** Décision D1 du propriétaire, puis mise à niveau de Claude Code du poste à 2.1.324 ou plus ; relever `claude --version` dans la PR
- [ ] 2.2 Lire le `marketplace.json` de chaque marketplace au commit retenu (`gh api` pour `ai-toolkit-registry`, clone superficiel dans le scratchpad pour Archgate) ; relever la source de chaque plugin activé et, pour une source externe sans `sha`, appliquer D2 après décision du propriétaire
- [ ] 2.3 Écrire le `ref` (SHA complet) de chaque marketplace dans `.claude/settings.json` ; vérifier que `test_guard_bash_hook.py` (`SettingsWiringTest`, qui lit ce fichier) et `test_claude_hooks_worktree.py` passent
- [ ] 2.4 **(manuelle)** Dans une session neuve, constater par `/plugin` que chaque plugin activé est chargé depuis le commit épinglé

## 3. Documentation (AUD-SEC-17)

- [ ] 3.1 `docs/developer/ai-configuration.md` : une ligne par plugin activé, déclaré par le dépôt et épinglé, version minimale 2.1.324 ; corriger `:13` (« superviseur de code installé sur le poste ») et `:15` (« installé sur le poste, hors dépôt ») ; garder `eval`, `xargs` et `MCP` dans la page (`DocumentationTest`) ; vérifier par `test_guard_bash_hook.py`
- [ ] 3.2 `docs/developer/supply-chain.md` : section « Plugins d'agent » (D5), sans nommer de chemin `scripts/…` inexistant (`check-workflow-pins.py` les vérifie) ni de version de Maven (règle 14 de `check-toolchain-baseline.py`) ; règle 10 de `.claude/rules/securite.md` : « plugins d'agent épinglés par commit » ; ligne du gate dans `docs/developer/quality-gates.md` ; vérifier par `python scripts/quality/check-agent-plugins.py` (code 0), `check-workflow-pins.py`, `check-toolchain-baseline.py`, `check-current-docs.py` et les `git grep` de garde-fous-d-agent › La chaîne d'approvisionnement décrit les plugins d'agent

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des cas d'auto-test ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py` et `python .claude/scripts/run_gates.py --fast`
- [ ] 4.3 Lister les documents à mettre à jour avant archivage (`ai-configuration.md`, `supply-chain.md`, `quality-gates.md`, `securite.md`, dossier `garde-fous-d-agent.md`, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver après `fermer-les-contournements-des-garde-fous-d-agent`, qui crée la capacité `garde-fous-d-agent` et son dossier ; ajouter dans le même commit les lignes de traçabilité des trois exigences au dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` ; vérifier `check-capability-dossiers.py`.
