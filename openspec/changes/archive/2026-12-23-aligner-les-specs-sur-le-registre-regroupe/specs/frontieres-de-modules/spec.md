## MODIFIED Requirements

### Requirement: Les résultats de requête sont des modèles de lecture publiés
Les seules entrées `query.*` des surfaces dans les deux tables A11 SHALL être `SymbolResult`, `UsageResult` et `RelationshipResult`, rendus par le port applicatif `ProjectSymbolQuery`. Chacune SHALL porter dans la table la raison écrite de sa présence (ADR 0042, point 13). Un autre type de `com.minos.query` nommé par une surface SHALL faire échouer A11.

#### Scenario: Les entrées de requête du dépôt réel
- **GIVEN** le dépôt
- **WHEN** l'auto-test `test_check_module_boundaries_ratchets.py` est exécuté
- **THEN** l'ensemble des entrées `query.*` de `ENGINE_TYPES_NAMED_BY_SURFACE` est inclus dans les trois modèles de lecture publiés

#### Scenario: Un service de requête du moteur nommé par la CLI
- **GIVEN** une copie du dépôt où un fichier de `minos-cli` importe `com.minos.query.SymbolQueryService`
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en nommant `minos-cli`, le fichier et le type

## REMOVED Requirements

### Requirement: La documentation courante de la façade décrit son état en vigueur
**Reason**: l'exigence demandait le contenu d'une ligne d'index propre à ARCH-0087, archivé ; la présence d'un ADR dans l'index est tenue pour tous par GEN-0088.
**Migration**: ses autres règles et deux de ses scénarios sont repris par « La documentation courante ne présente pas la façade comme une racine de composition ».

## ADDED Requirements

### Requirement: La documentation courante ne présente pas la façade comme une racine de composition
Hors des relevés figés (`docs/project/history/`, `docs/project/audits/`, archives), `docs/` et les sources de production de `minos-application` SHALL ne présenter `MinosApplication` ni comme une racine de composition, ni comme un accès public à `compositionRoot()`, et SHALL ne recopier le statut d'aucun ADR à côté d'un lien vers lui.

#### Scenario: Prose en vigueur
- **GIVEN** le dépôt après correction
- **WHEN** `git grep -nE 'Long-lived composition root|composition root long-lived|via .MinosApplication\.compositionRoot\(\).|ARCH-0042\]\([^)]*\) \(Proposed\)' -- docs minos-application/src/main ':!docs/project/history' ':!docs/project/audits' ':!**/archive/**'` est exécuté
- **THEN** la commande ne rend aucune ligne et se termine avec le code 1

#### Scenario: Ancienne description réintroduite
- **GIVEN** une copie de travail où le Javadoc de classe de `MinosApplication` redevient « Long-lived composition root for one MINOS home »
- **WHEN** la même commande est exécutée
- **THEN** elle rend cette ligne et se termine avec le code 0, ce que la revue refuse
