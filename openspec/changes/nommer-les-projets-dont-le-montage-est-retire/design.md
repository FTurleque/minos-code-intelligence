## Contexte

L'amorce Docker retire un montage de la table, puis doit nommer les projets laissés sans montage. Voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `93c755827`.

| Fait | Preuve |
|---|---|
| Le retrait exige une table de montages | `minos-application/src/main/java/com/minos/application/ProjectPathMappingService.java` (`requireTable`) |
| La lecture du registre exige une racine unique et refuse une table | `minos-storage/src/main/java/com/minos/storage/local/registry/LocalProjectPathMappings.java` (`registeredRoots`, `requireSingleRoot`) |
| L'amorce ignore ce refus et n'affiche rien | `minos-cli/src/main/java/com/minos/cli/DockerRuntimeBootstrap.java` (`remove`) |
| L'inventaire refuse aussi une inscription qu'aucun montage n'expose | `minos-storage/src/main/java/com/minos/storage/local/registry/RegisteredRootInventory.java` (`hostPathOf`) |

Les deux premières conditions s'excluent : la ligne ne peut jamais sortir. Lever la première sans la dernière laisserait
le défaut entier, car le montage du projet vient d'être retiré.

## Décisions

### D1 — La correspondance est un paramètre du port

[Décision] `ProjectPathMappings.registeredRoots` reçoit la correspondance, racine unique ou table. La migration passe la
racine enregistrée ; le retrait passe la table d'avant le retrait. Une inscription ancienne, stockée par son chemin hôte
absolu, n'est située que par le montage qui l'expose. Relire la correspondance enregistrée après le retrait la perdrait.

### D2 — Une inscription sans montage est lisible

[Décision] L'inventaire valide le chemin relatif sans exiger de montage. Pour une racine unique, le contrôle est inchangé.

### D3 — Le retrait est écrit avant la lecture du registre

[Décision] Un nom inconnu reste refusé avant toute lecture. Tout échec de la lecture qui suit laisse le retrait acquis et
donne une liste absente, distincte d'une liste vide. La cause n'est pas affichée : elle peut porter un chemin.

### D4 — Aucune liste partielle

[Décision] Une inscription illisible refuse la liste entière, comme pour la migration : elle peut appartenir au montage
retiré, et une liste partielle passerait pour complète.

## Qualification des capacités

Qualifiée pour le registre local, sous Windows et Linux. Non supportée pour PostgreSQL : la ligne neutre le dit.

## Vérification

Rouge avant correction : les trois tests nouveaux de `DockerRuntimeBootstrapTest` échouent, le premier avec une liste vide
pour deux projets inscrits. Puis `mvnw -pl minos-cli,minos-application -am test` et `run_gates.py --fast`.
Non mesuré : le retrait sur un Docker Desktop réel.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| distribution-docker › Le retrait d'un montage nomme les projets encore inscrits | Projets inscrits sous le montage | D1, D2 | 1.1, 1.2 | `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#removingAMountNamesTheProjectsStillRegisteredUnderIt`, `minos-storage/src/test/java/com/minos/storage/local/registry/ProjectMountMigrationTest.java#aTableListsTheProjectsOfItsMountsAndThoseNoMountExposes` |
| idem | Registre illisible | D3, D4 | 1.1, 1.2 | `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#anUnreadableRegistryIsReportedWithoutAPathAndTheMountStaysRemoved`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#aRemovalStandsWhenTheProjectsCannotBeListed` |
| idem | Projets stockés dans PostgreSQL | D3 | 1.1, 1.2 | `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#projectsStoredInPostgresqlAreReportedAsNotListed` |

## Questions ouvertes

Aucune.
