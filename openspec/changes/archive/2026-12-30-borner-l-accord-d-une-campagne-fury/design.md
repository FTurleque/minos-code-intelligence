# Design

**Profil :** complet, un hook change de décision.

## Contexte

Constats AUD-SEC-27, AUD-DOC-16 et AUD-TST-31 (points 1 et 2) de l'audit `docs/project/audits/2026-11-15/`, relevés le
2026-12-27. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd` ; essais du 2026-12-28 sous Windows, sur une copie.

| Fait | Preuve |
|---|---|
| Le registre est `.git/fury/<campagne>.json` du dossier principal | `.claude/hooks/_campaign.py`, `record_of` |
| Il est écrit après une écriture acceptée du manifeste, et remplacé par la liste du dernier manifeste accepté | `.claude/hooks/_campaign.py`, `remember_confirmation` ; `.claude/hooks/post_edit.py:75-76` |
| Un ADR passe s'il est au registre et dans un manifeste approuvé de l'arbre | `.claude/hooks/guard_paths.py`, `opened_by_the_campaign` |
| Aucune règle ne vise `.git` | `.claude/hooks/guard_paths.py`, `DENY_PREFIXES`, `DENY_CONTAINS`, `ASK_RULES` |
| Un résultat incalculable donne `ask`, sans nom d'ADR | `.claude/hooks/guard_paths.py`, `judge_campaign` |
| L'auto-test attend cet `ask` | `scripts/quality/test_claude_hooks_worktree.py`, dernière assertion de `test_opening_a_decision_is_confirmed_once_with_its_name` |
| L'extinction par un manifeste à `approved: false` est déjà testée | même fichier, `test_the_last_accepted_manifest_replaces_the_confirmed_decisions` |
| Les auto-tests des hooks tournent dans `invariants` | `.github/workflows/pr-ci.yml:252`, `:256` |

Mutations jouées une par une, auto-test vert à chaque fois :

| Règle retirée ou affaiblie | Fonction |
|---|---|
| portée limitée aux dossiers d'ADR | `OPENED_BY_A_CAMPAIGN` |
| `approved` strictement booléen | `opened_files` |
| manifeste relu à chaque écriture | `opened_by_the_campaign` |
| nom de campagne comparé | `opened_by_the_campaign` |
| liste du manifeste comparée | `opened_by_the_campaign` |
| arbre placé sous `.claude/worktrees` | `opened_by_the_campaign` |
| `replace_all` appliqué | `text_after` |
| éditions multiples appliquées | `text_after` |

Témoin : un registre toujours vide fait échouer 6 des 10 tests de `CampaignTest`.

Non mesuré : ces essais n'ont pas été rejoués sous Linux. L'effet d'un `ask` de hook dans les modes de permission qui ne
demandent rien n'est pas établi.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « L'effet prend fin avec l'arbre de travail » | `docs/developer/ai-configuration.md:66` | `confirmed_files`, qui ne lit que le registre | D3, tâche 3.1 |
| « les hooks n'écrivent aucun fichier » | `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`, ligne « Persistance » de `## Vues` | `remember_confirmation` | tâche 3.2 |
| Aucune exigence sur la campagne FURY | `openspec/specs/garde-fous-d-agent/spec.md` | `_campaign.py` | exigences ajoutées |

## Exigences couvertes

Toutes dans `garde-fous-d-agent` :

- Une écriture dans le dossier Git demande confirmation : D1.
- Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé : D5.
- Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire : comportement existant, D4.
- Un manifeste de campagne dont le résultat n'est pas lisible est refusé : D2.
- La documentation des garde-fous énumère ce qu'ils jugent : D3.

## Objectifs et non-objectifs

Objectif : ce que le propriétaire accorde est ce qui est ouvert, et il sait quand cela cesse. Non-objectif : empêcher une
écriture par le shell, que ces hooks ne suivent pas.

## Responsabilités et frontières des composants

`guard_paths.py` décide avant l'écriture ; `post_edit.py` inscrit après ; `_campaign.py` porte la lecture du manifeste et du
registre. La règle `.git` est jugée à part d'`ASK_RULES`, avant la
campagne ; le refus d'un manifeste est une branche de `judge_campaign`. `_common.py` situe le chemin et dit s'il est ordinaire, pour
`guard_paths.py` comme pour `post_edit.py`.

## Modèle de domaine et invariants

