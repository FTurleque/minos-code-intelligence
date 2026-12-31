# Design

**Profil :** complet, un hook change de décision.

## Contexte

Constat AUD-SEC-28 de l'audit `docs/project/audits/2026-11-15/`, relevé le 2026-12-27. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd` ; essais du 2026-12-28 sous Windows.

| Fait | Preuve |
|---|---|
| Six motifs `ask` pour `git tag`, en `Bash(...)` seulement | `.claude/settings.json:51-56` |
| Le garde ne connaît pour `tag` que `--delete` et `--force`, et ne juge que les tags `vX.Y.Z` | `.claude/hooks/guard_bash.py`, `JUDGED_LONG_OPTIONS` et `check_git` |
| Une confirmation est retenue, un refus de la même commande l'emporte | `garde-fous-d-agent` › Un refus l'emporte sur une demande de confirmation ; `.claude/hooks/guard_bash.py`, `confirm` |
| La création d'un tag annoté est attendue comme acceptée | `scripts/quality/test_guard_bash_hook.py:222` |
| Une lecture est employée par un skill du dépôt | `.claude/skills/minos-release-promotion/SKILL.md:25` (`git tag -l`) |

Avec git 2.51 : en présence de `-l`, `-n`, `--contains`, `--no-contains`, `--merged`, `--no-merged` ou `--points-at`, un nom est un
motif, et une option de création ou de suppression ajoutée est une erreur de git. Sans elles, un nom crée le tag, même après
`--sort`, `--format`, `--column`, `--color`, `-i` ou `--omit-empty`.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| `--sort` donné pour une lecture par le constat | action d'AUD-SEC-28 | essai de git 2.51 | D1 : lecture seulement sans nom |
| Tag à la demande, mais création acceptée par l'auto-test | `docs/developer/ai-configuration.md`, « Principes » | `scripts/quality/test_guard_bash_hook.py:222` | tâche 1.1 |
| Un déplacement par options courtes groupées n'est pas refusé | `docs/developer/ai-configuration.md`, tableau des hooks | `check_git` compare `-f` au mot entier | demandera confirmation ; refus hors périmètre |

## Exigences couvertes

`garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation : D1, D2, D3.

## Objectifs et non-objectifs

Objectif : décrire l'intention, pas une liste de formes à confirmer. Non-objectif : suivre un tag créé sans `git tag`.

## Responsabilités et frontières des composants

La règle vit dans `guard_bash.py`, branche `tag` de `check_git`, après le refus existant. `_shell.py` ne change pas : il découpe
déjà les deux shells et retire les enveloppes.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, observabilité, performance : non applicables, chaque commande est jugée seule
et rien n'est écrit.

## Contrats d'interface

Contrat des hooks de Claude Code, inchangé : `permissionDecision` vaut `ask` ou `deny`, avec un motif. Le motif de la confirmation dit
que la commande crée, déplace ou supprime un tag, ou que le garde ne peut pas la lire.

| Catégorie | Options |
|---|---|
| Mode liste ou vérification : un nom est sans effet | `-l`, `--list`, `-n[<nombre>]`, `--contains`, `--no-contains`, `--merged`, `--no-merged`, `--points-at`, `-v`, `--verify` |
| Présentation : lecture seulement sans nom | `--sort`, `--format` (valeur attachée ou séparée), `--column`, `--color`, `-i`, `--ignore-case`, `--omit-empty` |
| Toute autre option | confirmation |

## Sécurité et isolation

Une forme oubliée demande confirmation au lieu de passer. Défense en profondeur, non une barrière : le garde lit la commande écrite.

## Erreurs et reprise

Si le hook ne rend aucune décision, les motifs des réglages restent le seul filet.

## Compatibilité, migration et retour arrière

Une commande de création qui passait en mode automatique demandera confirmation. Retour arrière : annuler le commit.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui juge une commande `git tag` ? | Qualité et gouvernance | `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation | aucune : la vue de composants du dossier `garde-fous-d-agent` montre déjà ces éléments |
| Activité ou décision | flowchart (activité) | Quelle décision pour une commande `git tag` ? | Qualité et gouvernance | même exigence | dossier `garde-fous-d-agent`, vue des commandes : cas ajouté |
| Séquence nominale et refus | — | Non applicable : un hook, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, format ni module | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système nouveau | — | — | — |

### Qui juge une commande git tag ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation

