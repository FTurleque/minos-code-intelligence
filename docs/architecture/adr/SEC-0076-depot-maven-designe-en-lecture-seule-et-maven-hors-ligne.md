---
id: SEC-0076
title: "scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé"
domain: security
rules: false
---

# scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé

## Context

scip-java indexe un projet Maven en lançant Maven sur une copie du projet. Ce build exécute du code que contrôle le dépôt analysé :

- les plugins du cycle de vie et du `pom.xml` ;
- les extensions de build et de cœur (`.mvn/extensions.xml`) ;
- les options de la JVM de Maven (`.mvn/jvm.config`) et celles de `.mvn/maven.config`.

Ce code n'est pas de confiance. Sous Linux, il s'exécute dans un bac à sable (bubblewrap et cgroup v2) dont la politique réseau est `DENY` ([SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)).

Sans réseau, Maven ne résout ni ses plugins ni les dépendances du projet. Le bac à sable ne lui montre aucun dépôt local : il ne monte qu'une liste fermée de racines système, la racine d'outil gérée et les fichiers nommés par la commande. L'indexation échoue donc dès le premier plugin.

[SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md), décision 3, exige pour WSL2 un dépôt Maven visible du bac à sable sans sortie réseau, sans en fixer le moyen.

### Critères de décision

1. Le code du dépôt analysé ne s'exécute jamais avec une sortie réseau, ni hors du bac à sable. Ce critère prime.
2. Un projet Maven réel, avec ses dépendances et ses plugins, s'indexe.
3. MINOS n'ajoute pas de dépendance quand un mécanisme déjà qualifié suffit.

### Alternatives

Étudiées dans le design du changement `indexer-maven-sans-reseau` (décision du 2026-10-31). La voie A est retenue : dépôt désigné par l'utilisateur, monté en lecture seule, et Maven hors ligne.

- **B1, une phase de résolution lancée par MINOS avec le réseau `ALLOW` (`dependency:go-offline`)** — écartée. Maven construit le modèle du projet et charge `.mvn/extensions.xml` : du code du dépôt s'exécuterait avec la sortie réseau. Le téléchargement serait fait par le provider, contre la règle de sécurité 8 et contre l'esprit de [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md), qui épingle une empreinte avant toute exécution. `go-offline` ne garantit pas non plus un build hors ligne complet.
- **B2, un résolveur Maven embarqué dans MINOS, sans exécution de plugin** — écartée. MINOS lirait un `pom.xml` hostile dans un processus qui a le réseau et des secrets, et contacterait des URL choisies par le projet. Il ne verrait pas les plugins qu'apporte une extension. La voie ajoute une dizaine de dépendances.
- **C, un dépôt géré par MINOS sous `MINOS_HOME`, peuplé d'un catalogue épinglé** — différée comme complément possible de A. Seule, elle ne couvre qu'un projet sans dépendance ni plugin déclaré : aucun projet réel ne s'indexerait.

## Decision

**Statut : acceptée (2026-10-31).** Origine : décision du propriétaire, changement OpenSpec `indexer-maven-sans-reseau`.

1. **Le réseau du build analysé reste `DENY`.** Aucun plan scip-java n'ouvre la sortie réseau, ni pour une phase de résolution, ni sur consentement de l'utilisateur.
2. **Les artefacts Maven viennent d'un dépôt désigné par l'utilisateur.** Le réglage `minos.scip.java.maven-repository` n'a pas de valeur par défaut. Le plan déclare ce dépôt comme racine de lecture. Le bac à sable Linux monte ce répertoire exact, en lecture seule, jamais un ancêtre.
3. **Une désignation qui exposerait un dossier sensible est refusée** avant toute copie du projet. Est refusée une désignation :
   - relative, absente, ou qui est un lien ;
   - égale à, ou ancêtre de, le dossier personnel, `/mnt/<lecteur>/Users/<compte>`, `/etc`, `/proc`, `/sys`, `/dev`, `/root` ou `MINOS_HOME` ;
   - située sous `MINOS_HOME` ou `/run`, ou nommée `.m2` ;
   - dont la racine n'a pas la forme d'un dépôt Maven : `settings.xml`, `settings-security.xml`, `toolchains.xml`, dossier caché, ou fichier hors d'une liste fermée.

   Un sous-dossier exact du profil Windows vu de WSL est accepté.
4. **Maven est lancé hors ligne avec des réglages fixés par MINOS.** scip-java reçoit une ligne constante :
   - `--batch-mode --offline` ;
   - `-s` et `-gs` vers un `settings.xml` constant du run, sans serveur, miroir, proxy ni profil ;
   - un dépôt de tête créé vide dans le run, et le dépôt désigné en `maven.repo.local.tail` ;
   - `clean verify -DskipTests`.

   Un fichier vide masque `conf/settings.xml` et `conf/toolchains.xml` du Maven de l'hôte.
5. **Seul Maven 3.9.x est accepté.** `maven.repo.local.tail` existe depuis 3.9, et Maven 4 lit des réglages contrôlés par le projet. La version est lue sur disque, sans exécuter Maven. Une autre version, ou l'absence de Maven, rend scip-java `BLOCKED` sous Linux et fait refuser le plan.
6. **Les racines de lecture sont une capacité déclarée du plan.** Seul le bac à sable Linux annonce qu'il les monte. Tout autre backend (AppContainer Windows, Job Object, exécution sans bac à sable du système) refuse le plan avant tout lancement, sans octroi nouveau.
7. **Le chemin désigné n'apparaît dans aucune sortie publique.** `doctor`, `tools verify`, les refus et les journaux WARNING nomment le réglage et son état.

