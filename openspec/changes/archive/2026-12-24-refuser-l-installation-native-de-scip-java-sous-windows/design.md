## Contexte

L'ADR SEC-0074 refuse l'installation et l'indexation Java sous Windows natif. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `1b44da718`.

- `ManagedScipProviderRuntimeManager.installJava` acquiert Coursier, le runtime Windows, Maven et le classpath, puis exige `ready()`.
- `addJavaWindowsPrerequisiteDiagnostics` ajoute toujours `SANDBOXED_EXECUTION_NOT_QUALIFIED` : `ready()` est toujours faux sous Windows.
- `ToolsCommand`, `ProviderPlatformService.installRuntime` et `CompositeProviderRuntimeManager.install` transmettent l'échec tel quel.
- La distribution Windows complète ne dépend pas de `installJava` : `seedFromPayload` amorce les outils à l'inspection.
- `CompositeProviderRuntimeManager` liste ses délégués à la construction : avec des outils embarqués, `tools install`
  les amorce avant d'atteindre `installJava`, quel que soit le provider demandé.
- La voie `--via-wsl` lit scip-java dans la distribution ; `WslRoutedRuntimes.install` refuse déjà une installation routée.
- Seul usage des fichiers natifs hors du produit : `benchmarks/scalability/prepare-corpus.ps1`, qui lance le runner hors bac à sable.
- `scripts/m14/validate-local.ps1`, script manuel de jalon qu'aucun workflow n'exécute, lance l'installation native : il échoue déjà et reste inchangé.

## Décisions

### D1 — Refuser en tête de `installJava`

[Proposition] Le refus précède tout travail de `installJava`. L'amorçage fait à la composition, sans réseau, reste
inchangé : le retirer changerait toutes les commandes. Il réutilise `SANDBOXED_EXECUTION_NOT_QUALIFIED`,
seul texte qui nomme la voie : l'inspection et l'installation ne peuvent pas diverger. Écarté : réussir en code 0 avec
l'état `BLOCKED`, contraire à SEC-0074, décision 1.

### D2 — Retirer la branche Windows devenue inatteignable

[Proposition] `installJava` ne pose plus ni runtime Windows ni Maven. `ensureMaven` ne sert plus qu'à l'amorçage : il perd
son paramètre réseau et ne télécharge jamais.

### D3 — Le corpus de scalabilité prend les outils amorcés

[Proposition] La consigne de `prepare-corpus.ps1` devient `minos tools verify` avec la distribution Windows complète, qui
amorce les mêmes fichiers ; `-ToolsDirectory` désigne le `MINOS_HOME\tools` du lanceur. Un dossier `runtime` supprimé
seul n'est pas réamorcé : le README du corpus dit de supprimer `tools\scip-java`. Le ZIP lite et un checkout n'ont plus de commande qui les pose.

### D4 — Messages de réparation de la fabrique du plan inchangés

[Existant vérifié] `ScipJavaProcessPlanFactory` conseille `minos tools install scip-java` aussi sur sa branche Windows.
Le produit ne l'atteint pas : `executor` refuse avant. À revoir avec la levée du blocage (SEC-0074, décision 2).

## Qualification des capacités

scip-java sous Windows natif : non supporté, inchangé. Sans outil en place, l'inspection donne toujours `NOT_INSTALLED` ;
avec les outils, `BLOCKED` ; jamais `READY`.

## Vérification

`ManagedScipProviderRuntimeManagerToolchainTest` sous Windows (deux premiers scénarios) et sous Linux (troisième, non exécuté localement : job `Verify (ubuntu-24.04)`).

[Existant vérifié] 2026-12-24, JAR du commit de ce changement sous Windows, `MINOS_TOOLS_OFFLINE=1` :

| Outils embarqués | `tools install scip-java` | `MINOS_HOME/tools` |
|---|---|---|
| absents | code 1, message nommant `--via-wsl` | absent |
| distribution 1.3.0 | code 1, même message | amorcé par la composition ; scip-java `BLOCKED` |

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| installation-des-providers › L'installation native de scip-java sous Windows est refusée avant tout travail | Répertoire vide | D1 | 1.1, 1.2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onWindowsInstallingScipJavaIsRefusedBeforeAnythingIsAcquired` |
| idem | Outils déjà en place | D1 | 1.1, 1.2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onWindowsInstallingACompleteScipJavaIsRefusedAndChangesNothing` |
| idem | Linux inchangé | D1, D2 | 1.1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onLinuxAClasspathThatDoesNotMatchTheLockIsNeverKept` |

## Questions ouvertes

Aucune.
