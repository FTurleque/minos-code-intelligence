# Design

**Profil :** court, documentation seule : aucun comportement exécutable ne change.

## Contexte

Relu au commit `010973bbd` : la page du plugin se termine par « Différence avec l'intégration MCP dans Copilot » (`docs/user/intellij-plugin.md:422`) ; le plugin ne dépend que de `com.intellij.modules.platform` (`minos-intellij/src/main/resources/META-INF/plugin.xml:12`) ; l'idée figure à `docs/project/governance/ROADMAP.md:295`.

Capacités du serveur d'IntelliJ IDEA, lues le 28 décembre 2026 dans sa documentation officielle :

| Capacité | Constat |
|---|---|
| Disponibilité | Intégré depuis 2025.2 ; plugin actif par défaut, serveur à activer dans les réglages |
| Outils | Activables un par un |
| Mode « Router-only », qui retire des outils de la liste directe | Présent dans la page courante, non vu dans celle de 2026.1 |
| Analyse | Informations sur un symbole, hiérarchie d'appels, problèmes d'un fichier, recherches |
| Effets | Renommage, commandes de terminal, configurations d'exécution, débogueur |
| Confirmation | Demandée pour une commande de terminal, sauf si le mode sans confirmation est activé |

Non vérifié : un outil dédié à tous les usages ou aux implémentations d'un symbole, car l'extrait lu était tronqué. La page ne doit rien en dire, ni en présence ni en absence, sans nouvelle lecture. Aucun essai réel n'a été fait.

## Décisions

- **D1.** [Décision] Pas de pont (propriétaire, 28 décembre 2026) : l'assistant peut déjà appeler les deux serveurs, et un pont ajouterait au plugin une dépendance envers l'analyse de l'IDE, contraire à l'esprit de ARCH-0027.
- **D2.** [Proposition] Une seule section, dans la page du plugin ; `mcp.md` y renvoie. Deux textes divergeraient.
- **D3.** [Proposition] Décrire des familles de capacités, pas la liste des outils de JetBrains, qui change à chaque version. La section date sa lecture et renvoie à la page officielle.
- **D4.** [Proposition] La section dit : MINOS lit un index conservé, sans IDE ouvert, en lecture seule, avec ses limites déclarées, et peut être périmé ; IntelliJ analyse le projet ouvert, exige l'IDE et peut modifier ou exécuter. Elle conseille de n'activer que les outils utiles et de laisser la confirmation des commandes.
- **D5.** [Proposition] L'étude d'octobre reste ; une note datée sous le lot U7 dit qu'il est retiré et pourquoi.

## Diagrammes

Non applicable : aucun composant, flux ni comportement ne change.

## Vérification

`python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check`, `python .claude/scripts/run_gates.py`, et relecture de chaque phrase sur IntelliJ face à la page officielle.

## Traçabilité

Aucune exigence : `skip_specs`. Correspondance avec la décision du propriétaire :

| Demande | Conception | Tâche | Preuve |
|---|---|---|---|
| Documenter l'usage côte à côte | D2 à D4 | 1.1 à 1.3 | Relecture face à la page officielle |
| Retirer l'idée de la feuille de route | D1, D5 | 2.1 | Recherche de « Pont avec l'IDE » |

## Questions ouvertes

Aucune.