Un ADR est ouvert si et seulement si : l'arbre est celui de la campagne, sous `.claude/worktrees` ; le registre le contient ; un
manifeste de l'arbre, approuvé et portant ce nom de campagne, le liste.

## Sections non applicables

Transactions, observabilité, performance : non applicables, un événement est jugé seul, sans service ni volume.

## Contrats d'interface

Contrat des hooks de Claude Code, inchangé : `permissionDecision` vaut `ask` ou `deny`, avec un motif actionnable.

## Persistance et intégrité

Registre : liste JSON de chemins d'ADR, un fichier par campagne, hors de l'historique. Son format ne change pas. Absent ou
illisible, il n'ouvre rien.

## Sécurité et isolation

Défense en profondeur sur le poste, non une barrière : le ruleset reste l'autorité. La règle `.git` porte sur le
chemin résolu, dans le dépôt ou hors de lui. Les autres règles ne valent que dans le dépôt : une écriture que le hook n'y situe pas
reste non suivie, et la page le dit.

## Erreurs et reprise

Refus d'un manifeste illisible : réécrire le fichier entier. Registre perdu : chaque ADR demande de nouveau confirmation.

## Compatibilité, migration et retour arrière

Les registres existants restent lus. Une campagne close dont le registre subsiste garde son accord jusqu'à ce que le
propriétaire supprime le fichier (`tasks.md`, « À vérifier après la fusion »). Retour arrière : annuler le commit.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui écrit et qui lit l'accord d'une campagne ? | Qualité et gouvernance | `garde-fous-d-agent` › Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire ; Une écriture dans le dossier Git demande confirmation | dossier `garde-fous-d-agent` |
| Activité ou décision | flowchart (activité) | Quelle décision pour une écriture liée à une campagne ? | Qualité et gouvernance | les quatre exigences ajoutées | dossier `garde-fous-d-agent`, vue des écritures par un outil d'édition : branches ajoutées |
| États | stateDiagram | Quand un ADR est-il ouvert, et quand cesse-t-il de l'être ? | Qualité et gouvernance | `garde-fous-d-agent` › Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire ; La documentation des garde-fous énumère ce qu'ils jugent | dossier `garde-fous-d-agent` |
| Persistance | — | Non applicable : une liste de chemins sans relation, décrite en prose ; son format ne change pas | — | — | — |
| Séquence nominale et refus | — | Non applicable : des hooks, l'activité la remplace | — | — | — |
| Domaine, Packages | — | Non applicable : aucun type ni module | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système nouveau | — | — | — |

### Qui écrit et qui lit l'accord d'une campagne ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `garde-fous-d-agent` › Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire ; Une écriture dans le dossier Git demande confirmation

```mermaid
flowchart LR
  agent(["Agent, outil d'édition"])
  owner(["Propriétaire"])
  subgraph gouv["Qualité et gouvernance (.claude/hooks)"]
    gp["guard_paths.py"]
    pe["post_edit.py"]
    ca["_campaign.py"]
  end
  man["Manifeste de campagne, dans l'arbre"]
  reg["Registre .git/fury/campagne.json"]
  agent -->|"avant l'écriture"| gp
  agent -->|"après l'écriture acceptée"| pe
  gp --> ca
  pe --> ca
  ca -->|"lit"| man
  ca -->|"lit et écrit"| reg
  gp -->|"ask, ADR nommés"| owner
  gp -.->|"ask, tout chemin .git (cible)"| owner
```

Le registre n'est écrit que par `post_edit.py`. La règle ajoutée protège ce fichier des outils d'édition.

### Quelle décision pour une écriture liée à une campagne ?

Type : flowchart (activité, adaptation UML) · Portée : existant et cible · Exigences : les quatre exigences ajoutées à `garde-fous-d-agent`

```mermaid
flowchart TD
  W(["Écriture par un outil d'édition"]) --> O{"Chemin d'un fichier ordinaire ?"}
  O -.->|"non (cible)"| DENY0(["deny : nommer le fichier par son chemin ordinaire"])
  O -->|"oui"| K{"Segment .git (cible) ?"}
  K -.->|"oui"| ASK2
  K -->|"non"| M{"Manifeste de campagne ?"}
  M -->|"oui"| T{"Contenu final calculable ?"}
  T -.->|"non (cible)"| DENY(["deny : réécrire le fichier entier"])
  T -->|"oui"| N{"Ouvre un ADR non confirmé ?"}
  N -->|"oui"| ASK1(["ask : ADR nommés"])
  N -->|"non"| R
  M -->|"non"| A{"ADR ouvert dans l'arbre de la campagne ?"}
  A -->|"oui"| PASS(["passe"])
  A -->|"non"| R{"Règle de confirmation ?"}
  R -->|"oui"| ASK2(["ask"])
  R -->|"non"| PASS
```

