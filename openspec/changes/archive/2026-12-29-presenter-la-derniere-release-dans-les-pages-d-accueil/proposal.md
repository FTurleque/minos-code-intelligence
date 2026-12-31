# Proposal

## Why

Le `README.md` et le guide d'installation présentent la 1.0.1 comme la version à installer, et sept commandes de la documentation utilisateur figent la 1.1.0 ou la 1.0.1, alors que la 1.3.0 est publiée (**AUD-DOC-07**). La feuille de route date la 1.2.0 du 30 août, les autres documents du 31 (**AUD-DOC-14**, partie date).

La prose ne peut pas être corrigée seule : deux gates exigent la date, le SHA et l'adresse de la 1.0.1 dans ces pages, et aucun n'exige la dernière release. Le défaut reviendrait à la 1.4.0.

## What Changes

Changement d'outillage et de documentation, partie « Qualité et gouvernance ».

- `check-current-docs.py` lit la dernière release dans `STATUS.md` et l'exige dans le `README.md` et le guide d'installation, dont aucun titre ni aucune ligne « dernière release » ne nomme plus une autre version publiée.
- Le même gate compare les dates de release de la feuille de route et du `README.md` à celles de `STATUS.md`.
- Le même gate refuse une version publiée figée dans une commande ou un nom de livrable de la documentation utilisateur.
- `check-current-docs.py` et `product-facts.py` n'exigent plus les repères de la 1.0.1 dans ces deux pages. Ils les gardent dans `STATUS.md`, la feuille de route et la note 1.0.1.
- Les pages sont corrigées ; le `README.md` cite aussi ce qui est livré sur `main` depuis la 1.3.0, avec son état de qualification.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `chaine-de-livraison` : trois exigences ajoutées sur la dernière release dans les pages d'accueil, les dates de release et les versions figées. L'exigence « Chaque release publiée a sa note de version » ne change pas.

## Hors périmètre

- Le reste d'AUD-DOC-14 (plan de l'explorateur) et l'état du projet : `reconcilier-l-etat-du-projet-et-le-registre-des-risques`.
- Le choix du backend MCP dans l'assistant : `decrire-le-choix-exclusif-du-backend-mcp`.
- Les notes de la prochaine version : `annoncer-les-commandes-livrees-depuis-la-derniere-release`.
- La section de retour arrière du guide d'installation, écrite par `relire-arc42-contre-le-code`.
- Les versions `-SNAPSHOT` de la ligne de développement, et les notes des versions publiées.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Un titre du README et un titre du guide nomment la 1.0.1 | [Existant vérifié] | `README.md:77`, `docs/user/production-installation.md:562` |
| Les gates exigent la 1.0.1 dans ces pages | [Existant vérifié] | `scripts/docs/check-current-docs.py:88-91`, `scripts/docs/product-facts.py:192-196` |
| La 1.2.0 date du 31 août 2026 | [Existant vérifié] | `docs/project/governance/STATUS.md:257` ; tag du 31 août, publication GitHub du 30 août à 23:02 UTC, soit le 31 à Paris |
| Lire la dernière release dans `STATUS.md` plutôt que dans les tags | [Décision] | D1 du design, réversible |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Module commun des gates littéraux** : `scripts/quality/literal_gate.py` et son test `test_literal_gate.py` ; une mutation déclarée peut nommer ce que le refus doit contenir, les mutations existantes restent valables
- **Gates à rejouer** : `test_literal_gate.py`, `check-current-docs.py` et son `--self-test`, `check-current-docs-vertical-extension.py`, `product-facts.py --check`, `test_product_facts.py`, `check-post-mne.py`, `check-post228-hardening.py`, `check-archived-change-links.py`
- **Plateformes** : Windows et Linux, gates Python sans comportement propre à l'une. Modifier le guide d'installation déclenche `windows-installer.yml`
- **Documentation durable et diagrammes** : dossier `chaine-de-livraison`, `docs/developer/quality-gates.md`, skill `minos-release-promotion`
- **Ordre** : à intégrer à la branche de campagne avant `controler-la-version-de-java-des-pages-de-prerequis`, `reconcilier-l-etat-du-projet-et-le-registre-des-risques` et `decrire-le-choix-exclusif-du-backend-mcp`, qui modifient les mêmes pages ou le même gate. Une version publiée écrite ensuite dans une commande de `docs/user/` est refusée : le dire aux changements qui suivent

## Questions ouvertes

Aucune.
