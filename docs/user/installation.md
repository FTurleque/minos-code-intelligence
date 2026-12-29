# Installation depuis les sources

Ce document décrit le parcours **développeur/mainteneur**. Pour utiliser MINOS comme produit installé, voir [Installation PROD Windows](production-installation.md).

## Prérequis

```text
JDK     24.x uniquement
Maven   3, à partir de 3.9, via Maven Wrapper
Git
Python  3.x pour plusieurs gates/release helpers
```

Le `pom.xml` impose Java `[21,22)` et Maven `[3.9,4.0)`. La baseline est Java 21 LTS : une installation par jar demande un JDK 21 ; l'installateur Windows et les images Docker embarquent leur runtime.

Pour construire le setup Windows, Inno Setup 6/7 doit également être disponible.

## Checkout et validation Maven

```powershell
git clone https://github.com/FTurleque/minos-code-intelligence.git
cd minos-code-intelligence

java -version
.\mvnw.cmd -version
.\mvnw.cmd clean verify
```

## Version de développement

La ligne de maintenance courante est :

```text
1.4.0-SNAPSHOT
```

Le shaded JAR de développement est donc notamment :

```text
target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar
```

Les scripts de release remplacent la propriété Maven CI-friendly `revision` avec `-Drevision=<version>` ; ils ne nécessitent pas de modifier temporairement les POM.

## Exécuter depuis le checkout

```powershell
$env:MINOS_HOME = 'C:\minos-data'
$minos = '.\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar'

java -jar $minos --help
java -jar $minos doctor
```

## Parcours autonome

Depuis le checkout, `tools install` télécharge le provider et ses dépendances (Coursier/Maven, Node.js/npm…) et nécessite un accès réseau. La **distribution Windows complète**, elle, embarque les indexeurs scip-java et scip-typescript et les amorce sans réseau (voir [l'installation de production](production-installation.md), §2 bis, et l'[ADR 0040](../project/history/adr/0040-distribution-auto-portante-indexeurs-embarques.md)) : la première commande ci-dessous y est inutile.

```powershell
java -jar $minos tools install scip-typescript
java -jar $minos project add C:\workspace\my-project --name my-project
java -jar $minos index my-project --dry-run
java -jar $minos index my-project
```

Un projet Java s'indexe depuis Windows par WSL2 (`index my-project --via-wsl`, voir [§2 ter](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)) : `tools install scip-java` y est refusé et se lance dans la distribution.

Pour un provider qui invoque la toolchain du projet, les outils correspondants doivent être installés sur le poste.

## MCP depuis le shaded JAR

```powershell
java -jar $minos mcp
```

Entrée directe équivalente :

```powershell
java -cp $minos com.minos.mcp.MinosMcpServer
```

Attention : un succès avec le JDK complet de développement ne prouve pas que le runtime `jpackage` Windows est complet. Depuis 1.0.1, la qualification Windows teste explicitement le MCP dans le runtime packagé.

## Construire une distribution Windows

Le script bas niveau est :

```powershell
.\scripts\release\build-windows-distribution.ps1 -Version '<version>'
```

Il :

- construit le reactor avec `-Drevision=<version>` ;
- analyse le fat JAR via le `jdeps.exe` du JDK 21 ;
- génère l'image `jpackage` avec les modules requis ;
- vérifie les modules du runtime créé ;
- exige notamment `java.xml` ;
- écrit `RUNTIME-MODULES.txt` ;
- génère SBOM/notices/manifest ;
- construit `tools\` (indexeurs embarqués) avec `scripts/release/build-embedded-tools.py`, qui lit `embedded-tools.json` (aucune liste ni empreinte propre au script), et vérifie le résultat avec `scripts/quality/check-tools-manifest.py --distribution` ;
- produit le ZIP portable ; `-Variant lite` (avec `-ReuseBuild` pour ne pas relancer Maven) produit `minos-<version>-windows-x64-lite.zip`, sans `tools\`.

## Construire le setup local à vérifier avant release

Pour vérifier une version avant sa publication, utiliser de préférence :

```powershell
.\scripts\release\build-local-windows-candidate.ps1 -Version '<version>'
```

Ce runner est prévu pour la validation locale avant publication. Il :

- refuse un worktree sale ;
- construit la distribution ;
- vérifie les intégrations MCP et leur préflight ;
- lance un vrai handshake MCP sur le binaire packagé ;
- génère le setup production (payload embarqué, activé via `integration\update-installation.ps1` — voir `docs/user/production-installation.md` §11.2) ;
- n'installe pas automatiquement ce setup ;
- ne crée pas de tag ;
- ne publie pas de GitHub Release ;
- ne déclenche pas de GitHub Actions.

Sortie principale :

```text
target\dist\MINOS-<version>-windows-x64-setup.exe
```

La prochaine étape est humaine : lancer ce setup, vérifier le Wizard/détection MCP et tester un client réel avant toute publication.

Pour vérifier le moteur de mise à jour transactionnel lui-même (staging, rollback, crash recovery), indépendamment d'une vraie compilation Inno Setup :

```powershell
.\scripts\install\verify-windows-upgrade-transaction.ps1
```

Pour vérifier la détection/configuration des clients IA (Copilot JetBrains/CLI, Claude CLI/Code/Desktop classique et MSIX, Codex CLI/Desktop) de façon isolée, sans dépendre de ce qui est réellement installé sur la machine qui exécute le test :

```powershell
.\scripts\install\verify-mcp-client-preflight.ps1
```

Ce script enchaîne également `verify-codex-mcp-integration.ps1` (TOML géré, fallback CLI→TOML, entrées préexistantes), `verify-mcp-client-backend-routing.ps1` et `verify-installer-template.ps1`.

## Validation de release complète

`scripts/release/publish-windows-release.ps1` est le script de qualification/publication. En mode `-ValidateOnly`, il ne publie pas mais exerce également un setup de smoke **isolé** avec un AppId distinct et un handshake MCP réel.

La publication ne doit être autorisée qu'après validation du setup de production par le mainteneur.

## Docker MCP depuis les sources

Le workflow Docker reste indépendant du runtime `jpackage` Windows. Voir [mcp.md](mcp.md) pour le MCP natif et Docker.
