---
id: DATA-0090
title: "Garder lisible tout snapshot publié, y persister l'étendue des déclarations, et borner sa taille et sa mémoire"
domain: data
rules: false
---

# Garder lisible tout snapshot publié, y persister l'étendue des déclarations, et borner sa taille et sa mémoire

## Context

MINOS garde ce qu'il sait d'un projet (symboles, occurrences, relations, preuves) dans un *snapshot*, un fichier binaire versionné. Un pointeur désigne le snapshot actif. Ce fichier est la source de vérité ; la *vue de requête* et ses index sont reconstruits en mémoire à partir de lui ([ARCH-0056](ARCH-0056-ports-de-lecture-des-snapshots.md)). Le stockage est local, sous Windows, Linux et macOS, dans des fichiers ou dans PostgreSQL. Aucun backend spécialisé ne peut donc être imposé sans validation opérationnelle.

Quatre problèmes se posent.

- **Durée de vie.** Un snapshot publié doit rester lisible par les versions suivantes de MINOS, et un fichier à moitié écrit ne doit jamais devenir actif.
- **Taille.** Les chaînes font 97 % d'un snapshot. Un projet Java d'environ 1 500 fichiers donne plus de 300 Mio.
- **Mémoire.** Une vue retient en tas 1,05 à 1,47 fois la taille de son fichier. Charger deux grosses vues en même temps peut finir en `OutOfMemoryError`, qui laisse le processus dans un état incertain. En Docker, chaque client MCP lance sa propre JVM dans le même conteneur, et le pilote PostgreSQL rapatrie une ligne entière en mémoire.
- **Étendue.** Le format V3 ne garde que la position du nom d'une déclaration, pas les lignes de son corps. Un document `CHUNK` de la recherche sémantique ne contient donc pas le code qu'il nomme. Des providers SCIP donnent pourtant cette étendue : 57 définitions sur 96 dans les fixtures TypeScript, décodées le 2026-12-25.

Les mesures datées sont dans la [fiche DATA-0085](../../project/history/adr/mise-en-oeuvre/DATA-0085.md) et dans [`indexing-and-storage.md`](../../developer/indexing-and-storage.md).

### Critères de décision

1. Aucun snapshot publié n'est perdu, altéré ou déclaré corrompu à tort. Ce critère prime.
2. Un manque de mémoire ou d'espace donne une erreur explicite, jamais un processus incertain.
3. Un snapshot V3 ou V4 que MINOS accepte d'écrire n'est pas refusé par le cache configuré à cause de sa seule taille.
4. Le port de connaissance ne dépend d'aucun backend.
5. Chaque plafond repose sur une mesure, et la valeur prudente s'applique sans mesure.

### Alternatives

Format et représentation en mémoire, étudiés en septembre et octobre 2026 ([ADR 0046](../../project/history/adr/0046-format-de-snapshot-v3-chaines-utf8.md), [ADR 0047](../../project/history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md)) :

| Critère | V2 (UTF-16), sans dédoublonnage | V3 et chaînes dédoublonnées (retenu) | Option B : nouveau format, table de chaînes | Option C : snapshot paginé ou mappé |
|---|---|---|---|---|
| Taille du fichier | 1,8 fois V3 | référence | environ 0,35 fois V3 | non chiffrée |
| Tas d'une vue relue, rapporté au fichier V3 | 2,5 fois | 1,14 fois sur ce dépôt | inchangé | le tas ne porte plus le snapshot |
| Coût | situation de départ | une table par lecture | nouveau format persisté | refonte des consommateurs du snapshot, nouveau format persisté |

V2 double la taille de textes presque tous en ASCII. B réduit le disque, pas le tas ; C est une refonte. Tous deux restent conditionnels (point 10).

Étendue d'une déclaration (points 6, 7 et 20), analyse du 2026-12-25 :

- **Format V4, étendue facultative sur le symbole (retenu)** : une version neuve rend explicite le refus d'une version antérieure de MINOS.
- **Champ ajouté au format V3** : écarté. Une version antérieure lirait mal un fichier qui se dit V3.
- **Étendue dans chaque occurrence** : écartée. Chaque occurrence grossirait pour une donnée propre aux définitions.
- **Relecture de l'index SCIP** : écartée. L'index n'est pas gardé avec le snapshot, seule source de vérité.

Autres options, toutes écartées entre le 2026-11-07 et le 2026-11-17 :

