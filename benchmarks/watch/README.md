# Banc de la mise à jour automatique de l'index

Ce banc dit si `minos watch` vaut la peine d'être développé. Il applique la règle D6 du changement OpenSpec
`actualiser-l-index-quand-les-fichiers-changent`, écrite avant toute mesure. Mesure du 30 décembre 2026 : règle non
tenue, `docs/project/research/minos-evolution-2026-10/MESURE-ACTUALISATION-AUTOMATIQUE.md`.

La classe `minos-bootstrap/src/test/java/com/minos/bootstrap/watch/WatchFeasibilityBenchmark.java` est un `main` des
sources de test. Son nom ne correspond à aucun motif de Surefire : `mvn verify` ne la lance pas. Il joue en revanche
`WatchFeasibilityTest`, qui contrôle la justesse du banc. Aucun résultat n'entre dans le dépôt : `--out` est refusé
dans un dépôt Git.

## Ce qui est mesuré

Deux mécanismes de détection : `watch-service` (`java.nio.file.WatchService`, un abonnement par répertoire visible) et
`polling` (relecture périodique de la taille et de la date).

| Section | Mesure | Critère de D6 |
|---|---|---|
| `detection` | 200 modifications : 50 seules, 5 groupes de 10, puis un groupe de 100 | 0 manquée sans signal de perte |
| `detection` | 30 écritures isolées, délai jusqu'au signal | médiane de 5 s au plus, 95e centile de 10 s au plus |
| `detection` | 50 renommages et suppressions de répertoires, un seul essai chacun | 0 bloqué |
| `updates` | durée d'une mise à jour, étape par étape, et coût quand rien n'a changé | aucun, pour information |
| `session` | séance d'édition rejouée avec de vraies indexations | la moitié au moins des mises à jour finies avant la rafale suivante |

Les huit sortes de modifications : ajout, réécriture de même taille, création, suppression, renommage, remplacement
par déplacement, nouveau répertoire avec son contenu, second fichier dans ce répertoire.

Le verdict porte sur le projet généré d'environ 1 500 fichiers. La petite fixture montre l'effet de la taille.

La section `detection` commence par un tour à blanc, étiqueté `warm-up`, qui n'entre pas dans le verdict. Sur le grand
projet, elle fait ensuite deux tours complets : les mécanismes dans un ordre (`round1`), puis dans l'autre (`round2`).
Le verdict réunit les deux tours, donc deux fois les nombres du tableau : aucune modification manquée ni opération
bloquée n'est admise sur l'ensemble.

## Définitions

- **Manquée** : aucun signal ne nomme le fichier avant `--timeout-ms`, et aucune perte n'a été déclarée depuis
  l'écriture. Un signal plus ancien que l'écriture ne compte pas.
- **Bloquée** : l'opération de l'utilisateur échoue au premier essai. La même série est jouée sans détecteur
  (`no-detector`) : un échec y viendrait du poste, pas du mécanisme.
- **Délai** : une écriture isolée qu'aucun signal ne nomme compte comme un délai infini, même si une perte a été
  déclarée. Leur nombre est écrit à côté de la médiane et du 95e centile (`undetected`) : quelques-unes sur
  soixante ne changent pas ces deux valeurs, mais elles doivent se lire. La médiane d'un nombre pair de valeurs est la
  moyenne des deux valeurs centrales ; le 95e centile est pris au rang le plus proche.
- **Finie** : la mise à jour commence après la dernière écriture de la rafale, se termine avant la première écriture
  de la suivante, et son empreinte est promue.
- **Dénominateur du dernier critère** : « la moitié au moins » peut se lire sur les rafales ou sur les mises à jour
  lancées. Le verdict compte les **rafales** : une rafale sans mise à jour finie à temps est un échec, même si aucune mise à jour n'a été lancée pour
  elle. La ligne donne aussi les mises à jour finies sur les mises à jour lancées, qui n'entre pas dans le verdict.
