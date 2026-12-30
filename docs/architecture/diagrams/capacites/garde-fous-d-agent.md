# Capacité `garde-fous-d-agent` — dossier durable

Spec de référence : [openspec/specs/garde-fous-d-agent/spec.md](../../../../openspec/specs/garde-fous-d-agent/spec.md)
· Relevé au commit `dd4aecd7` (2026-12-06) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
vue des écritures (V3) complétée, vues de la campagne FURY (V5, V6) ajoutées sur la base du commit `109de59e3` (2026-12-30) ;
cas `git tag` ajouté à la vue des commandes (V1) sur la base du commit `9f43d5199` (2026-12-30).

## Objet et périmètre

[Exigence] Les hooks de Claude Code versionnés dans `.claude/hooks/` refusent ou font confirmer, avant leur
exécution, les commandes `git` et `gh` dangereuses lancées par l'agent en Bash ou en PowerShell (push qui met à
jour `main`, push forcé, `--no-verify`, signature désactivée, `gh pr merge --admin`, modification d'une release ou d'un tag `vX.Y.Z`,
commande `git tag` qui n'est pas une lecture, configuration qui redirige git) et les écritures, par un outil d'édition, des réglages et des hooks de l'agent, du
dossier Git et du manifeste d'une campagne FURY.
Le garde lit la commande écrite, sans l'interpréter : il énumère ce qu'il juge et déclare tout le reste non
suivi. Acteurs : l'agent qui propose une commande ou une écriture, Claude Code qui appelle le hook
(`PreToolUse`), l'utilisateur qui confirme ou non. Références :
[configuration des assistants IA](../../../developer/ai-configuration.md) (tableau des hooks, « Branche d'un
push », « Outil PowerShell », « Non suivis »). Hors périmètre : l'autorité côté serveur, tenue par le ruleset
« Protect main » de GitHub, dont ces hooks ne sont qu'une défense en profondeur ; les écritures par le shell ou
par un outil MCP ; les réglages hors dépôt.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2 ; V5 pour l'accord d'une campagne FURY |
| Séquence nominale et refus | Non applicable : un hook reçoit un événement et rend une décision, sans autre échange ; V1 et V3 montrent le cas nominal et les refus |
| Activité ou décision | V1 (commandes), V3 (écritures), V4 (gates de configuration) |
| Domaine | Non applicable : les gardes manipulent des mots et des chemins ; leurs règles sont des tables de constantes, sans modèle d'objets |
| États | V6 (un ADR et l'accord d'une campagne FURY) ; ailleurs, chaque événement est jugé seul, et une confirmation retenue ne vit que le temps d'une commande (V1) |
| Persistance | Non applicable : `post_edit.py` n'écrit qu'un fichier, le registre des ADR confirmés d'une campagne FURY (`.git/fury/<campagne>.json`), une liste JSON de chemins sans relation, montrée en V5 et V6 ; la mémoire d'agent est du Markdown versionné, contrôlé en V4 |
| Packages | Non applicable : quelques scripts Python à plat, dont les liens sont en V2 |
| Cas d'utilisation | Non applicable : l'agent n'appelle pas les gardes, Claude Code les déclenche ; les déclencheurs sont en V2 |
| Déploiement | Non applicable : les hooks s'exécutent depuis le dépôt cloné, sans installation propre ; poste et CI sont distingués en V2 |
| Contexte externe | V2 (Claude Code et le ruleset GitHub) |

