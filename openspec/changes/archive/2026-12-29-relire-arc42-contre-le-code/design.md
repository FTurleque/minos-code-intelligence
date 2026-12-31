# Design

**Profil :** complet, parce que `scripts/docs/check-current-docs.py` gagne deux règles. La correction de prose seule serait
au profil court.

## Contexte

Motivation : `proposal.md` (Why). Le changement touche un gate Python, son auto-test intégré, sept sections arc42 et un
guide utilisateur. Aucun module Java, aucune surface publique.

## État vérifié au HEAD

Commit relu : 010973bbd. Les pages sont sous `docs/architecture/arc42/`.

| Fait | Preuve |
|---|---|
| Phrase de retour arrière sans condition | `08-concepts-transverses.md:136` |
| Snapshot écrit en V3, en V2 quand une chaîne n'est pas encodable en UTF-8 | `minos-storage/src/main/java/com/minos/storage/codec/KnowledgeSnapshotCodecs.java:36-42` |
| Schéma PostgreSQL plus récent refusé | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:61-62` |
| Le guide ne traite que PostgreSQL, hors de la section de mise à jour | `docs/user/production-installation.md:288`, section 13 à la ligne 506 |
| Les notes de version à venir décrivent déjà schéma 7 et `index-v3.bin` | `docs/user/release-notes/unreleased.md:5-17` |
| Une relation factuelle peut être construite sans `Evidence` ; le normaliseur SCIP en pose toujours une | `minos-domain` : `Relationship.java` ; `minos-provider-scip` : `ScipRelationshipNormalizer.java` |
| Une seule date pour douze sections | `docs/architecture/README.md:5` |
| Aucun gate ne lit les pages corrigées pour ces affirmations | recherche `arc42/` dans `scripts/`, hors historique |

Retour depuis la version en préparation (1.4.0), relevé dans les tags :

| Donnée | Écrit au HEAD | Lu par la 1.3.0 | Lu par la 1.2.0 |
|---|---|---|---|
| Snapshot local | V3 (V2 en repli) | oui | V1 et V2 seulement ; un V3 est refusé, déduit du code |
| Base PostgreSQL | schéma 7 | non, schéma 5 : sauvegarde | non, schéma 4 : sauvegarde |
| Index sémantique local | `index-v3.bin` | annoncé `MISSING`, à resynchroniser | annoncé `MISSING`, à resynchroniser |

La table des montages Docker (`project-paths.properties`, format 2) est refusée par une version qui ne la connaît pas
(`docs/user/docker-runtime.md`). La 1.3.0 lit les formats 1 et 2 ; la 1.2.0 n'accepte que le format 1 et lève « unsupported project path mapping format » (`ProjectPathMappingStore.java` dans chaque tag).

Précision relevée le 2026-12-29 : sous la 1.2.0, `minos index`, même avec `--force-full`, lit d'abord le snapshot actif
(`ProjectIndexStateReconciler`) et refuse donc un pointeur V3. Réindexer ne répare pas ce stockage : il faut la copie du
dossier de données, ou un dossier neuf. C'est déduit du code du tag, non exécuté. La 1.0.1 lit le schéma 1. Le guide
écrit ces conditions, et dit ce qui n'a pas été essayé.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « codec v2 » | 08:34, 08:102, 07:147 | `KnowledgeSnapshotCodecs` : V3 | renvoyer au dossier `persistance-snapshots`, sans numéro |
| « Advanced Installer » | 04:62, 07:13, 08:135 | `packaging/windows/minos-installer.iss.template` | écrire Inno Setup et jpackage |
| Parité Docker « non acquise » ou « en cours » | 02:62, 07:16, 07:100 | SEC-0074 : Docker n'exécute aucun provider | décrire Docker comme un backend de requête |
| Providers « futurs » | 03:28 ; 03 § 3.4 et 07 § 7.2 n'en dessinent que deux | `docs/developer/generated/product-facts.md` : sept qualifiés | renvoyer au catalogue généré |
| scip-java montré en natif sous Windows | 07 § 7.2 | SEC-0074 : voie WSL2 | corriger la vue |
| « ni un serveur HTTP » | 01:19 | ARCH-0082 : explorateur local sur la boucle locale | nommer l'exception |
| Liste des modules sans `minos-explorer` | 04 § 4.2 | reactor de 14 modules | compléter |
| Empreintes et état d'index attribués à `minos-application` | 08:106-107 | `minos-storage` : `FileProjectFingerprintSnapshotStore`, `FileIndexStateStore` | corriger le module |
| `DEFINITIONS`, `IMPLEMENTATIONS`, `CALL_RELATIONSHIPS` | 12:11 | énumération `IndexerCapability` | reprendre les vrais noms |
| `PARTIAL` | 12:34 | énumération `ResolutionStatus` | `PARTIALLY_RESOLVED` |
| « toute relation porte une `Evidence` » | 01:54, 02:CM-3, 04:PA-3 | `Relationship.java` | exigée d'une relation non factuelle, posée par le normaliseur SCIP pour le factuel |
| « p50 = 3,88 ms » donné comme référence du jalon M15 | 01:58, 08:116 | aucun rapport versionné ne porte ces valeurs ; le banc `e1-in-memory-repeat` est décrit dans `docs/project/history/milestones/m0/RAPPORT_BACKEND_MEMOIRE_E1.md`, résultats locaux non versionnés | mesure ponctuelle, non rejouée, sans rapport versionné ; origine non affirmée |
| macOS présenté comme plateforme | 07:14 | qualification CI : Linux et Windows | dire « non qualifié » ou retirer |

Écarts trouvés pendant la relecture du 2026-12-29 (commit 37522a32f), corrigés dans les mêmes sections :

| Écart | Section | Source |
|---|---|---|
| L'export NEXUS décrit comme un fichier, avec `schemaVersion` | 03 § 3.3, 07 § 7.4, 08 | sortie standard ; le champ est `contractVersion` |
| La CLI JSON décrite comme « newline-delimited » | 03 § 3.3 | un document JSON par commande |
| `RelationshipDirection` présenté comme un champ de la relation | 08 | critère de recherche, absent de `Relationship` |
| Erreurs MCP décrites comme des erreurs JSON-RPC | 08 | `MinosMcpTools#toolError` : résultat `isError` |
| `minos doctor` annoncé avec l'état du snapshot | 08 | `DoctorCommand` ne le rend pas |
| « replay M14 » dans les tests Failsafe | 08 | aucun test `*IT.java` de ce type |
| Dossiers de `MINOS_HOME` inexacts, script de lancement Linux inexistant | 07 | `minos-storage`, `scripts/` |
| Handshake IDE annoncé avec `formatVersion` | 08 | `IdeCommand` : `protocolVersion` |
| `minos remote index` présenté comme utilisable | 03 § 3.2 et 3.4 | SEC-0070 : refusé sur tous les OS, seul `remote materialize` est utilisable |
| Glean présenté comme livré en option | 12 | aucun adaptateur dans le code |