Les refus de `main` (sortie générée, secret) viennent entre le contrôle du chemin et la règle `.git`, et ne changent pas.

### Quand un ADR est-il ouvert, et quand cesse-t-il de l'être ?

Type : stateDiagram · Portée : existant vérifié · Exigences : `garde-fous-d-agent` › Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire ; La documentation des garde-fous énumère ce qu'ils jugent

```mermaid
stateDiagram-v2
  [*] --> Protege
  Protege --> Confirme : écriture acceptée d'un manifeste approuvé qui le liste
  Confirme --> Protege : écriture acceptée d'un manifeste non approuvé ou qui ne le liste plus
  Confirme --> Protege : registre supprimé
  Confirme --> Confirme : arbre de travail supprimé
```

`Confirme` ne suffit pas à écrire : le manifeste de l'arbre est relu à chaque fois. Un arbre recréé avec un manifeste approuvé
retrouve donc l'accord, sans nouvelle demande.

## Décisions

- **D1.** [Proposition] Demander confirmation sur tout segment `.git`, dans le dépôt ou hors de lui, pas seulement sur le registre, et avant les règles que la campagne ou une création lèvent : la configuration et les hooks de Git méritent la même question, et l'agent n'a pas de raison courante d'y écrire par un outil d'édition. Écarté : refuser, ce qui bloquerait une réparation demandée par le propriétaire.
- **D2.** [Proposition] Refuser une édition au résultat incalculable. Une confirmation qui ne nomme pas les ADR ne vaut pas accord, et `post_edit.py` les inscrirait ensuite. La réécriture complète reste possible. Écarté : garder `ask` avec un avertissement.
- **D3.** [Proposition] Garder le registre et corriger la documentation. Écarté : l'effacer avec l'arbre, car aucun hook ne voit la suppression d'un arbre, et une campagne recrée ses arbres de rang.
- **D4.** [Proposition] Écrire en exigences les règles déjà en place, pour que leurs tests aient une source.
- **D5.** [Proposition] Refuser un chemin dont l'écriture n'est pas celle d'un fichier ordinaire du dépôt : l'agent n'a aucune raison d'écrire autrement. Écarté : demander confirmation, puisqu'un chemin ordinaire existe toujours.
- **D6.** [Proposition] Un fichier du dépôt que le hook situe garde sa règle quelle que soit l'écriture de son chemin, et une session démarrée dans un arbre lié juge aussi le dossier principal.

## Qualification des capacités

Qualifié pour les outils d'édition que `guard_paths.py` reçoit. Non suivis : shell, outils MCP, chemin que le hook ne situe pas.

## Risques et compromis

