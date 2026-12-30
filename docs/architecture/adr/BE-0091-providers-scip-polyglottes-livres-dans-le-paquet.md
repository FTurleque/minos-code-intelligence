---
id: BE-0091
title: "Qualifier les providers SCIP sur preuve et les livrer dans le paquet"
domain: backend
rules: false
---

# Qualifier les providers SCIP sur preuve et les livrer dans le paquet

## Context

MINOS n'analyse pas lui-même chaque langage. Il s'appuie sur des providers, des outils externes qui produisent un index au format SCIP, un format d'échange de symboles et de références. Couvrir C/C++, C#, Go et Rust en plus de Java, TypeScript et Python pose deux problèmes.

**Ce qu'un provider prouve.** Un provider qui émet des symboles et des références ne fournit pas pour autant le flot de contrôle (CFG), le def-use, le flux de données ou des faits de sécurité. L'existence d'un indexeur amont n'est pas non plus un support MINOS : certains binaires n'existent que pour quelques plateformes, d'autres outils imposent un SDK ou une toolchain. Les snapshots structurés font autorité, et la recherche sémantique reste optionnelle et `HEURISTIC`.

**Comment l'utilisateur l'obtient.** Après le setup Windows ou le dépliage du ZIP, MINOS doit être utilisable immédiatement, sans que l'utilisateur installe lui-même les indexeurs. Cette exigence couvre les indexeurs qualifiés et les outils propres à MINOS. Elle ne couvre pas les toolchains du projet analysé (JDK du projet, Node.js, Go, SDK .NET, `cargo` et `rustc`), que MINOS détecte sans les installer.

**Que faire d'un avis de sécurité que l'amont ne corrige pas.** Le classpath de scip-java n'est pas livré en archive : MINOS le résout avec Coursier et compare chaque jar au verrou `scip-java-classpath.lock.json`. Un avis sur un jar transitif se corrige en montant scip-java. Le cas d'origine est guava 33.6.0-jre (`GHSA-xxph-c9ww-hj94`), corrigé en 33.7.2-jre, alors que scip-java 0.13.2 est la dernière version publiée.

Les versions et plateformes de chaque provider sont dans `ScipIndexerCatalog` et dans [`polyglot-providers.md`](../../user/polyglot-providers.md). Le cœur agnostique et le rôle de SCIP sont fixés par [ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md).

### Critères de décision

1. Rien n'est annoncé ni exécuté sans preuve : une disposition repose sur des fixtures et des gates, un outil exécuté sur une empreinte. Ce critère prime.
2. Installer MINOS suffit pour indexer les langages couverts, même sans réseau.
3. Le poste de l'utilisateur n'est pas modifié hors de `MINOS_HOME`.
4. Le cœur et les surfaces ne se fragmentent pas par langage.

### Alternatives

Livraison des outils, étudiée le 2026-09-24 ([ADR-0040](../../project/history/adr/0040-distribution-auto-portante-indexeurs-embarques.md)) et le 2026-07-28 ([ADR-0032](../../project/history/adr/0032-evidence-gated-polyglot-scip-providers.md)) :

| Critère et seuil | Situation d'origine : `tools install` manuel, en ligne | Option A : charge embarquée et amorçage | Option B : installation globale des toolchains | Preuve |
|---|---|---|---|---|
| Utilisable après le setup, sans réseau | non | oui, pour les langages couverts par la charge | non étudié | ADR-0040, « Context » |
| Outil vérifié par une empreinte du catalogue | artefacts épinglés | artefacts épinglés et arbres du paquet | non : installeurs système opaques | ADR-0032, « Rejected alternatives » |
| Poste inchangé hors de `MINOS_HOME` | oui | oui | non : `dotnet tool` global, `GOBIN` de l'utilisateur, `rustup` | ADR-0032, « Rejected alternatives » |
| Taille du setup et du ZIP | faible | en hausse | non étudié | ADR-0040, « Coûts et risques » |