L'en-tête de `docs/architecture/diagrams/deployment-native.md` disait remplacer des éléments périmés du § 7.2 : il est
corrigé, son diagramme ne l'est pas.

## Exigences couvertes

- `controles-de-fusion` › Le retour à une version antérieure est documenté avec ses conditions : D1, D2.
- `controles-de-fusion` › Les sections arc42 relues portent la date de leur relecture : D3.

## Objectifs et non-objectifs

Objectif : supprimer la promesse dangereuse et empêcher son retour. Non-objectif : prouver par script qu'une phrase
d'architecture est vraie ; aucune règle générale ne le peut.

## Responsabilités et frontières des composants

`check-current-docs.py` garde les faits des documents courants et s'appuie sur `literal_gate.py`. Il lit deux documents de
plus et sept en-têtes. Il reste sans dépendance hors bibliothèque standard. ARCH-0068 n'est pas concerné.

## Modèle de domaine et invariants

Non applicable : aucun type.

## Traitements et interactions

Voir la vue d'activité. Les deux validateurs s'ajoutent à la liste d'`evaluate()` ; l'auto-test rejoue cette même fonction.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

- Titre de section attendu : `## 13 bis. Revenir à une version antérieure`, comme « 2 bis » et « 8 bis » existants.
- La section va jusqu'au prochain titre de niveau 2. Elle nomme : `PostgreSQL` avec « sauvegarde », « snapshot », et
  « index sémantique ».
