# Supply-chain et provenance de release

M21-S5 durcit la distribution Windows sans modifier les workflows GitHub Actions avant leur reprise explicite en août 2026.

## Preuves générées

Le build de release compile/package d'abord le reactor, puis `build-windows-distribution.ps1` invoque explicitement le goal agrégateur CycloneDX **depuis la racine d'exécution Maven** :

```text
target/sbom/minos-cyclonedx.json
```

Ce découplage est volontaire. `makeAggregateBom` est un goal aggregator et ne doit pas être attaché au module enfant `minos-app` : CycloneDX 2.9.2 ignore alors l'exécution avec `Skipping CycloneDX on non-execution root`.

Contrat courant :

```text
format        CycloneDX JSON
specVersion   1.6
scope test    exclu
reactor       agrégé depuis la racine Maven
provider      org.cyclonedx:cyclonedx-maven-plugin:2.9.2
```

La distribution Windows embarque ensuite :

```text
supply-chain/minos.cdx.json
supply-chain/THIRD-PARTY-NOTICES.txt
RELEASE-MANIFEST.json
```

`RELEASE-MANIFEST.json` contient le SHA-256 et la taille de chaque fichier de la distribution, hors manifest lui-même, ainsi que la version et le commit Git exacts.

Le build produit aussi des sidecars de release :

```text
minos-<version>.cdx.json
minos-<version>.cdx.json.sha256
MINOS-<version>-THIRD-PARTY-NOTICES.txt
MINOS-<version>-THIRD-PARTY-NOTICES.txt.sha256
```

Ils sont publiés avec le setup, le ZIP et leurs checksums par `publish-windows-release.ps1`.

## Politique licences tierces

`scripts/release/generate-third-party-notices.py` dérive l'inventaire depuis le SBOM et exclut les composants `com.minos`.

En mode release M21, `--strict` impose qu'un composant tiers fournisse au moins une métadonnée de licence exploitable dans le SBOM. Une dépendance sans licence connue bloque donc la qualification jusqu'à clarification ou correction de ses métadonnées ; MINOS ne devine jamais une licence.

Le fichier de notices est un index de coordonnées et de métadonnées publiées. Il ne remplace pas le texte de licence autoritatif de chaque projet tiers.

## Notices et licences tierces dans les livrables

Le jar ombré redistribue des dépendances Java ; il garde leurs fichiers de notice et de licence (AUD-DEP-16, changement `conserver-les-notices-tierces`, octobre 2026).

| Entrée du jar | Contenu |
|---|---|
| `META-INF/NOTICE` | les notices de toutes les dépendances qui en livrent une (`META-INF/NOTICE`, `NOTICE.txt`, `NOTICE.md`), agrégées par `ApacheNoticeResourceTransformer` ; les paragraphes communs à plusieurs notices n'y figurent qu'une fois. Il commence par le nom de MINOS, son titulaire et une phrase qui dit que MINOS est propriétaire |
| `META-INF/LICENSE` | la licence de MINOS (`LICENSE` de la racine du dépôt) |
| `META-INF/licenses/<artefact>-<version>/` | les fichiers de licence et de notice de la dépendance, **copiés sans modification** (un répertoire par jar de dépendance : deux fichiers de même nom ne s'écrasent plus) |
| `META-INF/licenses/com.ongres.*/…` | les licences que le pilote PostgreSQL range lui-même, à leur chemin d'origine |

Mise en œuvre, dans `minos-app/pom.xml` : une étape `maven-dependency-plugin` (`unpack-dependencies`, phase `prepare-package`) extrait ces fichiers des dépendances d'exécution avant l'empaquetage. C'est un plugin de construction (version épinglée par `maven.dependency.plugin.version`), pas une dépendance : rien n'entre dans le classpath d'exécution ni dans le SBOM. `ApacheLicenseResourceTransformer` n'est **pas** utilisé : il retire les licences du jar. `ApacheNoticeResourceTransformer` écrit par défaut, au nom du projet ombré, un copyright et une attribution à l'Apache Software Foundation, même avec `addHeader=false` : son nom de projet, son organisation et sa phrase d'introduction sont donc renseignés pour MINOS.

Le test d'intégration `ShadedJarNoticesIT` ouvre le jar produit et échoue si la notice d'une dépendance embarquée manque dans `META-INF/NOTICE`, si un de ses fichiers de licence n'est pas gardé à l'identique dans son répertoire, si l'ombrage écrit une ligne qui mentionne Apache au nom de MINOS, ou si `META-INF/LICENSE` n'est pas la licence de MINOS. Les dépendances contrôlées sont calculées depuis le classpath du test : une dépendance ajoutée est contrôlée sans toucher au test.

Par livrable :

| Livrable | Ce qu'il contient |
|---|---|
| Jar ombré | les entrées ci-dessus |
| Distribution Windows | le jar, donc ses entrées, et `supply-chain/THIRD-PARTY-NOTICES.txt` (index de coordonnées issu du SBOM) |
| Images Docker (`Dockerfile.mcp.release`, `Dockerfile.mcp`) | le jar, et les mêmes fichiers extraits du jar pendant la construction sous `/opt/minos/licenses/` (`META-INF/NOTICE`, `META-INF/LICENSE`, `META-INF/licenses/…`), lisibles sans exécuter MINOS. La construction échoue si l'extraction ne produit rien ; `scripts/ci/qualify-docker-release.sh` compare l'empreinte de chaque fichier de l'image de release à celle de l'entrée du jar |

**Limites.**

- Douze dépendances ne livrent aucun fichier de licence dans leur jar (itu, JavaEWAH, json-schema-validator, jspecify, mcp, mcp-core, mcp-json-jackson3, protobuf-java, reactive-streams, reactor-core, scip-java-bindings, snakeyaml-engine) : il n'y a rien à conserver pour elles, et MINOS ne reconstitue pas un texte de licence. Elles ne sont couvertes que par l'index de coordonnées.
- Les outils de l'image de release qui ne viennent pas de Maven (Node.js et les paquets npm de scip-typescript et scip-python, Go, Rust, le SDK .NET, les indexeurs, les paquets Ubuntu) sont **hors périmètre** : leurs licences restent là où leur installation les pose (`node_modules`, archives et paquets d'origine), sans inventaire ni contrôle de MINOS. À rouvrir si un inventaire de licences de l'image est demandé.
- Ce n'est pas un avis juridique sur la compatibilité des licences.
- `Dockerfile.mcp` n'est construit par aucun workflow : son extraction est gardée par un test de contrat, pas par une image de CI.

## Intégrité

`scripts/release/check-supply-chain.py` vérifie :

- CycloneDX 1.6 ;
- présence de composants tiers ;
- cohérence du nombre de composants entre SBOM et notices ;
- présence des licences en mode strict ;
- cohérence `VERSION` / version demandée / commit exact ;
- cohérence du manifest ;
- SHA-256 et taille de chaque fichier ;
- absence de fichier non déclaré ou de chemin stale dans le manifest.

Les ZIP, setup, SBOM et notices disposent chacun d'un sidecar `.sha256`.

## Authenticode

La signature Windows n'est jamais simulée.

Le helper :

```powershell
.\scripts\release\sign-windows-artifact.ps1 `
  -Artifact .\target\dist\MINOS-<version>-windows-x64-setup.exe `
  -CertificateThumbprint <thumbprint> `
  -TimestampUrl <url-optionnelle>
