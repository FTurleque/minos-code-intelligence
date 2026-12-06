# Design

## Contexte

Motivation : voir `proposal.md`. `guard_bash.py` (PreToolUse Bash et PowerShell) lit les commandes découpées par `_shell.py` ; `guard_paths.py` (PreToolUse Edit, Write, MultiEdit, NotebookEdit) juge les chemins. Un hook qui lève une exception laisse passer l'action.

## État vérifié au HEAD

Commit `b635b9bd`.

| Fait | Preuve |
|---|---|
| `git` reconnu par `words[0] == "git"`, `gh` par `words[0] != "gh"` | `.claude/hooks/guard_bash.py:259`, `:214` |
| La normalisation du programme n'existe qu'en PowerShell | `.claude/hooks/_shell.py:468-471` |
| Enveloppes : `rtk`, `proxy`, `sudo`, `command`, `env`, `timeout` ; leurs options arrêtent la lecture | `_shell.py:26`, `:151-164` |
| Destinations illisibles : marqueurs `UNKNOWN`, `$`, accent grave | `guard_bash.py:33`, `:145-153` |
| Sous-commande illisible reconnue par le seul marqueur PowerShell | `guard_bash.py:193` |
| `permission()` écrit la décision et termine le processus | `_common.py:77-86` |
| `ASK_RULES` ne couvre aucun chemin de `.claude/` | `guard_paths.py:31-54` |

Sonde : événements JSON envoyés au garde depuis un dépôt temporaire sur une branche thématique, sans exécuter les commandes. **Passent** : les neuf écritures de l'audit en Bash et `Set-Alias g git; g push origin main` en PowerShell. Elles ne sont pas les seules (voir « Écarts »).

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| `--force-with-lease origin main` et tout refus qui suit une confirmation dans la même commande ne donnent qu'une confirmation | `ai-configuration.md:30` (refus d'un push vers `main`) | sonde | D6 |
| Un motif `refs/heads/*` passe : il met à jour `main` | audit (non cité) | sonde | D4 |
| `GIT`, `git.exe`, `./git`, chemin cité, `/usr/bin/gh` passent | audit : `/usr/bin/git` seul | sonde | D2 |
| `env -i`, `sudo -u`, `command -p`, `nice`, `setsid`, `stdbuf`, `winpty` devant `git` passent | audit : `exec`, `nohup` seuls | sonde | D3 |
| `-c push.default=matching`, `-c remote.origin.mirror=true`, `-c remote.origin.push=HEAD:main` passent | audit : `-c alias` seul | sonde | D5 |
| `xargs git push`, fonction, `case`, alias git configuré, `send-pack`, `subtree push` passent | audit | sonde | Non suivis, écrits (D8) |
| L'audit propose de « demander confirmation » pour un programme variable et invoque la parité avec PowerShell, qui refuse un push vers `main` | `findings.json`, AUD-SEC-16 | `_shell.py:466-467` | Parité : jugé comme `git push` (D4) |
| `gh pr -R x merge 12 --admin`, `gh pr --repo x merge 12 --admin`, `gh pr merge 12 --admin=true`, `gh release -R x delete v1.3.0` passent : `check_gh` lisait `words[1]`, `words[2]` et `--admin` par égalité | contre-vérification indépendante (revue du changement) | sonde au HEAD `63d95ba4e` | D10 |
| `git push --mirro`, `--al`, `--no-veri`, `--force-w`, `git commit --no-verif`, `--no-gpg-s` passent : git accepte tout préfixe non ambigu d'une option longue, le garde lisait l'option entière | idem | sonde, `git push --mirro --dry-run` sur un remote inexistant | D10 |
| `env -S`, `env -P`, `env -a`, `sudo -T/-r/-R/-C/-t/-U/-a`, `env --chd`, `sudo --chd`, `time -f/-o` passent : option avec valeur absente de la table, ou forme longue abrégée | idem | table `WRAPPERS` (`_shell.py:47`) | D3 complétée |
| `git push origin ma` + saut de ligne échappé + `in`, `g{i,}t push origin main`, `{git,x} push …`, `/usr/bin/g*t push …` passent : la continuation était remplacée par une espace, un programme à motif n'était pas jugé | idem | `_shell.py:167`, `guard_bash.py:173` | D10 |
| Le critère de sortie dit « refuse les formes simples listées » ; `eval` et les alias figurent aussi parmi les non suivis de l'action | `sprints-meta.json`, sprint 13 | `findings.json` | `eval` et `Set-Alias` non suivis, écrits (D8) |

