---
id: DATA-0085
title: "Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire"
domain: data
rules: false
---

# Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire

## Context

MINOS garde ce qu'il sait d'un projet (symboles, occurrences, relations, preuves) dans un *snapshot*, un fichier binaire versionné. Un pointeur désigne le snapshot actif. Ce fichier est la source de vérité ; la *vue de requête* et ses index sont reconstruits en mémoire à partir de lui ([DATA-0024](DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md)). Le stockage est local, sous Windows, Linux et macOS, dans des fichiers ou dans PostgreSQL. Aucun backend spécialisé ne peut donc être imposé sans validation opérationnelle.

Trois problèmes se posent.

- **Durée de vie.** Un snapshot publié doit rester lisible par les versions suivantes de MINOS, et un fichier à moitié écrit ne doit jamais devenir actif.
- **Taille.** Les chaînes font 97 % d'un snapshot. Un projet Java d'environ 1 500 fichiers donne plus de 300 Mio : le plus gros mesuré, `morpheus-engine`, fait 339,5 Mio.
- **Mémoire.** Une vue retient en tas 1,05 à 1,47 fois la taille de son fichier. Une vue de cette taille se charge dans 512 Mo de tas, mais deux chargements simultanés échouent sous 640 Mo. L'échec est une `OutOfMemoryError`, qui laisse le processus dans un état incertain. En Docker, chaque client MCP lance sa propre JVM dans le même conteneur, et le pilote PostgreSQL rapatrie une ligne entière en mémoire.

Les mesures datées et leurs conditions sont dans la [fiche DATA-0085](../../project/history/adr/mise-en-oeuvre/DATA-0085.md).

### Critères de décision

1. Aucun snapshot publié n'est perdu, altéré ou déclaré corrompu à tort. Ce critère prime.
2. Un manque de mémoire ou d'espace donne une erreur explicite, jamais un processus incertain.
3. Un snapshot V3 que MINOS accepte d'écrire n'est pas refusé par le cache configuré à cause de sa seule taille.
4. Le port de connaissance ne dépend d'aucun backend.
5. Chaque plafond repose sur une mesure, et la valeur prudente s'applique sans mesure.

### Alternatives

Format et représentation en mémoire, étudiés en septembre et octobre 2026 ([ADR 0046](../../project/history/adr/0046-format-de-snapshot-v3-chaines-utf8.md), [ADR 0047](../../project/history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md)) :

| Critère | V2 (UTF-16), sans dédoublonnage | V3 et chaînes dédoublonnées (retenu) | Option B : format V4, table de chaînes | Option C : snapshot paginé ou mappé | Preuve |
|---|---|---|---|---|---|
| Taille du fichier | 1,8 fois V3 | référence | environ 0,35 fois V3 | non chiffrée | ADR 0046, ADR 0047 |
| Tas d'une vue relue, rapporté au fichier V3 | 2,5 fois | 1,14 fois sur ce dépôt | inchangé | le tas ne porte plus le snapshot | ADR 0047 |
| Coût | situation de départ | une table par lecture | nouveau format persisté | refonte des consommateurs du snapshot, nouveau format persisté | ADR 0047 |

V2 est écarté pour l'écriture courante parce qu'il double la taille de textes presque tous en ASCII. B et C restent conditionnels (point 10) : B réduit le disque, pas le tas ; C est une refonte. Une mesure du corpus réel qui montre un problème de disque, de temps de lecture ou de tas inverserait ce choix.

Autres options, toutes écartées :

| Sujet | Option écartée | Raison | Étudiée |
|---|---|---|---|
| Plafond de persistance (point 12) | 256 Mio | refuse deux projets réels d'environ 1 500 fichiers | 2026-11-07 |
| | 512 Mio | poids estimé de 640 Mio : le cache devrait être relevé | |
| | 1 Gio | cache de 1,5 Gio sans besoin mesuré | |
| Amplification (point 13) | 150 % et cache de 768 Mio | la somme des comptes protège déjà le cas défavorable | 2026-11-07 |
| Invariant du cache (point 14) | y inclure l'index des arêtes entrantes | le nombre de relations d'un snapshot n'a pas de borne | 2026-11-17 |
| Admission (point 15) | limiter le nombre de chargements | ignore la taille : un petit snapshot en bloquerait un autre | 2026-11-10 |
| | deux enveloppes séparées, cache et chargements | autorise le double de mémoire | |
| Lecture PostgreSQL (point 16) | rapatrier par tranches `substring` | la valeur serait décompressée à chaque tranche, ou la colonne migrée | 2026-11-10 |
| Tas Docker (point 17) | 50 % de la limite mémoire | une seule JVM chargée tient sous 3 Gio, au lieu de deux | 2026-11-10 |
| Zone de travail (point 17) | 400 Mio | ne dit pas pour combien de JVM ; 2 × 400 Mio ne tient pas avec deux tas sous 3 Gio | 2026-11-17 |
| | traduire le texte d'`ENOSPC` | dépend de la plateforme et de la langue | |
| | décoder depuis le flux du pilote | change le pic de tas que la réserve de 310 % couvre | |
| Vue au-dessus du plafond (point 18) | suivre sa libération par le ramasse-miettes | le budget dépendrait de l'instant d'une collecte | 2026-11-17 |
| | refuser la vue | des snapshots V1 et V2 lisibles deviendraient illisibles sous un grand tas | |
| | plafond effectif égal au budget | une JVM au grand tas retiendrait la moitié de son tas en vues | |
| Caches applicatifs (point 19) | en faire des locataires du budget des vues | vidés à chaque chargement sous pression | 2026-11-17 |
| | budget des vues à 40 % | refuse les snapshots V3 au-delà d'environ 344 Mio sous le tas par défaut | |
| | vecteurs en `float[]` | un index réaliste reste plus lourd que son cache | |

