# audit-qualite-code Specification

## Purpose
Définit l'audit de qualité du code de MINOS à la demande : l'analyse statique du bytecode (SpotBugs), la mesure de la capacité des tests à détecter une régression (tests de mutation PIT), les tests d'architecture (ArchUnit), l'analyse des vulnérabilités des dépendances (Dependency-Check) et la recherche de secrets dans l'historique (Gitleaks), plugin IntelliJ compris. Cet audit est borné, reproductible et sans effet sur le build habituel.

## Requirements

### Requirement: Le build habituel n'exécute ni SpotBugs ni PIT
`clean verify` et les workflows de PR SHALL NOT exécuter SpotBugs ni PIT. Les deux plugins SHALL n'être ajoutés au build que par les profils Maven `audit-spotbugs` et `audit-mutation`, qu'aucune condition d'activation ne déclenche.

#### Scenario: Aucun profil
- **WHEN** le POM effectif d'un module est calculé sans profil d'audit
- **THEN** ni `spotbugs-maven-plugin` ni `pitest-maven` n'est dans `build/plugins` (ils ne figurent que dans `pluginManagement`)

#### Scenario: Un seul profil
- **WHEN** le POM effectif est calculé avec `audit-spotbugs`, puis avec `audit-mutation`
- **THEN** seul le plugin du profil demandé est dans `build/plugins`

### Requirement: SpotBugs produit des rapports exploitables et un contrôle bloquant explicite
Avec `audit-spotbugs`, SpotBugs SHALL analyser le bytecode de production de chaque module Java du reactor et écrire un rapport XML, un rapport SARIF et un rapport HTML. Le contrôle `spotbugs:check` SHALL faire échouer le build lorsqu'il reste au moins une alerte de gravité égale ou supérieure à `failThreshold`, et SHALL NOT être lié à une phase du cycle de vie. En mode bloquant, le workflow d'audit SHALL n'échouer que sur une alerte absente de la base figée.

#### Scenario: Rapport
- **WHEN** `spotbugs:spotbugs` est lancé avec `-Paudit-spotbugs` sur un module
- **THEN** `target/spotbugsXml.xml`, `target/spotbugsSarif.json` et `target/reports/spotbugs.html` existent pour ce module (pour `minos-app`, dans le `target/` de la racine)

#### Scenario: Le contrôle échoue sur une alerte
- **WHEN** `spotbugs:check` est lancé sur un module qui contient une alerte de gravité `Medium` avec `failThreshold=Medium`
- **THEN** le build du module échoue et le message nomme le nombre d'alertes

#### Scenario: Alerte absente de la base figée
- **GIVEN** les rapports SpotBugs d'un module et sa base sous `quality/spotbugs-baseline`, où l'`instanceHash` d'une alerte manque
- **WHEN** `python scripts/quality/audit-report-summary.py spotbugs --baseline-dir quality/spotbugs-baseline` est exécuté
- **THEN** la commande échoue en nommant le module, le type d'alerte et la ligne
- **AND** une alerte présente dans la base ne la fait pas échouer

#### Scenario: Le seuil se règle sans modifier de POM
- **WHEN** le même contrôle est relancé avec `-Dspotbugs.failThreshold=High` et qu'il ne reste aucune alerte `High`
- **THEN** le build réussit

### Requirement: Aucune alerte n'est masquée pour obtenir un résultat vert
Le filtre d'exclusion SpotBugs SHALL ne contenir que des exclusions ciblant une classe pour un motif, chacune justifiée par un commentaire daté. Le dépôt SHALL consigner les alertes découvertes au lieu de les exclure.

#### Scenario: Filtre initial
- **WHEN** l'intégration est livrée
- **THEN** `quality/spotbugs-exclude.xml` ne contient aucune règle `Match`

### Requirement: PIT ne mute qu'un périmètre déclaré et ajustable sans modifier de POM
Avec `audit-mutation`, PIT SHALL ne muter que les classes de `targetClasses` et SHALL n'exécuter que les tests de `targetTests`. Ces deux valeurs SHALL pouvoir être remplacées en ligne de commande. Le profil SHALL NOT lier PIT à une phase du cycle de vie.

#### Scenario: Périmètre initial
- **WHEN** PIT est lancé avec `-Paudit-mutation -pl minos-engine -am` sans autre option
- **THEN** il mute les classes de production `com.minos.*` de `minos-engine` avec les tests du même module, et écrit `minos-engine/target/pit-reports/index.html` et `mutations.xml`

#### Scenario: Périmètre remplacé
- **WHEN** PIT est lancé avec `-DtargetClasses=<autre classe>`
- **THEN** seules les mutations de cette classe figurent dans `mutations.xml`

### Requirement: Une analyse PIT sans mutation couverte n'est pas un succès
Une exécution PIT SHALL NOT être tenue pour réussie sur la seule fin du processus. La vérification `audit-report-summary.py pit` SHALL échouer lorsque le rapport est absent, ne contient aucune mutation, ou ne contient aucune mutation couverte par un test.

#### Scenario: Rapport absent
- **WHEN** la vérification est lancée pour un module où PIT n'a pas tourné
- **THEN** elle échoue avec le code 1 et nomme le fichier manquant

#### Scenario: Analyse utile
- **WHEN** la vérification est lancée après l'exécution du périmètre initial
- **THEN** elle réussit et affiche le nombre de mutations par statut, le score de mutation et la force des tests

