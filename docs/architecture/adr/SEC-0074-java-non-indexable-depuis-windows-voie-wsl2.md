---
id: SEC-0074
title: "Bloquer scip-java sous Windows natif et retenir WSL2 pour indexer du Java depuis Windows"
domain: security
rules: false
---

# Bloquer scip-java sous Windows natif et retenir WSL2 pour indexer du Java depuis Windows

## Context

scip-java est le provider, c'est-à-dire l'outil d'indexation externe, qui analyse les projets Java. Il lance le build du projet analysé, donc du code qui n'est pas de confiance. Sous Windows, MINOS exécute un provider dans un conteneur AppContainer ([SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)).

La chaîne scip-java ne fonctionne pas dans ce conteneur. Celui-ci ne peut lister ni la racine du volume ni les dossiers parents des racines qui lui sont accordées. Les appels natifs du script PowerShell, la compilation par `csc.exe` et l'initialisation de la JVM du projet échouent tous pour cette raison.

Le runtime Docker ne prend pas le relais. Son plan d'administration (`minos-admin`) ne lance aucun provider : un conteneur durci n'offre pas de bac à sable du système d'exploitation, et `index` y est refusé avant tout processus fils.

WSL2 exécute une vraie distribution Linux sur un poste Windows. Le bac à sable Linux de MINOS s'y qualifie quand `systemd-run --user --scope` place le processus dans un cgroup délégué. Ce bac à sable combine bubblewrap, qui isole les fichiers et le réseau, et cgroup v2, qui borne les ressources. Lancé directement par `wsl --`, MINOS refuse le bac à sable (`LINUX_DELEGATED_CGROUP_V2_ROOT_MISSING`).

### Critères de décision

1. Le confinement du code analysé n'est pas affaibli. Ce critère prime.
2. Une capacité absente n'est ni déclarée prête ni annoncée (principe *capability-honest*).
3. La garantie vaut sous Windows et sous Linux.

### Alternatives

Étudiées dans le changement `rendre-l-echec-de-scip-java-sous-windows-actionnable` (décision du 2026-10-31) :

| Voie | Ce qu'elle résout | Raison de l'écart |
|---|---|---|
| Compiler les shims et le patch à l'installation, hors conteneur, sous empreinte ; donner au script son emplacement courant par un `PSDrive` | le script PowerShell et `csc.exe` | la JVM du projet ne s'initialise toujours pas : insuffisante seule |
| Donner au conteneur une capacité AppContainer dédiée au listage de la racine du volume | la JVM du projet | élargit la surface du conteneur, contraire à SEC-0070 |
| Installer hors du profil un JDK géré par MINOS pour la JVM du provider | la JVM du provider | la compilation analysée a encore besoin du JDK du projet |
| Lancer un conteneur d'indexation `--privileged` avec un cgroup délégué | tout, mesuré le 2026-10-15 | le build analysé est du code non fiable, et un conteneur privilégié n'isole plus la machine virtuelle de Docker ni ses données |
| Lancer un conteneur d'indexation au profil seccomp assoupli | peut-être bubblewrap, non mesuré | affaiblit le durcissement du conteneur pour du code non fiable |

## Decision

**Statut : acceptée (2026-10-31).** Origine : décision du propriétaire, changement OpenSpec `rendre-l-echec-de-scip-java-sous-windows-actionnable`.

1. **Sous Windows natif, scip-java est `BLOCKED`.** L'installation et l'indexation Java y sont refusées avant tout lancement de provider. Le diagnostic dit que l'exécution sous le bac à sable n'est pas qualifiée, et ne renvoie vers aucun runtime qui n'indexe pas de Java. Tant que la voie du point 3 n'est pas qualifiée, il dit aussi qu'**aucune voie** ne permet d'indexer un projet Java depuis un poste Windows. Linux n'est pas concerné.
2. **Le blocage natif ne se lève que par un test de bout en bout** qui exécute, sous le conteneur AppContainer, un appel natif depuis Windows PowerShell 5.1 et une JVM (`File.createTempFile`, initialisation de `java.security`).
3. **La voie retenue pour indexer du Java depuis Windows est un MINOS Linux dans WSL2**, sous le bac à sable Linux qualifié (bubblewrap et cgroup v2 délégué par systemd). Elle ne s'annonce qu'après sa qualification, par un ADR ou une mise en œuvre de celui-ci. La qualification couvre :
   - l'installation ;
   - le lancement dans un scope systemd délégué ;
   - le JDK du projet et le dépôt Maven visibles du bac à sable sans sortie réseau ;
   - le propriétaire des fichiers sur `/mnt/<lecteur>` ;
   - une indexation réelle prouvée.
4. **Toute voie respecte les mêmes critères.** Le confinement n'est pas affaibli : aucun octroi de liste sur `C:\`, `C:\Users` ou le profil, aucune élévation, aucun conteneur privilégié. La garantie vaut sous Windows et sous Linux.

### Relation avec SEC-0079