L'option A est retenue. L'option B affaiblirait l'isolation locale et la reproductibilité. Le choix s'inverserait si les licences de redistribution interdisaient d'embarquer les outils : un composant non redistribuable reste en téléchargement et n'entre pas dans la charge.

Repli par téléchargement automatique d'un composant absent ou corrompu, écarté le 2026-12-30 : MINOS n'ouvre aucune connexion que l'utilisateur n'a pas demandée. `minos tools install` couvre l'ajout et la mise à niveau.

Intégration des langages, options écartées le 2026-07-28 (ADR-0032) :

- **Ajouter des branches par langage dans le cœur** — les surfaces divergeraient à chaque nouvel écosystème.
- **Déclarer pleinement supporté tout langage qui émet du SCIP** — SCIP est un contrat de transport, pas la preuve qu'un indexeur émet chaque fait utilisable.
- **Déduire CFG, flux de données ou sécurité des symboles et références** — la capacité du moteur et la preuve du provider sont deux choses distinctes.
- **Forcer C/C++ sous Windows par un contournement non qualifié** — une limite de plateforme deviendrait une fausse promesse de support.
- **Changer le backend vectoriel sémantique en même temps** — aucune mesure nouvelle ne le justifie.

Avis transitif de scip-java, options écartées le 2026-11-10 (changement `forcer-guava-dans-le-classpath-de-scip-java`) :

- **Remplacer un jar à la main dans le verrou** — aucune résolution ne prouve ce jar, et la somme n'est plus reproductible.
- **Attendre l'amont sous dérogation datée** — le risque reste ouvert sans échéance.
- **Retirer scip-java** — MINOS perd l'indexation Java.

## Decision

**Statut : acceptée (2026-12-30).** Origine : décision du propriétaire, qui reprend BE-0065 (consolidation d'ADR-0032, d'ADR-0040 et de SEC-0080) et retire le repli par téléchargement automatique (point 11).

### Intégration d'un provider

1. **Pipeline commun.** Toute intégration de langage alimente l'ingestion SCIP et le pipeline de snapshot existants. Aucun modèle de domaine ni chemin de stockage n'est propre à un langage. La découverte reste pilotée par SPI, sans branche par langage ([ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) point 3).
2. **Profil exhaustif.** Chaque provider a un profil explicite de capacités et d'exploitation : identifiant et version, langages, systèmes de build, niveau de chaque capacité, limitations, plateformes de qualification, prérequis d'exécution, comportement d'installation et de disponibilité, stabilité des identités, provenance.
3. **Disposition sur preuve.**
   - `QUALIFIED`, `QUALIFIED_WITH_CONSTRAINTS` et `EXPERIMENTAL` ne s'attribuent qu'après le passage des fixtures et des gates de plateforme correspondants.
   - Un provider qui ne tient pas son contrat d'exécution ou de plateforme reste expérimental, ou est documenté non supporté sur cette plateforme.
   - Découvrir un langage n'est pas savoir l'indexer : C/C++ reste non supporté à l'exécution sous Windows tant qu'une voie Windows reproductible n'est pas prouvée.
   - Une promotion se fonde sur le même HEAD exact sous Windows et Linux. Un provider inapplicable à une plateforme y rapporte une limitation documentée, jamais un faux PASS.
4. **Identité et provenance.** La stabilité des identités se mesure par indexations répétées de fixtures, sans collision triviale entre espaces de noms ni entre surcharges. Les symboles bruts restent conservés comme `ProviderReference`. Chaque symbole, occurrence et relation garde l'identifiant et la version du provider, le run d'indexation et l'origine SCIP. Un fait amont absent reste non résolu : aucune relation n'est fabriquée.
5. **Pas de capacité avancée sans preuve.** Un nouveau provider ne revendique par défaut ni CFG, ni def-use, ni flux de données interprocédural, ni analyse de sécurité. Ces capacités exigent une preuve propre au provider.
6. **Sémantique subordonnée.** Les snapshots polyglottes peuvent alimenter les documents sémantiques par le chemin existant. Les résultats sémantiques restent `HEURISTIC`, optionnels et subordonnés aux faits structurés. `KEEP_CURRENT_M20_BACKEND` reste en vigueur ([BE-0089](BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md)).
7. **Surfaces additives.** CLI, API Java, MCP, IntelliJ et NEXUS exposent les données de provider et de découverte par les contrats partagés du cœur, sans tables de capacités par langage codées en dur et divergentes.