### Quelle décision le garde rend-il pour une commande Bash ou PowerShell ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « `git` et `gh`
sont reconnus quelle que soit l'écriture du programme », « Un programme variable suivi de `push` est jugé comme
`git push` », « Une sous-commande de git illisible demande confirmation », « Une configuration de ligne de
commande qui redirige git demande confirmation », « Un refus l'emporte sur une demande de confirmation », « Une
écriture de configuration git qui redirige git demande confirmation », « Une configuration git passée par
l'environnement demande confirmation », « Une configuration git qui désactive la signature des commits est
refusée », « Une commande `git tag` qui n'est pas une lecture demande confirmation »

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
  RULE -->|non| CONF{"cas à confirmer ? reset --hard, clean -f, --force-with-lease, écriture git config d'une clé jugée, valeur illisible de commit.gpgsign, remote set-url --push, git tag hors lecture"}
  CONF -->|oui| KEEP4["confirmation retenue"] --> NEXT
  CONF -->|non| NEXT
```

`.claude/hooks/guard_bash.py` (fonctions `check_command`, `check_git`, `check_git_push`, `check_gh`) décide ;
`.claude/hooks/_shell.py` découpe la commande et normalise le programme, avec une seule table d'enveloppes pour
les deux shells. Une confirmation n'est émise qu'après le jugement de toute la commande (`main`) : un refus,
même placé après, l'emporte. Une erreur interne laisse passer l'action, sauf si une confirmation est déjà
retenue, auquel cas elle est émise ; `guard_paths.py` demande confirmation sur sa propre erreur interne (changement
`demander-confirmation-quand-la-garde-des-chemins-echoue`). Pour `git tag`, `.claude/hooks/guard_bash.py#check_git` énumère les lectures et fait confirmer
tout le reste. `.claude/hooks/guard_paths.py` juge à part les écritures des outils
d'édition (Edit, Write, MultiEdit, NotebookEdit) : une règle de confirmation, casse ignorée, couvre les hooks et
les réglages de l'agent. Les deux hooks sont branchés par `.claude/settings.json`.

### Quels composants gardent l'agent, sur le poste et en CI ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les réglages et les hooks de l'agent ne se modifient pas sans confirmation », « Les marketplaces de plugins d'agent sont épinglés par commit », « Un poste à une autre version de la CLI OpenSpec est signalé au début de session », « Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests »

```mermaid
flowchart LR
  agent(["Agent et Claude Code"])
  subgraph gouv["Qualité et gouvernance (.claude, scripts/quality, .github)"]
    set["settings.json : hooks, plugins, marketplaces"]
    ss["session_start.py"]
    gb["guard_bash.py"]
    gp["guard_paths.py"]
    pe["post_edit.py"]
    sh["_shell.py"]
    com["_common.py"]
    mem["agent-memory/archgate-developer"]
    gates["check-agent-plugins.py, check-agent-memory.py"]
    inv["job invariants de pr-ci.yml"]
  end
  rs["GitHub : ruleset « Protect main »"]
  set -->|"branche les hooks"| agent
  agent -->|"SessionStart"| ss
  agent -->|"PreToolUse : Bash, PowerShell"| gb
  agent -->|"PreToolUse : outils d'édition"| gp
  agent -->|"PostToolUse : outils d'édition"| pe
  gb --> sh
  gb & gp & pe & ss --> com
  gates -->|"jugent"| set
  gates -->|"jugent"| mem
  inv -->|"lance, avec les auto-tests des hooks"| gates
  rs -.->|"exige le check"| inv
```

`.claude/settings.json` branche les hooks et épingle les marketplaces. `guard_bash.py` et `guard_paths.py` peuvent
refuser ou faire confirmer ; `session_start.py` et `post_edit.py` ne décident rien : ils ajoutent du contexte, et
`post_edit.py` tient le registre d'une campagne FURY (V5). Les gates et les
auto-tests des hooks tournent en CI, dans `.github/workflows/pr-ci.yml` (job `invariants`). Le ruleset reste
l'autorité : les hooks ne protègent que le poste.

### Quelle décision le garde rend-il pour une écriture par un outil d'édition ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les réglages et les hooks de l'agent ne se modifient pas sans confirmation », « Un dossier daté d'audit est figé dès qu'il existe », « Une écriture dans le dossier Git demande confirmation », « Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé », « Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire », « Un manifeste de campagne dont le résultat n'est pas lisible est refusé »

