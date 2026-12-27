**Profil :** complet — une valeur rendue par trois surfaces change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Intégration Git » (`minos-integration-git`).

## État vérifié au HEAD

[Existant vérifié] au commit `ef2c2f446`.

| Fait | Preuve |
|---|---|
| `disclosedRemote` choisit l'adresse rendue, `sanitizeRemote` sert à l'identité | `minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:213-248` |
| Une valeur contenant `://` est lue par `java.net.URI`, reconstruite sans identifiants, requête ni fragment | même fichier, `:446-460` |
| Toute autre valeur est jugée par une expression régulière SCP | même fichier, `:65-66`, `:462-463` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La reconnaissance SCP accepte des valeurs qui n'en sont pas | `GitIntelligenceService.java:65-66` | exigence « Le remote rendu ne contient ni identifiant ni chemin local » | Ce changement |

## Exigences couvertes

- analyse-git › Le remote rendu ne contient ni identifiant ni chemin local : D1, D2.

## Objectifs et non-objectifs

Objectif : ne rendre que ce qui est reconnu. Non-objectif : reconnaître toutes les adresses que Git accepte.

## Responsabilités et frontières des composants

La grammaire quitte `GitIntelligenceService` pour une classe non publique du même package, testable seule.

## Modèle de domaine et invariants

Non applicable : `RepositoryView` ne change pas.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Champ `originRemote` et limitation `ORIGIN_REMOTE_NOT_DISCLOSED` existants.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable : fonction pure.

## Sécurité et isolation

La configuration d'un dépôt analysé est une donnée hostile. Liste d'admission, jamais liste de refus ; analyse linéaire, sans retour arrière. Une valeur tue n'apparaît ni dans la sortie, ni dans un journal, ni dans un message.

## Erreurs et reprise

Une valeur illisible est tue, jamais une erreur.

## Observabilité

La limitation existante.

## Performance et mesure

Non applicable.

## Compatibilité, migration et retour arrière

Une adresse inhabituelle mais inoffensive (caractères accentués, par exemple) peut devenir `null`. Retour arrière : rétablir la règle.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles surfaces lisent l'adresse décidée par cette règle ? | Intégration Git, Surfaces | Le remote rendu ne contient ni identifiant ni chemin local | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : la vue d'activité montre le refus, seul embranchement | | | |
| Activité ou décision | flowchart (activité) | Comment une adresse est-elle rendue ou tue ? | Intégration Git | Le remote rendu ne contient ni identifiant ni chemin local | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun record modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : rien de tel ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien de tel ne change | | | |
| Packages | flowchart (packages) | Non applicable : rien de tel ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : rien de tel ne change | | | |
| Déploiement | flowchart (déploiement) | Non applicable : rien de tel ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : rien de tel ne change | | | |

### Quelles surfaces lisent l'adresse décidée par cette règle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant · Exigences : analyse-git › Le remote rendu ne contient ni identifiant ni chemin local

```mermaid
flowchart LR
  config["configuration du dépôt analysé"] --> regle["règle de l'adresse rendue"]
  config --> identite["identité du dépôt"]
  regle --> vue["RepositoryView"]
  identite --> vue
  vue --> cli["minos git-activity"]
  vue --> api["API Java"]
  vue --> mcp["minos_git_activity : masque aussi les e-mails"]
```

### Comment une adresse est-elle rendue ou tue ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le remote rendu ne contient ni identifiant ni chemin local

```mermaid
flowchart TB
  v["valeur de remote.origin.url"] --> u{"contient :// ?"}
  u -->|"oui"| s{"schéma réseau connu, hôte présent ?"}
  u -->|"non"| c{"forme hôte:chemin, hôte autre qu'un schéma ?"}
  s -->|"non"| tue["null et ORIGIN_REMOTE_NOT_DISCLOSED"]
  c -->|"non"| tue
  s -->|"oui"| j{"hôte et chemin dans le jeu de caractères admis ?"}
  c -->|"oui"| j
  j -->|"non"| tue
  j -->|"oui"| r["adresse sans identifiants, requête, fragment ni .git"]
```

## Décisions

### D1 — Liste d'admission de caractères et de schémas

[Décision de conception] Schémas : `https`, `http`, `ssh`, `git`. Hôte et chemin en caractères sûrs seulement. Le chemin d'une URL est jugé sous sa forme encodée : un échappement est admis (`%20`), sauf s'il code un séparateur (`@`, `:`, `?`, `#`, `/`, `\`) ou un caractère de contrôle. Écarté : retirer de l'adresse ce qui ressemble à un secret, qui laisse passer ce qu'on n'a pas prévu.

### D2 — Taire plutôt que réparer

[Décision de conception] Le lecteur sait par la limitation qu'une adresse existe.

## Qualification des capacités

Qualifiée pour les formes de la grammaire, sous Windows et Linux ; les autres formes sont tues et déclarées.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Une forme courante devient muette | scénario « Formes courantes conservées » |

## Vérification

`./mvnw -B -ntp -pl minos-integration-git,minos-application,minos-mcp,minos-api,minos-cli,minos-app -am test` ; relecture de sécurité.

## Documentation durable à mettre à jour

Dossier `analyse-git.md` ; `docs/developer/multi-repo-git.md` et `docs/user/java-api.md`, qui décrivent la règle ; notes de version, qui disent ce qui est rendu et non ce qui l'était.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le remote rendu ne contient ni identifiant ni chemin local | tous | D1, D2 | 1.1, 1.2 | à remplir |

## Questions ouvertes

Aucune.
