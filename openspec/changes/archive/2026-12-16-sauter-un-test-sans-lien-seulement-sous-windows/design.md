## Contexte

Changement de tests et de gate, sans code de production. Sept modules changent leurs tests ; deux reçoivent une
dépendance de portée test vers le `test-jar` de `minos-engine`, dans le sens déjà permis (ARCH-0068). Il prolonge
`compter-comme-sautes-les-tests-sans-lien-symbolique` (archivé le 2026-12-14) : saut sous Windows seul, erreur
de fixture jamais sautée, règle lexicale.

## État vérifié au HEAD

[Existant vérifié] au commit `48c3a4484` (`origin/main`).

| Fait | Preuve |
|---|---|
| `createOrSkip` abandonne sous Windows, échoue ailleurs, ne saute jamais sur une erreur de fixture | `minos-engine/src/test/java/com/minos/testsupport/TestSymbolicLinks.java:31` |
| L'aide niée n'est reconnue que si son nom contient `Link`, casse comprise | `scripts/quality/check-test-platform-guards.py:182` |
| L'auto-test accepte `assumeTrue(false)` dans le `catch` d'une création | `scripts/quality/check-test-platform-guards.py:327` |
| L'exigence admet un `return` précédé d'un saut | `openspec/specs/controles-de-fusion/spec.md:883` |
| La page des tests affirme la règle tenue | `docs/developer/testing.md:148` |
| Le dossier la dit « couverte » | `docs/architecture/diagrams/capacites/controles-de-fusion.md:105` |

Six formes ont été injectées dans un test d'une copie du HEAD ; le gate rend 0 pour chacune :
`if (!symlink(a, b)) return;`, `if (!supportsSymlinks(a, b)) return;`, `boolean linked = tryLink(a, b); if
(!linked) return;`, un `catch` sans `return` suivi de `if (!Files.isSymbolicLink(a)) return;`, un `try` de
création par aide dont le `catch` fait `return;`, une aide qui avale l'échec suivie de
`if (Files.notExists(a, LinkOption.NOFOLLOW_LINKS)) return;`.

### Sites au HEAD

Sauts et réussites muettes, relevés par un prototype des règles de D3 puis relus site par site. Chemins sous `src/test/java/com/minos/`.

| Module | Fichiers (lignes) |
|---|---|
| `minos-app` (2) | `McpBackendRouterTest` (195, 197), `McpBackendStoreSymlinkTest` (28) |
| `minos-application` (5) | `RuntimeObservationEnvelopeCodecLinkSwapTest` (45), `LocalSourceReaderConfinementTest` (39, 55, 69), `JavaSecurityConfigConfinementTest` (37), `SourceFingerprintLeafNoFollowTest` (37, 126), `ProjectTreeConfinementTest` (131) |
| `minos-engine` (15) | `FileTreeOperationsTest` (26), `ProjectFingerprintScopeCaptureTest` (101), `BoundedFileLeaseSharedTest` (112), `ConfinedFileOpenerChannelTest` (79, 97), `ConfinedFileOpenerTest` (52, 79, 140, 155, 212), `DurableAtomicFileMoveDirectoryTest` (99), `OpenRegularFileNoFollowTest` (50, 64), `PrivateLocalStorageStreamsTest` (47), `PrivateLocalStorageWritesTest` (48), `ArtifactConfinementTest` (70, 82), `IndexingArtifactConfinementTest` (52, 65, 80), `IndexingResumePlannerTest` (103), `IndexingResumeTest` (352, 364), `ProjectIgnoreRulesConfinementTest` (37), `StorageBackendConfigurationTest` (269, 291) |
| `minos-provider-scip` (7) | `ScipArtifactOpeningTest` (50), `LockedNpmPackageLockfileWriteTest` (72), `ManagedRuntimeDirectoryPublicationTest` (63), `ManagedToolInstallationFilesTest` (66), `PinnedArtifactSourceTest` (182), `ScipJavaProcessPlanFactoryStagingTest` (78), `ScipJavaStagedFileCopyTest` (44) |
| `minos-runtime-local` (3) | `BoundedProcessOutputOpeningTest` (74), `ProcessTableTest` (185, 196), `ProviderWorkspaceFilesTest` (42) |
| `minos-storage` (5) | `SnapshotBinaryCodecSupportLinkTest` (32), `LegacyRegistryBackupTest` (121), `LocalProjectRegistryInventoryTest` (175), `FileSemanticProjectionStoreTest` (216), `PostgresSnapshotScratchFileLinkTest` (46) |