```

utilise `signtool.exe`, SHA-256 et vérifie ensuite `Get-AuthenticodeSignature`.

Ce script suppose un certificat **déjà installé dans un magasin de la machine** (`signtool /sha1`) : il n'est pas branchable tel quel sur un runner GitHub hébergé, et **aucun workflow ne l'appelle**. **État réel : les releases ne sont pas signées.** C'est un risque accepté (R-28 de [`docs/architecture/risks/register.md`](../architecture/risks/register.md), décision D2 de `attester-et-signer-la-release-windows` du 2026-10-24) : aucun service de signature n'est accessible à un mainteneur individuel établi en France. Révision à la création d'une structure juridique dans l'Union européenne, ou si des utilisateurs bloquent sur SmartScreen, au plus tard le 2027-10-24. Le texte de chaque release commence par cet état et par la commande de vérification ci-dessous (`Get-ReleaseIntegrityNotes` de `release-signature.ps1`, gabarits `scripts/release/release-integrity-notes-unsigned.md` et `-signed.md`, cas de `test-release-signature.ps1`).

**Garde-fou (AUD-DEP-06).** `scripts/release/release-signature.ps1` lit deux variables du dépôt, transmises par `release-windows.yml` : `MINOS_REQUIRE_SIGNED_RELEASE` (`1` : signature exigée ; `0` ou absente : non exigée ; toute autre valeur échoue) et `MINOS_SIGNING_MODE`. Aucun mode n'est encore implémenté : exiger la signature fait échouer le job `build` **avant toute construction**. Quand elle sera active, chaque exécutable de la distribution et l'installateur devront porter une signature Authenticode `Valid` **et horodatée** (une signature sans horodatage expire avec son certificat). Sans exigence, rien n'est signé à moitié et le manifeste de release écrit `"authenticode": {"required": false, "state": "unsigned"}` (`create-release-manifest.py`, contrôlé par `check-supply-chain.py`). Ordre imposé : signature, puis manifeste et sommes, puis qualification ; la qualification (`publish-windows-release.ps1`, fonction `Verify-Sha256`) recalcule la somme de chaque fichier publié dans les deux modes et échoue si un fichier a changé après le calcul de sa somme. Tests : `scripts/release/test-release-signature.ps1` (PowerShell 7 dans `invariants`, Windows PowerShell 5.1 dans `Verify (windows-2022)`).

**Attestation de provenance.** Le job `publish` de `release-windows.yml` atteste chaque fichier publié (installateur, zips complet et lite, SBOM, notices) par `actions/attest-build-provenance`, et le job `publish` de `intellij-plugin-release.yml` atteste l'archive du plugin ; `id-token: write` et `attestations: write` ne sont accordés qu'à ces deux jobs (`check-workflow-pins.py`). Vérifier un téléchargement :

```powershell
gh attestation verify .\MINOS-<version>-windows-x64-setup.exe --repo FTurleque/minos-code-intelligence
```

La vérification nomme le workflow et le commit qui ont produit le fichier ; elle est indépendante de l'hébergement des `.sha256`. GitHub porte une attestation pour chacun des huit artefacts de la release v1.3.0, hors fichiers `.sha256` (run `42756786543`). **Non relevé** : `gh attestation verify` sur un fichier téléchargé.

## Gate M21-S5

Entrée autoritative locale :

```powershell
.\scripts\history\m21\run-s5.ps1 -ExpectedHead <sha>
```

Le runner :

1. rejoue le gate M21/M20 exact-head ;
2. reconstruit le package de release sans répéter les tests déjà passés par le gate core ;
3. génère le SBOM agrégé depuis la racine Maven ;
4. génère notices et manifest ;
5. vérifie tous les checksums ;
6. construit le setup ;
7. rejoue install/uninstall ZIP + setup via `publish-windows-release.ps1 -ValidateOnly` ;
8. vérifie le statut Authenticode selon la politique locale ;
9. confirme HEAD inchangé et worktree propre.

## Images de conteneur : mise à jour des digests par Dependabot

Toutes les images sont écrites `<image>:<tag>@sha256:<digest d'index>` (gate `scripts/quality/check-image-pins.py`). Dependabot (`.github/dependabot.yml`) les suit par **deux** écosystèmes, chacun avec ses propres fichiers :