- **Plafond de persistance (point 12)** : 256 Mio refuse deux projets réels ; 512 Mio et 1 Gio obligeraient à relever le cache sans besoin mesuré.
- **Admission (point 15)** : limiter le nombre de chargements ignore leur taille ; deux enveloppes séparées autoriseraient le double de mémoire.
- **Lecture PostgreSQL (point 16)** : rapatrier par tranches décompresserait la valeur à chaque tranche, ou demanderait de migrer la colonne.
- **Tas Docker (point 17)** : à 50 % de la limite mémoire, une seule JVM chargée tient dans le conteneur, au lieu de deux.
- **Vue au-dessus du plafond (point 18)** : suivre sa libération par le ramasse-miettes rendrait le budget imprévisible ; la refuser rendrait illisibles des snapshots V1 et V2 ; relever le plafond au budget laisserait une grande JVM retenir la moitié de son tas.
- **Caches applicatifs (point 19)** : les loger dans le budget des vues les viderait à chaque chargement ; réduire ce budget à 40 % refuserait des snapshots V3 admis aujourd'hui.

Glean, étudié en juillet 2026 comme backend avancé optionnel, est sans suite. Seule la frontière du point 1 en est retenue ([ADR 0003](../../project/history/adr/0003-glean-behind-code-knowledge-store.md)).

## Decision

**Statut : acceptée (2026-12-25).** Origine : décision du propriétaire, proposée par le change OpenSpec `lire-l-etendue-d-une-declaration`. Elle reprend les 19 points de DATA-0085 et change les points 3, 4, 6 à 8, 10, 13 et 14 pour le format V4 ; le point 20 est nouveau.

Les points 1 à 20 sont cités par le code et la documentation : ils gardent leur numéro.

### Port de connaissance

1. **Frontière.** `CodeKnowledgeStore` est une frontière architecturale, définie par les cas d'usage de MINOS et non par l'API d'un backend. Aucun type de backend ne la traverse : ni type Glean, ni prédicat Angle, ni identifiant de fait, ni type Thrift.
2. **Backend par défaut.** C'est un backend MINOS léger. `InMemoryCodeKnowledgeStore` sert aux tests. Le convertisseur SQLite expérimental de la CLI SCIP peut servir à inspecter ou à comparer. Il ne devient pas une dépendance de production sans étude supplémentaire.

### Persistance des snapshots

3. **Responsabilités.** `FileSymbolSnapshotStore` reste la façade de compatibilité locale. Ses responsabilités vivent dans des composants explicites de `minos-storage` : `SnapshotRepository`, `ActiveSnapshotRepository`, `SnapshotIntegrityService`, `SnapshotRetentionService` et `SnapshotCodec` (codecs V1, V2, V3, V4). `SnapshotDescriptor` porte les métadonnées persistées par le pointeur actif. `minos-storage` est propriétaire du format binaire local, qui ne fuit ni vers le domaine, ni vers le moteur, ni vers l'API, ni vers les transports.
4. **Compatibilité disque.** Sont invariants :
   - le nombre magique du snapshot, `0x4D4E5359` ;
   - le fichier `active.pointer` et son nombre magique, `0x4D4E4150` ;
   - les extensions `.symbols` et `.knowledge` ;
   - `logicalIdHash` et le schéma de nom `snapshot-<logicalIdHash>-<sha256 du contenu><extension>` ;
   - la somme de contrôle SHA-256 des octets publiés, portée par le pointeur ou par la ligne PostgreSQL ;
   - l'ordre déterministe des symboles, occurrences, relations, références de provider et preuves ;
   - les limites défensives de lecture ;
   - les erreurs explicites quand la somme de contrôle, la version, le projet, le `snapshotId` ou la cardinalité sont incohérents.

   Un snapshot V1 chargé comme connaissance complète reçoit des occurrences et des relations vides. Un symbole lu dans un snapshot V1, V2 ou V3 n'a pas d'étendue.
5. **Atomicité.** Le fichier snapshot est publié **avant** la promotion du pointeur actif. Le déplacement est atomique quand le système de fichiers le permet, avec repli `REPLACE_EXISTING` sinon. Le pointeur est écrit dans un fichier temporaire distinct, puis remplacé. Un fichier snapshot partiellement écrit n'est jamais promu.
6. **Formats V3 et V4.** V3 garde la mise en page de V2. Seules changent la version (3) et la forme des chaînes : une longueur en octets sur 32 bits (`-1` pour `null`), puis les octets UTF-8.
   - L'écrivain refuse une chaîne qui contient un *surrogate* isolé, une moitié de caractère UTF-16 sans forme UTF-8 exacte, au lieu de l'altérer.
   - Le décodeur est strict (`CodingErrorAction.REPORT`) : toute séquence mal formée est une erreur.
   - Chaque longueur est bornée en octets avant lecture, à 3 × 8 Mi par chaîne. Les octets sont lus par `readNBytes`, sans allouer d'avance la longueur déclarée.
   - Les plafonds par nombre d'entités sont ceux de V2.
   - V4 est V3, plus, pour chaque symbole, un indicateur de présence et, s'il est posé, les quatre entiers de l'étendue (lignes et colonnes de début et de fin). Le fichier et l'encodage de position sont ceux de l'emplacement du symbole. Les règles de chaînes de V3 valent pour V4.