```mermaid
flowchart TD
  EV["Edit, Write, MultiEdit ou NotebookEdit : chemin et contenu"] --> LOC{"fichier dans le dépôt ?"}
  LOC -->|"non"| OUT{"segment .git ?"}
  OUT -->|"non"| PASS["passe : le hook ne dit rien"]
  OUT -->|"oui"| ASK3["ask : confirmation de l'utilisateur"]
  LOC -->|"oui"| ORD{"chemin écrit comme celui d'un fichier ordinaire ?"}
  ORD -->|"non"| DENY0["deny : nommer le fichier par son chemin ordinaire"]
  ORD -->|"oui"| GEN{"sortie de build ou document généré ?"}
  GEN -->|"oui"| DENY1["deny"]
  GEN -->|"non"| SEC{"contenu qui ressemble à un secret ?"}
  SEC -->|"oui"| DENY2["deny"]
  SEC -->|"non"| GIT{"segment .git ?"}
  GIT -->|"oui"| ASK3
  GIT -->|"non"| MAN{"manifeste d'une campagne FURY ?"}
  MAN -->|"oui"| CALC{"contenu final calculable ?"}
  CALC -->|"non"| DENY3["deny : réécrire le fichier entier"]
  CALC -->|"oui"| OPENS{"ouvre un ADR non confirmé ?"}
  OPENS -->|"oui"| ASK2["ask : ADR nommés"]
  OPENS -->|"non"| RULE
  MAN -->|"non"| OPENED{"ADR ouvert par la campagne de cet arbre ? (V6)"}
  OPENED -->|"oui"| PASS
  OPENED -->|"non"| RULE{"règle de confirmation atteinte ? hooks et réglages de l'agent, specs et archives OpenSpec, dossiers datés d'audit, workflows, ADR, goldens"}
  RULE -->|"non"| PASS
  RULE -->|"oui"| NEW{"nouvel ADR, ou fichier d'un dossier daté qui n'existe pas encore ?"}
  NEW -->|"oui"| PASS
  NEW -->|"non"| ASK["ask : confirmation de l'utilisateur"]
```

`.claude/hooks/guard_paths.py#main` suit cet ordre ; `ASK_RULES` porte la liste complète des chemins à confirmer, dont
la vue ne cite que les principaux. Le chemin est résolu dans l'arbre de travail du fichier
(`.claude/hooks/_common.py#locate`). Les hooks, les réglages et un segment `.git` sont reconnus sans tenir compte de la
casse. Un dossier daté est libre à sa création, puis figé ; ni la création libre ni une
campagne ne lèvent la règle `.git`, seule à valoir aussi hors du dépôt.
`.claude/hooks/guard_paths.py#judge_campaign` juge le manifeste d'une campagne sur son contenu final, que `text_after`
calcule pour une écriture complète comme pour une édition simple, globale ou multiple.

### Quand les gates refusent-ils la configuration et la mémoire de l'agent ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les marketplaces de plugins d'agent sont épinglés par commit », « Chaque plugin d'agent activé est déclaré et documenté », « La version de la CLI OpenSpec est fixée et documentée », « La mémoire d'agent versionnée ne porte que des leçons durables », « L'index de la mémoire d'agent correspond à ses fichiers »

```mermaid
flowchart TD
  INV["job invariants"] --> PL["check-agent-plugins.py"]
  INV --> ME["check-agent-memory.py"]
  PL --> P1{"settings.json lisible, marketplaces épinglés par SHA complet ?"}
  P1 -->|"non"| KO["échec : cause nommée"]
  P1 -->|"oui"| P2{"plugin activé : marketplace déclaré et nom dans la documentation ?"}
  P2 -->|"non"| KO
  P2 -->|"oui"| P3{"version OpenSpec exacte et identique dans la règle et supply-chain.md ?"}
  P3 -->|"non"| KO
  P3 -->|"oui"| OK["succès"]
  ME --> M1{"en-tête lisible, type de leçon durable, nom sans projet ?"}
  M1 -->|"non"| KO
  M1 -->|"oui"| M2{"index égal aux fichiers présents ?"}
  M2 -->|"non"| KO
  M2 -->|"oui"| OK
```

