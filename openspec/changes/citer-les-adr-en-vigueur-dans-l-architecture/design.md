# Design

**Profil :** complet, parce qu'un gate et son câblage dans la CI sont ajoutés. La correction d'ARCH-0072 est de la prose.

## Contexte

Motivation : `proposal.md` (Why). Les ADR en vigueur vivent dans `docs/architecture/adr/`, les autres dans
`docs/project/history/adr/`, dont l'index donne le remplaçant de chacun.

## État vérifié au HEAD

Commit relu : 010973bbd. Relevé par un script qui applique la règle de D2.

| Fait | Preuve |
|---|---|
| Citations d'archivés : 02 (20), 04 et 08 (13 chacune), 03 et 07 (5), 05 (4), 01 et 10 (3), 06 (2), 12 (1) | `docs/architecture/arc42/` |
| Autres : `c4-component-application.md`, `c4-context.md`, `deployment-native.md` (3), `seq-mcp-startup.md`, `application/component-modules-et-dependances.md` (2 ; la seconde page dans l'énumération « ADR 0022, 0042, 0044 »), `c4-container.md`, `seq-erreur-provider.md` (1) | `docs/architecture/diagrams/` |
| Citations légitimes : cinq, dans trois fichiers ; total 89 (69 dans arc42, 15 dans les vues, 5 ici) | tableau de D3 |
| Aucune citation d'archivé ni forme courte dans `.claude/` | même relevé |
| Aucun gate ne lit les numéros | `scripts/docs/check-archived-change-links.py` : liens et ancres seulement |
| Règle écrite : chercher chaque numéro archivé | `.claude/rules/adr.md:48-52` |
| « Seuls […] `run-final.ps1` le lancent, aucun workflow » | `docs/architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md:170` |
| Le job `invariants` lance ce gate par son auto-test, et par `check-post-mne.py` | `.github/workflows/pr-ci.yml:367`, `:311` ; `scripts/remediation/check-post-mne.py:64-65` |
| Formulation déjà employée pour un gate voisin | `docs/architecture/adr/BE-0089-…` ligne 132 |

Remplaçants d'après l'index des archives, à confirmer affirmation par affirmation :

| Archivé | Remplaçant | Archivé | Remplaçant |
|---|---|---|---|
| 0001, 0002 | ARCH-0064 | 0033, 0041 | SEC-0070 |
| 0003, 0023, 0025, 0046 | DATA-0066, archivé à son tour : suivre jusqu'à DATA-0085 | 0035 | SEC-0071 |
| 0004, 0005 | GEN-0067, archivé à son tour : suivre jusqu'à GEN-0077 | 0036 | SEC-0070, SEC-0071 ou ARCH-0072 selon le paragraphe |
| 0021, 0037 | ARCH-0069 | 0045 | `.claude/rules/java-production.md` |
| 0022, 0044, 0055 | ARCH-0068 | 0032 | BE-0065 |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Règle écrite sans contrôle | `.claude/rules/adr.md` | aucun gate | ce changement |
| Citation fausse, pas seulement périmée | 02:CO-3 attribue la plateforme Windows à l'ADR 0035, sur le mode équipe | contenu de cet ADR | retrouver la vraie source ou retirer la référence |
| Gate dit absent de la CI, et liste des jalons incomplète (M22 à M24) | ARCH-0072:170 | `pr-ci.yml` ; `scripts/m25/` et `scripts/m26/`, `run-final` | clarifier |
| Texte « ADR 0041 » exigé par un gate | `scripts/docs/product-facts.py:151`, `:204`, `:234`, `:246` | archives | hors périmètre, limite déclarée |

## Exigences couvertes

- `controles-de-fusion` › Un document d'architecture ne cite un ADR archivé que par exception nommée : D1, D2, D3.
- `controles-de-fusion` › Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture : D2.

## Objectifs et non-objectifs

Objectif : une citation mène à la décision en vigueur. Non-objectif : prouver que l'ADR cité porte l'affirmation ; la
relecture le fait, tâche 2.1.

## Responsabilités et frontières des composants

Le gate lit des noms de fichiers et du texte, avec la bibliothèque standard et `gate_cli.repository_files`, qui ignore les
arbres de travail imbriqués. Il ne lit pas la table de remplacement : proposer un remplaçant automatique serait faux pour
0036 et 0045. ARCH-0068 n'est pas concerné.

## Modèle de domaine et invariants

En vigueur et archivés sont deux ensembles de numéros non vides et disjoints. Une exception est un triplet (fichier,
numéro, raison).

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable : le cycle de vie d'un ADR ne change pas.

## Contrats d'interface

- Commande : `python scripts/docs/check-adr-citations.py [--root <dossier>]`, code 0 ou 1, erreurs sur stderr au format des
  gates de `gate_cli.py`.
- Formes lues : `ADR NNNN`, `ADR-NNNN` et `<préfixe>-NNNN` pour un préfixe présent dans le registre ou les archives, suivies
  d'une énumération éventuelle (« , 0042 », « et 0044 », « –0054 »).
- Non lus : les numéros écrits sans mot « ADR » ni préfixe, les bornes intermédiaires d'un intervalle.
- Un chemin de fichier archivé, qui ne porte ni « ADR » ni préfixe devant son numéro, n'est pas une citation ; un chemin de
  fichier préfixé l'est, et son identifiant est alors exact.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Non applicable : aucune donnée non fiable, aucun processus lancé ; chemins relatifs dans les messages.

## Erreurs et reprise

Toutes les citations refusées sont listées en une exécution. Un dossier illisible échoue.

## Observabilité

Ligne de succès avec le nombre de fichiers, de citations et d'exceptions : zéro citation lue est un échec.

## Performance et mesure

Non applicable : une centaine de fichiers Markdown.

## Compatibilité, migration et retour arrière

Archiver un ADR obligera à corriger ses citations dans la même PR : c'est la règle actuelle. Retour arrière : retirer le gate
et ses deux étapes.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Que lit le contrôle des citations d'ADR ? | Qualité et gouvernance, documentation | `controles-de-fusion` › les deux exigences | vue existante « Comment les documents, leurs liens et leurs preuves sont-ils tenus au dépôt ? » du dossier `controles-de-fusion`, complétée par le gate |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un gate, la vue d'activité la remplace | — | — | — |
| Activité ou décision | flowchart (activité) | Quand une citation est-elle refusée ? | Qualité et gouvernance | `controles-de-fusion` › les deux exigences | nouvelle vue du dossier `controles-de-fusion` |
| Domaine | classDiagram (UML) | Non applicable : aucun type public | — | — | — |
| États | stateDiagram-v2 (UML) | Non applicable : aucun statut ne change | — | — | — |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit | — | — | — |
| Packages | flowchart (packages) | Non applicable : aucun module Java | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune surface du produit | — | — | — |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus | — | — | — |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | — | — | — |

### Que lit le contrôle des citations d'ADR ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Un document
d'architecture ne cite un ADR archivé que par exception nommée ; Un ADR en vigueur se cite par son identifiant complet dans
les documents d'architecture

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    JOB["pr-ci.yml, job invariants"]
    G["check-adr-citations.py (cible)"]
    T["test_check_adr_citations.py (cible)"]
    CLI["gate_cli.py"]
    REGLES[".claude : règles, agents, skills"]
  end
  subgraph DOC["Documentation"]
    REG["docs/architecture/adr : en vigueur"]
    ARC["docs/project/history/adr : archivés"]
    PAGES["docs/architecture : pages et vues"]
  end
  JOB -.-> G
  JOB -.-> T
  T -.->|"arbres temporaires"| G
  G -.->|"racine, rapport, fichiers"| CLI
  G -.->|"noms de fichiers"| REG
  G -.->|"noms de fichiers"| ARC
  G -.->|"citations"| PAGES
  G -.->|"citations"| REGLES
```

Le registre et les archives se lisent par leurs noms de fichiers : leur contenu reste gardé par GEN-0088.

### Quand une citation est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux mêmes

```mermaid
flowchart TD
  D(["Lecture"]) --> V{"Registre, archives et pages non vides ?"}
  V -->|"non"| KO(["Refus : fichier, ligne, numéro"])
  V -->|"oui"| N{"Pour chaque citation : où est le numéro ?"}
  N -->|"nulle part"| KO
  N -->|"archives"| X{"Exception nommée avec raison ?"}
  X -->|"non"| KO
  X -->|"oui"| OK(["Acceptée"])
  N -->|"registre"| P{"Préfixe présent et exact ?"}
  P -->|"non"| KO2(["Refus : identifiant attendu"])
  P -->|"oui"| OK
  OK --> F{"À la fin : une exception n'a servi à rien ?"}
  F -->|"oui"| KO
  F -->|"non"| S(["Conforme"])
```

## Décisions

### D1 — Périmètre : l'architecture et `.claude/`

[Proposition], retenue et réversible. Ce sont les documents qui guident une conception, humaine ou non. Écarté : tout
`docs/`, que contredirait le texte exigé par `product-facts.py`.

### D2 — Un gate pour les deux exigences

[Proposition], retenue. La même lecture décide des deux, et la forme complète rend un numéro vérifiable à la relecture.
Cherché : `check-archived-change-links.py` lit des liens, `check-capability-dossiers.py` des dossiers seulement ; aucun ne
porte cette règle.

### D3 — Exceptions nominatives, en cliquet

[Proposition], retenue. Liste de départ :

| Fichier | Numéros | Raison |
|---|---|---|
| `docs/architecture/README.md` | 0048, 0054 | annonce des propositions rejetées, avec lien vers les archives |
| `docs/architecture/README.md` | 0055 | dit quel ADR ARCH-0068 remplace |
| `docs/architecture/diagrams/capacites/controle-tenant-heberge.md` | 0035 | écart déclaré sur l'ADR remplacé |
| `docs/architecture/risks/register.md` | 0036 | titre d'un risque clos, historique |

### D4 — Pas de gate pour ARCH-0072

[Proposition], retenue. Une phrase isolée se corrige ; la clarification ne change pas la décision, ce que permettent les
règles du registre.

## Qualification des capacités

Aucune capacité du produit ne change.

## Risques et compromis

- Remplacement mécanique qui déforme une affirmation → tâche 2.1 : ouvrir l'ADR cité et y retrouver l'affirmation, sinon
  retirer la référence.
- Le texte autour d'un numéro contient un motif voisin (`UTF-0008`) → seuls les préfixes réels sont lus.

## Vérification

`python scripts/docs/test_check_adr_citations.py -v`, `python scripts/docs/check-adr-citations.py`,
`python scripts/quality/check-ci-wiring.py`, `python scripts/quality/check-java-ast-provider-consistency.py`,
`archgate check`, `python .claude/scripts/run_gates.py`. Non vérifié ici : que chaque remplaçant porte l'affirmation.

## Documentation durable à mettre à jour

Pages listées dans la proposition, ARCH-0072, `docs/developer/quality-gates.md`, `.claude/rules/adr.md` (nommer le gate),
dossier `controles-de-fusion` et nombre de diagrammes de l'index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un document d'architecture ne cite un ADR archivé que par exception nommée | Citation d'un ADR archivé | D2, activité | 1.1, 1.2 | à écrire |
| idem | Numéro inconnu | activité | 1.1, 1.2 | à écrire |
| idem | Exception | D3, activité | 1.1, 1.2 | à écrire |
| idem | Frontière du périmètre | D1 | 1.1, 1.2 | à écrire |
| idem | Registre ou archives absents | Erreurs et reprise | 1.1, 1.2 | à écrire |
| idem | Contrôle câblé | composants | 2.4 | `check-ci-wiring.py`, à exécuter |
| `controles-de-fusion` › Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture | Numéro sans préfixe | D2, activité | 1.1, 1.2 | à écrire |
| idem | Mauvais préfixe | D2 | 1.1, 1.2 | à écrire |
| idem | Identifiant complet | Contrats | 1.1, 1.2 | à écrire |
| idem | Dépôt conforme | composants | 2.3 | commande, à exécuter |

## Questions ouvertes

Aucune.
