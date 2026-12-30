# Proposal

## Why

`docs/user/release-notes/unreleased.md` prépare les notes de la prochaine version, mais il lui manque l'explorateur sémantique, la carte 2D, l'accès pgAdmin et plusieurs changements visibles, tous sur `main` depuis la 1.3.0 (**AUD-DOC-12**). La note devient immuable avec la release : un oubli se corrige avant le tag, pas après.

## What Changes

Changement de documentation et d'outillage, partie « Surfaces publiques ».

- Les notes sont complétées après un rapprochement avec les changements archivés depuis la 1.3.0, limites de qualification comprises.
- `product-facts.py --check` compare le catalogue des commandes et des outils MCP à celui du dernier tag publié : chaque ajout doit être nommé dans les notes.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `chaine-de-livraison` : deux exigences ajoutées, sur l'annonce des commandes et des outils et sur celle des livraisons visibles avec leurs limites

## Hors périmètre

- Publier la 1.4.0, poser un tag ou retoucher une note publiée.
- Contrôler par script l'annonce de ce qui n'est ni commande ni outil MCP.
- Compléter l'aide de la CLI et le catalogue généré : `aligner-la-reference-publique-sur-le-catalogue`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| 9 entrées de catalogue ajoutées depuis `v1.3.0`, aucune retirée | [Existant vérifié] | `docs/developer/generated/product-facts.md`, tag et HEAD comparés |
| Une seule, `explorer serve`, est absente des notes | [Existant vérifié] | recherche du nom dans le code en ligne de `unreleased.md` |
| `semantic projection` et `mcp` manquent au catalogue lui-même | [Existant vérifié] | catalogue généré au HEAD ; constat AUD-DOC-08 |
| `minos mcp` existait en 1.3.0, hors de l'aide et du catalogue | [Existant vérifié] | `MinosLauncher.java:94` au tag `v1.3.0` |
| `AddProject` est déjà dans la 1.3.0 | [Existant vérifié] | présent dans l'arbre du tag |
| Comparer au tag plutôt qu'à une liste écrite | [Décision] | D1 du design, réversible |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : documentation seule
- **ADR** : aucun ; ARCH-0016 fixe déjà des contrats additifs
- **Gates à rejouer** : `product-facts.py --check`, `test_product_facts.py`, `check-post-mne.py`, `check-p0-p2.py`
- **Plateformes** : Windows et Linux ; le contrôle exige un clone qui porte les tags
- **Documentation durable et diagrammes** : dossier `chaine-de-livraison`, `docs/developer/quality-gates.md`, skill `minos-release-promotion`
- **Ordre** : à livrer avant la 1.4.0, et en dernier des changements visibles d'un utilisateur : le rapprochement ne voit que ce qui est déjà archivé. Après `aligner-la-reference-publique-sur-le-catalogue`, qui ajoute `minos mcp` et `minos semantic projection` au catalogue, et après tout changement qui ajoute une commande, un outil MCP ou un réglage. `documenter-les-reglages-de-configuration` modifie le même script : l'un après l'autre

## Questions ouvertes

Aucune.
