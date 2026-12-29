## Why

L'audit du 27 décembre 2026 a relevé des règles justes que la suite de tests ne tient pas : les supprimer laisse tout au
vert. Une régression rendrait donc une réponse partielle présentée comme complète, un nom de contributeur, ou un décompte
faux, sans rougir la CI.

- AUD-TST-26 : fraîcheur du snapshot, coupe à 1 000 chemins, fichiers supprimés, empreinte de build.
- AUD-TST-27 : étiquettes `From`, `Committer` et `Co-author` du masque d'identité.
- AUD-TST-28 : décompte d'un cycle, cinq preuves au plus, `fullFile` d'une lecture coupée.

## What Changes

Type : tests et précision des exigences. Le comportement du produit ne change pas.

- Un cas de test par règle non tenue, vu rouge sur sa mutation.
- Les specs énoncent ce que le code rend déjà : `fullFile`, décompte et borne de preuves d'un cycle, `Co-author`.
- `docs/user/mcp.md` cite l'étiquette `Co-author:`, `docs/user/cli.md` la borne de cinq preuves.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : empreinte précisée (celle des fichiers) et scénarios ajoutés à « Le MCP dit si les sources ont changé depuis l'indexation » ; `fullFile` ajouté à « Le MCP rend une plage bornée d'une source du snapshot actif ».
- `analyse-git` : `Co-author` et un scénario ajoutés à « Le MCP retire du sujet d'un commit les adresses et les lignes d'identité ».
- `program-graph-et-architecture` : décompte et borne de preuves ajoutés à « Un cycle entre modules est rapporté quand la règle le demande ».

## Hors périmètre

- Tout changement du code de production, des sorties ou des goldens.
- De nouvelles formes d'identité ou d'adresse à reconnaître.
- La coupe d'un sujet de commit trop long, écrite dans une exigence distincte par un autre changement.
- Les planchers de couverture des mêmes classes : `borner-la-couverture-des-zones-de-decembre`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les règles sont justes et aucun test ne les tient | [Existant vérifié] | lecture du code et des tests au commit `010973bbd` ; survie des mutants relevée par l'audit, non rejouée ici |
| `sampleDependencyIds` nomme cinq dépendances au plus | [Existant vérifié] | `ArchitectureRuleChecker.java:19`, `:94` ; `docs/user/architecture-graph.md:234` |
| `Co-author` est masqué sans être cité par la spec ni par la page utilisateur | [Existant vérifié] | `IdentityMask.java:21`, `docs/user/mcp.md:633` |
| Inscrire ces règles dans les specs | [Décision de conception] | design, D1 |

## Impact

- **Modules du reactor** : `minos-application` et `minos-mcp` (tests seulement).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune sortie modifiée. Les règles du masque et de la fraîcheur ne valent que pour le MCP ; celle des cycles pour la CLI, seule surface de `architecture-check`.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/docs/check-capability-dossiers.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-comment-language.py`.
- **Plateformes** : Windows et Linux, sans différence.
- **Documentation durable et diagrammes** : dossiers `surfaces-publiques.md`, `analyse-git.md`, `program-graph-et-architecture.md` ; `docs/user/mcp.md`, `docs/user/cli.md`.
- **Ordre** : indépendant ; à intégrer avant `borner-la-memoire-des-lectures-d-un-depot-analyse` et `borner-la-couverture-des-zones-de-decembre`, dont la mesure doit inclure ces tests.

## Questions ouvertes

Aucune.