7. **Écriture : V4, sinon V2, jamais de refus ni de substitution.** `KnowledgeSnapshotCodecs.select` est la règle commune au magasin fichier et à PostgreSQL.
   - Un nouveau snapshot de connaissance s'écrit en V4, ou entièrement en V2 si une de ses chaînes contient un surrogate isolé. Un snapshot écrit en V2 perd les étendues, jamais une chaîne.
   - La publication historique « symboles seuls », sans appelant de production, écrit en V1.
   - Le format et la taille encodée exacte sont établis avant toute écriture. Un snapshot au-dessus du plafond du point 12 est refusé sans rien écrire.
   - `CodeKnowledgeSnapshotBinaryCodec`, pont public vers le format V2 canonique, reste en V2.
8. **Lecture : tout format jamais écrit reste lisible.**
   - Magasin fichier : le pointeur actif désigne le format du snapshot (1 à 4). Un pointeur V1 ou V2 garde exactement ses octets.
   - PostgreSQL : la charge utile se décrit par son en-tête, sans nouvelle colonne, et le descripteur de la vue porte la version réelle.
   - Réimport sous le même identifiant : le même contenu en d'autres octets n'est pas un conflit. PostgreSQL décode les deux charges utiles et conserve l'existante si le contenu est identique. Un contenu différent reste un conflit d'identité.
   - Un snapshot V2 ou V3 existant n'est jamais déclaré corrompu, ni réécrit par une lecture. Toute évolution de codec garde une erreur explicite pour les versions non prises en charge.
9. **Décodage.** Les chaînes sont dédoublonnées au décodage, dans tous les formats, par une table locale à chaque passe et jetée avec elle. Aucun format persisté ne change et le modèle décodé reste égal. La lecture est authentifiée en un parcours : rien de décodé n'est publié si l'empreinte diffère.
10. **Évolution du format.** L'option B n'est envisagée que si la taille sur disque ou le temps de lecture restent un problème après le dédoublonnage, pour des tailles de projet cibles à fixer. L'option C n'est envisagée que si le tas d'un projet cible dépasse encore le budget mémoire accepté ; un inventaire des consommateurs de `CodeKnowledgeSnapshot` la précède.
    - Le passage d'une étape à la suivante se fonde sur une mesure du corpus réel par le banc `benchmarks/scalability/`, jamais sur une estimation.
    - B et C créent un format persisté et suivent les points 4 à 8, jeux d'essai de la base et références de test qui listent des noms de fichiers compris.
    - V4 répond à un besoin fonctionnel, pas à la taille : son coût se mesure au même banc (point 13).
11. **Rétention : mécanisme séparé de la politique.** `SnapshotRetentionService` liste les snapshots et ne supprime que des fichiers explicitement désignés comme historiques. Il refuse de supprimer le fichier actif fourni par l'appelant. Cette décision n'adopte aucune politique automatique de nombre maximal, d'âge, de compaction ou de quota ; ces seuils restent gouvernés par les mesures du jalon M16 (voir « Écarts constatés »).

### Plafonds de taille et de mémoire

Les valeurs de production :

| Grandeur | Valeur | Point |
|---|---|---|
| Snapshot encodé, en écriture et en lecture | 400 Mio (419 430 400 octets) | 12 |
| Amplification d'un snapshot V3 | 125 %, mesurée | 13 |
| Amplification d'un snapshot V4 | 125 %, à confirmer par la mesure du point 13 | 13 |
| Amplification d'un snapshot V1 ou V2 | 200 %, prudente, non mesurée | 13 |
| Plafond configuré du cache de vues | 512 Mio | 14 |
| Budget de mémoire des vues | 50 % du tas maximal, réglable de 10 à 80 % | 15 |
| Attente d'admission | 30 s au plus | 15 |
| Amplification du rapatriement PostgreSQL | 310 % | 16 |
| Tentatives de résolution PostgreSQL | 4 | 16 |
| Tas d'une JVM du plan de requête Docker | 35 % de la limite mémoire (3 Gio par défaut) | 17 |
| Zone de travail PostgreSQL | `384m`, pour 2 JVM | 17 |

