# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DOC-06 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Deux versions dans la même page | `docs/user/installation.md:8` (24), `:14` et `:95` (21) |
| Second site périmé | `docs/developer/semantic-hybrid-intelligence.md:270` |
| Le gate ne lit aucune des deux pages | `MAVEN_DOCUMENTS` de `scripts/quality/check-toolchain-baseline.py` : statut, feuille de route, politique, méthode d'audit, page Docker, chaîne d'approvisionnement |
| Sa règle 15 lit le mot Temurin seul | `TEMURIN_MAJOR`, `scripts/quality/check-toolchain-baseline.py` |
| Mentions au bon majeur dans les autres pages candidates | `README.md:147`, `:172` ; `docs/user/production-installation.md:130` ; `docs/user/troubleshooting.md:38` ; `docs/user/docker-runtime.md:154` ; `docs/user/mcp.md:55` ; `docs/developer/README.md:132` ; `docs/developer/testing.md:22` ; `docs/developer/runtime-dynamic-intelligence.md:79` |
| Une page courante cite Java 24 comme fait passé | `docs/developer/quality-gates.md:57`, `:159` |
| Le gate passe au HEAD | `python scripts/quality/check-toolchain-baseline.py`, code 0, 50 places comparées |

La forme lue a été essayée par un script jetable sur ces pages : avec la garde de gauche de D2, elle ne signale que les deux sites à corriger. Sans elle, « scip-java 0.13.2 » (`docs/user/docker-runtime.md:144`) serait lu comme Java 0.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Version du JDK | `docs/user/installation.md:8` : 24 | `pom.xml` : 21 | groupe 1 |
| Site absent du constat | constat : une page | `docs/developer/semantic-hybrid-intelligence.md:270` | groupe 1 |

## Exigences couvertes

`socle-d-execution` › La version majeure de Java écrite dans les pages de prérequis est celle de la baseline : D1, D2, D3.

## Objectifs et non-objectifs

Objectif : une montée de baseline rougit tant que ces pages ne suivent pas. Non-objectif : lire toute la documentation, dont les faits datés citent d'anciennes versions à raison.

## Responsabilités et frontières des composants

Une règle 16 s'ajoute au gate, appelée depuis `check` comme `check_temurin_mentions`, avec sa propre liste. Elle réutilise les séparateurs déjà définis pour Temurin, mais pas sa garde de gauche, qui n'écarte pas le tiret. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, sécurité, observabilité, performance, migration : non applicables, le gate lit des fichiers versionnés et rend un verdict.

## Contrats d'interface

Refus : `<page>:<ligne>`, le majeur lu et celui du POM, code 1. Le message de succès compte les mentions en accord avec les autres places comparées.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelle référence chaque liste de documents suit-elle ? | Qualité et gouvernance, documentation | `socle-d-execution` › La version majeure de Java écrite dans les pages de prérequis est celle de la baseline | dossier `socle-d-execution`, vue « Quelle est la référence de chaque version, et qui doit s'y conformer ? » à compléter |
| Activité ou décision | flowchart (activité) | Quand une page de prérequis est-elle refusée ? | Qualité et gouvernance | la même | dossier `socle-d-execution`, vue « Comment le gate de baseline juge-t-il Java, les wrappers et la documentation ? » à compléter |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quelle référence chaque liste de documents suit-elle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `socle-d-execution` › La version majeure de Java écrite dans les pages de prérequis est celle de la baseline

```mermaid
flowchart LR
  POM["pom.xml : maven.compiler.release"]
  subgraph gate["check-toolchain-baseline.py"]
    R15["règle 15 : majeurs Temurin"]
    R16["règle 16 : majeurs JDK et Java (cible)"]
  end
  subgraph documents["Documentation courante"]
    MD["liste MAVEN_DOCUMENTS"]
    PD["liste des pages de prérequis (cible)"]
  end
  POM --> R15
  R15 --> MD
  POM -.->|"cible"| R16
  R16 -.->|"cible"| PD
```

Une page peut figurer dans les deux listes ; `docs/user/docker-runtime.md` est dans ce cas.

### Quand une page de prérequis est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : la même

```mermaid
flowchart TD
  D(["Page de la liste"]) --> E{"Page présente ?"}
  E -->|"non"| KO(["Refus : page, ligne, majeur attendu"])
  E -->|"oui"| M{"Nombre d'un ou deux chiffres après JDK ou Java ?"}
  M -->|"aucun"| OK(["Accepté"])
  M -->|"oui"| B{"Égal à la baseline ?"}
  B -->|"non"| KO
  B -->|"oui"| OK
```