### Installation et livraison des outils

8. **Une seule description.**
   - Le paquet contient une charge d'outils versionnée sous `<installation>/tools/`, décrite par `TOOLS-MANIFEST.json` : identifiant, version exacte, plateforme, chemin relatif, taille, SHA-256, licence, URL d'origine.
   - La description unique est le catalogue `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json`. Les gestionnaires Java le lisent, `docker/Dockerfile.mcp.release` porte exactement ses valeurs, la construction de `tools/` part de lui et `ScipIndexerCatalog` annonce les mêmes versions.
   - Le moindre écart fait échouer le build. Node.js porte une seule version majeure entre plateformes.
9. **Amorçage sans réseau.** Au premier lancement, et chaque fois que `MINOS_HOME/tools` est incomplet, MINOS copie les composants manquants depuis `<installation>/tools/`. Il vérifie le SHA-256 avant et après la copie, qui est idempotente, atomique et durable, sous permissions privées. Le répertoire d'installation reste en lecture seule, et rien n'est exécuté depuis un emplacement modifiable sans élévation. Un artefact embarqué altéré est refusé, jamais remplacé par un téléchargement.
10. **Installations locales, toolchains intactes.**
    - Une installation gérée par MINOS reste confinée sous `MINOS_HOME/tools`. Aucune installation globale npm, dotnet, go ou rust n'est faite, et aucun service distant obligatoire n'est introduit.
    - scip-dotnet s'installe par un chemin d'outil local et scip-go par un `GOBIN` propre, tous deux à version épinglée sous `MINOS_HOME/tools`.
    - Le provider Rust exige un `cargo` et un `rustc` compatibles et la version épinglée de `rust-analyzer`. MINOS ne modifie pas la toolchain Rust de l'utilisateur. L'installation reste explicitement non supportée si MINOS ne peut gérer l'indexeur de façon reproductible.
    - Les toolchains du projet analysé ne sont pas installées et aucun JDK n'est embarqué. L'indexation Java exige sur le poste un JDK complet et, pour la chaîne Windows, Git Bash, PowerShell 5.1 et `csc.exe`.
    - Sous Windows natif, scip-java est `BLOCKED` ([SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)). Un projet Java s'indexe depuis Windows par la seule voie WSL2.
11. **Téléchargement sur demande explicite, épinglé.** MINOS ne télécharge un outil que lorsque l'utilisateur demande son installation (`minos tools install`) : aucun repli automatique ne comble un composant absent ou corrompu, et le provider est alors déclaré indisponible avec sa raison. Un téléchargement demandé suit des conditions strictes :
    - la version et le SHA-256 attendus viennent du catalogue, jamais du serveur ;
    - MINOS fait le téléchargement, jamais un provider en cours d'exécution : la politique de sortie réseau `DENY` des providers ne change pas ;
    - les hôtes sont en liste blanche, en HTTPS, sans redirection hors liste ;
    - le téléchargement est borné et journalisé ;
    - en cas d'échec, le provider est déclaré indisponible avec sa raison, sans dégrader l'index.

    La variable `MINOS_TOOLS_OFFLINE=1` interdit tout téléchargement. Ce point n'est réalisé qu'en partie : voir « Écarts constatés ».
