# Capacité `controle-tenant-heberge` — dossier durable

Spec de référence : [openspec/specs/controle-tenant-heberge/spec.md](../../../../openspec/specs/controle-tenant-heberge/spec.md)
· Relevé au commit `64d131e4` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] Le plan de contrôle hébergé (opt-in, SEC-0071) authentifie chaque appel, autorise par rôle, garde une
chaîne d'audit HMAC qu'aucun refus ne peut corrompre, borne ce qu'un appelant refusé peut y écrire, refuse une
chaîne altérée à la lecture et ne laisse aucune panne de puits externe changer le résultat d'un appel. Acteurs :
les membres d'un tenant (OWNER, ADMIN, CONTRIBUTOR, VIEWER, AUDITOR), l'opérateur qui lit le journal serveur.
Hors périmètre : le transport réseau du plan de contrôle. Seul magasin implémenté : un fichier chiffré
(`FileHostedControlPlaneStore`).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3 |
| Séquence nominale et refus | V1 |
| Activité ou décision | V4 ; objet nommé par un refus à la lecture : V12 de [persistance-snapshots](persistance-snapshots.md) |
| Domaine | V2 |
| États | Non applicable : seul un espace de travail change d'état (`ACTIVE` vers `ARCHIVED`, sans retour), hors des exigences |
| Persistance | V6 |
| Packages | Non applicable : le moteur tient dans le seul package `com.minos.hosted` ; V3 situe les autres modules |
| Cas d'utilisation | V5 |
| Déploiement | Non applicable : `HostedControlPlaneService` vit dans le processus de la surface et n'ouvre aucune écoute réseau |
| Contexte externe | Non applicable : aucun système externe n'est appelé ; le puits d'audit fourni par défaut est sans effet |

### Comment une mutation est-elle authentifiée, autorisée et auditée, et que devient un refus ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un refus ne corrompt jamais la
chaîne d'audit », « Les refus chaînés sont bornés en octets », « Tout refus laisse une trace et reste un refus
d'autorisation », « Un jeton à clé retirée est un échec d'authentification », « L'identifiant de requête est
validé après l'autorisation », « Une panne d'un puits d'audit externe ne change pas le résultat d'un appel »

```mermaid
sequenceDiagram
  autonumber
  participant F as "TeamControlPlane (façade)"
  participant S as "HostedControlPlaneService / HostedMembershipService"
  participant A as "HostedAuthorizationService"
  participant I as "HmacHostedIdentityProvider"
  participant ST as "HostedControlPlaneStore"
  participant SK as "HostedAuditSink"
  F->>S: grantMember(jeton, requestId, principal, rôle)
  S->>A: authorizeMutation(MEMBER_WRITE)
  A->>I: authenticate(jeton)
  alt jeton invalide ou clé retirée
    A-->>F: échec d'authentification, aucun événement chaîné
  end
  A->>ST: find puis HostedAuditChain.verify
  alt chaîne altérée ou tenant absent
    A-->>F: refus fail-closed
  end
  alt rôle sans la permission
    A->>A: recordDenial (identifiant borné)
    alt budget de refus chaînés disponible
      A->>ST: append DENIED, save
    else budget épuisé ou échec d'écriture
      A->>SK: publishUnchained (journalisé)
    end
    A-->>F: refus d'autorisation
  else autorisé
    A->>A: valider requestId (invalide : requête invalide, sans événement)
    S->>ST: append ALLOWED, save (version attendue)
    S->>SK: publish après commit (panne contenue)
    S-->>F: succès
  end
```

`HostedAuthorizationService` (`minos-engine/src/main/java/com/minos/hosted/HostedAuthorizationService.java`)
authentifie, recharge et vérifie la chaîne, puis autorise. Un refus chaîné est admis tant que les refus déjà
chaînés et le candidat restent sous le quart de la limite d'octets du magasin et sous un débit de 10 refus par minute et par membre (V4) ;
au-delà, ou si l'écriture échoue, le refus est publié non chaîné et journalisé. La façade `TeamControlPlane` ne
décide rien : elle relaie le moteur.

### De quoi un tenant est-il fait ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « La lecture de l'audit et du plan
de rétention exige la permission du rôle », « Une chaîne d'audit stockée altérée est refusée à la lecture »