12. **Plafond de persistance.** Il vaut pour le magasin fichier comme pour PostgreSQL, et borne l'écriture **et la lecture**. L'écriture est refusée avant tout octet écrit. Les messages ne donnent que des tailles, sans chemin. Rabaisser le plafond rend illisible un snapshot publié au-dessus de la nouvelle valeur, et suppose de réindexer.
13. **Poids estimé d'une vue.** C'est ce qu'un cache compte pour une vue. Il vaut le plus grand de deux termes, plus l'index des arêtes entrantes :
    - la somme des comptes : 64 Kio de base par vue, plus 1 024 octets par symbole, 640 par occurrence, 1 024 par relation ;
    - la taille persistée multipliée par l'amplification du format du snapshot lu.

    L'amplification de V4 se mesure au banc `benchmarks/scalability/` avant la livraison du format. Si une vue V4 retient plus de 1,25 fois son fichier, la valeur mesurée remplace 125 % et l'invariant du point 14 est revérifié ; s'il ne tient plus, le format n'est pas livré.

    Le poids estimé reste supérieur ou égal au tas retenu. Sur un corpus riche en relations, c'est la somme des comptes qui porte cette garantie : ce terme ne se retire pas.
14. **Plafond du cache et invariant.** `SnapshotLimits` est la source unique, pour les deux stores et les codecs, du plafond de persistance, des amplifications, du plafond configuré, de l'attente d'admission, de l'amplification du rapatriement PostgreSQL et de l'estimation du point 13.
    - Invariant : `requireCacheCoversPersistable` impose que le plafond **configuré** soit au moins égal au plafond de persistance multiplié par la plus grande des amplifications de V3 et de V4 (400 Mio × 1,25 = 500 Mio ≤ 512 Mio).
    - L'invariant ne couvre ni l'index des arêtes entrantes ni la somme des comptes : le nombre de relations d'un snapshot n'a pas de borne.
    - Le plafond **effectif** est le plus petit du plafond configuré et du budget du point 15. L'invariant ne porte pas sur lui.
    - Le contrat de l'image de requête publie les seuils de relations qui en découlent, calculés et non mesurés.
15. **Budget de mémoire des vues et admission au poids.** Un processus a un seul budget, `QueryViewMemoryBudget`, commun aux deux stores et à toutes leurs instances. Les vues en cache et les chargements en cours tiennent ensemble sous ce budget.
    - Réglage : la propriété `minos.storage.viewHeapPercent`, puis la variable `MINOS_VIEW_HEAP_PERCENT`. Une valeur invalide fait échouer chaque chargement, sans repli.
    - Réservation : un chargement réserve son poids estimé **avant** de lire ou de décoder la charge utile. Plus lourde que le budget, la réservation est refusée aussitôt. Si elle ne tient pas, elle vide les vues en cache des stores inscrits, attend une libération, puis est refusée.
    - Fin : la mise en cache convertit la réservation en poids résident sous le verrou du budget. Toute autre issue la libère. L'ordre des verrous est : projet, budget, cache.
    - Refus : une `SnapshotMemoryExhaustedException`, dont le message public, sans chemin, nomme le réglage à relever. La CLI le rend avec le code de sortie 1, le serveur MCP tel quel. Un dépassement du budget ne se manifeste jamais par une `OutOfMemoryError`.
16. **PostgreSQL : la taille se lit avant le rapatriement.** Le store lit la taille et l'en-tête de la charge utile avec les métadonnées du snapshot actif.
    - Une taille hors de `[1, plafond de persistance]` est refusée sans demander la charge utile ni créer de fichier temporaire.
    - La réservation vaut le plus grand du poids estimé de la vue et du transitoire du pilote, soit 310 % de la charge utile.
    - La charge utile est demandée par son identité `(project_id, snapshot_id, sha256)`. Si cette version n'est plus l'active, la réservation est libérée et la résolution reprend depuis les métadonnées. Seules les métadonnées concluent à l'absence de snapshot actif. Aucune charge utile n'est rapatriée sous la réservation d'une autre version.
    - Le stockage de la colonne `payload` et le format persisté ne changent pas.
17. **Tas et zone de travail du plan de requête Docker.** Chaque client MCP est une JVM du même conteneur : les valeurs par défaut font tenir **deux** JVM au tas plein et leur zone de travail sous la limite mémoire.
    - Tas : les deux images de requête et le service `minos-mcp` des deux fichiers compose posent le même `-XX:MaxRAMPercentage`. Les fichiers compose le règlent par `MINOS_MCP_HEAP_PERCENT`. Le budget qui en découle contient la vue V3 ou V4 la plus lourde persistable. L'image et les services d'administration gardent le défaut de la JVM.
    - Zone de travail PostgreSQL : chaque JVM y copie une charge utile entière avant de la décoder. Sa taille, `MINOS_MCP_SCRATCH_SIZE`, est reportée par la régénération du `.env`.
    - Refus : le store vérifie l'espace utilisable avant de demander la charge utile, et requalifie un échec d'écriture par manque de place. Le refus est une `SnapshotScratchSpaceExhaustedException`, publique et sans chemin, rendue comme le refus de mémoire.
