# chaine-de-livraison Specification

## Purpose
Définit ce que les livrables de MINOS doivent porter pour les composants tiers qu'ils redistribuent : le jar ombré conserve la notice de chaque dépendance et un texte de licence par dépendance, sans suppression ni écrasement, et les images Docker livrent ces mêmes fichiers, extraits du jar. Les outils non Maven de l'image sont hors de cette capacité.

## Requirements

### Requirement: Le jar ombré conserve la notice de chaque dépendance redistribuée
Le jar ombré SHALL contenir un `META-INF/NOTICE` qui agrège le contenu des fichiers de notice de toutes les dépendances qu'il embarque. Aucune notice SHALL NOT être écrasée par une autre. Le fichier SHALL NOT contenir d'en-tête qui attribue MINOS à un tiers.

#### Scenario: Notices de deux dépendances homonymes
- **GIVEN** le jar ombré produit par `./mvnw -B -ntp -pl minos-app -am verify`
- **WHEN** le test d'intégration lit `META-INF/NOTICE`
- **THEN** le fichier contient le texte de notice de chaque dépendance qui en fournit une, dont les deux lignes de Jackson

#### Scenario: En-tête d'attribution absent
- **GIVEN** le même jar
- **WHEN** le test recherche un en-tête « developed at The Apache Software Foundation » en tête de `META-INF/NOTICE`
- **THEN** il n'en trouve pas

#### Scenario: Dépendance ajoutée sans notice conservée
- **GIVEN** une dépendance d'exécution Apache-2.0 qui fournit un fichier de notice
- **WHEN** elle est ajoutée au jar et le test d'intégration est rejoué
- **THEN** le test échoue si son texte de notice est absent du jar

### Requirement: Les textes de licence des dépendances ne sont ni supprimés ni écrasés
L'ombrage SHALL NOT retirer les fichiers de licence des dépendances. Quand plusieurs dépendances fournissent un fichier de licence de même nom, le jar SHALL conserver chacun sous un chemin qui identifie la dépendance.

#### Scenario: Licences présentes
- **GIVEN** le jar ombré
- **WHEN** le test d'intégration énumère les fichiers de licence
- **THEN** il en trouve au moins un par dépendance qui en fournit un, chacun non vide

### Requirement: Les images Docker livrent les notices et licences du jar
Chaque image Docker qui embarque le jar SHALL contenir les notices et licences du jar dans un répertoire documenté, lisible sans exécuter MINOS. La construction SHALL échouer si l'extraction ne produit aucun fichier.

#### Scenario: Notices présentes dans l'image
- **GIVEN** l'image de release construite par la qualification
- **WHEN** le répertoire des licences est listé dans le conteneur
- **THEN** il contient un fichier de notices non vide, identique à celui du jar

#### Scenario: Extraction vide
- **GIVEN** une construction dont le jar ne contient pas de notice
- **WHEN** l'étape d'extraction s'exécute
- **THEN** la construction échoue

### Requirement: Le jar distribué est reproductible à partir du commit
Deux constructions du jar ombré à partir du même commit, sur la même plateforme et dans des répertoires de travail propres, SHALL produire des fichiers de même SHA-256. L'horodatage des archives SHALL dériver du commit et non de l'heure de construction. Les scripts qui construisent un livrable SHALL transmettre cette date.

#### Scenario: Double construction
- **GIVEN** deux copies propres du dépôt au même commit, sur la même plateforme
- **WHEN** le jar ombré est construit dans chacune puis comparé par le contrôle de reproductibilité
- **THEN** les deux SHA-256 sont égaux

#### Scenario: Écart détecté
- **GIVEN** deux archives dont une entrée diffère
- **WHEN** le contrôle de reproductibilité les compare
- **THEN** il échoue et nomme les entrées qui diffèrent

#### Scenario: Horodatage des entrées
- **GIVEN** le jar ombré construit par le script de distribution
- **WHEN** les dates de ses entrées sont lues
- **THEN** elles sont égales à la date du commit, pas à celle de la construction

#### Scenario: Construction sans dépôt Git
- **GIVEN** une archive source sans métadonnées Git
- **WHEN** le jar est construit
- **THEN** la construction réussit avec l'horodatage par défaut fixe du POM

### Requirement: Tout plugin de build a une version déclarée
Le POM racine SHALL déclarer une version pour chaque plugin Maven utilisé par le reactor, plugins du cycle par défaut compris. Maven Enforcer SHALL échouer quand un plugin est résolu sans version déclarée.

