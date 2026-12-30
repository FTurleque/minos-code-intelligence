# Feuille de route — MINOS

Mise à jour : 30 décembre 2026 · Version publiée : 1.3.0 (10 novembre 2026) · En préparation : 1.4.0

## En bref

- **But** : comprendre un dépôt de code sur le poste, sans envoi à l'extérieur, et répondre à un développeur ou à son assistant IA.
- **Où on en est** : l'application est complète et publiée. Six étapes sur dix sont livrées, et les outils pour assistants IA attendent la version 1.4.0.
- **Prochaine étape** : fusionner la campagne d'audit en cours, puis publier la 1.4.0.
- **Ce qui bloque** : rien pour la campagne en cours ; la lecture du corps entier d'une déclaration attend un nouveau classement des résultats.

## Vue d'ensemble

| Étape | Ce qu'elle apporte | État | Avancement |
|---|---|---|---|
| 1. Comprendre un dépôt (C0 à M8) | Symboles, relations, recherche, architecture et impact d'un changement | Livré | |
| 2. S'en servir partout (M9 à M14) | Ligne de commande, MCP, Java, plusieurs dépôts, installation Windows | Livré | |
| 3. Gros projets et IntelliJ (M15 à M20) | Montée en charge, plugin, recherche par le sens | Livré | |
| 4. Production (M21 à M30) | Docker, installateur, PostgreSQL, code étranger confiné | Livré | |
| 5. Outils pour les assistants IA | Projets, source, fraîcheur et activité Git, lisibles par MCP | Livré | |
| 6. Corrections de l'audit de novembre | Défauts de sécurité, de tests et de documentation fermés | En cours | 119 / 150 |
| 7. Stockage et frontières du code | Un seul module de stockage, des couches nettes | En cours | 9 / 12 |
| 8. Explorer l'index dans un navigateur | Voir ce que la recherche par le sens a indexé, et sa carte 2D | En cours | |
| 9. Lire une déclaration entière | Chercher dans le corps d'une méthode, pas seulement dans son nom | Suspendue | 0 / 21 |
| 10. Dépôts Git au format SHA-256 | Refuser clairement un format que MINOS ne sait pas lire | Livré | |

L'avancement compte les constats fermés (étape 6), les tâches du plan (7) et du changement OpenSpec (9).

```mermaid
flowchart LR
    socle["Étapes 1 à 5<br/>Livrées"] --> audit["Étape 6 : corrections de l'audit<br/>En cours"]
    socle --> stockage["Étape 7 : stockage et frontières<br/>En cours"]
    socle --> explorateur["Étape 8 : explorer l'index<br/>En cours"]
    audit --> version["Version 1.4.0"]
    explorateur --> version
    classement["Nouveau classement des résultats"] --> etendue["Étape 9 : déclaration entière<br/>Suspendue"]
    socle --> git["Étape 10 : Git SHA-256<br/>Livrée"]
```

## Prochaines actions

| Ordre | Action | Qui | Étape |
|---|---|---|---|
| 1 | Fusionner la campagne d'audit en cours, avant le 14 janvier 2027 (deux dérogations de sécurité expirent le 15) | Propriétaire | 6 |
| 2 | Faire vérifier les 31 constats que la dernière vérification laisse ouverts | Assistant | 6 |
| 3 | Essayer l'installation sans réseau, l'explorateur dans un navigateur et sur un index réel, et son service Docker | Propriétaire | 8 |
| 4 | Relever les derniers essais automatiques du stockage, après la fusion | Assistant | 7 |
| 5 | Écrire le brouillon du corpus annoté, puis le relire : préalable au nouveau classement des résultats | Assistant, puis propriétaire | 9 |
| 6 | Préparer la version 1.4.0 et ses notes | Assistant | 6 et 8 |

## Étapes en détail

Les étapes livrées sont repliées : un clic sur leur titre les ouvre.

<details>
<summary><strong>1. Comprendre un dépôt (C0 à M8) — Livré</strong></summary>

**Pourquoi** : répondre à « où est-ce utilisé ? » et « que casse ce changement ? » avec des preuves.

- Découverte du projet et indexation complète ou incrémentale.
- Symboles, appels, implémentations et dépendances, avec leur emplacement.
- Recherche, vue d'architecture et impact d'un changement.
- Une capacité absente est annoncée comme absente, jamais devinée.