Glean, étudié en juillet 2026 comme backend avancé optionnel, est sans suite et ne fait pas partie de la décision. Seule la frontière du point 1 en est retenue ([ADR 0003](../../project/history/adr/0003-glean-behind-code-knowledge-store.md)).

## Decision

**Statut : acceptée (2026-12-22).** Origine : décision du propriétaire, proposée le 2026-11-17, qui réunit les formats, les plafonds et le budget de mémoire issus des changements cités dans `References`.

Les points 1 à 19 sont cités par le code et la documentation : ils gardent leur numéro.

### Port de connaissance

1. **Frontière.** `CodeKnowledgeStore` est une frontière architecturale, définie par les cas d'usage de MINOS et non par l'API d'un backend. Aucun type de backend ne la traverse : ni type Glean, ni prédicat Angle, ni identifiant de fait, ni type Thrift.
2. **Backend par défaut.** C'est un backend MINOS léger. `InMemoryCodeKnowledgeStore` sert aux tests. Le convertisseur SQLite expérimental de la CLI SCIP peut servir à inspecter ou à comparer. Il ne devient pas une dépendance de production sans étude supplémentaire.

### Persistance des snapshots

3. **Responsabilités.** `FileSymbolSnapshotStore` reste la façade de compatibilité locale. Ses responsabilités vivent dans des composants explicites de `minos-storage` : `SnapshotRepository`, `ActiveSnapshotRepository`, `SnapshotIntegrityService`, `SnapshotRetentionService` et `SnapshotCodec` (codecs V1, V2, V3). `SnapshotDescriptor` porte les métadonnées persistées par le pointeur actif. `minos-storage` est propriétaire du format binaire local, qui ne fuit ni vers le domaine, ni vers le moteur, ni vers l'API, ni vers les transports.
4. **Compatibilité disque.** Sont invariants :
   - le nombre magique du snapshot, `0x4D4E5359` ;
   - le fichier `active.pointer` et son nombre magique, `0x4D4E4150` ;
   - les extensions `.symbols` et `.knowledge` ;
   - `logicalIdHash` et le schéma de nom `snapshot-<logicalIdHash>-<sha256 du contenu><extension>` ;
   - la somme de contrôle SHA-256 des octets publiés, portée par le pointeur ou par la ligne PostgreSQL ;
   - l'ordre déterministe des symboles, occurrences, relations, références de provider et preuves ;
   - les limites défensives de lecture ;
   - les erreurs explicites quand la somme de contrôle, la version, le projet, le `snapshotId` ou la cardinalité sont incohérents.

   Un snapshot V1 chargé comme connaissance complète reçoit des occurrences et des relations vides.
5. **Atomicité.** Le fichier snapshot est publié **avant** la promotion du pointeur actif. Le déplacement est atomique quand le système de fichiers le permet, avec repli `REPLACE_EXISTING` sinon. Le pointeur est écrit dans un fichier temporaire distinct, puis remplacé. Un fichier snapshot partiellement écrit n'est jamais promu.
6. **Format V3.** Il garde la mise en page de V2. Seules changent la version (3) et la forme des chaînes : une longueur en octets sur 32 bits (`-1` pour `null`), puis les octets UTF-8.
   - L'écrivain refuse une chaîne qui contient un *surrogate* isolé, une moitié de caractère UTF-16 sans forme UTF-8 exacte, au lieu de l'altérer.
   - Le décodeur est strict (`CodingErrorAction.REPORT`) : toute séquence mal formée est une erreur.
   - Chaque longueur est bornée en octets avant lecture, à 3 × 8 Mi par chaîne. Les octets sont lus par `readNBytes`, sans allouer d'avance la longueur déclarée.
   - Les plafonds par nombre d'entités sont ceux de V2.
7. **Écriture : V3, sinon V2, jamais de refus ni de substitution.** `KnowledgeSnapshotCodecs.select` est la règle commune au magasin fichier et à PostgreSQL.
   - Un nouveau snapshot de connaissance s'écrit en V3, ou entièrement en V2 si une de ses chaînes contient un surrogate isolé.
   - La publication historique « symboles seuls », sans appelant de production, écrit en V1.
   - Le format et la taille encodée exacte sont établis avant toute écriture. Un snapshot au-dessus du plafond du point 12 est refusé sans rien écrire.
   - `CodeKnowledgeSnapshotBinaryCodec`, pont public vers le format V2 canonique, reste en V2.
8. **Lecture : tout format jamais écrit reste lisible.**
   - Magasin fichier : le pointeur actif désigne le format du snapshot (1, 2 ou 3). Un pointeur V1 ou V2 garde exactement ses octets ; un pointeur 3 désigne un snapshot V3.
   - PostgreSQL : la charge utile se décrit par son en-tête, sans nouvelle colonne, et le descripteur de la vue porte la version réelle.
   - Réimport sous le même identifiant : le même contenu en d'autres octets n'est pas un conflit. PostgreSQL décode les deux charges utiles et conserve l'existante si le contenu est identique. Un contenu différent reste un conflit d'identité.
   - Un snapshot V2 existant n'est jamais déclaré corrompu. Toute évolution de codec garde une erreur explicite pour les versions non prises en charge.
