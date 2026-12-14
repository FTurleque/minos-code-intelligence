# Proposal

## Why

**AUD-SEC-11**, réserve du 13/12 (`docs/project/audits/2026-11-15/findings.json`) : `RemoteCloneBudget`, qui borne un clone distant et échoue fermé quand sa racine disparaît, figure dans les préfixes du scope `m25-remote-distributed-indexing` sans plancher de classe. Sa couverture pouvait reculer derrière les autres classes du scope sans échec.

## What Changes

- Plancher de classe de 0,82 en lignes et 0,76 en branches.
- Entrée dans `TRUST_BOUNDARY_MINIMUMS` (0,75 et 0,70) et trois scénarios d'auto-test.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur le plancher du budget de clone.

## Hors périmètre

- Les tests et le code de `RemoteCloneBudget`.
- Les autres réserves d'AUD-SEC-11 (chemin absolu dans la cause attachée et dans une erreur relancée).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| 76/87 lignes (0,874), 26/32 branches (0,813), classes imbriquées comprises | [Existant vérifié] | rapport JaCoCo du module, Windows 10, Java 21, tests `com.minos.integration.git`, 2026-12-14 |
| Couverture sous Linux | [Proposition] | **non mesurée** ; jugée par `Verify (ubuntu-24.04)` sur le rapport agrégé |
| Rapport agrégé au moins égal au rapport du module | [Proposition] | l'agrégat ajoute des appelants ; non rejoué localement |

## Impact

- **Modules du reactor** et **surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun.
- **ADR** : aucun.
- **Gates à rejouer** : `check-jacoco.py --self-test`, scope `m25-remote-distributed-indexing` (CI), `run_gates.py`.
- **Plateformes** : un seul nombre par compteur, jugé sous Windows et Linux, **mesuré sous Windows seulement**.
- **Documentation durable** : `docs/developer/quality-gates.md`, dossier `controles-de-fusion.md` à l'archivage.

## Questions ouvertes

Aucune.
