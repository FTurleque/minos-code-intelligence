## Why

MINOS ne cherche que dans ce qui porte un symbole. Une décision d'architecture, un guide ou un réglage reste introuvable,
même quand il répond mieux que le code. La seule trace d'un fichier de documentation est son nom, dans la structure du
projet ; `minos_source` refuse par contrat de le lire.

La feuille de route garde l'idée « chercher dans la documentation et la configuration, sur demande » (étude d'octobre 2026,
tâche U2-03). Deux risques l'ont retenue : mêler du texte libre au code dans les classements, et exposer un secret rangé
dans un fichier de configuration.

## What Changes

- Une recherche séparée, sur demande : outil MCP `minos_search_documents`, commande `minos ide document-search`, interface Java distincte. L'appelant choisit une portée, `documentation` ou `configuration`. Aucun résultat ne se mêle à une recherche de code.
- Une liste fermée de formats : Markdown pour la documentation ; YAML, JSON, TOML, XML et properties pour la configuration.
- Trois refus toujours actifs : fichiers ignorés par Git (règles imbriquées et locales comprises) ou par MINOS, noms de secrets, liens symboliques.
- Une recherche par mots, calculée à la demande depuis le disque, en mémoire bornée. Rien n'est écrit dans l'index, aucun texte n'est envoyé à un modèle.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : cinq exigences ajoutées (formats et portées, admission d'un fichier, noms de secrets, résultats situés, bornes).
- `surfaces-publiques` : une exigence ajoutée (l'outil et ses équivalents) ; une modifiée, « Le MCP ne lit que les fichiers connus du snapshot actif », qui précise que `minos_source` n'est pas élargi.

## Hors périmètre

- Une recherche sémantique dans ces fichiers : aucun vecteur, aucun `SemanticDocumentKind` nouveau, aucun changement de format d'index.
- Une portée commune au code et aux documents, ou un classement mêlé.
- Les autres formats : texte brut, AsciiDoc, reStructuredText, PDF, scripts, fichiers sans extension (`Dockerfile`).
- L'explorateur, le plugin IntelliJ et l'export NEXUS.
- La détection d'une valeur sensible dans un fichier au nom ordinaire : limite déclarée, pas une protection promise.
- Lire les règles Git imbriquées pendant l'indexation du code : `ProjectIgnoreRules` ne change pas.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Liste fermée de formats, moins les fichiers ignorés par Git et les noms de secrets, toujours refusés | [Décision] | propriétaire, 28 décembre 2026 |
| Les formats, les motifs de noms et la forme des portées | [Proposition] | réversible avant livraison |
| Un index sémantique ne contient que des documents tirés de symboles | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java` |
| MINOS ne lit que les règles d'exclusion de la racine | [Existant vérifié] | `minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java`, Javadoc de `load` |
| La recherche par mots suffit pour trouver une page | [Question] | non mesurée ici, faute de corpus annoté ; reste nommé dans la feuille de route |

## Impact

- **Modules du reactor** : `minos-engine` (port, règle d'admission), `minos-integration-git` (lecture des règles Git), `minos-application`, `minos-bootstrap` (assemblage), `minos-mcp`, `minos-cli`, `minos-api`, `minos-app` (tests).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : additif — un outil MCP de plus, une opération CLI, une interface Java. Rien de retiré ni renommé.
- **ADR** : aucun à écrire ; BE-0089 (sémantique facultative), ARCH-0016, ARCH-0017 et SEC-0083 (ouverture de confiance d'un dépôt) sont respectés.
- **Gates à rejouer** : `check-module-boundaries.py`, `check-remote-distributed-consistency.py`, `check-hosted-control-plane-consistency.py` (nombre d'outils), `check-current-docs.py`, `check-comment-language.py` ; scopes JaCoCo à étendre.
- **Plateformes** : Windows et Linux — mêmes règles ; casse des noms, jonctions et liens se testent sur les deux.
- **Documentation durable et diagrammes** : dossiers `recherche-semantique.md` et `surfaces-publiques.md`, `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/java-api.md`, `docs/developer/public-surfaces.md`, notes de version.
- **Ordre** : après `aligner-la-reference-publique-sur-le-catalogue`, dont le gate contrôle le nombre d'outils ; avant `choisir-les-outils-exposes-par-le-mcp`, qui découpe le catalogue. Aucune dépendance envers `mesurer-la-pertinence-sur-un-corpus-annote` ni `classer-les-resultats-hybrides-par-rang` ; ce dernier touche aussi `HybridSearchService`, le second intégré reprend le texte du premier. Le catalogue passe de 36 à 37 outils ; `minos_search_documents` n'entre pas dans le catalogue `core`.

## Questions ouvertes

Aucune.