Périmètre : plans scip-java sous Linux et dans WSL2 (`minos-provider-scip`), montage des racines de lecture (`minos-runtime-local`), lecture du réglage (`minos-bootstrap`). Hors périmètre : scip-java sous Windows natif (SEC-0074) et tout autre usage des racines de lecture, comme Gradle ou NuGet, qui demande sa propre décision.

## Do's and Don'ts

### Do

- Garder `DENY` pour tout plan scip-java, sous Linux et dans WSL2.
- Monter le seul répertoire désigné, en lecture seule, après revérification de son chemin réel juste avant le lancement.
- Écrire le `settings.xml` du run par une primitive privée, avec un contenu constant, et créer un dépôt de tête vide par run.
- Rapporter scip-java `BLOCKED` sous Linux sans Maven 3.9.x lisible du bac à sable ou sans dépôt désigné valide.
- Déclarer dans la documentation utilisateur le canal de sortie par l'index et le risque des artefacts privés, et recommander un dépôt dédié.

### Don't

- Ne pas ouvrir le réseau du bac à sable pour résoudre des dépendances, ni lancer Maven sur le projet analysé hors du bac à sable.
- Ne pas monter `~/.m2`, le dossier personnel, le profil Windows ni un ancêtre du dépôt désigné ; ne pas choisir de dépôt par défaut.
- Ne pas transmettre au build les réglages Maven de l'utilisateur ou de l'hôte (`settings.xml`, `settings-security.xml`, `toolchains.xml`).
- Ne pas écrire le chemin du dépôt désigné dans une sortie publique ou un journal WARNING.
- Ne pas recommander de peupler le dépôt en lançant Maven dans un projet non fiable.

## Consequences

### Positive

- Un projet Maven réel s'indexe sous Linux et dans WSL2 sans sortie réseau pour le code analysé.
- Aucune dépendance n'est ajoutée : le montage en lecture seule du bac à sable est déjà qualifié.

### Negative

- La capacité est partielle : un artefact absent du dépôt désigné fait échouer le build, et l'utilisateur doit peupler ce dépôt.
- Le Maven exécuté est celui du `PATH` de l'hôte. MINOS en vérifie la version, pas l'intégrité.
- Un artefact altéré du dépôt désigné est exécuté, sous les mêmes bornes que le reste du build.
- `IndexerProcessPlan` garde, à côté de son constructeur canonique, le constructeur à cinq composantes sans montage. C'est une exception écrite à la règle du constructeur unique, limitée à ce type interne du runtime local et motivée par le nombre de ses appelants.

### Risks

- **Canal de sortie par l'index.** Le build peut recopier dans l'artefact SCIP tout ce que le bac à sable rend lisible, dont le dépôt désigné, et MCP sert ensuite cet artefact. Le dépôt peut contenir des artefacts privés d'autres projets. Le risque est déclaré ; un dépôt dédié le réduit.
- **Peuplement du dépôt.** Lancer Maven dans le projet analysé pour peupler le dépôt exécuterait `.mvn/extensions.xml` et `.mvn/jvm.config` sur l'hôte, avec réseau et secrets. La documentation l'interdit et donne une procédure sûre.
- **Modification pendant le run.** Sur DrvFs (`/mnt/<lecteur>`), Windows peut modifier le dépôt entre la revérification et l'usage. La fenêtre est limitée au même compte.
- **Droits sur DrvFs.** Avec les options par défaut de WSL, les fichiers y apparaissent inscriptibles par tous, et le bac à sable refuse le dépôt. La voie `/mnt/<lecteur>` exige l'option `metadata` et un `umask` qui retire l'écriture du groupe et des autres.

### Réversibilité

Aucune donnée persistée ne dépend de cette décision : retirer le réglage rend scip-java `BLOCKED` sous Linux, sans toucher aux index existants. Ajouter la voie C en complément reste possible. Ouvrir le réseau au build demande un ADR qui remplace aussi SEC-0070 sur ce point.

## Compliance and Enforcement

### Automated Enforcement

- Tests de `minos-runtime-local` : `LinuxSandboxReadOnlyRootTest` (montage exact et refus des racines de lecture), `ProcessPlanSandboxMountsPropagationTest` (refus par un backend qui n'annonce pas le montage, propagation des racines par chaque transformateur de plan).
- Tests de `minos-provider-scip` : `ScipJavaMavenOfflineTest` et `ScipJavaMavenOfflineResolutionTest` (ligne Maven fixe, contenu constant du `settings.xml`, désignations dangereuses refusées avant création de l'espace de travail, messages sans chemin absolu, prérequis manquants).
- `scripts/architecture/check-private-io.py` : écriture du `settings.xml` par une primitive privée.
- `scripts/architecture/check-module-boundaries.py` : règle A10 (types exportés de `minos-runtime-local`) et règle A13 (fichiers de `minos-provider-scip` qui nomment `IndexerProcessPlan`).
- Étape « Offline Maven index under the Linux sandbox » du job `Verify (ubuntu-24.04)` (`scripts/ci/qualify-linux-offline-maven-index.sh`) : indexation réelle hors ligne.

### Manual Enforcement

- Aucune ouverture du réseau d'un provider, aucun montage d'ancêtre, aucun chemin désigné dans une sortie publique.

## References

- Changement OpenSpec : `openspec/changes/archive/2026-11-02-indexer-maven-sans-reseau/`.
- Procédure de peuplement et réglages : [`troubleshooting.md`](../../user/troubleshooting.md).
- Règle de sécurité : `.claude/rules/securite.md`, points 1, 2, 7 et 8.
- Mise en œuvre et preuves datées : [fiche SEC-0076](../../project/history/adr/mise-en-oeuvre/SEC-0076.md).
- Décisions liées : [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (décision 3, complétée ici), [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (confinement, réseau `DENY`), [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (outils sous empreinte), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (fichiers privés).