### Requirement: Les commandes documentées correspondent à la configuration
Chaque commande de `docs/developer/quality/code-audit.md` SHALL être exécutable telle quelle depuis la racine du dépôt, et la documentation SHALL distinguer celles qui n'ont pas été exécutées dans l'environnement de l'intégration.

#### Scenario: Commande non exécutée
- **WHEN** une commande de la documentation n'a pas été lancée (bash sous Linux ou macOS, workflow GitHub Actions)
- **THEN** la documentation l'indique explicitement dans ses limites

### Requirement: L'état de la mutation par module est écrit une seule fois
Le document de couverture de l'audit SHALL porter un tableau unique donnant, pour chaque module du reactor et pour le plugin IntelliJ, un statut de mutation (exécuté, partiel, non exécuté, bloqué), le système, l'exécution et la raison. Les autres sections SHALL y renvoyer et SHALL NOT redonner un décompte de modules mutés.

#### Scenario: Décompte unique
- **GIVEN** `docs/developer/quality/code-audit-couverture.md`
- **WHEN** on y cherche les décomptes de la forme « modules sur 14 » relatifs à PIT
- **THEN** il n'en existe qu'à un seul endroit, celui du tableau d'état

#### Scenario: Décompte contradictoire réintroduit
- **GIVEN** une copie du document où une section hors du tableau affirme un autre nombre de modules mutés
- **WHEN** on compte dans cette copie les lignes contenant « modules sur 14 » (par exemple `grep -c "modules sur 14"`)
- **THEN** le compte dépasse un et la copie n'est pas acceptée à la clôture

#### Scenario: Tous les modules nommés
- **GIVEN** la liste des modules du `pom.xml` racine et le plugin IntelliJ
- **WHEN** le tableau d'état est lu
- **THEN** chacun y figure avec un statut

### Requirement: Un module sans rapport complet n'est pas compté comme analysé
Un module dont le rapport PIT est absent, vide, ou porte des mutants non analysés (minion non démarré) SHALL être écrit « non exécuté » ou « partiel », jamais « exécuté ». Les mutants en délai dépassé ou en erreur SHALL être comptés à part des mutants tués. Un module muté sur un seul système SHALL porter ce système, et le code propre à l'autre SHALL être déclaré non analysé.

#### Scenario: Rapport manquant
- **GIVEN** des rapports PIT pour tous les modules sauf un qui a des classes compilées
- **WHEN** `python scripts/quality/audit-report-summary.py pit --all` est exécuté
- **THEN** la commande échoue en nommant le module sans rapport

#### Scenario: Erreurs d'exécution massives
- **GIVEN** un rapport où des mutants sont en `RUN_ERROR`
- **WHEN** la synthèse est produite
- **THEN** ces mutants sont comptés à part des mutants tués et le module est écrit « partiel » tant qu'ils ne sont pas rejoués

#### Scenario: Rejeu sous Linux d'un module à code Windows
- **GIVEN** `minos-runtime-local` muté sur un runner Linux
- **WHEN** son statut est écrit dans le tableau
- **THEN** il porte « Linux » et ses classes propres à Windows sont déclarées non analysées

### Requirement: Le nom d'une opération bornée dit son comportement au dépassement
Dans le code de production, un helper d'addition ou de multiplication bornée SHALL porter un nom qui dit s'il sature ou s'il lève une exception au dépassement. Les noms `safeAdd` et `safeMultiply` SHALL NOT être déclarés, et `checkedAdd` SHALL NOT désigner un helper qui ne lève pas. Un gate exécuté par le job des invariants SHALL échouer sur une telle déclaration en nommant le fichier et la ligne.

#### Scenario: Retour d'un nom ambigu
- **GIVEN** une copie temporaire du dépôt où un fichier de `src/main` déclare `private static long safeAdd(long left, long right)`
- **WHEN** `python scripts/quality/check-bounded-helpers.py --self-test` construit cette copie et y exécute le gate
- **THEN** le gate échoue en nommant le fichier et la ligne

#### Scenario: checkedAdd qui sature
- **GIVEN** une copie temporaire où une méthode `checkedAdd` rend `Long.MAX_VALUE` au dépassement sans lever d'exception
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le fichier et la ligne

#### Scenario: checkedAdd qui lève
- **GIVEN** une copie temporaire où une méthode `checkedAdd` lève une exception au dépassement
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il réussit

#### Scenario: Dépôt réel après renommage
- **GIVEN** le dépôt après le lot de renommage
- **WHEN** `python scripts/quality/check-bounded-helpers.py` est exécuté
- **THEN** il réussit et affiche le nombre de helpers contrôlés

### Requirement: Un cache LRU pondéré n'est écrit qu'une fois
Tout cache à ordre d'accès borné en poids du code de production SHALL utiliser le cache partagé. Un gate SHALL échouer sur une carte à ordre d'accès construite hors du cache partagé, sauf pour les fichiers d'une liste fermée dont la raison est écrite, et SHALL échouer sur une entrée de liste devenue sans objet. La migration SHALL laisser inchangés les noms et les valeurs des statistiques publiques de chaque cache.

#### Scenario: Cache réécrit à la main
- **GIVEN** une copie temporaire du dépôt où un fichier de `src/main` hors liste construit `new LinkedHashMap<>(16, 0.75f, true)`
- **WHEN** `python scripts/quality/check-bounded-helpers.py --self-test` y exécute le gate
- **THEN** le gate échoue en nommant le fichier et la ligne

