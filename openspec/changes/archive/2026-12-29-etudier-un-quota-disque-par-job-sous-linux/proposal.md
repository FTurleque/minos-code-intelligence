# Proposal

## Why

La feuille de route garde l'idée d'un quota disque « imposé par le système », avec un « mécanisme portable à trouver » (DT-13, R-11). Cette formulation contredit ce qui est déjà établi : l'ADR-0041 a montré qu'aucun mécanisme n'est à la portée de MINOS sous Windows. Sous Linux, en revanche, une piste n'a pas été examinée. Une étude courte dira si elle tient, pour fermer DT-13 ou en réécrire l'objet.

## What Changes

Type : documentaire (étude). Partie touchée : « Confinement et exécution », en documentation seulement.

- Une note d'étude datée décrit les essais d'un quota par job, sans droit d'administrateur, sous Linux.
- DT-13, R-11 et la feuille de route sont réécrits d'après le résultat.
- Aucun code, aucun test du produit, aucune revendication `OS_ENFORCED`.

`skip_specs: true` : aucun comportement ne change, donc aucune exigence.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

Aucune.

## Hors périmètre

- Ouvrir l'indexation distante de code non fiable : elle reste fermée par SEC-0070.
- Windows, où l'ADR-0041 a écarté les trois mécanismes étudiés.
- Les quotas de projet XFS et ext4, déjà étudiés, qui demandent les droits d'administrateur.
- Remplacer le quota supervisé actuel, ou écrire un ADR.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La supervision du quota est une décision, pas un état d'attente | [Existant vérifié] | `docs/architecture/adr/SEC-0070-*.md`, § 5 |
| Le retour arrière exige un besoin confirmé et un ADR de remplacement | [Existant vérifié] | même ADR, « Réversibilité » |
| L'ADR-0041 écarte le `tmpfs` de bubblewrap, qui ne borne pas le nombre d'entrées | [Existant vérifié] | `docs/project/history/adr/0041-*.md`, § 3, ligne L1 |
| Un `tmpfs` monté avant bubblewrap, dans un espace de noms utilisateur, accepte les deux bornes | [Existant vérifié] pour un essai isolé | essai du 2026-12-28, détaillé au design |
| Aucun besoin d'indexer du code distant non fiable ; étude courte sous Linux, SEC-0070 inchangé | [Décision] | propriétaire, 2026-12-28 |
| La piste tient sur Ubuntu 24.04, la cible de qualification | [Question] | reste ouverte : l'étude se fait sous WSL2, sans la restriction AppArmor de la cible |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** : aucune.
- **ADR** : aucun nouveau, aucun remplacé. SEC-0070 inchangé.
- **Gates à rejouer** : gates documentaires de `run_gates.py`.
- **Plateformes** : étude sous Linux ; rien ne change sous Windows.
- **Documentation durable et diagrammes** : note sous `docs/project/research/`, `docs/architecture/risks/register.md`, `docs/project/governance/ROADMAP.md`.
- **Autres changements** : `reconcilier-l-etat-du-projet-et-le-registre-des-risques` écrit aussi dans le registre et la feuille de route ; passer avant lui, ou reprendre son texte : le second intégré rejoue les gates documentaires.

## Questions ouvertes

Aucune avant l'étude. Son résultat peut en ouvrir une seule : garder ou fermer DT-13.