```mermaid
classDiagram
  direction LR
  class HostedTenantState {
    <<record>>
    tenantId
    version
    auditSequence
    auditAnchorHash
  }
  class HostedPrincipal {
    <<record>>
    principalId
  }
  class HostedRole {
    <<enumeration>>
    OWNER
    ADMIN
    CONTRIBUTOR
    VIEWER
    AUDITOR
  }
  class HostedPermission {
    <<enumeration>>
    MEMBER_WRITE
    AUDIT_READ
    RETENTION_MANAGE
  }
  class SharedWorkspace {
    <<record>>
    workspaceId
  }
  class HostedProjectBinding {
    <<record>>
  }
  class HostedAuditEvent {
    <<record>>
    sequence
    outcome
    chaining
    previousHash
    hash
  }
  class HostedRetentionPolicy {
    <<record>>
    maxAuditEvents
  }
  HostedTenantState "1" *-- "1..1024" HostedPrincipal : members
  HostedTenantState "1" *-- "0..512" SharedWorkspace : workspaces
  HostedTenantState "1" *-- "0..*" HostedAuditEvent : auditEvents
  HostedTenantState "1" *-- "1" HostedRetentionPolicy
  HostedPrincipal --> HostedRole
  HostedRole --> "1..*" HostedPermission : accorde
  SharedWorkspace "1" *-- "0..128" HostedProjectBinding : bindings
```

`HostedTenantState` (`minos-engine/src/main/java/com/minos/hosted/HostedTenantState.java#HostedTenantState`)
vérifie à la construction le lien de chaque hash au précédent, des séquences strictement croissantes et l'ancre ;
la contiguïté des séquences et les HMAC sont vérifiés par
`minos-engine/src/main/java/com/minos/hosted/HostedAuditChain.java#verify`. `HostedPermission` est abrégée aux trois permissions citées
par la spec. Chaque `HostedAuditEvent` porte le hash du précédent et un HMAC ; un refus non chaîné est authentifié
sur sa valeur persistée.

### Quelles parties portent le plan de contrôle hébergé ?

Type : flowchart (composants, adaptation UML) · Portée : existant vérifié · Exigences : « La façade de l'équipe ne prend
aucune décision de sécurité », « Une panne d'un puits d'audit externe ne change pas le résultat d'un appel »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    CLI["TeamCommand (CLI)"]
    API["LocalMinosTeamApi (API Java)"]
    MCP["MinosApplicationMcpBackend (MCP, lecture)"]
  end
  subgraph eq["Équipe hébergée"]
    TCP["TeamControlPlane (minos-application)"]
    SVC["HostedControlPlaneService (minos-engine)"]
    AUT["HostedAuthorizationService"]
    CH["HostedAuditChain"]
  end
  subgraph pers["Persistance et secrets"]
    ST["FileHostedControlPlaneStore (minos-storage)"]
    K["EnvironmentHostedTenantKeyProvider"]
    F[("MINOS_HOME/hosted-control-plane")]
  end
  ID["HmacHostedIdentityProvider"]
  SK["HostedAuditSink (sans effet par défaut)"]
  CLI --> TCP
  API --> TCP
  MCP --> TCP
  TCP --> SVC
  SVC --> AUT
  AUT --> CH
  AUT --> ID
  SVC -->|"port HostedControlPlaneStore"| ST
  ST --> F
  ST -->|"clé de chiffrement"| K
  ID -->|"clé de signature"| K
  CH -->|"clé d'audit"| K
  SVC --> SK
```

Les trois surfaces passent par `minos-application/src/main/java/com/minos/application/team/TeamControlPlane.java`, qui
relaie `minos-engine/src/main/java/com/minos/hosted/HostedControlPlaneService.java`. Le moteur ne connaît que des ports ;
le magasin et le fournisseur de clés sont câblés par la composition. Sans fournisseur de clés, le plan de contrôle est
absent et la surface répond que le mode équipe est désactivé.

### Un refus est-il ajouté à la chaîne d'audit ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Les refus chaînés sont bornés en
octets », « Le champ de ressource d'un refus est borné », « Tout refus laisse une trace et reste un refus
d'autorisation »

```mermaid
flowchart TD
  A["Permission refusée à un appelant authentifié"] --> B{"Identifiant de ressource sûr ?"}
  B -->|oui| C["Identifiant gardé"]
  B -->|non| D["invalid: suivi du SHA-256 de la valeur"]
  C --> E{"Budget en nombre de la rétention ?"}
  D --> E
  E -->|épuisé| N["publishUnchained : refus journalisé, tenant inchangé"]
  E -->|disponible| F{"Octets des refus et du candidat au-delà du quart de la limite du magasin ?"}
  F -->|oui| N
  F -->|"non, ou aucune limite déclarée"| G{"Moins de 10 refus chaînés par minute pour ce membre ?"}
  G -->|non| N
  G -->|oui| H["append DENIED puis enregistrement à la version attendue"]
  H --> I{"Enregistrement réussi ?"}
  I -->|non| N
  I -->|oui| J["publishAfterCommit"]
  N --> R["Refus d'autorisation rendu à l'appelant"]
  J --> R
