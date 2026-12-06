# Design

## Contexte

Changement documentaire (AUD-QUA-13, AUD-QUA-14). Motivation : voir `proposal.md`.

## État vérifié au HEAD

Commit `b635b9bd`. `D` désigne `docs/architecture/diagrams/capacites/indexation-java-via-wsl.md`.

| Fait | Preuve |
|---|---|
| Fabrique retirée présentée | `docs/developer/java-indexing-via-wsl.md:19` ; `D:46`, `D:95`, `D:140` |
| La façade construit la voie et lit elle-même le port | `MinosApplication.java:386-391` |
| L'appelant de la CLI | `minos-cli/src/main/java/com/minos/cli/operations/LocalAutonomousIndexOperations.java:64-69` |
| `D:97` renvoie à `ProjectIndexingUseCase.java:245-251`, qui est `execute` | cible : `MinosApplication.java:386-391` |
| `D:99` renvoie à `DefaultMinosApplicationComposer.java:197-198`, qui est le complément des fournisseurs de graphe | cible : lignes 260-264 |
| `D:108` renvoie à `DefaultMinosApplicationComposer.java:206-224` | cible : lignes 266-289 |
| `D:110` renvoie à `WslLinuxWorker.java:125-149` | refus avant lancement : lignes 132-157 |
| `D:217` et `D:268` renvoient à `WslLinuxWorker.java:117-121` | suppression du répertoire de run : lignes 125-129 |
| Le suivi écrit « Une seule exigence `MODIFIED` », « PR #831, #832, #833, #834 et #838 » puis « PR #835, #836 et #837 » ; #839 à #852, hors #844 et #848 nommées ci-dessous, n'y figurent pas | `docs/project/audits/2026-11-15/SUIVI.md`, section du sprint 12 et état du 2026-11-28 |
| Le changement omis porte des exigences `MODIFIED` de `frontieres-de-modules` | `openspec/changes/archive/2026-11-28-viser-le-bon-auto-test-dans-les-scenarios-de-frontieres/proposal.md` |
| L'index des audits désigne `ETAT-2026-11-27.md` comme dernière vérification | `docs/project/audits/README.md`, tableau « Audit en cours » |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit cite `D:46` et `D:95` ; la séquence `D:140` appelle aussi `viaWsl` | `findings.json`, AUD-QUA-13 | `D:140` | Corrigée avec les deux autres |
| Six références `fichier:ligne` de `D` désignent un autre code | `D` | sources | Corrigées (D2) |
| L'audit attribue le changement omis aux PR #839 à #841 | `findings.json`, AUD-QUA-14 | PR #844 (changement), #848 (archive) ; #839 et #841 archivent, #840 refactore le garde | Le suivi porte les numéros vérifiés |
| `README.md:15` et `STATUS.md:246` écrivent qu'aucune release 1.3.0 n'est publiée ; GitHub publie `v1.3.0` le 2026-11-10 | documentation | `gh release view v1.3.0` | Hors périmètre : traité par la PR #859 (ligne de développement en `1.4.0-SNAPSHOT`, documentation courante de la release) |

## Exigences couvertes

`frontieres-de-modules` › « La documentation courante ne présente aucune fabrique retirée des cas d'usage » : D1.

## Objectifs et non-objectifs

Objectif : des documents courants et un suivi exacts. Non-objectif : un nouveau gate.

## Responsabilités et frontières des composants

Non applicable : documentation.

## Modèle de domaine et invariants

Non applicable : documentation.

## Traitements et interactions

Non applicable : la séquence corrigée vit dans le dossier de capacité.

## États et transitions

Non applicable : documentation.

## Contrats d'interface

Non applicable : aucune interface.

## Persistance et intégrité

Non applicable : aucune donnée.

## Transactions, concurrence et idempotence

Non applicable : documentation.

## Sécurité et isolation

Non applicable : documentation.

## Erreurs et reprise

Non applicable : documentation.

## Observabilité

Non applicable : documentation.

## Performance et mesure

Non applicable : documentation.

## Compatibilité, migration et retour arrière

Annulation du commit.

## Diagrammes

Non applicable : les deux vues corrigées sont celles du dossier durable.

## Décisions

**D1 — Une commande de recherche, sans gate.** [Décision] L'exigence est tenue par une commande rejouée à la clôture, comme la table de rupture. Alternative : un cas dans `test_check_module_boundaries_documents.py`, qui empêcherait une quatrième récidive de la famille AUD-QUA-08, -09, -13 au prix d'une liste de noms retirés à entretenir. Retenu : la commande.

**D2 — Les références gardent la forme `chemin:ligne`.** [Décision] Règle de `.claude/rules/documentation.md`. Chaque référence de `D` est relue, pas seulement les six relevées.

**D3 — La vue montre la façade entre la CLI et le cas d'usage.** [Décision] `MinosApplication` lit `WslIndexingRoute` et construit `ProjectIndexingUseCase` ; le nœud et la séquence le disent.

## Qualification des capacités

La capacité « indexation Java via WSL » ne change pas.

## Risques et compromis

- [Les lignes dérivent à nouveau] → aucune garantie ; la limite reste.

## Vérification

Commande du scénario (rouge : les quatre lignes ; vert : code 1), `check-capability-dossiers.py`, `check-current-docs.py`, `product-facts.py --check`, `run_gates.py --fast`, rendu Mermaid des deux vues.

## Documentation durable à mettre à jour

Voir « Impact » de la proposition.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| frontieres-de-modules › La documentation courante ne présente aucune fabrique retirée… | Aucune fabrique retirée | D1, D3 | 1.1, 1.2 | commande du scénario : code 1, aucune ligne |
| idem | Fabrique retirée réintroduite | D1 | 1.4 | même motif par `git grep --no-index` sur une copie : la ligne réintroduite, code 0 |

## Questions ouvertes

Aucune : D1 est retenue, commande sans gate.
