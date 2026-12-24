# Capacité `journalisation` — dossier durable

Spec de référence : [openspec/specs/journalisation/spec.md](../../../../openspec/specs/journalisation/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] Les journaux de MINOS restent observables (les erreurs des bibliothèques atteignent stderr) sans
fuite (aucun chemin absolu ni cause d'échec de fichier dans un WARNING), et stdout reste réservé au protocole
MCP (ARCH-0017). Acteurs : l'opérateur qui lit stderr, un client MCP qui lit stdout. Hors périmètre : les
journaux serveur du plan de contrôle hébergé, au-delà de leur entrée dans la liste nominative.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V4 |
| Séquence nominale et refus | V1, V3 |
| Activité ou décision | V2, V6 |
| Domaine | Non applicable : une entrée de journal est un texte écrit une fois, que MINOS ne relit jamais |
| États | V5 |
| Persistance | V4, V5 (un fichier texte par échec, sans schéma ni relation) |
| Packages | Non applicable : trois classes de diagnostic réparties dans trois modules, déjà situées par V4 |
| Cas d'utilisation | Non applicable : aucune commande ni outil ne lit le journal ; l'opérateur l'active par un réglage |
| Déploiement | Non applicable : tout s'exécute dans le processus de la surface, sans service de collecte |
| Contexte externe | Non applicable : aucun journal n'est envoyé hors du poste |

### Où va une erreur émise par une bibliothèque dans le jar ombré ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Les erreurs des bibliothèques
atteignent stderr dans le livrable »

```mermaid
sequenceDiagram
  autonumber
  participant LIB as "Bibliothèque (SDK MCP, JGit)"
  participant SLF as "SLF4J 2 (jar ombré)"
  participant JUL as "java.util.logging"
  participant ERR as "stderr"
  participant OUT as "stdout (JSON-RPC MCP)"
  LIB->>SLF: LoggerFactory.getLogger(..).error(..)
  alt fournisseur JULServiceProvider présent (slf4j-jdk14)
    SLF->>JUL: enregistrement
    JUL->>ERR: message de la bibliothèque
  else aucun fournisseur
    SLF->>ERR: avertissement No SLF4J providers, message perdu
  end
  Note over OUT: rien d'autre que le protocole n'y est écrit
```

Le livrable embarque un seul fournisseur SLF4J, `slf4j-jdk14` (`minos-app/pom.xml#slf4j-jdk14`), qui renvoie vers
`java.util.logging`, donc vers stderr. La branche « aucun fournisseur » est celle que le test d'intégration
interdit : elle rendrait les erreurs des bibliothèques muettes.

### Comment un échec de récupération de fichiers est-il journalisé sans fuite ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « Un message de
récupération de fichiers ne contient ni chemin absolu ni cause », « Un journal ne concatène jamais un chemin »,
« La cause d'un journal n'est transmise que par une liste nominative »

```mermaid
flowchart TD
  A["Échec d'E/S pendant une récupération (RunDirectoryRetention, ProviderResidueReclamation)"] --> B["RecoveryLogMessages.of(action, racine, cible, échec)"]
  B --> C{"cible sous la racine gérée et différente d'elle ?"}
  C -->|oui| D["chemin relatif joint par /"]
  C -->|non| E["outside the managed root"]
  D --> F["MINOS could not action 'chemin': ClasseDeLException"]
  E --> F
  F --> G["LOGGER.log(WARNING, texte), sans cause"]
  H["check-private-io.py (job invariants)"] -.->|"refuse un chemin concaténé ou une cause hors liste nominative"| G
```

Le texte est composé par `RecoveryLogMessages`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/workspace/RecoveryLogMessages.java#of`) : chemin
relatif à la racine gérée, nom simple de la classe de l'exception, jamais le message de l'exception. Le gate
`scripts/architecture/check-private-io.py` refuse statiquement un chemin concaténé dans un appel de journal et
toute cause transmise hors de la liste `scripts/architecture/private-io-allowlist.json`.

### Que devient un échec interne d'un outil MCP ?

Type : sequenceDiagram · Portée : existant vérifié par tests (`MinosMcpInternalFailureTraceTest`) · Exigences : changement
`tracer-les-echecs-internes-des-surfaces` › « La ligne de diagnostic d'un échec interne nomme son origine et une
référence », « Un journal privé indisponible ne change pas la réponse de la surface » (décision
[SEC-0084](../../adr/SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md))

```mermaid
sequenceDiagram
    participant C as Client MCP
    participant T as MinosMcpTools
    participant R as "InternalFailureTrace (domain)"
    participant J as "InternalFailureReporter (application) et InternalFailureJournal (engine)"
    C->>T: appel d'outil
    T->>T: le service lève une exception interne
    T->>J: report(outil, exception)
    J->>R: describe(...)
    R-->>J: référence, ligne, entrée
    alt journal actif et inscriptible
        J-->>T: entrée écrite dans son fichier
    else journal inactif
        J-->>T: ignorée, aucun fichier
    else journal indisponible
        J-->>T: abandonnée, signalée une fois
    end
    T->>T: "System.Logger WARNING (stderr)"
    T-->>C: "error: MINOS tool execution failed (ref ...)"
```

La réponse ne dépend d'aucune branche du journal. La référence relie la réponse, la ligne stderr et l'entrée privée.

### Quelles parties de MINOS journalisent, et par où ?

Type : flowchart (composants, adaptation UML) · Portée : existant vérifié · Exigences : « La ligne de diagnostic d'un
échec interne nomme son origine et une référence », « Le journal privé est écrit par les primitives d'E/S privées »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats, explorateur"]
    MCP["MinosMcpTools"]
    API["MinosApiSupport"]
    CLI["CliCommandSupport, MinosLauncher"]
    EXP["ExplorerDiagnostics"]
  end
  subgraph appl["Diagnostic partagé"]
    REP["InternalFailureReporter (minos-application)"]
    TR["InternalFailureTrace (minos-domain)"]
  end
  subgraph pers["Persistance et secrets (minos-engine)"]
    J["InternalFailureJournal"]
    PLS["PrivateLocalStorage, DurableAtomicFile"]
  end
  subgraph conf["Confinement et exécution"]
    REC["RecoveryLogMessages"]
  end
  FS[("MINOS_HOME/logs/internal-failures")]
  ERR["stderr (System.Logger)"]
  MCP --> REP
  API --> REP
  CLI --> REP
  EXP --> REP
  REP -->|"describe"| TR
  REP -->|"append"| J
  J --> PLS
  PLS --> FS
  MCP -->|"ligne WARNING"| ERR
  REC -->|"WARNING sans chemin absolu"| ERR
```

Toutes les surfaces passent par le même `InternalFailureReporter`
(`minos-application/src/main/java/com/minos/application/diagnostics/InternalFailureReporter.java`), donc par la même règle
de redaction. `InternalFailureJournal` ne connaît que `PrivateLocalStorage` et `DurableAtomicFile` pour écrire et purger
(`minos-engine/src/main/java/com/minos/io/InternalFailureJournal.java#append`). Le journal ne remplace pas stderr : il
s'y ajoute.

### Dans quels états le journal privé peut-il être ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences : « Le journal de diagnostic privé est
désactivé par défaut », « Le journal privé est borné en nombre d'entrées et en profondeur », « Un journal privé
indisponible ne change pas la réponse de la surface »

```mermaid
stateDiagram-v2
  [*] --> INACTIVE : réglage absent ou non reconnu
  [*] --> ACTIVE : réglage enabled
  INACTIVE --> INACTIVE : append ignoré, valeur non reconnue signalée une fois
  ACTIVE --> ACTIVE : entrée écrite, purge au-delà de 200 entrées
  ACTIVE --> ACTIVE : au-delà de 60 entrées par minute, entrée abandonnée
  ACTIVE --> UNAVAILABLE : échec d'écriture, signalé une fois
  UNAVAILABLE --> UNAVAILABLE : append ignoré
```

Les états sont ceux de l'énumération privée de
`minos-engine/src/main/java/com/minos/io/InternalFailureJournal.java`. L'état initial est fixé à la construction ; la
propriété `minos.diagnostic.log` l'emporte sur `MINOS_DIAGNOSTIC_LOG`. `UNAVAILABLE` est définitif pour l'instance :
aucune nouvelle tentative. L'abandon au-delà du débit est prouvé par
`minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#aBurstBeyondTheWindowBoundIsDroppedAndSaidOnceThenTheNextWindowWritesAgain`.

### Comment le gate juge-t-il un appel de journal ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un journal ne concatène jamais
un chemin », « La cause d'un journal n'est transmise que par une liste nominative »

```mermaid
flowchart TD
  A["Sources de production ; pour le plugin, règle du chemin seule"] --> B["Appels LOGGER.log de chaque fichier"]
  B --> C{"Une variable Path rendue en texte ?"}
  C -->|oui| X["Échec, aucune exception possible"]
  C -->|non| D{"Une cause transmise ou getMessage() ?"}
  D -->|non| OK["Appel accepté"]
  D -->|oui| E{"Nombre d'appels comparé au maximum de la liste"}
  E -->|"plus que le maximum, ou fichier absent"| Y["Échec : cause hors liste"]
  E -->|"égal"| OK
  E -->|"moins que le maximum"| Z["Échec : entrée obsolète, à abaisser"]
```

La règle vit dans `scripts/architecture/check-private-io.py#count_log_findings` et la comparaison dans
`scripts/architecture/check-private-io.py#check`. L'analyse est lexicale : un `Path` obtenu par un autre appel n'est pas vu,
et un nom de variable qui contient `relative` est tenu pour relatif. La liste
`scripts/architecture/private-io-allowlist.json` exige un maximum et une justification par entrée.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Les erreurs des bibliothèques atteignent stderr dans le livrable | 2/3 (stdout propre prouvé seulement sur l'image Docker de requête) | V1 | `minos-app/src/test/java/com/minos/packaging/ShadedJarLoggingIT.java#theShadedJarHasExactlyTheJulSlf4jProvider`, `minos-app/src/test/java/com/minos/packaging/ShadedJarLoggingIT.java#aLibraryErrorReachesStderrAndNeverStdout`, `scripts/ci/qualify-docker-release.sh#reply = json.loads(line)` | partielle |
| Un message de récupération de fichiers ne contient ni chemin absolu ni cause | 2/2 hors clause « aucune cause » (non assertée) | V2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/RecoveryLoggingTest.java#aRunThatCannotBeQuarantinedIsReportedByRelativeNameAndClass`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/RecoveryLoggingTest.java#anUnreadableResidueDirectoryIsReportedByRelativeNameAndClass`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/RecoveryLogMessagesTest.java#theMessageNamesTheRelativePathAndTheExceptionClassOnly` | partielle |
| Un journal ne concatène jamais un chemin | 2/2 | V2, V6 | `scripts/architecture/test_check_private_io.py#test_a_path_concatenated_into_a_log_message_fails_and_has_no_exception`, `scripts/architecture/test_check_private_io.py#test_a_relative_path_or_a_class_name_in_a_log_message_passes` | couverte |
| La cause d'un journal n'est transmise que par une liste nominative | 3/3 (le 3ᵉ par l'exécution du gate sur le dépôt) | V2, V6 | `scripts/architecture/test_check_private_io.py#test_a_cause_or_get_message_in_a_log_call_needs_a_nominative_entry`, `scripts/architecture/test_check_private_io.py#test_a_log_call_without_a_cause_passes_and_a_stale_entry_fails`, `scripts/architecture/check-private-io.py` | couverte |
| La ligne de diagnostic d'un échec interne nomme son origine et une référence | tous | V3, V4 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#theResponseAndTheStderrLineShareTheReferenceAndTheLineNamesTheOriginInMinosCode`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#stdoutStaysFreeOfAnythingButTheProtocolWhenATraceIsWritten`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#aMessageCarryingAPathAndATokenReachesNeitherTheResponseNorTheLine`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#aFailureWithoutAnyMinosFrameReportsAnUnknownOriginAndKeepsTheReference`, `minos-domain/src/test/java/com/minos/diagnostics/InternalFailureTraceTest.java#theOriginIsTheFirstMinosFrameOfTheRootCause`, `minos-domain/src/test/java/com/minos/diagnostics/InternalFailureTraceTest.java#withoutAnyMinosFrameTheOriginIsUnknownAndTheClassesAndReferenceRemain` | couverte |
| Le journal de diagnostic privé est désactivé par défaut | tous | V5 | `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#withoutTheSettingNothingIsCreated`, `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#anUnrecognisedValueWritesNothingAndIsReportedOnceWithoutBeingCopied` | couverte |
| Le journal privé reçoit la pile d'un échec interne sans chemin absolu ni secret | tous | V3 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#anEnabledJournalKeepsTheStackUnderTheReferenceOfTheStderrLine`, `minos-domain/src/test/java/com/minos/diagnostics/InternalFailureTraceTest.java#aSensitiveMessageIsWithheldFromTheEntryAndAFixedTextTakesItsPlace`, `minos-domain/src/test/java/com/minos/diagnostics/InternalFailureTraceTest.java#aMessageThatIsNotSensitiveIsKept`, `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#anEntryIsOnePrivateFileUnderThePrivateDirectoryWithTheReferenceOfTheTrace` | couverte |
| Le journal privé est borné en nombre d'entrées et en profondeur | tous | V5 | `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#theOldestEntriesAreRemovedBeyondTheBoundAndTheNewestRemain`, `minos-domain/src/test/java/com/minos/diagnostics/InternalFailureTraceTest.java#aDeepStackStopsAtTheBoundAndSaysHowManyFramesWereOmitted` | couverte |
| Le journal privé est écrit par les primitives d'E/S privées | tous (le garde par son exécution sur le dépôt, liste inchangée) | V4 | `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#anEntryIsOnePrivateFileUnderThePrivateDirectoryWithTheReferenceOfTheTrace`, `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#twoProcessesJournalingIntoTheSameHomeLeaveWholeEntriesUnderTheirOwnReferences`, `scripts/architecture/check-private-io.py` | couverte |
| Un journal privé indisponible ne change pas la réponse de la surface | tous (indisponibilité provoquée par un fichier à la place de `logs`, une protection d'écriture n'arrêtant pas son propriétaire sous POSIX) | V3, V5 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#anUnavailableJournalChangesNeitherTheResponsesNorTheDirectoryAndIsReportedOnce`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#anEnabledJournalOnAWriteProtectedHomeLeavesTheAnswersAndTheDirectoryUnchanged`, `minos-engine/src/test/java/com/minos/io/InternalFailureJournalTest.java#anUnavailableJournalDropsTheEntryReportsOnceAndNeverThrows` | couverte |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Les scénarios de récupération exigent « aucun enregistrement n'a de cause » ; l'outil de capture des tests ne lit que le message, jamais la cause | `minos-engine/src/test/java/com/minos/testsupport/LogCapture.java#warnings` | [Proposition] Faire exposer la cause par `LogCapture` et l'asserter vide |
| E3 | Le scénario « Le protocole MCP reste propre » vise le jar ombré ; la seule vérification ligne à ligne de stdout passe par l'image Docker de requête | `scripts/ci/qualify-docker-release.sh#reply = json.loads(line)` | [Proposition] Test sur le jar ombré nu |
| E4 | Le marqueur du scénario (`marqueur-d-essai`) diffère de celui du test (`erreur-de-bibliotheque-visible`) | `minos-app/src/test/java/com/minos/packaging/ShadedJarLoggingIT.java#MARKER` | Aucun : écart cosmétique |
| E5 | Le journal abandonne les entrées au-delà de 60 par minute et le signale une fois ; la spec demande une entrée pour chaque échec interne et ne mentionne pas ce débit | `minos-engine/src/main/java/com/minos/io/InternalFailureJournal.java#withinRate` | [Décision] Spec corrigée par le changement `completer-les-vues-des-capacites`, en vigueur à son archivage |

## Questions ouvertes

Aucune.