#### Scenario: Exception déclarée
- **GIVEN** un fichier de la liste fermée, avec sa raison
- **WHEN** le gate est exécuté
- **THEN** ce fichier est accepté et la liste est affichée dans la sortie

#### Scenario: Entrée de liste périmée
- **GIVEN** une liste fermée qui nomme un fichier absent ou sans carte à ordre d'accès
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant l'entrée périmée

#### Scenario: Statistiques inchangées après migration
- **GIVEN** les tests existants des caches migrés, sans modification de leurs assertions
- **WHEN** `./mvnw -B -ntp -pl minos-application,minos-storage,minos-bootstrap -am test` est exécuté
- **THEN** ils réussissent

### Requirement: Le cache partagé tient ses bornes et son poids
Le cache partagé SHALL ne jamais dépasser sa borne en entrées ni son plafond de poids, SHALL évincer d'abord les entrées les plus anciennement lues, SHALL retrancher le poids d'une entrée à chaque retrait, remplacement, invalidation ou éviction, et SHALL rester cohérent sous accès concurrent. Une entrée plus lourde que le plafond SHALL NOT être conservée ni provoquer d'éviction.

#### Scenario: Éviction par le poids
- **GIVEN** un cache dont le plafond de poids est atteint
- **WHEN** une entrée de plus est insérée et que les tests du cache partagé sont exécutés (`./mvnw -B -ntp -pl minos-engine -am test`)
- **THEN** les entrées les plus anciennement lues sont évincées et le poids total est inférieur ou égal au plafond

#### Scenario: Poids après retraits
- **GIVEN** un cache rempli puis vidé entrée par entrée, remplacements et invalidations par prédicat compris
- **WHEN** son poids total est lu
- **THEN** il vaut zéro

#### Scenario: Entrée plus lourde que le plafond
- **GIVEN** une entrée dont le poids dépasse le plafond du cache
- **WHEN** elle est insérée
- **THEN** elle n'est pas conservée, les entrées des autres clés restent et le poids total ne croît pas

#### Scenario: Accès concurrents
- **GIVEN** plusieurs fils synchronisés par une barrière qui lisent et insèrent en même temps
- **WHEN** ils ont terminé
- **THEN** le poids total égale la somme des poids des entrées présentes et aucune borne n'est dépassée

### Requirement: Le cache partagé refuse un poids ou une borne invalide
Le cache partagé SHALL refuser, par une exception d'argument et sans modifier son contenu, l'insertion d'une entrée de poids négatif. Il SHALL refuser à la construction une borne en entrées inférieure à un et un plafond de poids nul, négatif ou supérieur à la moitié de la plus grande valeur d'un entier long, afin que la somme des poids ne puisse pas déborder.

#### Scenario: Poids négatif
- **GIVEN** un cache contenant des entrées
- **WHEN** une entrée de poids négatif est insérée
- **THEN** une exception d'argument est levée, et le contenu et le poids total du cache sont inchangés

#### Scenario: Bornes invalides
- **GIVEN** une borne en entrées nulle, ou un plafond de poids nul, négatif ou supérieur à la moitié de `Long.MAX_VALUE`
- **WHEN** le cache est construit dans les tests de son module (`./mvnw -B -ntp -pl minos-engine -am test`)
- **THEN** la construction échoue par une exception d'argument

### Requirement: La langue des commentaires de chaque module est déclarée
Le guide de contribution SHALL énoncer la langue des commentaires et de la Javadoc du code de production. La langue de chaque module SHALL être déclarée dans un fichier unique lu par le gate de langue, avec par module un maximum de fichiers ayant un commentaire dans l'autre langue. Le gate SHALL échouer si un module n'est pas déclaré, si ce nombre dépasse son maximum ou s'il lui est inférieur.

#### Scenario: Module sans langue déclarée
- **GIVEN** une copie du dépôt où un module du reactor est absent de la déclaration
- **WHEN** `python scripts/quality/check-comment-language.py --root <copie>` est exécuté
- **THEN** le gate échoue avec un code non nul en nommant le module

#### Scenario: Nouveau fichier hors langue
- **GIVEN** une copie du dépôt où un fichier de `src/main` ajouté à un module ne porte que des commentaires dans la langue que ce module ne déclare pas
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le module, son décompte et son maximum

#### Scenario: Maximum devenu trop haut
- **GIVEN** une copie du dépôt où un fichier hors langue a été repris dans la langue déclarée sans abaisser le maximum de son module
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en donnant la valeur à inscrire

#### Scenario: Dépôt réel
- **GIVEN** le dépôt, où chaque module du reactor a une langue déclarée et un maximum égal à son décompte
- **WHEN** `python scripts/quality/check-comment-language.py` est exécuté, sous Windows comme sous Linux
- **THEN** il réussit et affiche la langue et le décompte de chaque module

### Requirement: Un fichier de production ne mêle pas deux langues hors d'une liste décroissante
Un fichier Java de production dont les commentaires mêlent français et anglais SHALL faire échouer le gate de langue, sauf s'il figure, par son nom de fichier, dans la liste des fichiers mixtes tolérés. Le gate SHALL échouer si une entrée ne désigne aucun fichier, en désigne plusieurs, ou désigne un fichier qui n'est plus mixte, de sorte que la liste ne puisse que diminuer. Les sources SHALL être lues en UTF-8.