18. **Vue admise au-dessus du plafond effectif : retenue seule et comptée.** Une vue que le budget admet, mais dont le poids estimé dépasse le plafond effectif du cache, est retenue seule par son store (`BudgetedViewCache`).
    - Elle vide le cache de ce store, reste comptée comme poids résident du budget et sert les lectures suivantes sans rechargement.
    - Elle est libérée par l'éviction du budget, par une publication du projet ou par l'arrivée d'une autre vue dans le store.
    - Un store retient au plus une telle vue. Aucun store ne rend une vue admise sans que son poids soit compté.
19. **Caches applicatifs plafonnés par une part du tas.** Chaque cache applicatif applique le plus petit de son plafond configuré et de sa part du tas maximal (`HeapShare`, `minos-engine`) :

    | Emploi du tas | Part |
    |---|---|
    | Budget des vues | 50 % |
    | Marge de décodage d'une vue | 34 % |
    | Corpus hybride | 6 % |
    | Graphe de programme | 2 % |
    | Index vectoriel local | 2 % |
    | Empreintes du provider Java | 1 % |
    | Projection décodée | 1 % |
    | Vecteurs de requête | 1 % |
    | Travail des requêtes | 3 % |
    | **Somme** | **100 %** |

    - Les parts des caches sont fixées sur une mesure du tas que chacun retient, et leur estimation majore toujours ce tas.
    - Une projection dont le poids décodé estimé dépasse sa part est refusée avant décodage, avec le statut `PROJECTION_TOO_LARGE`.
    - L'explorateur lit les symboles d'une page par les lectures indexées de la vue active, et ne garde aucune table de symboles hors d'elle.
    - Deux limites sont déclarées hors de toute part : le transitoire de construction d'un cache, et le décodage complet d'un index vectoriel plus lourd que son cache, refait à chaque recherche.

### Étendue des déclarations

20. **Une étendue facultative, neutre et validée.** `Symbol` porte une étendue facultative, de type `SymbolLocation`, à côté de l'emplacement de son nom, qui garde son sens.
    - Le champ ne nomme aucun indexeur (ARCH-0064). Il n'existe que si le provider donne l'étendue ; MINOS n'en déduit jamais.
    - L'étendue vient d'une donnée hostile : elle est écartée et comptée si elle est illisible, si sa fin précède son début ou si elle ne contient pas le nom. L'import continue.
    - Son absence est un état valide, déclaré par une limitation là où elle change une réponse.

Périmètre : `minos-domain` (étendue du symbole), `minos-provider-scip` (lecture et validation), `minos-storage` (codecs, stores fichier et PostgreSQL), port de `minos-engine`, caches de `minos-application`, refus publics de `minos-domain`, CLI et MCP, images et fichiers compose du plan de requête. Hors périmètre : l'adoption de Glean, et le partage de la mémoire entre les JVM d'un même conteneur.

### Architecture et migration

```mermaid
flowchart LR
    callers["cas d'usage"] --> port["ports de connaissance (minos-engine)"]
    port --> files["store fichier"]
    port --> pg["store PostgreSQL"]
    subgraph storage["minos-storage"]
        files --> budget["QueryViewMemoryBudget : réserver le poids estimé"]
        pg -->|"taille et en-tête d'abord"| budget
        budget -->|refus| error["erreur publique explicite"]
        budget -->|admis| codec["codecs V1 à V4 : lire et authentifier"]
        codec --> view["vue en cache, ou retenue seule et comptée"]
    end
```

Aucune donnée existante n'est convertie : les snapshots V1, V2 et V3 restent lisibles, et chaque nouvelle publication écrit en V4, sans étape de bascule. Une version de MINOS antérieure à V4 refuse proprement un projet dont le snapshot actif est en V4, sans modifier aucun fichier ; republier un import avec cette version rétablit le pointeur.

## Do's and Don'ts

### Do

- Ajouter à chaque évolution de codec un test de lecture des formats publiés, en fichier et sous PostgreSQL, et un test de version inconnue.
- Lire les plafonds de taille dans `SnapshotLimits`, et vérifier l'invariant du point 14 avant d'en relever un.
- Réserver le poids estimé avant de lire une charge utile, puis convertir ou libérer la réservation sur toute issue.
- Garder la même valeur de `-XX:MaxRAMPercentage` dans les deux images de requête et les deux fichiers compose, et dimensionner la zone de travail pour le nombre déclaré de JVM.
- Plafonner tout cache applicatif pondéré par sa part du tas (`HeapShare`), ou le nommer avec sa raison dans le recensement des caches.
- Mesurer l'amplification d'un format avant de le livrer avec autre chose que la valeur prudente.
- Valider une étendue contre la plage du nom avant de la garder.

