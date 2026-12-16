## Contexte

Outillage d'agent et documentation ; aucun module Java. Les skills `openspec-*` sont des instructions texte, sans
hook ni serveur MCP, que la CLI écrit sur le poste (`~/.claude/skills`).

## État vérifié au HEAD

[Existant vérifié] au commit `48c3a4484` (`origin/main`) et sur le poste, le 2026-12-15.

| Fait | Preuve |
|---|---|
| La règle écrit « 2.4.x » et l'installation en portée globale | `.claude/rules/openspec.md:8` |
| Le dépôt n'active aucun plugin OpenSpec | `.claude/settings.json` |
| Aucune copie des skills dans le dépôt | `.claude/skills/` (huit `minos-*`) ; `docs/developer/ai-configuration.md:15` |
| La chaîne d'approvisionnement ne nomme pas la CLI | `docs/developer/supply-chain.md` |
| Aucun workflow n'installe la CLI ; Dependabot ne la suit pas | `.github/workflows/`, `.github/dependabot.yml` |
| CLI installée : `@fission-ai/openspec` 2.4.1, Node `>=22.20.0` | `openspec --version`, `package.json` du paquet |
| Les skills écrits en portée globale ne portent pas la version de la CLI | en-tête des `SKILL.md` installés (`metadata.version: "1.0"`, pas de `generatedBy`) |
| La version seule ne fixe pas les skills installés : le profil choisit les flux | `openspec config list` (profil `custom`, douze flux) |
| La base du schéma comparé est 1.14.3 ; à 2.4.1, les cinq modèles ont la même empreinte mais `schema.yaml` amont diffère | `docs/developer/openspec-detailed-uml.md:147` ; `sha256sum` des fichiers du paquet |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le constat cite « 2.2.x » | `findings.json` | règle au HEAD : « 2.4.x » (PR 899) | la version reste non exacte : constat ouvert |
| Versionner les skills serait sans effet sur un poste qui a les skills globaux | action, première option | précédence « personnel avant projet » de Claude Code | D1 |
| La procédure de montée n'a pas été rejouée depuis 1.14.3 | `openspec-detailed-uml.md` | paquet 2.4.1 | tâche 3.1 |

## Décisions

### D1 — Fixer la version par la documentation, sans versionner les skills

[Proposition] Section « CLI OpenSpec » et version exacte. Écarté : `openspec init --scope project` — un skill
personnel de même nom masque celui du projet, donc la copie relue ne serait pas celle chargée sur les postes qui
ont les skills globaux ; le retrait récent du plugin a par ailleurs choisi l'installation par poste. Compromis :
le dépôt ne relit pas le texte des skills, seulement la version qui les produit.

### D2 — Cohérence contrôlée par `check-agent-plugins.py`

[Proposition] Règle 6 du gate existant des instructions d'agent : section « CLI OpenSpec » de `supply-chain.md`,
`@fission-ai/openspec@X.Y.Z`, et `` `openspec` X.Y.Z `` dans la règle. Versions exactes et égales ; une règle absente ou sans version échoue. Écarté : un
nouveau gate et sa nouvelle étape de CI.

### D3 — Signaler l'écart au début de session

[Proposition] `session_start.py` lit la version dans la règle et `openspec --version` (délai borné, erreurs
ignorées, comme `active_changes`). Sans ce signal, la version fixée ne se vérifie sur aucun poste. Retirable
seul (groupe 2 des tâches) si le propriétaire ne le veut pas.

### D4 — La section décrit l'installation entière

[Proposition] `npm install -g @fission-ai/openspec@2.4.1`, profil `custom` avec les douze flux nommés par la
règle (vérifié par `openspec config list`), puis `openspec init --tools claude --scope global`. La section nomme les deux emplacements écrits (`~/.agents/skills` et les liens de `~/.claude/skills`). Montée :
changer la version aux deux endroits, rejouer « Comparer au schéma officiel », relire le texte des skills qui
changent (`openspec update --dry-run`).

## Qualification des capacités

`garde-fous-d-agent` : la version est **fixée et documentée** ; son respect sur un poste est **signalé**, non
imposé. Le texte des skills n'est pas contrôlé.

## Risques et compromis

- [La version fixée vieillit] → procédure de montée ; le signal de session la rend visible.
- [`openspec --version` ralentit l'ouverture de session] → délai borné, erreurs ignorées.

## Vérification

`test_check_agent_plugins.py`, `check-agent-plugins.py`, `test_claude_hooks_worktree.py` (Windows et Linux) ;
`sha256sum` des fichiers rendus par `openspec schema which spec-driven --json`. Non vérifiable en CI : la version
réellement installée sur un poste.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › La version de la CLI OpenSpec est fixée et documentée | Dépôt cohérent | D2 | 1.3 | `python scripts/quality/check-agent-plugins.py` rend 0 sur le dépôt |
| idem | Deux versions différentes | D2 | 1.1, 1.2 | `scripts/quality/test_check_agent_plugins.py` : `test_two_different_cli_versions_are_refused` (échecs nommés ; le code 1 vient de `test_main_reports_the_failures_and_exits_with_one`) |
| idem | Version non exacte | D2 | 1.1, 1.2 | `scripts/quality/test_check_agent_plugins.py` : `test_a_cli_version_that_is_not_exact_is_refused` |
| idem | Section, règle ou version absente | D2 | 1.1, 1.2 | `scripts/quality/test_check_agent_plugins.py` : `test_a_missing_section_rule_or_version_is_refused` |
| garde-fous-d-agent › Un poste à une autre version de la CLI OpenSpec est signalé au début de session | Version différente | D3 | 2.1, 2.2 | `scripts/quality/test_claude_hooks_worktree.py` : `test_another_version_of_the_cli_is_reported_with_both_versions` |
| idem | Même version | D3 | 2.1, 2.2 | `scripts/quality/test_claude_hooks_worktree.py` : `test_the_reference_version_of_the_cli_is_not_reported` |
| idem | CLI absente, en échec ou illisible | D3 | 2.1, 2.2 | `scripts/quality/test_claude_hooks_worktree.py` : `test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` |

Preuves manquantes : les deux auto-tests sous Linux, rejoués par la CI ; la version installée sur un poste, qui
n'est pas vérifiable en CI.

## Comparaison au schéma amont 2.4.1

Les quatre modèles amont ont l'empreinte du tableau du guide. `schema.yaml` diffère, sans évolution de format à
reporter dans `openspec/schemas/detailed-uml/` : il déclare les mêmes champs (`name`, `version` 1, `description`,
`artifacts` avec `id`, `generates`, `description`, `template`, `instruction`, `requires`, et `apply` avec
`requires`, `tracks`, `instruction`), et les règles que ses consignes énoncent sur les marqueurs, la limite de 500
caractères, `## Purpose`, `skip_specs`, les cases de tâches et `## Workflow follow-up` sont déjà celles du fork.
Les écarts restants sont des consignes propres à MINOS (design toujours produit, conception après les specs).

## Questions ouvertes

Aucune : D1 et D3 sont retenues par le propriétaire.