#### Scenario: Plugin sans version
- **GIVEN** une copie du dépôt où la version d'un plugin du cycle par défaut est retirée de la gestion des plugins
- **WHEN** `./mvnw -B -ntp -N validate` est exécuté sur cette copie
- **THEN** Maven Enforcer échoue en nommant le plugin

#### Scenario: Dépôt réel
- **GIVEN** le dépôt
- **WHEN** `./mvnw -B -ntp validate` est exécuté sur tout le reactor
- **THEN** la règle réussit pour les quatorze modules

### Requirement: Chaque artefact publié d'une release a une provenance attestée
Le workflow de release SHALL émettre une attestation de provenance pour chaque artefact qu'il publie, hors fichiers de somme `.sha256`, vérifiables contre l'artefact attesté. Les permissions nécessaires SHALL être limitées au job de publication. La documentation SHALL donner la commande qui vérifie un artefact téléchargé.

#### Scenario: Workflow de release sans attestation
- **GIVEN** une copie du dépôt où le job de publication ne contient pas l'étape d'attestation
- **WHEN** le gate des workflows est exécuté sur cette copie
- **THEN** il échoue en nommant le job

#### Scenario: Permissions hors du job de publication
- **GIVEN** une copie du dépôt où `id-token: write` est déclaré au niveau du workflow
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue

#### Scenario: Vérification d'un artefact publié
- **GIVEN** un installateur téléchargé depuis une release produite par le workflow
- **WHEN** `gh attestation verify` est exécuté sur ce fichier avec le dépôt
- **THEN** la vérification réussit et nomme le workflow de release et le commit

### Requirement: Une signature exigée ne peut pas être sautée et n'est jamais présumée
Quand la signature de la release est exigée, le workflow SHALL échouer si un exécutable publié n'a pas une signature Authenticode valide et horodatée, ou si ce contrôle ne peut pas être fait. Quand elle ne l'est pas, le manifeste de release SHALL indiquer que les artefacts ne sont pas signés.

#### Scenario: Exigence active, exécutable non signé
- **GIVEN** la signature exigée et un installateur sans signature
- **WHEN** le contrôle de signature s'exécute
- **THEN** il échoue en nommant le fichier

#### Scenario: Exigence active, signature sans horodatage
- **GIVEN** la signature exigée et un exécutable signé sans horodatage
- **WHEN** le contrôle de signature s'exécute
- **THEN** il échoue

#### Scenario: Exigence active, mode de signature absent
- **GIVEN** la signature exigée et aucun mode de signature configuré
- **WHEN** le workflow de release démarre la construction
- **THEN** il échoue avant de publier quoi que ce soit

#### Scenario: Exigence absente
- **GIVEN** la signature non exigée
- **WHEN** la release est construite
- **THEN** le manifeste de release indique que les artefacts ne sont pas signés

### Requirement: Les sommes publiées portent sur les artefacts finals
Les sommes de contrôle et le manifeste de release SHALL être calculés après toute signature. La qualification SHALL recalculer la somme de chaque fichier publié et SHALL échouer si elle diffère de la somme publiée.

#### Scenario: Somme calculée avant signature
- **GIVEN** un artefact modifié après le calcul de sa somme
- **WHEN** la qualification compare les sommes
- **THEN** elle échoue en nommant l'artefact

#### Scenario: Artefacts finals
- **GIVEN** les artefacts d'un candidat de release
- **WHEN** la qualification recalcule leurs sommes
- **THEN** chacune égale la somme publiée

### Requirement: Une release publiée par le chemin nominal contient le plugin IntelliJ
Le workflow qui crée une release SHALL appeler explicitement la publication du plugin IntelliJ pour le même tag et le même commit, et SHALL échouer si l'archive du plugin ou sa somme de contrôle est absente de la release. La publication du plugin SHALL NOT dépendre d'un événement de release émis par le jeton du workflow.

#### Scenario: Workflow de release sans appel du plugin
- **GIVEN** une copie du dépôt où le workflow qui crée la release n'appelle pas le workflow de publication du plugin
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le workflow

#### Scenario: Publication du plugin déclenchée par le seul événement de release
- **GIVEN** une copie du dépôt où le workflow du plugin n'a que `release: published` pour déclencheur
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue

#### Scenario: Release nominale
- **GIVEN** une release créée par le workflow de release
- **WHEN** le workflow se termine
- **THEN** la release contient l'archive du plugin et sa somme, et le workflow est vert