- Lien attendu dans la page 08 : vers `../../user/production-installation.md`, à l'ancre de ce titre. L'existence de
  l'ancre reste le travail de `check-archived-change-links.py`.
- Ligne de relecture : `> Relu contre le code le AAAA-MM-JJ, commit <7 à 40 chiffres hexadécimaux>.`
- Codes : 0 si tout est conforme, 1 sinon, message sur stderr avec le préfixe actuel du gate.

## Persistance et intégrité

Non applicable : aucun format modifié ; le changement décrit des formats existants.

## Transactions, concurrence et idempotence

Non applicable : lecture seule de fichiers suivis.

## Sécurité et isolation

La section du guide ne montre aucun mot de passe dans un exemple de sauvegarde : elle renvoie à l'outil de sauvegarde de
PostgreSQL et au fichier restreint déjà documenté.

## Erreurs et reprise

Section absente, en double ou incomplète : échec nommé. Aucun fichier n'est écrit.

## Observabilité

Message du gate : fichier, puis élément manquant ou interdit.

## Performance et mesure

Non applicable : neuf petits fichiers lus de plus.

## Compatibilité, migration et retour arrière

Annuler le changement remet l'ancienne prose ; aucun effet sur une installation.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quels fichiers le contrôle relie-t-il ? | Qualité et gouvernance, documentation | `controles-de-fusion` › les deux exigences | texte de la vue « Comment les documents, leurs liens et leurs preuves sont-ils tenus au dépôt ? » du dossier `controles-de-fusion` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un gate, la vue d'activité la remplace | — | — | — |
| Activité ou décision | flowchart (activité) | Quand le contrôle refuse-t-il ? | Qualité et gouvernance | `controles-de-fusion` › les deux exigences | branche ajoutée à la même vue du dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type public ni port | — | — | — |
| États | stateDiagram-v2 (UML) | Non applicable : aucun statut | — | — | — |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format modifié | — | — | — |
| Packages | flowchart (packages) | Non applicable : aucun module Java | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande | — | — | — |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus nouveau ; la vue 07 § 7.3 renvoie à `deployment-docker-connecte.md` | — | — | — |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | — | — | — |

### Quels fichiers le contrôle relie-t-il ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `controles-de-fusion` › Le
retour à une version antérieure est documenté avec ses conditions ; Les sections arc42 relues portent la date de leur
relecture

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    JOB["pr-ci.yml, job invariants"]
    GATE["check-current-docs.py"]
    LIB["literal_gate.py"]
    LINKS["check-archived-change-links.py"]
  end
  subgraph DOC["Documentation"]
    A08["arc42 08"]
    AUTRES["arc42 01, 02, 03, 04, 07, 12"]
    GUIDE["production-installation.md, 13 bis"]
  end
  JOB --> GATE
  JOB --> LINKS
  GATE --> LIB
  GATE -.->|"phrase interdite, renvoi, relecture"| A08
  GATE -.->|"relecture"| AUTRES
  GATE -.->|"trois données nommées"| GUIDE
  A08 -.->|"renvoie à"| GUIDE
  LINKS -->|"ancre existante"| A08
```

Les traits pointillés sont la cible. Le gate et son auto-test sont déjà câblés ; aucun workflow ne change.

### Quand le contrôle refuse-t-il ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux mêmes

```mermaid
flowchart TD
  D(["evaluate()"]) --> S{"Une seule section 13 bis ?"}
  S -->|"non"| KO(["Échec : fichier et élément nommés"])
  S -->|"oui"| E{"Sauvegarde PostgreSQL, snapshot et index sémantique dans cette section ?"}
  E -->|"non"| KO
  E -->|"oui"| P{"Page 08 : phrase interdite absente et renvoi présent ?"}
  P -->|"non"| KO
  P -->|"oui"| R{"Sept lignes de relecture bien formées ?"}
  R -->|"non"| KO
  R -->|"oui"| OK(["Conforme"])
