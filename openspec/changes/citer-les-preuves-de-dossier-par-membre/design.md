# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-QUA-32 de l'audit `docs/project/audits/2026-11-15/`. Les six citations du constat ont été corrigées par
`completer-les-vues-des-capacites` ; la cause demeure.

## État vérifié au HEAD

[Existant vérifié] au commit `13af5ebb1`. Mesures lues par script, sans exécution des auto-tests.

| Fait | Preuve |
|---|---|
| Les membres ne sont lus que dans les lignes de la traçabilité | `scripts/docs/check-capability-dossiers.py:485` |
| `path:line` est une forme admise par la règle 6 | docstring de `scripts/docs/check-capability-dossiers.py` |
| Pour un fichier autre que Java, Kotlin, Python et JavaScript, le membre est cherché comme mot entier | `member_problem` du même script |
| Le guide propose encore `chemin:ligne` dans un dossier | `docs/developer/openspec-detailed-uml.md:106` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Forme d'une preuve de dossier | `openspec/config.yaml` : `chemin#membre` plutôt que `chemin:ligne` | guide et gate : les deux | groupes 1 et 3 |

## Exigences couvertes

`controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier : D1 à D4.

## Objectifs et non-objectifs

Objectif : une preuve de dossier ne périme plus par simple insertion de lignes. Non-objectif : juger ce que la preuve prouve.

## Responsabilités et frontières des composants

Deux règles dans `check-capability-dossiers.py`, qui réutilisent `CODE`, `proof_members` et `member_problem`.

## Sections non applicables

Modèle de domaine, persistance, transactions, sécurité, observabilité, performance, migration : non applicables, le gate
lit des fichiers du dépôt et rend un verdict.

## Contrats d'interface

Un refus s'écrit avec le dossier, sa ligne et la citation ; code 1. La forme `path:line` disparaît de la règle 6.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Que lit le gate dans un dossier ? | Qualité et gouvernance | `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier | dossier `controles-de-fusion` |
| Activité ou décision | flowchart (activité) | Quand une citation est-elle refusée ? | Qualité et gouvernance | idem | dossier `controles-de-fusion` |
| Séquence nominale et refus | — | Non applicable : gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Que lit le gate dans un dossier ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; pointillé : cible · Exigences : `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier

```mermaid
flowchart LR
  subgraph DOS["Dossier de capacité"]
    TR["Traçabilité"]
    VU["Vues"]
    EC["Écarts et autres sections"]
  end
  G["check-capability-dossiers.py"]
  SRC["Fichiers cités du dépôt"]
  G -->|"chemins et membres"| TR
  G -.->|"lignes interdites, membres"| VU
  G -.->|"lignes interdites, membres"| EC
  G -->|"définitions"| SRC
```

La traçabilité reçoit aussi l'interdiction des lignes ; seules les lectures nouvelles sont en pointillé.

### Quand une citation est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier

```mermaid
flowchart TD
  C(["Texte entre accents graves, hors bloc de code"]) --> F{"Nom de fichier suivi de deux-points et d'un nombre ?"}
  F -->|"oui"| KO(["Refusée, dossier et ligne"])
  F -->|"non"| M{"Forme chemin#membre ?"}
  M -->|"non"| OK(["Acceptée"])
  M -->|"oui"| D{"Une seule définition ?"}
  D -->|"oui"| OK
  D -->|"non"| KO
```

Une adresse avec port ou une étiquette d'image n'est pas un nom de fichier : elle est acceptée.

## Décisions

- **D1.** [Décision] Interdire les lignes plutôt que vérifier que la ligne existe : une ligne décalée d'un rang existe toujours, ce contrôle n'aurait refusé aucune des six citations du constat.
- **D2.** [Décision] Conversion : un membre pour Java, Kotlin, Python et JavaScript ; ailleurs (YAML, POM, PowerShell, Dockerfile, Inno Setup, Markdown), un identifiant présent dans le fichier (clé, fonction, nom d'étape, titre). Chaque citation est relue au moment d'être convertie ; une preuve devenue fausse est corrigée, pas seulement réécrite.
- **D3.** [Décision] Un nom de fichier se reconnaît à une extension qui commence par une lettre, ou à un chemin de `REPO_PATH`. Formes non lues, à écrire dans la docstring : une ligne citée sans accents graves, ou en toutes lettres (« ligne 12 »).
- **D4.** [Décision] Les blocs de code, diagrammes compris, sont hors de la règle.

- **D5.** [Décision] Un membre cité dans un fichier absent est refusé partout dans le dossier : il ne désigne aucune définition. Hors de la traçabilité, rien ne le disait.
- **D6.** [Décision] Une ligne sans son fichier (`:98`) et un membre sans son chemin (`#membre`) ne sont pas lus : la première se confond avec un port. Les neuf lignes abrégées des dossiers sont converties comme les autres, en chemin complet ; la limite est écrite dans la docstring, le guide et la page des gates.
- **D7.** [Décision] Un hôte à nom de domaine suivi d'un port, sans schéma (`hote.exemple:5432`), ressemble à un fichier et à sa ligne : il est refusé. Aucun dossier n'en cite ; avec son schéma (`postgresql://…`), il est accepté.

## Relecture des citations (2026-12-24, commit `f46b6014f`)