- **`NOT_MEASURED`** : moins de répétitions que la règle n'en demande, surveillance interrompue (y compris pendant les
  opérations sur les répertoires), ou, pour le dernier critère, un projet autre que TypeScript ou hors de 1 350 à
  1 650 fichiers. Le critère n'est alors jamais tenu.

## Paramètres fixés avant la mesure

| Paramètre | Valeur | Motif |
|---|---|---|
| Intervalle de relecture | 2 s | sous la moitié du délai médian admis |
| Période de calme | 2 s | supérieure à l'écart de 300 ms entre deux écritures d'une rafale |
| Attente maximale d'un signal | 30 s | trois fois le plus grand délai admis |
| Séance | `edit-session.tsv` : 20 rafales, 142 écritures, pause médiane de 30 s | voir ci-dessous |

La séance est **synthétique** : le projet n'a aucune séance réelle enregistrée. Ses pauses vont de 5 à 180 s et une
rafale de 100 fichiers imite un changement de branche. Le dernier critère revient donc à peu près à demander qu'une
mise à jour, détection et calme compris, tienne en 30 s. Changer ce fichier après une mesure rendrait le verdict nul.

## Contrôle du banc

Avant toute mesure, le banc se vérifie sur un petit projet et s'arrête (code 1) s'il se trompe. Il cache exprès une
écriture, en déclare une autre perdue, retarde un signal de 11 s, occupe la destination d'un renommage et retient une
mise à jour au-delà de la rafale suivante. Chaque faute doit être comptée, une seule fois, au bon endroit ; la même
séance sans faute doit être entièrement finie. Chaque attente du contrôle est bornée à 30 s : au-delà, il échoue et dit
ce qu'il attendait.

## Prérequis

- Poste au repos, aucun autre build. Le banc relève la charge du processeur au début et à la fin : au-delà de 0,10, il
  écrit une ligne `WARNING`, et la mesure est à refaire.
- JDK 21 et les outils déjà installés par MINOS. Le banc ne télécharge rien : il copie `tools/scip-typescript` et
  `tools/nodejs` depuis `--tools-from` vers son propre `MINOS_HOME`.
- Sous Windows, **aucune** variable `JAVA_HOME`, `JDK_HOME`, `DOTNET_ROOT`, `CARGO_HOME`, `RUSTUP_HOME` ou
  `COURSIER_CACHE` : le bac à sable modifierait les droits du dossier qu'elle nomme, partagé avec les autres builds.
  Le banc refuse de partir sinon.
- Sous Linux et WSL2, `node` et `npm` pour Linux installés sous `/usr` : le bac à sable ne montre au lanceur de
  scip-typescript que les dossiers du système, un Node.js du dossier personnel y serait introuvable. Puis
  `minos tools install scip-typescript`.
- Sous WSL2, le projet et les résultats sont sur le système de fichiers de Linux, jamais sous `/mnt`.

## Lancer

Compiler une fois et écrire le chemin de classes, comme `benchmarks/scalability/run-scalability-benchmark.ps1` ;
`$Sortie` est un dossier neuf hors du dépôt :

```powershell
.\mvnw.cmd -q -pl minos-bootstrap -am test-compile dependency:build-classpath "-Dmdep.outputFile=$Sortie\classpath.txt"
```

Sous Windows, dans un terminal sans autre usage, car les variables y sont retirées :

```powershell
$Java = "$env:JAVA_HOME\bin\java.exe"
$Classes = "minos-bootstrap\target\test-classes;minos-bootstrap\target\classes;" + (Get-Content -Raw "$Sortie\classpath.txt").Trim()
"JAVA_HOME", "JDK_HOME", "DOTNET_ROOT", "CARGO_HOME", "RUSTUP_HOME", "COURSIER_CACHE" |
    ForEach-Object { Remove-Item "Env:$_" -ErrorAction SilentlyContinue }
& $Java -cp $Classes com.minos.bootstrap.watch.WatchFeasibilityBenchmark "--out=$Sortie\mesure" --label=windows `
    --small-source=fixtures\typescript\typescript-simple "--tools-from=$env:LOCALAPPDATA\MINOS\data"
