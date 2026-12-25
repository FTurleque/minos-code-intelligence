---
id: DATA-0006
title: "Promouvoir les index fournisseur de manière atomique"
domain: data
rules: false
---

# Promouvoir les index fournisseur de manière atomique

## Context

MINOS construit ses connaissances à partir d'index produits par des fournisseurs externes, un par langage en général. Le résultat ingéré forme un **snapshot** du projet, et les requêtes lisent le snapshot **actif**.

Une indexation peut échouer après avoir écrit des fichiers intermédiaires. L'expérience A5 du 2026-07-22, avec `scip-java 0.13.1`, le montre. Un module Maven sain est compilé, le suivant échoue sur une dépendance absente, et deux morceaux d'index (des « shards » SCIP) restent lisibles. L'agrégation finale ne s'exécute pas et aucun `index.scip` n'est publié.

Ces morceaux ne valent pas un index final :

- leurs identifiants ne sont pas réécrits dans la forme finale du fournisseur ;
- les références d'un morceau à l'autre ne sont pas réconciliées ;
- des métadonnées ou des relations peuvent manquer.

Un projet peut aussi demander plusieurs indexeurs, par exemple Java et TypeScript. Un seul des deux peut échouer.

### Critères de décision

1. Une requête ne lit jamais un mélange silencieux de faits complets et partiels. Ce critère prime.
2. Un échec d'indexation n'interrompt pas les réponses.
3. La règle est la même pour tous les langages et tous les fournisseurs.

### Alternatives

- **Récupérer et agréger les fichiers intermédiaires d'un run échoué** (« best-effort ») — écarté : ces fichiers ne sont pas un index final, et les présenter comme sains tromperait les requêtes. Étudié à l'époque ([rapport A4/A5](../../project/history/milestones/m0/RAPPORT_SCIP_JAVA_A4_A5.md), 2026-07-22).
- **Promouvoir fournisseur par fournisseur** — écarté : l'échec d'un seul indexeur publierait un mélange « nouveau Java, ancien TypeScript ». Étudié à l'époque ([cycle de vie de l'indexation](../../project/history/milestones/m1/INDEXING_LIFECYCLE.md), 2026-07-23).

## Decision

**Statut : acceptée (2026-07-22).** Origine : jalon M0 (expérience A5), étendue au run projet complet par le jalon M1.

La promotion d'un résultat d'indexation vers le snapshot actif est **atomique**. Un nouveau snapshot n'est admissible à la promotion que si trois conditions sont réunies : le run du fournisseur a réussi, son artefact final est lisible, et l'ingestion par MINOS a réussi. Si une seule manque, le snapshot actif précédent est conservé.

Les journaux, les codes de phase et les fichiers intermédiaires d'un run échoué sont conservés séparément pour le diagnostic. Ils ne deviennent pas des faits résolus du snapshot actif.

### Invariants

1. Un échec ne réutilise jamais silencieusement un ancien fichier de sortie en le présentant comme le résultat du run courant.
2. Un index partiel ne remplace jamais un index valide.
3. La conservation des diagnostics ne change pas le statut d'échec du run.
4. La promotion ne dépend ni du langage ni du fournisseur.
5. Les types SCIP, les shards et les statuts propres à un indexeur n'apparaissent pas dans les contrats publics du domaine.

### Projet à plusieurs indexeurs

L'unité d'atomicité est le **run projet complet**. Tous les artefacts requis par le plan négocié appartiennent au même run :

```mermaid
flowchart LR
    plan[Sélections négociées complètes] --> run[Exécuter tous les indexeurs]
    run --> check[Valider tous les artefacts finaux]
    check --> stage[Ingérer un snapshot projet commun]
    stage --> promote[Promouvoir une seule fois]
    run & check & stage & promote -.->|un seul échec| keep[Snapshot actif précédent conservé]
```

Pendant un rafraîchissement, l'ancien snapshot peut rester disponible aux requêtes. Après un échec de rafraîchissement, l'état du projet peut être marqué `STALE`, tout en conservant explicitement cet ancien snapshot actif.

