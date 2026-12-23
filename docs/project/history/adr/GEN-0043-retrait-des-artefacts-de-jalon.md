---
id: GEN-0043
title: "Politique de retrait des scripts et workflows de jalon"
domain: general
rules: false
files: ["scripts/**", ".github/workflows/**"]
---

# Politique de retrait des scripts et workflows de jalon

> **Archivé le 2026-12-23** : reclassé : règle de maintenance des scripts et des workflows, pas une décision d'architecture. Elle est en vigueur dans [`docs/developer/milestone-artifacts.md`](../../../developer/milestone-artifacts.md). Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Reclassé
- **Date** : 2026-09-28
- **Remplacé par** : [`docs/developer/milestone-artifacts.md`](../../../developer/milestone-artifacts.md)

## Context

Un jalon est une étape de développement numérotée de MINOS, de `M0` à `M29`. Chaque jalon et chaque campagne de correction laisse des scripts de contrôle et de qualification dans le dépôt. Sans règle de retrait, personne ne sait lesquels protègent encore quelque chose.

Chercher le nom d'un script dans le dépôt ne suffit pas à répondre, pour deux raisons :

- **Exécution indirecte.** Un script de contrôle (un « gate ») peut en lancer d'autres par sous-processus. Ils s'exécutent à chaque PR sans qu'aucun workflow les nomme.
- **Gel par assertion.** Un gate peut exiger qu'un script voisin existe avec un contenu précis, sans jamais l'exécuter. Ce script n'est ni mort ni vraiment vivant : le retirer casse le gate, mais rien ne vérifie qu'il fonctionne.

Un second problème touche la solidité des gates. Un gate qui cherche une phrase exacte dans un fichier casse à chaque reformulation légitime, même quand l'invariant qu'il protège est respecté.

### Critères de décision

1. Aucun invariant ne perd le contrôle qui le protège. Ce critère prime.
2. L'état de chaque artefact de jalon se lit sans enquête.
3. Un artefact retiré reste retrouvable.

### Alternatives

Analyse du 2026-12-22 : les sources de septembre 2026 ne consignent pas d'autre option étudiée.

- **Laisser tous les artefacts en place** — un gate vivant resterait impossible à distinguer d'un script mort sans refaire un inventaire complet.
- **Supprimer tout ce qui porte un numéro de jalon** — des gates exécutés à chaque PR, et des scripts dont un gate exige le contenu, disparaîtraient avec les scripts morts.

## Decision

**Statut : acceptée (2026-09-28).** Origine : constat G3 de l'audit de septembre 2026.

Chaque artefact de jalon a un état explicite, et il n'est retiré que lorsque son invariant est protégé autrement.

### 1. Trois états possibles pour un artefact de jalon

- **Permanent** : il applique un invariant toujours pertinent et la CI l'exécute, directement ou par un autre gate vivant. Il rejoint `scripts/quality/`, `scripts/architecture/` ou `scripts/docs/` sous un nom sans numéro de jalon. Son ancien chemin est corrigé partout où il est invoqué : workflow, script appelant, documentation.
- **Gelé par assertion** : il n'est pas exécuté, mais un gate permanent vivant exige son existence et son contenu exact. Il **reste en place** tant que ce gate n'a pas été réécrit pour ne plus en dépendre. L'inventaire le marque comme tel, avec le gate qui le gèle, pour qu'un chantier explicite puisse remplacer l'assertion par un contrôle du comportement réel.
- **Archivé** : il n'est ni exécuté, même indirectement, ni gelé par assertion. Il est déplacé sous `scripts/history/<jalon>/`, ou supprimé quand l'archive n'apporterait rien, comme un README qui décrit un outillage lui-même archivé. L'historique Git du chemin d'origine fait foi. Toute référence documentaire restante pointe vers le nouvel emplacement ou est marquée comme historique.

### 2. Règles de retrait et d'ajout

- Un gate permanent ne porte jamais de numéro de jalon (`mNN`) dans son nom de fichier ni dans son répertoire.
- Un artefact de jalon est retiré, donc archivé ou reclassé permanent, quand son jalon est clos **et** que son invariant est couvert par un gate permanent. Les deux conditions vont ensemble. Si rien ne couvre l'invariant d'un jalon clos, le gate n'est pas perdu : il est renommé sous `scripts/quality/`, `scripts/architecture/` ou `scripts/docs/`.
- Un nouveau script de jalon s'ajoute avec sa condition de retrait, écrite dans le même commit : le gate permanent qui le remplacera, ou la raison pour laquelle il reste un outil de rejeu manuel (`workflow_dispatch`) plutôt qu'un gate de PR.
- Un outil de rejeu manuel, par exemple une qualification lancée à la demande par `historical-qualification.yml`, est un choix explicite et documenté, pas un orphelin. Il garde son numéro de jalon si le rejeu est propre à ce jalon. Il reste atteignable depuis un point d'entrée de CI référencé, pas seulement depuis la documentation.

### 3. Un gate s'ancre sur un invariant, pas sur une phrase

Pour tout gate écrit ou modifié :

