# Design

**Profil :** court, documentation seule : aucun comportement exécutable ne change.

## Contexte

Relu au commit `010973bbd` : la page du plugin se termine par « Différence avec l'intégration MCP dans Copilot » (`docs/user/intellij-plugin.md:422`) ; le plugin ne dépend que de `com.intellij.modules.platform` (`minos-intellij/src/main/resources/META-INF/plugin.xml:12`) ; l'idée figure à `docs/project/governance/ROADMAP.md:295`.

Capacités du serveur d'IntelliJ IDEA, lues le 29 décembre 2026 dans sa documentation officielle, versions [2026.1](https://www.jetbrains.com/help/idea/2026.1/mcp-server.html) et [2026.3](https://www.jetbrains.com/help/idea/mcp-server.html). Le début des deux pages a été lu mot à mot, la fin par un résumé automatique ; la colonne « Lecture » dit d'où vient chaque constat.

| Capacité | Constat | Versions | Lecture |
|---|---|---|---|
| Disponibilité | Plugin intégré et actif par défaut ; serveur à activer dans les réglages : `Settings \| Tools \| MCP Server` en 2026.1, `Settings \| AI \| MCP Server` en 2026.3 | les deux | mot à mot |
| Outils | Activables un par un | les deux | mot à mot |
| Clients | Configuration automatique ou manuelle ; transports SSE, Stdio et HTTP Stream | les deux | mot à mot |
| Analyse | Problèmes d'un fichier, informations sur un symbole, modules et dépendances | les deux | mot à mot |
| Hiérarchie d'appels | `analyze_calls` | 2026.3 seulement | mot à mot |
| Recherches | Présentes | non précisées | résumé |
| Effets | Construction du projet, bases de données (dont exécution de SQL), débogueur | les deux | mot à mot |
| Effets | Création et modification de fichiers, renommage, commandes de terminal, configurations d'exécution | non précisées | résumé ; les deux derniers sont aussi cités, mot à mot, par le réglage « brave mode » |
| Confirmation | Le réglage « brave mode » lance commandes de terminal **et** configurations d'exécution sans confirmation | les deux | mot à mot |
| Mode « Router-only », configuration au niveau du projet ouvert, avertissement sur l'accès d'applications tierces aux projets ouverts | Présents | 2026.3 seulement | mot à mot |

Aucune des deux pages ne dit que l'IDE et le projet doivent être ouverts : la section écrit seulement que le serveur fait partie de l'IDE et porte sur les projets qui y sont ouverts.

Le serveur est intégré depuis 2025.2 : constat de la lecture du 28 décembre 2026, non revu le 29, donc absent de la section.

Non vérifié : un outil dédié à tous les usages ou aux implémentations d'un symbole, car la fin des pages n'a été lue que par un résumé. La page ne doit rien en dire, ni en présence ni en absence, sans nouvelle lecture. Aucun essai réel n'a été fait.

## Décisions

- **D1.** [Décision] Pas de pont (propriétaire, 28 décembre 2026) : l'assistant peut déjà appeler les deux serveurs, et un pont ajouterait au plugin une dépendance envers l'analyse de l'IDE, contraire à l'esprit de ARCH-0027.
- **D2.** [Proposition] Une seule section, dans la page du plugin ; `mcp.md` y renvoie. Deux textes divergeraient.
- **D3.** [Proposition] Décrire des familles de capacités, pas la liste des outils de JetBrains, qui change à chaque version. La section date sa lecture et renvoie à la page officielle.
- **D4.** [Proposition] La section dit : MINOS lit un index conservé, sans IDE ouvert, en lecture seule, avec ses limites déclarées, et peut être périmé ; le serveur d'IntelliJ fait partie de l'IDE, porte sur les projets qui y sont ouverts et peut modifier ou exécuter. Elle conseille de n'activer que les outils utiles et de laisser la confirmation des commandes et des configurations d'exécution.
- **D5.** [Proposition] L'étude d'octobre reste ; une note datée sous le lot U7 dit qu'il est retiré et pourquoi.

## Diagrammes

Non applicable : aucun composant, flux ni comportement ne change.

## Vérification

`python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check`, `python .claude/scripts/run_gates.py --fast`, et relecture de chaque phrase sur IntelliJ face au tableau ci-dessus. La série complète des gates est lancée en fin de sprint, sur le résultat intégré.

## Traçabilité

Aucune exigence : `skip_specs`. Correspondance avec la décision du propriétaire :

| Demande | Conception | Tâche | Preuve |
|---|---|---|---|
| Documenter l'usage côte à côte | D2 à D4 | 1.1 à 1.3 | Relecture face au tableau des capacités |
| Retirer l'idée de la feuille de route | D1, D5 | 2.1 | Recherche de « Pont avec l'IDE » |

## Questions ouvertes

Aucune.
