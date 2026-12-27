**Profil :** complet — la décision d'un gate change.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : gates de documentation, tests d'empaquetage.

## État vérifié au HEAD

[Existant vérifié] au commit `ef2c2f446`.

| Fait | Preuve |
|---|---|
| Une ligne non reconnue est sautée sans erreur | `scripts/docs/product-facts.py:26-41` |
| `--check` s'exécute dans le job des invariants, sans auto-test | `.github/workflows/pr-ci.yml:196` |
| Le test crée son dossier sous `Path.of("target")` | `minos-app/src/test/java/com/minos/packaging/ShadedJarExplorerEntryPointIT.java:63` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Un gate sans auto-test | `product-facts.py` | esprit de l'exigence « Tout gate a un auto-test », qui ne vise que les `check-*.py` | L'auto-test est ajouté |

## Exigences couvertes

- controles-de-fusion › Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire : D1, D2.

## Objectifs et non-objectifs

Objectif : un catalogue qui ne peut pas perdre une commande en silence. Non-objectif : analyser l'aide des sous-commandes.

## Responsabilités et frontières des composants

`product-facts.py` et son auto-test `scripts/docs/test_product_facts.py`, câblé par une étape de `pr-ci.yml`.

## Modèle de domaine et invariants

Non applicable.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Sortie du générateur inchangée ; une erreur de plus.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable : lecture de fichiers du dépôt.

## Erreurs et reprise

Échec avec la ligne citée ; la correction se fait dans l'aide.

## Observabilité

Non applicable.

## Performance et mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quels fichiers le générateur et son auto-test relient-ils ? | Gates de documentation | Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire | `docs/architecture/diagrams/capacites/controles-de-fusion.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : gate, sa vue d'activité la remplace | | | |
| Activité ou décision | flowchart (activité) | Que devient chaque ligne de l'aide ? | Gates de documentation | Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire | même dossier |
| Domaine | classDiagram (UML) | Non applicable : rien de tel ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : rien de tel ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien de tel ne change | | | |
| Packages | flowchart (packages) | Non applicable : rien de tel ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : rien de tel ne change | | | |
| Déploiement | flowchart (déploiement) | Non applicable : rien de tel ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : rien de tel ne change | | | |

### Quels fichiers le générateur et son auto-test relient-ils ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : controles-de-fusion › Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire

```mermaid
flowchart LR
  aide["MinosCli : USAGE"] --> gen["product-facts.py"]
  gen --> cat["product-facts.md"]
  test["test_product_facts.py (cible)"] -.-> gen
  job["job des invariants"] --> gen
  job -.->|"cible"| test
```

### Que devient chaque ligne de l'aide ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : controles-de-fusion › Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire

```mermaid
flowchart TB
  l["ligne de l'aide"] --> t{"vide, titre de section, usage, code de sortie ou phrase finale ?"}
  t -->|"oui"| i["ignorée"]
  t -->|"non"| f{"nom, deux espaces, description ?"}
  f -->|"oui"| c["commande du catalogue"]
  f -->|"non"| e["échec, ligne citée"]
```

## Décisions

### D1 — Échouer plutôt qu'élargir l'expression

[Décision de conception] Accepter un seul espace confondrait une commande et un mot de sa description.

### D2 — Ignorer par une liste fermée

[Décision de conception] Les lignes qui ne sont pas des commandes sont nommées ; toute autre ligne doit être lue.

### D3 — Dossier temporaire de JUnit

[Décision de conception] `@TempDir` ne dépend pas du dossier de travail. Écarté : créer `target/` dans le script, qui masquerait la dépendance du test.

## Qualification des capacités

Qualifiée sous Windows et Linux pour le gate. Le corpus ne se prépare que sous Windows.

## Risques et compromis

Aucun risque notable.

## Vérification

`python scripts/docs/test_product_facts.py -v`, `python .claude/scripts/run_gates.py`, `./mvnw -B -ntp -pl minos-app -am verify`, puis une exécution de `prepare-corpus.ps1`.

### Résultats relevés sous Windows

[Existant vérifié] le 27 décembre 2026.

| Contrôle | Résultat |
|---|---|
| `ShadedJarExplorerEntryPointIT` dans une copie du dépôt sans `target/` racine, `minos-app` construit dans son module | avant D3 : 2 exécutés, 1 en erreur (`NoSuchFileException: target\explorer-it-…`) ; après : 2 exécutés, aucun échec |
| `./mvnw -B -ntp -pl minos-app -am verify` | 5 666 exécutés, aucun échec, 391 sautés |
| `prepare-corpus.ps1` au commit `77ce7dfe3` | réussi : 18 tests d'intégration exécutés, aucun échec ni saut ; tests unitaires sautés par le runner |
| Index produit (`minos-full.scip`) | 53 741 917 octets, 1 736 fragments SCIP agrégés |
| Durée d'indexation | 347,6 s |

`prepare-corpus.ps1` se lance depuis PowerShell : lancé depuis Git Bash, il trouve le `tar` GNU, qui lit `C:` comme un hôte
distant et échoue à l'extraction.

## Documentation durable à mettre à jour

- Fait : dossier `controles-de-fusion.md` (V18, V19) et le nombre de diagrammes de l'index des dossiers ;
  `docs/developer/quality-gates.md`, section « Catalogue généré ».
- Reste à l'archivage : la ligne de traçabilité de l'exigence dans le dossier, une fois la spec de référence fusionnée.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire | Un seul espace après le nom | D1, D2 | 1.1, 1.2 | `scripts/docs/test_product_facts.py` : `test_a_single_space_after_the_name_is_refused_and_cited`, `test_a_command_of_the_real_help_with_a_single_space_is_refused` |
| même exigence | Aide réelle | D1, D2 | 1.2 | même fichier : `test_the_real_help_is_read_and_the_catalogue_is_current` ; `product-facts.py --check` |
| même exigence | Auto-test câblé | D1 | 1.2 | même fichier : `test_the_workflow_without_the_step_of_this_self_test_is_refused` ; `check-ci-wiring.py` |

## Questions ouvertes

Aucune.
