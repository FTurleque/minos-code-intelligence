# Proposition

## Why

La feuille de route garde l'idée « Pont avec l'IDE ouvert : profiter de l'analyse déjà faite par IntelliJ » (`docs/project/governance/ROADMAP.md`, « Idées de fonctionnalités » ; étude d'octobre 2026, lot U7). Depuis la version 2025.2, IntelliJ IDEA fournit son propre serveur MCP : un assistant peut déjà interroger l'IDE et MINOS côte à côte. [Décision] Le propriétaire a retiré l'idée le 28 décembre 2026 et demandé de documenter cet usage.

[Existant vérifié] `docs/user/intellij-plugin.md:422` compare le plugin MINOS et Copilot, mais aucune page utilisateur ne parle du serveur MCP d'IntelliJ. Le risque pour le lecteur est de confondre un serveur en lecture seule et un serveur qui peut modifier des fichiers et lancer des commandes.

## What Changes

Type : documentation seule. Partie touchée : Client IntelliJ.

- `docs/user/intellij-plugin.md` gagne une section sur l'usage de MINOS à côté du MCP d'IntelliJ : ce que chacun apporte, quand choisir l'un ou l'autre, ce que celui de l'IDE peut modifier.
- `docs/user/mcp.md` y renvoie en une phrase.
- L'idée « Pont avec l'IDE ouvert » quitte la feuille de route, avec sa raison dans l'étude d'origine.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

Aucune : ni comportement, ni contrat, ni exigence ne change (`skip_specs: true`).

## Hors périmètre

- Un pont entre MINOS et l'IDE, et toute dépendance du plugin envers les API d'analyse d'IntelliJ.
- La configuration automatique du serveur MCP d'IntelliJ par l'installeur ou par le plugin.
- Une comparaison de qualité ou de vitesse : rien n'a été mesuré.
- Les autres IDE de JetBrains, dont la documentation n'a pas été relue.
- La modification de ARCH-0027.

## Statut des informations

| Affirmation | Statut | Source |
|---|---|---|
| Idée retirée, usage documenté | Décision du propriétaire | 28 décembre 2026 |
| Serveur MCP intégré depuis 2025.2, à activer dans les réglages | Existant vérifié | documentation officielle, `https://www.jetbrains.com/help/idea/mcp-server.html`, lue le 28 décembre 2026 |
| Il peut modifier des fichiers et lancer des commandes | Existant vérifié pour les commandes ; modification de fichiers vue dans un résumé automatique | même page, « Supported tools », relue le 29 décembre 2026 (tableau du design) |
| Le plugin MINOS est un client du protocole CLI | Exigence | ARCH-0027 |

## Impact

- **Modules et surfaces** : aucun.
- **ADR** : aucun ; ARCH-0017 et ARCH-0027 sont inchangés.
- **Gates** : `check-current-docs.py`, `product-facts.py --check`, `run_gates.py --fast`, puis la série complète en fin de sprint.
- **Plateformes** : sans effet.
- **Documentation durable** : les deux pages utilisateur, la feuille de route et l'étude d'octobre. Le dossier de capacité `client-intellij.md` ne change pas.

### Dépendances et ordre

Aucun préalable. Plusieurs changements actifs retirent chacun leur ligne de `ROADMAP.md`, et `choisir-les-outils-exposes-par-le-mcp` écrit dans `docs/user/mcp.md` : intégrer l'un après l'autre et relire le tableau à chaque fois.

## Questions ouvertes

Aucune.