### Mode best-effort

MINOS n'implémente aucune récupération best-effort. Un tel mode exigerait une décision séparée et devrait exposer explicitement :

- son état incomplet ;
- les sources couvertes et absentes ;
- l'étape du fournisseur qui a été interrompue ;
- les identités non réconciliées ;
- une origine et des preuves distinctes ;
- l'interdiction d'être promu automatiquement comme snapshot sain.

Périmètre : cycle de vie de l'indexation et promotion des snapshots, pour tous les fournisseurs. Hors périmètre : format et persistance des snapshots ([DATA-0090](DATA-0090-port-de-connaissance-et-persistance-des-snapshots-etendue-des-declarations.md)), choix des indexeurs ([ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md)).

## Do's and Don'ts

### Do

- Vérifier le run, l'artefact final et l'ingestion avant toute promotion.
- Garder le snapshot actif précédent dès qu'une étape échoue.
- Ranger les journaux, codes de phase et fichiers intermédiaires d'un échec hors du snapshot actif.
- Promouvoir une seule fois le snapshot commun d'un run à plusieurs indexeurs.

### Don't

- Ne jamais remplacer un index valide par un index partiel.
- Ne pas présenter un ancien fichier de sortie comme le résultat du run courant.
- Ne pas promouvoir fournisseur par fournisseur.
- Ne pas implémenter de récupération best-effort sans décision séparée.

## Consequences

### Positive

- Les réponses restent stables pendant et après un échec d'indexation : le dernier snapshot valide continue de servir.
- Le comportement est identique pour Java, TypeScript et tout autre fournisseur.
- Le diagnostic d'un échec est conservé sans affecter les requêtes.

### Negative

- Les modifications récentes du code restent invisibles tant qu'un run complet ne réussit pas.
- Des faits intermédiaires peut-être utiles ne sont pas interrogeables par le chemin standard.
- Le stockage persistant doit distinguer un snapshot en préparation du snapshot actif.

### Risks

- Un projet dont un module ne compile jamais garde un snapshot ancien, ou aucun. L'état `STALE` le signale. Si ce cas devient courant, le mode best-effort est à étudier par une décision séparée.

### Réversibilité

Autoriser une promotion partielle ne demande aucune migration de données, mais supprime la garantie sur laquelle s'appuient toutes les surfaces de lecture. Il faudrait d'abord que chaque réponse sache dire qu'elle est incomplète, selon la liste du mode best-effort.

## Compliance and Enforcement

### Automated Enforcement

Tests de `minos-engine`, par `./mvnw -pl minos-engine -am test` :

- `IndexingLifecycleServiceTest.failedRefreshKeepsPreviousSnapshotAndMarksProjectStale` : un rafraîchissement échoué garde le snapshot précédent et marque le projet `STALE` ;
- `AbandonedIndexingLifecycleRecoveryTest.abandonedRefreshBecomesStaleWhenPreviousSnapshotRemainsActive` : même garantie pour un run abandonné ;
- `IndexingCommitRecoveryTest.metadataFailureAfterPromotionNeverRestoresPreviousSnapshot` : un échec des métadonnées après la promotion ne rétablit pas l'ancien snapshot.

### Manual Enforcement

- Aucune promotion partielle ou par fournisseur n'est introduite.
- Les diagnostics d'un échec restent hors du snapshot actif.

## References

- Vues : [indexation nominale](../diagrams/seq-indexation-nominale.md), [erreur d'un fournisseur](../diagrams/seq-erreur-provider.md) ; arc42, [section 6](../arc42/06-vue-execution.md) et [section 8](../arc42/08-concepts-transverses.md).
- Expérience et cycle de vie : [rapport A4/A5](../../project/history/milestones/m0/RAPPORT_SCIP_JAVA_A4_A5.md), [`INDEXING_LIFECYCLE.md`](../../project/history/milestones/m1/INDEXING_LIFECYCLE.md).
- Mise en œuvre : [fiche DATA-0006](../../project/history/adr/mise-en-oeuvre/DATA-0006.md).
