## Contexte

Constat AUD-TST-22 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Forme | Lecture actuelle (`scripts/quality/check-test-platform-guards.py`) |
|---|---|
| `assumeTrue(Files.isSymbolicLink(a))` | `decided_skips` écarte `isSymbolicLink` |
| `assumeTrue(Files.exists(a, NOFOLLOW_LINKS))` | non lue |
| `if (!linked) Assumptions.abort(…)` | `guarded_returns` ne lit que `return;` |
| `if (!linked) throw new TestAbortedException(…)` | idem |
| `if (linked == false) return;` | la négation exige `!` |
| `if (linked) { } else { return; }` | la branche `else` n'est pas lue |
| `@EnabledIf("canLinkHere")` | non lue |

## Décisions

### D1 — Étendre les deux lectures existantes

[Proposition] `decided_skips` applique le motif de présence aux `assume*` d'une méthode de test. `guarded_returns` accepte
toute issue qui saute ou passe (`SKIP_OR_PASS`), en instruction simple ou en bloc, et reconnaît `== false`, `false ==` et `else`.

### D2 — Déclarer `@EnabledIf` comme limite

[Proposition] L'annotation nomme une méthode par une chaîne : la suivre demanderait une résolution que le gate ne fait
pas. La limite est écrite dans la docstring et le dossier.

## Qualification des capacités

Le gate reste partiel et l'écrit : lecture lexicale, `@EnabledIf` et alias non suivis.

## Vérification

`python scripts/quality/check-test-platform-guards.py --self-test`, puis le gate sur le dépôt.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Un saut décidé par la présence d'un lien est refusé hors d'un catch | Présence du lien lue par une hypothèse | D1 | 1.1, 1.2 | `check-test-platform-guards.py --self-test` : cas « link presence assumed », « link presence assumed after a swallowed failure » (rouges avant la correction) |
| idem | Abandon hors du catch | D1 | 1.1, 1.2 | `check-test-platform-guards.py --self-test` : cas « abort outside the catch », « TestAbortedException outside the catch » (rouges avant la correction) |
| idem | Négation écrite autrement | D1 | 1.1, 1.2 | `check-test-platform-guards.py --self-test` : cas « flag compared with false », « return in the else branch » (rouges avant la correction) |
| idem | Formes acceptées | D1 | 1.1 | `check-test-platform-guards.py --self-test` : cas « link presence asserted », « shared helper alone », « unrelated flag compared with false in a helper » |
| idem | Dépôt réel | D1 | 1.2 | `python scripts/quality/check-test-platform-guards.py` : code 0, 989 fichiers lus, 2 exceptions déclarées inchangées |

Preuve complémentaire : les six formes, injectées une à une dans une copie des sources de test, passent avec le gate du
commit `19798319d` (code 0) et sont refusées par le gate modifié (code 1, fichier et ligne nommés).

## Questions ouvertes

Aucune.
