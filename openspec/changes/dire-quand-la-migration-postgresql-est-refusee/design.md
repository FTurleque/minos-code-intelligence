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

`mcp-lifecycle.ps1` seul. Le bootstrap Java refuse déjà la migration de son côté.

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

- **D1.** [Décision] La garde reconnaît le séparateur `=`, `:` ou un blanc, et un entier que Java lit comme 1 (`1`, `01`, `+1`). Une valeur continuée sur la ligne suivante ou échappée n'est pas lue : le refus tardif la couvre, et la spec le dit.
- **D2.** [Décision] Le cas de l'hôte qui ne lit pas la racine est écrit dans la spec et les pages. Écarté : demander au conteneur avant toute écriture, qui lancerait une image non vérifiée.

## Qualification des capacités

Qualifié pour les formes testées, sous Windows PowerShell 5.1 et PowerShell 7.

## Risques et compromis

Un Install direct refusé tard laisse les fichiers de la nouvelle version : la page donne la restauration depuis `backups`.

## Vérification

`python scripts/install/test_mcp_lifecycle_query_image.py`, `python scripts/docs/check-current-docs.py`, puis `run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/docker-runtime.md`, `docs/user/troubleshooting.md`, dossier `distribution-docker`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée | les trois scénarios | D1, D2 | 1.1 à 2.2 | à écrire ; le refus tardif a déjà un test |

## Questions ouvertes

Aucune.