## Exigences couvertes

Capacité `garde-fous-d-agent` : D1 (documentation), D2, D3 et D10 (reconnaissance, options), D4 (destinations, variables), D5 (configuration), D6 (refus prioritaire), D7 (chemins protégés).

## Objectifs et non-objectifs

Objectif : un contrat fermé et vrai. Non-objectif : interpréter le shell ; une liste d'interdits ne peut pas être exhaustive.

## Responsabilités et frontières des composants

`_shell.py` découpe et normalise ; `guard_bash.py` décide ; `guard_paths.py` juge les chemins. Aucun module du reactor.

## Modèle de domaine et invariants

Invariant : une commande jugée rend la décision la plus forte de ses commandes simples (refus, puis confirmation, puis rien).

## Traitements et interactions

Non applicable : voir les décisions.

## États et transitions

Non applicable : hooks sans état.

## Contrats d'interface

Entrée et sortie JSON des hooks inchangées.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : un processus par événement.

## Sécurité et isolation

Défense en profondeur ; le ruleset reste l'autorité. La règle « une erreur interne laisse passer » ne change pas : toute nouvelle lecture est éprouvée sur des entrées aléatoires (D9).

## Erreurs et reprise

Les motifs de refus disent quoi écrire à la place ; aucun chemin absolu ajouté.

## Observabilité

Non applicable : la décision et son motif.

## Performance et mesure

Non applicable : aucune lecture de disque ajoutée.

## Compatibilité, migration et retour arrière

Commandes qui changent de décision hors des cas visés : `git push origin HEAD@{1}` sans destination (refusé ; git la rejette déjà), `command -v git push` sur `main` (refusé sans rien exécuter) ; en Bash, un programme variable suivi de `push` est jugé comme git (D4) : `$DOCKER push org/img:main`, où `org/img:main` se lit comme le dépôt distant, est refusé quand la branche du dossier de travail est `main` et passe sur une branche thématique (`feat/x`) ; `"$DOCKER" push "$IMAGE"` est refusé sur toute branche, sa destination dépendant d'une variable ; écrire le nom du programme (`docker push …`) lève le refus ; de même, un programme à motif suivi de `push` (`./scripts/*.sh push`) est refusé en Bash (D10). Retour arrière : annulation du commit.

## Diagrammes

Non applicable : une chaîne de contrôles linéaire.

## Décisions

**D1 — Contrat positif.** [Proposition] La documentation et la docstring énumèrent ce qui est jugé ; tout le reste est non suivi. Une nouvelle écriture découverte est une limite déjà écrite ou une ligne de plus à la liste jugée, non une promesse rompue. Alternative écartée : énumérer les contournements.

