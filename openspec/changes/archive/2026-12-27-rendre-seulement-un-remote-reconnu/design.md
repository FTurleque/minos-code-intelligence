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
| L'exigence est précisée par une grammaire fermée | `GitIntelligenceService.java` | exigence « Le remote rendu ne contient ni identifiant ni chemin local » | Ce changement |

## Exigences couvertes

- analyse-git › Le remote rendu ne contient ni identifiant ni chemin local : D1, D2, D3.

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

La configuration d'un dépôt analysé est une donnée hostile. Schémas et caractères sont des listes d'admission ; s'y ajoutent deux refus nommés, la liste fermée de noms d'hôte SCP et la boucle locale. Analyse linéaire, sans retour arrière, bornée à 2 048 caractères. Limites : le nom propre de la machine n'a pas de forme reconnaissable ; les identifiants sont retirés en position d'identifiants, et un secret écrit dans un segment ordinaire du chemin est indiscernable d'un nom. Une valeur tue n'apparaît ni dans la sortie, ni dans un journal, ni dans un message.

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
  u -->|"non"| c{"forme hôte:chemin, hôte hors de la liste fermée de noms ?"}
  s -->|"non"| tue["null et ORIGIN_REMOTE_NOT_DISCLOSED"]
  c -->|"non"| tue
  s -->|"oui"| j{"hôte et chemin dans le jeu de caractères admis ?"}
  c -->|"oui"| j
  j -->|"non"| tue
  j -->|"oui"| l{"hôte qui désigne la machine, hors http et https ?"}
  l -->|"oui"| tue
  l -->|"non"| r["adresse sans identifiants, requête, fragment, .git ni barre finale"]
```

## Décisions

### D1 — Liste d'admission de caractères et de schémas

[Décision de conception] Schémas : `https`, `http`, `ssh`, `git`. Hôte et chemin en caractères sûrs seulement. Le chemin d'une URL est jugé sous sa forme encodée : un échappement est admis (`%20`), sauf s'il code un séparateur (`@`, `:`, `?`, `#`, `/`, `\`) ou un caractère de contrôle. Précision retenue à la réalisation, dans le sens de D2 : l'échappement ne code qu'une espace ou un caractère admis du chemin, ce qui écarte aussi `%25` et tout caractère non ASCII ; la même règle vaut pour le chemin d'une forme SCP. Un `@` dans la requête ou le fragment fait taire l'adresse, comme un chemin vide, un port hors de 1 à 65535, une adresse IPv6 ou une valeur bordée d'espaces. `_` est admis dans l'hôte d'une forme SCP, qui peut être un alias SSH, et refusé dans celui d'une URL. L'hôte d'une forme SCP est refusé s'il est dans une liste fermée de noms, schémas et assistants de transport ; un nom absent de cette liste est lu comme un hôte, et un alias SSH nommé `git` est tu. Écarté : retirer de l'adresse ce qui ressemble à un secret, qui laisse passer ce qu'on n'a pas prévu.

### D2 — Taire plutôt que réparer

[Décision de conception] Le lecteur sait par la limitation qu'une adresse existe.

### D3 — Boucle locale

[Décision de conception] En `ssh`, en `git` et en forme SCP, le chemin qui suit un hôte de la machine est un chemin local : `localhost`, `*.localhost`, `127.0.0.0/8`, `0.0.0.0` et tout hôte écrit seulement en nombres sans être une IPv4 à quatre octets décimaux sont tus. Écarté : décoder ces écritures, dont la lecture varie selon les systèmes. `http` et `https` gardent l'adresse d'une forge locale, qui nomme un dépôt et non un chemin.

## Qualification des capacités

Qualifiée pour les formes de la grammaire, sous Windows et Linux ; les autres formes sont tues et déclarées.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Une forme courante devient muette | scénario « Formes courantes conservées » |

## Relecture de sécurité

Relecture indépendante faite le 2026-12-27 : chaque remarque est traitée, par le code et ses tests (boucle locale, liste de noms, longueur, barre finale) ou par une limite déclarée (secret dans le chemin, nom de la machine, empreinte `repositoryId`).

## Vérification

`./mvnw -B -ntp -pl minos-integration-git,minos-application,minos-mcp,minos-api,minos-cli,minos-app -am test` ; relecture de sécurité.

## Documentation durable à mettre à jour

Dossier `analyse-git.md` ; `docs/developer/multi-repo-git.md`, `docs/user/java-api.md` et `docs/user/cli.md`, qui décrivent la règle ; notes de version, qui disent ce qui est rendu et non ce qui l'était.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le remote rendu ne contient ni identifiant ni chemin local | URL réseau à identifiants, Forme SCP | D1 | 1.1, 1.2 | `GitRemoteDisclosureTest#aNetworkRemoteIsDisclosedWithoutCredentials`, `NetworkRemoteTest#aRecognisedAddressIsRendered` |
| même exigence | URL non analysable à identifiants, Remote local | D1, D2 | 1.1, 1.2 | `GitRemoteDisclosureTest#aLocalOrUnparsableRemoteIsWithheldAndDeclared` |
| même exigence | Identité inchangée | D2 | 1.1, 1.2 | `GitRemoteDisclosureTest#theIdentityOfARepositoryWithALocalRemoteDoesNotChange`, `GitRemoteDisclosureTest#theIdentityDoesNotDependOnTheRenderedAddress` |
| même exigence | Valeur hors grammaire | D1, D2 | 1.1, 1.2 | `GitRemoteDisclosureTest#aValueOutsideTheGrammarIsWithheldAndDeclared`, `GitRemoteDisclosureTest#aRandomValueOutsideTheGrammarIsWithheld`, `NetworkRemoteTest#anyOtherValueIsWithheld`, `NetworkRemoteTest#whatPrecedesAnAtSignIsNeverRendered`, `NetworkRemoteTest#aRenderedAddressHoldsAdmittedCharactersOnly`, `NetworkRemoteTest#aHugeHostileValueIsReadOnce`, `NetworkRemoteTest#aValueIsReadUpToTheLimitOfLength`, `GitRemoteDisclosureTest#aValueLongerThanTheLimitIsWithheldAndDeclared` ; CLI, API et MCP : `GitRemoteSurfacesTest#aValueOutsideTheGrammarIsWithheldEverywhere`, `GitRemoteSurfacesTest#aValueLongerThanTheLimitIsWithheldEverywhere` |
| même exigence | Boucle locale | D3 | 1.1, 1.2 | `NetworkRemoteTest#aHostThatNamesTheMachineIsWithheldExceptOverHttp`, `NetworkRemoteTest#noSpellingOfALoopbackAddressIsRendered` ; CLI, API et MCP : `GitRemoteSurfacesTest#aValueOutsideTheGrammarIsWithheldEverywhere`, `GitRemoteSurfacesTest#aCommonFormIsRenderedEverywhere` |
| même exigence | Formes courantes conservées | D1 | 1.1, 1.2 | `GitRemoteDisclosureTest#aNetworkRemoteIsDisclosedWithoutCredentials` ; CLI, API et MCP : `GitRemoteSurfacesTest#aCommonFormIsRenderedEverywhere` |

## Questions ouvertes

Aucune.
