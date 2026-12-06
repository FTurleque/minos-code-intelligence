# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage et de documentation : il ne touche aucun module du reactor. Les plugins d'agent sont du code tiers chargé par Claude Code sur le poste de chaque contributeur ; la règle 10 de `.claude/rules/securite.md` épingle déjà les Actions par SHA et les images par digest.

## État vérifié au HEAD

Commit `b64e8ff6` (`origin/main`, PR #862).

| Fait | Preuve |
|---|---|
| `extraKnownMarketplaces` déclare `archgate` (source `git`, `https://plugins.archgate.dev/archgate.git`) et `ai-toolkit-registry` (source `github`, `FTurleque/ai-toolkit-registry`), sans `ref` | `.claude/settings.json:2-15` |
| `enabledPlugins` active `archgate@archgate`, `code-supervisor@ai-toolkit-registry`, `openspec@ai-toolkit-registry` | `.claude/settings.json:16-20` |
| Seul `openspec@…` est décrit, comme « installé sur le poste, hors dépôt » ; le superviseur de code est dit « installé sur le poste » | `docs/developer/ai-configuration.md:13`, `:15` |
| Aucun script, workflow ni page ne lit `extraKnownMarketplaces` ou `enabledPlugins` | `git grep -n "extraKnownMarketplaces\|enabledPlugins"` : seule occurrence `.claude/settings.json` |
| `test_guard_bash_hook.py` lit `.claude/settings.json` (`SettingsWiringTest`) et exige `eval`, `xargs` et `MCP` dans `ai-configuration.md` (`DocumentationTest`) ; `test_claude_hooks_worktree.py` cite le chemin | `scripts/quality/test_guard_bash_hook.py:1048-1054`, `:991-993` ; `scripts/quality/test_claude_hooks_worktree.py:38` |
| `check-workflow-pins.py` lit `.github/` et `docs/developer/supply-chain.md`, dont chaque chemin `scripts/…` nommé doit exister ; la règle 14 de `check-toolchain-baseline.py` lit aussi `supply-chain.md` ; `check-tools-manifest.py` ne lit que `docker/` et le catalogue ; aucun ne lit `.claude/settings.json` | `scripts/quality/check-workflow-pins.py:380`, `:438-446` ; `check-toolchain-baseline.py:487-490` |
| `supply-chain.md` n'a aucune section sur les plugins d'agent | `git grep -n -i plugin docs/developer/supply-chain.md` : plugin IntelliJ et plugins Maven seulement |
| `/.claude/` est déjà attribué dans `CODEOWNERS` | `.github/CODEOWNERS` (section « AI assistant configuration ») |
| Les entrées `openspec` et `code-supervisor` du marketplace ont une source relative (`./plugins/…`) et pas de `version` | `marketplace.json` de `FTurleque/ai-toolkit-registry`, tête `6f8d65ae` (2026-11-29), lu par `gh api` |
| `FTurleque/ai-toolkit-registry` n'a aucun tag | `gh api repos/FTurleque/ai-toolkit-registry/tags` : liste vide |
| Le marketplace Archgate répond ; tête `e0bc0ab7` | `git ls-remote https://plugins.archgate.dev/archgate.git HEAD` ; son `marketplace.json` n'est pas lu |
| Claude Code du poste : 2.1.292 | `claude --version` |

Relevé du 2026-12-06 (tâches 2.1 et 2.2) :

| Fait | Preuve |
|---|---|
| L'application de bureau exécute Claude Code 2.1.335 ; le CLI du poste passe de 2.1.292 à 2.1.337 | `CLAUDE_CODE_EXECPATH=…\claude-code\2.1.335\…` ; `claude update` puis `claude --version` → `2.1.337 (Claude Code)` |
| Tête de `FTurleque/ai-toolkit-registry` (branche `main`) : `f676fb29196874675ea264ae7da6cc7704e1ace1` (2026-12-05) ; à ce commit, `openspec` (1.1.0) et `code-supervisor` (1.5.10) ont la source relative `./plugins/openspec` et `./plugins/code-supervisor` | `gh api repos/FTurleque/ai-toolkit-registry/commits/HEAD` ; `gh api repos/FTurleque/ai-toolkit-registry/contents/.claude-plugin/marketplace.json?ref=f676fb29…` |
| `code-supervisor` porte des hooks `Stop` et `SubagentStop` (`python "${CLAUDE_PLUGIN_ROOT}/resources/supervisor.py"`, 300 s), un agent et un skill ; `openspec` porte 13 skills et 12 commandes ; aucun des deux ne déclare de serveur MCP | `plugins/code-supervisor/hooks/hooks.json` et arbre du commit `f676fb29…` (`gh api …/git/trees/f676fb29…?recursive=1`) |
| Tête d'Archgate : `187eddbef8116e82baf27c3df45a8765b8d068e6`, seul commit du dépôt, daté du 1970-01-01 ; la tête `e0bc0ab7` du 2026-12-02 n'existe plus | `git clone --depth 1 https://plugins.archgate.dev/archgate.git`, `git rev-parse HEAD`, `git ls-remote` (HEAD et `refs/heads/main` seuls) |
| À ce commit, `archgate` (0.18.0) a la source relative `./plugins/archgate` : 5 skills, agents `developer` et `planner`, `settings.json` de plugin `{"agent": "archgate:developer"}`, ni hook ni serveur MCP | `.claude-plugin/marketplace.json`, `plugins/archgate/.claude-plugin/plugin.json`, `plugins/archgate/settings.json` du clone (JSON lus, rien exécuté) |

Documentation officielle relue le 2026-12-06 (<https://code.claude.com/docs/en/plugins/marketplace-reference>, sections « Marketplace sources » et « Plugin sources ») : le champ qui épingle un marketplace `github` ou `git` est `ref` (« Branch, tag, or the full lowercase SHA of a commit on a branch or tag ») ; un SHA exige Claude Code v2.1.324 ou plus ; une entrée de plugin à source `github`, `url` ou `git-subdir` s'épingle par son propre champ `sha` (40 caractères minuscules).

Documentation officielle de Claude Code, lue le 2026-12-02 (pages des marketplaces et du chargement des plugins) :

- les sources `github` et `git` d'un marketplace acceptent `ref` (branche, tag ou SHA complet de 40 caractères minuscules) ; un SHA exige Claude Code 2.1.324 ou plus, les versions antérieures ne chargent pas un marketplace ainsi épinglé ;
- une source de plugin relative suit le commit du marketplace ; une source `github`, `url` ou `git-subdir` porte son propre `ref` ou `sha` ;
- `enabledPlugins` n'accepte que `true` ou `false` ;
- la mise à jour automatique est désactivée par défaut pour un marketplace tiers, mais `claude plugin install <plugin>@<marketplace>` et la mise à jour manuelle tirent la tête de branche ;
- un plugin activé par le `.claude/settings.json` d'un dépôt n'est chargé qu'après la confiance du dossier ; ses serveurs MCP passent par l'approbation par serveur ; ses hooks s'exécutent avec les droits de l'utilisateur.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit demande d'épingler « la version du plugin » ; `enabledPlugins` n'accepte qu'un booléen | `findings.json`, AUD-SEC-17 | documentation officielle | Épingler le marketplace ; une source relative suit son commit (D2) |
| L'épinglage par SHA rend les plugins inchargeables sous Claude Code < 2.1.324 ; le poste a 2.1.292 | documentation officielle | `claude --version` | Mise à niveau manuelle avant la fusion, version minimale écrite (D1) |
| L'audit demande d'ajouter `/.claude/settings.json` à `CODEOWNERS` ; `/.claude/` y est déjà | `findings.json`, AUD-SEC-17 | `.github/CODEOWNERS` | Rien à faire ; écrit dans « Hors périmètre » |
| L'audit écrit que les plugins suivent la tête « sans passage par une PR » ; la mise à jour automatique est inactive par défaut pour ces deux marketplaces | `findings.json`, AUD-SEC-17 | documentation officielle | L'impact tient : l'installation et la mise à jour manuelle tirent la tête. Sévérité inchangée |
| Une source de plugin externe dans le marketplace Archgate échapperait à l'épinglage du marketplace | documentation officielle | `marketplace.json` d'Archgate non lu | Résolu le 2026-12-06 : source relative `./plugins/archgate`, épinglée par le commit du marketplace ; D2 sans retrait |
| Le dépôt de distribution d'Archgate remplace son unique commit à chaque publication : le SHA épinglé cesse d'être servi | design (risque « réécrit son historique ») | clone du 2026-12-06 (commit daté du 1970-01-01, tête du 2026-12-02 disparue) | Échec visible (marketplace non chargé), aucun code substitué ; procédure de montée dans `supply-chain.md`, comparaison au plugin installé faute d'ancien commit |

## Exigences couvertes

`garde-fous-d-agent` › « Les marketplaces de plugins d'agent sont épinglés par commit » (D1, D3), « Chaque plugin d'agent activé est déclaré et documenté » (D3, D4), « La chaîne d'approvisionnement décrit les plugins d'agent » (D5).

## Objectifs et non-objectifs

Objectif : le code de plugin chargé par un contributeur ne change que par une PR de ce dépôt qui modifie un SHA. Non-objectif : juger le contenu des plugins, ou empêcher un contributeur d'installer d'autres plugins sur son poste.

## Responsabilités et frontières des composants

Non applicable : aucun module du reactor ni dépendance Maven.

## Modèle de domaine et invariants

Invariant : toute entrée d'`extraKnownMarketplaces` a un `ref` de 40 caractères hexadécimaux minuscules ; toute valeur d'`enabledPlugins` est un booléen ; toute clé `<plugin>@<marketplace>` activée désigne un marketplace déclaré et figure, entre accents graves, dans `docs/developer/ai-configuration.md` et `docs/developer/supply-chain.md`.

## Traitements et interactions

Le gate lit `.claude/settings.json` (JSON, UTF-8), `docs/developer/ai-configuration.md` et `docs/developer/supply-chain.md` sous la racine donnée, puis rapporte chaque écart sur stderr par `gate_cli`.

## États et transitions

Non applicable : lecture sans état.

## Contrats d'interface

Gate de `scripts/quality` : option `--root`, auto-test `test_check_agent_plugins.py`, code 0 ou 1, rapport `AGENT PLUGINS FAILED: …` sur stderr.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Le gain est l'intégrité du code chargé : un SHA relu remplace une branche mobile. Restent hors du contrôle, et déclarés : l'écriture de `settings.json` par le shell (AUD-SEC-16), les plugins installés par l'utilisateur hors du dépôt, et le contenu d'un commit épinglé, que seule la relecture juge.

## Erreurs et reprise

Fail-closed : fichier absent, JSON invalide, `extraKnownMarketplaces` ou `enabledPlugins` d'un type inattendu, page de documentation absente : le gate échoue.

## Observabilité

Non applicable : sortie du gate.

## Performance et mesure

Non applicable : deux fichiers lus.

## Compatibilité, migration et retour arrière

Un poste sous Claude Code < 2.1.324 ne charge plus les deux marketplaces : les commandes et skills des plugins disparaissent, sans autre effet (fail-closed). La version minimale est écrite dans `ai-configuration.md`. Retour arrière : retirer les `ref` et le gate par une PR.

## Diagrammes

Non applicable : changement d'outillage.

## Décisions

**D1 — Épingler par SHA complet, Claude Code 2.1.324 minimum.** [Décision] Recommandation : `ref` égal au SHA complet relu. Le poste passe à 2.1.324 ou plus avant la fusion (tâche manuelle 2.1). Alternatives écartées : un tag (aucun sur `ai-toolkit-registry`, et mobile) ; une branche dédiée (mobile) ; le statu quo documenté (contraire à la règle 10). **Retenue par le propriétaire le 2026-12-05.** SHA retenus : `f676fb29196874675ea264ae7da6cc7704e1ace1` (`ai-toolkit-registry`), `187eddbef8116e82baf27c3df45a8765b8d068e6` (`archgate`).

**D2 — Une source relative suit le marketplace ; une source externe est épinglée ou déclarée.** [Proposition] `openspec` et `code-supervisor` ont une source relative : le SHA du marketplace les épingle. Pour `archgate@archgate`, la tâche 2.2 lit le `marketplace.json` au commit retenu. Si la source du plugin est externe sans `sha`, deux options : retirer le plugin d'`enabledPlugins` (recommandé tant que la source n'est pas épinglée), ou le garder avec une limite écrite dans `supply-chain.md`. **Retrait retenu par le propriétaire le 2026-12-05.** Le cas ne se présente pas : les trois plugins activés ont une source relative (relevé du 2026-12-06), aucun ne sort d'`enabledPlugins` ; la règle de retrait est écrite dans `supply-chain.md` pour les montées suivantes.

**D3 — Un gate dédié.** [Décision] `scripts/quality/check-agent-plugins.py`, sur le squelette `gate_cli.py` (qui ne gère que `--root`), avec son auto-test `scripts/quality/test_check_agent_plugins.py` sur arbres temporaires, tous deux branchés au job `invariants`. Une valeur non booléenne d'`enabledPlugins` est refusée ; une valeur `false` n'oblige qu'à déclarer le marketplace. Alternative écartée : étendre `check-workflow-pins.py`, qui lit `.github/` et juge un autre objet.

**D4 — La liste des plugins admis est la documentation.** [Décision] Le gate exige que chaque `` `<plugin>@<marketplace>` `` activé figure dans `docs/developer/ai-configuration.md` et dans `docs/developer/supply-chain.md` ; pas de liste en double dans le gate. Ajouter un plugin oblige à le décrire et à écrire sa raison ; retirer un plugin (D2) ne casse aucun scénario.

**D5 — La raison et la procédure vivent dans `supply-chain.md`.** [Décision] Section « Plugins d'agent » : pour chaque plugin, sa source, le commit épinglé, ce qu'il exécute (skills, agents, commandes, hooks, serveurs MCP) et la raison écrite ; procédure de montée : relire le diff du marketplace entre l'ancien et le nouveau SHA, changer le `ref` par une PR.

## Qualification des capacités

Qualifiée pour l'épinglage des marketplaces déclarés par le dépôt quand les tâches sont faites. Non supportés et déclarés : plugins installés hors du dépôt, écriture shell de `settings.json`, contenu des commits épinglés.

## Risques et compromis

- [Un contributeur sous une version ancienne perd les plugins] → version minimale écrite ; les plugins sont des aides, pas un contrôle.
- [Le SHA vieillit et les correctifs du marketplace ne sont plus pris] → procédure de montée explicite ; c'est le prix de la relecture.
- [Le domaine `plugins.archgate.dev` réécrit son historique] → le SHA ne se résout plus et le marketplace ne charge pas : échec visible, pas de code substitué.

## Vérification

`python scripts/quality/check-agent-plugins.py` et `test_check_agent_plugins.py`, `check-ci-wiring.py`, `check-single-execution.py`, `scripts/remediation/check-audit-remediation-v2.py`, `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-workflow-pins.py`, `check-toolchain-baseline.py`, `check-current-docs.py`, `run_gates.py --fast`. Constat manuel dans une session neuve : les trois plugins chargés depuis les SHA retenus (`/plugin`). Pas de build Maven : aucun fichier Java ne change.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (table et version minimale), `docs/developer/supply-chain.md` (section « Plugins d'agent »), `docs/developer/quality-gates.md` (gate nouveau), `.claude/rules/securite.md` (règle 10), lignes `:13` et `:15` d'`ai-configuration.md`, dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` (traçabilité, à l'archivage).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Les marketplaces de plugins d'agent sont épinglés par commit | Marketplace sans SHA complet | D1, D3 | 1.1, 1.2 | `test_check_agent_plugins.py` : `test_a_marketplace_without_ref_is_refused`, `test_a_marketplace_on_a_branch_is_refused`, `test_a_marketplace_on_a_tag_is_refused`, `test_a_marketplace_on_an_abbreviated_sha_is_refused`, `test_a_marketplace_on_an_uppercase_sha_is_refused`, `test_a_marketplace_with_a_non_string_ref_is_refused`, `test_a_marketplace_whose_source_type_cannot_be_pinned_is_refused`, `test_a_marketplace_without_source_object_is_refused` ; acceptés : `test_a_pinned_and_documented_tree_passes`, `test_a_git_marketplace_pinned_by_sha_passes` |
| idem | Réglages illisibles | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` : `test_a_missing_settings_file_fails`, `test_an_invalid_json_settings_file_fails`, `test_a_settings_file_that_is_not_an_object_fails`, `test_marketplaces_that_are_not_an_object_fail`, `test_enabled_plugins_that_are_not_an_object_fail`, `test_main_reports_the_failures_and_exits_with_one` |
| idem | Réglages du dépôt | D1 | 2.3, 3.2 | `python scripts/quality/check-agent-plugins.py` (code 0, 2026-12-06) |
| garde-fous-d-agent › Chaque plugin d'agent activé est déclaré et documenté | Plugin d'un marketplace non déclaré | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` : `test_a_plugin_of_an_undeclared_marketplace_is_refused`, `test_a_disabled_plugin_of_an_undeclared_marketplace_is_refused`, `test_a_key_without_marketplace_is_refused` ; accepté : `test_a_disabled_plugin_needs_no_documentation` |
| idem | Valeur non booléenne | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` : `test_a_non_boolean_value_is_refused` |
| idem | Plugin activé absent d'une page | D4 | 1.1, 1.2 | `test_check_agent_plugins.py` : `test_a_plugin_missing_from_ai_configuration_is_refused`, `test_a_plugin_missing_from_supply_chain_is_refused`, `test_a_plugin_named_without_backticks_is_refused`, `test_a_missing_ai_configuration_page_fails`, `test_a_missing_supply_chain_page_fails` ; accepté : `test_a_pinned_and_documented_tree_passes` |
| garde-fous-d-agent › La chaîne d'approvisionnement décrit les plugins d'agent | Section des plugins d'agent | D5 | 3.2 | `git grep -n "^## Plugins d'agent" docs/developer/supply-chain.md` (ligne 314), `git grep -n "2.1.324" docs/developer/ai-configuration.md` (ligne 26) |

## Questions ouvertes

Aucune : D1 à D5 retenues par le propriétaire le 2026-12-05 selon leur recommandation.
