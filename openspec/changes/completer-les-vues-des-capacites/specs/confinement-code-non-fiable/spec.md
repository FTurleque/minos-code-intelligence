## MODIFIED Requirements

### Requirement: Un test propre à une plateforme est compté comme sauté sur l'autre
Un test de `minos-runtime-local` qui ne s'applique qu'à une plateforme SHALL être restreint par `@EnabledOnOs` et SHALL NOT se terminer par un `return` anticipé qui le fait passer à vide. Un test qui vérifie le comportement sur les deux plateformes (par exemple l'absence de revendication de bac à sable hors Windows) SHALL rester exécuté sur chacune.

#### Scenario: Test Linux sur un poste Windows
- **WHEN** `LinuxBubblewrapWorkerSandboxBackendTest` s'exécute sous Windows
- **THEN** son rapport Surefire indique tous ses tests comme sautés, avec la raison « Disabled on operating system »

#### Scenario: Test Windows sur Linux
- **WHEN** `WindowsAppContainerWorkerSandboxBackendTest` s'exécute sous Linux
- **THEN** 14 de ses 15 tests sont sautés et `qualificationOnlyPermitsSandboxClaimOnWindows` s'exécute et réussit

#### Scenario: Plus de passage à vide
- **WHEN** on cherche dans les tests de `minos-runtime-local` un `if` sur `currentPlatform()` ou `isWindows()` dont le corps est `return;`
- **THEN** `grep -rnE 'if \(.*(currentPlatform\(\)|isWindows).*\) *return;' minos-runtime-local/src/test` ne retourne aucune ligne

#### Scenario: Saut de plateforme distinct d'un saut de capacité
- **WHEN** `LinuxCgroupJobOwnershipIsolationTest` s'exécute sous Windows avec la propriété à `true`
- **THEN** la classe est sautée par `@EnabledOnOs(OS.LINUX)` et le job n'échoue pas