```

Les trois données se cherchent dans la section, pas dans le guide entier : le guide parle déjà de PostgreSQL ailleurs.

## Décisions

### D1 — Le détail du retour arrière vit dans le guide utilisateur

[Proposition], retenue et réversible. L'opérateur lit `docs/user/`, pas arc42 ; un fait s'écrit une fois. Écarté : un
tableau dans la page 08.

### D2 — Règle structurée, bornée à la section

[Proposition], retenue. `literal_gate.check` avec mutations déclarées dans `STRUCTURED_MUTATIONS`. Écarté : un simple
`require` sur le guide, satisfait par une autre section. La section est bornée par les titres que rend `titles()`, pas par
`section_lines()`, qui lit aussi les blocs de code ; les autres règles qui emploient cette fonction ne changent pas. Cherché : `literal_gate.py` n'offre pas de lecture de section ;
quelques lignes de Python suffisent.

### D3 — Une date par section, sans prétendre à une preuve

[Décision] Le commit écrit est `37522a32f`, point de départ de ce changement sur la branche de campagne, qui reste dans
l'historique. Les commits locaux du changement ne sont pas cités : ils disparaissent quand le travail est réuni en un
commit. Une fusion de la campagne par « squash » ferait disparaître `37522a32f` lui aussi.

[Proposition], retenue. La date dit quand relire. Écarté : un gate qui périme la date après un délai, sans source pour le
seuil. La date unique de `docs/architecture/README.md` est remplacée par un renvoi aux sections.

## Qualification des capacités

Aucune capacité du produit ne change. Le guide dit ce qui a été vérifié et ce qui est déduit du code.

## Risques et compromis

- Une formulation voisine de la promesse passe le gate → le renvoi obligatoire mène quand même aux conditions.
- La section devient fausse au prochain format persisté → `lire-l-etendue-d-une-declaration` est prévenu dans la
  proposition ; la note de version reste la source par version.

## Vérification

`python scripts/docs/check-current-docs.py` et `--self-test`, `python scripts/docs/check-archived-change-links.py`,
`python scripts/docs/product-facts.py --check`, `python .claude/scripts/run_gates.py --fast` ; la série complète des gates
est lancée en fin de sprint sur le résultat intégré. Non vérifié : la lecture réelle d'un snapshot V3 par la 1.2.0, un
retour complet vers une version antérieure, l'installation d'un setup plus ancien par-dessus un plus récent, et la
restauration du PostgreSQL géré par Docker. Aucun gate ne prouve que les conditions écrites sont celles du code.

## Statut d'audit

AUD-DOC-01 : traité pour le retour arrière et pour les sections 01, 02, 03, 04, 07, 08 et 12. Les sections 06 et 10
relèvent de `prouver-les-scenarios-qualite`, les numéros d'ADR archivés de `citer-les-adr`.

## Documentation durable à mettre à jour

`docs/user/production-installation.md`, `docs/architecture/README.md`, sections arc42 01 à 04, 07, 08 et 12,
`docs/architecture/diagrams/deployment-native.md` (en-tête), `docs/developer/quality-gates.md`, dossier
`controles-de-fusion`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Le retour à une version antérieure est documenté avec ses conditions | Promesse sans condition | D2, activité | 1.1, 1.2 | `--self-test` : deux mutations de la page 08 |
| idem | Renvoi absent | D1, activité | 1.1, 1.2 | `--self-test` : mutation du lien affirmé par `require` |
| idem | Donnée oubliée dans la section | D2, activité | 1.1, 1.2 | `--self-test` : quatre mutations bornées à la section, une section vide précédée d'un exemple complet en bloc de code, et un cas accepté (`## ` dans un bloc de la section) |
| idem | Section absente ou en double | D2, activité | 1.1, 1.2 | `--self-test` : absente, en double, et montrée dans un bloc de code |
| idem | Dépôt conforme | composants | 1.3 | `python scripts/docs/check-current-docs.py` réussit |
| `controles-de-fusion` › Les sections arc42 relues portent la date de leur relecture | Ligne absente | D3, activité | 2.1, 2.4 | `--self-test` : sept mutations, une par page |
| idem | Date sans commit | D3 | 2.1, 2.4 | `--self-test` : sans commit ; aussi date impossible, commit trop court, ligne en double, ligne hors de l'en-tête |
| idem | Limite écrite | D3 | 2.5 | relecture de `docs/developer/quality-gates.md` ; aucun gate |

## Questions ouvertes

Aucune.