```

Toutes les branches finissent par le même refus : la trace peut manquer dans la chaîne, jamais le refus. L'admission est
décidée par `minos-engine/src/main/java/com/minos/hosted/HostedAuthorizationService.java#admitsChainedDenial`, le débit par
`minos-engine/src/main/java/com/minos/hosted/HostedDenialThrottle.java#tryAcquire`. Le débit par membre n'est pas décrit par
la spec (E5).

### Que peut faire chaque rôle ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « La lecture de l'audit et
du plan de rétention exige la permission du rôle »

```mermaid
flowchart LR
  OW(["OWNER"])
  AD(["ADMIN"])
  CO(["CONTRIBUTOR"])
  VI(["VIEWER"])
  AU(["AUDITOR"])
  subgraph cp["Plan de contrôle d'un tenant"]
    R(["Lire tenant, espaces de travail et membres"])
    W(["Créer ou archiver un espace, lier un projet"])
    M(["Accorder ou révoquer un membre"])
    T(["Émettre un jeton"])
    P(["Lire, fixer et appliquer la rétention"])
    L(["Lire l'audit"])
    K(["Faire tourner la clé"])
  end
  VI --> R
  AU --> R
  AU --> L
  CO --> R
  CO --> W
  AD --> R
  AD --> W
  AD --> M
  AD --> T
  AD --> P
  AD --> L
  OW -->|"tout ce que peut ADMIN"| AD
  OW --> K
```

La table des permissions est `minos-engine/src/main/java/com/minos/hosted/HostedRole.java`. Accorder ou révoquer exige en
plus de couvrir le rôle visé (`minos-engine/src/main/java/com/minos/hosted/HostedRole.java#canGovern`) : un ADMIN ne touche pas à
un OWNER. L'amorçage d'un tenant précède tout rôle et se fait sans jeton. Le MCP n'offre que les lectures, sans le plan
de rétention.

### Comment un tenant est-il conservé sur disque ?

Type : erDiagram (UML, entité-relation) · Portée : existant vérifié · Exigences : « Les chaînes d'audit existantes restent
vérifiables », « Une chaîne d'audit stockée altérée est refusée à la lecture »

```mermaid
erDiagram
  ENVELOPPE_MHT ||--|| TENANT : "chiffre (AES-256-GCM)"
  TENANT ||--|{ MEMBRE : contient
  TENANT ||--o{ ESPACE : contient
  TENANT ||--o{ EVENEMENT_AUDIT : enchaine
  ESPACE ||--o{ LIAISON_PROJET : contient
  ENVELOPPE_MHT {
    string tenantId "en clair, authentifié"
    string keyId "en clair, authentifié"
    bytes nonce "12 octets"
  }
  TENANT {
    string tenantId PK
    long version "concurrence optimiste"
    long auditSequence
    string auditAnchorHash
    int maxAuditEvents "rétention"
  }
  MEMBRE {
    string principalId PK
    string role
  }
  ESPACE {
    string workspaceId PK
    string status
  }
  LIAISON_PROJET {
    string projectId PK
    string snapshotId
  }
  EVENEMENT_AUDIT {
    long sequence PK
    string outcome
    string keyId
    string previousHash
    string hash
  }
```

Un tenant est un seul fichier `<tenantId>.mht`, réécrit en entier et remplacé de façon atomique, avec un verrou
`<tenantId>.lock` (`minos-storage/src/main/java/com/minos/storage/local/store/FileHostedControlPlaneStore.java`). Les noms
d'entités sont ceux du diagramme, les attributs ceux du code, abrégés. Chaque événement garde l'identifiant de sa clé :
une clé retirée sert encore à vérifier les événements qu'elle a signés.