**Détail** : [guide des commandes](../../user/cli.md), [graphe d'architecture](../../user/architecture-graph.md).

</details>

<details>
<summary><strong>2. S'en servir partout (M9 à M14) — Livré</strong></summary>

**Pourquoi** : offrir les mêmes réponses au terminal, à l'assistant et aux autres applications.

- Ligne de commande, serveur MCP en lecture seule et API Java.
- Plusieurs dépôts, faits Git et export vers NEXUS.
- Installation Windows sans droits d'administrateur.

**Détail** : [MCP](../../user/mcp.md), [API Java](../../user/java-api.md), [NEXUS](../../user/nexus.md).

</details>

<details>
<summary><strong>3. Gros projets et IntelliJ (M15 à M20) — Livré</strong></summary>

**Pourquoi** : tenir sur de vrais projets et rester dans l'éditeur.

- Moteur découpé en modules et mesuré sur de gros volumes.
- Plusieurs langages, par des indexeurs vérifiés avant exécution.
- Plugin IntelliJ.
- Recherche qui combine les mots et le sens, avec un modèle local en option.

**Limite connue** : sous Windows, un projet Java s'indexe en passant par WSL.

**Détail** : [langages](../../user/polyglot-providers.md), [plugin](../../user/intellij-plugin.md).

</details>

<details>
<summary><strong>4. Production (M21 à M30) — Livré</strong></summary>

**Pourquoi** : installer MINOS durablement, sans confiance aveugle dans le code analysé.

- Image Docker autonome et installateur avancé.
- PostgreSQL et Ollama en option.
- Indexeurs confinés sous Windows et sous Linux, sans accès au réseau.

**Limite connue** : le code étranger exécuté à distance est refusé par décision (SEC-0070) ; un quota d'écriture imposé par le système ne suffirait pas à l'autoriser.

**Repères contrôlés par la CI** (détail dans l'[état du projet](STATUS.md)) :

- C0 → M30 : terminé. Release 1.0.1 publiée, commit `f762025d66e33c40324c811079f1527d122f90f9`, 10 assets, [page de la version](https://github.com/FTurleque/minos-code-intelligence/releases/tag/v1.0.1).
- Durcissements intégrés : #113, #117, confinement #98, PR #227 intégrée, plugin contrôlé par Plugin Verifier.
- Post-228 — invariants statiques ciblés : #228, candidat `1a551ff72f95db4e14e8a9597d897491b9c1589a`, fusion `a042e97ac5e3e2ab7207fa603d85563ea1f71712`.
- Docker release et upgrade réel : essai entre deux commits/JAR distincts, depuis la réconciliation du 28 août 2026 ; ascendance de `main` exigée.

**Détail** : [Docker](../../user/docker-runtime.md), [installation](../../user/production-installation.md).

</details>

<details>
<summary><strong>5. Outils pour les assistants IA — Livré</strong></summary>

**Pourquoi** : un assistant devait connaître un identifiant interne avant de pouvoir poser une question.

- Lister les projets, lire des lignes de source et savoir si l'index est à jour, par MCP.
- Désigner un symbole par son nom complet.
- Impact d'un lot de fichiers, règles d'architecture et zones souvent modifiées.
- Recherche qui reconnaît les mots d'un nom composé, sans doublons dans le contexte.

**Limite connue** : livré sur `main`, pas encore dans une version publiée. La première recherche est plus lente, ce que le propriétaire a accepté.

**Détail** : [MCP](../../user/mcp.md), [campagne](../sprints/campaigns/AUDIT-S23-S29.json).

</details>

### 6. Corrections de l'audit de novembre — En cours

**Pourquoi** : fermer les défauts relevés, avec une preuve pour chacun.

**Fait**

- 119 des 150 constats sont fermés, d'après la vérification du 27 décembre 2026.
- Deux des 31 constats restants sont traités sur `main`, et les 29 autres par la campagne en cours.

**Reste**

- [ ] Fusionner la campagne en cours
- [ ] Faire confirmer ou fermer ces 31 constats par une nouvelle vérification

**Terminée quand** : une vérification de l'audit ne laisse aucun constat ouvert.

**Dépend de** : la fusion de la campagne en cours.

**Détail** : [suivi de l'audit](../audits/2026-11-15/SUIVI.md).

### 7. Stockage et frontières du code — En cours

**Pourquoi** : changer le stockage ou une surface sans toucher au reste.

**Fait**

- Un seul module de stockage, avec un format commun aux deux bases.
- Lecture par un contrat neutre et indexation déplacée hors de la ligne de commande.
- Adaptateurs construits en un seul endroit.
- Frontières des entrées-sorties et de la bibliothèque Git gardées par un contrôle automatique (SH-08, SH-11).
- Carte de départ (SH-01) close sans document séparé : la fusion des modules l'a absorbée.

**Reste**

- [ ] Relever un essai du plugin IntelliJ ; les autres façades sont prouvées (SH-09)
- [ ] Confirmer sous Linux que MINOS s'ouvre depuis une application Java hôte, déjà prouvé sous Windows (SH-10)
- [ ] Relever l'essai complet de la campagne sur les deux systèmes (SH-12)

**Terminée quand** : les douze tâches sont faites ou closes par décision, chacune avec sa preuve.

**Dépend de** : la fusion de la campagne qui porte ces derniers changements.

**Détail** : [plan](../roadmap/storage-hexagonal-2026-10/README.md), [tâches](../roadmap/storage-hexagonal-2026-10/TASKS.md), [preuves](../roadmap/storage-hexagonal-2026-10/VALIDATION.md).

### 8. Explorer l'index dans un navigateur — En cours

**Pourquoi** : voir ce que la recherche par le sens a réellement indexé.

**Fait**

- Explorateur local en lecture seule et carte 2D, parcourue sous Windows dans Chrome.
- pgAdmin en option pour la base PostgreSQL du runtime Docker.
- Banc de mesure écrit pour Windows et Linux, et capable de lire un index existant ; seul relevé des routes consigné par ce changement : réduit, sous Windows (mesures partielles antérieures : écarts E11 et E13 du dossier `exploration-semantique`) ; aucun relevé complet, aucun sous Linux, aucun sur un index réel.
- Outil de qualification du service Docker de l'explorateur, sur un index PostgreSQL.

**Reste**

- [ ] Parcours de l'explorateur par le propriétaire
- [ ] Parcours et mesures sous Linux, sur un index réel et sur PostgreSQL
- [ ] Qualification du service Docker de l'explorateur : exécution verte sous Linux, relevé sous Docker Desktop, puis décision du propriétaire

**Terminée quand** : les parcours et les mesures sont consignés sur les deux systèmes.

**Dépend de** : rien.

**Détail** : [plan](../roadmap/explorateur-vectoriel-2026-11/README.md), [décision](../../architecture/adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md).

### 9. Lire une déclaration entière — Suspendue

**Pourquoi** : la recherche ne voit presque jamais le corps d'une méthode, seulement les lignes de son nom.

**Fait**

- Changement spécifié, puis essayé au sprint 32 (27 décembre 2026).
- Mesure défavorable : avec l'index sémantique, les noms de types se retrouvent moins bien (0,790 contre 0,838).

**Reste**

- [ ] Reprendre après le nouveau classement des résultats, puis refaire la mesure (décision du 28 décembre 2026)
- [ ] Faire accepter la décision sur le nouveau format de données

**Terminée quand** : le corps d'une déclaration est trouvé sans dégrader la recherche des noms.

**Dépend de** : le nouveau classement des résultats (« Mieux classer les résultats »).

**Détail** : [changement](../../../openspec/changes/lire-l-etendue-d-une-declaration/proposal.md).

<details>
<summary><strong>10. Dépôts Git au format SHA-256 — Livré</strong></summary>

**Pourquoi** : Git accepte un second format d'identifiants, plus long, que MINOS ne sait pas lire (GIT-OID-01).

- Un dépôt SHA-256 est refusé par un message qui nomme son format, au lieu d'échouer obscurément ou de passer pour vide.
- Un commit distant au format SHA-256 est refusé avant tout accès au réseau.
- Les révisions d'un dépôt SHA-1 sont comparées à celles de Git par un test.

**Terminée quand** : un dépôt SHA-256 est refusé en nommant son format, et les révisions d'un dépôt SHA-1 sont celles de Git.

**Limite connue** : l'historique d'un dépôt SHA-256 n'est pas lu, parce que JGit, la bibliothèque Git de MINOS, ne sait pas le lire. Un test échouera le jour où une version de JGit le permettra : cette étape sera alors rouverte pour lire ce format. L'indexation d'un tel projet n'est pas touchée.

**Détail** : [lecture d'un dépôt Git](../../developer/multi-repo-git.md), [critères d'origine](../history/reconciliations/ROADMAP_2026-12-27.md).

</details>

## Décisions attendues

Aucune ne bloque une étape.

| N° | Décision du propriétaire | Ce qu'elle débloque | Sans réponse |
|---|---|---|---|
| 1 | Essayer le quota d'écriture sous un Ubuntu natif, ou fermer la question (DT-13) | La suite de l'étude | Rien ne change : le code étranger reste refusé |
| 2 | Rouvrir ou abandonner la mise à jour quand les fichiers changent | L'idée correspondante | L'index se met à jour à la demande |

## Risques

| Risque | Effet possible | Ce qui est prévu |
|---|---|---|
| Installateur Windows non signé (R-28) | Avertissement « éditeur inconnu » au premier lancement | Accepté jusqu'au 24 octobre 2027 |
| Pas de quota disque imposé par le système (R-11) | Un code hostile pourrait remplir le disque | Ce code est refusé ; le quota local est surveillé, sous Windows comme sous Linux |
| Lecture de fichiers moins stricte sous Windows (R-20) | Une substitution de fichier très rapide pourrait passer | Contrôles répétés, garantie forte revendiquée sous Linux seulement |
| Outils tiers téléchargés (R-10, R-13) | Une dépendance change sans prévenir | Empreintes vérifiées avant exécution |

## Hors périmètre

- Modifier le code analysé : MINOS lit, il n'écrit pas.
- Exposer une écriture par le serveur MCP.
- Exécuter du code étranger sans confinement complet.
- Dépendre d'un fournisseur d'IA ou d'un service en ligne.

## Livré

| Date | Résultat |
|---|---|
| 26 décembre 2026 | Outils pour les assistants IA et recherche améliorée, sur `main` |
| 10 novembre 2026 | Version 1.3.0 : Java 21, requêtes plus rapides, audit d'octobre corrigé |
| 31 août 2026 | Version 1.2.0 |
| 27 août 2026 | Version 1.1.0 |
| 9 août 2026 | Version 1.0.1 |
| 1er août 2026 | Version 1.0.0 |

## Améliorations envisagées

Ce qui marche déjà et pourrait marcher mieux. Rien n'est engagé ni daté.

| Amélioration | Ce qu'elle change | Condition de départ | Origine |
|---|---|---|---|
| Mieux classer les résultats | Tenir compte des mots rares et combiner les classements | Mesure préalable sur un corpus annoté | [Projet](../research/minos-evolution-2026-10/ROADMAP.md) |
| Contexte plus compact | Donner l'utile à l'assistant avec moins de texte | Après le classement | [Projet](../research/minos-evolution-2026-10/ROADMAP.md) |
| Mesurer la recherche dans les documents | Savoir si elle trouve la bonne page, et si le sens des mots l'aiderait | Corpus annoté de pages et de fichiers de configuration | [Projet](../../architecture/diagrams/capacites/recherche-semantique.md) |
| Recherche approchée des vecteurs | Garder des réponses rapides sur de très gros index | Lenteur mesurée (DT-06) | [Projet](../../architecture/risks/register.md) |
| Quota d'écriture par job, sous Linux seulement | Borner les écritures d'un indexeur par le noyau ; le code distant non fiable reste refusé | Essai concluant sur un Ubuntu 24.04 natif et besoin confirmé (DT-13) | [Étude](../research/QUOTA_DISQUE_PAR_JOB_LINUX.md) |
| Lire les dépôts Git au format SHA-256 | L'activité Git de ces dépôts, refusée aujourd'hui | Une version de JGit qui lit ce format (étape 10) | [Projet](../history/reconciliations/ROADMAP_2026-12-27.md) |
| Preuve d'installation hors ligne | Confirmer que l'indexeur TypeScript livré suffit sans réseau, sous Windows (scip-typescript seulement). Outil prêt, essai hors ligne à faire | Paquet Windows complet et réseau coupé par le propriétaire | [Projet](../../architecture/adr/BE-0091-providers-scip-polyglottes-livres-dans-le-paquet.md) |

## Idées de fonctionnalités

Ce que l'application ne fait pas encore. Une idée retenue devient une étape.

| Idée | Intérêt | Condition de départ | Origine |
|---|---|---|---|
| Mise à jour quand les fichiers changent | Un index à jour sans y penser | Mesurée le 30 décembre 2026, règle non tenue : une mise à jour est trop longue sous Windows, sur un poste chargé, et l'indexation n'a pas pu être mesurée sous WSL2. Le propriétaire peut rouvrir l'idée | [Mesure](../research/minos-evolution-2026-10/MESURE-ACTUALISATION-AUTOMATIQUE.md) |
| Mesurer la liste réduite d'outils MCP | Savoir si `minos mcp --tools core` aide un assistant ; rien n'est recommandé d'ici là | Budget de modèle pour la mesure U6-03, `NOT_RUN` | [Projet](../research/minos-evolution-2026-10/ROADMAP.md) |

**Origine** : « Projet » vient d'un document du dépôt ; « Proposition » est une suggestion de l'assistant, que le propriétaire n'a pas encore examinée.

Le détail par jalon est conservé dans la [réconciliation du 27 décembre 2026](../history/reconciliations/ROADMAP_2026-12-27.md).
