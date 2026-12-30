# Dépannage

Ce guide couvre l’installation native M14, les providers, l’indexation autonome, les snapshots, MCP et NEXUS.

## Échec d'indexation : lire la cause d'un run

La ligne `error: index failed: …` (code de sortie 1) nomme le run, sa phase et, quand elle est sûre, la cause. Quand la cause cite un chemin local ou un secret, la ligne renvoie à `MINOS_HOME/index-state/runs` : la cause complète est la clé `message` du fichier `<projet>/<run>.properties`, et les journaux du provider sont sous `MINOS_HOME/runs/<run>` (`provider.stderr.log`). Aucun chemin absolu n'apparaît dans la ligne publique.

## Windows : « scip-java execution under the Windows AppContainer sandbox is not qualified; index Java projects from Windows through WSL2 »

scip-java est `BLOCKED` sous Windows natif (`minos doctor`, `minos tools verify`, `minos providers scip-java`), `minos tools install scip-java` est refusé avant tout téléchargement, et l'indexation native d'un projet Java est refusée avant tout lancement : la chaîne scip-java Windows n'a pas été exécutée de bout en bout sous le bac à sable AppContainer, et MINOS ne déclare pas prêt ce qui n'est pas qualifié ([ADR 0074](../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)). Les autres providers (TypeScript) ne sont pas touchés. **Un projet Java s'indexe depuis Windows par WSL2** : `minos index <projet> --via-wsl`, qui exécute scip-java dans une distribution WSL2 sous le bac à sable Linux ; prérequis et mise en place : [installation, §2 ter](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2). Le [runtime Docker](docker-runtime.md) ne lance aucun provider (`minos-admin index` y est refusé, `provider runtime is not ready`). Sous Windows, le runner scip-java n'utilise que le Windows PowerShell 5.1 du répertoire système (`System32\WindowsPowerShell\v1.0`), jamais un PowerShell du `PATH`.

## Commencer par `doctor`

Pour une installation utilisateur :

```powershell
minos.cmd doctor
```

Pour un checkout source :

```powershell
.\minos.cmd doctor
```

Le diagnostic indique le runtime MINOS, les commandes projet disponibles et l’état de chaque provider géré.

## `BUILD FAILURE` lors du développement de MINOS

Ce cas concerne le checkout source :

```powershell
java -version
.\mvnw.cmd -version
```

Le développement de MINOS exige Java 21 et Maven 3 à partir de 3.9, via le wrapper.

Une distribution installée embarque son propre runtime et n’exige pas un JDK système pour exécuter la CLI/MCP.

## `project root is not registered`

Diagnostic :

```powershell
minos.cmd project list
minos.cmd inspect <project>
```

Correction :

```powershell
minos.cmd project add <root> --name <name>
```

## Projet enregistré mais racine indisponible

`inspect` expose `rootAvailable`.

Si la racine a été déplacée, si une lettre de lecteur a changé ou si un volume n’est plus monté, MINOS conserve l’identité enregistrée mais ne peut plus découvrir/lire le projet.

Réenregistrer le bon projet ou rétablir exactement la racine attendue.

Avec le backend MCP Docker, un projet est indisponible quand son montage a été retiré (`RemoveProject`), quand son dossier a été supprimé ou déplacé (le montage est alors omis au démarrage, avec un avertissement qui le nomme), ou quand la migration d'une ancienne racine ne l'a pas monté (projet inscrit à la racine elle-même, isolé, ou dossier refusé). Il garde son identité et son index ; l'exposer de nouveau avec `prod-mcp-release.ps1 -Action AddProject -ProjectPath <dossier> -Name <nom>` ([Projets exposés au runtime Docker](docker-runtime.md#projets-exposés-au-runtime-docker)).

## `index` échoue avant de lancer le provider

Exécuter :

```powershell
minos.cmd index <project> --dry-run --format json
minos.cmd doctor --format json
minos.cmd tools list --format json
```

Causes typiques :

- aucun provider qualifié pour le langage/build détecté ;
- runtime provider non installé ;
- `JAVA_HOME` absent ou ne contenant pas `javac` pour `scip-java` ;
- `node`/`npm` absents pour `scip-typescript` hors Windows (sous Windows, Node.js est livré dans la distribution complète) ;
- configuration projet non supportée par la qualification courante.

Installer un provider :

```powershell
minos.cmd tools install scip-typescript
```

Sous Windows natif, `scip-java` ne s'installe pas : un projet Java s'indexe par `minos.cmd index <project> --via-wsl` ([mise en place](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)).

## `scip-java` est `BLOCKED`

`scip-java` utilise le JDK du projet, pas le runtime Java embarqué de MINOS. Sur Windows, le poste doit fournir, en plus des outils livrés par MINOS (Coursier, Maven, classpath de scip-java) : un **JDK complet** (`JAVA_HOME` avec `javac.exe` et `jar.exe`), **Git for Windows** (`Git\bin\bash.exe`), **Windows PowerShell 5.1** et `csc.exe` (livrés par Windows). Chaque manque est nommé par `minos.cmd doctor` avec le préfixe `machine prerequisite (not shipped by MINOS)`. **Sous Windows natif, réunir ces prérequis ne lève pas le blocage** : un projet Java s'indexe par WSL2 ([mise en place](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)).

Vérifier :

```powershell
$env:JAVA_HOME
& "$env:JAVA_HOME\bin\javac.exe" -version
```

Puis relancer :

```powershell
minos.cmd doctor
minos.cmd index <project> --dry-run
```

## Linux : Coursier de `scip-java`

Sous Linux, `minos tools install scip-java` installe lui-même le lanceur Coursier épinglé par le catalogue des outils : l'archive est téléchargée par MINOS, son empreinte SHA-256 est vérifiée avant toute décompression, puis `cs` est publié sous `MINOS_HOME/tools/coursier/`, exécutable par son seul propriétaire. Un `cs` présent dans le `PATH` n'est **pas requis** ; s'il existe et qu'aucun Coursier géré n'est installé, il est utilisé tel quel.