Une chaîne dont la structure est altérée est refusée à la lecture par `altered hosted audit chain`, tout autre champ
invalide par `invalid hosted tenant payload`. Le domaine distingue les deux par son exception
(`minos-engine/src/main/java/com/minos/hosted/HostedAuditChainException.java#HostedAuditChainException`) ; le fichier
du tenant reste inchangé.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Un refus ne corrompt jamais la chaîne d'audit | tous | V1 | `minos-engine/src/test/java/com/minos/hosted/HostedAuditResourceIdCanonicalFormTest.java`, `minos-engine/src/test/java/com/minos/hosted/HostedAuditChainCanonicalFormTest.java#anEventAlteredAfterTheFactIsStillRejected`, `minos-engine/src/test/java/com/minos/hosted/HostedControlPlaneServiceTest.java#rejectsPersistedAuditEventWithInvalidHmac` | couverte |
| Les chaînes d'audit existantes restent vérifiables | chaîne antérieure déjà corrompue : non testée | V2, V6 | `minos-engine/src/test/java/com/minos/hosted/HostedAuditChainCanonicalFormTest.java#aCanonicalChainedEventKeepsTheHmacOfEveryPreviousVersion`, `minos-engine/src/test/java/com/minos/hosted/HostedUnchainedRefusalIdentityTest.java#chainedEventsKeepThePersistedHmacFormOfTheExistingHistory` | partielle |
| Le champ de ressource d'un refus est borné | tous | V1, V4 | `minos-engine/src/test/java/com/minos/hosted/HostedRefusalResourceIdTest.java#anOversizedIdentifierBecomesABoundedDeterministicStandIn`, `minos-engine/src/test/java/com/minos/hosted/HostedRefusalResourceIdTest.java#controlCharactersInsideTheIdentifierNeverReachTheAudit`, `minos-engine/src/test/java/com/minos/hosted/HostedRefusalResourceIdTest.java#aRefusedCallerCannotMakeTheRecordedRefusalGrowWithItsInput` | couverte |
| Les refus chaînés sont bornés en octets | tous, sur la mesure du code (E1) | V1, V4 | `minos-storage/src/test/java/com/minos/storage/local/store/HostedDenialByteBudgetTest.java#aViewerCannotExhaustTheByteLimitAndBlockAuthorizedMutations`, `minos-engine/src/test/java/com/minos/hosted/HostedDenialByteBudgetPortTest.java#aDeclaredByteLimitCapsTheBytesOfChainedRefusalsAtAQuarterOfIt`, `minos-engine/src/test/java/com/minos/hosted/HostedUnchainedRefusalTraceTest.java#unchainedRefusalIsJournaledEvenWithTheEmbeddedNoopSink` | couverte |
| Tout refus laisse une trace et reste un refus d'autorisation | code d'erreur API d'un refus dû à un échec de persistance non testé | V1, V4 | `minos-engine/src/test/java/com/minos/hosted/HostedRefusalTraceTest.java#anIoFailureWhileSavingTheRefusalStillRefusesAndLeavesAnUnchainedTrace`, `minos-engine/src/test/java/com/minos/hosted/HostedRefusalTraceTest.java#aRealConcurrentWriterBetweenLoadAndSaveStillYieldsATracedRefusal`, `minos-api/src/test/java/com/minos/api/LocalMinosTeamApiTest.java#aRefusalIsReportedAsAccessDeniedWhateverTheCallerSuppliedAndTheTenantStaysReadable` | partielle |
| Un identifiant invalide d'un appelant autorisé reste une requête invalide | tous | V1 | `minos-engine/src/test/java/com/minos/hosted/HostedAuthorizedInvalidIdentifierTest.java#anOwnerWithAnInvalidIdentifierIsRejectedAsAnInvalidRequestWithoutARefusalEvent`, `minos-engine/src/test/java/com/minos/hosted/HostedAuthorizedInvalidIdentifierTest.java#aCallerWithoutRightsPresentingTheSameInvalidIdentifierIsRefusedAndTraced` | couverte |
| Un jeton à clé retirée est un échec d'authentification | tous | V1 | `minos-engine/src/test/java/com/minos/hosted/HostedKeyRotationRefusalTest.java#aMutationWithATokenOfARetiredKeyIsAnAuthenticationFailureWithoutAnyChainedEvent`, `minos-engine/src/test/java/com/minos/hosted/HostedKeyRotationRefusalTest.java#theJournalOfRetiredKeyTokensIsBoundedAndNamesNeitherTheTokenNorAPrincipal`, `minos-engine/src/test/java/com/minos/hosted/HostedKeyRotationRefusalTest.java#eventsAuthenticatedBeforeTheRotationStayVerifiableWithTheRetiredKey` | couverte |
| Une chaîne d'audit stockée altérée est refusée à la lecture | tous | V2, V6 | `minos-engine/src/test/java/com/minos/hosted/HostedAuditChainTamperingTest.java#permutedEventsAreRefused`, `minos-engine/src/test/java/com/minos/hosted/HostedAuditChainTamperingTest.java#anEventOfAnotherTenantIsRefused`, `minos-storage/src/test/java/com/minos/storage/local/store/FileHostedControlPlaneStoreRefusalTest.java#refusesAStoredAuditChainWhoseMiddleEventWasRemoved`, `minos-storage/src/test/java/com/minos/storage/local/store/FileHostedControlPlaneStoreRefusalTest.java#refusesAStoredAuditChainWhoseEventsWerePermuted`, `minos-storage/src/test/java/com/minos/storage/local/store/FileHostedControlPlaneStoreRefusalTest.java#refusesAPayloadTheDomainRejects` | couverte |
| La lecture de l'audit et du plan de rétention exige la permission du rôle | tous (absence d'événement vérifiée pour VIEWER seulement) | V2, V5 | `minos-engine/src/test/java/com/minos/hosted/HostedReadPermissionTest.java#aViewerCannotReadTheAuditTrail`, `minos-engine/src/test/java/com/minos/hosted/HostedReadPermissionTest.java#anAuditorReadsTheAuditTrailButNotTheRetentionPlan` | couverte |
| L'identifiant de requête est validé après l'autorisation | tous | V1 | `minos-engine/src/test/java/com/minos/hosted/HostedRequestIdAndSinkFailureTest.java#aCallerWithoutRightsAndAnInvalidRequestIdIsRefusedAndTraced`, `minos-engine/src/test/java/com/minos/hosted/HostedRequestIdAndSinkFailureTest.java#anAuthorizedCallerWithAnInvalidRequestIdStillGetsAnInvalidRequestWithoutEvent` | couverte |
| Une panne d'un puits d'audit externe ne change pas le résultat d'un appel | tous | V1, V3 | `minos-engine/src/test/java/com/minos/hosted/HostedRequestIdAndSinkFailureTest.java#aSinkRuntimeFailureNeverTurnsACommittedMutationIntoAFailure`, `minos-engine/src/test/java/com/minos/hosted/HostedRequestIdAndSinkFailureTest.java#aSinkRuntimeFailureNeverTurnsARefusalIntoAnotherError` | couverte |
| La façade de l'équipe ne prend aucune décision de sécurité | tous (« sans journal propre » : affirmé par la Javadoc seulement) | V1, V3 | `minos-application/src/test/java/com/minos/application/team/TeamControlPlaneTest.java#propagatesTheRefusalOfTheEngineUnchanged`, `minos-application/src/test/java/com/minos/application/team/TeamControlPlaneTest.java#letsTheEngineAuthorizeBeforeItRefusesAMissingInput` | couverte |

