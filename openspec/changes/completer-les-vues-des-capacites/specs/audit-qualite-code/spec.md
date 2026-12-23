## MODIFIED Requirements

### Requirement: PIT ne mute qu'un périmètre déclaré et ajustable sans modifier de POM
Avec `audit-mutation`, PIT SHALL ne muter que les classes de `targetClasses` et SHALL n'exécuter que les tests de `targetTests`. Ces deux valeurs SHALL pouvoir être remplacées en ligne de commande. Le profil SHALL NOT lier PIT à une phase du cycle de vie.

#### Scenario: Périmètre initial
- **WHEN** PIT est lancé avec `-Paudit-mutation -pl minos-engine -am` sans autre option
- **THEN** il mute les classes de production `com.minos.*` de `minos-engine` avec les tests du même module, et écrit `minos-engine/target/pit-reports/index.html` et `mutations.xml`

#### Scenario: Périmètre remplacé
- **WHEN** PIT est lancé avec `-DtargetClasses=<autre classe>`
- **THEN** seules les mutations de cette classe figurent dans `mutations.xml`

### Requirement: SpotBugs produit des rapports exploitables et un contrôle bloquant explicite
Avec `audit-spotbugs`, SpotBugs SHALL analyser le bytecode de production de chaque module Java du reactor et écrire un rapport XML, un rapport SARIF et un rapport HTML. Le contrôle `spotbugs:check` SHALL faire échouer le build lorsqu'il reste au moins une alerte de gravité égale ou supérieure à `failThreshold`, et SHALL NOT être lié à une phase du cycle de vie. En mode bloquant, le workflow d'audit SHALL n'échouer que sur une alerte absente de la base figée.

#### Scenario: Rapport
- **WHEN** `spotbugs:spotbugs` est lancé avec `-Paudit-spotbugs` sur un module
- **THEN** `target/spotbugsXml.xml`, `target/spotbugsSarif.json` et `target/reports/spotbugs.html` existent pour ce module (pour `minos-app`, dans le `target/` de la racine)

#### Scenario: Le contrôle échoue sur une alerte
- **WHEN** `spotbugs:check` est lancé sur un module qui contient une alerte de gravité `Medium` avec `failThreshold=Medium`
- **THEN** le build du module échoue et le message nomme le nombre d'alertes

#### Scenario: Alerte absente de la base figée
- **GIVEN** les rapports SpotBugs d'un module et sa base sous `quality/spotbugs-baseline`, où l'`instanceHash` d'une alerte manque
- **WHEN** `python scripts/quality/audit-report-summary.py spotbugs --baseline-dir quality/spotbugs-baseline` est exécuté
- **THEN** la commande échoue en nommant le module, le type d'alerte et la ligne
- **AND** une alerte présente dans la base ne la fait pas échouer

#### Scenario: Le seuil se règle sans modifier de POM
- **WHEN** le même contrôle est relancé avec `-Dspotbugs.failThreshold=High` et qu'il ne reste aucune alerte `High`
- **THEN** le build réussit
