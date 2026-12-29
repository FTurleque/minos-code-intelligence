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
`require` sur le guide, satisfait par une autre section. Cherché : `literal_gate.py` n'offre pas de lecture de section ;
quelques lignes de Python suffisent.

### D3 — Une date par section, sans prétendre à une preuve

[Décision] Le commit écrit est un commit de `main` : `df0fe505b`, ou le plus récent que la branche contient. Un commit local
de la campagne disparaît quand son travail est reporté en un commit.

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
`python scripts/docs/product-facts.py --check`, `python .claude/scripts/run_gates.py`. Non vérifié : la lecture réelle d'un
snapshot V3 par la 1.2.0.

## Documentation durable à mettre à jour

`docs/user/production-installation.md`, `docs/architecture/README.md`, sections arc42 01 à 04, 07, 08 et 12,
`docs/developer/quality-gates.md`, dossier `controles-de-fusion`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Le retour à une version antérieure est documenté avec ses conditions | Promesse sans condition | D2, activité | 1.1, 1.2 | `--self-test`, à écrire |
| idem | Renvoi absent | D1, activité | 1.1, 1.2 | `--self-test`, à écrire |
| idem | Donnée oubliée dans la section | D2, activité | 1.1, 1.2 | trois mutations, à écrire |
| idem | Section absente ou en double | D2, activité | 1.1, 1.2 | deux mutations, à écrire |
| idem | Dépôt conforme | composants | 1.3 | commande, à exécuter |
| `controles-de-fusion` › Les sections arc42 relues portent la date de leur relecture | Ligne absente | D3, activité | 2.1, 2.4 | sept mutations, à écrire |
| idem | Date sans commit | D3 | 2.1, 2.4 | mutation, à écrire |
| idem | Limite écrite | D3 | 2.5 | relecture de la page |

## Questions ouvertes

Aucune.
