# Tasks

Écrire dans `.claude/hooks/` demande la confirmation du propriétaire. Toutes les exigences citées sont dans `garde-fous-d-agent`.

## 1. Dossier Git et manifeste illisible (AUD-SEC-27)

- [x] 1.1 Rouge : ajouter à `scripts/quality/test_claude_hooks_worktree.py` les cas de « Une écriture dans le dossier Git demande confirmation », dossier principal, arbre lié et dépôt imbriqué (`depot/.git/config`), casse différente, avec `.gitignore` et `.gitattributes` acceptés ; constater que les confirmations manquent
- [x] 1.2 Correction selon D1, par une règle jugée avant la campagne et `ASK_RULES`, dans `.claude/hooks/guard_paths.py` ; vérifier que 1.1 passe
- [x] 1.3 Rouge : ajouter les cas de « Un manifeste de campagne dont le résultat n'est pas lisible est refusé » et passer à `deny` la dernière assertion de `test_opening_a_decision_is_confirmed_once_with_its_name` ; constater leur échec
- [x] 1.4 Correction selon D2 dans `judge_campaign` de `.claude/hooks/guard_paths.py` ; vérifier que 1.3 passe
- [x] 1.5 Rouge : ajouter à l'auto-test les cas de « Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé », ceux d'un dossier Git hors du dépôt, d'un fichier du dépôt qui garde sa règle et d'une session démarrée dans un arbre lié, et l'édition d'un manifeste absent ; constater leur échec
- [x] 1.6 Correction selon D1 et D5 dans `_common.py`, `guard_paths.py` et `post_edit.py` de `.claude/hooks/` ; vérifier que 1.5 passe
- [x] 1.7 Preuve : sur copie, retirer la règle `.git`, la rendre sensible à la casse, la limiter à la racine de l'arbre, l'élargir à tout nom commençant par `.git`, remettre `ask` pour un manifeste illisible, retirer l'appel de `judge_campaign` depuis `main`, retirer ou affaiblir chaque règle de 1.6 ; vérifier que chaque mutation fait échouer l'auto-test

## 2. Règles de la campagne (AUD-TST-31, points 1 et 2)

- [x] 2.1 Ajouter à `CampaignTest` les cas manquants de « Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire » : document de `docs/project/history/` listé hors du dossier des ADR, manifeste supprimé, repassé à `false`, `approved` non booléen, ADR retiré de la liste ou autre campagne nommée après confirmation, arbre hors de `.claude/worktrees`, édition à remplacement global et édition multiple ; vérifier qu'ils passent sur le code en place, déjà correct
- [x] 2.2 Preuve : rejouer sur copie les huit mutations du design ; vérifier que chacune fait échouer un des cas ajoutés, et que le témoin (registre toujours vide) échoue encore

## 3. Documentation (AUD-DOC-16)

- [x] 3.1 Corriger selon D3 le paragraphe « Campagne FURY » de `docs/developer/ai-configuration.md` : fin de l'accord, règle `.git`, refus d'un manifeste illisible, chemin non situé non suivi ; compléter la ligne de `guard_paths.py` dans le tableau des hooks ; vérifier par `python scripts/quality/test_guard_bash_hook.py`
- [x] 3.2 Dans `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`, corriger la ligne « Persistance » et la ligne « États », compléter la vue des écritures, ajouter les vues de composants et d'états, leur nombre dans l'index et l'en-tête de relevé ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les noms des tests et le système de chaque exécution
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast` (la série complète est jouée sur la campagne intégrée) et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 4.3 Consigner le résultat dans design.md

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Le propriétaire supprime du dossier principal le registre `.git/fury/AUDIT-S31-S32.json`, si cette campagne est close.
- Les hooks s'exécutent depuis le dossier principal : la règle n'agit qu'une fois `main` mis à jour en local. Constater alors qu'une écriture sous `.git` demande confirmation.
- Suivi de l'audit : résultat écrit une fois en fin de campagne.

## Workflow follow-up

- Archiver avant de commencer `confirmer-toute-creation-de-tag`.
- Dans le commit d'archivage, ajouter les lignes des quatre exigences au dossier `garde-fous-d-agent` et vérifier que la spec garde sa section `## Documentation liée`.
