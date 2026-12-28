## Why

La recherche hybride additionne trois scores qui ne se comparent pas : `0.50 × sémantique + 0.35 × lexical + 0.15 × graphe`
(`minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:89-91`). Le plus gros poids va au
fournisseur de vecteurs, y compris à `local-hash`, que BE-0089 (point 5) interdit de présenter comme un modèle appris. Et le
signal lexical compte chaque mot de la requête à égalité, un mot rare comme un mot présent partout
(`LexicalCorpus.java:123-129`).

La mesure du 27 décembre 2026 (étape 9) montre l'effet : sur 200 noms de types, le rappel à 10 vaut 0,995 sans index
sémantique et 0,838 avec, à 64 dimensions. Activer l'index sémantique dégrade ces requêtes.

## What Changes

- Un second profil de classement, `rank-fusion` : il fusionne le rang structuré et le rang sémantique au lieu d'additionner des scores, et pondère les mots de la requête par leur rareté.
- Le profil actuel, nommé `linear`, reste disponible et garde son classement octet pour octet : c'est le retour arrière.
- L'opérateur choisit le profil par `MINOS_HYBRID_RANKING_PROFILE`. La réponse le nomme dans `rankingMode`.
- `rank-fusion` ne devient le profil par défaut que si la comparaison sur requêtes réservées est favorable avec chaque fournisseur de référence. Sinon, `linear` reste le défaut.
- Quand l'index sémantique change ou disparaît pendant la requête, la recherche hybride le déclare et répond par les signaux structurés, au lieu d'annoncer une sémantique disponible aux scores nuls (écart E2 du dossier de capacité).

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : six exigences ajoutées (fusion par rang, rareté, choix du profil, profil linéaire inchangé, condition de promotion, limitation reprise) ; deux modifiées, « La segmentation ne change pas le signal d'un texte sans identifiant composé » et « Un index modifié pendant une requête reste détecté » (scénario « Index stable »), dont l'égalité à l'octet est limitée au profil `linear`.
- `surfaces-publiques` : une exigence ajoutée (le profil servi est le même et visible sur chaque surface).
- `exploration-semantique` : une exigence ajoutée (l'explorateur décrit le score du profil servi).

## Hors périmètre

- La reprise de `lire-l-etendue-d-une-declaration`, qui suit ce changement.
- BM25 et la longueur des documents : comparés dans le banc, non livrés.
- Un classement choisi requête par requête, un reclassement par modèle, un nouveau modèle d'embedding.
- Un modèle injoignable pendant la requête (écart E5), qui reste une erreur.
- La recherche approchée des vecteurs (DT-06), inchangée : BE-0089, point 8.
- Les autres recherches (`minos_search_code`, `minos_semantic_search`), qui n'utilisent pas cette fusion.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Poids 0,50 / 0,35 / 0,15 avec index, 0,70 / 0,30 sans | [Existant vérifié] | `HybridSearchService.java:89-91` |
| Le signal lexical est la part des mots distincts présents, plus 0,25 pour la phrase entière | [Existant vérifié] | `LexicalCorpus.java:123-129` |
| Un index changé pendant la requête donne des scores sémantiques nuls, sans limitation | [Existant vérifié] | `HybridSearchService.java:185-194` ne lit pas `limitations()` ; écart E2 du dossier |
| Rappel de 0,995 sans index et 0,838 avec, à 64 dimensions | [Existant vérifié] | mesure du 27 décembre 2026, `openspec/changes/lire-l-etendue-d-une-declaration/design.md` |
| La fusion par rang fait mieux sur les deux jeux de cette mesure | [Proposition] | essai hors dépôt, une passe, poids choisis sur les requêtes qui les jugent : hypothèse à éprouver |
| Promotion : aucune catégorie dégradée face à l'état actuel, sur requêtes réservées | [Décision] | propriétaire, 28 décembre 2026 |

## Impact

- **Modules du reactor** : `minos-application` (classement, réglage), `minos-cli` (`hybrid status`), `minos-mcp` (description de l'outil), `minos-explorer` (texte du score), `minos-api` (test de contrat), `minos-bootstrap` et `minos-app` (tests, goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : additif — nouvelles valeurs de `rankingMode` et de `scoreKind` (explorateur), champ `rankingProfile` dans `minos hybrid status`. Si le profil est promu, l'ordre et les scores rendus changent sur toutes ; `score` et `minimumScore` restent entre 0 et 1 mais ne mesurent plus une ressemblance. Aucun champ retiré.
- **ADR** : BE-0089 à amender si le profil est promu (point 15, décision de classement). Aucun ADR nouveau.
- **Gates à rejouer** : `check-semantic-retrieval-consistency.py`, `check-retrieval-corpus.py`, `check-explorer-front.py`, `check-comment-language.py` ; scope JaCoCo `semantic-hybrid-retrieval`, à étendre aux classes nouvelles.
- **Plateformes** : Windows et Linux — identique. Runtime Docker : la variable passe par les fichiers compose qui passent déjà `MINOS_SEMANTIC_*`.
- **Documentation durable et diagrammes** : dossiers `recherche-semantique.md` et `exploration-semantique.md`, `docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/semantic-explorer.md`, `docs/user/docker-runtime.md`, notes de version.
- **Ordre** : `documenter-les-reglages-de-configuration` crée `docs/user/configuration.md` et un contrôle qui exige chaque réglage : s'il est livré avant, la variable s'y ajoute ici ; sinon, il la reprend. Après `mesurer-la-pertinence-sur-un-corpus-annote` ; avant la reprise de `lire-l-etendue-d-une-declaration`.

## Questions ouvertes

Aucune.
