# Capacité `installeur-windows` — dossier durable

Spec de référence : [openspec/specs/installeur-windows/spec.md](../../../../openspec/specs/installeur-windows/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318`
(2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; vue V9 et deux exigences
ajoutées sur la base `245520876` (2026-12-30).

## Objet et périmètre

[Exigence] L'installeur Windows (Inno Setup, gabarit `packaging/windows/minos-installer.iss.template`) affiche
une progression honnête de chaque étape de configuration, sans secret ni texte libre, et le désinstalleur retire
l'instance Docker, l'intégration Codex et le menu Démarrer sans perdre de données hors purge, en journalisant et
en annonçant tout échec. Acteurs : l'utilisateur qui installe ou désinstalle ; les scripts PowerShell de
configuration. Il conserve les
réglages ajoutés à `config/minos.properties`. Hors périmètre : le contenu de la page Docker.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3 |
| Séquence nominale et refus | V2, V5 |
| Activité ou décision | V1, V6, V7, V8, V9 |
| Domaine | Non applicable : du Pascal Script et du PowerShell ; le seul enregistrement propre, `TSetupStepRow`, est décrit sous V4 |
| États | V4 |
| Persistance | Non applicable : aucun schéma ; le registre Windows et les fichiers d'état des intégrations sont dans V1, V3 et V6 |
| Packages | Non applicable : la capacité vit hors du reactor Maven et n'ajoute aucune dépendance entre packages |
| Cas d'utilisation | Non applicable : deux usages, installer et désinstaller, chacun déroulé dans une vue (V1, V2) |
| Déploiement | Couvert par [la vue de déploiement natif](../deployment-native.md) |
| Contexte externe | V3 (Docker Engine, clients IA) |

### Que se passe-t-il après la copie des fichiers, et où l'installation s'arrête-t-elle en cas d'échec ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « L'état final
d'une étape découle du code de sortie », « Une rangée de progression par étape de configuration sélectionnée »

```mermaid
flowchart TD
  A["PrepareToInstall : ExtractMinosPayload, update-installation.ps1"] -->|échec| A1["message rendu par PrepareToInstall, version précédente restaurée s'il y en avait une, arrêt"]
  A --> B["ssPostInstall : BuildSetupStepRows (sauf smoke)"]
  B --> C["ConfigureRuntimeSettings : configure-runtime-settings.ps1"]
  C -->|échec| C1["rangée runtime en échec, MsgBox, autres rangées non exécutées"]
  C --> D["PersistInstallerRegistry"]
  D --> E["ConfigureSelectedMcpBackend : switch-mcp-backend.ps1 -ProgressPath"]
  E -->|"code non nul"| E1["StopSetupProgress en échec, cause lue dans backend-switch.log, MsgBox, RevertRuntimeSettingsToLocal"]
  E --> F["ConfigureMcpClients : configure-mcp-clients-setup.ps1"]
  F -->|échec| F1["MsgBox avec diagnostic mcp-clients.log"]
  F --> G["MarkSetupStepsNotRun : rangées restantes non exécutées"]
  E1 --> G
```

Le déroulé est celui de `CurStepChanged(ssPostInstall)` dans le gabarit. Pendant `switch-mcp-backend.ps1`, un
minuteur (`SetTimer`, 250 ms) relit le fichier de progression écrit par les scripts selon le protocole fermé ;
l'état final de chaque rangée découle du code de sortie (`FinishSetupStepGroup`). Le script de bascule écrit
`BEGIN`, `COMMIT` ou `ROLLBACK` dans `backend-switch.log` : en cas d'échec, l'ancien backend est conservé ou
restauré.

### Comment le désinstalleur retire-t-il l'instance Docker sans perdre de données ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « La désinstallation retire le
projet Compose de l'instance Docker », « Sans purge, aucune donnée Docker n'est supprimée », « Un échec de
retrait Docker est journalisé et annoncé », « La purge retire les images MINOS inutilisées »

```mermaid
sequenceDiagram
  autonumber
  actor U as "Utilisateur"
  participant I as "Désinstalleur Inno (CurUninstallStepChanged)"
  participant R as "remove-docker-instance.ps1"
  participant D as "Docker Engine"
  I->>I: usUninstall : RemoveMcpClientIntegrations, RemoveMinosFromUserPath
  I->>U: PromptForUserDataRemoval (Non par défaut, rien en silencieux)
  I->>R: usPostUninstall : -ComposeProject [-Purge -RemoveImages] -LogPath
  alt Docker indisponible
    R-->>I: code 3
    I->>I: LogScriptOutput
    alt backend enregistré différent de docker
      I->>I: sortie sans message
    else backend docker
      I->>U: SuppressibleMsgBox
    end
  else Docker disponible
    R->>D: conteneurs du projet (filtre label), volumes et images si purge
    alt un retrait refusé
      R-->>I: code 1, étape en échec au journal
      I->>I: LogScriptOutput
      I->>U: SuppressibleMsgBox
    else succès
      R-->>I: code 0
      I->>I: LogScriptOutput
    end
  end
  I->>I: RemoveMinosProgramPayload, DeleteMinosUserData si purge
```

Le désinstalleur appelle `docker/scripts/remove-docker-instance.ps1`
(`packaging/windows/minos-installer.iss.template#RemoveManagedDockerInstance`) avec Windows PowerShell 5.1, recopie son journal dans
celui de la désinstallation, puis n'annonce l'échec que hors code 0 et hors mode silencieux. Le code 3 (Docker absent) reste silencieux
quand le poste n'a jamais utilisé le backend Docker (`packaging/windows/minos-installer.iss.template#RemoveManagedDockerInstance`) : voir
l'écart E2.

### Quelles parties l'installeur met-il en jeu, et qui parle à qui ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigences : « Les scripts
signalent leurs étapes par un protocole fermé », « La désinstallation retire le projet Compose de l'instance Docker »,
« La désinstallation retire le bloc Codex borné par les marqueurs MINOS »

```mermaid
flowchart LR
  subgraph DIST["Distribution"]
    ISS["minos-installer.iss.template"]
    UPD["update-installation.ps1"]
    CRS["configure-runtime-settings.ps1"]
    SW["switch-mcp-backend.ps1"]
    CDM["configure-docker-mcp.ps1"]
    M30["configure-m30-docker-services.ps1"]
    CMS["configure-mcp-clients-setup.ps1"]
    CDX["configure-codex-mcp.ps1"]
    RDI["remove-docker-instance.ps1"]
  end
  PF["fichier de progression"]
  DE["Docker Engine (externe)"]
  AI["Clients IA (externes)"]
  ISS -->|"installe"| UPD
  ISS --> CRS
  ISS -->|"-ProgressPath"| SW
  ISS -->|"-ProgressPath"| CMS
  ISS -->|"désinstalle"| RDI
  ISS -->|"désinstalle"| CDX
  SW --> CDM
  CDM --> M30
  SW --> PF
  CDM --> PF
  M30 --> PF
  CMS --> PF
  PF -->|"minuteur"| ISS
  CDM --> DE
  RDI --> DE
  M30 -->|"PostgreSQL et Ollama gérés"| DE
  CMS --> AI
```

L'installeur ne parle jamais lui-même à Docker ni aux clients : il lance des scripts et lit leur code de sortie. Le
fichier de progression est le seul canal de retour pendant l'exécution. Quatre scripts y écrivent ; `runtime` n'a pas
d'émetteur, sa rangée est pilotée par l'installeur (écart E4). La configuration de Codex à l'installation passe aussi par
`scripts/install/configure-mcp-clients-setup.ps1`.

### Par quels états passe une rangée de progression ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences : « L'état final d'une étape découle du code
de sortie », « Une rangée de progression par étape de configuration sélectionnée », « Un pourcentage n'est affiché que
s'il est fourni par l'outil »

```mermaid
stateDiagram-v2
  [*] --> pending : AddSetupStepRow
  pending --> running : ligne state=running
  pending --> skipped : ligne state=skipped
  running --> running : nouveau pourcentage
  running --> done : ligne state=done, ou code 0
  running --> failed : code non nul
  pending --> unreported : code 0, jamais signalée
  pending --> failed : code non nul, aucune rangée en cours
  pending --> notrun : étape précédente en échec
  done --> failed : code non nul après la dernière étape
  skipped --> failed : code non nul après la dernière étape
  done --> [*]
  skipped --> [*]
  failed --> [*]
  unreported --> [*]
  notrun --> [*]
```

Une rangée est un `TSetupStepRow` : identifiant, groupe, libellé, état et pourcentage. Les scripts ne peuvent demander que
`running`, `done` ou `skipped` ; `failed`, `unreported` et `notrun` ne viennent que de l'installeur
(`packaging/windows/minos-installer.iss.template#FinishSetupStepGroup`, `#MarkSetupStepsNotRun`). `skipped` désigne une
étape réutilisée : le runtime Docker de même version est repris tel quel. Sans pourcentage, la barre d'une étape en cours
est indéterminée (`#RenderSetupStepRow`).

### Comment la progression remonte-t-elle d'un script à la page d'installation ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Les scripts signalent leurs étapes par
un protocole fermé », « La progression est lue sans rediriger la sortie des scripts », « La progression ne contient aucun
secret et laisse le mode smoke inchangé »

```mermaid
sequenceDiagram
  autonumber
  participant I as "Installeur Inno"
  participant T as "Minuteur, 250 ms"
  participant S as "Script de configuration"
  participant F as "minos-setup-progress.txt"
  I->>F: StartSetupProgress : supprimer l'ancien fichier
  I->>T: SetTimer
  I->>S: Exec avec -ProgressPath
  loop chaque étape
    S->>S: Write-SetupProgress
    alt étape, état ou pourcentage hors vocabulaire
      S->>S: rien n'est écrit
    else valeur admise
      S->>F: MINOS-PROGRESS step, state, percent
    end
  end
  loop chaque tic
    T->>F: ApplySetupProgressFile : relire tout le fichier
    alt ligne non terminée, hors grammaire ou sans rangée
      T->>T: ligne ignorée, ni affichée ni journalisée
    else ligne valide
      T->>I: SetSetupStepState
    end
  end
  S-->>I: code de sortie
  I->>T: KillTimer
  I->>F: dernière lecture, puis suppression
  I->>I: FinishSetupStepGroup selon le code
```

Le vocabulaire est contrôlé deux fois : à l'écriture par `scripts/install/switch-mcp-backend.ps1#Write-SetupProgress` et
ses copies, à la lecture par `packaging/windows/minos-installer.iss.template#ParseSetupProgressLine`. Un chemin, une URL
ou un secret ne peut donc pas atteindre la page. En mode smoke, `BuildSetupStepRows` et les fonctions de configuration
sortent avant toute action.

### Dans quels cas la désinstallation retire-t-elle le bloc Codex, et dans quels cas le garde-t-elle ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « La désinstallation
retire le bloc Codex borné par les marqueurs MINOS »

```mermaid
flowchart TD
  A["RemoveMcpClientIntegrations : configure-codex-mcp.ps1 -Action Uninstall"] --> B{"fichier d'état ?"}
  B -->|"absent"| M{"bloc entre marqueurs MINOS ?"}
  B -->|"mode cli"| C["Uninstall-Cli : entrée gérée retirée, entrée préexistante gardée"]
  C --> M
  B -->|"mode toml"| T{"bloc présent, empreinte égale à celle de l'état ?"}
  B -->|"sans mode connu"| Q{"empreinte enregistrée, différente de celle du bloc ?"}
  Q -->|"non"| X["avertissement : une entrée Codex CLI peut rester"]
  Q -->|"oui"| W["avertissement, rien n'est retiré"]
  X --> M
  X --> L
  T -->|"bloc absent"| E["fichier d'état supprimé"]
  T -->|"bloc modifié depuis l'installation"| W
  T -->|"empreinte égale"| R["sauvegarde, puis retrait du bloc"]
  M -->|"non"| N["config.toml inchangé"]
  M -->|"oui"| R
  W --> L["journal de désinstallation"]
```

Une section `[mcp_servers.minos]` sans marqueurs n'est jamais touchée. Un bloc géré que l'utilisateur a modifié est gardé
avec un avertissement (`scripts/install/configure-codex-mcp.ps1#Uninstall-Toml`), cas que la spec ne nomme pas (écart E5).
Un état sans mode connu passe par `scripts/install/configure-codex-mcp.ps1#Uninstall-UnknownMode`.
`packaging/windows/minos-installer.iss.template#RemoveMcpClientIntegrations` recopie chaque avertissement dans le journal
de désinstallation.

### Quelle case Codex est cochée ou désactivée à l'ouverture de la page « Clients IA » ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Une seule case Codex est présentée comme déjà
configurée »

```mermaid
flowchart TD
  A["les deux Codex sont détectés"] --> B{"état Codex géré, pour cette installation ?"}
  B -->|"non"| N["deux cases décochées et actives"]
  B -->|"oui"| M{"mode enregistré ?"}
  M -->|"cli"| C["Codex CLI cochée et verrouillée, Desktop décochée et désactivée"]
  M -->|"toml"| D["Codex Desktop cochée et verrouillée, CLI décochée et désactivée"]
  M -->|"absent ou inconnu"| N
  N --> S{"l'utilisateur coche les deux ?"}
  S -->|"oui"| R["Suivant refusé, il peut décocher"]
  S -->|"non"| P["Suivant passe"]
  R --> S
  C --> P
  D --> P
```

Codex CLI et Codex Desktop partagent une seule intégration MINOS. Le mode vient de `codex-mcp-integration.json`, lu par
`scripts/install/detect-mcp-clients.ps1#Get-ManagedCodexMode` ; les cases sont posées par
`packaging/windows/minos-installer.iss.template#SetMcpAvailability`, puis `#ReserveCodexRow`. Le refus de deux cases Codex
ne concerne ainsi que des cases que l'utilisateur peut décocher.

### Que fait la configuration de Codex Desktop selon le bloc et l'état trouvés ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Configurer Codex Desktop enregistre son mode »

```mermaid
flowchart TD
  A["configure-codex-mcp.ps1 -Mode desktop"] --> B{"section MINOS dans config.toml ?"}
  B -->|"sans marqueurs"| X["refus, config.toml et état inchangés"]
  B -->|"absente"| W["sauvegarde, bloc écrit, état toml"]
  B -->|"marquée, périmée"| W
  B -->|"marquée, conforme"| M{"mode de l'état ?"}
  M -->|"toml"| K["rien à écrire"]
  M -->|"état absent, autre mode ou sans mode"| S["état toml seul réécrit"]
```

Le setup vérifie ensuite que l'état porte le mode choisi. Le mode se lit par
`scripts/install/configure-codex-mcp.ps1#Get-StateMode`, qui accepte un état sans mode.

### Quel stockage et quelles lignes écrit un passage de l'installeur ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le stockage ne change que par un choix explicite », « L'installeur conserve les réglages qu'il ne gère pas »

```mermaid
flowchart TD
  A["passage sur un minos.properties"] --> L{"fichier lisible par MINOS ?"}
  L -->|"non"| R["refus, fichier inchangé"]
  L -->|"oui, ou absent"| C{"stockage choisi ?"}
  C -->|"oui"| E["clés de stockage remplacées"]
  C -->|"non"| D{"base gérée par Docker ?"}
  D -->|"dossier natif, oui"| N["local"]
  D -->|"dossier Docker, oui"| K["services gérés reconduits"]
  D -->|"dossier Docker, base non gérée"| R
  D -->|"sinon"| G["stockage enregistré, ou local sans fichier"]
  E --> W["écrire les clés gérées puis les lignes conservées"]
  N --> W
  K --> W
  G --> W
```

Les lignes que l'écrivain ne gère pas ne passent par aucune de ces branches : elles sont recopiées par
`scripts/install/configure-runtime-settings.ps1#Get-PreservedPropertiesLines` et ses copies. La configuration Docker garde
une copie du fichier jusqu'à l'enregistrement (`docker/scripts/configure-docker-mcp.ps1#Restore-SettingsBackup`). L'installeur ne transmet un
stockage que depuis une page affichée (`packaging/windows/minos-installer.iss.template#StorageChosen`).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| La désinstallation retire le projet Compose de l'instance Docker | 1/2 (le « compose down » testé est celui d'un script que le désinstalleur n'appelle pas) | V2, V3 | `scripts/install/verify-docker-instance-removal.ps1`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#removalScriptAndCodexCleanupPassTheirVerifiersUnderWindowsPowerShell`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#uninstallerRemovesTheComposeProjectBeforeTheProgramFilesAndTheData` | partielle |
| Sans purge, aucune donnée Docker n'est supprimée | 1/1 | V2 | `scripts/install/verify-docker-instance-removal.ps1#Removal without purge removed a volume`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#removalScriptAndCodexCleanupPassTheirVerifiersUnderWindowsPowerShell` | couverte |
| Un échec de retrait Docker est journalisé et annoncé | 3/3 ; l'annonce n'est vérifiée que sur le texte du gabarit | V2 | `scripts/install/verify-docker-instance-removal.ps1#A refused volume removal did not log the failure verdict`, `scripts/install/verify-docker-instance-removal.ps1#An unavailable Docker daemon was not logged`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java`, `scripts/install/verify-installer-template.ps1` | partielle |
| La désinstallation retire le bloc Codex borné par les marqueurs MINOS | 5/5 | V3, V6 | `scripts/install/verify-codex-mcp-integration.ps1#Codex block bounded by the MINOS markers remained after an uninstall without state file`, `scripts/install/verify-codex-mcp-integration.ps1#User-modified managed Codex TOML block was overwritten`, `scripts/install/verify-codex-mcp-integration.ps1#Uninstall changed an unmanaged`, `scripts/install/verify-codex-mcp-integration.ps1#left an unexpected Codex configuration`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#removalScriptAndCodexCleanupPassTheirVerifiersUnderWindowsPowerShell` | couverte |
| La purge retire les images MINOS inutilisées | 2/2 | V2 | `scripts/install/verify-docker-instance-removal.ps1#Image removal removed an image another instance still uses`, `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java` | couverte |
| Le dossier vide du menu Démarrer est retiré | 1/1 (contrôle du texte du gabarit, pas du retrait réel) | — | `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#uninstallerRemovesTheComposeProjectBeforeTheProgramFilesAndTheData` | couverte |
| Une rangée de progression par étape de configuration sélectionnée | 2/3 (« Installeur construit » : manuel uniquement) | V1, V4 | `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#stepLabelNamesTheStepAndLeavesTheStateToTheBar`, `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#rowsAreCreatedOnlyForSelectedStepsAndNeverInSmokeMode` | partielle |
| Les scripts signalent leurs étapes par un protocole fermé | 3/3 | V3, V5 | `scripts/install/test_setup_progress.py#test_emitter_writes_only_the_closed_vocabulary`, `scripts/install/test_setup_progress.py#test_emitter_without_progress_path_writes_nothing`, `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#scriptsEmitOnlyStepsTheInstallerDisplays` | couverte |
| La progression est lue sans rediriger la sortie des scripts | 1/1 (absence d'affichage du reste du fichier non assertée) | V1, V5 | `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#progressIsReadByATimerWithoutRedirectingTheScripts` | couverte |
| L'état final d'une étape découle du code de sortie | 1/1 (contrôle du texte du gabarit) | V1, V4 | `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#finalStateFollowsTheExitCode` | couverte |
| Un pourcentage n'est affiché que s'il est fourni par l'outil | 1/1 ; « seul Ollama émet un pourcentage » et barre indéterminée non assertés | V4 | `scripts/install/test_setup_progress.py#test_ollama_percent_is_read_only_when_printed` | partielle |
| La progression ne contient aucun secret et laisse le mode smoke inchangé | 2/2 (le test cité par le scénario ne contrôle que l'ASCII, voir E3) | V5 | `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#scriptsEmitOnlyStepsTheInstallerDisplays`, `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#rowsAreCreatedOnlyForSelectedStepsAndNeverInSmokeMode` | couverte |
| Une seule case Codex est présentée comme déjà configurée | 6/6 ; la page n'est contrôlée que sur le texte du gabarit, jamais dans un installeur lancé | V7 | `scripts/install/verify-mcp-client-preflight.ps1#AlreadyManaged should be`, `scripts/install/verify-installer-template.ps1#ReserveCodexRow` | partielle |
| Configurer Codex Desktop enregistre son mode | 3/3 | V8 | `scripts/install/verify-codex-mcp-integration.ps1#did not record the toml mode`, `scripts/install/verify-codex-mcp-integration.ps1#A compatible Codex block with a state of` | couverte |
| Un nom de serveur MCP personnalisé vaut pour toute la configuration | 3/3 | — | `scripts/install/verify-codex-mcp-integration.ps1#Unexpected Codex tables for the server name`, `scripts/install/verify-mcp-client-backend-routing.ps1#under a custom server name` | couverte |
| L'installeur conserve les réglages qu'il ne gère pas | 4/4 | V9 | `scripts/install/test_runtime_settings_storage.py#test_the_settings_added_by_hand_survive_two_passes`, `scripts/install/test_runtime_settings_storage.py#test_an_absent_or_empty_file_gives_local_storage`, `scripts/install/test_runtime_settings_storage.py#test_the_managed_services_writer_keeps_the_hand_settings`, `scripts/install/test_runtime_settings_storage.py#test_a_file_that_is_not_utf8_is_refused_and_left_as_it_is` | couverte |
| Le stockage ne change que par un choix explicite | 12/12 ; l'installeur n'est contrôlé que sur son texte | V9 | `scripts/install/test_runtime_settings_storage.py#test_without_an_explicit_choice_the_storage_is_kept`, `scripts/install/test_runtime_settings_storage.py#test_an_explicit_local_choice_removes_the_postgresql_keys_only`, `scripts/install/test_runtime_settings_storage.py#test_the_managed_docker_database_is_never_kept_in_the_native_home`, `scripts/install/test_runtime_settings_storage.py#test_the_docker_configuration_keeps_the_managed_storage_and_the_hand_settings`, `scripts/install/test_runtime_settings_storage.py#test_the_docker_configuration_refuses_to_replace_an_unmanaged_database`, `scripts/install/test_runtime_settings_storage.py#test_a_failed_docker_configuration_restores_the_settings`, `scripts/install/verify-installer-template.ps1#StorageChosen`, `scripts/install/test_runtime_settings_storage.py#test_a_password_in_clear_follows_the_storage`, `scripts/install/test_runtime_settings_storage.py#test_the_docker_writers_drop_a_password_in_clear`, `scripts/install/test_runtime_settings_storage.py#test_the_managed_database_keeps_its_user_database_and_schema`, `scripts/install/test_runtime_settings_storage.py#test_a_killed_configuration_is_repaired_by_the_next_one`, `scripts/install/test_runtime_settings_storage.py#test_a_failed_start_after_a_local_choice_keeps_local`, `scripts/install/test_runtime_settings_storage.py#test_the_storage_is_read_as_the_filter_reads_it` | partielle |

Exécution : les tests Java tournent dans les jobs `Verify` de `pr-ci.yml` ; ceux qui lancent les vérificateurs
PowerShell portent `@EnabledOnOs(WINDOWS)` et ne s'exécutent que sur le job Windows. `test_setup_progress.py`
tourne dans le job `invariants` et sur Windows. `verify-installer-template.ps1` ne tourne que par la construction
de la distribution et par `windows-in-place-upgrade.yml` (filtré par chemins), pas sur chaque PR.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le scénario « Ordre dans le désinstalleur » attend un `compose down` avec profils ; le test lit `mcp-lifecycle.ps1`, alors que le désinstalleur appelle `remove-docker-instance.ps1`, qui retire par filtre de label sans `compose down` | `minos-app/src/test/java/com/minos/packaging/UninstallCleanupContractTest.java#lifecycleUninstallStopsTheProfileServicesAndKeepsTheExternalVolumes`, `docker/scripts/remove-docker-instance.ps1#com.docker.compose.project` | [Proposition] Aligner le scénario sur le script réellement appelé, par un changement |
| E2 | Un code 3 (Docker absent) n'est pas annoncé quand le backend enregistré n'est pas Docker ; la spec demande d'annoncer tout échec hors mode silencieux | `packaging/windows/minos-installer.iss.template#RemoveManagedDockerInstance` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |
| E3 | Le scénario « Fonctions d'émission sans texte libre » cite `M29InstallerBackendLifecycleContractTest`, qui ne contrôle que l'ASCII ; la signature est vérifiée par un autre test | `minos-app/src/test/java/com/minos/packaging/M29InstallerBackendLifecycleContractTest.java` | [Proposition] Corriger la référence du scénario |
| E4 | La rangée `runtime` est pilotée par l'installeur, sans émetteur du protocole ; la spec ne le dit pas | `minos-app/src/test/java/com/minos/packaging/InstallerSetupProgressContractTest.java#scriptsEmitOnlyStepsTheInstallerDisplays` | Aucun : cohérent avec la spec, à préciser au prochain changement |
| E5 | L'exigence sur le bloc Codex demande son retrait sans condition ; le script garde un bloc géré modifié depuis l'installation et émet un avertissement | `scripts/install/configure-codex-mcp.ps1#Uninstall-Toml` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |

## Questions ouvertes

- Le scénario « Installeur construit » n'est prouvé que manuellement : faut-il une trace automatisée (capture du
  journal d'installation en mode silencieux) ?