### Don't

- Ne pas exposer un type de backend ou le format binaire hors de `minos-storage`.
- Ne jamais promouvoir un fichier partiellement écrit, ni publier une donnée décodée dont l'empreinte diffère.
- Ne pas altérer ni refuser une chaîne à surrogate isolé : écrire le snapshot en V2.
- Ne pas déclarer corrompu un snapshot V2 ou V3 existant, ni supprimer le fichier snapshot actif par le service de rétention.
- Ne pas décider l'option B, l'option C ou un autre format sur une estimation.
- Ne pas inventer l'étendue d'une déclaration que le provider ne donne pas.
- Ne pas retirer la somme des comptes du poids estimé, ni dériver le budget d'une valeur implicite de la JVM.
- Ne pas charger une vue sans réservation, ni remplacer un refus par une lecture « au mieux ».
- Ne pas prendre une ligne de charge utile absente pour une absence de snapshot actif.
- Ne pas relever une part du tas sans que la somme du point 19 reste à 100 %.
- Ne pas appeler le budget en tenant le verrou du cache d'un store.
- Ne pas rendre un refus de mémoire ou de zone de travail par l'erreur générique d'un outil MCP, ni par le message brut du système de fichiers.

## Consequences

### Positive

- Un nouveau backend se branche derrière le port sans toucher au domaine, et une version de codec s'ajoute sans mêler format et publication.
- Un fichier V3 fait 0,55 fois le V2 de même contenu, et sa lecture à froid est environ 2,5 fois plus rapide.
- Un snapshot V3 ou V4 jusqu'à 400 Mio se persiste et se met en cache.
- Un document `CHUNK` peut couvrir le corps d'une déclaration quand le provider en donne l'étendue.
- Une JVM n'épuise plus son tas en chargeant des vues : un chargement de trop attend ou échoue par une erreur explicite.

### Negative

- Une version de MINOS antérieure à V4 ne lit pas un projet indexé en V4 : y revenir impose de réindexer.
- Chaque symbole situé coûte jusqu'à 17 octets de plus dans le fichier, et un objet de plus en mémoire.
- Sous un petit tas, deux gros chargements deviennent séquentiels, et une vue plus lourde que le budget est refusée. Sous pression, le budget vide toutes les vues en cache.
- Une vue retenue seule vide les vues des autres projets de son store, qui se rechargent à leur prochaine lecture.
- Sous le tas par défaut, le corpus hybride d'un gros dépôt n'est pas gardé : chaque requête hybride coûte 10 à 12 s. Une projection de plus d'environ 65 000 points est refusée.
- Un snapshot PostgreSQL de plus d'environ 173 Mio est refusé sous la limite par défaut du plan de requête.
- Dans le magasin fichier, réimporter un `snapshotId` publié en V2 laisse le V2 comme historique jusqu'à la compaction suivante.

### Risks

- **Couverture inégale.** Seule la sortie de scip-typescript est mesurée. Un provider qui ne donne pas d'étendue garde le comportement sans étendue.
- **Plusieurs JVM dans un conteneur.** Le budget vaut par JVM et les tas s'additionnent sous la limite du conteneur. Un dépassement est un arrêt par le noyau, pas une erreur explicite. La part de tas réduit ce risque pour deux clients.
- **Vue vidée mais encore utilisée.** Tenue par une requête en cours, elle n'est plus comptée. La marge de décodage et le travail des requêtes la couvrent.
- **Petites charges utiles PostgreSQL.** Un coût fixe d'environ 5 Mio fait dépasser la réserve proportionnelle ; cela ne compte que lorsque le budget est presque plein.
- **Conteneur à un seul CPU.** Le ramasse-miettes série réduit le tas utilisable : la marge du budget sur la vue V3 la plus lourde tombe à une vingtaine de Mio.
- **Publications en rafale.** Elles peuvent épuiser les tentatives de résolution PostgreSQL ; la lecture échoue alors par une erreur explicite.
- **Espace disque.** La rétention par défaut porte un projet de 340 Mio à environ 1 Gio, valeur calculée et non mesurée.
- **Cas réels non mesurés.** Les points 16 à 19 sont prouvés par des tests aux plafonds abaissés ; « Suivi après déploiement » liste les mesures qui restent à faire.

### Réversibilité

- **Format.** Écrire de nouveau en V2 est possible sans perte tant que le fichier tient sous le plafond. Écrire de nouveau en V3 l'est aussi, au prix des étendues. Revenir à une version antérieure au format du snapshot actif impose de republier le projet.
- **Plafond de persistance.** C'est le point de non-retour : dès qu'un snapshot dépasse un plafond antérieur, y revenir le rend illisible et impose de réindexer le projet.
- **Mémoire.** Le budget, les parts et la zone de travail se changent sans toucher aux données. Les retirer rétablit le risque d'`OutOfMemoryError`.
- **Responsable et seuil d'arrêt.** Le propriétaire décide d'un retour. Aucun seuil d'arrêt chiffré n'est fixé.