```mermaid
flowchart LR
  agent(["Agent, outil Bash ou PowerShell"])
  subgraph gouv["Qualité et gouvernance (.claude)"]
    set["settings.json : six motifs Bash"]
    gb["guard_bash.py : check_git"]
    sh["_shell.py : découpe des deux shells"]
  end
  user(["Utilisateur"])
  agent -->|"Bash seulement"| set
  agent -->|"PreToolUse"| gb
  gb --> sh
  set -->|"formes reconnues"| user
  gb -.->|"tout sauf une lecture (cible)"| user
```

Le garde devient la règle ; les motifs des réglages restent un second filet pour Bash.

### Quelle décision pour une commande git tag ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation

```mermaid
flowchart TD
  T(["git tag, redirections retirées"]) --> R{"Suppression ou déplacement d'un tag vX.Y.Z ?"}
  R -->|"oui"| DENY(["deny"])
  R -->|"non"| O{"Toutes les options sont des options de lecture reconnues ?"}
  O -->|"non"| ASK(["ask"])
  O -->|"oui"| M{"Mode liste ou vérification ?"}
  M -->|"oui"| PASS(["passe"])
  M -->|"non"| N{"Un nom, une variable ou une substitution ?"}
  N -->|"oui"| ASK
  N -->|"non"| PASS
```

La valeur séparée de `--sort` et de `--format` n'est pas un nom. Un mot illisible compte comme un nom.

## Décisions

- **D1.** [Proposition] Énumérer les lectures et confirmer tout le reste. Écartés : rétablir `Bash(git tag*)`, qui arrêterait de nouveau les lectures ; allonger la liste des créations, qui laisserait passer la forme suivante.
- **D2.** [Proposition] Reconnaître les options à l'identique, formes courtes groupées de `-l`, `-i` et `-n` comprises. Une abréviation non reconnue (`--lis`) demande confirmation : question de trop, jamais création manquée.
- **D3.** [Proposition] Garder les six motifs des réglages : ils servent si le hook échoue. Écarté : les retirer, ce qui laisserait un seul contrôle.

## Qualification des capacités

Qualifié pour les commandes que le garde suit déjà ; les écritures non suivies restent celles que la page énumère, avec
`git update-ref` et `git fetch --tags` en plus.

## Risques et compromis

- [Une option de lecture d'une future version de git demande confirmation] → l'ajouter à la table ; aucun travail perdu.

## Vérification

`python scripts/quality/test_guard_bash_hook.py`, dont les commandes ajoutées sont jouées en Bash et en PowerShell, sous Windows et Linux.

### Résultat (2026-12-30, Windows)

- **Rouge.** Sur le hook du commit `9f43d5199`, 61 commandes à confirmer passent, en Bash comme en PowerShell ; les lectures
  passent et les refus d'un tag `vX.Y.Z` tiennent déjà.
- **Vert.** Sur une copie du dépôt qui porte la correction, tout `test_guard_bash_hook.py` passe, rejeu en CRLF compris.
- **Mutations.** Sur cette copie, chacune des 26 mutations fait échouer le test : les six de la tâche 1.3, sept autres sur la
  lecture des mots et chaque option de lecture retirée tour à tour.
- **Précision de D1.** Un mot illisible ne passe qu'après un mode liste : avant lui, il peut tenir une option qui prend ce mode
  pour valeur. Les accolades et les motifs (`*`, `?`, `[`) comptent comme illisibles.
- **Linux.** Non joué sur le poste ; le job `invariants` y joue l'auto-test.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (tableau des hooks, « Ce que `guard_bash.py` juge », « Non suivis », tableau des règles sans
équivalent PowerShell), dossier `garde-fous-d-agent`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation | Création, déplacement ou suppression ; Option de présentation suivie d'un nom ; Commande que le garde ne lit pas | D1, D2, vue d'activité | 1.1, 1.2 | `test_a_tag_command_that_is_not_a_read_asks_for_confirmation`, cas `TAG_WRITES` ; `TAG_PRESENTATIONS` et `TAG_HIDDEN_NAMES` ; `TAG_UNREADABLE` (Windows, sur copie corrigée) |
| même exigence | Lecture | D1, vue d'activité | 1.1, 1.2 | même test, cas `TAG_READS` et `TAG_PRESENTATIONS` (Windows) |
| même exigence | Tag de release | vue d'activité | 1.1 | même test, cas `TAG_REFUSED` ; `GIT_ABBREVIATIONS_REFUSED`, cas existant (Windows) |

Ce test est dans `scripts/quality/test_guard_bash_hook.py`, joué par les classes des deux shells.

## Questions ouvertes

Aucune.