**D2 — Nom de fichier du programme.** [Décision] Dernier segment après `/` ou `\`, en minuscules, sans `.exe`, pour `git`, `gh` et les enveloppes, dans les deux shells.

**D3 — Une seule table d'enveloppes pour les deux shells.** [Proposition] Ajouter `exec`, `nohup`, `nice`, `setsid`, `stdbuf`, `winpty`. PowerShell, qui ne lit aujourd'hui que `POWERSHELL_PREFIXES` (`_shell.py:45`), applique la même table ; sa sonde laisse passer `env`, `sudo`, `nohup` et `timeout` devant `git push origin main`. Sauter les options, et la valeur de celles listées, en forme courte, longue ou groupée (`env -u/--unset -C/--chdir`, `sudo -u/--user -g/--group -D/--chdir -h/--host -p/--prompt`, `nice -n/--adjustment`, `stdbuf -i -o -e`, `exec -a`, `timeout -s/--signal -k/--kill-after`, `time -p`). Une option qui change de dossier (`env -C`, `env --chdir`, `sudo -D`) rend illisible le dossier de la seule commande qui la porte : le drapeau `GIT_DIR`, qui vaut pour toute la suite de la ligne, n'est pas réutilisé. Alternative écartée : chercher le premier mot `git`, qui se trompe sur `sudo -u git`. `xargs` n'est pas une enveloppe : ses arguments viennent de l'entrée standard. Table complétée par la contre-vérification : `env -S/--split-string -P -a/--argv0`, `sudo -C/--close-from -R/--chroot -r/--role -t/--type -T/--command-timeout -U/--other-user -a/--auth-type -c/--login-class`, `time -f/--format -o/--output`. Une forme longue peut être abrégée à tout préfixe d'une option énumérée (`--chd`), comme le fait getopt ; la valeur de `env -S` est lue comme la suite de la commande ; `sudo -R` rend le dossier illisible, comme `-D`. Seules les options énumérées sont lues : la limite est écrite dans la documentation (D1), qui liste les options.

**D4 — Destination et programme illisibles.** [Décision] Accolades refusées dans les mots qui désignent la destination, après `collapsed_expansions`. Motif : refus s'il peut désigner `main`, `heads/main` ou `refs/heads/main` (`fnmatch` sensible à la casse). Programme variable ou substitution, même découpée en mots, dont la sous-commande lue par `parse_git` (options globales sautées) est `push` : jugé comme `git`, dans les deux shells. Alternative pour Bash : une simple confirmation, qui évite le faux refus de `$DOCKER push`. Recommandation : la parité, règle déjà en vigueur en PowerShell.

**D5 — Configuration en ligne de commande.** [Proposition] Les clés `alias.*`, `include.path`, `includeIf.*` et `core.hooksPath` toujours, `push.*`, `remote.*` et `url.*` sur un push : confirmation. Comparaison sans casse de la section.

**D6 — Confirmation différée.** [Décision] Le garde garde la première confirmation et ne l'émet qu'après avoir jugé toute la commande ; un refus termine aussitôt. Une erreur interne survenue après une confirmation retenue l'émet (`except Exception`, pas `finally`, qui s'exécuterait aussi à la sortie d'un refus).

**D7 — Chemins protégés.** [Décision] Une règle de confirmation `^\.claude/(hooks/|settings(\.local)?\.json$)`, sans casse (Windows). Les `permissions` de `settings.json` ne changent pas.

**D8 — Non suivis, écrits.** [Décision] `eval`, `bash -c`, `cmd /c`, `Start-Process`, `Invoke-Expression`, alias et fonctions des deux shells, `xargs`, `find -exec`, `case`, scripts, `send-pack`, `subtree push`, `gh api`, alias et réglages de push déjà configurés, `GIT_CONFIG_*`, les enveloppes absentes de la table (`doas`, `ionice`, `chrt`, `script`…), `gh` tenu par une variable ou un motif, un programme à motif en PowerShell ; en Bash, substitution de commande (`echo $(git push …)`, accents graves, `<( )`), redirection placée avant le programme, affectation par substitution devant la commande ; pour les fichiers protégés, écritures par le shell, par un outil MCP et réglages hors dépôt.

**D9 — Preuve d'un garde qui lit du shell.** [Décision] Rejeu en CRLF, comparaison de la découpe PowerShell à celle du langage, entrées aléatoires sans exception.

**D10 — Options de `gh` et de `git`, programme à motif, continuation.** [Décision] `gh` : les options placées avant la sous-commande sont sautées (`-R` et `--repo` avec leur valeur, toute autre option seule), et `--admin=…` vaut `--admin`. `git` : une option longue qui est un préfixe d'une option jugée vaut cette option, préfixe ambigu compris (git le rejette de toute façon ; `--forc` est jugé `--force`, le plus fort) ; options jugées : celles de `push` (`--force`, `--force-with-lease`, `--no-verify`, `--delete`, `--all`, `--mirror`, `--branches`, `--tags`), `--no-verify` et `--no-gpg-sign`, `tag --delete/--force`, `reset --hard`, `clean --force`. Bash : un saut de ligne échappé joint les lignes sans espace (un nombre pair d'antislash ne l'échappe pas), et un programme qui contient `{`, `}`, `*`, `?` ou `[` (hors `[` et `[[`) est jugé comme un programme variable, donc comme `git` quand sa sous-commande est `push`. Alternative écartée pour les enveloppes : rendre illisible toute option inconnue ; l'option inconnue d'un vrai outil est rejetée par lui, la table complète suffit. En PowerShell, un programme à motif n'est pas suivi (écrit dans D8).

## Qualification des capacités

`garde-fous-d-agent` : partielle par construction (lecture de la commande écrite) ; limites en D8.

## Risques et compromis

- [Faux refus qui bloque un travail légitime] → chaque refus nouveau a son cas accepté voisin.
- [La protection des hooks demande confirmation pendant l'implémentation] → la tâche des chemins protégés vient en dernier (section 5, avant la contre-vérification de la section 6).
- [Dépôt public : les écritures non suivies sont décrites] → fusionner la spécification et le correctif dans la même PR si le propriétaire le préfère ; le ruleset protège le serveur.

## Vérification

`python scripts/quality/test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `check-single-execution.py`, sous Windows et Linux (job `invariants`).

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (tableau des hooks, « Branche d'un push », « Outil PowerShell », ligne de `guard_paths.py`) : fait (tâches 4.2 et 5.2). Docstrings de `guard_bash.py`, `_shell.py`, `_common.py` et `guard_paths.py` : faites. Restes nommés : dossier `garde-fous-d-agent.md` (`docs/architecture/diagrams/capacites/`), indexation et `## Documentation liée`, réécriture du « Purpose » provisoire, avec l'archivage (section « Workflow follow-up »). Suivi et constats de l'audit (`findings.*`, `ETAT-*`, `sprints*`) : tenus par l'auditeur, non touchés ici.

## Traçabilité

| Exigence (capacité garde-fous-d-agent) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `git` et `gh` sont reconnus… | les trois | D2, D3 | 2.1, 2.2 | `test_a_program_is_recognised_whatever_its_spelling`, `test_wrappers_and_their_options_do_not_hide_the_program`, `test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable` (Bash et PowerShell) |
| Une destination à accolades est refusée | les deux | D4 | 3.1, 3.2 | `test_a_destination_with_braces_is_refused` (Bash et PowerShell) |
| Un motif de destination qui couvre `main`… | les deux | D4 | 3.1, 3.2 | `test_a_pattern_that_covers_main_is_refused` (Bash et PowerShell) |
| Un programme variable suivi de `push`… | les deux | D4 | 3.1, 3.2 | `test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes` (Bash et PowerShell) |
| Une sous-commande de git illisible… | tous | D4 | 3.1, 3.2 | `test_an_unreadable_subcommand_of_git_asks_for_confirmation` (Bash et PowerShell) |
| Une configuration de ligne de commande… | les deux | D5 | 3.3, 3.4 | `test_a_command_line_configuration_that_redirects_git_asks_for_confirmation` (Bash et PowerShell) |
| Un refus l'emporte… | les deux | D6 | 1.1, 1.2 | `test_a_refusal_wins_over_a_confirmation` (Bash et PowerShell), `DeferredConfirmationTest` |
| La documentation des garde-fous… | les deux | D1, D8 | 4.1, 4.2 | `DocumentationTest` (`test_the_documentation_names_every_wrapper_and_the_unfollowed_writings`, `test_a_documentation_without_a_wrapper_is_refused_by_naming_it`, `test_a_documentation_without_an_unfollowed_term_is_refused_by_naming_it`) ; `git grep -n eval`, `xargs`, `MCP` sur la page |
| Les réglages et les hooks de l'agent… | les deux | D7 | 5.1, 5.2 | `scripts/quality/test_claude_hooks_worktree.py` : `test_protected_files_ask_in_the_main_folder_and_in_a_tree`, `test_the_files_of_the_agent_guards_are_matched_whatever_their_case`, `test_ordinary_files_pass` |
| `git` et `gh` sont reconnus… (options, abréviations, programme à motif, continuation : contre-vérification) | les trois | D3, D10 | 6.1, 6.2 | `test_the_options_of_gh_do_not_hide_the_subcommand`, `test_an_abbreviated_option_of_git_is_the_option`, `test_the_options_of_a_wrapper_do_not_hide_the_program` (Bash et PowerShell), `test_a_line_continuation_joins_the_words_it_cuts`, `test_a_program_written_as_a_pattern_is_judged_as_git_when_it_pushes` (Bash) |
| La documentation des garde-fous… (options des enveloppes) | les deux | D1, D3 | 6.3 | `test_a_documentation_without_a_wrapper_option_is_refused_by_naming_it` |
| Preuve du garde qui lit du shell (D9, sans exigence propre) | — | D9 | 3.5 | `test_the_new_cases_keep_their_decision_with_crlf_line_endings` (Bash et PowerShell), `PowerShellReadingTest`, `RandomCommandsTest` |

## Questions ouvertes

D3 (enveloppes au-delà de `exec` et `nohup`) et D5 : recommandation « comme proposé ». Capacité nouvelle ou `skip_specs` : voir la proposition.