#### Scenario: Plugin absent après publication
- **GIVEN** une release dont l'archive du plugin n'a pas été attachée
- **WHEN** le contrôle final du workflow de release s'exécute
- **THEN** le workflow échoue en nommant l'asset manquant

### Requirement: La publication du plugin se rejoue pour une release existante
Le workflow de publication du plugin SHALL pouvoir être lancé à la demande pour un tag existant. Il SHALL vérifier que le tag désigne le commit cible de la release et SHALL refuser un tag déplacé. Il SHALL NOT remplacer un asset déjà présent.

#### Scenario: Rejeu sur une release sans plugin
- **GIVEN** une release existante sans archive du plugin
- **WHEN** le workflow du plugin est lancé à la demande avec son tag
- **THEN** l'archive et sa somme sont attachées à cette release

#### Scenario: Tag déplacé
- **GIVEN** un tag qui ne désigne plus le commit cible de la release
- **WHEN** le workflow du plugin est lancé avec ce tag
- **THEN** il échoue avant toute construction

#### Scenario: Asset déjà présent
- **GIVEN** une release qui contient déjà l'archive du plugin
- **WHEN** le workflow du plugin est relancé pour le même tag
- **THEN** il échoue sans remplacer l'asset

### Requirement: Chaque release publiée a sa note de version
Chaque version publiée par un tag final `vX.Y.Z` (préversions exclues) SHALL avoir une note `docs/user/release-notes/X.Y.Z.md`, en français, qui ne décrit que ce que contient le tag. Le `README.md` SHALL renvoyer à la note de la dernière release publiée.

#### Scenario: Notes des releases publiées
- **WHEN** `git tag -l | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | while read t; do test -f "docs/user/release-notes/${t#v}.md" || echo "$t"; done` est exécutée
- **THEN** elle n'affiche rien
- **AND** sur une copie du dépôt sans `1.3.0.md`, elle affiche `v1.3.0`

#### Scenario: Lien du README vers la dernière release
- **WHEN** `t=$(git tag -l | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1); git grep -n "release-notes/${t#v}.md" README.md` est exécutée
- **THEN** la recherche rend au moins une ligne

### Requirement: Le README et le guide d'installation présentent la dernière release publiée
La dernière release est la version la plus haute des sections `## Release X.Y.Z` de `docs/project/governance/STATUS.md`. `README.md` et `docs/user/production-installation.md` SHALL nommer cette version, sa date et sa note, et SHALL NOT nommer une autre version publiée dans un titre ni sur une ligne contenant « dernière release ». `check-current-docs.py` SHALL échouer sinon, en nommant la page et la version, et si une release de `STATUS.md` est absente ou illisible.

#### Scenario: Page restée sur une release antérieure
- **GIVEN** l'auto-test du gate, avec un `README.md` puis un guide d'installation où la version, la date ou le lien vers la note de la dernière release est retiré
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la page et la version attendue

