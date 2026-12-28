## Why

Sous Windows, lire les fichiers d'un projet par l'ouverture confinée coûte environ 60 fois plus qu'une lecture directe.
Pour chaque fichier, `ConfinedFileOpener` contrôle deux fois chaque répertoire parent, et chaque contrôle résout le chemin
réel du répertoire (`minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java:306-319`). L'indexation paie ce coût
avant et après chaque exécution, et `minos_snapshot_freshness` à chaque lecture : 37 à 72 s pour 4 098 fichiers, contre
moins de 2 s sous Linux.

Mesure du 26 décembre 2026 sur 4 337 fichiers de profondeur moyenne 5,7 : 20,4 s et 19,5 s par l'ouverture actuelle,
3,1 s et 3,5 s sans cette résolution, 0,3 s en lecture directe.

## What Changes

Type : correction de performance, avec une règle de refus ajoutée sous Windows. Aucune signature publique ne change.

- Le contrôle d'un répertoire parent garde la lecture de ses attributs sans suivre de lien, et ne résout plus son chemin réel.
- La résolution du chemin réel du fichier, canal ouvert, reste : elle suit les liens et compare à la racine.
- Règle ajoutée : sous Windows, un segment de chemin que le système réécrit (fin par un point ou une espace) est refusé avant tout accès au disque sous la racine.
- Restent refusés : lien, jonction, objet spécial ou fichier à la place d'un parent, sortie de la racine, parent encore remplacé au second contrôle. L'identité des parents n'est toujours pas prouvée sous Windows, limite que déclare la classe.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `stockage-prive-et-secrets` : trois exigences ajoutées (coût en résolutions de chemin ; refus des parents ; refus des segments réécrits).

## Hors périmètre

- La stratégie par descripteurs de répertoire (Linux), inchangée.
- Un cache des répertoires déjà contrôlés : il garderait un verdict pendant qu'un répertoire peut être remplacé.
- Une preuve d'identité des répertoires par descripteur sous Windows, que la classe déclare ne pas offrir.
- L'ouverture hors racine (`openRegularFileNoFollow`), qui ne parcourt pas de parents.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Chaque parent est contrôlé deux fois, avec une résolution de chemin réel à chaque fois | [Existant vérifié] | `ConfinedFileOpener.java:269-304`, `:306-319` |
| La résolution du parent ne suit pas les liens (`NOFOLLOW_LINKS`) | [Existant vérifié] | même fichier, `:315` |
| Un lien, une jonction ou un objet spécial est refusé par les attributs, avant cette résolution | [Existant vérifié] | même fichier, `:312-314` ; `ConfinedFileOpenerWindowsJunctionTest` |
| Le chemin réel du fichier, liens suivis, est comparé à la racine canal ouvert | [Existant vérifié] | même fichier, `:296-298` |
| Sans la résolution des parents, le temps passe de 20 s à 3 s | [Existant vérifié] | mesure du 26 décembre 2026, voir le design |
| Accélérer sans affaiblir le contrôle | [Décision] | propriétaire, 2026-12-26 |
| Refuser les segments que Windows réécrit | [Décision] | pilote de la campagne, 2026-12-27 |

## Impact

- **Modules du reactor** : `minos-engine` (`com.minos.io`).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun format de sortie ne change ; l'indexation et `minos_snapshot_freshness` sont plus rapides sous Windows. Un projet Windows qui contient un nom finissant par un point ou une espace ne s'indexe pas, sauf si `.minosignore` exclut ce fichier.
- **ADR** : aucun nouveau ; SEC-0061 et SEC-0070 restent respectés, aucune garantie déclarée ne change.
- **Gates à rejouer** : `scripts/remediation/check-p0-p2.py` (deux littéraux de `ConfinedFileOpener.java`), `scripts/architecture/check-private-io.py`.
- **Plateformes** : Windows accéléré, avec la règle ajoutée ; Linux inchangé.
- **Documentation durable et diagrammes** : dossier `stockage-prive-et-secrets.md`, durée écrite dans `docs/user/mcp.md`, `docs/user/release-notes/unreleased.md`.

## Limite déclarée

Si la racine contient elle-même un volume monté dans un dossier et qu'un répertoire du projet est traversable mais non
listable, l'ouverture échoue aujourd'hui par un refus d'accès et pourrait réussir ensuite. Le fichier reste sous la racine
et lisible par le compte : ce n'est pas une évasion. Cas déduit du code du JDK, non exécuté.

## Questions ouvertes

Aucune.
