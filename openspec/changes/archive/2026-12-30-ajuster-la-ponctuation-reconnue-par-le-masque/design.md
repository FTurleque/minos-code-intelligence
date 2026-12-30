# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

Relecture du masque des adresses : la ponctuation reconnue avant `@` est ajustée.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| Le deux-points et le point-virgule sont reconnus, le point et les guillemets ne le sont pas | `minos-application/src/main/java/com/minos/output/IdentityMask.java#punctuatedAddresses` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une annotation après deux-points est masquée | attente : sujet inchangé | `IdentityMask` | corrigé par ce changement |

## Exigences couvertes

- analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné : voir Traitements et Décisions.

## Objectifs et non-objectifs

Garder les annotations ; masquer après un point ou une partie locale entre guillemets.

## Responsabilités et frontières des composants

`minos-application` seul.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

Inchangé ; seule la liste des signes reconnus change.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

Même forme JSON.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Chaque regard autour d'un `@` garde une longueur fixe.

## Erreurs et reprise

Aucune erreur nouvelle.

## Observabilité

Aucune.

## Performance et mesure

Test des sujets de deux millions de caractères inchangé.

## Compatibilité, migration et retour arrière

Aucune clé ne change.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | rendu, masque | analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | dossier analyse-git |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : la règle est une transformation de texte | - | - | - |
| Activité ou décision | flowchart (activité) | Quels signes avant @ sont reconnus ? | rendu, masque | analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | dossier analyse-git |
| Domaine | - | Non applicable : rien de tel ne change | - | - | - |
| États | - | Non applicable : rien de tel ne change | - | - | - |
| Persistance | - | Non applicable : rien de tel ne change | - | - | - |
| Packages | - | Non applicable : rien de tel ne change | - | - | - |
| Cas d'utilisation | - | Non applicable : rien de tel ne change | - | - | - |
| Déploiement | - | Non applicable : rien de tel ne change | - | - | - |
| Contexte externe | - | Non applicable : rien de tel ne change | - | - | - |

### Qui dépend de qui ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné

```mermaid
flowchart TB
  renderer["minos-application : GitActivityRenderer"] --> mask["minos-application : IdentityMask"]
```

Aucune dépendance nouvelle entre modules.

### Quels signes avant @ sont reconnus ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné

```mermaid
flowchart TD
  at(["Signe @"]) --> signe{"précédé d'une fermeture, virgule, point ou guillemet ?"}
  signe -->|"oui"| hote{"deux labels, sans version seule ?"}
  hote -->|"oui"| masque["Masqué"]
  hote -->|"non"| mot["Règle par mot"]
  signe -->|"non"| mot
```

La règle par mot reste celle d'avant.

## Décisions

### D1 — Deux-points et point-virgule non reconnus

[Décision] Ils précèdent couramment une annotation dans un sujet.

## Qualification des capacités

Partielle : après une ponctuation, seul un domaine d'au moins deux labels, sans `_`, est reconnu.

## Risques et compromis

[Apostrophe prise pour une ouverture] → au plus 256 caractères masqués en trop.

## Vérification

`IdentityMaskTest`.

## Documentation durable à mettre à jour

`docs/user/mcp.md`, `docs/developer/public-surfaces.md`, dossier `analyse-git.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | Annotation après deux-points ou point-virgule | Activité | 1.2 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aTextWithoutIdentityFormIsUnchanged` |
| analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | Partie locale entre signes | Activité | 1.2 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#anAddressAroundPunctuationOrWithAnUnusualDomainIsMasked` |

## Questions ouvertes

Aucune.
