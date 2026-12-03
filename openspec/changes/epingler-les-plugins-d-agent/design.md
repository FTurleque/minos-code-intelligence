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
| Une source de plugin externe dans le marketplace Archgate échapperait à l'épinglage du marketplace | documentation officielle | `marketplace.json` d'Archgate non lu | Lire avant d'épingler (tâche 2.2, D2) |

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

**D1 — Épingler par SHA complet, Claude Code 2.1.324 minimum.** [Décision] Recommandation : `ref` égal au SHA complet relu. Le poste passe à 2.1.324 ou plus avant la fusion (tâche manuelle 2.1). Alternatives écartées : un tag (aucun sur `ai-toolkit-registry`, et mobile) ; une branche dédiée (mobile) ; le statu quo documenté (contraire à la règle 10). **Décision du propriétaire attendue.**

**D2 — Une source relative suit le marketplace ; une source externe est épinglée ou déclarée.** [Proposition] `openspec` et `code-supervisor` ont une source relative : le SHA du marketplace les épingle. Pour `archgate@archgate`, la tâche 2.2 lit le `marketplace.json` au commit retenu. Si la source du plugin est externe sans `sha`, deux options : retirer le plugin d'`enabledPlugins` (recommandé tant que la source n'est pas épinglée), ou le garder avec une limite écrite dans `supply-chain.md`. **Décision du propriétaire attendue si le cas se présente.**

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
| garde-fous-d-agent › Les marketplaces de plugins d'agent sont épinglés par commit | Marketplace sans SHA complet | D1, D3 | 1.1, 1.2 | `test_check_agent_plugins.py` |
| idem | Réglages illisibles | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` |
| idem | Réglages du dépôt | D1 | 2.3 | `check-agent-plugins.py` (code 0) |
| garde-fous-d-agent › Chaque plugin d'agent activé est déclaré et documenté | Plugin d'un marketplace non déclaré | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` |
| idem | Valeur non booléenne | D3 | 1.1, 1.2 | `test_check_agent_plugins.py` |
| idem | Plugin activé absent d'une page | D4 | 1.1, 1.2 | `test_check_agent_plugins.py` |
| garde-fous-d-agent › La chaîne d'approvisionnement décrit les plugins d'agent | Section des plugins d'agent | D5 | 3.2 | `git grep` de la tâche 3.2 |

## Questions ouvertes

- D1 : version minimale de Claude Code et mise à niveau du poste avant la fusion.
- D2 : sort du plugin Archgate si sa source est externe et non épinglée.
