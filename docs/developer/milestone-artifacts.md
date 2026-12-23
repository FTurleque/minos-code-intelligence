# Scripts et workflows de jalon : règle de retrait

Un jalon est une étape de développement numérotée de MINOS, de `M0` à `M29`. Chaque jalon et chaque campagne de correction laisse des scripts de contrôle et de qualification dans le dépôt. Cette page dit dans quel état se trouve chacun, quand le retirer, et comment écrire un gate qui dure.

La règle porte sur les scripts de `scripts/` et les workflows de `.github/workflows/`. Elle ne couvre ni la réécriture des gates qui gèlent un script, ni l'historique figé de `scripts/history/`.

## Avant de déclarer un script mort

Chercher son nom dans le dépôt ne suffit pas :

- **Exécution indirecte.** Un script de contrôle (un « gate ») peut en lancer d'autres par sous-processus. Ils s'exécutent à chaque PR sans qu'aucun workflow les nomme.
- **Gel par assertion.** Un gate peut exiger qu'un script voisin existe avec un contenu précis, sans jamais l'exécuter. Le retirer casse le gate, mais rien ne vérifie qu'il fonctionne.

## Trois états possibles

- **Permanent** : il applique un invariant toujours pertinent et la CI l'exécute, directement ou par un autre gate vivant. Il vit dans `scripts/quality/`, `scripts/architecture/` ou `scripts/docs/` sous un nom sans numéro de jalon. Un reclassement corrige son ancien chemin partout où il est invoqué : workflow, script appelant, documentation.
- **Gelé par assertion** : il n'est pas exécuté, mais un gate permanent vivant exige son existence et son contenu exact. Il **reste en place** tant que ce gate n'a pas été réécrit pour ne plus en dépendre. L'inventaire le marque comme tel, avec le gate qui le gèle, pour qu'un chantier explicite puisse remplacer l'assertion par un contrôle du comportement réel.
- **Archivé** : il n'est ni exécuté, même indirectement, ni gelé par assertion. Il est déplacé sous `scripts/history/<jalon>/`, ou supprimé quand l'archive n'apporterait rien, comme un README qui décrit un outillage lui-même archivé. L'historique Git du chemin d'origine fait foi. Toute référence documentaire restante pointe vers le nouvel emplacement ou est marquée comme historique.

## Règles de retrait et d'ajout

- Un gate permanent ne porte jamais de numéro de jalon (`mNN`) dans son nom de fichier ni dans son répertoire. Un identifiant de production non plus.
- Un artefact de jalon est retiré, donc archivé ou reclassé permanent, quand son jalon est clos **et** que son invariant est couvert par un gate permanent. Les deux conditions vont ensemble. Si rien ne couvre l'invariant d'un jalon clos, le gate n'est pas perdu : il est renommé sous `scripts/quality/`, `scripts/architecture/` ou `scripts/docs/`.
- Un nouveau script de jalon s'ajoute avec sa condition de retrait, écrite dans le même commit : le gate permanent qui le remplacera, ou la raison pour laquelle il reste un outil de rejeu manuel (`workflow_dispatch`) plutôt qu'un gate de PR.
- Un outil de rejeu manuel, par exemple une qualification lancée à la demande par `historical-qualification.yml`, est un choix explicite et documenté, pas un orphelin. Il garde son numéro de jalon si le rejeu est propre à ce jalon. Il reste atteignable depuis un point d'entrée de CI référencé, pas seulement depuis la documentation. Un workflow de jalon ne se lance que par `workflow_dispatch`.

## Un gate s'ancre sur un invariant, pas sur une phrase

Un gate qui cherche une phrase exacte casse à chaque reformulation légitime, même quand l'invariant qu'il protège est respecté.

- **S'ancrer sur le comportement ou la structure, pas sur la formulation**, pour tout gate écrit ou modifié. Préférer un test qui exécute le code et observe son effet, ou qui lit une structure nommée. Par exemple, `read_job_block` de `check-audit-remediation-v2.py` extrait un bloc YAML par son nom au lieu de chercher une phrase dans tout le fichier.
- **Échouer si la cible est introuvable, jamais réussir par défaut.** Un gate qui traite un fichier ou un bloc absent comme « rien à vérifier » transforme une suppression en trou silencieux. C'est interdit pour tout gate, présent ou futur.

## Contrôles

Tous s'exécutent dans le job `invariants`, avec leur auto-test :

- `scripts/quality/check-milestone-artifact-references.py` échoue quand un script versionné sous `scripts/` n'est référencé par rien. Une référence valable est un workflow (exécution directe, condition `if:` ou chemin filtré), un autre script que la CI exécute (exécution ou assertion), la documentation, ou une liste explicite d'archives assumées. Le contrôle tourne une seule fois dans la CI. Son auto-test prouve au moins qu'un script fictif non référencé le fait échouer, et qu'un script référencé par chacune de ces voies le laisse passer.
- `scripts/quality/check-milestone-identifiers.py` refuse un numéro de jalon dans un nom de production, dans un gate permanent (y compris ceux que `check-post-mne.py` lance par sous-processus), et tout workflow de jalon lancé autrement que par `workflow_dispatch`. Détail : [Gates qualité](quality-gates.md#garde-des-numéros-de-jalon-dans-les-noms-de-production-check-milestone-identifierspy).
- `scripts/quality/check-ci-wiring.py` lit la structure des workflows et échoue sur une cible introuvable.

La revue vérifie le reste : un gate nouveau ou modifié s'ancre sur une structure ou un comportement, et un nouveau script de jalon porte sa condition de retrait.

## Limites connues

- Des scripts gelés par assertion (`run-final.ps1` et `run-final.sh`, scripts `*-e2e.py`, bootstrap de M24) restent en place sans être exécutés. Ils peuvent décrire une réalité qui a changé : cette règle les rend visibles, elle ne les répare pas.
- `M26RuntimeFixture.java` et `M27HostedFixture.java` n'appartiennent à aucun module Maven et ne sont compilés que par un script gelé. Ils suivent le sort de ce script.

Origine et artefacts traités : [ADR archivé GEN-0043](../project/history/adr/GEN-0043-retrait-des-artefacts-de-jalon.md) et sa [fiche de mise en œuvre](../project/history/adr/mise-en-oeuvre/GEN-0043.md).
