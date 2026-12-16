## Contexte

Changement d'auto-tests Python seuls ; aucune règle de garde, aucun module Java. Les trois gardes et leurs
auto-tests sont déjà exécutés par le job `invariants`.

## État vérifié au HEAD

[Existant vérifié] au commit `48c3a4484` (`origin/main`). Mutants rejoués un à un sur une copie obtenue par
`git archive HEAD`.

| Mutant | Cible | Résultat des auto-tests actuels |
|---|---|---|
| J1 : lignes ignorées pour le plancher d'une classe | `scripts/quality/check-jacoco.py:672` | survit (30 scénarios) |
| J2 : plancher de lignes lu dans celui des branches | `scripts/quality/check-jacoco.py:670` | survit |
| J3 (témoin) : branches ignorées | `scripts/quality/check-jacoco.py:672` | tué par le scénario `scripts/quality/jacoco_gate_self_test.py:232` |
| M04 : `project_*` cherché sur le chemin entier | `scripts/quality/check-agent-memory.py:99` | survit (20 tests) |
| M06 : ancre `\A` retirée de l'en-tête | `scripts/quality/check-agent-memory.py:44` | survit : mutant équivalent |
| M08 : clé écrite deux fois acceptée | `scripts/quality/check-agent-memory.py:69` | survit |
| M09 : clé de premier niveau inattendue acceptée | `scripts/quality/check-agent-memory.py:71` | survit |
| M22 : guillemets non retirés | `scripts/quality/check-agent-memory.py:73` | survit |
| M23 : toute clé indentée lue comme `metadata.*` | `scripts/quality/check-agent-memory.py:66` | survit |
| G03 : valeur entre apostrophes non lue | `.claude/hooks/guard_bash.py:66` | survit (85 tests) |
| G04 : antislash ou backtick de tête non lu | `.claude/hooks/guard_bash.py:66` | survit |
| G06 : accolade hors des fins de valeur | `.claude/hooks/guard_bash.py:66` | survit |
| G13 : antislash hors des fins de valeur | `.claude/hooks/guard_bash.py:66` | survit |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| M06 ne peut pas être tué : la lecture se fait par `match`, ancrée par elle-même | action d'AUD-TST-21 | `check-agent-memory.py:55` | D2 : garder le cas « texte avant l'en-tête », sans le compter comme preuve contre M06 |
| L'ordre « `reference` puis `project` » ne tue pas M08 : le type reste refusé | action | rejeu | D2 : ordre `project` puis `reference` |
| Le cas « deux types » existant ne tue pas M09 | `test_check_agent_memory.py` | rejeu | D2 : `type: project` de premier niveau avec `metadata.type` valide |
| Le miroir « branches seules » existe déjà au gate de couverture | action | `jacoco_gate_self_test.py:232` | D1 : ajouter seulement le cas des lignes |

## Décisions

### D1 — Un cas « lignes seules » qui nomme la classe

[Proposition] Plancher de la classe : lignes 0,80, branches 0,50 ; mesure : lignes 0,60, branches 0,90 ; seuils
du scope atteints. Le plancher de lignes plus haut que celui des branches tue J2, l'échec sur les lignes seules
tue J1. `run()` rend aussi les messages d'échec pour que ce cas et le scénario 24 (branches seules) vérifient le nom de la classe.

### D2 — Cas de mémoire qui séparent chaque mutant

[Proposition] Six cas (design des scénarios), chacun vérifié contre son mutant : M04, M08, M09, M22 et M23
changent de verdict. Le cas « texte avant l'en-tête » fixe le comportement sans viser M06.

### D3 — Quatre lignes dans les tables du hook

[Proposition] `=0}` et `=0\;x` dans les commandes qui désactivent la signature, `=\false` dans les valeurs
illisibles, `='yes'` dans les valeurs conservées. Comparées au garde d'origine et aux quatre mutants : `=0}` tue
G06, `=0\;x` tue G13, `=\false` tue G04, `='yes'` tue G03.

## Qualification des capacités

Sans changement : les deux capacités gagnent des preuves. La ligne « La mémoire d'agent… » du dossier reste
« partielle » (la véracité d'une leçon relève de la revue).

## Vérification

`python scripts/quality/check-jacoco.py --self-test`, `test_check_agent_memory.py`,
`test_guard_bash_hook.py` (plus de quatre minutes sur le poste), puis rejeu des mutants du tableau : tous tués,
M06 excepté.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Le gate de couverture applique les deux planchers d'une classe | Lignes sous le plancher, branches au-dessus | D1 | 1.1 | scénario 31 `class-lines` de `jacoco_gate_self_test.py` ; J1 et J2 tués |
| idem | Branches sous le plancher, lignes au-dessus | D1 | 1.1 | scénario 24, nom de la classe vérifié |
| garde-fous-d-agent › La mémoire d'agent versionnée ne porte que des leçons durables | Type écrit ailleurs ou deux fois | D2 | 2.1 | `scripts/quality/test_check_agent_memory.py` : `test_a_type_written_elsewhere_or_twice_is_refused` ; M08, M09 et M23 tués |
| idem | Nom refusé dans un sous-dossier et type entre guillemets | D2 | 2.1 | `scripts/quality/test_check_agent_memory.py` : `test_a_file_named_after_a_project_in_a_sub_folder_is_refused`, `test_a_quoted_type_is_accepted` ; M04 et M22 tués |
| idem | Texte avant l'en-tête | D2 | 2.1 | `scripts/quality/test_check_agent_memory.py` : `test_text_before_the_header_is_refused` |
| garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée | Valeur délimitée par une accolade, un antislash ou une apostrophe | D3 | 3.1 | tables `SIGNING_TURNED_OFF`, `SIGNING_UNREADABLE` et `SIGNING_KEPT` de `test_guard_bash_hook.py`, en Bash, en PowerShell et en CRLF ; G03, G04, G06 et G13 tués |

Les scénarios repris sans changement gardent leurs preuves du dossier. Mutants rejoués sur une copie de `scripts/`,
`.claude/` et `.github/`, chacun tué par le cas de sa ligne ; M06 est équivalent. Preuve manquante : les auto-tests
sous Linux, rejoués par la CI.

## Questions ouvertes

Aucune.
