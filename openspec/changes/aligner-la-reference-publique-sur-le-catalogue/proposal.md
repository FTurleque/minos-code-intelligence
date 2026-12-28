# Proposal

## Why

AUD-DOC-08 et AUD-DOC-09 (relevé du 27/12/2026) : la référence publique ne dit pas tout ce que le produit accepte, et
donne des nombres périmés. `minos --help` n'annonce ni `mcp` ni `semantic projection`, pourtant acceptées. Le guide de la CLI
omet trois commandes et huit opérations `ide`. Trois pages annoncent 16, 23 et 26 outils MCP pour 36 réels, et le guide des
surfaces ignore le code de sortie 3. Le test censé garder l'aide cherche une sous-chaîne : il ne voit pas ces trous.

## What Changes

Type : fonctionnel (texte d'aide, additif), outillage et documentaire. Parties touchées : surfaces et contrats, qualité et
gouvernance, documentation.

- L'aide générale gagne une ligne `mcp` et une ligne `semantic projection`. Aucune commande ne change de comportement.
- Un test Java exige une ligne par commande acceptée, au nom exact.
- `product-facts.py` compare aux sources le guide de la CLI, les nombres d'outils MCP et les codes de sortie documentés.
- Les pages sont corrigées ; les trois nombres périmés sont retirés plutôt que mis à jour.

## Capabilities

### New Capabilities

Non applicable : l'aide relève de `surfaces-publiques`, le contrôle des documents de `controles-de-fusion`.

### Modified Capabilities

- `surfaces-publiques` : exigence ajoutée « L'aide générale nomme chaque commande publique acceptée ».
- `controles-de-fusion` : trois exigences ajoutées, « Le guide de la CLI nomme chaque commande du catalogue et chaque
  opération ide », « Un nombre d'outils MCP écrit dans un document courant est celui du catalogue » et « Le guide des
  surfaces donne les codes de sortie de la CLI ».

## Hors périmètre

- L'aide propre à chaque commande, la justesse des descriptions, les options citées dans les guides.
- La commande interne du worker WSL2, qui reste absente de l'aide : ce n'est pas une surface publique.
- Les nombres d'outils des plans datés (`docs/project/roadmap/`), de l'historique et des notes de version publiées.
- Le diagramme des cas d'usage de `docs/developer/public-surfaces.md` : `clore-le-chantier-stockage-et-frontieres`, qui
  laisse à ce changement les nombres d'outils et les codes de sortie. Le second fusionné se rebase.
- Le nombre d'outils exposés par défaut : `choisir-les-outils-exposes-par-le-mcp`.

Ordre : indépendant. Les changements actifs qui ajoutent une commande (`comparer-deux-snapshots-d-un-projet`,
`rendre-la-sante-d-un-depot`) devront ajouter leur ligne d'aide et leur passage dans `docs/user/cli.md` : c'est l'effet
voulu.

Notes de version : `annoncer-les-commandes-livrees-depuis-la-derniere-release` ajoute un gate qui exige une ligne de note par
entrée nouvelle du catalogue. Ce changement écrit lui-même celle de ses deux lignes d'aide, dans la PR qui les ajoute. S'il
fusionne le premier, l'autre la trouve et la garde dans son rapprochement ; s'il fusionne le second, le gate l'exige déjà.

`product-facts.py` et `test_product_facts.py` sont aussi modifiés par ce même changement, par
`presenter-la-derniere-release-dans-les-pages-d-accueil` (repères de la 1.0.1 retirés) et par
`documenter-les-reglages-de-configuration` (relevé des réglages). Fonctions distinctes : fusionner l'un après l'autre, le
suivant se rebase et rejoue l'auto-test.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `mcp` et `semantic projection` sont acceptées et absentes de l'aide | [Existant vérifié] | `minos-cli/src/main/java/com/minos/cli/MinosCli.java:58-114`, `MinosCliRunner.java:100-103`, `MinosLauncher.java:113` |
| Le test actuel cherche une sous-chaîne | [Existant vérifié] | `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java:108-112` |
| Le catalogue compte 36 outils | [Existant vérifié] | `docs/developer/generated/product-facts.md`, généré depuis `MinosMcpTools` |
| Une ligne ajoutée à l'aide est additive | [Décision] | ARCH-0016 |
| `mcp` entre dans l'aide générale | [Proposition] retenue, réversible | design D1 |

## Impact

- **Modules du reactor** : `minos-cli`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, additif (deux lignes d'aide). Les autres surfaces
  n'ont pas d'aide générale : aucune modification.
- **ADR** : aucun à écrire ; ARCH-0016 respecté.
- **Gates à rejouer** : `product-facts.py --check`, `test_product_facts.py`, `check-current-docs.py`,
  `check-comment-language.py`, `check-capability-dossiers.py` ; aucun scope JaCoCo modifié.
- **Plateformes** : Windows et Linux, sans différence.
- **Documentation durable et diagrammes** : `docs/user/cli.md`, `docs/user/release-notes/unreleased.md`,
  `docs/developer/` (`architecture.md`, `semantic-hybrid-intelligence.md`, `runtime-dynamic-intelligence.md`,
  `public-surfaces.md`, `quality-gates.md`), dossiers `surfaces-publiques` et `controles-de-fusion`.
- **Effet coûteux à inverser** : aucun.

## Questions ouvertes

Aucune.