#### Scenario: Nouveau fichier mixte
- **GIVEN** une copie du dépôt où un fichier de `src/main` hors liste contient un commentaire français et un commentaire anglais
- **WHEN** `python scripts/quality/check-comment-language.py --root <copie>` est exécuté
- **THEN** il échoue en nommant le fichier et une ligne de chaque langue

#### Scenario: Fichier listé devenu conforme
- **GIVEN** un fichier de la liste dont les commentaires sont désormais dans une seule langue
- **WHEN** le gate est exécuté
- **THEN** il échoue en demandant de retirer l'entrée

#### Scenario: Entrée morte
- **GIVEN** une liste qui nomme un fichier supprimé
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant l'entrée

#### Scenario: Fichier listé déplacé
- **GIVEN** un fichier listé déplacé dans un autre package sans changer de nom
- **WHEN** le gate est exécuté
- **THEN** il réussit sans modification de la liste

#### Scenario: Lettre accentuée hors commentaire
- **GIVEN** un fichier dont les commentaires sont en anglais et dont un littéral de chaîne ou un `{@code …}` contient une lettre accentuée
- **WHEN** `python scripts/quality/check-comment-language.py --self-test` est exécuté
- **THEN** le cas est accepté : le fichier n'est pas tenu pour mixte

### Requirement: Le nombre de fichiers dont un commentaire cite un jalon ne peut que baisser
Le gate de langue SHALL compter, par module, les fichiers Java de production dont un commentaire cite un jalon (`M` suivi de chiffres en mot entier), et SHALL échouer si ce nombre dépasse le maximum déclaré pour le module ou s'il lui est inférieur. Un fichier dont les commentaires sont repris SHALL perdre ses mentions de jalon, et le maximum de son module SHALL baisser dans le même commit.

#### Scenario: Nouveau commentaire citant un jalon
- **GIVEN** une copie du dépôt où un commentaire d'un fichier de `src/main` sans jalon cite `M17`
- **WHEN** `python scripts/quality/check-comment-language.py --root <copie>` est exécuté
- **THEN** il échoue en nommant le module, son décompte et son maximum

#### Scenario: Fichier repris sans abaisser le maximum
- **GIVEN** une copie du dépôt où le seul commentaire à jalon d'un fichier est réécrit sans le jalon, le maximum de son module restant inchangé
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en donnant la valeur à inscrire

#### Scenario: Nom qui contient un chiffre sans être un jalon
- **GIVEN** un fichier dont les commentaires citent `arm64`, `System32` ou `qualifiedM24Providers`, sans autre jalon
- **WHEN** `python scripts/quality/check-comment-language.py --self-test` est exécuté
- **THEN** le cas est accepté : le fichier n'est pas compté

### Requirement: Les verrous npm livrés sont analysés par le gate de vulnérabilités
Le job de vulnérabilités des pull requests SHALL analyser chaque verrou npm livré avec le produit, quel que soit le nom du fichier. Une vulnérabilité connue dans un paquet de ces verrous SHALL faire échouer le job.

#### Scenario: Paquet vulnérable dans un verrou livré
- **GIVEN** une copie du dépôt où `scip-python-package-lock.json` référence une version d'un paquet touchée par un avis connu
- **WHEN** OSV-Scanner est exécuté avec les arguments du job de pull request
- **THEN** l'analyse échoue et nomme le paquet et l'avis

#### Scenario: Verrous sains
- **GIVEN** le dépôt réel
- **WHEN** OSV-Scanner est exécuté avec les arguments du job de pull request
- **THEN** les deux verrous figurent parmi les sources analysées et l'analyse réussit

### Requirement: Aucun verrou npm livré n'échappe au scan
Un gate statique SHALL échouer quand un fichier de verrou npm versionné sous un répertoire de ressources de production n'est pas passé au job de vulnérabilités.

#### Scenario: Troisième verrou non déclaré
- **GIVEN** une copie du dépôt où un nouveau `scip-autre-package-lock.json` est ajouté aux ressources sans modifier le workflow
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le fichier

#### Scenario: Verrous déclarés
- **GIVEN** le dépôt réel
- **WHEN** le gate est exécuté
- **THEN** il réussit

### Requirement: Le catalogue des outils embarqués a une veille planifiée à couverture déclarée
Un contrôle planifié SHALL interroger une base d'avis pour chaque composant du catalogue qui a un identifiant interrogeable et SHALL échouer quand un composant est touché ou hors support. Sa sortie SHALL lister les composants non couverts avec leur raison. Un échec réseau, un composant inconnu de la table ou une dérogation échue SHALL être un échec.

#### Scenario: Composant touché par un avis
- **GIVEN** des réponses simulées où un composant du catalogue est touché par un avis
- **WHEN** `python scripts/quality/check-embedded-tools-advisories.py --self-test` exécute ce cas
- **THEN** le contrôle échoue et nomme le composant et l'avis

#### Scenario: Composant absent de la table
- **GIVEN** un catalogue simulé contenant un composant que la table du script ne connaît pas
- **WHEN** le contrôle est exécuté
- **THEN** il échoue en nommant le composant

#### Scenario: Service d'avis injoignable
- **GIVEN** une interrogation qui échoue
- **WHEN** le contrôle est exécuté
- **THEN** il échoue avec un message distinct d'une alerte et ne rapporte pas « aucun avis »