[SEC-0079](SEC-0079-indexation-java-depuis-windows-par-wsl2.md) met en œuvre le point 3. Il ne remplace aucun point de cet ADR, et les deux se lisent ensemble :

| Sujet | Fixé ici, toujours en vigueur | Ajouté par SEC-0079 |
|---|---|---|
| Exécution native | `BLOCKED`, levée seulement par le test du point 2 | rien : la voie WSL2 ne lève pas ce blocage |
| Indexation depuis Windows | WSL2, le bac à sable Linux et les critères de qualification | la commande `minos index <projet> --via-wsl` et ses contrats |
| Diagnostic natif | ne nomme que des voies qui indexent réellement du Java | la voie étant qualifiée, il nomme `--via-wsl` au lieu de dire qu'aucune voie n'existe |

[SEC-0076](SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) fixe comment le dépôt Maven devient visible du bac à sable sans sortie réseau.

Périmètre : scip-java sous Windows et choix de la voie d'indexation Java depuis un poste Windows. Hors périmètre : scip-java sous Linux natif, les autres providers et les contrats de la voie WSL2 (SEC-0079).

## Do's and Don'ts

### Do

- Déclarer scip-java `BLOCKED` sous Windows natif et refuser installation et indexation Java avant tout lancement de provider.
- Ne nommer dans le diagnostic et la documentation qu'une voie qualifiée ; dire qu'aucune n'existe quand c'est le cas.
- Ne lever le blocage natif que par le test de bout en bout du point 2.
- Construire la voie WSL2 sur le bac à sable Linux qualifié, avec un cgroup délégué par systemd.

### Don't

- Ne pas renvoyer l'utilisateur vers le runtime Docker pour indexer un projet Java.
- N'ajouter aucun octroi au conteneur AppContainer, aucun octroi de liste sur `C:\`, `C:\Users` ou le profil, aucune élévation.
- Ne pas lancer un provider dans un conteneur `--privileged`.
- Ne pas assouplir le profil seccomp ni le cgroup du conteneur d'administration pour y faire tourner bubblewrap.

## Consequences

### Positive

- `doctor`, `tools verify`, la page de dépannage et l'état produit disent la même chose, et aucun ne promet une voie absente.
- La voie WSL2 réutilise le confinement Linux déjà qualifié, sans conteneur privilégié.

### Negative

- En natif, `minos doctor` et `minos tools verify` rapportent `ACTION_REQUIRED`, parce que scip-java est requis par défaut.
- Sans WSL2, il reste à indexer sur un hôte Linux, ou à y produire un artefact SCIP importé sous Windows par `minos import-scip`, sans compilation par MINOS.

### Risks

- La voie WSL2 dépend de la configuration de l'utilisateur (systemd, bubblewrap) et lit les projets Windows par `/mnt/<lecteur>`, dont la sémantique de propriétaire et les performances diffèrent d'un système de fichiers Linux. La qualification du point 3 couvre le propriétaire des fichiers.

### Réversibilité

Le blocage natif se lève quand le test du point 2 réussit ; aucune donnée n'est à migrer. Accepter un octroi AppContainer ou un conteneur privilégié demande un ADR qui remplace celui-ci et SEC-0070 sur ce point.

## Compliance and Enforcement

### Automated Enforcement

- `ManagedScipProviderRuntimeManagerToolchainTest` (`minos-provider-scip`, build Maven des jobs `Verify`) :
  - `onWindowsAnInstalledScipJavaIsBlockedUntilItsSandboxedExecutionIsQualified`, sous Windows seulement : état `BLOCKED`, diagnostic et refus d'indexation avant lancement qui nomment `--via-wsl`, aucune mention du runtime Docker ;
  - `onLinuxScipJavaIsNotBlockedByTheWindowsSandboxQualification`.
- `StrongProcessOwnershipIndexerExecutorTest` (`minos-runtime-local`) : refus de lancer un provider dans le plan d'administration Docker.
- Aucun gate `scripts/**/check-*.py` dédié.

### Manual Enforcement

- Aucun octroi AppContainer, aucune élévation, aucun conteneur privilégié.
- La levée du blocage natif cite le test de bout en bout du point 2.
- L'annonce de la voie WSL2 cite sa qualification.

## References

- Changement OpenSpec : `openspec/changes/archive/2026-10-31-rendre-l-echec-de-scip-java-sous-windows-actionnable/` (diagnostic complet dans `design.md`).
- Qualification de la voie WSL2 : [`indexation-java-via-wsl.md`](../diagrams/capacites/indexation-java-via-wsl.md).
- Bacs à sable par backend : [`remote-worker-sandbox-disposition.md`](../../developer/remote-worker-sandbox-disposition.md).
- Mesures datées sous Docker et WSL2 : [fiche SEC-0074](../../project/history/adr/mise-en-oeuvre/SEC-0074.md).
- Décisions liées : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (confinement), [ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md) (backends MCP), [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (providers livrés).
- Remplace : [ADR-0060](../../project/history/adr/0060-scip-java-windows-natif-bloque-indexation-java-par-docker.md) · Complété par : SEC-0076, SEC-0079.
