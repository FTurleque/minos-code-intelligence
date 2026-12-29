## Why

AUD-TST-29 (audit du 27 décembre 2026). Quand `MINOS_HOME` est en lecture seule, MINOS demande au système le compte du
processus. Sous Windows, les tests de cette lecture choisissent leur attente selon le propriétaire des fichiers : si c'est
un groupe, n'importe quelle `IOException` suffit. Le runner Windows de la CI est élevé ; la lecture réussie du jeton n'y a
donc aucune preuve, et rien ne le signale. Une régression rendrait `minos_git_activity` inutilisable pour un compte
ordinaire, sans rougir la CI. Elle resterait fail-closed.

## What Changes

Type : tests, avec une méthode privée rendue visible de son package.

- Le refus d'un processus élevé est prouvé par sa cause, plus par la seule présence d'une erreur.
- La lecture du jeton est comparée à ce que le système en dit, élevé ou non.
- Le cas que le système courant ne peut pas jouer est compté comme sauté, au lieu d'être confondu avec un succès.
- La documentation dit ce que la CI ne prouve pas : la réponse complète d'un compte Windows non élevé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : trois scénarios ajoutés à « Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible ».

## Hors périmètre

- Répondre à un processus Windows élevé dont le répertoire est en lecture seule : refus conservé (écart E7 du dossier `analyse-git`).
- Créer un compte non élevé sur le runner de la CI.
- Le plancher de couverture de `ProcessAccount` : `borner-la-couverture-des-zones-de-decembre`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le runner Windows est élevé | [Existant vérifié] | job « Verify (windows-2022) » du run 52177955916, 27 décembre 2026 : `WindowsNonElevatedIndexingTest`, 2 tests, 1 sauté par sa condition d'élévation |
| Les tests du compte n'y sont ni sautés ni signalés | [Existant vérifié] | même job : `ProcessAccountTest` 7 joués, 0 sauté ; `MinosMcpWriteProtectedHomeTest` 7 joués, 0 sauté |
| La branche « propriétaire = groupe » y est prise | [Proposition] | déduit de l'élévation ; le journal ne le dit pas. À constater dans les jobs « Verify » de la PR |
| Pas de compte non élevé créé en CI | [Décision de conception] | design, D3 |

## Impact

- **Modules du reactor** : `minos-integration-git` (visibilité d'une méthode, tests), `minos-mcp` (tests).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/quality/check-test-platform-guards.py`, `scripts/quality/check-comment-language.py`, `scripts/docs/check-capability-dossiers.py`, `scripts/docs/check-current-docs.py`.
- **Plateformes** : Windows surtout ; sous Linux, le compte reste le propriétaire de `/proc/self`.
- **Documentation durable et diagrammes** : dossier `analyse-git.md` (écart E7, preuves), `docs/developer/testing.md`.
- **Ordre** : indépendant ; à intégrer avant `borner-la-couverture-des-zones-de-decembre`. Modifie `analyse-git` comme `prouver-les-bornes-et-le-masque-des-sorties`, mais une autre exigence.

## Questions ouvertes

Aucune.
