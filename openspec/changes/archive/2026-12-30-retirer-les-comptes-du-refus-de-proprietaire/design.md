# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

`TrustedRepositoryOpening` refuse un dépôt d'un autre propriétaire.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| Le message nomme le propriétaire trouvé et l'attendu | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:214-218` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La spec demande les deux noms | `analyse-git` | décision du propriétaire | exigence modifiée par ce changement |

## Exigences couvertes

- analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu : voir Traitements et Décisions.

## Objectifs et non-objectifs

Retirer les noms sans affaiblir le contrôle.

## Responsabilités et frontières des composants

`minos-integration-git` seul.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

Inchangé ; seul le texte du refus change.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

`The Git repository is not owned by the account running this process; change the repository owner before analysing it`.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Aucun nom de compte dans une sortie.

## Erreurs et reprise

Refus actionnable.

## Observabilité

Aucune.

## Performance et mesure

Aucun effet.

## Compatibilité, migration et retour arrière

Un script qui lisait les noms dans le message ne les trouve plus.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | ouverture de confiance | analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | dossier analyse-git |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : le déroulé ne change pas | - | - | - |
| Activité ou décision | flowchart (activité) | Que dit le refus de propriétaire ? | ouverture de confiance | analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | dossier analyse-git |
| Domaine | - | Non applicable : rien de tel ne change | - | - | - |
| États | - | Non applicable : rien de tel ne change | - | - | - |
| Persistance | - | Non applicable : rien de tel ne change | - | - | - |
| Packages | - | Non applicable : rien de tel ne change | - | - | - |
| Cas d'utilisation | - | Non applicable : rien de tel ne change | - | - | - |
| Déploiement | - | Non applicable : rien de tel ne change | - | - | - |
| Contexte externe | - | Non applicable : rien de tel ne change | - | - | - |

### Qui dépend de qui ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu

```mermaid
flowchart TB
  service["GitIntelligenceService"] --> opening["TrustedRepositoryOpening"]
```

Aucune dépendance nouvelle entre modules.

### Que dit le refus de propriétaire ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu

```mermaid
flowchart TD
  proprietaire{"propriétaire attendu ?"} -->|"oui"| lire["Lecture"]
  proprietaire -->|"non"| refus["Refus sans nom de compte"]
  proprietaire -->|"illisible"| autre["Refus distinct"]
```

Les deux refus restent distincts.

## Décisions

### D1 — Aucun compte nommé

[Décision] Propriétaire, 2026-12-30.

## Qualification des capacités

Qualifiée, Windows et Linux.

## Risques et compromis

[Diagnostic moins précis] → le système donne le propriétaire du dossier.

## Vérification

`GitIntelligenceTrustTest`.

## Documentation durable à mettre à jour

Dossier `analyse-git.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | Dépôt parent d'un autre propriétaire | Activité | 1.2 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryOfAnotherOwnerIsRefusedBeforeAnyStatus` |
| analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | Propriétaire illisible | Activité | 1.2 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#anUnreadableOwnerFailsClosedWithADistinctMessage` |
| analyse-git › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | Dépôt appartenant à l'utilisateur | Activité | 1.2 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryOfTheExpectedOwnerIsAnalysedAsBefore` |

## Questions ouvertes

Aucune.