Sans réseau (`MINOS_TOOLS_OFFLINE=1`, ou connexion refusée), l'installation échoue en nommant Coursier (« Coursier launcher could not be installed ») : autoriser le réseau le temps de l'installation, ou placer un `cs` dans le `PATH`. Une archive dont l'empreinte diffère de celle du catalogue est refusée et ne laisse aucun fichier sous `MINOS_HOME/tools/coursier/`.

## Linux : JDK et Maven de `scip-java` dans le bac à sable

Sous Linux, `scip-java` s'exécute dans le bac à sable bubblewrap avec un egress `DENY`. Le bac à sable ne voit que `/usr`, `/bin`, `/lib`, `/lib64`, `/sbin`, les outils gérés de `MINOS_HOME/tools`, le projet et le run. Il ajoute, en lecture seule :

- **le JDK désigné par `JAVA_HOME`** (ou `JDK_HOME`), entier, où qu'il soit : JDK de paquet (`apt install openjdk-21-jdk`, `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`) ou JDK autonome extrait dans le profil (Temurin, archive) ;
- **la configuration Java de `/etc` que ce JDK lie**, fichier par fichier, et seulement sous `/etc/java`, `/etc/java-…`, `/etc/javaN…`, `/etc/ssl/certs`, `/etc/pki/java` ou `/etc/pki/ca-trust/extracted`. `/etc` n'est jamais monté en entier ; un lien du JDK vers un autre emplacement n'est pas suivi et le journal le signale (« did not mount … link target(s) of JAVA_HOME »).

Le JDK du projet peut aussi être désigné par le réglage `minos.scip.java.project-jdk`, qui prime alors sur `JAVA_HOME` ; sans lui, `JAVA_HOME` reste la source. Le définir, au choix :

```bash
# MINOS_HOME/config/minos.properties
minos.scip.java.project-jdk=/usr/lib/jvm/java-21-openjdk-amd64
# ou dans l'environnement de MINOS
export MINOS_SCIP_JAVA_PROJECT_JDK=/usr/lib/jvm/java-21-openjdk-amd64
```

Le JDK désigné devient le `JAVA_HOME` du provider et passe par les mêmes contrôles : il doit contenir `bin/javac`, et le bac à sable le monte comme ci-dessus. Un JDK désigné sans `javac` est refusé par le nom du réglage (« the project JDK designated by minos.scip.java.project-jdk does not contain javac »), jamais par son chemin. Sans le réglage ni `JAVA_HOME`, `minos doctor` rapporte « JAVA_HOME is not set to the project JDK and minos.scip.java.project-jdk is not set ».

`JAVA_HOME` doit désigner **le répertoire du JDK lui-même**. Une valeur trop large (`/`, `/opt`, `/home`, le répertoire personnel, `MINOS_HOME`, un répertoire sous `/etc`, `/proc`, `/sys`, `/dev` ou `/run`) est refusée avant le lancement : « JAVA_HOME names a directory too broad to mount in the Linux sandbox ».

Vérifier :

```bash
echo "$JAVA_HOME"
"$JAVA_HOME/bin/javac" -version
```

**Maven** est cherché dans le `PATH` du provider, et le bac à sable n'en monte que ce qui est sous `/usr`, `/bin`, `/lib`, `/lib64` ou `/sbin` : installer une **archive Apache Maven 3.9.x sous `/usr`** (par exemple `/usr/local/apache-maven-3.9.x`, avec un lien `/usr/local/bin/mvn`). MINOS lit la version sur le nom de `lib/maven-core-<version>.jar`, sans lancer Maven ; une autre version (Maven 4, Maven 3.8) ou un Maven hors de ces répertoires rend `scip-java` `BLOCKED` (« outside the qualified range 3.9.x », « installed outside the system directories the Linux sandbox mounts »). Le paquet `apt install maven` n'est **pas pris en charge** : il lie sa configuration vers `/etc/maven`, que le bac à sable ne monte pas. Les réglages globaux du Maven de l'hôte (`conf/settings.xml`, `conf/toolchains.xml`) apparaissent vides dans le bac à sable.

## Linux : dépôt Maven désigné, build hors ligne

Le build Maven d'un projet analysé exécute du code que contrôle ce projet (greffons, extensions de `.mvn/extensions.xml`, options de `.mvn/jvm.config`). Sous Linux il tourne dans le bac à sable, **sans réseau** ([ADR SEC-0076](../architecture/adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md)) : ses greffons et dépendances viennent d'un **dépôt Maven que vous désignez**, monté en lecture seule. MINOS lance alors Maven avec `--offline`, ses propres réglages (aucun serveur, miroir ni proxy) et un dépôt de tête vide créé pour le run ; le dépôt désigné n'est jamais écrit.

Le réglage `minos.scip.java.maven-repository` n'a **pas de valeur par défaut**. Le définir, au choix :

```bash
# MINOS_HOME/config/minos.properties
minos.scip.java.maven-repository=/srv/maven-minos/repository
# ou dans l'environnement de MINOS
export MINOS_SCIP_JAVA_MAVEN_REPOSITORY=/srv/maven-minos/repository
```

Sans lui, `minos doctor` rapporte `scip-java` `BLOCKED` (« minos.scip.java.maven-repository is not set ») et `minos index` d'un projet Maven est refusé avant toute copie du projet. Une désignation est **refusée** (« … is refused: <raison> ») quand elle est relative, absente, un lien ; quand elle est, ou contient, le répertoire personnel, `/`, `/home`, `/mnt`, `/mnt/<lecteur>`, `/mnt/<lecteur>/Users` ou un profil Windows `/mnt/<lecteur>/Users/<compte>`, `MINOS_HOME`, `/etc`, `/proc`, `/sys`, `/dev`, `/root` ou `/run` ; quand elle est sous `MINOS_HOME` ou un répertoire système ; quand elle s'appelle `.m2` (désigner `~/.m2/repository`, jamais `~/.m2`) ; quand sa racine contient `settings.xml`, `settings-security.xml`, `toolchains.xml`, une entrée cachée ou un fichier qui n'est pas une métadonnée Maven. Le bac à sable revérifie le répertoire juste avant de le monter : chaque composant de son chemin doit appartenir à vous ou à root et n'être inscriptible par aucun autre compte. Les messages, `doctor` et `tools verify` nomment le réglage et son état, jamais le chemin.