- **S'ancrer sur le comportement ou la structure, pas sur la formulation.** Préférer un test qui exécute le code et observe son effet, ou qui lit une structure nommée. Par exemple, `read_job_block` de `check-audit-remediation-v2.py` extrait un bloc YAML par son nom au lieu de chercher une phrase dans tout le fichier.
- **Échouer si la cible est introuvable, jamais réussir par défaut.** Un gate qui traite un fichier ou un bloc absent comme « rien à vérifier » transforme une suppression en trou silencieux. C'est interdit pour tout gate, présent ou futur.

### 4. Garde-fou

`scripts/quality/check-milestone-artifact-references.py`, ou un contrôle équivalent, échoue quand un script versionné sous `scripts/` n'est référencé par rien. Une référence valable est un workflow (exécution directe, condition `if:` ou chemin filtré), un autre script que la CI exécute (exécution ou assertion), la documentation, ou une liste explicite d'archives assumées. Le contrôle tourne une seule fois dans la CI. Son auto-test prouve au moins qu'un script fictif non référencé le fait échouer, et qu'un script référencé par chacune de ces voies le laisse passer.

Périmètre : les scripts de `scripts/` et les workflows de `.github/workflows/`. Hors périmètre : la réécriture des gates qui gèlent un script, l'historique figé de `scripts/history/`.

## Do's and Don'ts

### Do

- Chercher les exécutions par sous-processus et les assertions sur le contenu avant de déclarer un script mort.
- Écrire la condition de retrait d'un script de jalon dans le commit qui l'ajoute.
- Faire échouer un gate dont le fichier ou le bloc visé est introuvable.
- Lancer un workflow de jalon par `workflow_dispatch` seulement.

### Don't

- Ne pas mettre `mNN` dans le nom ou le répertoire d'un gate permanent, ni dans un identifiant de production.
- Ne pas retirer un artefact parce que son jalon est clos, sans gate permanent qui couvre son invariant.
- Ne pas déplacer ni supprimer un script gelé avant d'avoir réécrit le gate qui l'exige.
- Ne pas ancrer un nouveau gate sur une phrase de documentation.

## Consequences

### Positive

- Un script présent hors de `scripts/history/` a une raison d'être vérifiable.
- Le nom d'un gate permanent dit ce qu'il protège, pas quand il a été écrit.
- La suppression accidentelle d'une cible se voit, au lieu de désactiver un contrôle.

### Negative

- Reclasser un gate oblige à corriger dans le même commit chaque script, workflow et page qui le cite.
- Des scripts gelés par assertion (`run-final.ps1` et `run-final.sh`, scripts `*-e2e.py`, bootstrap de M24) restent en place sans être exécutés. Leur réécriture est un chantier distinct.

### Risks

- Un script gelé peut décrire une réalité qui a changé sans que personne le remarque. La politique rend ces scripts visibles, elle ne les répare pas.
- `M26RuntimeFixture.java` et `M27HostedFixture.java` n'appartiennent à aucun module Maven et ne sont compilés que par un script gelé. Ils suivent le sort de ce script.

### Réversibilité

Un script archivé se restaure depuis `scripts/history/` ou l'historique Git, sans point de non-retour. Abandonner la politique ne casse aucun produit livré, mais l'état de chaque artefact devrait être rétabli par un inventaire.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-milestone-artifact-references.py` et son `--self-test` (job `invariants`) : aucun script sans référence (§ 4).
- `scripts/quality/check-ci-wiring.py` (job `invariants`) : lit la structure des workflows et échoue sur une cible introuvable (§ 3).
- `scripts/quality/check-milestone-identifiers.py` et son `--self-test` (job `invariants`) : aucun numéro de jalon dans un nom de fichier, un identifiant Java ou Kotlin, une classe citée par un descripteur XML ou `META-INF/services`, ou une variable `MINOS_*` d'un script PowerShell, sous `minos-*/src/main`. La liste `KNOWN_MILESTONE_IDENTIFIERS` est vide et ne peut que rétrécir ; une entrée périmée ou un fichier illisible échoue. Ne sont pas couverts : les chaînes publiques versionnées, les commentaires, les tests, les portées JaCoCo et les sorties des gates.
- `GEN-0043-retrait-des-artefacts-de-jalon.rules.ts`, lancée par `archgate check`, hors CI. Aucun gate Python ne fait ces deux contrôles :
  - `permanent-gates-carry-no-milestone-number` refuse un numéro de jalon dans un chemin de `scripts/quality/`, `scripts/architecture/` ou `scripts/docs/`, ou dans une entrée d'`ACTIVE_MILESTONE_GATES` de `scripts/remediation/check-post-mne.py` ;
  - `milestone-workflows-are-manual-replays` refuse un workflow de jalon lancé autrement que par `workflow_dispatch`.

### Manual Enforcement

- Un gate nouveau ou modifié s'ancre sur une structure ou un comportement, et échoue si sa cible manque.
- Un nouveau script de jalon porte sa condition de retrait.

## References

- Changement OpenSpec : `retirer-les-jalons-des-identifiants` (extension aux identifiants de production).
- Audit : [`AUDIT-2026-09.md`](../../audits/archive/2026-09/AUDIT-2026-09.md) (constat G3) ; inventaire et preuves : [`CI-HYGIENE-SUIVI.md`](../../audits/archive/2026-09/CI-HYGIENE-SUIVI.md).
- Mise en œuvre et liste des artefacts traités : [fiche GEN-0043](mise-en-oeuvre/GEN-0043.md).
