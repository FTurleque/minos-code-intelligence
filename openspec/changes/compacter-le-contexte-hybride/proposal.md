## Why

Le contexte hybride annonce un budget que sa réponse dépasse. `maxTokens` ne borne que le texte des documents, plus un
forfait de 32 tokens (`minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:27`) ; les
clés, scores, signaux et noms de champs, eux, ne sont pas comptés. Dans la référence
`minos-app/src/test/resources/characterization/mcp-all-tools.golden`, une réponse annonce 382 tokens utilisés pour un JSON
estimé à environ 1 700, avec des documents très courts, donc dans un cas défavorable.

L'assistant paie ces tokens. Et deux déclarations voisines du même fichier rendent deux fois les mêmes lignes.

## What Changes

- La vue actuelle garde tous ses champs et son budget. Elle gagne un compteur, `estimatedResponseTokens` : l'estimation de la réponse JSON entière.
- Une vue `compact` s'ajoute, sur demande : `view: "compact"` pour `minos_hybrid_context`, `--view compact` pour `minos ide hybrid-context`, une interface séparée dans l'API Java.
- La vue compacte retire ce qui explique le classement (clés, scores, signaux, requête recopiée), réunit les extraits du même fichier dont les lignes communes sont identiques, et borne **toute** la réponse par `maxTokens`.
- Elle n'est livrée que si la mesure montre au moins 20 % de tokens en moins et au plus 2 points de rappel perdus.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : quatre exigences ajoutées (contenu de la vue compacte, réunion d'extraits, budget de toute la réponse, condition de livraison).
- `surfaces-publiques` : deux exigences ajoutées (compteur de la réponse, vue compacte sur demande).

## Hors périmètre

- Changer le défaut ou le sens de `maxTokens` dans la vue actuelle.
- Le recouvrement entre un document `FILE` (liste de symboles) et un extrait du même fichier.
- L'export NEXUS, dont le contexte global appartient à NEXUS (BE-0089, point 18), et le plugin IntelliJ, qui affiche les signaux.
- Les vues compactes d'autres outils (`minos_symbol_context`, `minos_impact_v2`).
- Une compression, un résumé ou un tokenizer propre à un modèle : l'estimation reste celle de `TokenEstimator`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `usedTokens` compte les contenus et un forfait de 32 | [Existant vérifié] | `HybridContextBuilder.java:27`, `Selection#add` |
| Chaque élément porte clé, score, mode, signaux | [Existant vérifié] | `minos-application/src/main/java/com/minos/output/SemanticAnalysisResultRenderer.java:61-84` |
| Au moins 20 % de tokens en moins, au plus 2 points de rappel perdus | [Décision] | propriétaire, 28 décembre 2026 |
| `maxTokens` inchangé dans la vue actuelle, avec un compteur de la réponse complète | [Proposition] | retenue par le coordinateur, réversible ; pas une décision du propriétaire |
| Le gain sur des requêtes réelles | [Question] | mesuré par la tâche 4.3 |

## Impact

- **Modules du reactor** : `minos-application`, `minos-cli`, `minos-mcp`, `minos-api` ; `minos-bootstrap` et `minos-app` (banc, goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : additif — un champ de plus dans la vue actuelle du MCP et de la CLI, un argument facultatif, une interface Java nouvelle. Aucun DTO existant ne change.
- **ADR** : aucun. ARCH-0016 (additif) et BE-0089, point 16 (contexte borné avant retour), sont respectés.
- **Gates à rejouer** : `check-semantic-retrieval-consistency.py`, `check-retrieval-corpus.py`, `check-current-docs.py` ; scopes JaCoCo `semantic-hybrid-retrieval` et `advanced-public-api`, à étendre.
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : dossiers `recherche-semantique.md` et `surfaces-publiques.md`, `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/java-api.md`, `docs/developer/public-surfaces.md`, notes de version.
- **Ordre** : `mesurer-la-pertinence-sur-un-corpus-annote` avant la mesure (groupe 4). Indépendant de `classer-les-resultats-hybrides-par-rang` ; si les deux avancent, mesurer sur le profil de classement par défaut du moment. `choisir-les-outils-exposes-par-le-mcp` découpe le catalogue MCP : le second arrivé se rebase.

## Questions ouvertes

Aucune.
