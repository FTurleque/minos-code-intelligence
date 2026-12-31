# Proposal

## Why

AUD-DOC-01 (moyenne, relevé du 27/12/2026) : des pages arc42 affirment ce que le code ne fait plus. La plus risquée dit
que « revenir au JAR précédent suffit » (`docs/architecture/arc42/08-concepts-transverses.md:136`). C'est faux : une base
PostgreSQL migrée est refusée par une version plus ancienne, et l'index sémantique local n'y est plus vu. Un opérateur qui
suit cette phrase sans sauvegarde perd l'usage de sa base. Aucune page utilisateur ne décrit le retour arrière dans son
ensemble. C'est la seule erreur du lot qui peut coûter des données : elle passe en premier.

## What Changes

Type : documentaire, avec un contrôle outillé. Parties touchées : qualité et gouvernance, documentation.

- Section nouvelle « 13 bis. Revenir à une version antérieure » dans le guide d'installation : conditions et pertes par
  version visée et par donnée. La page arc42 08 y renvoie au lieu d'affirmer.
- `check-current-docs.py` refuse la phrase périmée, exige le renvoi et exige que la section nomme les trois données.
- Correction des autres affirmations fausses des sections 01, 02, 03, 04, 07, 08 et 12 (liste dans le design).
- Chaque section corrigée porte la date et le commit de sa relecture ; le même gate exige cette ligne.

## Capabilities

### New Capabilities

Non applicable : les contrôles de documents courants vivent déjà dans `controles-de-fusion`.

### Modified Capabilities

- `controles-de-fusion` : deux exigences ajoutées, « Le retour à une version antérieure est documenté avec ses conditions »
  et « Les sections arc42 relues portent la date de leur relecture ».

## Hors périmètre

- Les sections 06 et 10 : `prouver-les-scenarios-qualite`. Les numéros d'ADR archivés :
  `citer-les-adr-en-vigueur-dans-l-architecture`.
- Les sections 09 (index), 11 et `docs/architecture/SYNTHESE.md`, déclarées historiques, et 05, tenue par la règle A9.
- Rendre le retour arrière automatique, ou changer un format persisté : aucun code Java n'est modifié.
- Les mentions de macOS hors d'arc42 (`README.md`, `docs/user/intellij-plugin.md`).
- Les autres constats sur le guide d'installation, traités par d'autres lots.

Ordre : ce changement d'abord, puis `prouver-les-scenarios-qualite`, puis
`citer-les-adr-en-vigueur-dans-l-architecture`, qui réécrit des lignes des deux premiers. Ce sont des conflits de texte
évités, pas des dépendances. `lire-l-etendue-d-une-declaration` (suspendu) devra compléter la section 13 bis s'il change un
format persisté. `presenter-la-derniere-release-dans-les-pages-d-accueil` et `decrire-le-choix-exclusif-du-backend-mcp`
touchent d'autres sections du même guide ; le premier modifie aussi `check-current-docs.py` : le second intégré reprend la version du premier.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Une base de schéma plus récent est refusée | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:61-62` |
| L'index sémantique local s'écrit dans `index-v3.bin` | [Existant vérifié] | `minos-storage` : `FileSemanticVectorStore.java:58-60` |
| La 1.2.0 ne connaît que les codecs de snapshot V1 et V2 et le schéma 4 | [Existant vérifié] | tag `v1.2.0` : `FileSymbolSnapshotStore.java:43-44`, `PostgresSchemaMigrator.java:10` |
| La 1.2.0 refuse un snapshot V3 | [Proposition] déduite, non exécutée | tag `v1.2.0` : `FileSymbolSnapshotStore.java:341` |
| Le détail vit dans le guide utilisateur, arc42 y renvoie | [Proposition] retenue, réversible | design D1 |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun à écrire ni à remplacer.
- **Gates à rejouer** : `check-current-docs.py` et `scripts/quality/check-current-docs-vertical-extension.py` (il rejoue
  la même évaluation), avec leur `--self-test`, `product-facts.py --check`,
  `check-archived-change-links.py` ; aucun scope JaCoCo.
- **Plateformes** : gate identique sous Windows et Linux ; le guide nomme les chemins des deux.
- **Documentation durable et diagrammes** : `docs/user/production-installation.md`, sept sections arc42,
  `docs/architecture/README.md`, `docs/architecture/diagrams/deployment-native.md` (en-tête),
  `docs/developer/quality-gates.md`, dossier `controles-de-fusion`.
- **Effet coûteux à inverser** : aucun.

## Questions ouvertes

Aucune.