```

Sous WSL2, depuis une copie du dépôt compilée sur le système de fichiers de Linux :

```bash
./mvnw -q -pl minos-bootstrap -am test-compile dependency:build-classpath "-Dmdep.outputFile=$SORTIE/classpath.txt"
bash benchmarks/watch/run-in-delegated-scope.sh java \
  -cp "minos-bootstrap/target/test-classes:minos-bootstrap/target/classes:$(cat "$SORTIE/classpath.txt")" \
  com.minos.bootstrap.watch.WatchFeasibilityBenchmark --out="$SORTIE/mesure" --label=wsl2 \
  --small-source=fixtures/typescript/typescript-simple --tools-from="$HOME/.minos"
```

`run-in-delegated-scope.sh` crée, sans droit d'administrateur, le cgroup que le bac à sable de Linux exige.

Pour Java, ajouter `--language=java` et
`--small-source=fixtures/java/java-simple` : sous Windows natif, le banc répond `NOT_RUN` (SEC-0074).

| Option | Défaut |
|---|---|
| `--files` | 1500 |
| `--sections` | `detection,updates,session` |
| `--mechanisms` | `watch-service,polling` |
| `--modifications`, `--operations`, `--writes` | 200, 50, 30 |
| `--updates` | 5 |
| `--poll-interval-ms`, `--quiet-ms`, `--timeout-ms` | 2000, 2000, 30000 |
| `--seed` | 33 |
| `--short-session` | `false` ; `true` donne un essai de trois rafales, qui ne peut pas tenir la règle |

## Lire le résultat

`result.tsv` contient des lignes `METRIC`, `SAMPLE`, `NOT_RUN`, `WARNING` et `VERDICT`, sans chemin ni nom de compte. Seul le
dossier de sortie porte des chemins : ne pas le publier.

- `VERDICT` nomme le système, le mécanisme, le langage et le nombre de fichiers, puis donne chaque critère avec sa
  valeur, son seuil et son état.
- `allCriteria` a trois états : `NOT_HELD` dès qu'un critère est rompu, même si d'autres manquent ; sinon
  `NOT_MEASURED` si au moins un critère manque ; `HELD` seulement si les cinq sont tenus.
- Toutes les options de l'exécution sont écrites (`env`, `option`), les chemins remplacés par `(path)`. Un essai dont
  une option diffère des valeurs par défaut n'est pas la mesure que demande la règle.
- La règle est tenue si **le même** mécanisme a `allCriteria` à `HELD` sous Windows **et** sous WSL2. À égalité,
  `polling` est retenu.
- `treeUntouched` à `false` : l'indexeur écrit dans l'arbre visible, une surveillance se relancerait elle-même.
- `ignoredWritesSignals` au-dessus de 0 : des fichiers exclus déclenchent des mises à jour inutiles.
- Noter à la main le processeur, le disque et la version de WSL.

## Limites

- Une modification qui garde la taille et la date d'un fichier échappe à la relecture périodique. Le banc n'en
  produit pas.
- Les délais de `watch-service` partent de l'écriture faite par le banc, sur un disque local. Un partage réseau n'est
  pas mesuré.
- Un abonnement à un sous-répertoire peut gêner le renommage du répertoire parent sous Windows ; les répertoires
  d'essai ont donc deux niveaux, comme dans un projet.
- Sous Windows, une part de la mise à jour vient du bac à sable. Un `JAVA_HOME` présent, cas courant d'un
  développeur, ajoute ses propres droits à poser : cette part n'est pas mesurée.
- Les deux séances se suivent dans l'ordre de `--mechanisms`, une seule fois chacune : les jouer dans les deux ordres
  doublerait la partie la plus longue. La seconde peut profiter des caches de la première ; les mises à jour mesurées
  juste avant réduisent cet écart sans le supprimer.
- Aucun fournisseur d'embeddings n'est configuré : l'étape sémantique vaut zéro.
- Les projets générés sont réguliers : la durée d'un projet réel de même taille peut différer.
