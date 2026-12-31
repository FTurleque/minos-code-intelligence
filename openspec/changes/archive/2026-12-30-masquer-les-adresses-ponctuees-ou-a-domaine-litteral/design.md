# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

`IdentityMask` retire les identités du texte écrit par les contributeurs avant le rendu du MCP.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| Les mots sont coupés aux crochets, parenthèses, chevrons, virgules et deux-points | `minos-application/src/main/java/com/minos/output/IdentityMask.java:23` |
| Un mot qui commence par `@` n'est pas une adresse | `minos-application/src/main/java/com/minos/output/IdentityMask.java:55-58` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La spec masque tout mot contenant une adresse, le découpage en laisse passer certaines formes | `analyse-git` | `IdentityMask` | corrigé par ce changement |

## Exigences couvertes

- analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné : voir Traitements et Décisions.

## Objectifs et non-objectifs

Masquer ces formes en lisant le texte une seule fois ; garder les références de paquet.

## Responsabilités et frontières des composants

`minos-application` seul ; `GitActivityRenderer` appelle toujours `IdentityMask`.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

Une première passe masque les adresses ponctuées ou à domaine littéral, puis la règle par mot s'applique comme avant.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

Même forme JSON ; seul le contenu masqué change.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Texte d'un dépôt non fiable : chaque regard autour d'un `@` a une longueur fixe.

## Erreurs et reprise

Aucune erreur nouvelle.

## Observabilité

Aucune.

## Performance et mesure

Test de sujets de deux millions de caractères sous `@Timeout`.

## Compatibilité, migration et retour arrière

Additif pour la confidentialité ; aucune clé ne change.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | rendu, masque | analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | dossier analyse-git |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : la règle est une transformation de texte | - | - | - |
| Activité ou décision | flowchart (activité) | Qu'est-ce qui est masqué autour d'un signe @ ? | rendu, masque | analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | dossier analyse-git |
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
  mcp["minos-mcp : minos_git_activity"] --> renderer["minos-application : GitActivityRenderer"]
  renderer --> mask["minos-application : IdentityMask"]
```

Aucune dépendance nouvelle entre modules.

### Qu'est-ce qui est masqué autour d'un signe @ ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné

```mermaid
flowchart TD
  at(["Signe @ précédé d'un caractère"]) --> litteral{"domaine littéral ?"}
  litteral -->|"oui"| masque["Masqué"]
  litteral -->|"non"| ponct{"ponctuation avant, hôte à deux labels, pas une version ?"}
  ponct -->|"oui"| masque
  ponct -->|"non"| mot{"règle par mot : adresse et non version ?"}
  mot -->|"oui"| masque
  mot -->|"non"| garde["Gardé"]
```

Une référence de version se reconnaît à sa forme ; un suffixe fini par un label de lettres est un domaine.

## Décisions

### D1 — Un suffixe de version fini par des lettres est un domaine

[Décision] Une préversion comme `1.0.0-alpha.beta` est alors masquée : masquer davantage est préféré.

## Qualification des capacités

Partielle par nature : une adresse écrite en toutes lettres reste rendue, comme la documentation le dit.

## Risques et compromis

[Référence de paquet masquée à tort] → cas conservés dans `aTextWithoutIdentityFormIsUnchanged`.

## Vérification

`IdentityMaskTest` ; `McpGitActivityTest` en CI.

## Documentation durable à mettre à jour

`docs/user/mcp.md`, dossier `analyse-git.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | Partie locale entre signes | Activité | 1.2 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#anAddressAroundPunctuationOrWithAnUnusualDomainIsMasked` |
| analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | Domaine littéral ou versionné | Activité | 1.2 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#anAddressAroundPunctuationOrWithAnUnusualDomainIsMasked` |
| analyse-git › Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | Références gardées | Activité | 1.2 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aTextWithoutIdentityFormIsUnchanged` |

## Questions ouvertes

Aucune.