#### Scenario: Composants non couverts déclarés
- **GIVEN** le catalogue réel et des réponses sans avis
- **WHEN** le contrôle est exécuté
- **THEN** il réussit et sa sortie énumère les composants non couverts avec leur raison

### Requirement: Aucun identifiant de production ne porte un numéro de jalon
Un nom de fichier, un identifiant de code, une référence de classe d'un descripteur ou un nom de variable d'environnement du code de production SHALL NOT contenir de segment à jalon (`M` ou `m` suivi de chiffres en début de segment). Un gate du job des invariants SHALL échouer sur un tel nom hors d'une liste décroissante dont chaque entrée porte sa raison, et SHALL échouer sur une entrée périmée ou un fichier illisible. Littéraux et commentaires ne sont pas lus.

#### Scenario: Nouvelle méthode à jalon
- **GIVEN** une copie du dépôt où un fichier de `src/main` déclare une méthode `qualifiedM31Providers`
- **WHEN** `python scripts/quality/check-milestone-identifiers.py --root <copie>` est exécuté
- **THEN** le gate échoue en nommant le fichier, la ligne et l'identifiant

#### Scenario: Jalon à un seul chiffre
- **GIVEN** une copie où un fichier de `src/main` déclare une méthode `registerQualifiedM1`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant l'identifiant

#### Scenario: Fichier nommé par un jalon
- **GIVEN** une copie du dépôt où un fichier `MinosM21Actions.java` existe sous `src/main`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le fichier

#### Scenario: Variable d'environnement à jalon dans un script embarqué
- **GIVEN** une copie où un script `.ps1` de `src/main` pose `MINOS_M14_MAVEN_CMD`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le fichier, la ligne et la variable

#### Scenario: Sigles techniques et littéraux acceptés
- **GIVEN** une copie dont `src/main` contient les identifiants `arm64`, `MACOS_ARM64`, `windowsSystem32` et le littéral `"not claimed by M24"`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il réussit

#### Scenario: Entrée de liste périmée
- **GIVEN** une liste décroissante qui nomme un identifiant disparu ou un fichier introuvable
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant l'entrée périmée

#### Scenario: Dépôt réel après renommage
- **GIVEN** le dépôt après le renommage
- **WHEN** `python scripts/quality/check-milestone-identifiers.py` est exécuté
- **THEN** il réussit et affiche le nombre d'entrées restantes de la liste

### Requirement: Retirer un jalon d'un identifiant ne change aucune surface publique
Le renommage d'un identifiant à jalon SHALL NOT modifier une sortie de la CLI, de l'API Java ou du serveur MCP, ni un identifiant d'action du plugin IntelliJ. Une chaîne publique qui cite un jalon SHALL rester inchangée tant qu'une décision écrite ne l'a pas modifiée, goldens mis à jour et version notée dans le même changement.

#### Scenario: Goldens de caractérisation
- **GIVEN** le dépôt après le renommage
- **WHEN** `./mvnw -B -ntp -pl minos-app -am verify` puis `git diff --exit-code minos-app/src/test/resources/characterization/` sont exécutés
- **THEN** les tests réussissent et aucun golden n'a changé

#### Scenario: Identifiants d'action du plugin
- **GIVEN** la liste attendue des 16 identifiants d'action de `plugin.xml`
- **WHEN** le test du plugin lit `plugin.xml` après le renommage
- **THEN** l'ensemble lu est égal à la liste attendue et chaque attribut `class` désigne une classe existante

#### Scenario: Identifiant d'action retiré par erreur
- **GIVEN** une copie de `plugin.xml` où une action a perdu ou changé son `id`
- **WHEN** le test du plugin est exécuté sur cette copie
- **THEN** il échoue en nommant l'identifiant manquant

#### Scenario: Classe d'action introuvable
- **GIVEN** une copie de `plugin.xml` dont un attribut `class` désigne encore `MinosM21Actions` après le renommage
- **WHEN** le test du plugin est exécuté sur cette copie
- **THEN** il échoue en nommant la classe introuvable

### Requirement: Le périmètre analysé par SpotBugs est prouvé par un décompte
Une conclusion de couverture SpotBugs SHALL s'appuyer sur un rapport qui énumère les classes analysées. `audit-report-summary.py spotbugs` SHALL comparer, module par module, le nombre de classes analysées au nombre de fichiers `.class` du répertoire de sortie de production, et SHALL signaler un rapport qui ne permet pas ce décompte.

#### Scenario: Relecture en ligne de commande complète
- **WHEN** la synthèse lit les rapports de la ligne de commande de SpotBugs pour les 14 modules après une compilation du réacteur
- **THEN** chaque module affiche autant de classes analysées que de classes compilées et la commande se termine avec le code 0

#### Scenario: Rapport sans statistiques de classes
- **WHEN** la synthèse lit un rapport du plugin Maven qui ne contient aucun `ClassStats`
- **THEN** le module est signalé `UNPROVEN`, et avec `--strict` la commande se termine avec le code 1

#### Scenario: Module partiellement analysé ou sans rapport
- **WHEN** un module compilé n'a pas de rapport, ou son rapport compte moins de classes analysées que de classes compilées, ou signale des classes manquantes
- **THEN** la commande se termine avec le code 1 et nomme le module