Une page sans mention est acceptée : le gate ne demande pas d'écrire la version, seulement de ne pas en écrire une autre.

## Décisions

- **D1.** [Décision] Liste fermée propre à cette règle : `README.md`, `docs/user/installation.md`, `production-installation.md`, `troubleshooting.md`, `docker-runtime.md`, `mcp.md`, et dans `docs/developer/` : `README.md`, `testing.md`, `runtime-dynamic-intelligence.md`, `semantic-hybrid-intelligence.md`. Écarté : étendre `MAVEN_DOCUMENTS`, qui soumettrait ces pages à trois autres règles. Écartées aussi : `docs/user/intellij-plugin.md`, qui parle du Java du plugin, `docs/user/nexus.md`, du Java de NEXUS, et `benchmarks/scalability/README.md`, un banc interne qui renvoie à la politique de toolchain.
- **D2.** [Décision] « JDK » ou « Java » précédé d'une lettre, d'un chiffre ou d'un tiret n'est pas lu : `scip-java` est un outil. Un nombre derrière une ponctuation, une parenthèse ou un crochet n'est pas lu, et une énumération « Java 21 ou 25 » n'est lue que pour son premier majeur : limites déclarées dans la docstring.
- **D3.** [Décision] La règle ne distingue pas le JDK du produit de celui du projet analysé. Aucune page de la liste n'écrit aujourd'hui un majeur pour ce dernier ; le jour où l'une le ferait, le gate la signalera et la phrase sera tranchée à ce moment.

Primitives cherchées : les motifs `MARKS`, `GAP` et `NO_MAJOR` du gate couvrent les séparateurs ; aucune dépendance nouvelle.

## Qualification des capacités

Qualifiée quand l'auto-test est vert sous Linux par la CI et sous Windows en local.

## Risques et compromis

Une baseline du plugin différente de celle du produit rendrait fausse une mention du plugin dans ces pages → aucune mention de ce genre aujourd'hui, et le refus nommera la ligne.

## Vérification

`python scripts/quality/test_check_toolchain_baseline.py`, `python scripts/quality/check-toolchain-baseline.py`, puis `python .claude/scripts/run_gates.py --fast` ; la série complète est rejouée sur le résultat intégré de la campagne.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/socle-d-execution.md`, `docs/developer/quality-gates.md`, docstring du gate, les deux pages corrigées, et la liste des contrôles automatiques de GEN-0077 : « règle 16 : un majeur écrit après « JDK » ou « Java » dans la liste fermée des pages de prérequis vaut `N` ».

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `socle-d-execution` › La version majeure de Java écrite dans les pages de prérequis est celle de la baseline | Majeur périmé | D1, activité | 1.1, 1.2 | `scripts/quality/test_check_toolchain_baseline.py` : `test_a_stale_major_is_refused_and_the_baseline_accepted_in_the_same_writing`, `test_a_major_on_the_next_line_is_named_by_its_own_line`, `test_every_page_of_the_list_is_read`, `test_a_copy_of_the_installation_page_on_another_major_is_refused` |
| idem | Écriture sans rapport | D2 | 1.1, 1.2 | même fichier : `test_an_unrelated_writing_is_not_read`, `test_a_later_version_allowed_after_the_baseline_is_accepted` |
| idem | Page de la liste absente | activité | 1.1, 1.2 | même fichier : `test_a_missing_page_is_refused` |
| idem | Dépôt après correction | composants | 1.3 | `python scripts/quality/check-toolchain-baseline.py`, code 0 ; `test_the_whole_gate_reports_both_baselines` |

Aucune preuve ne manque en local. L'exécution de l'auto-test sous Linux revient à la CI (job `invariants`).

## Pour le suivi de l'audit

| Constat | Statut à reporter | Preuves |
|---|---|---|
| AUD-DOC-06 | Implémenté et archivé par le changement `controler-la-version-de-java-des-pages-de-prerequis` | `docs/user/installation.md` et `docs/developer/semantic-hybrid-intelligence.md` au majeur 21 ; règle 16 de `scripts/quality/check-toolchain-baseline.py` ; classe `JavaMentionTest` de `scripts/quality/test_check_toolchain_baseline.py` |

`reconcilier-l-etat-du-projet-et-le-registre-des-risques` reporte cette ligne dans le suivi, une fois le changement archivé.

## Questions ouvertes

Aucune.