`IndexingResumeTest` 352 et 364 sont les deux moitiés d'un même site : 51 lignes pour ces 50 sites. S'y ajoutent deux réussites muettes sans saut ni `return`, hors de portée du gate : `FileTreeOperationsTest` (le `catch` annule le lien, l'assertion est sautée) et `RuntimeObservationEnvelopeCodecLinkSwapTest` (le fil attaquant avale l'échec, le test réussit sans lien posé). Total : 52 sites, 37 fichiers.

Créations sans garde ni restriction de système, qui font échouer le test sous Windows sans privilège au lieu de le sauter : `SharedCacheLeaseRegistryTest`, `AbsoluteSecretFileTest` (`minos-engine`), `JGitRemoteRepositoryMaterializerLockTest` (`minos-integration-git`), `RuntimeStoragePrivacyTest` (`minos-runtime-local`), `LocalStorageRetentionLockTest`, `FileHostedControlPlaneStoreLockTest` (`minos-storage`), et `RuntimeObservationEnvelopeCodecLinkSwapTest:84`. Les fichiers de la table portent aussi de telles lignes, migrées avec eux.

Hors compte : les jonctions (`mklink`, Windows seul), les `assumeFalse(isWindows…)`, et les deux `assumeTrue`
de `StaleScratchReclamationTest` (152, 171) qui portent sur la datation d'un lien par une aide nommée `ageLink`.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Au moins 27 sites annoncés, 52 relevés | `findings.json` | inventaire | tous migrés |
| Des créations sans garde contredisent « compté comme sauté sous Windows » | `controles-de-fusion/spec.md:883` | six fichiers ci-dessus | migrées (D6) |
| L'action (casse du motif, `assumeTrue` dans un `catch`) laisse trois des six formes et la sonde `assumeTrue(canCreate…)`, la plus fréquente | `findings.json` | critère de sortie | D3 couvre toutes les formes |
| `createOrSkip` ne remplace pas une sonde ni un lien créé dans un rappel du code testé (l'abandon y serait avalé) | action | `ScipArtifactOpeningTest`, `IndexingResumeTest` | D1 |
| Un lien vers `pid:[…]` n'a pas de chemin valide sous Windows | action | `ProcessTableTest` | D2 |
| `minos-app` et `minos-provider-scip` n'ont pas le `test-jar` du moteur | action | leurs `pom.xml` | D4 |
| L'auto-test et l'exigence acceptent un saut dans le `catch` | `check-test-platform-guards.py:327` | « échouer sur tout autre système » | exigence MODIFIED, cas inversé |

## Décisions

### D1 — Une entrée « capacité de lien » à côté de `createOrSkip`

[Proposition] `TestSymbolicLinks.requireSupport(Path directory)` crée un lien dans un sous-répertoire temporaire
de `directory`, le supprime, et applique la même règle que `createOrSkip` (même code de refus, système injecté
pour les tests) en déléguant à `createOrSkip(…, creation)` : le gate, sans exceptions, n'a pas à juger l'aide. Elle s'appelle avant le code testé ; le rappel crée ensuite son lien sans garde. Écarté : abandonner
depuis le rappel (l'exception d'abandon peut être attrapée par le code testé) ; assouplir le gate pour les sondes.

### D2 — Restreindre les deux tests de `/proc`

[Proposition] `@DisabledOnOs(OS.WINDOWS)` et création directe : ils continuent de s'exécuter sur tout autre
système, et Windows les compte sautés avec leur raison.

### D3 — Le gate juge la décision de saut, sans liste d'exceptions

[Proposition] Sont refusés : (a) dans le `catch` d'un `try` qui crée un lien ou appelle une méthode dont le nom
contient « link » (casse ignorée, `isSymbolicLink` et `readSymbolicLink` exclus) : `assume*`, `abort`,
`TestAbortedException`, `return` sans valeur ; (b) un `assume*` dont l'argument appelle une telle méthode, lit
une variable qui en vient ou qui est affectée dans le `try` ou un de ses `catch`, ou placé dans ce `try` ; (c) une aide de lien niée, ou une variable qui en vient,
suivie d'un `return` sans valeur ; (d) dans une méthode de test, `if (… isSymbolicLink … | NOFOLLOW_LINKS …)
return;`. L'aide `ageLink` est renommée (elle date une entrée, elle ne crée rien) plutôt qu'exceptée.

Limites écrites dans le docstring et `quality-gates.md` : aide dont le nom ne contient pas « link », valeur
passée par plusieurs affectations ou un champ, échec avalé sans saut ni `return` (une règle sur le `catch` qui avale refuserait `ConfinedFileOpenerTest`, où l'échec est vérifié plus bas), création sans garde.

### D4 — Ajouter la dépendance de test aux deux modules

[Proposition] Dépendance `test-jar` de `minos-engine` en portée test, puis
`module-dependencies.md` régénéré. Écarté : recopier l'aide dans chaque module.

### D5 — Un seul changement

[Proposition] La règle du gate ne peut passer au vert qu'une fois tous les sites migrés ; un découpage par
module exigerait une liste d'exceptions temporaire. Les tâches sont groupées par module.

### D6 — Migrer aussi les créations sans garde

[Proposition] `createOrSkip` pour une création faite par le test, `requireSupport` pour un fil ou un rappel. La liste est refaite à l'implémentation sur tous les `createSymbolicLink` des tests non restreints à un système. Écarté : restreindre le texte de l'exigence, alors que la correction est mécanique.

## Qualification des capacités

`controles-de-fusion` : la règle reste **partielle** tant que les limites de D3 existent ; le dossier l'écrit.

## Risques et compromis

- [Un test devient rouge sur une plateforme où le lien échoue] → c'est le but ; la CI Ubuntu et Windows exécute
  les six modules.
- [Faux positif lexical sur un futur test] → le gate nomme la ligne ; renommer l'aide ou passer par
  `createOrSkip`.
- [Un site masqué par un autre saut de capacité] → comparer le nombre de tests sautés avant et après sur les
  deux systèmes.

## Vérification

- `check-test-platform-guards.py` et `--self-test` ; `TestSymbolicLinksTest`.
- `mvnw -B -ntp verify` en CI Ubuntu et Windows ; localement
  `mvnw -B -ntp -pl minos-app,minos-provider-scip -am test`.
- `check-module-boundaries.py` ; `run_gates.py --fast` (les gates de commentaires et d'E/S ne lisent que `src/main`).
- Non vérifiable sur un poste Windows seul : l'échec sous Linux d'une création refusée (couvert par le nom de
  système injecté, pas par un système de fichiers réel sans lien).

## Documentation durable à mettre à jour

Dossier `controles-de-fusion` (ligne « Un test sans lien symbolique… » et paragraphe du gate),
`docs/developer/testing.md`, `docs/developer/quality-gates.md` (les puces « Lien symbolique non créé » et « Ce qu'il ne
prouve pas », qui se contredisent déjà), docstring du gate, `module-dependencies.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Un test sans lien symbolique… | État du dépôt | D3 | 3.1–3.6 | `check-test-platform-guards.py` rend 0 (987 fichiers de test) ; les six formes réinjectées sont refusées |
| idem | Garde par aide | existant | 2.1 | `check-test-platform-guards.py --self-test` |
| idem | Retour dans un catch | existant | 2.1 | `check-test-platform-guards.py --self-test` |
| idem | Refus sous Windows et ailleurs | existant | 1.1 | `TestSymbolicLinksTest` |
| idem | Capacité de lien vérifiée avant le code testé | D1 | 1.1, 1.2 | cas `requireSupport` de `minos-engine/src/test/java/com/minos/testsupport/TestSymbolicLinksTest.java` |
| idem | Sonde ou catch suivi d'un saut | D3 | 2.1, 2.2 | `check-test-platform-guards.py --self-test` |
| idem | Drapeau posé par le try et le catch | D3 | 2.1, 2.2 | `check-test-platform-guards.py --self-test` |
| idem | Aide niée, quelle que soit sa casse | D3 | 2.1, 2.2 | `check-test-platform-guards.py --self-test` |
| idem | Présence du lien testée après coup | D3 | 2.1, 2.2 | `check-test-platform-guards.py --self-test` |
| idem | Formes acceptées | D3 | 2.1, 2.2 | `check-test-platform-guards.py --self-test` |

CI de la PR 903, comparée à `main` (`5147f94f1`) : 5075 tests contre 5072, les trois de plus étant ceux de
`requireSupport` ; tests sautés inchangés, 173 sous Ubuntu et 382 sous Windows, où les deux tests `/proc` sont sautés
par restriction. Les deux tests PostgreSQL de liens s'exécutent sous Ubuntu. La voie « saut » sous Windows n'est
prouvée que par le nom de système injecté : le compte du poste et celui de la CI créent des liens.

## Questions ouvertes

Aucune.
