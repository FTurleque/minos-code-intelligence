# Design

**Profil :** court, aucun comportement exécutable ne change.

## Contexte

Constat AUD-QUA-31 de l'audit `docs/project/audits/2026-11-15/`. Le tableau d'un sprint est écrit pendant la campagne,
avant sa pull request : au moment où il est commité, la CI et la fusion n'ont pas eu lieu. [Existant vérifié] au commit
`13af5ebb1` : `.claude/rules/documentation.md:31` interdit de l'éditer à la main, sans nommer son générateur.

## Décisions

- **D1.** [Décision] Expliquer les tableaux dans une page voisine, valable aussi pour les campagnes suivantes. Écarté : les régénérer après la fusion, ce qui demande une pull request de plus par sprint ; ne plus les versionner, ce que la préparation d'une campagne FURY exige.
- **D2.** [Décision] Le suivi d'audit (`SUIVI.md` du dossier d'audit) fait foi pour la fusion et l'archivage. La page renvoie à l'index des audits, pas à un audit daté, pour ne pas périmer.

## Diagrammes

Non applicable : profil court, une page de texte.

## Vérification

`python scripts/docs/check-archived-change-links.py`, `python scripts/docs/check-current-docs.py`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › La page des sprints dit ce que vaut un tableau généré | Page présente et reliée, Renvoi cassé | D1, D2 | 1.1, 1.2 | à écrire |

## Questions ouvertes

Aucune.
