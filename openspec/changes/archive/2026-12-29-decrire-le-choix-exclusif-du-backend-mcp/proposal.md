# Proposal

## Why

Le guide MCP décrit un écran d'installation à deux cases cumulables, « Les deux modes peuvent être activés simultanément », alors que l'installateur propose trois options exclusives (**AUD-DOC-02**). Le guide d'installation annonce encore à trois endroits une racine des projets Docker que l'installateur ne demande plus. Un utilisateur cherche des réglages qui n'existent pas, ou croit garder le natif actif à côté de Docker.

## What Changes

Changement de documentation, partie « Distribution et runtime Docker ».

- `docs/user/mcp.md` décrit le choix exclusif : natif, Docker ou aucun.
- `docs/user/production-installation.md` ne mentionne plus de racine des projets.
- `docs/user/README.md` ne présente plus Docker comme un ajout au mode natif.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : une exigence ajoutée sur la description du choix. « L'installeur Windows ne demande aucune racine des projets Docker » et « Le runtime Docker ne monte aucune racine des projets » décrivent le comportement et ne changent pas.

## Hors périmètre

- L'installateur, ses scripts et ses captures.
- La version 1.0.1 des titres et des exemples : `presenter-la-derniere-release-dans-les-pages-d-accueil`, sauf le titre et la phrase de `mcp.md` réécrits ici.
- La section de retour arrière du guide d'installation : `relire-arc42-contre-le-code`.
- La migration d'un runtime qui montait une racine, décrite à raison dans `docker-runtime.md` et `troubleshooting.md`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'installateur propose trois options exclusives | [Existant vérifié] | `packaging/windows/minos-installer.iss.template:1323-1334` |
| Le guide MCP décrit deux cases cumulables | [Existant vérifié] | `docs/user/mcp.md:109-120`, `:148` |
| Le guide d'installation annonce une racine des projets | [Existant vérifié] | `docs/user/production-installation.md:40`, `:219`, `:423` |
| Pas de gate | [Décision] | D1 du design, réversible |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : documentation seule
- **ADR** : aucun
- **Gates à rejouer** : `check-current-docs.py`, `product-facts.py --check`, `check-archived-change-links.py`
- **Plateformes** : Windows pour l'installateur décrit ; modifier le guide d'installation déclenche `windows-installer.yml`
- **Documentation durable et diagrammes** : dossier `distribution-docker`, traçabilité seule
- **Ordre** : après `presenter-la-derniere-release-dans-les-pages-d-accueil`

## Questions ouvertes

Aucune.