12. **Intégrité de ce qui est exécuté.** Il y a trois natures de composant :
    - les artefacts épinglés sont comparés au SHA-256 du catalogue ;
    - les arbres assemblés à la construction sont comparés au manifeste du paquet, marqués (`.minos-integrity.sha256`) et revérifiés à chaque inspection ;
    - le classpath de scip-java résolu à l'installation (`coursier fetch --classpath`, jamais `launch`) est comparé jar par jar au verrou `scip-java-classpath.lock.json`. Tout écart fait échouer l'installation avant l'écriture de `classpath.txt`, et le plan d'indexation revérifie chaque jar contre le verrou avant chaque exécution.

    Les points 17 à 23 fixent comment le verrou peut forcer la version d'une dépendance.
13. **Diagnostic par outil.** `minos doctor` distingue un outil embarqué et vérifié, téléchargé, absent avec sa raison, et une dépendance externe du poste manquante, en nommant l'outil à installer. L'origine est le diagnostic `tools origin: <composant>=embedded|downloaded`. Une dépendance externe manquante porte le préfixe `machine prerequisite (not shipped by MINOS)`. Aucun champ JSON dédié n'existe.
14. **Aucune étape manuelle au démarrage.** Le `README.txt` généré et les guides d'installation ne présentent pas `tools install` comme une étape de démarrage. `minos tools install` reste disponible pour un ajout ou une mise à niveau explicite. En fin d'installation, le setup Windows vérifie par `doctor --format json` que les indexeurs embarqués sont amorçables, sans bloquer si une dépendance externe du poste manque.
15. **Chaîne d'approvisionnement.** Chaque composant embarqué entre avec sa licence dans le SBOM CycloneDX et dans `THIRD-PARTY-NOTICES.txt`. Une release dont la charge diverge du catalogue est refusée. La mise à jour transactionnelle de l'installation traite la charge comme le reste du contenu livré (préparation, bascule, retour arrière). Les notices agrégées du jar ombré ne couvrent que les dépendances Maven : les outils de la charge qui ne viennent pas de Maven en restent hors.
16. **Variante lite.** Le même script produit `minos-<version>-windows-x64-lite.zip`, sans `tools/`, et le même gate la vérifie. Mettre à jour une installation complète par un ZIP lite supprime `tools/` de façon transactionnelle.

### Avis de sécurité transitif de scip-java

