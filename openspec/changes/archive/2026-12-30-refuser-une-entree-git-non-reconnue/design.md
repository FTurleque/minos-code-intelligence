# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

`RepositoryPlaces` cherche le répertoire Git avant que JGit n'ouvre quoi que ce soit.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| La recherche passe aux parents après une entrée non reconnue | `minos-integration-git/src/main/java/com/minos/integration/git/RepositoryPlaces.java:85-99` |
| Sans dépôt trouvé, une entrée présente est déjà refusée | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:88-92` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Git remonte au-delà d'un répertoire `.git` non valide | Git | MINOS | MINOS refuse : plus strict, voulu |

## Exigences couvertes

- analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent : voir Traitements et Décisions.

## Objectifs et non-objectifs

Ne jamais répondre pour un autre dépôt que celui que le projet désigne.

## Responsabilités et frontières des composants

`minos-integration-git` seul.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

La recherche s'arrête, puis le refus existant des entrées non reconnues s'applique, format d'objets compris.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

Message existant : `The Git repository of the project cannot be used: its .git entry is unreadable, damaged or not supported`.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Dépôt analysé non fiable : aucune lecture du parent à sa place.

## Erreurs et reprise

Refus sans chemin ni cause ; jamais « pas un dépôt Git ».

## Observabilité

Aucune.

## Performance et mesure

Une lecture d'attributs de plus par niveau parcouru.

## Compatibilité, migration et retour arrière

Un projet avec une entrée `.git` vide ou étrangère sous un dépôt n'a plus d'activité.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | ouverture de confiance, emplacements | analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent | dossier analyse-git |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : la règle est un arrêt de parcours | - | - | - |
| Activité ou décision | flowchart (activité) | Où s'arrête la recherche du dépôt ? | ouverture de confiance, emplacements | analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent | dossier analyse-git |
| Domaine | - | Non applicable : rien de tel ne change | - | - | - |
| États | - | Non applicable : rien de tel ne change | - | - | - |
| Persistance | - | Non applicable : rien de tel ne change | - | - | - |
| Packages | - | Non applicable : rien de tel ne change | - | - | - |
| Cas d'utilisation | - | Non applicable : rien de tel ne change | - | - | - |
| Déploiement | - | Non applicable : rien de tel ne change | - | - | - |
| Contexte externe | - | Non applicable : rien de tel ne change | - | - | - |

### Qui dépend de qui ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent

```mermaid
flowchart TB
  service["GitIntelligenceService"] --> opening["TrustedRepositoryOpening"]
  opening --> places["RepositoryPlaces"]
```

Aucune dépendance nouvelle entre modules.

### Où s'arrête la recherche du dépôt ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent

```mermaid
flowchart TD
  dir(["Répertoire courant"]) --> entry{"entrée .git ?"}
  entry -->|"oui, reconnue"| ouvre["Ouverture de confiance"]
  entry -->|"oui, non reconnue"| refus["Refus"]
  entry -->|"non"| nu{"le répertoire est un dépôt ?"}
  nu -->|"oui"| ouvre
  nu -->|"non"| parent["Parent suivant"]
```

Sans aucune entrée jusqu'à la racine : pas un dépôt Git.

## Décisions

### D1 — Refuser toute forme non reconnue

[Décision] Répertoire vide, fichier vide ou d'une autre forme, lien sans cible : tous refusés.

## Qualification des capacités

Qualifiée, Windows et Linux.

## Risques et compromis

[Reste d'un `.git` supprimé à moitié] → le refus nomme l'entrée `.git`.

## Vérification

`GitIntelligenceTrustTest` et la classe du module entière.

## Documentation durable à mettre à jour

Dossier `analyse-git.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent | Entrée non reconnue sous un dépôt | Activité | 1.2 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#anUnrecognisedGitEntryBelowARepositoryIsNeverReadAsTheParent` |
| analyse-git › Une entrée .git non reconnue ne laisse pas la place au dépôt parent | Sous-dossier sans entrée | Activité | 1.2 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aProjectBelowTheRepositoryRootIsReportedAsSuch` |

## Questions ouvertes

Aucune.
