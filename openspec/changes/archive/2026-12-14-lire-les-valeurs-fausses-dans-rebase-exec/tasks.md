# Tasks

## 1. Lecture unique des valeurs fausses (AUD-SEC-19, réserve 2)

- [x] 1.1 Rouge : ajouter à `SIGNING_TURNED_OFF`, `SIGNING_UNREADABLE` et `SIGNING_KEPT` de `scripts/quality/test_guard_bash_hook.py` les cas de `git rebase -x/--exec`, et la comparaison avec `-c` sur `BOOLEAN_VALUES` (garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée) ; constater que seuls les cas nouveaux `deny`, `ask` et la comparaison échouent
  - Preuve (2026-12-14) : `Ran 85 tests`, 87 échecs, tous sur les cas nouveaux (`'deny' != 'passe'`, `'ask' != 'passe'`), CRLF compris ; 31 valeurs de `BOOLEAN_VALUES` lues autrement que par `-c`. Le cas `commit.gpgsign=commit.gpgsign=false`, ajouté ensuite, a rendu `ask` avant sa correction.
- [x] 1.2 Correction : dans `.claude/hooks/guard_bash.py`, juger par `check_signing_value` chaque `commit.gpgsign=<valeur>` d'un argument de `git rebase` (D1) ; vérifier que `test_guard_bash_hook.py` et `test_claude_hooks_worktree.py` passent
  - Preuve : `EXEC_SIGNING` dans `guard_bash.py` ; `test_guard_bash_hook.py` : `Ran 85 tests … OK` ; `test_claude_hooks_worktree.py` : `Ran 19 tests … OK`.
- [x] 1.3 Comparer les décisions avant et après sur un lot de commandes légitimes, en CRLF, et sur des textes aléatoires : aucune exception, aucune décision plus faible hors D2
  - Preuve : 85 commandes par shell, 46 décisions changées (toutes sur des textes de `git rebase`), aucune différence en CRLF ; 40 000 textes aléatoires sans exception, les affaiblissements étant tous des `deny` devenus `ask` sur une valeur que git rejette (D2).
- [x] 1.4 Documentation : puce « Signature des commits » de `docs/developer/ai-configuration.md`

## 2. Clôture

- [x] 2.1 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py`, `check-single-execution.py` et `python .claude/scripts/run_gates.py --fast`
  - Preuve : 27 éléments valides, 23 dossiers cohérents, 33/33 gates, câblage CI et exécution unique conformes, 11/11 règles Archgate.
- [x] 2.2 À l'archivage, après fusion : réserve (2) d'`AUD-SEC-19` dans `findings.json` et `SUIVI.md` de `docs/project/audits/2026-11-15/` — fait le 2026-12-14 dans `SUIVI.md` ; `findings.json` reste à l'auditeur

## Workflow follow-up

- Archiver le changement après revue (`openspec archive lire-les-valeurs-fausses-dans-rebase-exec -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