### Requirement: Les tests d'architecture importent tout le réacteur avant d'appliquer une règle
`ModuleArchitectureTest` SHALL importer le bytecode de production de chacun des 14 modules du réacteur et SHALL échouer si un répertoire de sortie est absent, vide, ou si le nombre de classes importées diffère du nombre de fichiers `.class` sur disque. Les règles d'architecture SHALL NOT s'évaluer sur un import partiel.

#### Scenario: Réacteur compilé
- **WHEN** les tests d'architecture s'exécutent après une compilation complète
- **THEN** les 14 modules sont importés en entier et les règles établies sont évaluées

#### Scenario: Module non compilé
- **WHEN** le répertoire `target/classes` d'un module est absent
- **THEN** le test échoue en nommant le module et le chemin attendu, sans évaluer de règle

### Requirement: Les règles d'architecture obligatoires reprennent uniquement des décisions établies
Les règles d'architecture exécutées par défaut SHALL correspondre chacune à une décision acceptée du registre d'ADR et SHALL la citer, sous son numéro ou sous celui d'un ADR qu'elle remplace. Une règle sans décision établie SHALL rester opt-in.

#### Scenario: Règles établies évaluées par défaut
- **WHEN** `clean verify` exécute les tests de `minos-app`
- **THEN** sont vérifiés : aucun package compilé par deux modules (ADR 0044) ; aucun adaptateur vers l'application, la racine de composition, une surface ou l'assemblage (ADR 0042) ; l'application sans adaptateur, racine ni surface (ADR 0042) ; aucune surface vers la racine de composition, un adaptateur ou l'assemblage à la compilation (ADR 0042) ; le domaine sans dépendance interne et le moteur limité au domaine (ADR 0022) ; aucune classe n'utilise un module que son module ne déclare pas (ADR 0068 § 6)

#### Scenario: Violation d'une frontière établie
- **WHEN** une classe d'un adaptateur référence une classe de `minos-application`
- **THEN** `clean verify` échoue sur la règle correspondante et nomme la classe, la dépendance et l'ADR

#### Scenario: Usage d'un module non déclaré
- **WHEN** une classe utilise un module que son module atteint seulement par une dépendance transitive
- **THEN** `clean verify` échoue sur `everyModuleOnlyUsesItsAllowedModules`, qui liste tous les usages non déclarés de tous les modules (ADR 0068 § 6)

### Requirement: Dependency-Check distingue une erreur d'un résultat
Les profils `audit-dependency-check` et `audit-dependency-check-tests` SHALL faire échouer le build sur toute erreur de mise à jour ou d'analyse (`failOnError=true`), SHALL produire un rapport agrégé sur tous les modules du réacteur, et SHALL séparer les dépendances livrées de celles des tests. La clé NVD SHALL être transmise par le nom d'une variable d'environnement, jamais par sa valeur.

#### Scenario: Clé NVD refusée
- **WHEN** la mise à jour s'exécute avec une clé que le NVD refuse
- **THEN** le build échoue avec le message du NVD, aucun rapport « sans vulnérabilité » n'est produit, et la valeur de la clé n'apparaît dans aucun rapport

#### Scenario: Analyse des dépendances livrées
- **WHEN** `aggregate` s'exécute avec `audit-dependency-check` sur une base à jour
- **THEN** `target/dependency-check/dependency-check-report.json` liste les dépendances de portées compile, runtime, provided et system de tous les modules, sans dépendance de test, et la synthèse affiche la date de la base

#### Scenario: Faux rapprochement d'un module MINOS
- **WHEN** un module `com.minos:*` est rapproché d'un CPE tiers
- **THEN** l'alerte est supprimée seulement par une règle qui cite ce purl et ce CPE, justifiée, et une règle devenue inutile fait échouer l'analyse

### Requirement: Les composants hors du réacteur Maven restent visibles
Chaque composant que les profils Maven ne couvrent pas (plugin IntelliJ, plugins Maven, images Docker, outils SCIP embarqués, historique Git) SHALL figurer dans la matrice de couverture avec son statut (exécuté par un autre moyen, bloqué, non applicable) et la raison.