- [Une édition légitime d'un manifeste est refusée] → le motif donne la marche à suivre ; le cas suppose un texte introuvable, un fichier absent ou illisible. L'outil d'édition le refuserait sans doute aussi, ce qui n'est pas prouvé.
- [Une écriture légitime dans le dossier Git d'un autre dépôt demande confirmation] → le propriétaire répond une fois ; toute autre écriture hors du dépôt passe.
- [Le propriétaire oublie de supprimer un registre] → la page le dit, et le manifeste de l'arbre reste nécessaire.

## Vérification

`python scripts/quality/test_claude_hooks_worktree.py` sous Windows et Linux, puis les mutations du tableau ci-dessus et celles des
règles nouvelles.

### Résultat (2026-12-30, Windows)

- **Rouge.** Sur les hooks du commit `109de59e3`, les tests des règles nouvelles échouent, chacun faute de la règle attendue :
  `test_a_git_folder_or_file_asks_at_any_level_whatever_its_case`, `test_a_confirmed_name_under_a_git_folder_still_asks`,
  `test_a_git_folder_outside_the_repository_asks_too`, `test_a_session_started_in_a_tree_keeps_the_git_folder_of_the_main_folder`,
  `test_a_path_that_is_not_the_one_of_an_ordinary_file_is_denied`, `test_a_manifest_written_by_an_unusual_path_confirms_nothing`,
  `test_an_absolute_windows_path_is_judged_like_any_other` (Windows seulement),
  `test_an_edit_whose_result_cannot_be_read_is_denied`, `test_opening_a_decision_is_confirmed_once_with_its_name`,
  `test_a_session_started_in_a_tree_judges_the_files_of_the_main_folder_too`,
  `test_a_tree_outside_the_main_folder_is_judged_with_it` et les cinq tests de `SameFileTest` (Windows seulement). Les
  cas du groupe 2 passent, comme prévu.
- **Vert.** Sur une copie du dépôt qui porte la correction, les 59 tests de `test_claude_hooks_worktree.py` passent.
- **Mutations.** Sur cette copie, chaque mutation fait échouer au moins un test : celles de la tâche 1.7, les huit du tableau
  ci-dessus (l'édition multiple sous deux formes) et le témoin.
- **Linux.** Non joué sur le poste ; le job `invariants` y joue les deux auto-tests.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (paragraphe « Campagne FURY », tableau des hooks), dossier `garde-fous-d-agent` (ligne
« Persistance », vue des écritures, vue de composants et vue d'états ajoutées).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `garde-fous-d-agent` › Une écriture dans le dossier Git demande confirmation | Registre d'une campagne et configuration Git ; Fichier au nom voisin ; Dossier Git hors du dépôt de la session | D1, vue d'activité | 1.1, 1.2, 1.5, 1.6 | dans le même ordre : `test_a_git_folder_or_file_asks_at_any_level_whatever_its_case`, `test_a_confirmed_name_under_a_git_folder_still_asks` ; `test_a_name_that_only_starts_or_ends_like_the_git_folder_passes` ; `test_a_git_folder_outside_the_repository_asks_too`, `test_a_session_started_in_a_tree_keeps_the_git_folder_of_the_main_folder` (Windows) |
| `garde-fous-d-agent` › Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé | Chemin qui n'est pas celui d'un fichier ordinaire ; Chemin ordinaire ; Session démarrée dans un arbre de travail lié | D5, D6, vue d'activité | 1.5, 1.6 | dans le même ordre : `test_a_path_that_is_not_the_one_of_an_ordinary_file_is_denied`, `test_a_manifest_written_by_an_unusual_path_confirms_nothing` ; `test_an_ordinary_path_is_not_mistaken_for_another_one`, `test_an_absolute_windows_path_is_judged_like_any_other`, `SameFileTest.test_a_file_of_the_repository_keeps_its_rule` ; `test_a_session_started_in_a_tree_judges_the_files_of_the_main_folder_too`, `test_a_tree_outside_the_main_folder_is_judged_with_it` (Windows) |
| `garde-fous-d-agent` › Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire | ADR listé et confirmé | D4, vue d'états | — | `test_the_listed_decisions_pass_in_the_trees_of_the_campaign` (Windows) |
| même exigence | Fichier protégé qui n'est pas un ADR ; Accord absent du manifeste ou retiré ; Arbre au bon nom, au mauvais endroit ; Édition qui ouvre un ADR | D4, vue d'activité | 2.1, 2.2 | dans le même ordre : `test_anything_else_still_asks` ; `test_a_confirmed_decision_asks_again_without_the_plan_that_opens_it` ; `test_a_tree_of_the_right_name_elsewhere_opens_nothing` ; `test_every_form_of_edit_that_opens_a_decision_names_it` (Windows) |
| `garde-fous-d-agent` › Un manifeste de campagne dont le résultat n'est pas lisible est refusé | Texte à remplacer introuvable ou manifeste illisible ; Réécriture complète | D2, vue d'activité | 1.3, 1.4 | `test_an_edit_whose_result_cannot_be_read_is_denied` ; `test_an_unreadable_manifest_rewritten_in_full_is_judged_on_its_content` (Windows) |
| `garde-fous-d-agent` › La documentation des garde-fous énumère ce qu'ils jugent | Fin de l'accord d'une campagne | D3, vue d'états | 3.1 | paragraphe « Campagne FURY » de `docs/developer/ai-configuration.md`, relu le 2026-12-30 |
| même exigence | Enveloppe non documentée ; Limite non écrite | inchangé | — | `scripts/quality/test_guard_bash_hook.py`, tests existants (Windows) |

Tous ces tests sont dans `scripts/quality/test_claude_hooks_worktree.py`, sauf ceux de la dernière ligne.

## Questions ouvertes

Aucune.
