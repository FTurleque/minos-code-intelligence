# Capacité `garde-fous-d-agent` — dossier durable

Spec de référence : [openspec/specs/garde-fous-d-agent/spec.md](../../../../openspec/specs/garde-fous-d-agent/spec.md)
· Relevé au commit `dd4aecd7` (2026-12-06).

## Objet et périmètre

[Exigence] Les hooks de Claude Code versionnés dans `.claude/hooks/` refusent ou font confirmer, avant leur
exécution, les commandes `git` et `gh` dangereuses lancées par l'agent en Bash ou en PowerShell (push qui met à
jour `main`, push forcé, `--no-verify`, signature désactivée, `gh pr merge --admin`, modification d'une release ou d'un tag `vX.Y.Z`,
configuration qui redirige git) et les écritures, par un outil d'édition, des réglages et des hooks de l'agent.
Le garde lit la commande écrite, sans l'interpréter : il énumère ce qu'il juge et déclare tout le reste non
suivi. Acteurs : l'agent qui propose une commande ou une écriture, Claude Code qui appelle le hook
(`PreToolUse`), l'utilisateur qui confirme ou non. Références :
[configuration des assistants IA](../../../developer/ai-configuration.md) (tableau des hooks, « Branche d'un
push », « Outil PowerShell », « Non suivis »). Hors périmètre : l'autorité côté serveur, tenue par le ruleset
« Protect main » de GitHub, dont ces hooks ne sont qu'une défense en profondeur ; les écritures par le shell ou
par un outil MCP ; les réglages hors dépôt.

## Vues

### Quelle décision le garde rend-il pour une commande Bash ou PowerShell ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « `git` et `gh`
sont reconnus quelle que soit l'écriture du programme », « Un programme variable suivi de `push` est jugé comme
`git push` », « Une sous-commande de git illisible demande confirmation », « Une configuration de ligne de
commande qui redirige git demande confirmation », « Un refus l'emporte sur une demande de confirmation », « Une
écriture de configuration git qui redirige git demande confirmation », « Une configuration git passée par
l'environnement demande confirmation », « Une configuration git qui désactive la signature des commits est
refusée »

```mermaid
flowchart TD
  EV["événement PreToolUse (Bash ou PowerShell) : commande écrite et dossier courant"] --> CUT["_shell.py : découpe en commandes simples ; enveloppes et leurs options énumérées sautées"]
  CUT --> NEXT{"commande simple suivante ?"}
  NEXT -->|non| END{"confirmation retenue ?"}
  END -->|oui| ASK["ask : première confirmation retenue"]
  END -->|non| PASS["passe : le hook ne dit rien"]
  NEXT -->|oui| ENVCFG{"affecte une variable GIT_CONFIG_* ?"}
  ENVCFG -->|oui| KEEP1["confirmation retenue"]
  ENVCFG -->|non| PROG
  KEEP1 --> PROG{"programme git ou gh (chemin, casse, .exe), ou variable, substitution, motif suivi de push ?"}
  PROG -->|non| NEXT
  PROG -->|oui| CFG{"-c ou --config-env d'une clé jugée ?"}
  CFG -->|oui| KEEP2["confirmation retenue"]
  CFG -->|non| SUB
  KEEP2 --> SUB{"sous-commande lisible ?"}
  SUB -->|non| KEEP3["confirmation retenue"] --> NEXT
  SUB -->|oui| RULE{"règle de refus atteinte ? push vers main, motif ou accolades en destination, destination illisible, branche source main ou illisible, push forcé, --no-verify, commit.gpgsign à une valeur fausse (-c ou git config), --admin, release, tag vX.Y.Z"}
  RULE -->|oui| DENY["deny : arrêt immédiat, même après une confirmation retenue"]
  RULE -->|non| CONF{"cas à confirmer ? reset --hard, clean -f, --force-with-lease, écriture git config d'une clé jugée, valeur illisible de commit.gpgsign, remote set-url --push"}
  CONF -->|oui| KEEP4["confirmation retenue"] --> NEXT
  CONF -->|non| NEXT
```

