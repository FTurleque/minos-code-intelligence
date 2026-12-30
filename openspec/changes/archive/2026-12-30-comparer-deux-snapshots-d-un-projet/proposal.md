# Proposition

## Why

La feuille de route garde l'idée « Comparer deux états du code » avec une condition de départ : « pouvoir lire un ancien index » (`docs/project/governance/ROADMAP.md`, « Idées de fonctionnalités »). [Existant vérifié] Cette condition tient presque : la rétention conserve déjà l'index actif et deux historiques sur les deux stockages, mais le port de lecture ne sert que l'actif. L'ancien état est payé en disque et reste illisible.

Pourquoi maintenant : le propriétaire a demandé, le 28 décembre 2026, de spécifier ce qui reste de la feuille de route, et a tranché le périmètre des états comparables.

## What Changes

Type : fonctionnel, additif. Parties touchées : Persistance et secrets, Intelligence de code, Surfaces et contrats.

- Le port de snapshot liste les snapshots conservés d'un projet et lit l'un d'eux par son identifiant, sur le stockage fichier et sur PostgreSQL.
- Une commande `minos compare <projet> [--from <snapshot>] [--limit <n>] [--format text|json]` compare un snapshot historique à l'actif ; sans `--from`, l'historique le plus récent.
- Le rapport donne les symboles ajoutés, retirés, changés de fichier et à signature changée, puis les fichiers ajoutés, modifiés et supprimés quand les deux empreintes existent.
- Un symbole seulement décalé de quelques lignes n'est pas une différence.
- Le rapport déclare ce qu'il ne peut pas dire : corps modifié, relations, symboles sans nom qualifié, doublons non appariés, indexeur différent.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `persistance-snapshots` : lecture des snapshots conservés (exigences ajoutées).
- `surfaces-publiques` : commande `minos compare` (exigences ajoutées).

## Hors périmètre

- Conserver davantage de snapshots, ou un snapshot nommé (par exemple celui d'une version) : [Décision] écarté par le propriétaire.
- Comparer deux branches ou deux commits Git, ou réindexer un état ancien.
- Comparer les relations (appels, usages) et le corps des symboles.
- Un outil MCP, une méthode de l'API Java publique, le plugin IntelliJ et le contrat NEXUS : la CLI suffit pour juger l'usage, et le catalogue MCP est déjà à 36 outils (AUD-ARC-21).
- Tout nouveau format de snapshot et toute migration PostgreSQL.

## Statut des informations

| Affirmation | Statut | Source |
|---|---|---|
| Seuls l'actif et les deux historiques déjà gardés sont comparables | Décision du propriétaire | 28 décembre 2026 |
| Deux historiques conservés, sur les deux stockages | Existant vérifié | `minos-engine/src/main/java/com/minos/storage/PersistentRetentionPolicy.java:9` |
| L'identifiant de symbole dépend de la ligne quand la signature manque | Existant vérifié, mesuré | design, « État vérifié au HEAD » |
| Clé de comparaison sans position | Proposition, essayée sur deux index réels | design, D2 |
| Commande CLI seule | Proposition | design, D3 |

## Impact

- **Modules** : `minos-engine` (port), `minos-storage` (deux implémentations), `minos-application` (service et rendu), `minos-cli` (commande), `minos-app` (golden).
- **Surfaces** : CLI, additive (ARCH-0016). API Java, MCP, IntelliJ et NEXUS inchangés.
- **ADR** : aucun nouveau. ARCH-0016, ARCH-0056 (vue de lecture neutre), ARCH-0064, DATA-0006 et DATA-0085 sont respectés sans amendement.
- **Coût d'inversion** : deux méthodes par défaut sur un port interne et une commande publique ; aucun format persisté.
- **Gates** : `check-module-boundaries.py`, `check-current-docs.py`, `product-facts.py --check`, `check-capability-dossiers.py`, puis `run_gates.py` complet.
- **Plateformes** : Windows et Linux, sans différence de comportement.
- **Documentation durable** : dossiers `persistance-snapshots.md` et `surfaces-publiques.md`, `docs/user/cli.md`, `docs/developer/indexing-and-storage.md`, notes de version, ligne de la feuille de route.

### Dépendances et ordre

- `lire-l-etendue-d-une-declaration` est suspendu ; s'il reprend et ajoute un format, la lecture passe par `KnowledgeSnapshotCodecs`, donc rien n'est à refaire ici.
- `actualiser-l-index-quand-les-fichiers-changent` consomme un historique à chaque mise à jour : trois mises à jour effacent l'état de référence. Aucune dépendance de code ; la limite est documentée ici.
- `rendre-la-sante-d-un-depot` touche aussi `MinosCli`, `MinosCliRunner`, `docs/user/cli.md` et `product-facts.md` : intégrer l'un après l'autre à la branche de campagne.
- Après `aligner-la-reference-publique-sur-le-catalogue`, qui réécrit l'aide et la référence des commandes.

## Questions ouvertes

Aucune qui change les specs. Les corpus non essayés (Python, C#, Go, Rust, C et C++) restent « non qualifiés », nommés comme reste après la fusion.