## Compliance and Enforcement

### Automated Enforcement

Les tests se lancent par `./mvnw verify`. Sans autre mention, ils sont dans `minos-storage`. La [fiche DATA-0085](../../project/history/adr/mise-en-oeuvre/DATA-0085.md) détaille ce que prouve chacun.

| Points | Contrôle |
|---|---|
| 1, 3 | `ProviderBoundaryTest` (`minos-application`) ; règle A2 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) ; `ModuleArchitectureTest` (`minos-app`) |
| 4, 5 | `SnapshotPublicationCrashTest` : une publication interrompue à tout point laisse le snapshot actif valide |
| 4, 6 à 8, 20 | pour V4, tests du change `lire-l-etendue-d-une-declaration` ; `SnapshotCodecTest`, `SnapshotCodecV3Test`, `SnapshotFormatCompatibilityTest`, `PostgresSnapshotFormatCompatibilityTest`, `RetentionFormatEquivalenceTest` (`minos-app`) |
| 9 | `SnapshotDecodeStringSharingTest`, `SnapshotVerifiedReadTest`, `FileSymbolSnapshotStoreIntegrityTest` |
| 11 | `SnapshotPersistenceComponentsTest` |
| 12 | `PersistedSnapshotLimitTest`, `SnapshotReadCeilingTest`, `SnapshotPersistenceCeilingTest` |
| 13, 14 | `QueryViewWeightTest`, `SnapshotLimitsTest`, `FileSymbolSnapshotStoreLimitsTest`, `PostgresCodeKnowledgeSnapshotStoreLimitsTest`, `FileSymbolSnapshotStoreViewAdmissionTest`, `PostgresCodeKnowledgeSnapshotStoreViewAdmissionTest` |
| 15 | `QueryViewMemoryBudgetTest` ; `QueryViewAdmissionChildJvmTest` : dans une JVM fille, deux chargements simultanés finissent en `OutOfMemoryError` sans admission, et réussissent sous le budget |
| 15, 16, 18 | `FileSymbolSnapshotStoreViewBudgetTest`, `PostgresCodeKnowledgeSnapshotStoreViewBudgetTest`, `BudgetedViewCacheTest` |
| 15, 17 | refus publics : `SnapshotMemoryExhaustedExceptionTest` et `SnapshotScratchSpaceExhaustedExceptionTest` (`minos-domain`), `MinosMcpSnapshotMemoryRefusalTest` (`minos-mcp`), `SnapshotMemoryRefusalCliTest` (`minos-cli`), `PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest` |
| 14, 17, 19 | `M29DockerQueryImageContractTest` (`minos-app`) : tas, zone de travail, seuils publiés et somme des parts ; `ScratchSizeOverrideTests` de `scripts/install/test_mcp_lifecycle_query_image.py` |
| 19 | `WeightedCacheInventoryTest` (`minos-app`), `HeapShareTest` (`minos-engine`) |
| 13 à 16 | `scripts/remediation/check-mne.py`, `check-mnd.py` : chaînes littérales de `SnapshotLimits`, des stores et de la requête de charge utile |

Aucune règle Archgate n'accompagne cet ADR : la compatibilité d'un format et l'ordre de publication sont des comportements, tenus par des tests.

### Manual Enforcement

- Une évolution de codec garde la lecture des formats publiés, l'ordre « snapshot puis pointeur » et une erreur explicite pour les versions non prises en charge.
- Tout passage à l'option B ou C cite une mesure du banc `benchmarks/scalability/`.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Tas retenu par une vue V3 ou V4 d'un corpus réel, rapporté à son fichier | plus de 1,25 fois | non datée | propriétaire | relever l'amplification du point 13 et revérifier l'invariant |
| Pic de tas d'un rapatriement PostgreSQL à taille réelle, lu par identité (`LargePostgresSnapshotMeasurement`) : à mesurer | plus de 310 % de la charge utile, hors coût fixe | non datée | propriétaire | corriger la réserve du point 16 |
| Lectures répétées d'une vue réelle entre 512 Mio et le budget (`LargeSnapshotMeasurement`) : à mesurer | un rechargement à chaque lecture | non datée | propriétaire | réexaminer le point 18 |
| Zone de travail, mémoire du conteneur et message d'un troisième client, avec deux clients MCP connectés : à mesurer | refus pour l'un des deux premiers clients | non datée | propriétaire | redimensionner la zone du point 17 |
| Tas des caches applicatifs avec les parts du point 19 : à mesurer | tas retenu au-dessus de sa part | non datée | propriétaire | réviser les parts |
| Disque, temps de lecture et tas d'un projet cible | tailles cibles à fixer | non datée | propriétaire | ouvrir l'option B ou C sur mesure |

