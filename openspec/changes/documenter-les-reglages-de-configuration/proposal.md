# Proposal

## Why

Un exploitant qui configure MINOS à la main (PostgreSQL, modèle sémantique, mémoire des vues) ne trouve dans `docs/user/` ni la liste des réglages, ni l'ordre dans lequel ils sont lus (**AUD-DOC-13**). `MINOS_POSTGRES_URL`, `MINOS_STORAGE_BACKEND` ou `minos.semantic.model` n'y figurent pas du tout. Rien n'empêche un prochain réglage d'être livré sans documentation.

## What Changes

Changement de documentation et d'outillage, partie « Surfaces publiques » ; aucun code Java ne change.

- Nouvelle page `docs/user/configuration.md` : ordre des sources, tous les réglages avec leur défaut et leurs valeurs admises, règles des secrets.
- `product-facts.py --check` relève les noms de réglages déclarés dans le code Java et les compare à la page, dans les deux sens.
- Une liste fermée nomme les noms internes, chacun avec sa raison.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : deux exigences ajoutées, sur la documentation de chaque réglage et sur la source où il est lu

## Hors périmètre

- Ajouter, renommer ou retirer un réglage ; changer l'ordre des sources.
- Rendre lisibles dans `minos.properties` les réglages qui ne le sont pas aujourd'hui.
- Les variables propres à Docker Compose (`docker/.env.example`), sauf un renvoi vers `docs/user/docker-runtime.md`.
- Les réglages du plugin IntelliJ et des scripts d'installation.
- Le message d'un mot de passe PostgreSQL illisible : `nommer-un-mot-de-passe-postgresql-indisponible`.
- L'aide de la CLI et `cli.md` : `aligner-la-reference-publique-sur-le-catalogue`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Ordre des sources : propriété JVM, variable, fichier | [Existant vérifié] | `minos-engine/src/main/java/com/minos/storage/MinosRuntimeSettings.java:94-99` |
| Certains réglages ne sont jamais lus dans le fichier | [Existant vérifié] | tableau du design |
| Le relevé par motif trouve 52 noms, `minos.properties` exclu, dont 6 internes ou sans rapport | [Existant vérifié] | script jetable sur les sources du reactor au HEAD |
| Page de référence unique plutôt qu'un ajout à chaque page | [Décision] | D1 du design, réversible |

## Impact

- **Modules du reactor** : aucun modifié
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : documentation seule ; aucun contrat ne change
- **ADR** : aucun
- **Gates à rejouer** : `product-facts.py --check`, `test_product_facts.py`, `check-current-docs.py`, `check-post-mne.py`, `check-p0-p2.py`
- **Plateformes** : Windows et Linux ; la page distingue les réglages propres à l'une
- **Documentation durable et diagrammes** : dossier `surfaces-publiques`, `docs/developer/quality-gates.md`, `docs/user/README.md`
- **Ordre** : après `presenter-la-derniere-release-dans-les-pages-d-accueil` ; `annoncer-les-commandes-livrees-depuis-la-derniere-release` modifie le même script, l'un après l'autre ; après `nommer-un-mot-de-passe-postgresql-indisponible`, dont la page décrit le refus, et après `classer-les-resultats-hybrides-par-rang`, qui crée `MINOS_HYBRID_RANKING_PROFILE` : la page le documente

## Questions ouvertes

Aucune.