| Écosystème | Fichiers lus (`directory: "/docker"`) | Ce qu'il met à jour |
| --- | --- | --- |
| `docker` | `Dockerfile.mcp`, `Dockerfile.mcp.release` (`FROM`) | l'image de base Temurin (le majeur est ignoré : il doit suivre `maven.compiler.release`) |
| `docker-compose` | `compose-mcp.prod.yaml`, `compose-mcp.connected.yaml` (`image:`, y compris le défaut d'un `${VAR:-<image>:<tag>@sha256:…}`) | les images `pgvector/pgvector` (défaut de `MINOS_POSTGRES_IMAGE`) et `ollama/ollama` (défaut de `MINOS_OLLAMA_IMAGE`) du compose connecté |

Dependabot réécrit **ensemble** le tag et le digest, ou seulement le digest quand le tag n'a pas bougé (reconstruction du tag amont). Pour pgvector il ne compare que les tags de même suffixe (`-pg17`) : un changement de majeur PostgreSQL n'est jamais proposé. Il ne lit pas `${MINOS_IMAGE}` (l'image MINOS elle-même, sans défaut) ni les services `build:`.

**Pourquoi les fichiers s'appellent `compose-mcp.*.yaml`.** L'écosystème `docker-compose` ne retient un fichier que si son nom correspond à `(docker-)?compose(-\w+)?(\.[\w-]+)?\.ya?ml` (`FILENAME_REGEX`, `docker_compose/file_fetcher.rb` de `dependabot-core`) : au plus **un** segment pointé. Les anciens noms à deux segments pointés étaient invisibles pour lui, donc les digests pgvector et ollama, épinglés par le lot S11, ne se seraient jamais mis à jour ; ce n'est plus le cas. `check-image-pins.py` refuse un fichier compose de `docker/` dont le nom sort de ce motif, et l'absence de l'entrée `docker-compose` pour `/docker` dans `dependabot.yml` (auto-tests rouge puis vert).

**Ce que Dependabot ne fait pas, et qui reste à la charge de la revue de sa PR :**

1. Il ne sait pas pourquoi une version est montée. Une PR pgvector ou ollama se relit avec les notes de version de l'amont : pgvector peut demander `ALTER EXTENSION vector UPDATE` sur une base existante, Ollama peut changer le comportement d'un runner ou l'empreinte mémoire. Une image pgvector peut aussi changer de glibc : ouvrir avec elle une base créée par l'image précédente et, si PostgreSQL signale `collation version mismatch`, ajouter ce passage à la procédure de réindexation ([Runtime Docker](../user/docker-runtime.md#mise-à-jour-dune-installation-existante--image-postgresql)).
2. Les plafonds mémoire et PID du compose (`x-limits-ollama`, `x-limits-postgres`, `docs/user/docker-runtime.md`, « Mesures et marges ») ont été **mesurés** sur les versions épinglées au moment de S11 : après une montée d'Ollama ou de pgvector, rejouer la mesure avant de fusionner.
3. Il ne lance pas la qualification Docker (`docker-upgrade-qualification.yml`, déclenchée à la main) : la lancer avant de fusionner une PR qui touche l'image du compose.
4. Le gate `check-image-pins.py` reste rouge si Dependabot produisait un tag sans digest ou un digest sans tag ; il ne dit rien du bien-fondé de la montée.

**Ce qui a été vérifié, et ce qui ne l'a pas été.** Rejoué hors ligne sur les fichiers réels (S23-SUIVI, « Renommage des compose ») : le nom est apparié ; les `FROM` des Dockerfile ne le sont pas ; l'analyse lit deux dépendances (`pgvector/pgvector` `0.8.2-pg17`, `ollama/ollama` `0.32.0`) avec leur digest ; la réécriture du défaut interpolé ne change que la ligne visée (digest seul, ou tag et digest). **Non rejoué** : l'interrogation du registre Docker Hub et le choix du tag candidat (lus dans `docker/update_checker.rb`, non exécutés) : la première PR de Dependabot sur ces fichiers est la preuve de bout en bout, à surveiller le lundi suivant la fusion.

## Veille des vulnérabilités : ce qui est livré, et par quoi c'est suivi

Constat AUD-DEP-03 (audit du 10 octobre 2026). Le tableau dit, pour chaque famille de composants livrés, quel outil signale une vulnérabilité et à quel moment. Une ligne « non couvert » est une limite déclarée, pas un oubli.

| Composant livré | Montées proposées par | Vulnérabilités signalées par | Moment |
|---|---|---|---|
| Dépendances Maven du reactor | Dependabot (`maven`, `/`) | dépendances directes : OSV-Scanner, job `Dependency vulnerability gate` de `pr-ci.yml` (check exigé), pour celles dont il établit la version en lisant les `pom.xml` ; toutes les dépendances résolues, transitives et de test comprises : OSV-Scanner sur l'inventaire CycloneDX écrit par Maven, job `Verify (ubuntu-24.04)` (« Inventaire Maven résolu ») ; en complément OWASP Dependency-Check (`code-audit.yml`), dont la résolution transitive échoue pour 13 modules sans faire échouer le contrôle (constaté le 2026-12-29) | chaque PR pour OSV-Scanner ; à la demande pour Dependency-Check |
| Dépendances Gradle du plugin IntelliJ | Dependabot (`gradle`, `/minos-intellij`) | OSV-Scanner, même job, sur les verrous et les sommes de `minos-intellij` (« Dépendances du plugin IntelliJ », puce « OSV ») | chaque PR |
| Actions GitHub | Dependabot (`github-actions`) | épinglage par SHA (`check-workflow-pins.py`) ; pas de veille d'avis | chaque PR |
| Images de conteneur | Dependabot (`docker`, `docker-compose`, `/docker`) | épinglage par digest (`check-image-pins.py`) ; pas de veille d'avis sur le contenu des images | chaque PR |
| Verrous npm de scip-typescript et de scip-python (66 paquets) | personne : une montée est un changement de catalogue qualifié (ADR 0040) | OSV-Scanner, même job, par `--lockfile=package-lock.json:<chemin>` | chaque PR |
| Catalogue `embedded-tools.json` (7 providers, 9 artefacts, 2 composants assemblés) et les 70 jars de `scip-java-classpath.lock.json` | personne : changement de catalogue qualifié | `scripts/quality/check-embedded-tools-advisories.py` (API OSV, calendrier de support de Node.js), workflow `embedded-tools-advisories.yml` | chaque lundi, et à la demande |

### Inventaire Maven résolu

Le job `Dependency vulnerability gate` lit les `pom.xml` sans résoudre les dépendances. Après son `clean verify`, le job `verify` (Ubuntu) écrit donc avec le plugin CycloneDX des releases (version `cyclonedx.maven.plugin.version` du `pom.xml`) l'inventaire `target/sbom/minos.cdx.json`, portée de test comprise, et le fait analyser par la même action OSV-Scanner. `scripts/quality/check-maven-inventory.py` refuse d'abord un inventaire absent, illisible ou sans composant tiers versionné : l'action rend un succès quand elle ne trouve aucun paquet. `check-ci-wiring.py` (règle 6) tient ce câblage.

Aucun fichier `osv-scanner.toml` n'agit sur ce dossier généré : un avis sans correctif demandera un fichier de dérogations passé à l'analyse par `--config`.

### Verrous npm

OSV-Scanner reconnaît un verrou npm à son nom de fichier, `package-lock.json`. Les deux verrous livrés portent le nom de leur outil en préfixe (`scip-typescript-package-lock.json`, `scip-python-package-lock.json`) et restent à leur place : ils sont lus par chemin par les gestionnaires Java, le catalogue, l'image Docker et un lanceur. Ils sont donc passés un par un au scan (`scan-args` de `pr-ci.yml`). `scripts/quality/check-ci-wiring.py` calcule la liste des `*package-lock.json` rangés sous un `src/main/resources` et échoue si l'un d'eux manque aux arguments, ou si un argument nomme un fichier absent.

Un avis qui ne s'applique pas à la version verrouillée, ou qui n'a pas de correctif atteignable, se déroge dans un fichier `osv-scanner.toml` placé à côté des verrous, dans `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/`. OSV applique ce fichier aux verrous de son dossier, et le build de `minos-provider-scip` l'exclut du jar. Une dérogation y nomme **un avis** (`[[IgnoredVulns]]`), porte une raison et une échéance (`ignoreUntil`), et le scan signale de nouveau l'avis à cette date. Elle se retire dès que son avis ne vise plus aucune version verrouillée du dossier. Aucune n'est en vigueur pour ces verrous, et le fichier n'existe donc pas : celle de `glob` 7.2.3 a été retirée le 2026-12-30, [GHSA-c6wh-w8c3-cv3g](https://osv.dev/GHSA-c6wh-w8c3-cv3g) ne visant plus que les versions 14.0.0 à 14.0.5 (fiche modifiée le 2026-12-21). La seule dérogation `osv-scanner.toml` du dépôt est celle d'`undertow-core` (« Dépendances du plugin IntelliJ », puce « OSV »).

Dependabot n'a pas d'écosystème `npm`, volontairement : ces verrous **sont** l'arbre installé chez l'utilisateur, et une PR automatique en changerait le contenu sans la qualification du catalogue.

### Catalogue des outils embarqués

Le script lit le catalogue et une table qu'il porte (`WATCHES`) : pour chaque identifiant, les paquets à interroger (écosystème OSV, nom), un calendrier de support, ou la raison pour laquelle il n'est pas suivi. Un composant du catalogue absent de la table fait échouer le script, comme une entrée de table que le catalogue n'a plus : aucun composant n'est oublié en silence. L'auto-test (`--self-test`, réponses simulées, sans réseau) tourne dans le job `invariants` et le prouve sur le catalogue réel à chaque PR.

Le verrou du classpath de scip-java contient des noms de jars, pas des coordonnées : la table `CLASSPATH_GROUPS` du script donne le groupe Maven de chaque artefact (établie sur un cache Coursier dont les 70 jars avaient l'empreinte SHA-256 du verrou). Elle se met à jour avec le verrou, à chaque montée de scip-java ; un jar sans groupe fait échouer le script.

Sa sortie a toujours quatre sections : composants touchés par un avis, composants hors support, constats sous dérogation, composants **non couverts**. Codes de sortie : `0` rien à signaler ; `1` un composant est touché ou hors support, ou la table ou une dérogation est fausse ; `2` le service d'avis ou le calendrier n'a pas pu être lu. Un échec réseau n'est jamais lu comme « aucun avis ».

Non couverts, par construction (la sortie du script fait foi) :

| Composant | Ce qui n'est pas suivi | Raison |
|---|---|---|
| Coursier | tout | lanceur natif épinglé par un commit de `coursier/launchers` : le catalogue n'a pas de version publiée à comparer |
| scip-clang, rust-analyzer | tout | binaires téléchargés d'une page de releases : aucune base d'avis ne les décrit par un nom de paquet et une version |
| Node.js | les avis du runtime | OSV n'a pas d'écosystème pour un binaire de runtime ; seule la fin de support de la ligne de version est contrôlée |
| Apache Maven | les bibliothèques tierces de la distribution | seuls `maven-core`, `maven-compat` et `maven-embedder` sont interrogés |
| scip-dotnet, scip-go | les bibliothèques incluses dans le paquet ou le binaire | seul le paquet publié (NuGet, module Go) est interrogé |

Le workflow est planifié et n'est pas un check exigé : un avis publié en semaine ne doit pas rendre rouges les PR sans rapport. GitHub n'exécute un workflow planifié que depuis la branche par défaut ; avant la promotion vers `main`, il se lance à la main (`workflow_dispatch`).

### Traiter une alerte

La veille ne modifie rien. Quand le workflow est rouge :

1. Lire la sortie : la section dit le composant, l'avis (lien OSV) ou la date de fin de support. Un code `2` n'est pas une alerte : relancer le workflow.
2. Évaluer si l'avis touche l'usage que MINOS fait du composant (l'outil s'exécute dans le bac à sable, sans réseau, sur du code non fiable).
3. Corriger par une **montée du catalogue qualifiée** (skill `minos-dependency-update`, ADR 0040) : version, empreintes, verrou, `sync-tools-manifest.py`, qualification Windows et Docker. Un avis sur un jar du classpath de scip-java se corrige d'abord en montant scip-java. Si aucune version ne l'embarque corrigé, un **forçage nominatif** est permis ([ADR BE-0091](../architecture/adr/BE-0091-providers-scip-polyglottes-livres-dans-le-paquet.md)). Il porte sur une seule dépendance transitive, jamais scip-java lui-même. Il est déclaré dans `forcedVersions` du verrou avec l'avis et sa raison, et contrôlé par `check-tools-manifest.py`. Le verrou est régénéré par `python scripts/release/build-embedded-tools.py --update-classpath-lock`, qui recalcule toutes les sommes, et une indexation Java réelle sous le bac à sable Linux le prouve. Le forçage se retire à la première version de scip-java qui embarque la correction. Un jar n'est jamais remplacé à la main.
4. Si aucun correctif n'existe ou si l'avis ne s'applique pas : inscrire une **dérogation datée** dans `scripts/quality/embedded-tools-advisory-waivers.json` (`component`, `finding` : identifiant de l'avis ou `end-of-support`, `reason`, `expires`) et le risque au registre (`docs/architecture/risks/register.md`). Une dérogation échue redevient un échec ; une dérogation qui ne correspond plus à aucun constat échoue aussi, pour être retirée.

### Traiter une alerte sur une dérogation OSV

Le même workflow lance `python scripts/quality/check-osv-waivers.py --watch` : l'étape s'exécute même si celle du catalogue a échoué. Elle envoie à OSV les noms et versions des paquets verrouillés à côté de chaque `osv-scanner.toml`, liste chaque dérogation avec son échéance, et échoue (code `1`) dans trois cas ; le troisième se cumule avec l'un des deux autres :

- **échéance dans 21 jours ou moins, ou passée** : réévaluer l'avis avant que `osv-scan`, contrôle exigé, ne bloque les PR. S'il est corrigé, monter la dépendance et retirer la dérogation ; sinon, la renouveler avec une nouvelle date et une raison relue ;
- **échéance à plus de 180 jours** : une acceptation temporaire ne dure pas plus longtemps sans relecture ; écrire une date plus proche ;
- **avis qu'OSV ne rend plus** pour aucun paquet verrouillé dans le dossier : retirer la dérogation, et le fichier s'il n'en contient plus ; ou, si elle est écrite sous un alias (un CVE pour un GHSA), écrire l'identifiant exact rendu par OSV. Le message nomme les verrous lus : un verrou d'une autre forme n'est pas pris en compte.

Un code `2` veut dire qu'OSV n'a pas pu être lu : aucun verdict sur l'utilité des dérogations, relancer le workflow. Les alertes d'échéance, connues sans réseau, sont affichées quand même. La forme d'une dérogation est contrôlée à chaque PR ([gate](quality-gates.md#dérogations-osv-check-osv-waiverspy)) ; un fichier mal formé arrête aussi la veille, avant toute requête.

## Téléchargements Docker Hub authentifiés

Docker Hub limite les téléchargements anonymes par adresse de runner. Le 9 octobre 2026, la limite (« 429 toomanyrequests ») a fait échouer les images de base (`golang`, `rust`, `eclipse-temurin`), `pgvector` des tests PostgreSQL et les qualifications Docker, contrôles obligatoires compris.

Les jobs Linux qui téléchargent des images passent par `docker/login-action` (épinglé par SHA) quand les secrets du dépôt existent :

| Secret | Contenu |
|---|---|
| `DOCKERHUB_USERNAME` | nom du compte Docker Hub |
| `DOCKERHUB_TOKEN` | jeton d'accès Docker Hub en **lecture seule** (*Account settings → Personal access tokens*, droits « Public Repo Read-only ») |

Jobs concernés : `Verify (ubuntu-24.04)` de `pr-ci.yml`, `docker-release-validation.yml`, `release-promotion-gate.yml`, `docker-upgrade-qualification.yml` et le job PIT de `code-audit.yml`. Sans ces secrets (dépôt non configuré, PR depuis un fork), l'étape est sautée et les téléchargements restent anonymes : rien ne casse, la limite s'applique.

**Durée de la connexion (AUD-DEP-13).** Un job connecté tire ce dont il a besoin puis exécute `docker logout` dans la première étape `run:` qui suit la connexion, avant tout plugin Maven, test ou script de qualification :

- `docker-release-validation.yml` tire les `FROM` épinglés de `docker/Dockerfile.mcp.release` et l'image PostgreSQL de la qualification de l'explorateur, lue avant la connexion par `bash scripts/dev/start-test-postgres.sh --print-image` ;
- `pr-ci.yml` `verify` (Linux) et `code-audit.yml` `mutation` tirent l'image PostgreSQL de test, lue avant la connexion par `bash scripts/dev/start-test-postgres.sh --print-image` (le défaut épinglé de `MINOS_POSTGRES_IMAGE`), puis démarrent le conteneur après la déconnexion, avec un mot de passe généré par le job et masqué. Aucun test ne démarre de conteneur ni ne parle au démon Docker : Testcontainers et docker-java ne font pas partie des dépendances.

Restent connectés, nommément et avec leur raison dans `DOCKER_LOGIN_KEPT` de `scripts/quality/check-workflow-pins.py` :

| Job | Raison |
|---|---|
| `docker-upgrade-qualification.yml` `real-docker-upgrade` | le candidat A est construit depuis un autre commit, dont le Dockerfile peut nommer d'autres empreintes |
| `release-promotion-gate.yml` `docker-upgrade-qualification` | le candidat A est `main`, même raison |

Le gate refuse tout autre job qui exécute du code connecté, toute entrée de la liste qui ne désigne plus un job connecté et l'étape de déconnexion qui lance du code du dépôt (un script de `scripts/`, le wrapper Maven).

**Lancer les tests PostgreSQL sans la CI.** `bash scripts/dev/start-test-postgres.sh` (ou `scripts/dev/start-test-postgres.ps1`) démarre le conteneur épinglé sur `127.0.0.1` et affiche le mot de passe généré et les propriétés à passer à Maven. Exporter `MINOS_TEST_POSTGRES_PASSWORD` avec la valeur affichée, puis :

```bash
./mvnw -B -ntp -pl minos-storage -am verify "-Dminos.postgresql.tests.required=true" \
  "-Dminos.postgresql.test.url=jdbc:postgresql://127.0.0.1:55432/postgres" "-Dminos.postgresql.test.user=minos"
```

Détail : [`testing.md`](testing.md). Les tests des autres modules ne démarrent aucun conteneur.

**Portée du jeton : « Public Repo Read-only »**, vérifiée dans Docker Hub par le propriétaire du compte le 2026-10-28 (tâche 4.1 de `durcir-les-workflows-github`). L'API de Docker Hub ne permet pas de la lire : la vérification se refait à la main à chaque recréation du jeton, et se date ici. Elle borne ce que peuvent lire les deux jobs de la liste fermée ; les jobs de test ne lisent pas le jeton : ils se déconnectent avant de démarrer le conteneur de test et de lancer Maven.

## Téléchargement de scip-java dans l'image Docker

L'étape scip-java de `docker/Dockerfile.mcp.release` résout `org.scip-code:scip-java` pendant la construction de l'image. Le cache Maven du runner n'y entre pas, et Maven Central peut répondre 429 pendant plusieurs minutes (le 2026-12-23, au moins de 11:43 à 11:51 UTC).

**Repli.** Chaque tour (cinq au plus, 30 à 120 secondes d'attente entre deux) essaie `central`, puis la copie de Maven Central hébergée par Google, `https://maven-central.storage-download.googleapis.com/maven2`. Sa page d'accueil la dit mise à jour douze fois par jour, sans support officiel de Google : elle sert de repli, jamais de source de confiance.

Une tentative nomme un seul dépôt par `COURSIER_REPOSITORIES`. Avec une liste, Coursier ne télécharge un jar que depuis le dépôt qui a servi son POM : un 429 en cours de résolution fait échouer la commande sans repli. Les miroirs de Coursier (`repositories.mirrors`, `mirror.properties`) ne conviennent pas non plus : ils remplacent un dépôt, ils ne prennent pas le relais.

**Intégrité.** Coursier ne compare un fichier qu'à une somme SHA-1 servie par le même dépôt, et l'accepte si cette somme manque. Le contrôle est donc fait par l'image : le SHA-256 de chaque jar résolu, avec son nom, forme une liste triée dont l'empreinte doit égaler `SCIP_JAVA_CLASSPATH_SHA256`, inscrite au catalogue (`classpathSha256` de scip-java dans `embedded-tools.json`). Un jar différent, ajouté ou manquant, d'où qu'il vienne, arrête la construction avant que scip-java ne soit lancé. `cs launch` et `cs bootstrap` ne lisent ensuite que le cache (`--mode offline`). `check-tools-manifest.py` garde cet ordre.

**Monter scip-java.** La construction échoue sur l'empreinte et affiche la liste des jars. Comparer cette liste à `scip-java-classpath.lock.json` régénéré avant de recopier la nouvelle empreinte (`sha256sum` de la liste affichée) au catalogue, puis lancer `sync-tools-manifest.py --write`. Seuls peuvent différer les jars que `forcedVersions` déplace : l'image ne force aucune version ([ADR BE-0091](../architecture/adr/BE-0091-providers-scip-polyglottes-livres-dans-le-paquet.md), point 23). Pour scip-java 0.13.2, 68 des 70 jars sont ceux du verrou ; les deux autres sont `guava-33.6.0-jre.jar` et `jspecify-1.0.0.jar`, contre 33.7.2-jre et 1.0.1 dans le verrou.

**Rejouer le repli.** `docker build --add-host repo1.maven.org:127.0.0.1 --target admin …` rend Maven Central injoignable pour Coursier.

## Cache Maven des workflows

`actions/setup-java` (`cache: maven`) range `~/.m2/repository` sous une clé exacte, l'empreinte des `pom.xml` et du wrapper, et n'accepte aucune clé de repli. Un commentaire changé dans un POM suffit donc à vider le dépôt local de tous les jobs, et Maven Central répond 429 à ceux qui téléchargent tout en même temps.

**Un seul job écrit, sauf une exception nommée.** Une entrée de cache est immuable : le premier job qui l'enregistre en fixe le contenu. `Verify` (`pr-ci.yml`, une entrée par système) écrit, et seulement sur `main` (`cache-read-only: ${{ github.ref != 'refs/heads/main' }}`) : son `clean verify` résout tous les plugins, alors qu'un job `package` laisserait une entrée sans `maven-clean-plugin` ni les plugins de test. Les autres workflows portent `cache-read-only: true`. Une PR n'ajoute aucune entrée au quota du dépôt (10 Go).

**Exception : `release-windows.yml`.** Le job `build` de la release n'est pas en lecture seule. Elle part d'un commit de `main`, où `Verify` enregistre l'entrée sous la même clé, et une entrée existante ne se réécrit pas : la release n'écrit que si cette entrée manque (`Verify` pas encore terminé ou en échec, entrée évincée par GitHub). Le workflow ne contrôle pas ce point : il exige les runs réussis de `windows-installer.yml` et de `windows-in-place-upgrade.yml` sur le commit exact, pas celui de `Verify`. L'exception est gardée parce qu'une modification du workflow de release ne se prouve qu'en publiant.

**Garde.** `check-workflow-pins.py` refuse une étape `setup-java` à `cache: maven` sans `cache-read-only: true`, une autre expression que celle de `Verify`, et `actions/cache` ou `actions/cache/save` dans un workflow déclenché par `pull_request`. L'exception est nommée avec sa raison dans `MAVEN_CACHE_WRITERS` ; une entrée devenue sans objet fait échouer le gate.

**Repli des pull requests.** Quand la clé exacte manque (`cache-hit` à `false`), une étape `actions/cache/restore` restaure la dernière entrée de `main` par préfixe (`setup-java-<OS>-x64-maven-`) ; Maven ne télécharge que ce qui a changé. L'étape existe dans les workflows Maven déclenchés par `pull_request`. Sur `main`, un POM modifié repart d'un dépôt local vide, pour que l'entrée ne garde pas les anciennes versions.

- `path` est écrit en toutes lettres (`/home/runner/.m2/repository`, `C:\Users\runneradmin\.m2\repository`) : GitHub calcule la version d'une entrée sur la chaîne du chemin, et `~/.m2/repository` ne retrouve aucune entrée de `setup-java`. Contrôle : `gh api repos/FTurleque/minos-code-intelligence/actions/caches` donne le champ `version`, égal au SHA-256 de `<chemin>|zstd-without-long|1.0` (`|windows-only` avant `|1.0` sous Windows).
- L'étape est recopiée dans chaque workflow, pas factorisée en action locale : le workflow d'une PR vient du commit de fusion et l'arbre extrait est la tête de la PR, si bien qu'une branche en retard n'aurait pas l'action ; `check-workflow-pins.py` et Dependabot ne lisent pas non plus `.github/actions/`.
- Après une montée de `setup-java`, vérifier dans le journal d'une PR qui modifie un POM la ligne `Cache restored from key: setup-java-…` de l'étape de repli. `Cache not found for input keys` signale un préfixe ou un chemin changé.

**Portée.** GitHub cloisonne les entrées par référence : ce qu'une PR écrirait n'est lisible que par elle, jamais par `main` ni par une release. `release-windows.yml` garde la clé exacte, sans repli ; `reproducible-build.yml`, qu'il appelle, n'a de repli que sur l'événement `pull_request`.

## Jeton du dépôt et délais des jobs (AUD-DEP-12)

Chaque `actions/checkout` porte `persist-credentials: false` : le jeton du dépôt ne reste pas dans `.git/config` pour les étapes suivantes. Rien ne casse **parce que le dépôt est public** : les opérations Git qui suivent un checkout (`git fetch origin main` de `pr-ci.yml`, `git fetch --tags` et `git ls-remote` de `release-windows.yml` et de `publish-windows-release.ps1`) sont anonymes, aucun workflow ne pousse, et les appels `gh` reçoivent `GH_TOKEN` par variable d'environnement. Si le dépôt devenait privé, ces opérations devraient s'authentifier explicitement, dans la seule étape qui en a besoin.

Chaque job qui s'exécute sur un runner (`runs-on`) déclare `timeout-minutes` ; un appel de workflow réutilisable (`uses:` au niveau du job) n'a pas de runner et en est exempté. Les deux règles sont gardées par `check-workflow-pins.py`.

## Jeton SonarCloud et code d'une pull request (AUD-DEP-05)

Le job `sonar` de `pr-ci.yml` reçoit `SONAR_TOKEN` et **n'exécute aucun code du dépôt** : ni `mvnw`, ni script de `scripts/`, ni action locale. Il ne compile rien. Le job `Verify (ubuntu-24.04)`, qui exécute le code de la PR sans le jeton SonarCloud, publie les fichiers `.class` principaux et de test de chaque module (artefact `sonar-binaries-Linux`, rétention 3 jours ; `minos-app` construit dans le `target/` de la racine, que le job lit pour lui) ; les deux jobs `Verify` publient leurs rapports JaCoCo XML par module. Le job `sonar` télécharge ces artefacts dans des répertoires à part (`sonar-binaries/`, `coverage-reports/`) et les traite comme des **données** : rien n'en est exécuté. L'arbre extrait de la PR est lui aussi une donnée.

Étapes du job `sonar`, dans l'ordre : extraction du head de la PR (`persist-credentials: false`), téléchargement des artefacts, contrôle de présence du jeton (seule étape à jeton avec l'analyse, sans code du dépôt), contrôle des entrées **sans secret** (refus de tout `sonar-project.properties` de l'arbre, à toute profondeur ; modules du reactor tous nommés `minos-*`, chacun avec ses classes ; rapports Linux présents et tous lus par les motifs du scanner), puis analyse par l'action `SonarSource/sonarqube-scan-action` épinglée par SHA de commit. L'hôte (`sonar.host.url`), l'organisation et le projet, les sources, binaires et rapports sont écrits dans le workflow, en dernier dans les arguments ; la PR ne choisit ni l'hôte ni le proxy qui accompagnent le jeton.

Action du scanner relue le 2026-12-23 : `v9.0.0`, commit `df8fcbf68e4d0aa897a60b23717c13dec6bfe079` (résolu par `gh api repos/SonarSource/sonarqube-scan-action/commits/v9.0.0`). Avis de sécurité publiés du dépôt de l'action (`gh api repos/SonarSource/sonarqube-scan-action/security-advisories`) : `GHSA-f79p-9c5r-xg88` (versions ≥ 4 et ≤ 5.3.0, corrigé en 5.3.1) et `GHSA-5xq9-5g24-4g6f` (versions ≥ 4 et < 6, corrigé en 6.0.0) ; aucun ne concerne la v9.0.0. Le changement majeur de cette version, le retrait de la dépendance à `unzip` sous Windows, porte sur les actions `install-build-wrapper` et `deprecated-c-cpp` du même dépôt, que le job `sonar` n'appelle pas ; ce job tourne sous Ubuntu. D'après son `action.yml` et ses sources lus à ce commit, l'action télécharge le scanner CLI (version 8.5.0.16571 par défaut), sauf s'il est déjà dans le cache d'outils du runner, et vérifie sa **signature GPG** avant de l'extraire et de l'exécuter : l'empreinte de la clé de SonarSource est écrite dans l'action, et une signature fausse ou l'absence de `gpg` fait échouer l'étape. Le workflow laisse `skipSignatureVerification` à sa valeur par défaut, `false`. Les arguments sont découpés sans shell par l'action, et aucun n'est une expression. `check-workflow-pins.py` refuse un écart entre la version et le commit écrits ici, sous la forme « version, commit », et ceux de l'action qui reçoit `SONAR_TOKEN` dans `pr-ci.yml` (AUD-DEP-20) : une montée de l'action demande de refaire cette relecture.

`check-workflow-pins.py` garde cette isolation dans les workflows déclenchés par `pull_request`, **par job** et sans liste d'exception :

- un job dont une étape reçoit un secret (par son `env:`, son script, ou le `with:` d'une action autre que `docker/login-action`, régie par la règle de déconnexion de Docker Hub) ne contient aucune étape qui lance `mvnw`, un script de `scripts/` ou une action locale (`uses: ./…`) : les étapes d'un job partagent le runner, `$HOME`, `~/.m2` et `.mvn/` ;
- aucun `env:` de job ou de workflow ne référence de secret, hors `secrets.DOCKERHUB_USERNAME` (un identifiant, pas un jeton) sous la variable `DOCKERHUB_USERNAME` : remonter le jeton au niveau du job le donnerait à toutes les étapes. Chaque référence de la valeur est jugée, `secrets['NOM']` et le contexte `secrets` entier compris ;
- un tel `env:` est vide (`{}`) ou un bloc d'entrées `NOM: valeur`, chacune sur sa ligne, nom en lettres, chiffres, `_` et `-` : toute autre forme est refusée, avec ou sans secret (clé à point, à espace, échappée ou complexe `?`, valeur sur plusieurs lignes, `\` entre guillemets doubles, ancre, alias, étiquette, collection, `env:` en ligne ou tenu par une expression) (AUD-SEC-23) ;
- l'`env:` de `container:` et de chaque service de `services:` suit les deux règles précédentes, car les étapes du job peuvent le lire. Leurs `credentials:` peuvent référencer un secret : le runner les supprime avant la première étape. Un `container:` est un nom d'image ou un bloc de clés simples, `services:` un bloc de tels blocs ; toute autre forme est refusée ;
- toute référence au contexte `secrets` dans une expression d'une étape compte comme un secret reçu : autre casse, `secrets['NOM']`, contexte entier, valeur sur plusieurs lignes, script, commentaire compris. Une valeur dont le texte n'est pas visible (alias, ancre, étiquette, caractère échappé) compte aussi. Une référence sans nom lisible compte comme `SONAR_TOKEN` pour les règles de l'analyse et de sa relecture ;
- un job qui donne `SONAR_TOKEN` à une étape refuse un `sonar-project.properties` dans une étape `run:` placée avant l'analyse, et l'étape d'analyse écrit `sonar.host.url`, `sonar.organization` et `sonar.projectKey` en valeurs littérales.

**Limites** : l'analyse se fait sans `sonar.java.libraries` (pas de classpath de compilation transmis) ; le scanner le signale dans son journal et certaines règles Java peuvent être moins précises. La transmission des JAR de compilation depuis `Verify` reste à mesurer par la PR d'essai (taille de l'artefact, écart d'anomalies avec la dernière analyse Maven). Le contrôle « couverture importée pour au moins autant de modules que de rapports » de l'ancien job lisait le journal du plugin Maven ; le journal de l'action n'est pas lisible par une étape suivante : le contrôle porte désormais, avant l'analyse, sur les rapports donnés au scanner (présents, tous lus par ses motifs), et l'import réel se vérifie dans le journal de la CI. **Le type du jeton n'a pas été vérifié** (tâche manuelle : SonarCloud, secret du dépôt et secret Dependabot ; consigner le type ici, jamais la valeur).

## Construction reproductible (AUD-DEP-11)

Deux constructions du même commit, sur le même système, donnent le même JAR ombré. `project.build.outputTimestamp` est écrit dans le POM racine (`2026-01-01T00:00:00Z`, valeur d'un build sans Git ou de développement) et les scripts qui construisent un livrable (`build-windows-distribution.ps1`, `qualify-docker-release.sh`) passent la date du commit. Maven 3.10, celui du wrapper, fixait déjà une date par défaut ; Maven 3.9, que l'enforcer accepte, non : le POM ne dépend plus de la version de Maven. `requirePluginVersions` refuse tout plugin sans version, phases `clean`, `deploy` et `site` comprises.

Vérifier soi-même (deux clones propres du commit, construction, comparaison des entrées) :

```text
python scripts/quality/check-reproducible-build.py twice --work <dossier vide>
```

`reproducible-build.yml` le fait sous Linux sur les PR qui touchent le build Maven et avant chaque publication (appelé par `release-windows.yml`). **Hors périmètre** : le zip, l'installateur et les images ne sont pas reproductibles bit à bit. **Linux et Windows ne donnent pas le même JAR** (mesuré le 2026-10-16 au commit `1aec925d`) : sous Linux, le JAR de la CI et celui d'un conteneur du poste ont le même SHA-256 ; le JAR construit sous Windows depuis une copie de travail en `core.autocrlf=true` en diffère par 20 entrées sur 10 146, toutes des fichiers texte copiés tels quels (`META-INF/LICENSE`, les `pom.xml` de `META-INF/maven/`, les ressources JSON et le `ScipWriter.java` du provider SCIP) dont seules les fins de ligne changent (CRLF) ; aucune classe ne diffère. La reproductibilité vaut donc par plateforme.

## Dépendances du plugin IntelliJ : verrou et sommes (AUD-DEP-04)

- **Verrous** (mode strict) : `minos-intellij/gradle.lockfile` pour ce que le plugin livre, compile et teste (`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`), `minos-intellij/buildscript-gradle.lockfile` pour les greffons Gradle du build. Pas de `lockAllConfigurations()` : les configurations `intellijPlatform*` résolvent des distributions d'IDE qui varient selon le système et à chaque version corrective ; la coordonnée locale `idea:*` que les classpaths de compilation atteignent est ignorée par le verrou. Une dépendance hors verrou fait échouer le build ; une version déclarée différente du verrou serait **ramenée silencieusement** à celle du verrou, d'où la règle 11 de `check-toolchain-baseline.py` (déclaration = verrou). La même règle compare chaque greffon des blocs `plugins` de `build.gradle.kts` et `settings.gradle.kts` à son marqueur `<id>:<id>.gradle.plugin` dans `buildscript-gradle.lockfile`, refuse une déclaration qu'elle ne sait pas lire (alias de catalogue, variable, greffon tiers sans version) et exige au moins une somme SHA-256 pour chaque coordonnée de ce verrou, sur le JAR, le POM ou le `.module` (AUD-DEP-19).
- **Sommes** : `minos-intellij/gradle/verification-metadata.xml` vérifie le SHA-256 de tout ce que Gradle résout (métadonnées comprises), générées sous Windows puis complétées sous Linux, **sauf** les composants tirés d'une distribution IntelliJ (`bundledModule`, `bundledPlugin`, `localIde`, `idea`, `com.jetbrains.intellij.java`, `util-jdom`) : leur version suit le build d'IDE choisi à l'exécution (2026.1 puis 2026.1.5 le 2026-10-15) et MINOS ne les livre pas. Cette confiance est une liste fermée (règle 12). Les IDE que le Plugin Verifier télécharge lui-même ne passent pas par la résolution de Gradle et ne sont pas vérifiés.
- **OSV** : `gradle.lockfile` est lu par le check exigé `osv-scan` (aucun avis connu sur ses coordonnées le 2026-10-15). `buildscript-gradle.lockfile` et `gradle/verification-metadata.xml` le sont aussi : `--x-exclude` n'exclut que des dossiers (exclusion par nom de fichier constatée inopérante au run `osv-scan` de la PR #471). Les greffons Gradle du build tiraient jackson-core et jackson-databind 2.21.4 et jsoup 1.22.2, porteurs d'avis : le `buildscript` de `build.gradle.kts` les monte à une version corrigée, écrite dans ce fichier (BOM Jackson et contrainte jsoup), et leurs anciennes sommes sont retirées. undertow-core 2.4.4.Final, sa dernière version publiée (Maven Central, 2026-12-30), est la seule exception. La plage que GitHub donne à [GHSA-3x3v-w654-m28m](https://osv.dev/GHSA-3x3v-w654-m28m) s'arrête avant 2.4.0.Beta1, mais l'avis ne déclare **aucune version corrigée** : OSV signale donc toutes les versions, et aucune source lue ne dit si 2.4.4.Final contient le correctif. La dérogation, dans `minos-intellij/osv-scanner.toml` (et sa copie identique dans `gradle/`, OSV n'appliquant un `osv-scanner.toml` qu'aux fichiers de son dossier), ne nomme que cet avis (`[[IgnoredVulns]]`) : un autre avis sur la même version fait échouer le scan. Elle agit **jusqu'au 2027-04-15**, date à laquelle le scan signale de nouveau l'avis (AUD-DEP-23). À réévaluer à chaque montée des greffons Gradle.

### Montée d'une dépendance du plugin

1. Changer la version dans `minos-intellij/build.gradle.kts`.
2. Régénérer les verrous : `./gradlew --no-configuration-cache --dependency-verification lenient dependencies buildEnvironment --write-locks`. La tâche `dependencies` résout toutes les configurations, y compris celles que le greffon IntelliJ Platform crée sans que le plugin les utilise (`testUi*`, qui tire la pile IDE Starter) : `lenient` l'empêche d'échouer sur leurs sommes absentes, et cette commande n'écrit aucune somme.
3. Régénérer les sommes **sous Linux puis sous Windows** (WSL convient) avec les tâches des jobs du plugin, **sans** `dependencies` : `./gradlew --no-configuration-cache --write-verification-metadata sha256 buildEnvironment test jacocoTestReport jacocoTestCoverageVerification buildPlugin verifyPluginProjectConfiguration verifyPluginStructure verifyPlugin spotbugsMain`. Seul ce que ces tâches résolvent reçoit une somme ; `./gradlew dependencies` sans `--dependency-verification lenient` échoue sur les configurations non utilisées.
4. Relire le diff : une nouvelle somme pour une version qui ne change pas, ou une `<trust>` ajoutée, se justifie par écrit ou s'annule. Retirer les sommes de la version abandonnée quand ni verrou ni déclaration ne l'utilisent (`git grep <version>`) : Gradle ajoute des sommes sans jamais en retirer, et une somme restée en place continue d'autoriser l'ancienne version. Aucun gate ne signale une somme superflue.
5. Rejouer `python scripts/quality/check-toolchain-baseline.py`, qui refuse une montée partielle (déclaration sans verrou, verrou sans sommes), et la qualification du plugin de `docs/developer/TOOLCHAIN_POLICY.md`.

## Publication du plugin IntelliJ avec la release (AUD-DEP-07)

Une release créée par `release-windows.yml` avec le jeton du workflow ne déclenche **aucun** événement `release:` : c'est pourquoi v1.1.0 et v1.2.0 n'ont pas de `minos-intellij-*.zip`. Depuis le changement `publier-le-plugin-avec-la-release` :

- `release-windows.yml` appelle `intellij-plugin-release.yml` (job `plugin`, `needs: publish`, `contents: write` accordé par l'appelant) avec le tag `v<version>` et le commit publié ;
- `intellij-plugin-release.yml` démarre sur `workflow_call` et `workflow_dispatch` (entrée `tag`), plus jamais sur `release:` ; il garde ses contrôles (format du tag, commit cible de la release en 40 caractères hexadécimaux égal au commit attendu, tag non déplacé, envoi sans écrasement) ;
- un dernier job, `release-complete`, échoue si la release ne porte pas exactement une `minos-intellij-*.zip` et sa `.sha256`. La release est déjà publiée à ce moment (décision D3, option A) : l'échec est visible et se répare par un **rejeu** de `intellij-plugin-release.yml` par `workflow_dispatch` avec le tag.

Une release créée **à la main** ne reçoit pas le plugin d'elle-même : rejouer `intellij-plugin-release.yml` par `workflow_dispatch`. Les releases immuables de GitHub sont désactivées sur le dépôt ; si elles étaient activées, l'ajout d'un asset après publication serait refusé et le plugin devrait être attaché avant la publication (option B du design). Le lien est gardé par `check-ci-wiring.py` (règle 5). Les workflows de release ne tournent pas sur une PR : la preuve est le run réel. Celui de la release v1.3.0 (`42756786543`) a attaché `minos-intellij-1.3.0.zip` et sa `.sha256`, et `release-complete` a réussi.

## Plugins d'agent

`.claude/settings.json` déclare deux marketplaces de plugins Claude Code et active deux plugins. Ces plugins s'exécutent sur le poste de chaque contributeur qui ouvre le dépôt et accorde sa confiance au dossier, avec ses droits (AUD-SEC-17). Chaque marketplace est épinglé par le SHA complet d'un commit relu (champ `ref` d'une source `github` ou `git`, documentation officielle : <https://code.claude.com/docs/en/plugins/marketplace-reference#marketplace-sources>) ; les deux plugins ont une source relative au marketplace (`./plugins/<nom>`), donc épinglée par ce même commit. Une entrée de marketplace à source distante (`github`, `url`, `git-subdir`) se mettrait à jour indépendamment : elle exigerait son propre `sha`, et un plugin dont la source est distante sans `sha` n'est pas activé tant qu'il n'est pas épinglé. Version minimale de Claude Code : voir `docs/developer/ai-configuration.md`.

| Plugin | Marketplace (source) | Commit épinglé | Ce qu'il exécute | Raison |
|---|---|---|---|---|
| `code-supervisor@ai-toolkit-registry` | `FTurleque/ai-toolkit-registry` (`github`) | `f676fb29196874675ea264ae7da6cc7704e1ace1` | Version 1.5.10 : hooks `Stop` et `SubagentStop` qui lancent `python` sur le `supervisor.py` du plugin (300 s au plus), un agent et un skill `code-supervisor` ; aucun serveur MCP | Relecture automatique du code produit par un agent, configurée par `.claude/supervisor.config.json` et `.claude/rules/code-review.md` |
| `archgate@archgate` | `https://plugins.archgate.dev/archgate.git` (`git`) | `187eddbef8116e82baf27c3df45a8765b8d068e6` | Version 0.18.0 : 5 skills, agents `developer` et `planner`, réglage de plugin qui fait de `archgate:developer` l'agent par défaut ; ni hook ni serveur MCP | Gouvernance des ADR au format Archgate (`docs/architecture/adr/`, `.claude/agent-memory/archgate-developer/`) |

Relevé du 2026-12-06 : `marketplace.json` de chaque marketplace lu au commit épinglé (API GitHub pour `ai-toolkit-registry`, clone superficiel pour Archgate). Le dépôt de distribution d'Archgate n'a qu'un commit, daté du 1er janvier 1970, remplacé à chaque publication : la tête du 2026-12-02 (`e0bc0ab7`) n'existe plus. Le commit épinglé cesse donc d'être servi à la publication suivante ; le marketplace ne se charge plus et ses skills et agents disparaissent, sans qu'aucun autre code ne soit substitué. La montée devient alors nécessaire.

### Monter le commit d'un marketplace

1. Relever le nouveau commit : `gh api repos/<propriétaire>/<dépôt>/commits/HEAD` pour une source `github`, `git ls-remote <url> HEAD` pour une source `git`.
2. Lire le `marketplace.json` à ce commit : chaque plugin activé garde une source relative, ou une source distante avec son `sha` ; sinon, il sort d'`enabledPlugins` tant qu'il n'est pas épinglé.
3. Relire ce qui change dans les plugins activés : `gh api repos/<propriétaire>/<dépôt>/compare/<ancien>...<nouveau>` pour `ai-toolkit-registry` ; pour Archgate, dont l'ancien commit disparaît, comparer le clone du nouveau commit à la copie installée du plugin. Les hooks et les scripts qu'ils lancent se relisent en entier.
4. Changer le `ref` dans `.claude/settings.json` et le tableau ci-dessus par une PR ; rejouer `python scripts/quality/check-agent-plugins.py`.

Ajouter un plugin suit la même relecture et ajoute une ligne à ce tableau et à `docs/developer/ai-configuration.md` : le gate refuse un plugin activé que l'une des deux pages ne nomme pas.

## CLI OpenSpec

Les skills `openspec-*` sont des instructions que la CLI `openspec` écrit sur le poste de chaque contributeur et que l'agent suit avec ses droits (AUD-SEC-20). Ils ne sont pas versionnés dans le dépôt : un skill personnel de même nom masquerait la copie du projet. La version de la CLI est donc ce que le dépôt fixe.

- Paquet : [`@fission-ai/openspec`](https://www.npmjs.com/package/@fission-ai/openspec), Node 22.20 au moins.
- Version de référence : celle de la commande d'installation ci-dessous, écrite aussi dans `.claude/rules/openspec.md`. `scripts/quality/check-agent-plugins.py` échoue quand les deux diffèrent ou ne sont pas exactes.

```powershell
npm install -g @fission-ai/openspec@2.4.1
```

```powershell
openspec config profile
```

```powershell
openspec init --tools claude --scope global
```

Le profil est `custom`, avec les douze flux `propose`, `explore`, `new`, `continue`, `apply`, `update`, `ff`, `sync`, `archive`, `bulk-archive`, `verify` et `onboard` (à vérifier par `openspec config list`). `openspec init` écrit les skills dans `~/.agents/skills` et les lie depuis `~/.claude/skills`. Le dépôt contrôle la version, pas le texte des skills installés ni la version réellement présente sur un poste : au début de session, le hook `.claude/hooks/session_start.py` signale une CLI d'une autre version.

Monter de version : changer la version aux deux endroits par une PR, rejouer « Comparer au schéma officiel » (`docs/developer/openspec-detailed-uml.md`), puis relire ce que la mise à jour changerait dans les skills du poste (`openspec update --dry-run`).

## Frontière avec la CI

Aucune modification de workflow GitHub Actions n'est incluse dans S5 en juillet 2026. L'épinglage immuable des actions, les checks distants et la branch protection restent dans M21-S2, explicitement en pause jusqu'en août.