Le recomptage donne 99 citations de ligne dans 17 dossiers : 90 avec leur fichier, que le gate refuse, et 9 abrégées
(`:98`, `:114`…). Chacune a été ouverte et rapportée à la phrase qui la cite. Décompte après conversion : 0.

### Preuves qui ne prouvaient pas la phrase

| Dossier | Ancienne citation | Défaut | Correction |
|---|---|---|---|
| `analyse-git` (E3) | `GitIntelligenceTrustTest.java:202` | ligne vide d'un autre test | `anUnreadableOwnerFailsClosedWithADistinctMessage` |
| `chaine-de-livraison` (version des plugins) | `pom.xml:206` | règle de version de Java | `requirePluginVersions` |
| `confinement-code-non-fiable` (qualification en CI) | `check-current-docs.py:171` | fonction qui liste les lignes, sans rien exiger | `require_sandbox_qualification_on_every_verify` |
| `decouverte-et-negociation` (E5) | `M29DockerAdministrationContractTest.java:228` | assertion sur `rust-analyzer` | méthode de test qui porte l'assertion `target/scip-targetroot` |
| `decouverte-et-negociation` (E5) | `ScipJavaProcessPlanFactory.java:216` | contrôle du classpath | `targetRoot` |
| `frontieres-de-modules` (couverture des classes déplacées) | `check-jacoco.py:71` | scope `explorer-surface` | `SCOPES`, scope `project-resolution` |
| `installation-des-providers` (E5) | `ScipJavaMavenOfflineTest.java:117` | test des désignations relatives ou absentes | `theHomeDirectoryItsAncestorsMinosHomeAndSystemDirectoriesAreRefused` |

### Affirmations fausses corrigées

| Dossier | Ancienne citation | Affirmation | Fait relu | Correction |
|---|---|---|---|---|
| `frontieres-de-modules` (traçabilité, E6) | `check-jacoco.py:71` | `check-polyglot-provider-consistency.py` n'apparaît dans aucun workflow | `check-post-mne.py` le lance (`ACTIVE_MILESTONE_GATES`) et `pr-ci.yml` lance son `--self-test`, qui évalue d'abord le dépôt | E6 clos ; la ligne reste `partielle` : aucun gate ne garde l'absence de l'ancien emplacement |
| `socle-d-execution` (E1) | `qualify-docker-release.sh:303` | il n'existe pas de fixture Python | `fixtures/python/python-simple` existe | la fixture existe, la qualification ne l'utilise pas |
| `controle-tenant-heberge` (domaine) | `HostedTenantState.java:10` | le constructeur vérifie la contiguïté de la chaîne | il vérifie les liens de hash, la croissance stricte et l'ancre ; `HostedAuditChain.verify` vérifie la contiguïté et les HMAC | phrase réécrite, les deux membres cités |
| `distribution-docker` (images) | `compose-mcp.prod.yaml:31` | les services de l'image de requête n'exécutent que `java` ou `sh` | `minos-mcp` a pour point d'entrée `sleep infinity` | `java`, `sh` ou `sleep` |
| `surfaces-publiques` (références de projet) | `ProjectResolver.java:49-56` | `ProjectResolver.publicMessage()` | la méthode est celle de `ProjectResolver.ResolutionException` | nom complet |

Les scénarios de specs cités par titre (`frontieres-de-modules`, `stockage-prive-et-secrets`) gardent ce titre après
l'archivage de `completer-les-vues-des-capacites`, qui en réécrit le corps.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Un identifiant cherché comme mot entier dans un YAML ne dit pas où il se trouve : précision moindre, stabilité meilleure.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py`, `python scripts/docs/check-capability-dossiers.py`, puis `run_gates.py --fast`.

Résultats du 2026-12-24, sous Windows :

| Contrôle | Résultat |
|---|---|
| Auto-test avant correction (1.1) | rouge : 11 échecs sur 47 tests, cas de ligne citée et de membre absent hors traçabilité ; le cas des citations admises passe |
| Auto-test après correction (1.2) | vert, 47 tests |
| Copie sans l'appel de `check_members` | rouge, 3 tests |
| Copie sans l'appel de `check_line_citations` | rouge, 4 tests |
| `check-capability-dossiers.py` avant conversion | code 1, 90 citations refusées |
| `check-capability-dossiers.py` après conversion | code 0, 23 dossiers |
| `check-archived-change-links.py`, `check-current-docs.py` | code 0 |
| `run_gates.py --fast` | 33 gates sur 33 |
| `openspec validate --all --strict` | aucun échec |

Non exécuté : l'auto-test sous Linux, que seul le job `invariants` prouve.

## Documentation durable à mettre à jour

Dossiers de capacité, `docs/developer/openspec-detailed-uml.md`, `docs/developer/quality-gates.md`, `.claude/rules/documentation.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un dossier de capacité ne cite aucune ligne de fichier | Ligne citée dans la table des écarts | D1, D3 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#test_rule10_refuses_a_line_cited_in_the_gaps_table` |
| idem | Membre absent hors de la traçabilité | D5 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#test_rule9_refuses_a_member_absent_outside_the_traceability` |
| idem | Citations admises | D3, D4 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#test_rules9_and_10_accept_the_other_citations`, `scripts/docs/test_check_capability_dossiers.py#test_rules9_and_10_ignore_code_blocks` |
| idem | Dépôt réel | D2 | 2.1, 2.2 | `python scripts/docs/check-capability-dossiers.py`, code 0 le 2026-12-24 |

## Questions ouvertes

Aucune.
