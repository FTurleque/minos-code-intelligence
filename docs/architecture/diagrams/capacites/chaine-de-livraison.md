# Capacité `chaine-de-livraison` — dossier durable

Spec de référence : [openspec/specs/chaine-de-livraison/spec.md](../../../../openspec/specs/chaine-de-livraison/spec.md)
· Relevé au commit `64d131e4` (2026-11-03) ; vues complétées et relues au commit `1a8223318`
(2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ;
V6 et V7 relevées sur le commit `2ec445117` (2026-12-29) et le changement
`presenter-la-derniere-release-dans-les-pages-d-accueil` ;
V8 et V9 relevées sur le commit `4df97455e` (2026-12-30) et le changement
`annoncer-les-commandes-livrees-depuis-la-derniere-release` ;
V10 et V11 relevées sur le commit `0c09e773d` (2026-12-30) et le changement
`conserver-la-preuve-d-installation-hors-ligne`.

## Objet et périmètre

[Exigence] Ce que MINOS livre (jar ombré, images Docker, distribution Windows, plugin IntelliJ) conserve les
notices et licences de ses dépendances, se reconstruit à l'identique depuis le commit, porte une provenance
attestée, des sommes calculées sur les artefacts finals et une signature jamais présumée, et une release nominale
contient le plugin. Acteurs : le mainteneur qui publie, la CI qui contrôle, l'utilisateur qui vérifie un
artefact. Hors périmètre : la promotion humaine elle-même (`.claude/skills/minos-release-promotion/`).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2, V6, V8, V10 |
| Séquence nominale et refus | V4 (plugin et reprise d'une release) ; pour le reste, des scripts et workflows, l'activité remplace la séquence (V1, V3) |
| Activité ou décision | V1, V3, V5, V7, V9, V11 |
| Domaine | Non applicable : la capacité produit des fichiers ; aucun type Java du produit ne la porte |
| États | Non applicable : une release n'a pas d'état tenu par MINOS ; ses étapes sont les jobs de V1 |
| Persistance | Non applicable : aucune donnée persistée par le produit ; les artefacts et leurs sommes sont dans V2 et V3 |
| Packages | Non applicable : aucune dépendance entre packages ; l'assemblage du jar ombré est dans V5 |
| Cas d'utilisation | Non applicable : deux actions du mainteneur seulement, publier et rejouer le plugin, déjà dans V1 et V4 |
| Déploiement | Couvert par [la vue de déploiement natif](../deployment-native.md) pour l'installation des livrables ; les runners de construction sont dans V1 |
| Contexte externe | V2 (GitHub Releases, attestations) |

### Par quels contrôles passe une modification jusqu'à une release publiée ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « Chaque artefact
publié d'une release a une provenance attestée », « Une signature exigée ne peut pas être sautée et n'est jamais
présumée », « Les sommes publiées portent sur les artefacts finals », « Le jar distribué est reproductible à
partir du commit », « Une release publiée par le chemin nominal contient le plugin IntelliJ »

```mermaid
flowchart TD
  A["Branche thématique"] --> B["PR vers main : pr-ci.yml (osv-scan, invariants, Verify Linux et Windows avec ascendance de main), Gitleaks, IntelliJ plugin (gate), SonarCloud, release-promotion-gate.yml (preuve de mise à niveau Docker)"]
  B -->|"un check exigé rouge, ascendance absente ou preuve rouge"| R1["fusion bloquée"]
  B --> C["main"]
  C --> E["release-windows.yml (workflow_dispatch, version)"]
  E --> F["build : réf exacte, tag et release inexistants, CI Windows verte, exigence de signature"]
  F -->|"tag existant, tête divergente, signature exigée sans mode"| R3["release refusée"]
  F --> G["distribution : SBOM, notices, signature, manifeste, sommes vérifiées"]
  G --> H["reproducible-build : double construction comparée"]
  H -->|"entrées différentes"| R4["release refusée"]
  H --> I["publish : attestation de provenance, release et tag"]
  I --> J["plugin : intellij-plugin-release.yml, upload sans écrasement"]
  J --> K["release-complete : archive du plugin et sa somme présentes une seule fois"]
  K -->|"archive absente ou en double"| R5["release incomplète signalée"]
```

Les checks exigés sur `main` sont ceux de `.github/required-checks.json`. Tout ce qui suit la
fusion vit dans `.github/workflows/release-windows.yml`, déclenché à la main : les contrôles qui ne tournent
qu'à ce moment (double construction réelle, attestation, présence du plugin) ne sont prouvés sur chaque PR que par
des gates statiques qui lisent les workflows (`check-workflow-pins.py`, `check-ci-wiring.py`,
`check-reproducible-build.py --self-test`).

### Quels livrables une release produit-elle, et par quels composants ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigences : « Chaque artefact
publié d'une release a une provenance attestée », « Une release publiée par le chemin nominal contient le plugin
IntelliJ », « Le jar distribué est reproductible à partir du commit »

```mermaid
flowchart LR
  subgraph COMP["Composition et frontières"]
    APP["minos-app : jar ombré, classifieur all"]
  end
  subgraph DIST["Distribution"]
    BWD["build-windows-distribution.ps1"]
    BWI["build-windows-installer.ps1"]
    PWR["publish-windows-release.ps1"]
    IMG["Dockerfile.mcp.release"]
  end
  subgraph QG["Qualité et gouvernance"]
    RW["release-windows.yml"]
    RB["reproducible-build.yml"]
    IPR["intellij-plugin-release.yml"]
  end
  PLUG["Plugin IntelliJ (minos-intellij)"]
  subgraph GH["GitHub (externe)"]
    REL["Release vX.Y.Z"]
    ATT["Attestations de provenance"]
  end
  APP -->|"jar"| BWD
  APP -->|"jar"| IMG
  RW -->|"lance"| PWR
  PWR --> BWD
  PWR --> BWI
  RW -->|"appelle"| RB
  RW -->|"appelle"| IPR
  RB -->|"construit deux fois"| APP
  IPR -->|"construit"| PLUG
  PWR -->|"exe, zip, zip lite, SBOM, notices et sommes"| REL
  IPR -->|"zip du plugin et sa somme"| REL
  RW --> ATT
  IPR --> ATT
```

Un seul workflow manuel, `.github/workflows/release-windows.yml`, orchestre les deux autres. Le script
`scripts/release/publish-windows-release.ps1` sert deux fois : `-ValidateOnly` dans le job `build`, sans droit
d'écriture, puis `-PublishOnly` dans le job `publish`, sur les fichiers déjà construits. L'image Docker part du même jar,
mais aucun de ces workflows ne la publie.

### Où la signature et les sommes des artefacts finals peuvent-elles arrêter la publication ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Une signature
exigée ne peut pas être sautée et n'est jamais présumée », « Les sommes publiées portent sur les artefacts finals »

```mermaid
flowchart TD
  A["Assert-ReleaseSigningConfigured"] --> B{"MINOS_REQUIRE_SIGNED_RELEASE ?"}
  B -->|"valeur inconnue"| KO["release refusée"]
  B -->|"1, sans mode de signature implémenté"| KO
  B -->|"0 ou vide"| C["build-windows-distribution.ps1 : complet, puis lite"]
  C --> D["build-windows-installer.ps1"]
  D --> E{"Verify-Sha256 : les sept sommes correspondent ?"}
  E -->|"non"| KO
  E -->|"oui"| F{"Get-ReleaseSignatureState"}
  F -->|"exigée, signature invalide ou sans horodatage"| KO
  F -->|"non exigée : unsigned"| G{"ValidateOnly ?"}
  F -->|"exigée et valide : signed"| G
  G -->|"oui"| H["essais des zips et de l'installeur, aucune publication"]
  G -->|"non : PublishOnly"| I{"release et tag absents ?"}
  I -->|"non"| KO
  I -->|"oui"| J["gh release create, état de signature écrit dans les notes"]
```

`scripts/release/publish-windows-release.ps1#Verify-Sha256` relit les sept artefacts dans les deux modes, donc aussi
après leur passage d'un job à l'autre. `scripts/release/release-signature.ps1#Assert-ReleaseSigningConfigured` arrête la
release avant toute construction quand la signature est exigée : aucun mode de signature n'est implémenté, l'état publié
est donc `unsigned`, écrit et jamais présumé.

### Comment le plugin rejoint-il une release, et que se passe-t-il quand on rejoue sa publication ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une release publiée par le chemin
nominal contient le plugin IntelliJ », « La publication du plugin se rejoue pour une release existante »

```mermaid
sequenceDiagram
  autonumber
  actor M as "Mainteneur"
  participant RW as "release-windows.yml"
  participant B as "intellij-plugin-release.yml, job build"
  participant P as "intellij-plugin-release.yml, job publish"
  participant G as "GitHub Release"
  alt chemin nominal
    RW->>B: workflow_call (tag, commit)
  else reprise
    M->>B: workflow_dispatch (tag)
  end
  B->>G: lire targetCommitish de la release et l'objet du tag
  alt tag mal formé, commit inattendu ou tag déplacé
    B-->>M: échec avant toute construction
  else tag et commit concordants
    B->>B: construire l'archive et sa somme
    B->>P: artefact intellij-plugin
    P->>P: attester l'archive
    P->>G: gh release upload, sans clobber
    alt fichier déjà présent
      G-->>P: refus, rien n'est remplacé
    else fichier absent
      G-->>P: archive et somme ajoutées
    end
  end
  opt chemin nominal
    RW->>G: release-complete : une seule archive et sa somme ?
    G-->>RW: sinon échec, reprise à lancer
  end
```

La release existe avant que le plugin y soit joint : `release-complete` rend visible une release sans plugin, et la
reprise se fait par le même workflow avec le tag. L'absence de `--clobber` protège un fichier déjà publié ; remplacer un
fichier est une action manuelle distincte (`.github/workflows/intellij-plugin-release.yml`, étape « Attach plugin to
GitHub Release »).

### Par où passent les notices et licences, des dépendances jusqu'à l'image ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Le jar ombré
conserve la notice de chaque dépendance redistribuée », « Les textes de licence des dépendances ne sont ni supprimés ni
écrasés », « Les images Docker livrent les notices et licences du jar »

```mermaid
flowchart LR
  DEP["Dépendances d'exécution"] --> K["keep-third-party-licences : un dossier META-INF/licenses par dépendance"]
  DEP --> N["maven-shade-plugin : ApacheNoticeResourceTransformer agrège META-INF/NOTICE"]
  K --> JAR["jar ombré"]
  N --> JAR
  JAR --> T{"ShadedJarNoticesIT : notices et licences présentes ?"}
  T -->|"non"| KO["Verify en échec"]
  JAR --> X{"étape licenses du Dockerfile : NOTICE et licences non vides ?"}
  X -->|"non"| KB["construction de l'image en échec"]
  X -->|"oui"| O["/opt/minos/licenses dans query et admin"]
  O --> Q{"verify_image_licences : mêmes empreintes que le jar ?"}
  Q -->|"non"| KQ["qualification en échec"]
  Q -->|"oui"| OK["image conforme"]
```

Le jar est la seule source : l'image extrait ses fichiers au lieu d'en tenir une copie. Le contrôle du jar tourne dans
chaque job `Verify` (`minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java`). Celui de l'image ne tourne
que dans la qualification Docker (`scripts/ci/qualify-docker-release.sh#verify_image_licences`), voir l'écart E3.

### Quel gate lit quelle page d'accueil, et où est la référence ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigences, spec à jour à
l'archivage : « Le README et le guide d'installation présentent la dernière release publiée », « Les dates de release de la feuille de route et du README sont celles de l'état du projet », « Une commande de la documentation utilisateur ne fige aucune version publiée »

```mermaid
flowchart LR
  subgraph reference["Référence"]
    STATUS["STATUS.md : sections Release X.Y.Z"]
  end
  subgraph gates["Job invariants"]
    CCD["check-current-docs.py"]
    PF["product-facts.py --check"]
  end
  subgraph pages["Pages contrôlées"]
    README["README.md"]
    GUIDE["production-installation.md"]
    ROADMAP["ROADMAP.md : tableau Livré"]
    USER["docs/user, hors release-notes"]
    N101["release-notes/1.0.1.md"]
  end
  CCD -->|"dernière release et dates"| STATUS
  PF -->|"date et SHA de la 1.0.1"| STATUS
  CCD -->|"version, date, note, titres, dates, versions figées"| README
  CCD -->|"version, date, note, titres"| GUIDE
  CCD -->|"dates"| ROADMAP
  CCD -->|"aucune version figée"| USER
  CCD -->|"repères de la 1.0.1"| N101
  PF -->|"date et SHA de la 1.0.1"| N101
```

Ici, la référence est un document, pas les tags Git : un clone peut ne pas les avoir. Rien ne prouve donc ici que `STATUS.md`
connaît le dernier tag publié.

### Quand une page d'accueil est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : les trois de la vue
précédente

```mermaid
flowchart TD
  S(["STATUS.md"]) --> R{"Au moins une section Release, chacune lisible, datée et unique ?"}
  R -->|"non"| KO(["Refus : document, ligne, valeur lue ou attendue"])
  R -->|"oui"| L["Dernière release : version la plus haute"]
  L --> P{"README et guide : version, date et note présentes ?"}
  P -->|"non"| KO
  P -->|"oui"| T{"Aucun titre ni ligne « dernière release » d'une autre version publiée ?"}
  T -->|"non"| KO
  T -->|"oui"| D{"Tableau Livré et README : une ligne par release, à la même date ?"}
  D -->|"non"| KO
  D -->|"oui"| V{"Aucune version figée dans docs/user et le README ?"}
  V -->|"non"| KO
  V -->|"oui"| OK(["Accepté"])
```

La décision est celle de `scripts/docs/check-current-docs.py#validate_latest_release`. Les formes d'une version figée sont
une liste fermée (`scripts/docs/check-current-docs.py#FROZEN_VERSION`) : une version écrite autrement n'est pas vue.

### D'où viennent les deux catalogues et les notes comparés ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigence, spec à jour à
l'archivage : « Une commande ou un outil MCP ajouté depuis la dernière release est annoncé »

```mermaid
flowchart LR
  STATUS["STATUS.md : dernière release"]
  TAG[("tag vX.Y.Z : product-facts.md")]
  CAT["catalogue calculé depuis les sources"]
  NOTES["unreleased.md et notes de versions plus hautes"]
  PF["product-facts.py --check"]
  STATUS -->|"nom du tag"| PF
  TAG -->|"git show"| PF
  CAT --> PF
  NOTES --> PF
```

Ce contrôle demande les tags, au contraire de celui des pages d'accueil. Le job `invariants` clone tout l'historique.

### Quand une entrée du catalogue est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : la même, et « Les notes
de la prochaine version annoncent avec leurs limites les livraisons visibles », dont seul le nom des ajouts est contrôlé

```mermaid
flowchart TD
  S(["Dernière release de STATUS.md"]) --> T{"Tag et catalogue du tag lisibles ?"}
  T -->|"non"| KO(["Refus nommé"])
  T -->|"oui"| E["Pour chaque entrée du catalogue courant"]
  E --> A{"Déjà au tag ?"}
  A -->|"oui"| OK(["Accepté"])
  A -->|"non"| N{"Nommée dans unreleased.md ou une note plus haute ?"}
  N -->|"non"| KO
  N -->|"oui"| OK
```

La décision est celle de `scripts/docs/product-facts.py#check_announcements`. Elle lit des noms, pas des phrases : l'exactitude
d'une annonce et les changements sans nouvelle entrée se rapprochent à la main des changements archivés.

### D'où vient la preuve d'installation hors ligne, et où survit-elle ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigence, spec à jour à
l'archivage : « La qualification hors ligne conserve une preuve rattachée au paquet »

```mermaid
flowchart LR
  paquet["minos-VERSION-windows-x64.zip"] --> script["qualify-offline-install.ps1"]
  script --> jetable[("dossier jetable : installation, MINOS_HOME, observation réseau")]
  script --> fonctions["offline-evidence.ps1"]
  paquet -->|"SHA-256"| fonctions
  fonctions --> preuve["target/qualification/offline-install"]
  preuve -->|"version, SHA-256, date, verdict, reportés à la main"| status["STATUS.md"]
  jetable -. "supprimé après un code 0 ou 3, sauf -Keep" .-> fin["rien"]
  test["test-offline-evidence.ps1"] --> fonctions
  test -->|"paquet factice, sonde remplacée"| script
```

La preuve reste sous `target/`, ignoré par Git et supprimé par `clean` : la trace durable est la ligne de `STATUS.md`.
L'observation du réseau nomme d'autres programmes du poste, elle ne quitte donc pas le dossier jetable. La décision d'origine
est l'[ADR BE-0091](../../adr/BE-0091-providers-scip-polyglottes-livres-dans-le-paquet.md).

### Quel verdict et quel code pour chaque situation de la qualification hors ligne ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences, spec à jour à
l'archivage : « La qualification hors ligne conserve une preuve rattachée au paquet », « Une répétition en ligne ne vaut
jamais qualification hors ligne »

```mermaid
flowchart TB
  z{"dossier jetable déjà présent ?"} -->|"oui"| y["refusée au lancement, contenu intact, aucune preuve, code 1"]
  z -->|"non"| a{"réseau joignable ?"}
  a -->|"oui"| b{"répétition autorisée ?"}
  b -->|"non"| x["non faite, aucune preuve, code 2"]
  b -->|"oui"| r["contrôles, verdict REHEARSAL"]
  a -->|"non"| c["contrôles, puis nouvelle sonde du réseau"]
  c --> d{"tous réussis ?"}
  d -->|"oui"| p["verdict PASS"]
  d -->|"non"| f["verdict FAIL"]
  r --> e{"preuve écrite ?"}
  p --> e
  f --> e
  e -->|"non"| k1["échec, dossier jetable gardé, code 1"]
  e -->|"PASS"| k0["code 0, dossier jetable supprimé sauf -Keep"]
  e -->|"FAIL"| k1
  e -->|"REHEARSAL, autres contrôles réussis"| k3["code 3, dossier jetable supprimé sauf -Keep"]
  e -->|"REHEARSAL, un autre contrôle en échec"| k1
```

Le verdict et le code viennent de `scripts/release/offline-evidence.ps1#Get-OfflineOutcome`, l'ordre écriture, nettoyage,
affichage de `scripts/release/qualify-offline-install.ps1#Complete-OfflineQualification`. Aucune version n'a encore été
essayée réseau coupé : ces vues décrivent l'outil, pas une qualification acquise.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Le jar ombré conserve la notice de chaque dépendance redistribuée | tous (dépendance ajoutée : par construction, sans mutation) | V5 | `minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java#theAggregatedNoticeCarriesTheNoticeOfEveryEmbeddedDependency`, `minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java#theAggregatedNoticeDoesNotAttributeMinosToTheApacheSoftwareFoundation` | couverte |
| Les textes de licence des dépendances ne sont ni supprimés ni écrasés | tous | V5 | `minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java#everyDependencyKeepsItsLicenceAndNoticeFilesUnderItsOwnDirectory`, `minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java#theTopLevelLicenceIsTheMinosLicence` | couverte |
| Les images Docker livrent les notices et licences du jar | présence prouvée par un workflow non exigé ; extraction vide : contrôle textuel seulement | V5 | `minos-app/src/test/java/com/minos/packaging/M29DockerReleaseCiGateContractTest.java#everyImageExtractsTheNoticesAndLicencesOfTheJarAndTheQualificationComparesThem`, `scripts/ci/qualify-docker-release.sh#verify_image_licences` | partielle |
| Le jar distribué est reproductible à partir du commit | écart détecté sur chaque PR ; double construction filtrée par chemins ; dates des entrées et construction sans Git non prouvées (E2) | V1, V2 | `scripts/quality/check-reproducible-build.py`, `.github/workflows/reproducible-build.yml` | partielle |
| Tout plugin de build a une version déclarée | dépôt réel par Maven Enforcer ; aucun test de mutation | — | `pom.xml#requirePluginVersions` | partielle |
| Chaque artefact publié d'une release a une provenance attestée | contrôle statique du workflow ; vérification d'un artefact réellement publié non faite | V1, V2 | `scripts/quality/test_check_workflow_pins.py#test_a_publication_without_attestation_is_refused_and_names_the_job`, `scripts/quality/test_check_workflow_pins.py#test_the_repository_attests_what_its_releases_publish` | partielle |
| Une signature exigée ne peut pas être sautée et n'est jamais présumée | tous (lecture réelle de la signature sous Windows) | V1, V3 | `scripts/release/test-release-signature.ps1`, `scripts/release/test_release_manifest.py#test_an_unrequired_signature_is_recorded_as_unsigned` | couverte |
| Les sommes publiées portent sur les artefacts finals | tous au niveau unitaire | V1, V3 | `scripts/release/test-release-signature.ps1#a file changed after its checksum was written (a late signature) is refused and named`, `scripts/release/publish-windows-release.ps1#Verify-Sha256` | couverte |
| Une release publiée par le chemin nominal contient le plugin IntelliJ | contrôle statique ; release réelle et job `release-complete` non testés | V1, V2, V4 | `scripts/quality/test_check_ci_wiring.py#test_a_release_without_the_plugin_call_is_refused`, `scripts/quality/test_check_ci_wiring.py#test_the_repository_publishes_the_plugin_with_its_release` | partielle |
| La publication du plugin se rejoue pour une release existante | aucun : implémenté dans un workflow à déclenchement manuel, sans test ni gate | V4 | aucune ; implémentation dans `.github/workflows/intellij-plugin-release.yml` | manquante |
| Chaque release publiée a sa note de version | tous, par les commandes de la spécification rejouées à la clôture du changement ; aucun gate, la copie sans note n'est rejouée qu'à la main | — | `docs/user/release-notes/1.3.0.md`, `docs/user/release-notes/1.2.0.md`, `docs/user/release-notes/1.1.0.md`, `README.md` ; commandes `git tag` et `git grep` des scénarios | partielle |
| Le README et le guide d'installation présentent la dernière release publiée | tous, par les mutations de l'auto-test et le passage sur le dépôt | V6, V7 | `scripts/docs/check-current-docs.py#published_releases`, `scripts/docs/check-current-docs.py#presentation_problems`, `scripts/docs/check-current-docs.py#other_release_titles`, `scripts/docs/check-current-docs.py#stale_announcements`, `scripts/docs/test_product_facts.py#test_a_note_with_another_commit_is_refused` | couverte |
| Les dates de release de la feuille de route et du README sont celles de l'état du projet | tous, par les mutations de l'auto-test et le passage sur le dépôt | V6, V7 | `scripts/docs/check-current-docs.py#date_problems` | couverte |
| Une commande de la documentation utilisateur ne fige aucune version publiée | tous, une mutation par forme lue ; notes et `-SNAPSHOT` par le passage sur le dépôt | V6, V7 | `scripts/docs/check-current-docs.py#frozen_versions`, `scripts/docs/check-current-docs.py#user_pages` | couverte |
| Une commande ou un outil MCP ajouté depuis la dernière release est annoncé | tous, par un dépôt temporaire étiqueté et le passage sur le dépôt | V8, V9 | `scripts/docs/test_product_facts.py#test_every_addition_that_no_note_names_is_refused_by_its_name`, `scripts/docs/test_product_facts.py#test_the_prose_a_comment_or_a_longer_name_does_not_announce`, `scripts/docs/test_product_facts.py#test_the_note_of_the_next_version_announces_before_its_tag_exists`, `scripts/docs/test_product_facts.py#test_the_note_of_the_latest_release_or_of_an_older_one_does_not_announce`, `scripts/docs/test_product_facts.py#test_an_absent_tag_is_refused_with_the_command_that_fetches_it`, `scripts/docs/test_product_facts.py#test_a_tag_without_a_readable_catalogue_is_refused`, `scripts/docs/test_product_facts.py#test_the_check_refuses_an_addition_that_the_real_notes_do_not_announce` | couverte |
| Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles | tous, par relecture du rapprochement ; seul le nom des commandes et des outils est tenu par un gate | V9 | `docs/user/release-notes/unreleased.md`, `scripts/docs/product-facts.py#check_announcements` | partielle |
| La qualification hors ligne conserve une preuve rattachée au paquet | tous, sur un paquet factice et une sonde réseau remplacée, sous Windows PowerShell 5.1 et PowerShell 7 ; essai réel réseau coupé non fait | V10, V11 | `scripts/release/test-offline-evidence.ps1`, `scripts/release/offline-evidence.ps1#Write-OfflineEvidence`, `scripts/release/qualify-offline-install.ps1#Complete-OfflineQualification` | partielle |
| Une répétition en ligne ne vaut jamais qualification hors ligne | tous, sur un paquet factice et une sonde réseau remplacée ; répétition réelle non faite | V11 | `scripts/release/test-offline-evidence.ps1`, `scripts/release/offline-evidence.ps1#Get-OfflineOutcome` | couverte |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | L'exigence vise « chaque artefact publié » ; les fichiers `.sha256` sont publiés mais absents de `subject-path`, et seule l'archive du plugin est attestée, pas sa somme | `.github/workflows/release-windows.yml#Attester la provenance des artefacts publiés`, `.github/workflows/intellij-plugin-release.yml#Attest the provenance of the plugin archive` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |
| E2 | La spec impose des dates d'entrées égales à la date du commit et une construction sans dépôt Git ; le contrôle compare seulement deux constructions entre elles, et la double construction n'est pas un check exigé | `scripts/quality/check-reproducible-build.py#twice`, `.github/workflows/reproducible-build.yml` | [Proposition] Contrôle des dates d'entrées, ou scénarios à reformuler |
| E3 | La présence des notices dans l'image n'est prouvée que par `docker-release-validation.yml`, non exigé et filtré par chemins | `.github/workflows/docker-release-validation.yml` | [Question] Couverture voulue ? |
| E4 | Le scénario Jackson exige « les deux lignes de Jackson » ; le test exige au moins deux notices distinctes sans nommer Jackson | `minos-app/src/test/java/com/minos/packaging/ShadedJarNoticesIT.java#theAggregatedNoticeCarriesTheNoticeOfEveryEmbeddedDependency` | [Proposition] Aligner le scénario sur le test |

## Questions ouvertes

- Aucune release réellement attestée n'a été vérifiée de bout en bout (`gh attestation verify`) : faut-il une
  preuve de release consignée avant de qualifier cette capacité ?
