# Tasks

Les auto-tests lancent le garde avec des événements JSON sur des dépôts temporaires : aucune commande jugée n'est exécutée.

## 1. Refus prioritaire (AUD-SEC-16)

- [x] 1.1 Rouge : écrire dans `scripts/quality/test_guard_bash_hook.py` les cas « Un refus l'emporte sur une demande de confirmation » ; vérifier que les refus attendus rendent `ask`
- [x] 1.2 Correction : différer la confirmation dans `guard_bash.py`, et l'émettre si une erreur interne survient ensuite (D6, avec son cas) ; vérifier que tout l'auto-test passe

## 2. Reconnaissance du programme (AUD-SEC-16)

- [ ] 2.1 Rouge : cas de chemin, casse, suffixe, `gh`, enveloppes et leurs options, enveloppe qui change de dossier (dont `env -C ailleurs make test && git push` accepté), en Bash et en PowerShell (« `git` et `gh` sont reconnus quelle que soit l'écriture du programme ») ; vérifier qu'ils passent à tort
- [ ] 2.2 Correction : normalisation et table partagée par `bash_commands` et `powershell_command` dans `_shell.py` (D2, D3) ; vérifier l'auto-test, les cas acceptés compris

## 3. Destinations, variables et configuration (AUD-SEC-16)

- [ ] 3.1 Rouge : cas des accolades, des motifs, du programme variable et de la sous-commande illisible, avec leurs cas acceptés ; vérifier les rouges
- [ ] 3.2 Correction (D4) ; vérifier l'auto-test
- [ ] 3.3 Rouge : cas de `-c` et `--config-env` (« Une configuration de ligne de commande qui redirige git demande confirmation ») ; vérifier le rouge
- [ ] 3.4 Correction (D5) ; vérifier l'auto-test
- [ ] 3.5 Preuve (D9) : rejouer les nouveaux cas avec des fins de ligne CRLF ; envoyer des commandes aléatoires au garde dans les deux shells sans aucune exception ; comparer la découpe PowerShell des cas ajoutés à celle de `[System.Management.Automation.Language.Parser]::ParseInput`

## 4. Contrat écrit (AUD-SEC-16)

- [ ] 4.1 Rouge : cas qui exige dans `docs/developer/ai-configuration.md` le nom entre accents graves de chaque enveloppe du garde, la vérification recevant le texte en paramètre pour éprouver le refus ; vérifier qu'il échoue
- [ ] 4.2 Documentation : réécrire le tableau des hooks, « Branche d'un push » et « Outil PowerShell » (D1, D8) et les docstrings ; vérifier le cas de 4.1 et les trois commandes du scénario « Limite non écrite »

## 5. Chemins protégés (AUD-SEC-16)

- [ ] 5.1 Rouge : ajouter `.claude/settings.json`, `.claude/settings.local.json` et `.claude/hooks/guard_bash.py` à `PROTECTED` de `scripts/quality/test_claude_hooks_worktree.py`, et un cas accepté `.claude/rules/exemple.md` ; vérifier le rouge
- [ ] 5.2 Correction : règle de `guard_paths.py` (D7) ; vérifier l'auto-test ; compléter la ligne de `guard_paths.py` dans `ai-configuration.md`
- [ ] 5.3 **(manuelle)** Dans une session neuve, tenter d'éditer `.claude/hooks/guard_bash.py` et constater la demande de confirmation

## 6. Clôture

- [ ] 6.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des cas
- [ ] 6.2 `check-ci-wiring.py`, `check-single-execution.py`, `python .claude/scripts/run_gates.py` et `openspec validate --all --strict`
- [ ] 6.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste
- [ ] 6.4 Constater le job `invariants` vert sous la CI (Linux)

## Workflow follow-up

- Archiver le changement après revue (`openspec archive fermer-les-contournements-des-garde-fous-d-agent -y`), réécrire le « Purpose » provisoire, créer `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`, l'indexer et le relier par `## Documentation liée`.