9. **Décodage.** Les chaînes sont dédoublonnées au décodage, en V2 comme en V3, par une table locale à chaque passe et jetée avec elle : une instance par chaîne distincte. Aucun format persisté ne change et le modèle décodé reste égal. La lecture est authentifiée en un parcours : rien de décodé n'est publié si l'empreinte diffère.
10. **Évolution du format.** Une table de chaînes sur disque (option B, format V4) n'est envisagée que si la taille sur disque ou le temps de lecture restent un problème après le dédoublonnage, pour des tailles de projet cibles à fixer. Un snapshot paginé ou mappé en mémoire (option C) n'est envisagé que si le tas d'un projet cible dépasse encore le budget mémoire accepté ; un inventaire des consommateurs de `CodeKnowledgeSnapshot` le précède.
    - Le passage d'une étape à la suivante se fonde sur une mesure du corpus réel par le banc `benchmarks/scalability/`, jamais sur une estimation.
    - B et C créent un format persisté et suivent les points 4 à 8 : lecture des formats antérieurs, pointeur, PostgreSQL, réimport, jeux d'essai de la base, preuve sur les références de test qui listent des noms de fichiers.
11. **Rétention : mécanisme séparé de la politique.** `SnapshotRetentionService` liste les snapshots et ne supprime que des fichiers explicitement désignés comme historiques. Il refuse de supprimer le fichier actif fourni par l'appelant. Cette décision n'adopte aucune politique automatique de nombre maximal, d'âge, de compaction ou de quota ; ces seuils restent gouvernés par les mesures du jalon M16 (voir « Écarts constatés »).

### Plafonds de taille et de mémoire

Les valeurs de production :

| Grandeur | Valeur | Point |
|---|---|---|
| Snapshot encodé, en écriture et en lecture | 400 Mio (419 430 400 octets) | 12 |
| Amplification d'un snapshot V3 | 125 %, mesurée | 13 |
| Amplification d'un snapshot V1 ou V2 | 200 %, prudente, non mesurée | 13 |
| Plafond configuré du cache de vues | 512 Mio | 14 |
| Budget de mémoire des vues | 50 % du tas maximal, réglable de 10 à 80 % | 15 |
| Attente d'admission | 30 s au plus | 15 |
| Amplification du rapatriement PostgreSQL | 310 % | 16 |
| Tentatives de résolution PostgreSQL | 4 | 16 |
| Tas d'une JVM du plan de requête Docker | 35 % de la limite mémoire (3 Gio par défaut) | 17 |
| Zone de travail PostgreSQL | `384m`, pour 2 JVM | 17 |

12. **Plafond de persistance : 400 Mio** pour un snapshot encodé, dans le magasin fichier comme dans PostgreSQL. Il borne l'écriture **et la lecture**.
    - Écriture : refus avant toute écriture, par un message qui ne donne que des tailles : `knowledge snapshot is too large to persist: <octets> encoded bytes exceed the <plafond>-byte limit (400 MiB); nothing was written`.
    - Lecture : `snapshot payload exceeds persisted byte limit`, sans chemin.
    - Rabaisser le plafond rend illisible un snapshot publié au-dessus de la nouvelle valeur, et suppose de réindexer.
13. **Poids estimé d'une vue.** C'est ce qu'un cache compte pour une vue. Il vaut le plus grand de deux termes, plus l'index des arêtes entrantes :
    - la somme des comptes : 64 Kio de base par vue, plus 1 024 octets par symbole, 640 par occurrence, 1 024 par relation ;
    - la taille persistée multipliée par l'amplification du format du snapshot lu.

    La valeur prudente de V1 et V2 couvre aussi une chaîne UTF-16 de caractères à deux octets. Le poids estimé reste supérieur ou égal au tas retenu, ce que `QueryViewWeightTest` prouve pour les vocabulaires ASCII, Latin-1, CJK et mixte. L'amplification de V3 ne suffit pas seule : sur ces corpus riches en relations, 125 % du fichier vaut 0,84 à 0,88 du tas retenu. C'est la somme des comptes qui porte la garantie, et ce terme ne se retire pas.
14. **Plafond du cache et invariant.** Le plafond **configuré** du cache de vues est de 512 Mio, pour les deux stores. `SnapshotLimits` est la source unique, pour les deux stores et les codecs, du plafond de persistance, des amplifications, du plafond configuré, de l'attente d'admission et de l'amplification du rapatriement PostgreSQL.
    - Invariant : `requireCacheCoversPersistable` impose que le plafond configuré soit au moins égal au plafond de persistance multiplié par l'amplification de V3, soit 400 Mio × 1,25 = 500 Mio ≤ 512 Mio. Un snapshot V3 persistable n'est donc jamais refusé par le cache configuré pour ce seul terme.
    - Limite de l'invariant : il ne couvre ni l'index des arêtes entrantes ni la somme des comptes. Le nombre de relations d'un snapshot persistable n'a pas de borne, et aucun plafond constant ne pourrait le couvrir.
    - Le plafond **effectif** est le plus petit du plafond configuré et du budget du point 15. L'invariant ne porte pas sur lui.
    - `SnapshotLimits.viewWeightBytes` est l'estimation du point 13, commune aux deux stores. `largestPersistableViewWeightBytes(symboles, occurrences, relations)` la donne pour un snapshot V3 à la taille du plafond de persistance.
    - Le contrat de l'image de requête publie les seuils de relations qui en découlent, pour une vue sans symbole ni occurrence et sous la limite mémoire par défaut : 131 061 sous le plafond du cache, 410 681 sous le budget. Ils sont calculés, non mesurés.