`scripts/quality/check-agent-plugins.py` et `scripts/quality/check-agent-memory.py` lisent le dépôt seul, sans réseau ;
les contrôles sont montrés l'un après l'autre. La version de la CLI installée sur le poste n'est pas jugée ici : `.claude/hooks/session_start.py#version_gap`
la compare au début de session et signale un écart, sans bloquer. La véracité d'une leçon relève de la revue.

### Qui écrit et qui lit l'accord d'une campagne FURY ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire », « Une écriture dans le dossier Git demande confirmation »

```mermaid
flowchart LR
  agent(["Agent, outil d'édition"])
  owner(["Propriétaire"])
  subgraph gouv["Qualité et gouvernance (.claude/hooks)"]
    gp["guard_paths.py"]
    pe["post_edit.py"]
    ca["_campaign.py"]
  end
  man["Manifeste de campagne, dans l'arbre de travail"]
  reg["Registre .git/fury/campagne.json, dans le dossier principal"]
  agent -->|"avant l'écriture"| gp
  agent -->|"après l'écriture acceptée"| pe
  gp --> ca
  pe --> ca
  ca -->|"lit"| man
  ca -->|"lit ; écrit pour post_edit.py"| reg
  gp -->|"ask : ADR ouverts nommés, ou segment .git"| owner
```

`.claude/hooks/_campaign.py#remember_confirmation`, appelée par `post_edit.py` seul, écrit le registre après une écriture acceptée
du manifeste. La règle `.git` protège ce registre des outils d'édition ; le shell et les outils MCP ne sont pas suivis (E2).

### Quand un ADR est-il ouvert par une campagne FURY, et quand cesse-t-il de l'être ?

Type : stateDiagram · Portée : existant vérifié · Exigences : « Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire », « La documentation des garde-fous énumère ce qu'ils jugent »

```mermaid
stateDiagram-v2
  state "Protégé : chaque écriture demande confirmation" as Protege
  state "Confirmé : inscrit au registre de la campagne" as Confirme
  [*] --> Protege
  Protege --> Confirme : écriture acceptée d'un manifeste approuvé qui le liste
  Confirme --> Protege : écriture acceptée d'un manifeste non approuvé ou qui ne le liste plus
  Confirme --> Protege : registre supprimé
  Confirme --> Confirme : arbre de travail supprimé
```