17. Un avis sur une dépendance transitive du classpath de scip-java, qu'aucune version de scip-java ne corrige, peut se corriger par un **forçage nominatif** : la résolution Coursier impose la version du module touché.
18. Le forçage est **listé avec sa raison** dans le verrou, que le catalogue déclare. Chaque module a une entrée `forcedVersions` : `module` au format `organisation:nom`, `version`, `advisory`, `reason`. Le forçage n'est écrit nulle part ailleurs ; `embedded-tools.json` ne le duplique pas.
19. Le forçage est **vérifié par somme**. `scripts/release/build-embedded-tools.py --update-classpath-lock` régénère le verrou : il résout avec les versions forcées et recalcule la taille et le SHA-256 de chaque jar. L'installation sur le poste et la construction du paquet passent la même liste d'arguments : `fetch --classpath`, une option `--force-version` par entrée dans l'ordre du verrou, puis la coordonnée. Le verrou continue de refuser tout jar différent.
20. Le forçage est **prouvé par une indexation Java réelle** avant d'être accepté : l'indexation hors ligne d'un projet Maven sous le bac à sable Linux réussit, avec le classpath installé par `minos tools install scip-java`.
21. Un forçage vise un seul module, jamais scip-java lui-même. Les modules voisins suivent la résolution : un module sans avis n'est pas forcé pour garder son ancienne version.
22. Le forçage se retire à la première version de scip-java qui embarque la correction, par une montée de catalogue qualifiée.
23. Deux résolutions restent hors du verrou, donc sans forçage :
    - le repli de `scip-java-windows-runner.ps1` sans classpath installé, puisque scip-java est `BLOCKED` sous Windows natif ([SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) ;
    - le lanceur autonome de `docker/Dockerfile.mcp.release`, image qui n'exécute aucun provider.

Périmètre : `minos-provider-scip`, découverte de `minos-engine`, construction du paquet Windows, image Docker de release, `doctor` et guides d'installation. Hors périmètre : les toolchains du projet analysé, le confinement des providers ([SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)) et le build Maven hors ligne ([SEC-0076](SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md)).

### Architecture et migration

```mermaid
flowchart LR
    catalogue["catalogue embedded-tools.json"] --> build["construction du paquet"]
    build --> payload["installation : tools/ en lecture seule"]
    payload -->|"copie vérifiée par SHA-256"| home["MINOS_HOME/tools"]
    catalogue -->|"tools install : téléchargement épinglé"| home
    home -->|"revérifié avant usage"| provider["provider confiné, réseau DENY"]
    provider -->|SCIP| ingestion["ingestion et snapshot communs"]
```

Une installation existante ne demande aucune étape de migration : l'amorçage complète `MINOS_HOME/tools` quand il est incomplet, et la mise à jour transactionnelle remplace la charge. Les index déjà produits ne changent pas.

## Do's and Don'ts

### Do

- Faire passer toute intégration de langage par l'ingestion SCIP et le pipeline de snapshot existants.
- Donner à chaque provider un profil exhaustif, et n'attribuer une disposition qu'après le passage des fixtures et des gates de plateforme.
- Conserver pour chaque symbole, occurrence et relation l'identifiant et la version du provider, le run d'indexation et l'origine SCIP.
- Décrire la charge d'outils dans le seul catalogue `embedded-tools.json`, et y prendre la version et le SHA-256 de tout artefact téléchargé ou embarqué.
- Amorcer `MINOS_HOME/tools` depuis la charge embarquée, sans réseau, en vérifiant le SHA-256 avant et après copie.
- Faire distinguer par `minos doctor` un outil MINOS absent d'une dépendance externe du poste manquante.
- Faire entrer chaque composant embarqué dans le SBOM CycloneDX et dans `THIRD-PARTY-NOTICES.txt`.
- Déclarer chaque forçage dans `forcedVersions` du verrou, avec l'avis corrigé et une raison ; régénérer le verrou par `build-embedded-tools.py --update-classpath-lock` et relire son diff jar par jar.
- Prouver l'indexation Java réelle sous le bac à sable Linux avant d'accepter un forçage.

### Don't

- Ne pas faire brancher `ProjectDiscoveryService` sur un langage.
- Ne pas revendiquer CFG, def-use, flux de données interprocédural ou analyse de sécurité pour un provider sans preuve propre.
- Ne pas fabriquer de relation absente en amont.
- Ne pas maintenir dans les surfaces des tables de capacités par langage codées en dur.
- Ne pas faire d'installation globale npm, dotnet, go ou rust, ni modifier la toolchain Rust ou les toolchains du projet analysé.
- Ne pas télécharger un outil sans demande d'installation de l'utilisateur.
- Ne pas faire télécharger un outil par un provider en cours d'exécution, ni remplacer par un téléchargement un artefact embarqué altéré.
- Ne rien exécuter depuis un emplacement modifiable sans élévation.
- Ne pas présenter `tools install` comme une étape de démarrage.
- Ne pas remplacer ni ajouter un jar à la main dans le verrou, ni résoudre le classpath sans les versions forcées qu'il déclare.
- Ne pas forcer scip-java lui-même ni un module sans avis, ni garder un forçage quand l'amont embarque la correction.

## Consequences

### Positive

- MINOS couvre plusieurs langages sans fragmenter son architecture de providers, et leurs capacités se comparent et se vérifient.
- Les contraintes de plateforme et d'exécution sont des faits visibles du produit.
- Installer MINOS suffit pour indexer les langages couverts par la charge, même sur un poste sans accès Internet.
- L'utilisateur distingue un outil MINOS manquant d'une toolchain de son projet manquante.

### Negative

- Un transport SCIP commun n'implique pas une complétude sémantique commune : la qualité des relations structurelles varie fortement d'un provider à l'autre.
- Les providers .NET, Go et Rust dépendent de toolchains locales dont l'absence bloque la disponibilité.
- Aucun projet Java ne s'indexe sous Windows natif : il faut WSL2.
- Le setup et le ZIP grossissent. La variante lite existe pour les environnements qui gèrent leurs outils.
- Sous forçage, scip-java tourne avec une version de dépendance que son projet n'a pas qualifiée. Une installation existante ne se vérifie plus contre un verrou régénéré, et MINOS la réinstalle.

### Risks

- **Composants vulnérables.** Les versions vivent dans le catalogue, que le gate lit, et une veille OSV hebdomadaire les interroge. Elle ne couvre ni les binaires sans nom de paquet (Coursier, scip-clang, rust-analyzer) ni les avis du runtime Node.js.
- **Classpath de scip-java.** Le verrou se régénère à chaque montée de version. L'image Docker construit son propre classpath sans ce verrou. Une fenêtre reste entre la vérification d'un jar et son ouverture par la JVM.
- **Dépendance forcée incompatible.** Une API de la dépendance forcée peut casser scip-java ; l'indexation réelle du point 20 le détecte avant l'acceptation. Le retour arrière retire l'entrée `forcedVersions` et régénère le verrou, ce qui rouvre l'avis.
- **Résolutions hors du verrou.** Celles du point 23 se font sans forçage. Elles restent sans effet tant que Windows natif est `BLOCKED` et que l'image n'exécute aucun provider ; changer l'un ou l'autre impose de revoir ce point.
- **Profil périmé.** Un changement de version d'un provider impose de réévaluer son profil.

### Réversibilité

Revenir à une installation manuelle consiste à ne livrer que la variante lite, qui existe déjà. Aucun index n'est à restaurer, et la mise à jour transactionnelle prévoit le retour arrière de la charge. Le coût porte sur l'utilisateur, qui réinstalle ses outils en ligne. Retirer un provider rend son langage indisponible sans toucher aux autres. Relâcher les exigences de preuve ou d'empreinte n'est pas un retour arrière : cela demande un ADR qui remplace celui-ci.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-polyglot-provider-consistency.py`, lancé par `scripts/remediation/check-post-mne.py` (job `invariants`) : vocabulaires et marqueurs de découverte, aucune branche par langage dans `ProjectDiscoveryService`, dispositions et plateformes de `ScipIndexerCatalog`, `CALL_RELATIONS` et `INCREMENTAL_INDEXING` à `UNSUPPORTED`, installations isolées sans `rustup` implicite ni installation globale.
- `scripts/quality/check-tools-manifest.py` (job `invariants`, auto-test `scripts/quality/test_check_tools_manifest.py`) : une seule description de la charge ; chaque archive épinglée de l'image Docker vérifiée avant usage ; avec `--distribution`, manifeste, tailles, empreintes, SBOM et notices d'une distribution construite. Il refuse une entrée forcée sans module `organisation:nom`, version, avis ou raison, un module forcé deux fois, un jar forcé absent du verrou et le forçage de scip-java lui-même.
- `scripts/release/test_build_embedded_tools.py` : arguments `--force-version`, régénération idempotente, refus d'un module forcé non résolu à sa version, verrou inchangé après un refus.
- Étape « Offline Maven index under the Linux sandbox (scip-java, designated repository) » du job `Verify (ubuntu-24.04)` (`.github/workflows/pr-ci.yml`) : indexation réelle avec le classpath installé.
- `scripts/quality/check-embedded-tools-advisories.py`, lancé chaque semaine par `.github/workflows/embedded-tools-advisories.yml`, hors PR et non exigé : avis OSV sur les entrées du catalogue et les jars du verrou de scip-java.
- Tests lancés par `mvnw verify` : `ManagedPolyglotScipRuntimeManagerTest`, `M24PolyglotIdentityProvenanceTest` et `ClasspathLockTest` (`minos-provider-scip` ; ce dernier fige la commande avec `--force-version` et le refus d'une entrée malformée avant tout lancement de Coursier), `M24PolyglotDiscoveryTest` et `ProviderConformanceKitTest` (`minos-engine`).
- Aucune règle Archgate compagnon : les deux gates Python lisent déjà les sources.

### Manual Enforcement

- Un nouveau provider arrive avec un profil exhaustif et une disposition fondée sur des fixtures et des gates de plateforme.
- Un nouveau composant embarqué entre dans le catalogue, le SBOM et les notices dans le même changement.
- Le diff du verrou est relu jar par jar, et chaque jar qui change est justifié dans le changement qui le porte.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Avis OSV sur un composant du catalogue ou un jar du verrou | un avis | chaque semaine | propriétaire | montée de catalogue qualifiée, forçage nominatif (points 17 à 23) ou dérogation datée |
| Version d'un provider | tout changement | à chaque montée | relecteur de la PR | réévaluer le profil et la disposition |

### Écarts constatés

Relevés le 2026-10-23, preuves relues le 2026-12-22, sauf mention. La décision reste en vigueur tant qu'un ADR ou une correction du code n'a pas tranché.

- Point 11, relevé le 2026-12-30 : aucune liste blanche d'hôtes n'est appliquée et les redirections sont suivies (`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/PinnedArtifactSource.java:191`).
- Point 11, relevé le 2026-12-30 : `MINOS_TOOLS_OFFLINE` ne borne que les artefacts épinglés (`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/PinnedArtifactSource.java:118`). La résolution Coursier de scip-java, `go install` de scip-go et les `npm ci` de scip-typescript (hors charge livrée) et de scip-python ne la lisent pas, et scip-go est vérifié par `sum.golang.org`, pas par une empreinte du catalogue (`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager.java:300`).
- Point 15 : ADR-0040 prévoyait `check-tools-manifest.py` comme extension de `scripts/release/check-supply-chain.py`. C'est un gate autonome du job `invariants` (`.github/workflows/pr-ci.yml:140`), et `check-supply-chain.py` ne le cite pas.
- Point 10 : le paquet Windows livre le classpath de scip-java alors que scip-java y est `BLOCKED` en natif (`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java:98`). ADR-0040 tenait le critère « machine neuve sans réseau » pour Java si les prérequis du poste sont présents. Ni ADR-0040 ni SEC-0074 ne traitent ce rapport.

## References

- Exécution du jalon M24 : [`M24_EXECUTION.md`](../../project/roadmap/M24_EXECUTION.md) ; progression : [`ROADMAP.md`](../../project/governance/ROADMAP.md) (§ Supply-chain).
- Providers : [utilisateur](../../user/polyglot-providers.md), [développeur](../../developer/polyglot-providers.md) ; chaîne d'approvisionnement : [`supply-chain.md`](../../developer/supply-chain.md).
- Changement OpenSpec : `openspec/changes/archive/2026-11-10-forcer-guava-dans-le-classpath-de-scip-java/` ; capacité `installation-des-providers` ; registre des risques : [`register.md`](../risks/register.md) (R-29).
- Origine de chaque point dans les ADR remplacés : [fiche BE-0065](../../project/history/adr/mise-en-oeuvre/BE-0065.md) ; forçage de guava et preuve d'acceptation : [fiche SEC-0080](../../project/history/adr/mise-en-oeuvre/SEC-0080.md).
- Décisions liées : [ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (cœur agnostique, SPI et profils), [BE-0089](BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md) (couche sémantique), [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (capacités avancées), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (confinement, réseau `DENY`), [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (Java depuis Windows).
- Remplace : [BE-0065](../../project/history/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (tous les points, aux mêmes numéros ; seul le point 11 change de sens), qui a remplacé [ADR-0032](../../project/history/adr/0032-evidence-gated-polyglot-scip-providers.md) (dispositions finales du jalon M24), [ADR-0040](../../project/history/adr/0040-distribution-auto-portante-indexeurs-embarques.md) (contexte daté, plan en lots, mise en œuvre détaillée), [SEC-0080](../../project/history/adr/SEC-0080-forcage-nominatif-d-une-dependance-du-verrou-de-scip-java.md) (points 17 à 23).
