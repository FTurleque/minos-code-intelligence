# Design

**Profil :** complet, un script livré change.

## Contexte

Constat AUD-QUA-33 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `fab1f6661`. Aucun test exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| La garde ne reconnaît que `=` ou `:` suivi de `1` | `docker/scripts/mcp-lifecycle.ps1:448` |
| Le stockage est lu par une expression de même forme | `docker/scripts/mcp-lifecycle.ps1:280` |
| L'installeur a sa propre garde, avec les deux mêmes expressions ; il réécrit ensuite le stockage en `local`, donc une forme qu'elle manque n'est plus refusée par la suite | `docker/scripts/configure-docker-mcp.ps1:175-192` |
| Java compare la clé en tenant compte de la casse, retient la dernière définition, puis applique `trim` ; le stockage ignore la casse, le format passe par `Integer.parseInt` | `ProjectPathMappingStore#formatVersion`, `StorageBackendConfiguration#requireBackend`, `java.util.Properties` |
| Une sauvegarde du runtime n'existe que si `installation.json` existait | `docker/scripts/mcp-lifecycle.ps1:1276` |
| Un test fige le refus tardif | `scripts/install/test_mcp_lifecycle_query_image.py` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Moment du refus | `docs/user/docker-runtime.md:119`, `docs/user/troubleshooting.md:245-248` | `docker/scripts/mcp-lifecycle.ps1:460-465` | groupes 1 et 2 |

## Exigences couvertes

`distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée : D1, D2.

## Objectifs et non-objectifs

Objectif : l'opérateur sait ce qui a changé. Non-objectif : supprimer le refus tardif.

## Responsabilités et frontières des composants

`mcp-lifecycle.ps1` et `configure-docker-mcp.ps1` : la fonction `Get-PropertiesLineValue` y est copiée, et la copie est déclarée dans
`scripts/quality/check-twin-script-functions.py`. Le bootstrap Java refuse déjà la migration quand la configuration dit PostgreSQL.

## Contrats d'interface

Les deux messages de refus gardent leur texte. Codes de sortie inchangés.

## Sécurité et isolation

Les deux messages restent sans chemin. Aucun conteneur n'est lancé par la garde.

## Sections non applicables

Modèle de domaine, transactions, observabilité, performance : non applicables, seule la lecture de deux valeurs change.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | À quel moment l'installation est-elle refusée ? | Distribution | `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée | dossier `distribution-docker` |
| Composants | — | Non applicable : aucun composant ni appel nouveau | — | — | — |
| Séquence nominale et refus | — | Non applicable : un gate ou un script, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### À quel moment l'installation est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée

```mermaid
flowchart TD
  I(["Install"]) --> H{"L'hôte lit la racine de données ?"}
  H -->|"oui"| P{"Format 1 et PostgreSQL ?"}
  P -->|"oui"| R1(["Refus, rien n'a changé"])
  P -->|"non"| W["Fichiers du runtime sauvegardés s'il était installé, puis remplacés"]
  H -->|"non"| W
  W --> C{"Le conteneur lit format 1 et PostgreSQL ?"}
  C -->|"oui"| R2(["Refus, correspondance inchangée, sauvegarde nommée"])
  C -->|"non"| OK(["Installation poursuivie"])
```

## Décisions

- **D1.** [Décision] La garde reconnaît le séparateur `=`, `:` ou un blanc, et un entier que Java lit comme 1 (`1`, `01`, `+1`). Comme Java, elle retient la dernière définition, distingue la casse de la clé et ignore celle du stockage : `formatVersion=2`, `10` et `11` ne la déclenchent pas. Une clé ou une valeur échappée, ou continuée sur la ligne suivante, n'est pas décodée, et la spec le dit. Par `-Action Install`, le refus vient alors plus tard : de `Invoke-ProjectMountMigration` pour le format, du bootstrap Java pour le stockage. Par l'installeur, qui a déjà réécrit le stockage, il ne vient pas.
- **D2.** [Décision] Le cas de l'hôte qui ne lit pas la racine est écrit dans la spec et les pages. Écarté : demander au conteneur avant toute écriture, qui lancerait une image non vérifiée.

## Qualification des capacités

Qualifié pour les formes testées, sous Windows PowerShell 5.1 et PowerShell 7.

## Risques et compromis

Par l'installeur, une valeur échappée ou continuée échappe aux deux refus. Aucun outil de MINOS n'écrit ces formes ; seule une édition à la
main les produit.

Un Install direct refusé tard laisse les fichiers de la nouvelle version : la page donne la restauration depuis `backups`.

## Vérification

`python scripts/install/test_mcp_lifecycle_query_image.py`, `python scripts/install/test_docker_script_contexts.py`,
`python scripts/docs/check-current-docs.py`, puis `run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/docker-runtime.md`, `docs/user/troubleshooting.md`, dossier `distribution-docker`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée | Runtime PostgreSQL à racine unique | D1 | 1.2 | `test_mcp_lifecycle_query_image.py#test_the_refusal_comes_before_any_modification`, `test_docker_script_contexts.py#test_the_migration_is_refused_before_any_change_with_the_remedy` |
| idem | Autre forme de la syntaxe Properties | D1 | 1.1, 1.2 | `test_mcp_lifecycle_query_image.py#test_the_format_is_read_as_the_java_store_reads_it`, `#test_the_storage_is_read_as_the_java_settings_read_it`, `test_docker_script_contexts.py#test_another_form_of_the_properties_syntax_is_refused_before_the_settings_are_rewritten` |
| idem | Racine de données illisible par l'hôte | D2, vue d'activité | 1.3, 2.1, 2.2 | `test_mcp_lifecycle_query_image.py#test_a_data_root_the_host_may_not_read_is_refused_by_the_migration_itself` |
| `distribution-docker` › Une racine unique migre vers un montage par projet inscrit | Inscription illisible | D2 | 2.1 | ordre lu dans `docker/scripts/mcp-lifecycle.ps1#Invoke-ProjectMountMigration` : les fichiers du runtime sont copiés avant la migration |

## Questions ouvertes

Aucune.