Un ADR confirmé ne s'écrit sans demande que dans un arbre de la campagne, sous `.claude/worktrees`, dont un manifeste approuvé,
au nom de cette campagne, le liste : `.claude/hooks/guard_paths.py#opened_by_the_campaign` relit ce manifeste à chaque écriture. Un arbre recréé
avec un manifeste approuvé retrouve donc l'accord.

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
| Les réglages et les hooks de l'agent ne se modifient pas sans confirmation | tous, par l'auto-test du hook ; constat dans une session réelle de Claude Code le 2026-12-06 (demande affichée au propriétaire, mode automatique compris) | V2, V3 | `scripts/quality/test_claude_hooks_worktree.py#test_protected_files_ask_in_the_main_folder_and_in_a_tree`, `scripts/quality/test_claude_hooks_worktree.py#test_the_files_of_the_agent_guards_are_matched_whatever_their_case`, `scripts/quality/test_claude_hooks_worktree.py#test_ordinary_files_pass` | couverte |
| La documentation des garde-fous énumère ce qu'ils jugent | tous ; la page réelle est lue par l'auto-test ; fin de l'accord d'une campagne, par relecture du paragraphe « Campagne FURY » | V6 | `scripts/quality/test_guard_bash_hook.py#test_the_documentation_names_every_wrapper_and_the_unfollowed_writings`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_a_wrapper_is_refused_by_naming_it`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_an_unfollowed_term_is_refused_by_naming_it`, `scripts/quality/test_guard_bash_hook.py#test_a_documentation_without_a_wrapper_option_is_refused_by_naming_it`, `docs/developer/ai-configuration.md` | couverte |
| Une écriture de configuration git qui redirige git demande confirmation | tous, en Bash et en PowerShell, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_configuration_write_that_redirects_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_configuration_write_that_redirects_git_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_WRITES_TO_CONFIRM`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_UNREADABLE_WRITES`, `scripts/quality/test_guard_bash_hook.py#CONFIGURATION_WRITES_WITHOUT_EFFECT` | couverte |
| Une configuration git passée par l'environnement demande confirmation | tous, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#CommandShapeTest.test_a_configuration_passed_by_the_environment_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#PowerShellMainFolderOnMainTest.test_a_configuration_passed_by_the_environment_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#ENVIRONMENT_CONFIGURATION_BASH`, `scripts/quality/test_guard_bash_hook.py#ENVIRONMENT_CONFIGURATION_POWERSHELL` | couverte |
| Les marketplaces de plugins d'agent sont épinglés par commit | tous | V2, V4 | `scripts/quality/test_check_agent_plugins.py#test_a_marketplace_without_ref_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_marketplace_on_an_abbreviated_sha_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_an_invalid_json_settings_file_fails`, `scripts/quality/test_check_agent_plugins.py#test_a_git_marketplace_pinned_by_sha_passes`, `scripts/quality/check-agent-plugins.py` (dépôt réel) | couverte |
| Chaque plugin d'agent activé est déclaré et documenté | tous | V4 | `scripts/quality/test_check_agent_plugins.py#test_a_plugin_of_an_undeclared_marketplace_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_non_boolean_value_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_plugin_missing_from_supply_chain_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_disabled_plugin_needs_no_documentation` | couverte |
| La version de la CLI OpenSpec est fixée et documentée | tous | V4 | `scripts/quality/test_check_agent_plugins.py#test_two_different_cli_versions_are_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_cli_version_that_is_not_exact_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_missing_section_rule_or_version_is_refused`, `scripts/quality/check-agent-plugins.py` (dépôt réel) | couverte |
| Un poste à une autre version de la CLI OpenSpec est signalé au début de session | tous ; le texte des skills installés n'est pas contrôlé | V2 | `scripts/quality/test_claude_hooks_worktree.py#test_another_version_of_the_cli_is_reported_with_both_versions`, `scripts/quality/test_claude_hooks_worktree.py#test_the_reference_version_of_the_cli_is_not_reported`, `scripts/quality/test_claude_hooks_worktree.py#test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` | couverte |
| La chaîne d'approvisionnement décrit les plugins d'agent | section relevée par commande (`git grep`), sans gate sur son contenu ; chargement réel depuis le commit épinglé constaté par `/plugin` le 2026-12-06 (tâche 2.4) | — | `docs/developer/supply-chain.md`, `docs/developer/ai-configuration.md`, `scripts/quality/check-agent-plugins.py` (noms des plugins dans les deux pages) | partielle |
| Une configuration git qui désactive la signature des commits est refusée | tous, en Bash et en PowerShell, rejoués en CRLF | V1 | `scripts/quality/test_guard_bash_hook.py#test_a_configuration_that_turns_commit_signing_off_is_refused`, `scripts/quality/test_guard_bash_hook.py#SIGNING_TURNED_OFF`, `scripts/quality/test_guard_bash_hook.py#SIGNING_UNREADABLE`, `scripts/quality/test_guard_bash_hook.py#SIGNING_KEPT`, `scripts/quality/test_guard_bash_hook.py#test_the_guard_and_git_read_the_same_boolean` | couverte |
| La mémoire d'agent versionnée ne porte que des leçons durables | type refusé, écrit ailleurs ou deux fois ; nom refusé dans un sous-dossier ; type entre guillemets ; texte avant l'en-tête ; en-tête illisible (la véracité d'une leçon relève de la revue) | V4 | `scripts/quality/check-agent-memory.py`, `scripts/quality/test_check_agent_memory.py#test_a_type_written_elsewhere_or_twice_is_refused`, `scripts/quality/test_check_agent_memory.py#test_a_file_named_after_a_project_in_a_sub_folder_is_refused`, `scripts/quality/test_check_agent_memory.py#test_a_quoted_type_is_accepted`, `scripts/quality/test_check_agent_memory.py#test_text_before_the_header_is_refused` | partielle |
| L'index de la mémoire d'agent correspond à ses fichiers | tous | V4 | `scripts/quality/check-agent-memory.py`, `scripts/quality/test_check_agent_memory.py` | couverte |
| Un dossier daté d'audit est figé dès qu'il existe | tous | V3 | `scripts/quality/test_claude_hooks_worktree.py#test_a_file_added_to_an_existing_dated_version_asks`, `scripts/quality/test_claude_hooks_worktree.py#test_a_new_dated_version_of_an_audit_is_created_freely_but_an_existing_one_is_frozen`, `scripts/quality/test_claude_hooks_worktree.py#test_a_versions_folder_of_the_archive_is_not_created_freely` | couverte |
| Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests | tous | V4 | `scripts/quality/test_check_agent_plugins.py#test_a_missing_section_rule_or_version_is_refused`, `scripts/quality/test_check_agent_plugins.py#test_a_cli_version_followed_by_a_suffix_is_refused`, `scripts/quality/test_claude_hooks_worktree.py#test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` | couverte |
| Un push forcé est refusé, par option comme par refspec | tous, en Bash et en PowerShell, rejoués en CRLF ; un `+` apporté par une expansion dans la source n'est pas suivi (E2) | V1 | `scripts/quality/test_guard_bash_hook.py#test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push`, `scripts/quality/test_guard_bash_hook.py#FORCED_REFSPECS`, `scripts/quality/test_guard_bash_hook.py#UNFORCED_REFSPECS` | couverte |
| Une écriture dans le dossier Git demande confirmation | tous, dossier principal et arbre lié, dépôt imbriqué compris | V3, V5 | `scripts/quality/test_claude_hooks_worktree.py#test_a_git_folder_outside_the_repository_asks_too`, `scripts/quality/test_claude_hooks_worktree.py#test_a_session_started_in_a_tree_keeps_the_git_folder_of_the_main_folder`, `scripts/quality/test_claude_hooks_worktree.py#test_a_confirmed_name_under_a_git_folder_still_asks`, `scripts/quality/test_claude_hooks_worktree.py#test_a_git_folder_or_file_asks_at_any_level_whatever_its_case`, `scripts/quality/test_claude_hooks_worktree.py#test_a_name_that_only_starts_or_ends_like_the_git_folder_passes` | couverte |
| Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé | tous | V3 | `scripts/quality/test_claude_hooks_worktree.py#test_a_path_that_is_not_the_one_of_an_ordinary_file_is_denied`, `scripts/quality/test_claude_hooks_worktree.py#test_a_manifest_written_by_an_unusual_path_confirms_nothing`, `scripts/quality/test_claude_hooks_worktree.py#test_an_ordinary_path_is_not_mistaken_for_another_one`, `scripts/quality/test_claude_hooks_worktree.py#test_an_absolute_windows_path_is_judged_like_any_other`, `scripts/quality/test_claude_hooks_worktree.py#SameFileTest.test_a_file_of_the_repository_keeps_its_rule`, `scripts/quality/test_claude_hooks_worktree.py#test_a_session_started_in_a_tree_judges_the_files_of_the_main_folder_too`, `scripts/quality/test_claude_hooks_worktree.py#test_a_tree_outside_the_main_folder_is_judged_with_it` | couverte |
| Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire | tous | V3, V5, V6 | `scripts/quality/test_claude_hooks_worktree.py#test_the_listed_decisions_pass_in_the_trees_of_the_campaign`, `scripts/quality/test_claude_hooks_worktree.py#test_anything_else_still_asks`, `scripts/quality/test_claude_hooks_worktree.py#test_a_confirmed_decision_asks_again_without_the_plan_that_opens_it`, `scripts/quality/test_claude_hooks_worktree.py#test_a_tree_of_the_right_name_elsewhere_opens_nothing`, `scripts/quality/test_claude_hooks_worktree.py#test_every_form_of_edit_that_opens_a_decision_names_it` | couverte |
| Un manifeste de campagne dont le résultat n'est pas lisible est refusé | tous | V3 | `scripts/quality/test_claude_hooks_worktree.py#test_an_edit_whose_result_cannot_be_read_is_denied`, `scripts/quality/test_claude_hooks_worktree.py#test_an_unreadable_manifest_rewritten_in_full_is_judged_on_its_content` | couverte |
| Une commande `git tag` qui n'est pas une lecture demande confirmation | tous, en Bash et en PowerShell, rejoués en CRLF ; un tag créé sans `git tag` n'est pas suivi (E2) | V1 | `scripts/quality/test_guard_bash_hook.py#test_a_tag_command_that_is_not_a_read_asks_for_confirmation`, `scripts/quality/test_guard_bash_hook.py#TAG_WRITES`, `scripts/quality/test_guard_bash_hook.py#TAG_PRESENTATIONS`, `scripts/quality/test_guard_bash_hook.py#TAG_HIDDEN_NAMES`, `scripts/quality/test_guard_bash_hook.py#TAG_UNREADABLE`, `scripts/quality/test_guard_bash_hook.py#TAG_READS`, `scripts/quality/test_guard_bash_hook.py#TAG_REFUSED` | couverte |
| La garde des chemins demande confirmation quand elle échoue | tous ; une erreur de syntaxe du hook lui-même ou le dépassement de son délai restent non bloquants | V1 | `scripts/quality/test_claude_hooks_worktree.py#GuardPathsInternalErrorTest`, `.claude/hooks/guard_paths.py#ask_on_internal_error` | couverte |

Les deux auto-tests tournent dans le job `invariants` de `pr-ci.yml`, sous Linux. Ils envoient des événements
JSON au hook sur des dépôts temporaires : aucune commande jugée n'est exécutée.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E2 | Le garde lit la commande écrite : `eval`, `bash -c`, alias et fonctions, `xargs`, substitutions de commande, configuration git déjà en place, enveloppes hors table, écritures par le shell ou un outil MCP, entre autres, ne sont pas suivis | section « Non suivis » de [ai-configuration.md](../../../developer/ai-configuration.md) | Limite par construction, déclarée ; le ruleset « Protect main » reste l'autorité côté serveur |
| E3 | En Bash, un programme variable suivi de `push` est jugé comme git : `"$DOCKER" push "$IMAGE"` est refusé sur toute branche (destination tenue par une variable), `$DOCKER push org/img:main` l'est quand la branche du dossier de travail est `main` | section « Compatibilité » du design du changement archivé ; rejeu du hook le 2026-12-06 | Faux refus assumé (parité avec PowerShell) ; écrire le nom du programme lève le refus |
| E4 | La distribution Archgate garde un seul commit, remplacé à chaque publication : le commit épinglé cesse d'être servi et le marketplace ne se charge plus, sans autre code substitué | section « Plugins d'agent » de [supply-chain.md](../../../developer/supply-chain.md) | Monter le `ref` à chaque publication d'Archgate, selon la procédure de cette section |