#### Scenario: Titre d'une autre version
- **GIVEN** le même auto-test, avec un titre « Installation Windows 1.0.1 » dans le `README.md`, puis « Release 1.0.1 — publiée » dans le guide
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Autre version annoncée comme dernière release
- **GIVEN** le même auto-test, où « La dernière release est la » puis « dernière release ( » du `README.md` sont suivis de 1.0.1, puis où le guide écrit « La dernière release est la 1.0.1 »
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Release de l'état du projet illisible
- **GIVEN** le même auto-test, avec un `STATUS.md` sans section `## Release X.Y.Z`, puis une section sans date de publication, puis un titre `## Release MINOS 1.4.0`
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant `STATUS.md`

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, où la 1.3.0 est la dernière release de `STATUS.md`
- **WHEN** `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check` sont exécutés
- **THEN** les deux réussissent

### Requirement: Les dates de release de la feuille de route et du README sont celles de l'état du projet
Pour chaque release qui a une section dans `docs/project/governance/STATUS.md`, le tableau « Livré » de `docs/project/governance/ROADMAP.md` et l'état courant du `README.md` SHALL porter une ligne et une seule, à la date de publication écrite dans cette section. `check-current-docs.py` SHALL échouer sinon, en nommant le document, la version et les deux dates. Une release sans section SHALL NOT être comparée.

#### Scenario: Date différente
- **GIVEN** l'auto-test du gate, avec une feuille de route puis un `README.md` qui date la 1.2.0 du 30 août 2026, alors que `STATUS.md` écrit le 31 août 2026
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant le document, 1.2.0 et les deux dates

#### Scenario: Release absente ou en double
- **GIVEN** le même auto-test, avec une feuille de route sans ligne pour la 1.3.0, puis avec deux lignes
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Release sans section
- **GIVEN** le dépôt, où la 1.0.0 figure dans la feuille de route sans section dans `STATUS.md`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il réussit

### Requirement: Une commande de la documentation utilisateur ne fige aucune version publiée
Dans `README.md` et les pages de `docs/user/` hors `release-notes/`, une version `X.Y.Z` SHALL NOT être écrite après `-Version`, `-Drevision=` ou `$Version =`, ni dans un nom de livrable `minos-X.Y.Z` ou `MINOS-X.Y.Z`. Ces écritures portent `<version>`. Une version `-SNAPSHOT` SHALL être acceptée. `check-current-docs.py` SHALL échouer sinon, en nommant la page, la ligne et la version.

#### Scenario: Version figée
- **GIVEN** l'auto-test du gate, avec une page qui écrit `-Version 1.1.0`, `-Version '1.1.0'`, `-Drevision=1.1.0`, `$Version = '1.0.1'`, puis `MINOS-1.1.0-windows-x64-setup.exe`
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Ligne de développement
- **GIVEN** le dépôt, dont `docs/user/docker-runtime.md` écrit `-Version '1.4.0-SNAPSHOT'`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** cette ligne n'est pas refusée

#### Scenario: Note d'une version publiée
- **GIVEN** `docs/user/release-notes/1.3.0.md`, qui nomme les livrables de la 1.3.0
- **WHEN** le gate est exécuté
- **THEN** cette note n'est pas lue par la règle

### Requirement: Une commande ou un outil MCP ajouté depuis la dernière release est annoncé
Toute entrée du catalogue généré absente du catalogue au tag de la dernière release de `STATUS.md` SHALL être nommée, en code en ligne, dans `docs/user/release-notes/unreleased.md` ou dans la note d'une version plus haute que cette release. `product-facts.py --check` SHALL échouer sinon, en nommant l'entrée, et quand ce tag ou son catalogue ne se lit pas, en indiquant comment récupérer les tags. Une commande déjà livrée mais nouvelle au catalogue SHALL être dite telle.

#### Scenario: Ajout non annoncé
- **GIVEN** l'auto-test du générateur, avec un dépôt temporaire étiqueté, puis une commande `explorer serve` et un outil `minos_source` ajoutés au catalogue sans être nommés dans les notes
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** les deux entrées sont refusées par leur nom
- **AND** une entrée nommée seulement en prose, ou comme partie d'un nom plus long, reste refusée

#### Scenario: Note renommée avant le tag
- **GIVEN** le même auto-test, avec les ajouts nommés dans la note de la version suivante et un `unreleased.md` réduit à son en-tête
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est accepté
- **AND** les mêmes ajouts nommés seulement dans la note de la dernière release sont refusés

#### Scenario: Tag illisible
- **GIVEN** le même auto-test, avec un dépôt sans le tag de la dernière release, puis un tag sans catalogue
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, le premier avec la commande `git fetch --tags`

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, dont les notes nomment `minos explorer serve`
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté dans un clone qui porte `v1.3.0`
- **THEN** il se termine avec le code 0

### Requirement: Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles
Avant qu'une release soit étiquetée, les notes de sa version SHALL annoncer chaque comportement visible d'un utilisateur livré depuis la release précédente, avec ses limites de qualification et l'action de mise à jour s'il en faut une. Elles SHALL NOT présenter comme nouveau ce que la release précédente contenait déjà. La liste vient d'un rapprochement avec les changements archivés, consigné dans la conception du changement et repris dans sa pull request.

#### Scenario: Explorateur sémantique
- **GIVEN** l'explorateur livré après la 1.3.0, dont `docs/user/semantic-explorer.md` donne les limites
- **WHEN** un utilisateur lit les notes de la prochaine version
- **THEN** il y trouve `minos explorer serve`, la carte 2D et ce qui n'est pas qualifié

#### Scenario: Livraison déjà publiée
- **GIVEN** `AddProject`, présent dans l'arbre du tag `v1.3.0`
- **WHEN** le rapprochement est fait
- **THEN** les notes ne l'annoncent pas comme nouveau

#### Scenario: Commande ancienne, nouvelle au catalogue
- **GIVEN** `minos mcp`, exécutable en 1.3.0 mais absent de l'aide et du catalogue de ce tag
- **WHEN** l'aide et le catalogue la listent
- **THEN** les notes disent que `minos --help` liste désormais `minos mcp`, sans la présenter comme une fonction nouvelle

### Requirement: La qualification hors ligne conserve une preuve rattachée au paquet
Toute exécution de la qualification hors ligne menée à son terme SHALL écrire une preuve hors de son dossier jetable et la conserver après le nettoyage. La preuve SHALL porter le nom, la version et le SHA-256 du paquet, la date, la version du système, le verdict et chaque contrôle. Elle SHALL NOT contenir de chemin du poste ni de nom de compte. Une preuve impossible à écrire SHALL faire échouer la qualification.

#### Scenario: Succès sans option
- **GIVEN** un réseau injoignable et une exécution réussie sans demander de garder le dossier jetable
- **WHEN** le script se termine
- **THEN** le dossier jetable est supprimé, la preuve existe au chemin affiché, et son SHA-256 est celui du paquet

#### Scenario: Contrôle en échec
- **GIVEN** un réseau injoignable et une exécution où un contrôle échoue
- **WHEN** le script se termine
- **THEN** la preuve porte le verdict d'échec et le contrôle concerné, le dossier jetable est gardé et le code de sortie est 1

#### Scenario: Dossier jetable impossible à créer
- **GIVEN** un réseau injoignable et un dossier jetable qui ne peut pas être créé
- **WHEN** la qualification est lancée
- **THEN** la preuve porte le verdict d'échec et le code de sortie est 1

#### Scenario: Dossier jetable déjà présent
- **GIVEN** un chemin de dossier jetable qui existe déjà : dossier plein ou vide, fichier, jonction, ou dossier gardé par un essai précédent
- **WHEN** la qualification est lancée
- **THEN** elle est refusée avant la sonde du réseau, avec un code non nul, sans preuve, et le contenu de ce chemin est intact

#### Scenario: Deux exécutions du même paquet
- **GIVEN** une preuve déjà écrite pour ce paquet
- **WHEN** la qualification est exécutée de nouveau
- **THEN** une seconde preuve est écrite et la première est inchangée

#### Scenario: Preuve impossible à écrire
- **GIVEN** un dossier de preuves qui n'est pas inscriptible
- **WHEN** tous les contrôles réussissent
- **THEN** le script n'annonce pas de succès, garde le dossier jetable et sort en code 1

#### Scenario: Chemins retirés
- **GIVEN** un contrôle dont le détail cite le dossier jetable, le profil de l'utilisateur ou le dossier du paquet
- **WHEN** la preuve est écrite
- **THEN** ces chemins y sont remplacés par des étiquettes
- **AND** ce qui suit le profil, le dossier temporaire ou le dossier du paquet disparaît avec eux

### Requirement: Une répétition en ligne ne vaut jamais qualification hors ligne
Quand le réseau est joignable et que la répétition est autorisée, la preuve SHALL porter un verdict de répétition, distinct du succès, et le script SHALL sortir par un code distinct de celui d'une qualification réussie. Quand le réseau est joignable sans cette autorisation, le script SHALL s'arrêter avant toute installation, sans écrire de preuve.

#### Scenario: Répétition réussie
- **GIVEN** un réseau joignable et la répétition autorisée
- **WHEN** tous les autres contrôles réussissent
- **THEN** la preuve porte `REHEARSAL`, le code de sortie est 3 et le dossier jetable est supprimé, sauf demande de le garder

#### Scenario: Répétition en échec
- **GIVEN** un réseau joignable, la répétition autorisée et un autre contrôle en échec
- **WHEN** le script se termine
- **THEN** la preuve porte `REHEARSAL` et le contrôle en échec, le code de sortie est 1 et le dossier jetable est gardé

#### Scenario: Réseau revenu pendant l'essai
- **GIVEN** un réseau injoignable au lancement et joignable à la fin des contrôles
- **WHEN** le script se termine
- **THEN** la preuve porte le verdict d'échec et le contrôle du réseau, et le code de sortie est 1

#### Scenario: Réseau joignable sans autorisation
- **GIVEN** un réseau joignable et aucune autorisation de répéter
- **WHEN** le script est lancé
- **THEN** il annonce que la qualification n'a pas été faite, n'installe rien, n'écrit aucune preuve et sort en code 2

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [chaine-de-livraison](../../../docs/architecture/diagrams/capacites/chaine-de-livraison.md)