#### Scenario: Plugin IntelliJ sans Gradle
- **WHEN** Gradle n'est pas disponible
- **THEN** le plugin est analysé par le harnais documenté (compilation contre l'IDE cible, tests, SpotBugs, dépendances reconstituées) ou marqué bloqué, jamais omis

### Requirement: Gitleaks couvre l'historique complet et ne publie aucun secret
L'analyse de secrets SHALL couvrir l'arbre de travail (fichiers non suivis compris), l'historique local et l'historique distant complet (branches, tags, `refs/pull/*`) par un clone miroir hors dépôt lorsque le clone de travail est superficiel. Les rapports SHALL être rédigés (`--redact`) et écrits hors du périmètre analysé.

#### Scenario: Clone de travail superficiel
- **WHEN** `git rev-parse --is-shallow-repository` répond `true`
- **THEN** l'historique est analysé sur un clone miroir, et les références indisponibles sont déclarées

#### Scenario: Qualification d'une alerte
- **WHEN** une alerte est qualifiée dans un document
- **THEN** seule sa forme (longueur, alphabet) et la ligne masquée sont citées, jamais la valeur

### Requirement: Le tableau d'état de la mutation suit la liste des modules du reactor
Le tableau d'état de la mutation du document de couverture SHALL nommer exactement les modules déclarés par le `pom.xml` racine, plus le plugin IntelliJ. Un contrôle exécutable depuis la racine du dépôt SHALL comparer les deux listes et MUST échouer, en nommant le module, quand un module du reactor manque au tableau ou quand le tableau nomme un module qui n'existe plus. Ce contrôle SHALL être exécuté par le job des invariants.

#### Scenario: Dépôt réel après le changement
- **GIVEN** le `pom.xml` racine et `docs/developer/quality/code-audit-couverture.md`
- **WHEN** le contrôle du tableau d'état est exécuté
- **THEN** il réussit : les quatorze modules et `minos-intellij` ont chacun une ligne et un statut

#### Scenario: Module ajouté au reactor sans ligne d'état
- **GIVEN** une copie du dépôt où le `pom.xml` déclare un module absent du tableau
- **WHEN** le contrôle est exécuté sur cette copie
- **THEN** il échoue avec le code 1 et nomme le module manquant

#### Scenario: Module disparu encore nommé
- **GIVEN** une copie du document dont le tableau d'état porte une ligne `minos-storage-local`
- **WHEN** le contrôle est exécuté
- **THEN** il échoue et nomme la ligne qui ne correspond à aucun module

#### Scenario: Tableau d'état introuvable
- **GIVEN** une copie du document sans le tableau d'état
- **WHEN** le contrôle est exécuté
- **THEN** il échoue en disant que le tableau est introuvable, au lieu de réussir sans rien comparer

### Requirement: Une mesure de mutation antérieure à une fusion de modules n'est pas reportée sur le module fusionné
Un module créé ou fusionné depuis la dernière mesure SHALL porter le statut « non exécuté » tant qu'aucun rapport PIT complet n'a été produit pour lui. Les mesures des modules d'origine SHALL rester lisibles comme mesures datées, hors du tableau d'état, et SHALL NOT être additionnées pour tenir lieu de mesure du module fusionné. Un statut « exécuté » SHALL citer l'exécution, son système et le commit muté.

#### Scenario: Module fusionné sans rapport
- **GIVEN** le module `minos-storage`, issu de deux modules mutés avant leur fusion, sans rapport PIT propre
- **WHEN** le tableau d'état est lu
- **THEN** sa ligne porte « non exécuté » et renvoie aux mesures datées des modules d'origine

#### Scenario: Module nouveau sans rapport
- **GIVEN** le module `minos-explorer`, jamais muté
- **WHEN** le tableau d'état est lu
- **THEN** sa ligne porte « non exécuté » et sa raison

#### Scenario: Rapport produit par le workflow d'audit
- **GIVEN** les rapports PIT de `minos-storage` téléchargés d'une exécution de `code-audit.yml`
- **WHEN** `python scripts/quality/audit-report-summary.py pit --module minos-storage` est exécuté
- **THEN** la commande réussit et ses décomptes sont ceux reportés dans le document, avec l'exécution, le système et le commit

### Requirement: Le point d'entrée du gate des jalons exécute chacune de ses règles
L'auto-test de `check-milestone-identifiers.py` SHALL exécuter le point d'entrée du gate sur un arbre temporaire et SHALL échouer si l'appel de la règle des gates permanents ou de celle des workflows de jalon est retiré.

#### Scenario: Arbre qui enfreint les deux règles
- **GIVEN** un arbre temporaire avec `scripts/quality/check-m24-x.py` et un workflow `m0-x.yml` déclenché par `push`
- **WHEN** `python scripts/quality/check-milestone-identifiers.py --self-test` exécute le point d'entrée sur cet arbre
- **THEN** le cas constate le code 1 et un message pour chacun des deux fichiers

#### Scenario: Arbre conforme
- **GIVEN** le même arbre sans ces deux fichiers
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate le code 0

#### Scenario: Appel retiré
- **GIVEN** une copie du gate où l'une des deux règles n'est plus appelée par le point d'entrée
- **WHEN** son auto-test est exécuté
- **THEN** il échoue

### Requirement: Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance
Une dérogation d'un fichier `osv-scanner.toml` versionné SHALL nommer un seul avis, sa raison et une date d'échéance. Elle SHALL NOT masquer un autre avis de la même version. Une dérogation dont l'avis ne vise plus aucune version verrouillée de son dossier SHALL être retirée.

#### Scenario: Avis dérogé
- **GIVEN** le dépôt, dont `minos-intellij/buildscript-gradle.lockfile` et `minos-intellij/gradle/verification-metadata.xml` portent `undertow-core` 2.4.4.Final
- **WHEN** OSV-Scanner est exécuté avec les arguments du job de pull request, avant l'échéance
- **THEN** l'analyse réussit et sa sortie dit que GHSA-3x3v-w654-m28m est ignoré avec sa raison

#### Scenario: Autre avis de la même version
- **GIVEN** une copie du dépôt où la dérogation d'`undertow-core` nomme un autre avis que celui qu'OSV rend pour cette version
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** l'analyse échoue et nomme `undertow-core` et GHSA-3x3v-w654-m28m

#### Scenario: Échéance atteinte
- **GIVEN** une copie du dépôt où l'échéance de la dérogation d'`undertow-core` est la date du jour
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** l'analyse échoue et nomme l'avis

#### Scenario: Dérogation devenue inutile
- **GIVEN** le dépôt sans `osv-scanner.toml` à côté des verrous npm livrés
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** les deux verrous npm figurent parmi les sources analysées et aucun avis n'est signalé sur `glob` 7.2.3

### Requirement: Une dérogation OSV mal formée est refusée à chaque pull request
Un gate statique SHALL refuser un `osv-scanner.toml` versionné qui est illisible, qui n'a dans son dossier aucun verrou que le gate sait lire, ou qui contient autre chose que des entrées `[[IgnoredVulns]]` ayant chacune un avis non répété, une raison et une date d'échéance. Le refus SHALL nommer le fichier et l'entrée. Le gate SHALL NOT juger si l'échéance est proche ou passée.

#### Scenario: Dérogation incomplète ou trop large
- **GIVEN** une arborescence de test où une entrée n'a pas d'échéance, n'a pas de raison, répète un avis, ou prend la forme `[[PackageOverrides]]`
- **WHEN** `python scripts/quality/test_check_osv_waivers.py` est exécuté
- **THEN** chaque cas constate un refus, code 1, qui nomme le fichier et l'entrée

#### Scenario: Fichier illisible ou sans verrou
- **GIVEN** un `osv-scanner.toml` qui n'est pas du TOML, ou placé dans un dossier sans verrou npm ni verrou Gradle
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate un refus qui nomme le fichier

#### Scenario: Échéance passée sur une pull request
- **GIVEN** une dérogation bien formée dont l'échéance est passée
- **WHEN** le même auto-test lance le gate sans le mode veille
- **THEN** le gate réussit et n'interroge aucun service

#### Scenario: Dépôt conforme
- **GIVEN** le dépôt réel
- **WHEN** `python scripts/quality/check-osv-waivers.py` est exécuté
- **THEN** il réussit et affiche le nombre de fichiers et de dérogations lus

### Requirement: La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile
La veille hebdomadaire SHALL échouer quand une dérogation d'un `osv-scanner.toml` arrive à échéance dans 21 jours ou moins, échoit à plus de 180 jours, ou quand OSV ne rend plus son avis pour aucune version des verrous de son dossier. Sa sortie SHALL nommer le fichier, l'avis et la cause. Un service injoignable SHALL être un échec distinct d'une alerte, jamais lu comme « avis disparu ». Aucune de ces dates SHALL NOT faire échouer une pull request.

#### Scenario: Échéance à la borne
- **GIVEN** une dérogation dont l'avis est toujours rendu et dont l'échéance est dans exactement 21 jours
- **WHEN** `python scripts/quality/test_check_osv_waivers.py` lance la veille avec des réponses simulées
- **THEN** la veille échoue avec le code 1 et nomme le fichier, l'avis et la date

#### Scenario: Échéance au-delà de la borne
- **GIVEN** la même dérogation, dont l'échéance est dans 22 jours
- **WHEN** le même auto-test est exécuté
- **THEN** la veille réussit et liste la dérogation avec sa date

#### Scenario: Avis qui ne vise plus rien
- **GIVEN** des réponses simulées où l'avis n'est rendu pour aucune version des verrous du dossier, mais l'est pour un verrou d'un autre dossier
- **WHEN** le même auto-test est exécuté
- **THEN** la veille échoue avec le code 1 et dit de retirer la dérogation

#### Scenario: Service injoignable
- **GIVEN** une interrogation qui échoue
- **WHEN** le même auto-test est exécuté
- **THEN** la veille se termine avec le code 2, dit qu'aucun verdict n'est rendu sur l'utilité des dérogations, affiche celles dont l'échéance est proche ou à plus de 180 jours et ne demande d'en retirer aucune

#### Scenario: Échéance à 180 jours
- **GIVEN** une dérogation dont l'avis est toujours rendu et dont l'échéance est dans exactement 180 jours
- **WHEN** le même auto-test est exécuté
- **THEN** la veille réussit

#### Scenario: Échéance au-delà de 180 jours
- **GIVEN** la même dérogation, dont l'échéance est dans 181 jours
- **WHEN** le même auto-test lance la veille, puis le gate sans le mode veille
- **THEN** la veille échoue avec le code 1 en nommant le fichier, l'avis et la date
- **AND** le gate sans le mode veille réussit sans interroger aucun service

### Requirement: Les dépendances Maven résolues sont analysées à chaque pull request
Sur chaque pull request, le job `verify` SHALL écrire l'inventaire CycloneDX des dépendances résolues par Maven,
portée de test comprise, et le faire analyser par OSV-Scanner : un avis SHALL faire échouer le job. Un inventaire
absent, illisible ou sans composant tiers versionné SHALL le faire échouer avant l'analyse. Un workflow qui omet ces
étapes SHALL être refusé.

#### Scenario: Dépendance transitive vulnérable
- **GIVEN** un module dont une dépendance transitive porte un avis
- **WHEN** le job `verify` analyse l'inventaire
- **THEN** le job échoue

#### Scenario: Inventaire sans rien à juger
- **GIVEN** un inventaire absent, illisible ou réduit aux modules `com.minos`
- **WHEN** le garde de l'inventaire s'exécute
- **THEN** il échoue

#### Scenario: Workflow sans l'analyse
- **GIVEN** un workflow auquel manque l'écriture, le garde ou l'analyse de l'inventaire
- **WHEN** `check-ci-wiring.py` s'exécute
- **THEN** il échoue et nomme la partie manquante

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [audit-qualite-code](../../../docs/architecture/diagrams/capacites/audit-qualite-code.md)
