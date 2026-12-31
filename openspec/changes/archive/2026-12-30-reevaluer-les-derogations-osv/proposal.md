# Proposal

## Why

Les deux dérogations OSV du dépôt, `glob` et `undertow-core`, cessent d'agir le 2027-01-15 (**AUD-DEP-23**). `osv-scan` est un
contrôle exigé : à cette date, un avis encore signalé bloque toute pull request, quel que soit son contenu. Relues le
2026-12-28 dans les sources officielles, elles ne se traitent pas de la même façon : la première est devenue inutile, la
seconde reste nécessaire mais masque plus que son avis.

**À fusionner avant le 2027-01-14.** Aucune dépendance envers un autre changement ;
`signaler-une-derogation-osv-avant-son-echeance` vient après et traite la cause.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- La dérogation de `glob` 7.2.3 est retirée, verrou npm inchangé : l'avis GHSA-c6wh-w8c3-cv3g ne vise plus cette version.
- La dérogation d'`undertow-core` porte sur le seul avis GHSA-3x3v-w654-m28m au lieu de tous les avis de la version
  2.4.4.Final, jusqu'au 2027-04-15, avec sa raison exacte.
- `docs/developer/supply-chain.md` et les commentaires qui citent ces dérogations disent l'état réel.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : une exigence ajoutée, sur la portée d'une dérogation OSV

## Hors périmètre

- Prévenir avant une échéance et signaler une dérogation inutile : `signaler-une-derogation-osv-avant-son-echeance`.
- Monter `undertow-core`, les greffons Gradle ou scip-python : chacun est à sa dernière version publiée.
- Exclure `undertow-core` du classpath du build du plugin : le greffon IntelliJ Platform le déclare, l'effet n'est pas étudié.
- Les dérogations de la veille du catalogue (`scripts/quality/embedded-tools-advisory-waivers.json`), vides.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les trois fichiers `osv-scanner.toml` cessent d'agir le 2027-01-15 | [Existant vérifié] | `minos-intellij/osv-scanner.toml:14`, `minos-intellij/gradle/osv-scanner.toml:14`, `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/osv-scanner.toml:7` |
| GHSA-c6wh-w8c3-cv3g vise `glob` de 14.0.0 inclus à 14.0.6 exclu | [Existant vérifié] | API OSV, fiche modifiée le 2026-12-21, lue le 2026-12-28 |
| OSV signale encore `undertow-core` 2.4.4.Final, pour le seul GHSA-3x3v-w654-m28m | [Existant vérifié] | API OSV, 2026-12-28 |
| 2.4.4.Final est la dernière version publiée d'`undertow-core` | [Existant vérifié] | métadonnées Maven Central, 2026-12-28 |
| Échéance d'`undertow-core` au 2027-04-15 | [Décision] | propriétaire, 2026-12-28 |
| Déroger à un avis plutôt qu'à une version | [Proposition] | design, D2 |

## Impact

- **Modules du reactor** : aucun code ; un fichier de ressources non livré de `minos-provider-scip` est supprimé
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `osv-scan`, `check-workflow-pins.py`, `check-ci-wiring.py`, `check-current-docs.py`
- **Plateformes** : Windows et Linux, sans différence ; `osv-scan` tourne sous Ubuntu
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, dossier `audit-qualite-code`, `SUIVI.md` de l'audit

## Questions ouvertes

Aucune.