**Peupler le dépôt sans exécuter le projet.** Ne lancez **jamais** Maven dans un projet que vous ne maîtrisez pas pour remplir le dépôt (`mvn dependency:go-offline` dans le projet) : Maven y chargerait `.mvn/extensions.xml` et `.mvn/jvm.config` sur votre machine, avec le réseau et vos réglages. Procédures sûres :

- dépôt **dédié** peuplé par un projet de confiance qui déclare les mêmes greffons et dépendances : `mvn -Dmaven.repo.local=/srv/maven-minos/repository clean verify -DskipTests` dans ce projet de confiance ;
- ou, depuis un dossier vide, chaque artefact lu dans le `pom.xml` : `mvn -Dmaven.repo.local=/srv/maven-minos/repository dependency:get -Dartifact=groupe:artefact:version`.

Puis retirer de la racine du dépôt tout fichier qui n'est pas une métadonnée Maven.

**Un artefact manque** : le build échoue hors ligne. `minos index` rapporte seulement `provider exited with code 1` et renvoie au journal `provider.stderr.log` du run sous `MINOS_HOME` ; ce journal nomme l'artefact (« Cannot access central … in offline mode and the artifact org.apache.maven.plugins:maven-clean-plugin:jar:3.2.0 has not been downloaded from it before », « Plugin … could not be resolved »). Aucun accès réseau n'est tenté : le bac à sable n'a pas d'interface réseau. La cause est dans les journaux du run (voir [Échec d'indexation](#échec-dindexation--lire-la-cause-dun-run)). Ajouter l'artefact au dépôt désigné par une procédure sûre, puis relancer. MINOS n'ouvre jamais le réseau pour le récupérer.

**Ce que le build peut lire finit peut-être dans l'index.** Tout ce que le bac à sable rend lisible, dont le dépôt désigné, peut être recopié par le build dans l'artefact SCIP, que MCP sert ensuite à son client. Un dépôt `~/.m2/repository` partagé contient souvent des artefacts privés d'autres projets : préférez un **dépôt dédié**.

**WSL2** : un dépôt sous `/mnt/c/Users/<compte>/.m2/repository` est accepté comme sous-dossier exact, monté seul. Par défaut, DrvFs présente les fichiers Windows avec les droits `777` : le bac à sable les refuse (« writable by other accounts »). Monter le lecteur avec l'option `metadata` et un `umask` qui retire l'écriture du groupe et des autres (`/etc/wsl.conf`, section `[automount]`, `options = "metadata,umask=022"`), ou garder le dépôt dans le système de fichiers Linux de la distribution. `minos doctor` ne lit pas ces droits : il rapporte `scip-java` `READY` pour un dépôt DrvFs en `777`, et c'est `minos index` qui le refuse (« the Linux sandbox refuses a read-only root declared by the provider plan: a component of its path belongs to another account or is writable by other accounts »). Un dépôt sur DrvFs ralentit aussi le build : environ 7 à 8 s contre 3 s pour `fixtures/java/java-simple` sur le système de fichiers Linux.

## Windows : « cannot grant AppContainer read access … without administrator privileges »

**MINOS n'exige jamais de droits administrateur pour indexer** : ni pour installer, ni pour lancer, ni pour utiliser le MCP natif, ni pour indexer avec `scip-java` ou un autre provider — y compris en développement, lancé depuis IntelliJ avec un JDK installé sous `Program Files`.

La sandbox Windows (AppContainer + Job Object) accorde un accès lecture temporaire à chaque racine dont un provider a réellement besoin (runtime managé MINOS, `JAVA_HOME` du projet, etc.), puis le révoque à la fin de l'exécution. Cet octroi mute la DACL de la ressource ; un utilisateur standard ne peut le faire que sur une ressource qu'il possède (son propre profil, `%LOCALAPPDATA%`, un répertoire MINOS géré). Il ne peut jamais muter la DACL d'un objet appartenant à `TrustedInstaller`/`Administrators`, ce qui inclut la plupart des sous-répertoires de `Program Files` et de `%SystemRoot%`, avec ou sans élévation.

Si `JAVA_HOME` (ou un autre répertoire d'outillage : `DOTNET_ROOT`, `CARGO_HOME`, `RUSTUP_HOME`, `COURSIER_CACHE`) pointe vers un JDK/toolchain installé sous `Program Files`, l'indexation échoue proprement avec ce message plutôt que de demander une élévation ou de contourner la sandbox. C'est un refus volontaire (« fail-closed ») : MINOS ne modifiera jamais un répertoire système ou appartenant à un autre compte pour continuer.

Correction : installer/pointer `JAVA_HOME` (ou la variable concernée) vers une toolchain possédée par l'utilisateur courant, par exemple une JDK installée sous `%LOCALAPPDATA%` (beaucoup de gestionnaires de JDK — SDKMAN pour Windows, Coursier `cs java`, une extraction manuelle d'archive — installent déjà à cet emplacement) plutôt que sous `Program Files`.

Le périmètre M14 initial qualifie le provider Java sur Maven. Un projet hors de ce périmètre doit rester explicitement non couvert plutôt que recevoir une fausse garantie.

## Windows : « private storage is write-protected by an explicit deny entry »

MINOS ne retire jamais un refus (ACE `DENY`) posé par un administrateur sur `MINOS_HOME` ou sur un de ses sous-répertoires : si ce
refus l'empêche d'écrire, la commande échoue en le disant, sans chemin dans le message. Un `MINOS_HOME` protégé en écriture fait
aujourd'hui échouer **même les commandes de lecture** (`project list`, `doctor`…) : une commande de lecture ouvre encore le stockage en
écriture (suivi sous la référence R12, non fermée). Pour lever la protection, retirez le refus vous-même :
`icacls "<MINOS_HOME>" /remove:d <compte> /T` (un refus hérité d'un parent est devenu explicite sur les objets que MINOS a durcis,
d'où `/T`).

## Windows : « a conditional deny entry on private storage prevents MINOS from making it private »

Une règle d'accès **conditionnelle** de refus (type `XD` dans le SDDL, posée par stratégie de groupe ou par un administrateur) figure sur
`MINOS_HOME` ou sur un de ses sous-répertoires. MINOS ne sait ni la lire ni la réécrire : plutôt que de la supprimer sans le dire, il
**refuse**, sans rien modifier, et le message ne contient pas de chemin. Deux issues : demandez à l'administrateur de retirer la
restriction (`icacls "<MINOS_HOME>" /save acl.txt` puis lisez la ligne `D:` pour la repérer), ou choisissez un `MINOS_HOME` qui n'en
hérite pas. Le message « cannot read the access rules of private storage » signifie que MINOS n'a pas pu lire la DACL (`icacls` absent,
délai dépassé, accès refusé) : il échoue de la même façon, par prudence.

## Windows : « MINOS AppContainer recovery journal … has no provable owner »

Le lanceur AppContainer note, dans `MINOS_HOME\sandbox\appcontainer-recovery-v2\`, le profil et les droits temporaires de chaque
sandbox en cours (un fichier `Minos.Worker.<guid>.json` et son verrou `Minos.Worker.<guid>.lock`). Le verrou est tenu par le lanceur
pendant toute la vie du sandbox ; Windows le libère à la mort du processus, quelle qu'en soit la cause. Au démarrage, un lanceur ne
récupère donc que les sandbox dont le verrou est libre (propriétaire mort) : il retire leurs droits, supprime leur profil, puis le
journal. Un sandbox **vivant** d'un autre processus MINOS n'est jamais touché, ni par un second `index`, ni par `doctor` ou par une
commande de statut de provider.

L'avertissement signale un journal que MINOS **laisse en place** parce que la mort de son propriétaire n'est pas prouvée : verrou
absent, verrou illisible ou erreur d'entrée-sortie. MINOS ne devine jamais (ni horloge, ni identifiant de processus) : sans preuve, il
ne récupère rien. Si vous savez qu'aucun MINOS ne tourne, supprimez à la main le journal et son profil :

```powershell
Get-ChildItem "$env:MINOS_HOME\sandbox\appcontainer-recovery-v2" | Where-Object Name -like 'Minos.Worker.*'
```

Les journaux d'un MINOS **antérieur** (`MINOS_HOME\sandbox\appcontainer-recovery\`) ne sont plus balayés ni examinés par le nouveau
lanceur : un ancien lanceur encore actif sur le même `MINOS_HOME` détruirait sinon les sandbox du nouveau format. Les profils
AppContainer et les droits qu'ils auraient laissés restent en place jusqu'à suppression manuelle : `icacls "<racine>" /remove:g
"*<SID>"` pour chaque chemin du journal, puis suppression du journal. Ils sont peu nombreux : l'ancien lanceur nettoyait tout à
chaque démarrage.

## Windows : « MINOS refuses to make private … not dedicated to MINOS » ou « … belongs to another account »

MINOS réserve à son propriétaire chaque dossier privé qu'il utilise, à commencer par `MINOS_HOME`. Sous Windows, il refuse désormais, **sans rien modifier**, un dossier qui existait déjà et qui est le profil de l'utilisateur, un de ses parents, une racine de volume, ou un dossier appartenant à un autre compte : rendre un tel dossier privé donnerait l'accès exclusif à son propriétaire (pour le profil, Système), et le poste ne démarrerait plus aucune JVM (incident MINOS-AUD-H23).

Remède : choisir un `MINOS_HOME` dédié (par défaut `%USERPROFILE%\.minos`) ; pour un dossier créé par une exécution en administrateur, en reprendre la propriété (`takeown /F <dossier>` puis `icacls <dossier> /setowner <compte>`) ou le recréer. Le plugin IntelliJ applique la même règle à son dossier MINOS.

## Docker : « This folder cannot be exposed to the MINOS Docker runtime »

`prod-mcp-release.ps1 -Action AddProject` contrôle le dossier sur le poste avant toute écriture. Le message nomme la cause, sans chemin :

- « does not exist », « is not an absolute path » : donner le chemin complet d'un dossier existant ;
- « is a junction or a symbolic link » : Docker Desktop ne suit pas les liens ; donner le dossier réel ;
- « a volume root », « the user profile or one of its parents », « an application data or MINOS folder… » : choisir le dossier du projet lui-même, par exemple `%USERPROFILE%\source\repos\mon-projet`, jamais un dossier qui en contient beaucoup d'autres.

« No valid mount name » : le nom dérivé du dossier n'est pas valide ; passer `-Name` (minuscules, chiffres, `.`, `_`, `-`). Un nom déjà pris, un dossier déjà exposé (ou qui en contient un, ou s'y trouve) et un 65e montage sont refusés par le bootstrap, sans rien changer.

## Docker : « project mount migration refused » ou installation refusée après une mise à jour

À la première installation de cette version, un runtime qui montait une racine des projets migre vers un montage par projet inscrit ([Mise à jour d'une installation qui montait une racine](docker-runtime.md#mise-à-jour-dune-installation-qui-montait-une-racine)). Quand la migration est refusée, la correspondance des projets est inchangée :

- « … registry entry is unreadable » : `project list` signale l'inscription illisible ; la réparer ou la retirer, puis relancer l'installation ;
- « … stores its projects in PostgreSQL and still mounts one projects root » : limite déclarée, cette migration n'est pas prise en charge. Remède (donné par le message) : désinstaller le runtime Docker avec ses données, réinstaller cette version, puis exposer chaque projet par `prod-mcp-release.ps1 -Action AddProject -ProjectPath <dossier>`.

Le message PostgreSQL dit ce qui a changé :

- « Nothing was changed and the installed runtime is kept » : l'ancien runtime est intact ;
- « the runtime files were already replaced » : l'hôte ne peut pas lire les données Docker, le refus vient donc après le remplacement des fichiers du runtime.

Une inscription illisible est elle aussi refusée après ce remplacement. L'installateur Windows remet l'ancien runtime en place quand il met à jour une installation Docker ; après une installation lancée directement par `-Action Install`, remplacer le contenu de `<installation Docker>/runtime` par celui du dossier `runtime` de la sauvegarde la plus récente de `<installation Docker>/backups`, si un runtime était déjà installé.

Un avertissement « Project '<nom>' is not mounted after the migration » signale un projet resté inscrit sans montage ; l'exposer avec `AddProject` si besoin.

## Espace disque dans `MINOS_HOME`

Une copie de projet (`local-provider-workspaces/`), un temporaire de clonage distant (`remote-cache/repositories/.entry-*.tmp`) ou un
répertoire d'extraction (`distributed-artifacts/.accept-*`, indexation distribuée, code dormant selon l'ADR 0041) d'un run **tué** (arrêt brutal, plantage, coupure) n'est jamais supprimé
par ce run. MINOS en borne la vie : au moment où il crée un nouveau résidu du même genre, il supprime ceux dont la dernière
modification remonte à plus de **24 heures**.

- Jamais un run vivant ou récent, ni le répertoire du run courant, ni un résidu daté dans le futur (saut d'horloge).
- Jamais une entrée valide du cache de dépôts ni une entrée vérifiée du cache d'artefacts.
- Jamais un lien suivi : un lien ou une jonction ancien est supprimé lui-même, jamais sa cible.
- Au plus 16 résidus par déclenchement : un `MINOS_HOME` très encombré se vide en plusieurs runs.
- Jamais une cause d'échec : un résidu qui refuse la suppression (droits, verrou de fichier, antivirus) est signalé par un
  avertissement sans chemin et laissé en place ; l'opération qui l'a déclenché réussit.

Si l'espace presse avant le prochain run, supprimez à la main `local-provider-workspaces/` quand aucune indexation n'est en cours.

## `index` échoue sur un répertoire illisible

Un répertoire de votre projet que MINOS ne peut pas ouvrir (un volume Docker `pgdata/` en 0700 appartenant à `root`, une ACL Windows qui refuse le listage) faisait échouer à lui seul la découverte, l'empreinte et la copie de travail du provider, donc tout `index`. Désormais :

- un répertoire illisible **ignoré** (`.gitignore` ou `.minosignore`) ou **durci** (`.git`, `.idea`, `.minos`, `node_modules`, `target`, `dist`, `out`) est écarté avec un avertissement, par exemple `MINOS discovery could not read the project file 'pgdata' and treats it as absent: AccessDeniedException` (nom relatif au projet, jamais le chemin absolu ; dix avertissements au plus par opération). Il ne contribue ni à l'index ni à l'empreinte ;
- un répertoire illisible **non ignoré** continue de faire échouer l'opération : un répertoire de sources que MINOS ne peut pas lire ne doit pas devenir un index silencieusement incomplet. Le message nomme le répertoire relatif et la sortie : `data/db: cannot be read and is not ignored; add it to .minosignore (or fix its permissions) so that MINOS skips it` ;
- la racine du projet, ou la racine d'un scope, illisible échoue toujours.

Pour qu'un répertoire illisible soit écarté, ajoutez-le à `.minosignore` à la racine du projet (ou changez ses droits) :

```bash
echo 'data/db/' >> .minosignore
```

```powershell
Add-Content -Path .minosignore -Value 'data/db/'
```

Un `.gitignore` ou un `.minosignore` enregistré avec un BOM UTF-8 (Windows PowerShell 5.1 `Out-File -Encoding utf8`) est lu normalement : le BOM est retiré, la première règle s'applique. La casse des motifs sous NTFS et le comptage des liens non suivis dans un diagnostic `NO_CHANGES` ne sont pas traités : voir les questions ouvertes de `openspec/changes/archive/2026-10-07-tolerer-repertoires-illisibles-a-la-decouverte/design.md`.

## Windows : `minos.properties` ou un fichier de secret enregistré avec un BOM

Windows PowerShell 5.1 (`Out-File -Encoding utf8`) et d'anciens éditeurs enregistrent un fichier UTF-8 avec un BOM (octets `EF BB BF`) en tête. MINOS le retire, **une seule fois**, à la lecture de `config/minos.properties`, des autres fichiers de propriétés que MINOS lit (registre, état d'index…) et des fichiers de secret lus par `MinosRuntimeSettings` (par exemple le fichier de mot de passe PostgreSQL désigné par `minos.postgres.passwordFile`) : la première propriété est lue sous son vrai nom et le secret ne contient pas le BOM. Un fichier qui commence par **deux** BOM est refusé avec le message `starts with a repeated UTF-8 byte order mark`, ou avec le code `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` pour le fichier de mot de passe : réenregistrez-le en UTF-8 sans BOM. Un BOM ailleurs qu'en tête reste une donnée. Un fichier UTF-16 (autre encodage proposé par ces outils) n'est pas du UTF-8 valide et reste refusé.

## `MINOS runtime configuration must be a regular non-symlink file: minos.properties`

`config/minos.properties` existe dans `MINOS_HOME`, mais ce n'est pas un fichier régulier : c'est un répertoire, un lien symbolique ou un lien cassé. MINOS refuse de démarrer plutôt que d'ignorer la configuration et d'appliquer les valeurs par défaut (stockage compris). Le message ne contient pas le chemin absolu.

Remplacez l'entrée par un vrai fichier de propriétés, ou supprimez-la : l'absence de `config/minos.properties` reste valide et donne une configuration vide.

## Windows : le bac à sable est indisponible, `minos-launchers` refusé

Les scripts des lanceurs du bac à sable vivent sous `%LOCALAPPDATA%\minos-launchers\<sha256>\` et sont contrôlés avant chaque
lancement. Quand un contrôle échoue, MINOS **refuse** : le backend est déclaré indisponible (avertissement dans le journal, aucun repli
vers un bac à sable moins isolant) et `doctor` le montre. Les causes, par message :

- `another principal can replace what is under its directory` : un autre compte que vous, SYSTEM ou Administrateurs peut supprimer
  un enfant de `%LOCALAPPDATA%`, réécrire sa DACL ou en prendre possession (une ACE accordée à « Tout le monde », à « Utilisateurs »
  ou à un groupe tiers). Vérifiez `icacls "%LOCALAPPDATA%"` et retirez la ACE.
- `its directory is owned by another principal` : le propriétaire de `%LOCALAPPDATA%` n'est ni vous, ni SYSTEM, ni Administrateurs.
- `reached through a link or a reparse point` : un ancêtre du répertoire est une jonction ou un lien (profil redirigé derrière une
  jonction). MINOS ne suit pas ce chemin ; placez `%LOCALAPPDATA%` sur un vrai répertoire.
- `owned by another principal` (racine, répertoire ou fichier) ou `integrity check failed` : le contenu ou le propriétaire de
  `minos-launchers` n'est pas celui que MINOS a créé. Cas fréquent : une session **élevée** après une racine créée non élevée (ou
  l'inverse) : le propriétaire diffère. Supprimez `%LOCALAPPDATA%\minos-launchers` depuis la session qui ne la reconnaît pas ; MINOS la
  recrée.

Le désinstalleur ne supprime pas `%LOCALAPPDATA%\minos-launchers` (quelques dizaines de Ko par version du script) : supprimez-le à la
main si vous désinstallez MINOS.

## Ressources Docker restées après une désinstallation

Message : « Certaines ressources Docker MINOS n'ont pas pu être retirées » ou « Docker Desktop est absent ou arrêté ».

Le désinstalleur retire les conteneurs et réseaux du projet Compose de l'instance (et, en cas de purge, ses volumes et les images
MINOS inutilisées) en les
cherchant par étiquette. Le détail est dans le journal de désinstallation (dossier `%TEMP%`), lignes `MINOS-DOCKER-REMOVAL` :
`result=failed` nomme l'objet refusé et reprend le message de Docker ; `result=unavailable` signale un Docker absent ou arrêté.

Docker Desktop démarré, retrouver ce qui reste (remplacer `minos-mcp-prod` par le nom de l'instance) :

```powershell
docker ps -a --filter label=com.docker.compose.project=minos-mcp-prod
docker network ls --filter label=com.docker.compose.project=minos-mcp-prod
docker volume ls --filter label=io.minos.installation=minos-mcp-prod
docker volume ls --filter name=minos-mcp-prod-
docker image ls minos-code-intelligence
```

Puis `docker rm -f`, `docker network rm`, `docker image rm` et, seulement pour supprimer les données, `docker volume rm` sur les
objets listés.

## `scip-typescript` est `BLOCKED`

Vérifier :

```powershell
node --version
npm --version
```

MINOS installe le provider, **pas les dépendances métier du projet**.

Si `node_modules` ou les dépendances nécessaires au projet sont absentes, les préparer selon le workflow normal du projet avant `minos index`.

## Provider installé mais indexation échoue

Chaque run conserve ses diagnostics sous :

```text
<MINOS_HOME>/runs/<runId>/<provider>/
```

Consulter :

```text
provider.stdout.log
provider.stderr.log
process.txt
failed-index.scip   # uniquement s’il existe
```

Le message CLI indique le `runId` ou le fichier de log lorsque cela est disponible.

## Un `index.scip` existant dans le projet a disparu

Le runtime M14 est conçu pour préserver/restaurer un `index.scip` préexistant autour de l’exécution provider.

Si ce contrat semble violé, ne relancer pas plusieurs indexations en parallèle. Conserver le répertoire `<MINOS_HOME>/runs/<runId>` et signaler le SHA exact de MINOS.

## Import manuel d’un artefact SCIP

Pour diagnostiquer un artefact externe sans lancer le provider :

```powershell
minos.cmd import-scip <project> `
  --file <index.scip> `
  --provider <provider-id> `
  --format json
```

La forme historique `index --scip` reste temporairement acceptée mais est dépréciée.

## `NO_CHANGES`

Ce résultat signifie que le fingerprint courant correspond à la baseline active et que le planner M7 a choisi `NONE`.

Pour forcer une requalification :

```powershell
minos.cmd index <project> --force-full
```

## Pourquoi MINOS fait `FULL` pour une petite modification ?

C’est volontaire lorsque le provider sélectionné ne possède pas une capacité `INCREMENTAL_INDEXING` explicitement qualifiée.

M14 n’invente pas un incrémental que le fournisseur ne prouve pas.

## `STALE`

`STALE` signifie qu’un refresh a échoué mais qu’un ancien snapshot actif reste disponible :

```mermaid
stateDiagram-v2
    READY --> REFRESHING
    REFRESHING --> READY: nouveau snapshot promu
    REFRESHING --> STALE: échec
    STALE --> REFRESHING: nouvelle tentative
```

Les requêtes peuvent continuer à lire l’ancien snapshot. Corriger la cause provider/build puis relancer `index`.

## `FAILED`

`FAILED` signifie qu’aucun snapshot actif utilisable n’existe après un échec initial.

Corriger `doctor`/provider/build puis relancer l’indexation.

## Le workspace a changé pendant l’indexation

MINOS compare un fingerprint avant/après le run.

Si le workspace change pendant l’exécution, le fingerprint baseline n’est pas promu. Le prochain `index` replanifiera conservativement le projet.

## `active fingerprint baseline unreadable`

La baseline d'empreinte active du projet n'a pas pu être lue (fichier endommagé, droits, base indisponible). MINOS ne la traite pas comme absente en silence : il indexe le projet en entier et le dit par ce diagnostic, qui ne cite ni chemin ni cause. Si l'empreinte du run est ensuite publiée, l'exécution suivante redevient incrémentale ; sinon, vérifier les droits de `MINOS_HOME` ou l'accès au stockage.

## Pas de résultat dans `find-callers` / `find-callees`

Une liste vide signifie qu’aucune relation `CALLS` correspondante n’est présente dans le snapshot observé. Cela ne prouve pas une absence runtime.

Limites possibles : dispatch dynamique, réflexion, configuration runtime ou capacités incomplètes du provider.

## La recherche sémantique refuse `minos-ollama` hors de Docker

Symptôme : `Ollama configuration error: the semantic endpoint (minos.semantic.endpoint) designates the managed Docker service minos-ollama` et, dans le statut sémantique, la limite `OLLAMA_MANAGED_SERVICE_UNREACHABLE_OUTSIDE_DOCKER`.

Cause : le `MINOS_HOME` a été configuré pour le backend Docker (l'installation y écrit `http://minos-ollama:11434/api/embed`) et il est ouvert par un lanceur natif. Ce nom n'est joignable que sur le réseau Docker géré ; MINOS ne l'essaie jamais depuis le poste, car il pourrait être résolu par une autre machine du réseau.

Remède : utiliser la recherche sémantique par le backend Docker, ou, pour un usage natif, fixer `minos.semantic.endpoint` (ou `MINOS_SEMANTIC_ENDPOINT`) sur un endpoint de bouclage, par exemple `http://127.0.0.1:11434/api/embed`. Les autres commandes ne sont pas concernées. Détail : `docs/user/docker-runtime.md`, « `minos-ollama` : réservé au runtime Docker ».

## Le stockage ne s'ouvre pas

Symptôme : une commande sort en code 1 sur ``error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend (<code>); run `minos doctor` ``, et `minos doctor` affiche `storage: UNAVAILABLE (<code>)`.

Le code nomme la famille de la cause. Ni l'hôte, ni l'utilisateur, ni le message du serveur ne sont affichés. MINOS n'écrit rien et ne bascule pas sur le stockage local : corriger la cause, puis relancer la commande. Les réglages, leurs défauts et l'ordre dans lequel MINOS les lit : [Configurer MINOS](configuration.md#stockage).

| Code | Cause | Vérifier |
|---|---|---|
| `POSTGRES_UNREACHABLE` | aucune connexion n'aboutit, ou elle est perdue pendant l'ouverture | le serveur est démarré ; l'hôte et le port de `minos.postgres.url` ; le pare-feu ; le certificat, pour un serveur externe (`sslmode=verify-full`) : le certificat racine doit être à l'emplacement donné dans [Configurer MINOS](configuration.md#postgresql) |
| `POSTGRES_AUTHENTICATION_REFUSED` | le serveur refuse l'utilisateur ou son mot de passe | `minos.postgres.user` ; le contenu du fichier désigné par `minos.postgres.passwordFile` ; les règles d'accès du serveur |
| `POSTGRES_DATABASE_NOT_FOUND` | la base demandée n'existe pas sur le serveur | le nom de la base à la fin de `minos.postgres.url` ; créer la base si elle manque |
| `POSTGRES_PRIVILEGE_REFUSED` | l'utilisateur est connecté, mais il lui manque un droit | le droit `CREATE` sur la base si le schéma n'existe pas, sinon les droits `USAGE` et `CREATE` sur le schéma (le plus simple est d'en être propriétaire) ; l'extension `vector`, qu'un administrateur peut créer à l'avance |
| `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` | un fichier de mot de passe est désigné, mais il ne donne aucun mot de passe ; aucune connexion n'est tentée | le fichier désigné par `minos.postgres.passwordFile` (ou `MINOS_POSTGRES_PASSWORD_FILE`) : chemin valide, fichier présent, non vide, fichier régulier de 64 Kio au plus, lisible par le compte qui lance MINOS, en UTF-8, et dans `MINOS_HOME` si son chemin est relatif. Si le stockage choisi est local, retirer ce réglage : le fichier est lu quand même |
| `POSTGRES_CREDENTIAL_MISSING` | ni mot de passe ni fichier de mot de passe n'est configuré ; aucune connexion n'est tentée | `minos.postgres.passwordFile` (ou `MINOS_POSTGRES_PASSWORD_FILE`), à régler sur un fichier qui contient le mot de passe |
| `POSTGRES_OPEN_FAILED` | toute autre cause, dont une extension `vector` que le serveur ne peut pas installer | les journaux du serveur PostgreSQL ; le [journal privé des échecs internes](diagnostic-d-un-echec-interne.md), en relançant une autre commande que `doctor` |
| `STORAGE_OPEN_FAILED` | échec sans code : autre refus de configuration (URL, utilisateur, schéma…), schéma plus récent que MINOS, étape de migration en échec | le message que `doctor` écrit sur stderr après `warning: storage could not be opened:` ; pour une configuration refusée, il nomme le réglage ou la règle non respectée. L'URL doit commencer par `jdbc:postgresql://` et n'admet que le paramètre `sslmode` ; un paramètre refusé est signalé par `(name withheld)` quand son nom ressemble à un secret ou n'a pas la forme `nom=valeur` |

## La commande native refuse un PostgreSQL géré par Docker

Symptôme : toute commande `minos` native sort en code 1 sur `error: MINOS bootstrap failed: managed PostgreSQL storage is reachable only from the MINOS Docker runtime (MINOS_RUNTIME_LOCATION=docker) …`.

Cause : le `MINOS_HOME` natif sélectionne un PostgreSQL géré par Docker sans paramètre de connexion (configuration écrite par l'installeur 1.3.0 avec le backend MCP Docker et PostgreSQL). Ce PostgreSQL n'est joignable que depuis le runtime Docker ; MINOS refuse plutôt que de basculer en silence sur un autre stockage.

Remède : relancer l'installateur MINOS, qui écrit `minos.storage.backend=local` dans le dossier natif quand le fichier porte `minos.postgres.managed=true` ou l'hôte `minos-postgres`, ou après un choix à la page « Stockage » ; ou, à la main, remplacer `minos.storage.backend=postgresql` par `minos.storage.backend=local` et retirer `minos.postgres.managed` dans `config\minos.properties` du dossier natif. Les projets et index du runtime Docker s'administrent par `minos-admin`. Détail : [Deux `MINOS_HOME` : natif et Docker](docker-runtime.md#deux-minos_home--natif-et-docker).

## `impact` retourne des limitations

Normal : l’impact est volontairement conservateur et décrit une estimation du graphe observé, pas une preuve d’exhaustivité runtime.

## MCP natif ne démarre pas

Installation :

```powershell
minos.cmd --version
minos.cmd doctor
minos.cmd mcp
```

Ces commandes servent au diagnostic. Dans la configuration d'un client MCP, désigner l'exécutable embarqué, pas `minos.cmd` ([Utiliser MINOS via MCP](mcp.md#mode-recommandé--runtime-natif-windows)) :

```text
command = <installation>\app\minos.exe
args    = mcp
env     = MINOS_HOME=C:\Users\<user>\AppData\Local\MINOS\data
```

Le processus MCP utilise stdout pour le protocole ; ne pas insérer de wrapper qui écrit du texte arbitraire sur stdout.

## Docker MCP ne démarre pas

Le mode Docker est optionnel et séparé du runtime natif.

Vérifier :

```powershell
docker version
.\docker\scripts\prod-mcp-release.ps1 -Action Status
.\docker\scripts\prod-mcp-release.ps1 -Action Validate
```

Le home Docker est distinct du home natif afin de ne pas mélanger des chemins `N:\...` avec `/workspace/projects/...`.

## MCP : erreur de schéma

Les schemas rejettent les clés inconnues et valeurs hors bornes. Voir [mcp.md](mcp.md).

## `nexus-export` échoue

Préconditions : projet enregistré, snapshot actif et racine réelle accessible.

```powershell
minos.cmd inspect <project>
minos.cmd index-status <project>
minos.cmd nexus-export --root <root> > export.json
```

Si aucun snapshot n’existe encore :

```powershell
minos.cmd index <project>
```

## `project list` sort avec le code 3

Diagnostic :

```powershell
minos.cmd project list --format json
```

Le code 3 veut dire « inventaire partiel » : les projets lisibles sont listés, et une ou plusieurs entrées sont abîmées. Elles figurent dans la liste à l'état `UNREADABLE` et dans `degraded` (identifiant d'entrée et raison, sans chemin). Le fichier concerné est `registry/projects/<identifiant>.properties` du `MINOS_HOME`, ou `cli-index-history/<identifiant>.properties` pour un historique.

Correction : réparer ou supprimer l'entrée nommée (un projet supprimé du registre se réenregistre avec `project add`), puis relancer `project list` : le code 0 confirme que l'inventaire est complet.

## `inspect <nom>` ou `index-status <nom>` sort avec le code 3

Le registre contient une entrée illisible et le projet est désigné **par son nom** : MINOS ne peut pas prouver que ce nom est unique, ni qu'il n'existe pas.

- Si le projet est affiché, `warning: N registry entries are unreadable, so this name cannot be proven unique` : la réponse est valide, le code dit qu'elle est incomplète.
- Si rien n'est affiché, `N registry entries are unreadable, so it cannot be told whether this project exists` : ce n'est pas « projet inexistant » (`unknown project`, code 1).
- `unknown project (the reference is not shown); pass a registered project name or UUID` : la référence passée ressemblait à un chemin (`C:\…`, `/home/…`) ou à un secret, donc elle n'est pas répétée. Une commande de projet attend le **nom** enregistré ou l'**UUID**, jamais le chemin : `minos project list` donne les deux. Un simple nom inconnu est répété tel quel (`unknown project: demo`). Sur le MCP, le message nomme à la place le tool `minos_projects`, qui rend ces noms et ces UUID.

Diagnostic : `minos.cmd project list --format json` nomme les entrées illisibles (`degraded`). Contournement immédiat : désigner le projet par son identifiant (UUID), qui ne lit que son entrée. Correction : réparer ou supprimer l'entrée nommée.

## Changer temporairement de home

```powershell
$env:MINOS_HOME = 'N:\temp\minos-home'
minos.cmd project list
```

Depuis un checkout source, la propriété JVM reste prioritaire :

```powershell
java -Dminos.home=N:\temp\minos-home -jar <minos-all.jar> project list
```

## Réinitialiser un environnement de test

Utiliser de préférence un nouveau `MINOS_HOME` vide. Ne supprimer pas arbitrairement des fichiers dans un home partagé contenant des snapshots utiles.

## Collecter un diagnostic reproductible

Pour un checkout source :

```text
git rev-parse HEAD
java -version
.\mvnw.cmd -version
```

Toujours fournir :

```text
MINOS --version
commande exacte
code de sortie
stdout
stderr
MINOS_HOME
minos doctor --format json
minos index <project> --dry-run --format json
runId
logs du run provider
```

Pour un problème de release, ajouter le nom du ZIP et son SHA-256.