Aucun test n'est sauté sans Docker : les magasins sont en mémoire ou sur `@TempDir`.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | La spec borne les refus chaînés par « la taille encodée du tenant après ajout » avec une réserve ; le code compare la somme des octets estimés des refus chaînés et du candidat au quart de la limite, sans calculer la taille du tenant | `minos-engine/src/main/java/com/minos/hosted/HostedAuthorizationService.java#admitsChainedDenial` | [Décision] Spec précisée par le changement `completer-les-vues-des-capacites`, en vigueur à son archivage |
| E3 | L'exigence sur la lecture cite l'ADR 0035, remplacé par SEC-0071 | `docs/project/history/adr/0035-opt-in-tenant-control-plane-with-external-keys.md` | [Décision] Spec corrigée par le changement `completer-les-vues-des-capacites`, en vigueur à son archivage |
| E4 | Le Purpose ne parle que des refus ; plusieurs exigences (lecture, identifiant de requête, puits, façade) dépassent ce périmètre | `openspec/specs/controle-tenant-heberge/spec.md` | [Proposition] Élargir le Purpose (édition directe permise) |
| E5 | Le code limite aussi les refus chaînés à 10 par minute, par tenant et par membre ; la spec ne décrit que les budgets en octets et en nombre | `minos-engine/src/main/java/com/minos/hosted/HostedDenialThrottle.java#tryAcquire` | [Décision] Spec précisée par le changement `completer-les-vues-des-capacites`, en vigueur à son archivage |

## Questions ouvertes

Aucune.
