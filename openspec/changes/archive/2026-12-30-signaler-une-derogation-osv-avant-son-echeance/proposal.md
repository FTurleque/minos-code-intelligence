# Proposal

## Why

Une dérogation OSV a une échéance, mais rien ne la rappelle : la première personne à l'apprendre est l'auteur d'une pull
request bloquée par `osv-scan`, contrôle exigé (**AUD-DEP-23**). Rien ne dit non plus qu'une dérogation est devenue inutile :
l'avis de `minimatch` en novembre, puis celui de `glob` en décembre 2026, ont été restreints par leur source sans que le dépôt
le voie.

Dépend de `reevaluer-les-derogations-osv`, qui met les dérogations dans la forme que ce changement contrôle. Il n'est pas urgent.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- Un gate statique, `check-osv-waivers.py`, refuse à chaque pull request un `osv-scanner.toml` mal formé. Il ne juge pas la date.
- La veille hebdomadaire existante lance le même script en mode veille : elle échoue quand une dérogation arrive à échéance
  dans 21 jours ou moins, ou quand son avis ne vise plus rien.
- L'interrogation de l'API OSV, aujourd'hui interne à la veille du catalogue, est partagée par les deux scripts.
- Dans ce client partagé, toute réponse inexploitable (coupée, redirigée, trop grande, trop imbriquée) est un service illisible,
  code 2 : correctif qui vaut aussi pour la veille du catalogue.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : deux exigences ajoutées, sur la forme d'une dérogation OSV et sur son signalement

## Hors périmètre

- Renouveler ou retirer une dérogation : décision humaine, le script ne modifie aucun fichier.
- Faire échouer une pull request à l'approche d'une échéance : elle serait bloquée sans rapport avec son contenu.
- Les dérogations de la veille du catalogue (`scripts/quality/embedded-tools-advisory-waivers.json`), déjà contrôlées.
- Ouvrir une issue ou envoyer un message : le signal est le workflow rouge, comme pour la veille actuelle.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucun script ne lit un `osv-scanner.toml` | [Existant vérifié] | recherche d'`ignoreUntil`, `effectiveUntil` et `osv-scanner.toml` dans `scripts/` et `.github/`, commit `010973bbd` |
| La veille hebdomadaire ne lit que ses propres dérogations | [Existant vérifié] | `scripts/quality/check-embedded-tools-advisories.py:359-385` |
| L'avis de `minimatch` avait été restreint après la dérogation | [Existant vérifié] | commit `193f8edca` |
| Prévenir 21 jours avant l'échéance | [Proposition] | design, D3 ; aucune source ne fixe ce délai |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-embedded-tools-advisories.py --self-test`, `check-ci-wiring.py`, `check-workflow-pins.py`, `check-single-execution.py`
- **Plateformes** : Windows et Linux, gate Python (bibliothèque standard, `tomllib` depuis Python 3.11)
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `audit-qualite-code`

## Questions ouvertes

- [Question] non bloquante : le délai de 21 jours convient-il ? Recommandation : le garder ; une seule constante le porte.