### Écarts constatés

- **Point 11, relevé le 2026-10-23, preuves relues le 2026-12-22.** Une rétention automatique s'applique par défaut : au plus 2 snapshots historiques et l'actif par projet, avec une compaction à chaque chemin terminal d'indexation et après chaque import SCIP publié. Le point 11 dit qu'aucune politique automatique n'est adoptée, alors que la feuille de route M16 la donne comme livrée dans le profil par défaut.
  - Preuves : `minos-storage/src/main/java/com/minos/storage/local/store/SnapshotRetentionPolicy.java:10`, `minos-storage/src/main/java/com/minos/storage/local/store/SnapshotRetentionService.java:175`, `minos-engine/src/main/java/com/minos/storage/PersistentRetentionPolicy.java:9`, `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:282`, `:302` et `:359`, `minos-application/src/main/java/com/minos/application/LocalProjectOperations.java:177` ; [`M16_EXECUTION.md`](../../project/roadmap/M16_EXECUTION.md), lignes 114 et 140.
  - Suite prévue : le propriétaire n'a pas tranché.

## References

- Changements OpenSpec : `lire-l-etendue-d-une-declaration` (points 6 à 8, 13, 14 et 20), `supporter-les-gros-snapshots` (points 12 à 14), `borner-les-gros-snapshots-au-tas` (points 15 à 17, constat AUD-PERF-15), `compter-toute-vue-admise-et-lier-le-rapatriement-postgresql` (points 14, 16 et 18, AUD-PERF-05 et AUD-PERF-06), `dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete` (point 17, AUD-PERF-09), `borner-les-caches-applicatifs-par-le-tas` (point 19, AUD-PERF-04).
- Spécification : [`persistance-snapshots`](../../../openspec/specs/persistance-snapshots/spec.md).
- Vues : [persistance des snapshots](../diagrams/capacites/persistance-snapshots.md), [distribution Docker](../diagrams/capacites/distribution-docker.md) ; [section 8](../arc42/08-concepts-transverses.md).
- Développeur : [`indexing-and-storage.md`](../../developer/indexing-and-storage.md) (mesures, messages, étapes du budget et plafonds en octets) ; utilisateur : [`docker-runtime.md`](../../user/docker-runtime.md) (« Limites de ressources ») ; banc : [`benchmarks/scalability`](../../../benchmarks/scalability/README.md).
- Mise en œuvre et mesures datées : [fiche DATA-0085](../../project/history/adr/mise-en-oeuvre/DATA-0085.md) ; audit d'origine : [`AUDIT-2026-09.md`](../../project/audits/archive/2026-09/AUDIT-2026-09.md) (constat A6), [`ARCHI-SUIVI.md`](../../project/audits/archive/2026-09/ARCHI-SUIVI.md) (lot 3).
- Décisions liées : [ARCH-0056](ARCH-0056-ports-de-lecture-des-snapshots.md) (vue de requête et ports de lecture), [BE-0039](BE-0039-reprise-indexation-apres-interruption.md) (reprise et temporaires orphelins), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (cœur agnostique de l'indexeur).
- Étude Glean : [`RAPPORT_GLEAN_C1.md`](../../project/history/milestones/m0/RAPPORT_GLEAN_C1.md), [`COMPARATIF_BACKENDS.md`](../../project/history/milestones/m0/COMPARATIF_BACKENDS.md) ; évolution de backend sur mesure : [ADR 0025](../../project/history/adr/0025-measurement-gated-storage-backend-evolution.md).
- Remplace : [DATA-0085](../../project/history/adr/DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md), qui a remplacé [DATA-0081](../../project/history/adr/DATA-0081-port-de-connaissance-et-persistance-des-snapshots-budget-memoire-des-vues.md), qui a remplacé [DATA-0078](../../project/history/adr/DATA-0078-port-de-connaissance-et-persistance-des-snapshots-plafonds-de-taille.md), [DATA-0066](../../project/history/adr/DATA-0066-port-de-connaissance-et-persistance-des-snapshots.md), [ADR 0003](../../project/history/adr/0003-glean-behind-code-knowledge-store.md), [ADR 0023](../../project/history/adr/0023-decomposed-local-snapshot-persistence.md) et [ADR 0046](../../project/history/adr/0046-format-de-snapshot-v3-chaines-utf8.md). Reprend les règles durables de l'[ADR 0047](../../project/history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md).
