## Why

- `benchmarks/scalability/prepare-corpus.ps1` échoue : un test d'intégration crée son dossier temporaire dans le `target/`
  de la racine (`minos-app/src/test/java/com/minos/packaging/ShadedJarExplorerEntryPointIT.java:63`), que la copie du
  corpus ne crée pas. Aucun index réel du dépôt ne peut être produit pour les mesures.
- `scripts/docs/product-facts.py` ignore en silence une ligne de l'aide de la CLI dont le nom est suivi d'un seul espace
  (`:26-41`). Le catalogue est complet aujourd'hui, mais une commande pourrait y manquer sans que `--check` échoue.

## What Changes

Type : outillage et tests.

- Le test d'intégration crée son dossier temporaire par JUnit, sans dépendre du dossier de travail.
- Le générateur échoue sur une ligne de commande qu'il ne reconnaît pas, et son auto-test s'exécute dans le job des invariants.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée.

## Hors périmètre

- L'aide de la CLI et le contenu du catalogue, qui ne changent pas.
- Un test permanent de `prepare-corpus.ps1` : le script se lance à la main, avec des outils du poste.
- La clarification de SEC-0075, point 5, faite sur son ADR.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le corpus échoue par ce seul test (18 exécutés, 1 en erreur) | [Existant vérifié] | exécution du 26 décembre 2026, `NoSuchFileException: target\explorer-it-…` |
| La copie construit `minos-app` dans son propre dossier | [Existant vérifié] | `benchmarks/scalability/prepare-corpus.ps1`, étape 3 |
| Aucune ligne de l'aide actuelle n'est ignorée, hors la phrase finale | [Existant vérifié] | expression du générateur appliquée à `MinosCli.USAGE`, 26 décembre 2026 |
| Traiter ces réparations | [Décision] | propriétaire, 2026-12-26 |

## Impact

- **Modules du reactor** : `minos-app` (test seulement).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/docs/product-facts.py --check`, `scripts/quality/check-ci-wiring.py`, `scripts/quality/check-single-execution.py`, `scripts/remediation/check-p0-p2.py`, `scripts/remediation/check-post-mne.py`.
- **Plateformes** : gate sous Linux en CI et sous Windows ; corpus sous Windows.
- **Documentation durable et diagrammes** : dossier `controles-de-fusion.md`, `docs/developer/quality-gates.md`.

## Questions ouvertes

Aucune.
