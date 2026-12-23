---
id: SEC-0080
title: "Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou"
domain: security
rules: false
---

# Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou

> **Archivé le 2026-12-23** : Superseded by [BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (points 17 à 23), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-11-11
- **Remplacé par** : [BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md), points 17 à 23

## Context

Le projet amont ne livre pas le classpath de scip-java sous forme d'archive. MINOS le résout avec Coursier, un résolveur de dépendances épinglé au catalogue d'outils. Il compare ensuite chaque jar au verrou `scip-java-classpath.lock.json` (nom, taille, SHA-256) avant de garder quoi que ce soit ([BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) § 12).

Le verrou reflète la résolution amont : un avis de sécurité sur un jar transitif se corrige en montant scip-java. Que faire quand aucune version de scip-java n'embarque la correction ? Le cas d'origine est guava 33.6.0-jre (`GHSA-xxph-c9ww-hj94`), corrigé en 33.7.2-jre, alors que scip-java 0.13.2 est la dernière version publiée. Coursier sait forcer la version d'un module (`--force-version organisation:nom:version`).

Trois autres options sont écartées, étudiées dans le changement `forcer-guava-dans-le-classpath-de-scip-java` (2026-11-10) :

- **Remplacer un jar à la main dans le verrou** : aucune résolution ne prouve ce jar, et la somme n'est plus reproductible.
- **Attendre l'amont sous dérogation datée** : le risque reste ouvert sans échéance.
- **Retirer scip-java** : MINOS perd l'indexation Java.

## Decision

**Statut : acceptée (2026-11-11).** Origine : décision du propriétaire, changement OpenSpec `forcer-guava-dans-le-classpath-de-scip-java` (risque R-29, constat AUD-DEP-03).

1. Un avis sur une dépendance transitive du classpath de scip-java, qu'aucune version de scip-java ne corrige, peut se corriger par un **forçage nominatif** : la résolution Coursier impose la version du module touché.
2. Le forçage est **listé avec sa raison** dans le verrou, que le catalogue déclare. Chaque module a une entrée `forcedVersions` : `module` au format `organisation:nom`, `version`, `advisory`, `reason`. Le forçage n'est écrit nulle part ailleurs ; `embedded-tools.json` ne le duplique pas.
3. Le forçage est **vérifié par somme**. `scripts/release/build-embedded-tools.py --update-classpath-lock` régénère le verrou : il résout avec les versions forcées et recalcule la taille et le SHA-256 de chaque jar. L'installation sur le poste et la construction du paquet passent la même liste d'arguments : `fetch --classpath`, une option `--force-version` par entrée dans l'ordre du verrou, puis la coordonnée. Le verrou continue de refuser tout jar différent.
4. Le forçage est **prouvé par une indexation Java réelle** avant d'être accepté : l'indexation hors ligne d'un projet Maven sous le bac à sable Linux réussit, avec le classpath installé par `minos tools install scip-java`.
5. Un forçage vise un seul module, jamais scip-java lui-même. Les modules voisins suivent la résolution : un module sans avis n'est pas forcé pour garder son ancienne version.
6. Le forçage se retire à la première version de scip-java qui embarque la correction, par une montée de catalogue qualifiée.
7. Deux résolutions restent hors du verrou, donc sans forçage :
   - le repli de `scip-java-windows-runner.ps1` sans classpath installé, puisque scip-java est `BLOCKED` sous Windows natif ([SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) ;
   - le lanceur autonome de `docker/Dockerfile.mcp.release`, image qui n'exécute aucun provider.

Périmètre : classpath de scip-java, son verrou, son installation (`minos-provider-scip`) et sa construction (`scripts/release/`). Hors périmètre : les autres outils du catalogue et les deux résolutions du point 7.

## Do's and Don'ts

### Do

- Déclarer chaque forçage dans `forcedVersions` du verrou, avec l'avis corrigé et une raison non vide.
- Régénérer le verrou par `build-embedded-tools.py --update-classpath-lock` et relire son diff jar par jar.
- Construire la commande Coursier depuis le verrou, à l'installation comme à la construction.
- Prouver l'indexation Java réelle sous le bac à sable Linux avant d'accepter un forçage.

### Don't

- Ne pas remplacer ni ajouter un jar à la main dans le verrou.
- Ne pas forcer scip-java lui-même, ni un module sans avis.
- Ne pas garder un forçage quand une version de scip-java embarque la correction.
- Ne pas résoudre le classpath sans les versions forcées quand le verrou en déclare.

## Consequences

### Positive

- Un avis transitif se corrige sans attendre l'amont, avec la même vérification par somme que les autres jars.
- Le forçage et le contrôle lisent le même fichier : ils ne peuvent pas diverger.

### Negative

- Le verrou ne reflète plus la résolution amont pure : scip-java tourne avec une version de dépendance que son projet n'a pas qualifiée.
- Une installation existante ne se vérifie plus contre un verrou régénéré, et MINOS la réinstalle.

### Risks

- Une API de la dépendance forcée peut changer et casser scip-java. L'indexation réelle du point 4 le détecte avant l'acceptation. Le retour arrière retire l'entrée `forcedVersions` et régénère le verrou, ce qui rouvre l'avis.
- Les deux résolutions du point 7 se font sans forçage. Elles restent sans effet tant que Windows natif est `BLOCKED` et que l'image n'exécute aucun provider ; changer l'un ou l'autre impose de revoir ce point.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-tools-manifest.py` (job `invariants`, auto-test `scripts/quality/test_check_tools_manifest.py`) refuse une entrée forcée sans module `organisation:nom`, version, avis ou raison, un module forcé deux fois, un jar forcé absent du verrou et le forçage de scip-java lui-même.
- `ClasspathLock` (`minos-provider-scip`) refuse un verrou dont une entrée forcée est malformée, avant tout lancement de Coursier. `ClasspathLockTest` fige la commande avec `--force-version`.
- `scripts/release/test_build_embedded_tools.py` : arguments `--force-version`, régénération idempotente, refus d'un module forcé non résolu à sa version, verrou inchangé après un refus.
- Étape « Offline Maven index under the Linux sandbox (scip-java, designated repository) » du job `Verify (ubuntu-24.04)` (`.github/workflows/pr-ci.yml`) : indexation réelle.
- Aucune règle Archgate compagnon : le gate Python lit déjà le verrou.

### Manual Enforcement

- Le diff du verrou est relu jar par jar, et chaque jar qui change est justifié dans le changement qui le porte.

## References

- Changement OpenSpec : `openspec/changes/archive/2026-11-10-forcer-guava-dans-le-classpath-de-scip-java/` ; capacité `installation-des-providers`.
- Chaîne d'approvisionnement : [`supply-chain.md`](../../../developer/supply-chain.md) ; registre des risques : [`register.md`](../../../architecture/risks/register.md) (R-29).
- Mise en œuvre pour guava et preuve d'acceptation : [fiche SEC-0080](mise-en-oeuvre/SEC-0080.md).
- Décisions liées : [BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) § 12 (comparaison du classpath au verrou, complétée ici), [SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (Windows natif bloqué).