15. **Budget de mémoire des vues et admission au poids.** Un processus a un seul budget, `QueryViewMemoryBudget` (`minos-storage`), commun aux deux stores et à toutes leurs instances. Les vues en cache et les chargements en cours tiennent ensemble sous ce budget.
    - Réglage : la propriété `minos.storage.viewHeapPercent`, puis la variable `MINOS_VIEW_HEAP_PERCENT`, en pourcentage entier de `Runtime.maxMemory()`. Toute autre valeur qu'un entier de 10 à 80 fait échouer chaque chargement, sans repli.
    - Réservation : un chargement de vue absente du cache réserve son poids estimé **avant** de lire ou de décoder la charge utile. Plus lourde que le budget, la réservation est refusée aussitôt. Si elle ne tient pas, elle vide les vues en cache des stores inscrits, attend une libération au plus **30 s** (constante), puis est refusée.
    - Fin : la mise en cache convertit la réservation en poids résident sous le verrou du budget. Toute autre issue la libère. L'ordre des verrous est : projet, budget, cache.
    - Refus : une `SnapshotMemoryExhaustedException` (`minos-domain`, `com.minos.diagnostics`, sous-type d'`IOException`). Son message est public, sans chemin, commence par `insufficient memory to load this snapshot` et nomme le réglage à relever. La CLI le rend avec le code de sortie 1, le serveur MCP tel quel. Un dépassement du budget ne se manifeste jamais par une `OutOfMemoryError`.
16. **PostgreSQL : la taille se lit avant le rapatriement.** Le store lit `octet_length(payload)` et les 8 octets d'en-tête avec les métadonnées du snapshot actif.
    - Une taille hors de `[1, plafond de persistance]` est refusée par `snapshot payload exceeds persisted byte limit: <taille>/<plafond>`, sans demander la charge utile ni créer de fichier temporaire.
    - La réservation vaut le plus grand du poids estimé de la vue et du transitoire du pilote pendant le rapatriement, soit **310 %** de la charge utile. Le texte d'un `bytea` arrive en hexadécimal, puis est décodé : la mesure donne 305 % tant que le pilote ne passe pas au rapatriement binaire d'une requête préparée côté serveur, 102 % ensuite. La réserve est ce pire cas, arrondi au-dessus.
    - Le transitoire comprend aussi un coût fixe d'environ 5 Mio, que la réserve proportionnelle ne couvre pas pour une petite charge utile.
    - La charge utile est demandée par son identité `(project_id, snapshot_id, sha256)`, lue avec les métadonnées qui ont servi à la réservation. Si cette version n'est plus l'active, aucune ligne ne revient : la réservation est libérée et la résolution reprend depuis les métadonnées, dans la limite de 4 tentatives. Seules les métadonnées concluent à l'absence de snapshot actif. Aucune charge utile n'est rapatriée sous la réservation d'une autre version.
    - Le stockage de la colonne `payload` et le format persisté ne changent pas.
17. **Tas et zone de travail du plan de requête Docker.**
    - Tas : l'image de requête (`docker/Dockerfile.mcp`, étape `query` de `docker/Dockerfile.mcp.release`) pose `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=35`. Le service `minos-mcp` des deux fichiers compose le repose avec `${MINOS_MCP_HEAP_PERCENT:-35}`. Sous 3 Gio, le tas d'une JVM vaut environ 1 075 Mio et son budget environ 537 Mio, qui contient la vue V3 la plus lourde persistable (500 Mio estimés). Chaque client MCP est une JVM du même conteneur : à 35 %, deux JVM au tas plein tiennent sous 3 Gio. L'image et les services d'administration gardent le défaut de la JVM.
    - Zone de travail PostgreSQL : chaque JVM du rôle requêtes copie une charge utile entière dans le `tmpfs` `postgresql-snapshot-scratch` avant de la décoder. Sa taille, `MINOS_MCP_SCRATCH_SIZE`, est reportée par la régénération du `.env` comme les plafonds. Elle est dimensionnée pour **2 JVM** simultanées, multipliées par la plus grande charge utile que le budget par défaut admet, environ 173 Mio à 310 % de rapatriement. Les deux tas et la zone restent sous la limite mémoire par défaut.
    - Refus : le store vérifie l'espace utilisable avant de demander la charge utile. Il requalifie aussi un échec d'écriture quand l'espace restant ne couvre plus le reste à copier. Le refus est une `SnapshotScratchSpaceExhaustedException` (`minos-domain`, `com.minos.diagnostics`), dont le message public, sans chemin, commence par `insufficient scratch space to load this snapshot`. La CLI (code 1) et le serveur MCP le rendent comme le refus de mémoire.
18. **Vue admise au-dessus du plafond effectif : retenue seule et comptée.** Une vue que le budget admet, mais dont le poids estimé dépasse le plafond effectif du cache, est retenue seule par son store (`BudgetedViewCache`, `minos-storage`).
    - Elle vide le cache de ce store, reste comptée comme poids résident du budget et sert les lectures suivantes sans rechargement.
    - Elle est libérée par l'éviction du budget, par une publication du projet ou par l'arrivée d'une autre vue dans le store.
    - Un store retient au plus une telle vue. Aucun store ne rend une vue admise sans que son poids soit compté.
    - Un snapshot V1 ou V2 de plus de 256 Mio n'entre jamais au cache (son poids à 200 % dépasse 512 Mio) et est retenu seul.
19. **Caches applicatifs plafonnés par une part du tas.** Chaque cache applicatif applique le plus petit de son plafond configuré et de sa part du tas maximal (`HeapShare`, `minos-engine`) :

    | Emploi du tas | Part |
    |---|---|
    | Budget des vues | 50 % |
    | Marge de décodage d'une vue (pic mesuré : 0,84 du tas, budget compris) | 34 % |
    | Corpus hybride | 6 % |
    | Graphe de programme | 2 % |
    | Index vectoriel local | 2 % |
    | Empreintes du provider Java | 1 % |
    | Projection décodée | 1 % |
    | Vecteurs de requête | 1 % |
    | Travail des requêtes | 3 % |
    | **Somme** | **100 %** |

    - Les six caches font 13 %. Leurs parts sont fixées sur une mesure du tas que chacun retient, et leur estimation majore toujours ce tas : 1,41 fois pour le corpus, 3,45 fois pour le graphe et les empreintes.
    - Une projection dont le poids décodé estimé (56 octets par point plus deux fois la taille du fichier) dépasse sa part est refusée avant décodage : `SemanticProjectionStore.ProjectionTooLargeException`, statut `PROJECTION_TOO_LARGE`.
    - L'explorateur lit les symboles d'une page par les lectures indexées de la vue active (`findSymbolById`, `findFileSymbols`). Il ne garde aucune table de symboles hors d'elle : une vue évincée part avec ses symboles, sans attendre une nouvelle requête.
    - Deux limites sont déclarées hors de toute part : le transitoire de construction d'un cache, et le décodage complet d'un index vectoriel plus lourd que son cache, refait à chaque recherche.

Périmètre : `minos-storage` (codecs, stores fichier et PostgreSQL), port de `minos-engine`, caches de `minos-application`, refus publics de `minos-domain`, CLI et MCP, images et fichiers compose du plan de requête. Hors périmètre : l'adoption de Glean, et le partage de la mémoire entre les JVM d'un même conteneur.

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
        budget -->|admis| codec["codecs V1, V2, V3 : lire et authentifier"]
        codec --> view["vue en cache, ou retenue seule et comptée"]
    end
```

Aucune donnée existante n'est convertie. Les snapshots V1 et V2 restent en place et lisibles ; chaque nouvelle publication écrit en V3. Les deux formats coexistent donc sans étape de bascule.

Une version de MINOS antérieure à V3 refuse proprement de lire ou de compacter un projet dont le pointeur désigne un V3, sans modifier aucun fichier. Le pointeur se rétablit en republiant un import avec cette version.

Le budget, les parts du tas et la zone de travail ne touchent aucune donnée persistée. Une installation Docker les reçoit avec sa nouvelle image et ses fichiers compose.

## Do's and Don'ts

### Do

- Placer tout backend derrière `CodeKnowledgeStore`, défini par les cas d'usage de MINOS.
- Publier le fichier snapshot, puis seulement promouvoir le pointeur, écrit dans un temporaire distinct.
- Établir le format et la taille exacte avant d'écrire, et décoder strictement avec des longueurs bornées.
- Ajouter à chaque évolution de codec un test de lecture des formats publiés, en fichier et sous PostgreSQL, et un test de version inconnue.
- Lire les plafonds de taille dans `SnapshotLimits`, et vérifier l'invariant du point 14 avant d'en relever un.
- Réserver le poids estimé avant de lire une charge utile, puis convertir ou libérer la réservation sur toute issue.
- Sous PostgreSQL, lire la taille d'abord, compter le transitoire du pilote, vérifier la zone de travail, puis demander la charge utile par `(project_id, snapshot_id, sha256)`.
- Retenir seule et compter une vue admise au-dessus du plafond effectif, et la libérer dans les trois cas du point 18.
- Signaler un manque de mémoire par `SnapshotMemoryExhaustedException`, avec le réglage à relever.
- Garder la même valeur de `-XX:MaxRAMPercentage` dans les deux images de requête et le service `minos-mcp` des deux fichiers compose, et dimensionner le `tmpfs` pour le nombre déclaré de JVM.
- Plafonner tout cache applicatif pondéré par sa part du tas (`HeapShare`), ou le nommer avec sa raison dans le recensement des caches.
- Mesurer l'amplification d'un format avant de lui appliquer autre chose que la valeur prudente.

### Don't

- Ne pas exposer un type de backend ou le format binaire hors de `minos-storage`.
- Ne jamais promouvoir un fichier partiellement écrit, ni publier une donnée décodée dont l'empreinte diffère.
- Ne pas altérer une chaîne à surrogate isolé, ni la refuser : écrire le snapshot en V2.
- Ne pas allouer d'avance une longueur déclarée.
- Ne pas déclarer corrompu un snapshot V2 existant.
- Ne pas supprimer le fichier snapshot actif par le service de rétention.
- Ne pas décider un format V4 ou un snapshot mappé sur une estimation.
- Ne pas retirer la somme des comptes du poids estimé d'une vue.
- Ne pas relever le plafond de persistance sans relever ou vérifier celui du cache.
- Ne pas soumettre le plafond effectif à l'invariant du point 14, ni dériver le budget d'une valeur implicite de la JVM.
- Ne pas charger une vue sans réservation, ni remplacer un refus par une lecture « au mieux ».
- Ne rendre aucune vue admise sans compter son poids, et ne pas prendre une ligne de charge utile absente pour une absence de snapshot actif.
- Ne pas relever une part du tas sans que la somme du point 19 reste à 100 %, ni garder une table de symboles au-delà de sa vue.
- Ne pas appeler le budget en tenant le verrou du cache d'un store.
- Ne pas rendre un refus de mémoire ou de zone de travail par l'erreur générique d'un outil MCP, ni par le message brut du système de fichiers.

## Consequences

### Positive

- Un nouveau backend se branche derrière le port sans toucher au domaine.
- Codecs, intégrité et pointeur actif se testent séparément. Une version de codec s'ajoute sans mêler format et publication.
- Un fichier V3 fait 0,55 fois le V2 de même contenu, et sa lecture à froid est environ 2,5 fois plus rapide.
- Un snapshot V3 jusqu'à 400 Mio se persiste et se met en cache : `morpheus-engine` et le reactor complet de MINOS sont indexables.
- Une JVM n'épuise plus son tas en chargeant des vues : un chargement de trop attend ou échoue par une erreur explicite, et le processus reste sain. Une JVM au grand tas garde le plafond de 512 Mio et les chargements qui tiennent.

### Negative

- Un snapshot publié en V3 a d'autres octets, donc un autre SHA-256 en fin de nom ; les snapshots existants gardent leur nom.
- Un plafond de persistance se relève à sens unique : le rabaisser rend illisibles les snapshots publiés au-dessus.
- Sous un petit tas, deux gros chargements deviennent séquentiels, et une vue plus lourde que le budget est refusée au lieu d'être tentée. Sous pression, le budget vide toutes les vues en cache, pas seulement la plus ancienne.
- Une vue retenue seule vide les vues des autres projets de son store, qui se rechargent à leur prochaine lecture.
- Sous le tas par défaut, le corpus hybride d'un gros dépôt n'est pas gardé (185 Mio estimés pour celui de MINOS) : chaque requête hybride coûte 10 à 12 s. Une projection de plus d'environ 65 000 points est refusée.
- Un gros snapshot se lit à chaque chargement de sa vue en 3 à 4 s dans le magasin fichier, et en 9,5 à 13,7 s sous PostgreSQL.
- Dans le magasin fichier, réimporter un `snapshotId` publié en V2 laisse le V2 de même préfixe comme historique jusqu'à la compaction suivante. PostgreSQL conserve la charge utile V2 existante.

### Risks

- **Plusieurs JVM dans un conteneur.** Le budget vaut par JVM, et les tas s'additionnent sous la limite du conteneur. Un dépassement est alors un arrêt par le noyau, pas une erreur explicite. Les 35 % par JVM réduisent ce risque pour deux clients. Une troisième JVM qui charge un gros snapshot PostgreSQL en même temps peut trouver la zone de travail pleine ; elle échoue par le refus explicite.
- **Vue vidée mais encore utilisée.** Une vue retirée du cache et tenue par une requête en cours n'est plus comptée. La marge de décodage (34 %) et le travail des requêtes (3 %) la couvrent, pas les parts des caches.
- **Allocations hors de toute part.** La construction d'un cache alloue au-delà de sa part (corpus : 2,4 fois son poids retenu). Une recherche sur un index local plus lourd que son cache le décode en entier (451 à 479 Mio mesurés).
- **Gros snapshots PostgreSQL refusés par défaut.** Le transitoire de 310 % limite l'admission à environ 173 Mio sous la limite par défaut du plan de requête.
- **Petites charges utiles PostgreSQL.** Le coût fixe d'environ 5 Mio fait dépasser la réserve de quelques Mio (317 % mesurés sur 38 Mio). Cela ne compte que lorsque le budget est presque plein.
- **Conteneur à un seul CPU.** La JVM choisit le ramasse-miettes série, dont le tas utilisable est un peu plus petit (1,02 Gio estimés sous 3 Gio, contre 1,05 Gio avec G1). La marge du budget sur la vue V3 la plus lourde tombe à une vingtaine de Mio. Une limite mémoire ou un pourcentage plus bas la fait disparaître.
- **Publications en rafale.** Elles peuvent épuiser les 4 tentatives de résolution PostgreSQL ; la lecture échoue alors par une erreur explicite.
- **Espace disque.** La rétention par défaut (2 snapshots historiques et l'actif) porte un projet de 340 Mio à environ 1 Gio, valeur calculée et non mesurée.
- **Cas réels non mesurés.** Les points 16 à 19 sont prouvés par des tests aux plafonds abaissés. Les mesures à taille réelle qui restent à faire sont dans « Suivi après déploiement ».

### Réversibilité

- **Format.** Écrire de nouveau en V2 est possible sans perte, puisque V2 reste lisible, tant que le fichier, environ 1,8 fois plus gros, tient sous le plafond de persistance. Revenir à une version antérieure à V3 impose de republier les projets dont le snapshot actif est en V3. La somme SHA-256 contrôle l'intégrité à chaque lecture.
- **Plafond de persistance.** C'est le point de non-retour : dès qu'un snapshot dépasse un plafond antérieur, y revenir le rend illisible et impose de réindexer le projet.
- **Mémoire.** Le budget, les parts et la zone de travail se changent sans toucher aux données. Les retirer rétablit le risque d'`OutOfMemoryError`.
- **Responsable et seuil d'arrêt.** Le propriétaire décide d'un retour. Aucun seuil d'arrêt chiffré n'est fixé.

## Compliance and Enforcement

### Automated Enforcement

Les tests se lancent par `./mvnw verify`. Sans autre mention, ils sont dans `minos-storage`.

| Points | Contrôle | Ce qu'il garantit |
|---|---|---|
| 1 | `ProviderBoundaryTest` (`minos-application`) | aucun import `glean.`, `com.facebook.glean`, `org.scip_code.scip` ou `com.google.protobuf` dans les packages du cœur présents dans `minos-application` |
| 1, 3 | règle A2 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) ; `ModuleArchitectureTest` (`minos-app`) : `applicationOnlyKnowsPorts`, `adaptersDoNotReachBackIntoUpperLayers` | l'application ne connaît que les ports ; aucun adaptateur ne remonte vers elle |
| 4, 5 | `SnapshotPublicationCrashTest` | une publication interrompue à tout point laisse le snapshot actif valide |
| 4, 6 à 8 | `SnapshotCodecTest`, `SnapshotCodecV3Test`, `SnapshotFormatCompatibilityTest`, `PostgresSnapshotFormatCompatibilityTest`, `RetentionFormatEquivalenceTest` (`minos-app`) | aller-retour exact, longueurs bornées, refus croisé des versions, formats publiés lisibles, réimport conservé, surrogate isolé republié en V2, même modèle en V2 et V3 |
| 9 | `SnapshotDecodeStringSharingTest`, `SnapshotVerifiedReadTest`, `FileSymbolSnapshotStoreIntegrityTest` | chaînes partagées, table locale à une passe, contenu altéré refusé |
| 11 | `SnapshotPersistenceComponentsTest` : `retentionDeletesOnlyExplicitHistoricalFiles`, `boundedRetentionKeepsActiveAndNewestHistoricalFiles` | la rétention ne supprime que des fichiers historiques désignés |
| 12 | `PersistedSnapshotLimitTest`, `SnapshotReadCeilingTest`, `SnapshotPersistenceCeilingTest` | refus au-dessus de 400 Mio sans rien écrire, y compris sur la taille V2 ; le plafond borne la lecture |
| 13 | `QueryViewWeightTest` | poids estimé au moins égal au tas retenu |
| 14 | `SnapshotLimitsTest`, `FileSymbolSnapshotStoreLimitsTest`, `PostgresCodeKnowledgeSnapshotStoreLimitsTest` | invariant, avec le cas d'échec qui nomme les trois valeurs |
| 13, 14 | `FileSymbolSnapshotStoreViewAdmissionTest`, `PostgresCodeKnowledgeSnapshotStoreViewAdmissionTest` | admission au cache en V3, amplification prudente en V1 et V2, vue trop lourde retenue seule, poids égal à celui de `SnapshotLimits` |
| 15 | `QueryViewMemoryBudgetTest` | réglage et valeurs invalides, refus, attente bornée, éviction, conversion |
| 15 | `QueryViewAdmissionChildJvmTest` | dans une JVM fille à `-Xmx256m`, deux chargements simultanés finissent en `OutOfMemoryError` sans admission, avec le code 0 sous le budget |
| 15, 16, 18 | `FileSymbolSnapshotStoreViewBudgetTest`, `PostgresCodeKnowledgeSnapshotStoreViewBudgetTest` | budget dans chaque store ; vue retenue seule, comptée puis libérée ; ligne trop grande refusée sans rapatriement ni fichier temporaire ; transitoire compté ; version remplacée jamais rapatriée sous l'ancienne réservation |
| 15, 17 | `SnapshotMemoryExhaustedExceptionTest` et `SnapshotScratchSpaceExhaustedExceptionTest` (`minos-domain`), `MinosMcpSnapshotMemoryRefusalTest` (`minos-mcp`), `SnapshotMemoryRefusalCliTest` (`minos-cli`) | message public rendu par le MCP et la CLI, code 1 |
| 14, 17, 19 | `M29DockerQueryImageContractTest` (`minos-app`) | même `MaxRAMPercentage` partout, budget par défaut suffisant, seuils de relations calculés et annoncés par `docs/user/docker-runtime.md`, zone de travail dimensionnée, administration inchangée, somme des parts du tas en local et sous PostgreSQL |
| 17 | `PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest` ; `ScratchSizeOverrideTests` de `scripts/install/test_mcp_lifecycle_query_image.py` | refus de zone de travail ; report du réglage par les deux scripts |
| 18 | `BudgetedViewCacheTest` | vue retenue seule et comptée |
| 19 | `WeightedCacheInventoryTest` (`minos-app`), `HeapShareTest` (`minos-engine`) | recensement des caches pondérés ; calcul des parts |
| 13 à 16 | `scripts/remediation/check-mne.py`, `check-mnd.py` | chaînes littérales de `SnapshotLimits`, de l'estimation du poids, de `limits.maxQueryCacheWeightBytes()`, de `activeMetadata(projectId)` et de la requête de charge utile par identité |

Aucune règle Archgate n'accompagne cet ADR : la compatibilité d'un format et l'ordre de publication sont des comportements, tenus par des tests. La non-fuite du format hors des modules de stockage pourrait se lire dans les sources ; cette règle n'est pas écrite.

### Manual Enforcement

- Une évolution de codec garde la lecture des formats publiés, l'ordre « snapshot puis pointeur » et une erreur explicite pour les versions non prises en charge.
- Tout passage à l'option B ou C cite une mesure du banc `benchmarks/scalability/`.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Tas retenu par une vue V3 d'un corpus réel, rapporté à son fichier | plus de 1,25 fois | non datée | propriétaire | relever l'amplification du point 13 et revérifier l'invariant |
| Pic de tas d'un rapatriement PostgreSQL à taille réelle, lu par identité (`LargePostgresSnapshotMeasurement`) : à mesurer | plus de 310 % de la charge utile, hors coût fixe | non datée | propriétaire | corriger la réserve du point 16 |
| Lectures répétées d'une vue réelle entre 512 Mio et le budget (`LargeSnapshotMeasurement`) : à mesurer | un rechargement à chaque lecture | non datée | propriétaire | réexaminer le point 18 |
| Zone de travail, mémoire du conteneur et message d'un troisième client, avec deux clients MCP connectés : à mesurer | refus pour l'un des deux premiers clients | non datée | propriétaire | redimensionner la zone du point 17 |
| Tas des caches applicatifs avec les parts du point 19 : à mesurer | tas retenu au-dessus de sa part | non datée | propriétaire | réviser les parts |
| Disque, temps de lecture et tas d'un projet cible | tailles cibles à fixer | non datée | propriétaire | ouvrir l'option B ou C sur mesure |

### Écarts constatés

- **Point 11, relevé le 2026-10-23, preuves relues le 2026-12-22.** Une rétention automatique s'applique par défaut : au plus 2 snapshots historiques et l'actif par projet, avec une compaction à chaque chemin terminal d'indexation et après chaque import SCIP publié. Le point 11 et DATA-0024 (« Limites ») disent qu'aucune politique automatique n'est adoptée, alors que la feuille de route M16 la donne comme livrée dans le profil par défaut.
  - Preuves : `minos-storage/src/main/java/com/minos/storage/local/store/SnapshotRetentionPolicy.java:10`, `minos-storage/src/main/java/com/minos/storage/local/store/SnapshotRetentionService.java:175`, `minos-engine/src/main/java/com/minos/storage/PersistentRetentionPolicy.java:9`, `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:282`, `:302` et `:359`, `minos-application/src/main/java/com/minos/application/LocalProjectOperations.java:177` ; [`M16_EXECUTION.md`](../../project/roadmap/M16_EXECUTION.md), lignes 114 et 140.
  - Suite prévue : le propriétaire n'a pas tranché.

## References

- Changements OpenSpec : `supporter-les-gros-snapshots` (points 12 à 14), `borner-les-gros-snapshots-au-tas` (points 15 à 17, constat AUD-PERF-15), `compter-toute-vue-admise-et-lier-le-rapatriement-postgresql` (points 14, 16 et 18, AUD-PERF-05 et AUD-PERF-06), `dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete` (point 17, AUD-PERF-09), `borner-les-caches-applicatifs-par-le-tas` (point 19, AUD-PERF-04).
- Spécification : [`persistance-snapshots`](../../../openspec/specs/persistance-snapshots/spec.md).
- Vues : [persistance des snapshots](../diagrams/capacites/persistance-snapshots.md), [distribution Docker](../diagrams/capacites/distribution-docker.md) ; [section 8](../arc42/08-concepts-transverses.md).
- Développeur : [`indexing-and-storage.md`](../../developer/indexing-and-storage.md) ; utilisateur : [`docker-runtime.md`](../../user/docker-runtime.md) (« Limites de ressources ») ; banc : [`benchmarks/scalability`](../../../benchmarks/scalability/README.md).
- Mise en œuvre et mesures datées : [fiche DATA-0085](../../project/history/adr/mise-en-oeuvre/DATA-0085.md) ; audit d'origine : [`AUDIT-2026-09.md`](../../project/audits/archive/2026-09/AUDIT-2026-09.md) (constat A6), [`ARCHI-SUIVI.md`](../../project/audits/archive/2026-09/ARCHI-SUIVI.md) (lot 3).
- Décisions liées : [DATA-0024](DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) (vue de requête), [ARCH-0056](ARCH-0056-ports-de-lecture-des-snapshots.md) (ports de lecture), [BE-0039](BE-0039-reprise-indexation-apres-interruption.md) (reprise et temporaires orphelins), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (cœur agnostique de l'indexeur).
- Étude Glean : [`RAPPORT_GLEAN_C1.md`](../../project/history/milestones/m0/RAPPORT_GLEAN_C1.md), [`COMPARATIF_BACKENDS.md`](../../project/history/milestones/m0/COMPARATIF_BACKENDS.md) ; évolution de backend sur mesure : [ADR 0025](../../project/history/adr/0025-measurement-gated-storage-backend-evolution.md).
- Remplace : [DATA-0081](../../project/history/adr/DATA-0081-port-de-connaissance-et-persistance-des-snapshots-budget-memoire-des-vues.md), qui a remplacé [DATA-0078](../../project/history/adr/DATA-0078-port-de-connaissance-et-persistance-des-snapshots-plafonds-de-taille.md), [DATA-0066](../../project/history/adr/DATA-0066-port-de-connaissance-et-persistance-des-snapshots.md), [ADR 0003](../../project/history/adr/0003-glean-behind-code-knowledge-store.md), [ADR 0023](../../project/history/adr/0023-decomposed-local-snapshot-persistence.md) et [ADR 0046](../../project/history/adr/0046-format-de-snapshot-v3-chaines-utf8.md). Reprend aussi les règles durables de l'[ADR 0047](../../project/history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md).