`.claude/hooks/guard_bash.py` (fonctions `check_command`, `check_git`, `check_git_push`, `check_gh`) décide ;
`.claude/hooks/_shell.py` découpe la commande et normalise le programme, avec une seule table d'enveloppes pour
les deux shells. Une confirmation n'est émise qu'après le jugement de toute la commande (`main`) : un refus,
même placé après, l'emporte. Une erreur interne laisse passer l'action, sauf si une confirmation est déjà
retenue, auquel cas elle est émise. `.claude/hooks/guard_paths.py` juge à part les écritures des outils
d'édition (Edit, Write, MultiEdit, NotebookEdit) : une règle de confirmation, casse ignorée, couvre les hooks et
les réglages de l'agent. Les deux hooks sont branchés par `.claude/settings.json`.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| `git` et `gh` sont reconnus quelle que soit l'écriture du programme | tous, en Bash et en PowerShell | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_program_is_recognised_whatever_its_spelling`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_program_is_recognised_whatever_its_spelling`, `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_wrappers_and_their_options_do_not_hide_the_program`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_wrappers_and_their_options_do_not_hide_the_program`, `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable`, `scripts/quality/test_guard_bash_hook.py#test_the_options_of_gh_do_not_hide_the_subcommand`, `scripts/quality/test_guard_bash_hook.py#test_an_abbreviated_option_of_git_is_the_option`, `scripts/quality/test_guard_bash_hook.py#test_the_options_of_a_wrapper_do_not_hide_the_program`, `scripts/quality/test_guard_bash_hook.py#test_a_line_continuation_joins_the_words_it_cuts`, `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_the_new_cases_keep_their_decision_with_crlf_line_endings`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_the_new_cases_keep_their_decision_with_crlf_line_endings`, `scripts/quality/test_guard_bash_hook.py#PowerShellReadingTest`, `scripts/quality/test_guard_bash_hook.py#RandomCommandsTest` | couverte |
| Une destination à accolades est refusée | tous | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_destination_with_braces_is_refused`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_destination_with_braces_is_refused` | couverte |
| Un motif de destination qui couvre `main` est refusé | tous, en Bash et en PowerShell | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_pattern_that_covers_main_is_refused`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_pattern_that_covers_main_is_refused` | couverte |
| Un programme variable suivi de `push` est jugé comme `git push` | tous ; faux refus assumé d'un autre programme variable suivi de `push` (E3) | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes`, `scripts/quality/test_guard_bash_hook.py#test_a_program_written_as_a_pattern_is_judged_as_git_when_it_pushes` | couverte |
| Une sous-commande de git illisible demande confirmation | tous | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_an_unreadable_subcommand_of_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_an_unreadable_subcommand_of_git_asks_for_confirmation` | couverte |
| Une configuration de ligne de commande qui redirige git demande confirmation | tous | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_command_line_configuration_that_redirects_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_command_line_configuration_that_redirects_git_asks_for_confirmation` | couverte |
| Un refus l'emporte sur une demande de confirmation | tous | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_refusal_wins_over_a_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_refusal_wins_over_a_confirmation`, `scripts/quality/test_guard_bash_hook.py#DeferredConfirmationTest` | couverte |
| Les réglages et les hooks de l'agent ne se modifient pas sans confirmation | tous, par l'auto-test du hook ; constat dans une session réelle de Claude Code le 2026-12-06 (demande affichée au propriétaire, mode automatique compris) | — | `scripts/quality/test_claude_hooks_worktree.py#test_protected_files_ask_in_the_main_folder_and_in_a_tree`, `scripts/quality/test_claude_hooks_worktree.py#test_the_files_of_the_agent_guards_are_matched_whatever_their_case`, `scripts/quality/test_claude_hooks_worktree.py#test_ordinary_files_pass` | couverte |
| La documentation des garde-fous énumère ce qu'ils jugent | tous ; la page réelle est lue par l'auto-test | — | `scripts/quality/test_guard_bash_hook.py#test_the_documentation_names_every_wrapper_and_the_unfollowed_writings`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_a_wrapper_is_refused_by_naming_it`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_an_unfollowed_term_is_refused_by_naming_it`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_a_wrapper_option_is_refused_by_naming_it`, `docs/developer/ai-configuration.md` | couverte |
| Une écriture de configuration git qui redirige git demande confirmation | tous, en Bash et en PowerShell, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_configuration_write_that_redirects_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_configuration_write_that_redirects_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_WRITES_TO_CONFIRM`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_UNREADABLE_WRITES`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_WRITES_WITHOUT_EFFECT` | couverte |
| Une configuration git passée par l'environnement demande confirmation | tous, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_configuration_passed_by_the_environment_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_configuration_passed_by_the_environment_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#ENVIRONMENT_CONFIGURATION_BASH`, `scripts/quality/test_guard_bash_hook.py#ENVIRONMENT_CONFIGURATION_POWERSHELL` | couverte |
| Les marketplaces de plugins d'agent sont épinglés par commit | tous | — | `scripts/quality/test_check_agent_plugins.py#test_a_marketplace_without_ref_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_marketplace_on_an_abbreviated_sha_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_an_invalid_json_settings_file_fails`, `scripts/quality/test_check_agent_plugins.py#test_a_git_marketplace_pinned_by_sha_passes`, `scripts/quality/check-agent-plugins.py` (dépôt réel) | couverte |
| Chaque plugin d'agent activé est déclaré et documenté | tous | — | `scripts/quality/test_check_agent_plugins.py#test_a_plugin_of_an_undeclared_marketplace_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_non_boolean_value_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_plugin_missing_from_supply_chain_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_disabled_plugin_needs_no_documentation` | couverte |
| La version de la CLI OpenSpec est fixée et documentée | tous | — | `scripts/quality/test_check_agent_plugins.py#test_two_different_cli_versions_are_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_cli_version_that_is_not_exact_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_missing_section_rule_or_version_is_refused`, `scripts/quality/check-agent-plugins.py` (dépôt réel) | couverte |
| Un poste à une autre version de la CLI OpenSpec est signalé au début de session | tous ; le texte des skills installés n'est pas contrôlé | — | `scripts/quality/test_claude_hooks_worktree.py#test_another_version_of_the_cli_is_reported_with_both_versions`, `scripts/quality/test_claude_hooks_worktree.py#test_the_reference_version_of_the_cli_is_not_reported`, `scripts/quality/test_claude_hooks_worktree.py#test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` | couverte |
| La chaîne d'approvisionnement décrit les plugins d'agent | section relevée par commande (`git grep`), sans gate sur son contenu ; chargement réel depuis le commit épinglé constaté par `/plugin` le 2026-12-06 (tâche 2.4) | — | `docs/developer/supply-chain.md`, `docs/developer/ai-configuration.md`, `scripts/quality/check-agent-plugins.py` (noms des plugins dans les deux pages) | partielle |
| Une configuration git qui désactive la signature des commits est refusée | tous, en Bash et en PowerShell, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#test_a_configuration_that_turns_commit_signing_off_is_refused`, `scripts/quality/test_guard_bash_hook.py#SIGNING_TURNED_OFF`, `scripts/quality/test_guard_bash_hook.py#SIGNING_UNREADABLE`, `scripts/quality/test_guard_bash_hook.py#SIGNING_KEPT`, `scripts/quality/test_guard_bash_hook.py#test_the_guard_and_git_read_the_same_boolean` | couverte |
| La mémoire d'agent versionnée ne porte que des leçons durables | type refusé, écrit ailleurs ou deux fois ; nom refusé dans un sous-dossier ; type entre guillemets ; texte avant l'en-tête ; en-tête illisible (la véracité d'une leçon relève de la revue) | — | `scripts/quality/check-agent-memory.py`, `scripts/quality/test_check_agent_memory.py#test_a_type_written_elsewhere_or_twice_is_refused`, `scripts/quality/test_check_agent_memory.py#test_a_file_named_after_a_project_in_a_sub_folder_is_refused`, `scripts/quality/test_check_agent_memory.py#test_a_quoted_type_is_accepted`, `scripts/quality/test_check_agent_memory.py#test_text_before_the_header_is_refused` | partielle |
| L'index de la mémoire d'agent correspond à ses fichiers | tous | — | `scripts/quality/check-agent-memory.py`, `scripts/quality/test_check_agent_memory.py` | couverte |
| Un dossier daté d'audit est figé dès qu'il existe | tous | — | `scripts/quality/test_claude_hooks_worktree.py#test_a_file_added_to_an_existing_dated_version_asks`, `scripts/quality/test_claude_hooks_worktree.py#test_a_new_dated_version_of_an_audit_is_created_freely_but_an_existing_one_is_frozen`, `scripts/quality/test_claude_hooks_worktree.py#test_a_versions_folder_of_the_archive_is_not_created_freely` | couverte |
| Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests | tous | — | `scripts/quality/test_check_agent_plugins.py#test_a_missing_section_rule_or_version_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_cli_version_followed_by_a_suffix_is_refused`, `scripts/quality/test_claude_hooks_worktree.py#test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` | couverte |
| Un push forcé est refusé, par option comme par refspec | tous, en Bash et en PowerShell, rejoués en CRLF ; un `+` apporté par une expansion dans la source n'est pas suivi (E2) | V1 | `scripts/quality/test_guard_bash_hook.py#test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push`, `scripts/quality/test_guard_bash_hook.py#FORCED_REFSPECS`, `scripts/quality/test_guard_bash_hook.py#UNFORCED_REFSPECS` | couverte |

Les deux auto-tests tournent dans le job `invariants` de `pr-ci.yml`, sous Linux. Ils envoient des événements
JSON au hook sur des dépôts temporaires : aucune commande jugée n'est exécutée.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E2 | Le garde lit la commande écrite : `eval`, `bash -c`, alias et fonctions, `xargs`, substitutions de commande, configuration git déjà en place, enveloppes hors table, écritures par le shell ou un outil MCP, entre autres, ne sont pas suivis | section « Non suivis » de [ai-configuration.md](../../../developer/ai-configuration.md) | Limite par construction, déclarée ; le ruleset « Protect main » reste l'autorité côté serveur |
| E3 | En Bash, un programme variable suivi de `push` est jugé comme git : `"$DOCKER" push "$IMAGE"` est refusé sur toute branche (destination tenue par une variable), `$DOCKER push org/img:main` l'est quand la branche du dossier de travail est `main` | section « Compatibilité » du design du changement archivé ; rejeu du hook le 2026-12-06 | Faux refus assumé (parité avec PowerShell) ; écrire le nom du programme lève le refus |
| E4 | La distribution Archgate garde un seul commit, remplacé à chaque publication : le commit épinglé cesse d'être servi et le marketplace ne se charge plus, sans autre code substitué | section « Plugins d'agent » de [supply-chain.md](../../../developer/supply-chain.md) | Monter le `ref` à chaque publication d'Archgate, selon la procédure de cette section |
