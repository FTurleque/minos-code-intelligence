# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage, design réduit. Aucun module du reactor n'est touché : la direction des dépendances (ARCH-0068) est sans objet.

## État vérifié au HEAD

Commit `062da0d9` (`origin/main`).

| Fait | Preuve |
|---|---|
| `BLANKS` admet un saut de ligne sauf devant `\d[.)]\s` | `scripts/quality/check-toolchain-baseline.py:707` |
| Ce contrôle suit l'indentation et précède les `>` d'une citation | même ligne |
| Un majeur fait un ou deux chiffres | `scripts/quality/check-toolchain-baseline.py:716` |
| « Temurin » puis « 25. » seul sur la ligne suivante est un majeur en fin de phrase, déjà éprouvé | `scripts/quality/test_check_toolchain_baseline.py`, `test_a_major_on_the_next_line_is_read_and_named_by_its_own_line` |

## Décisions

**D1 — Le numéro de liste est reconnu juste après le saut de ligne.** [Décision] Placé avant l'indentation et les `>`, le contrôle ne peut pas être contourné par un retour arrière qui laisserait une espace de l'indentation au motif suivant. Il couvre la citation et l'énumération (« Temurin 21, » puis « 12. … »).

**D2 — À deux chiffres, un texte doit suivre sur la ligne.** [Décision] « 25. » seul termine une phrase et reste lu ; « 25. Construire » est un numéro de liste. Alternative écartée : l'exclusion simple `\d{1,2}[.)]\s`, qui cesse de lire « Temurin / 25. » en fin de paragraphe et fait échouer un cas existant.

**D3 — La contrepartie est déclarée.** [Décision] « Une base Temurin / 25. Puis… » ressemble à un numéro de liste et n'est plus lu ; à l'inverse, un élément de liste vide (« 12. » seul) ou mis en gras reste lu et se reformule. Alternative écartée : exiger que la ligne précédente soit un élément de liste ; les exemples du constat (« Liste des paquets Temurin / 12. élément ») resteraient refusés.

## Vérification

`python scripts/quality/test_check_toolchain_baseline.py`, `python scripts/quality/check-toolchain-baseline.py`, `python .claude/scripts/run_gates.py --fast`, `openspec validate --all --strict`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| socle-d-execution › Le numéro de Temurin écrit dans la documentation courante est celui de la baseline | Numéro de l'élément suivant d'une liste | D1, D2 | 1.1, 1.2 | `test_the_number_of_the_next_list_item_is_not_read`, `test_the_number_of_the_next_list_item_is_not_the_end_of_an_enumeration` |
| idem | Majeur en fin de phrase à la ligne suivante | D2 | 1.1, 1.2 | `test_a_major_that_ends_a_sentence_on_the_next_line_is_read`, `test_a_wrapped_major_followed_by_a_sentence_is_a_declared_limit` |
| idem | autres scénarios, inchangés | — | 1.2 | classe `TemurinMentionTest` |

## Questions ouvertes

Aucune.
