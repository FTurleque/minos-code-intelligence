**Profil :** complet — le chemin de contrôle d'une primitive de sécurité change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Socle d'E/S » (`minos-engine`, package `com.minos.io`).

## État vérifié au HEAD

[Existant vérifié] au commit `ef2c2f446`.

| Fait | Preuve |
|---|---|
| Sans `SecureDirectoryStream`, l'ouverture suit la voie `openAndVerifyWhileHeld` | `minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java:107-112` |
| Contrôle des parents, ouverture sans suivre de lien, contrôle des parents, attributs du fichier, chemin réel du fichier | même fichier, `:269-304` |
| Un parent lien, objet spécial ou autre qu'un répertoire est refusé par ses attributs | même fichier, `:312-314` |
| Le parent est ensuite résolu sans suivre les liens, et comparé à la racine | même fichier, `:315-317` |
| `relative` est normalisé, sans `..` ni partie absolue | même fichier, `requireConfinedRelativePath` |
| L'empreinte ouvre chaque fichier par cette primitive | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:335-336` |

### Mesure de départ

Windows 10 Pro 19045, NTFS, Java 21.0.12.1, 4 337 fichiers du dépôt, profondeur moyenne 5,7, deux passes :

| Étape, pour tous les fichiers | Passe 1 | Passe 2 |
|---|---|---|
| Lecture directe | 0,34 s | 0,34 s |
| Ouverture confinée et lecture | 20,4 s | 19,5 s |
| Attributs de chaque parent, une fois | 0,15 s | 0,15 s |
| Attributs et chemin réel de chaque parent, une fois | 7,9 s | 8,7 s |
| Chemin réel du fichier, liens suivis | 1,7 s | 2,0 s |
| Ouverture confinée sans la résolution des parents, et lecture | 3,1 s | 3,5 s |

Mesure faite par un programme jetable qui compile la classe seule.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Aucun test ne place une jonction ailleurs que juste sous la racine, ni ne remplace un parent pendant l'ouverture sous Windows | `ConfinedFileOpenerWindowsJunctionTest` | garantie décrite par la Javadoc de la classe | Tâche 1.1, à confirmer par l'agent avant d'écrire |

## Exigences couvertes

- stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin : D1, D2.
- stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau : D1.

## Objectifs et non-objectifs

Objectif : retirer un travail qui ne refuse rien de plus. Non-objectif : promettre la preuve d'identité des parents que Windows n'offre pas ici.

## Responsabilités et frontières des composants

`ConfinedFileOpener` seul. Aucun appelant ne change.

## Modèle de domaine et invariants

Non applicable : aucun type public ne change.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Aucun changement de signature publique ni de message de refus.

## Persistance et intégrité

Non applicable : lecture seule ; l'empreinte d'un projet reste identique.

## Transactions, concurrence et idempotence

Le remplacement concurrent d'un parent reste contrôlé avant et après l'ouverture. Aucun état statique modifiable (exigence existante).

## Sécurité et isolation

La résolution retirée ne suit pas les liens : partant d'une racine canonique et d'un chemin sans `..`, elle rend un chemin
sous la racine dès que les attributs ont accepté le parent. Ce qui refuse une évasion reste : les attributs de chaque
parent, deux fois, et le chemin réel du fichier, liens suivis, canal ouvert. Relecture des
sources de Java 21.0.12.1 (`sun.nio.fs`) : tout point de réanalyse est `isSymbolicLink` ou `isOther`, et le chemin réel
d'un parent est un préfixe de celui du fichier. Seul écart connu, sans évasion : la « Limite déclarée » de la proposition.

## Erreurs et reprise

Mêmes exceptions. Un parent illisible échoue par la lecture de ses attributs.

## Observabilité

Non applicable.

## Performance et mesure

Mesure avant et après par l'empreinte du corpus source, tâche 2.2. Aucun seuil de durée n'est fixé : l'exigence compte des résolutions, stables d'un poste à l'autre.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : rétablir la résolution.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui paie le coût de l'ouverture confinée ? | Socle d'E/S, Indexation, Surfaces | Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | `docs/architecture/diagrams/capacites/stockage-prive-et-secrets.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : primitive interne, sa vue d'activité montre les refus | | | |
| Activité ou décision | flowchart (activité) | Quels contrôles un fichier passe-t-il, et lequel disparaît ? | Socle d'E/S | les deux exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : rien de tel ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien de tel ne change | | | |
| Packages | flowchart (packages) | Non applicable : rien de tel ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : rien de tel ne change | | | |
| Déploiement | flowchart (déploiement) | Non applicable : rien de tel ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : rien de tel ne change | | | |

### Qui paie le coût de l'ouverture confinée ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant · Exigences : stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin

```mermaid
flowchart LR
  index["minos index"] --> empreinte["ProjectFingerprintService"]
  fraicheur["minos_snapshot_freshness"] --> empreinte
  source["LocalSourceReader"] --> ouverture
  empreinte --> ouverture["ConfinedFileOpener"]
  ouverture --> posix["descripteurs de répertoire : Linux"]
  ouverture --> chemins["chemins revalidés : Windows"]
```

L'empreinte ouvre chaque fichier du projet ; seule la voie Windows change.

### Quels contrôles un fichier passe-t-il, et lequel disparaît ?

Type : flowchart (activité, adaptation UML) · Portée : existant et cible · Exigences : les deux exigences du delta

```mermaid
flowchart TB
  debut["chemin relatif normalisé"] --> avant["attributs de chaque parent, sans suivre de lien"]
  avant -->|"lien, jonction, objet spécial"| refus["refus de confinement"]
  avant --> retire["chemin réel de chaque parent (retiré)"]
  avant --> ouvre["ouverture sans suivre de lien"]
  ouvre --> apres["attributs de chaque parent, canal ouvert"]
  apres -->|"parent remplacé"| refus
  apres --> feuille["attributs et chemin réel du fichier, liens suivis"]
  feuille -->|"hors de la racine"| refus
  feuille --> rendu["canal rendu"]
```

## Décisions

### D1 — Retirer la résolution des parents, garder leurs attributs

[Décision de conception] Écarté : un cache des parents contrôlés, qui ouvrirait une fenêtre de remplacement ; un appel natif par descripteur, qui demanderait du code propre à Windows dans le socle.

### D2 — Prouver par un compte, pas par une durée

[Décision de conception] Une entrée non publique reçoit du test les deux lectures (attributs, chemin réel), pour son seul appel, comme le traitement `beforeOpen` existant.

## Qualification des capacités

Qualifiée sous Windows et Linux si les tests passent sur les deux. L'absence de preuve d'identité des parents sous Windows reste déclarée dans la Javadoc.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un refus dépendait de la résolution retirée | tâche 1.1, tests adverses écrits et verts avant la correction ; relecture de sécurité |

## Vérification

`./mvnw -B -ntp -pl minos-engine,minos-application -am test` sous Windows ; les mêmes classes de test sous WSL ; `python scripts/remediation/check-p0-p2.py`.

## Documentation durable à mettre à jour

Dossier `stockage-prive-et-secrets.md` ; `docs/user/mcp.md` si la durée de `minos_snapshot_freshness` y est écrite ; `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | tous | D1, D2 | 1.2, 2.1 | à remplir |
| stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau | tous | D1 | 1.1 | à remplir |

## Questions ouvertes

Aucune.
