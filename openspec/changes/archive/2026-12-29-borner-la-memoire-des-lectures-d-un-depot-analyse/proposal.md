## Why

Constats AUD-SEC-24 et AUD-SEC-26 (audit, 27 décembre 2026, relus au commit `010973bbd`). Un dépôt analysé est une donnée non fiable. Deux
lectures bornent un nombre d'éléments, mais pas la mémoire que ces éléments coûtent :

- l'activité Git garde les textes choisis par l'auteur (sujets, noms, chemins) sans borne de longueur, et le message brut de chaque commit parcouru (`minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:116-160`, `:483-490`) ;
- la lecture d'un extrait de source crée un objet par ligne : la limite de 16 Mio du fichier ne borne pas le coût en mémoire (`minos-application/src/main/java/com/minos/context/LocalSourceReader.java:204-225`).

La limite de 8 Mio des réponses MCP s'applique après coup, une fois la mémoire dépensée. Un dépôt peut donc épuiser le tas de MINOS.

## What Changes

Type : sécurité (disponibilité).

- L'activité Git borne la longueur de chaque texte et le total retenu. Toute coupe se déclare : limitation nouvelle `COMMIT_TEXT_TRUNCATED`, ou limitations existantes pour les chemins, fichiers et zones.
- Le message brut d'un commit n'est en mémoire que le temps de traiter ce commit.
- La lecture de chaque commit a un coût borné, et celle de l'historique un total. Au-delà, elle s'arrête et le déclare (`DIFF_SCAN_TRUNCATED` pour un commit, `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT` pour l'historique).
- Un commit dont l'auteur ou la date sont illisibles n'empêche plus l'analyse : limitation nouvelle `COMMIT_IDENTITY_UNREADABLE`.
- Un sujet trop long est coupé entre deux mots : une adresse n'est jamais coupée en deux, donc le masque du MCP continue de la reconnaître.
- La lecture d'un extrait garde un seul texte et la position de ses lignes. Aucune sortie ne change et aucun fichier accepté aujourd'hui n'est refusé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : cinq exigences ajoutées (texte retenu borné, message brut libéré, coupe du sujet entre deux mots, coût de lecture borné, identité illisible).
- `surfaces-publiques` : une exigence ajoutée (mémoire d'une lecture de source).

## Hors périmètre

- Les règles du masque d'identité, modifiées par `prouver-les-bornes-et-le-masque-des-sorties`.
- Un plafond de lignes par fichier : inutile une fois le coût par ligne réduit (design, D5).
- Les bornes existantes : 200 000 commits parcourus, 10 000 rendus, 2 000 entrées par diff, 16 Mio par source, 8 Mio par réponse MCP.
- Rattraper une `OutOfMemoryError` : la correction évite de l'atteindre.
- Nouvelles options pour régler ces bornes.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucune longueur n'est bornée dans l'activité Git | [Existant vérifié] | `GitIntelligenceService.java:150-158`, `:298-310` |
| JGit garde le message brut des commits parcourus tant que rien ne le libère | [Existant vérifié] par essai (JGit 7.8.1) | design, « Performance et mesure » |
| Les chemins distincts d'une zone ne sont pas comptés dans le budget | [Existant vérifié], relevé en rédigeant | `GitIntelligenceService.java:533-549` |
| Un objet par ligne lue | [Existant vérifié] | `LocalSourceReader.java:204-225` |
| Valeurs des bornes (1 024, 256, 4 096 caractères ; 16 Mi pour les textes de commit, 32 Mi pour le suivi) | [Décision] de conception, modifiables | design, D1 |

## Impact

- **Modules du reactor** : `minos-integration-git`, `minos-application` ; tests de `minos-mcp` et `minos-app` ; sources de test de `minos-engine` (`BoundedChildJvm`, lanceur commun des JVM filles).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : `git-activity`, API multi-dépôts, `minos_git_activity`, activité par module : deux valeurs de plus possibles dans `limitations`, textes très longs coupés. Recherche de code, `minos_source` et contexte : sorties identiques. IntelliJ et NEXUS : aucun.
- **ADR** : aucun nouveau. SEC-0083 (ouverture de confiance) inchangé. DATA-0019 respecté : le décompte des auteurs garde l'adresse réelle en interne, sans empreinte.
- **Gates à rejouer** : `scripts/quality/check-remote-distributed-consistency.py`, `scripts/architecture/check-private-io.py`, `scripts/architecture/check-module-boundaries.py`. Aucun scope JaCoCo ne couvre les deux classes.
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : dossiers `analyse-git.md` et `surfaces-publiques.md`, `docs/developer/multi-repo-git.md`, `docs/user/release-notes/unreleased.md`.
- **Dépendances** : après `prouver-les-bornes-et-le-masque-des-sorties`, dont les tests gardent le masque du MCP. Jamais en même temps que `refuser-un-depot-git-au-format-sha-256`, qui touche l'ouverture du dépôt et le même dossier `analyse-git.md`.

## Questions ouvertes

Aucune.
