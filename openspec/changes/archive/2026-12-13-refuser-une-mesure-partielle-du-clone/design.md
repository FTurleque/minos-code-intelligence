# Design

## Contexte

Motivation : voir `proposal.md` (Why). Le changement touche `RemoteCloneBudget` et sa classe interne `TreeMeter` (`minos-integration-git`, paquet `com.minos.integration.git`) et leur test.

## État vérifié au HEAD

Commit `6142537a4`.

| Fait | Preuve |
|---|---|
| `checkpoint()` rend une mesure nulle dès que `Files.exists` est faux, donc aussi quand l'existence est indécidable | `minos-integration-git/src/main/java/com/minos/integration/git/RemoteCloneBudget.java:39` |
| `postVisitDirectory` ne refuse une racine disparue que si le système lui transmet une exception | `RemoteCloneBudget.java:87-90` |
| Racine et répertoire supprimés pendant un parcours réel : le parcours se termine sans exception, sous Windows et sous Linux (JDK 21) | `RemoteCloneBudgetTest#aMeasuredRootRemovedWhileItIsListedFailsTheMeasure`, rouge avant le correctif |
| Un nom de 300 caractères rend `Files.exists` et `Files.notExists` faux sur les deux systèmes, et `checkpoint()` une mesure nulle | `RemoteCloneBudgetTest#aMeasuredRootWhoseExistenceCannotBeDecidedFailsTheMeasure`, rouge avant le correctif |
| Les appelants traitent toute `IOException` du budget comme un échec ou une entrée inutilisable | `JGitRemoteGitClient.java:87`, `:167` ; `JGitRemoteRepositoryMaterializer.java:235`, `:279`, `:341` |

Non mesuré : un système de fichiers autre que NTFS et ext4.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'exigence interdit une mesure partielle ou nulle ; le code en rend une dans deux cas | `openspec/specs/analyse-git/spec.md`, « La mesure du budget d'un clone distant échoue quand sa racine disparaît » | lignes ci-dessus | Corriger le code ; l'exigence nomme les deux cas (D1, D2) |
| L'exigence exclut un chemin absolu du message ; le scénario « Autre erreur d'accès à une entrée » demande de relancer l'exception du système, dont le message porte un chemin | même exigence | `RemoteCloneBudget.java`, `tolerateVanishedEntry` | Hors périmètre, y compris quand l'entrée refusée est la racine, lisible en attributs mais pas en contenu : la sortie publique passe par `PublicErrorMessages.sanitize` |

## Exigences couvertes

`analyse-git` › « La mesure du budget d'un clone distant échoue quand sa racine disparaît » (D1, D2).

## Objectifs et non-objectifs

Objectif : une mesure rendue porte sur une racine présente au début et à la fin de son parcours. Non-objectifs : détecter une racine supprimée puis recréée entre les deux contrôles ; détecter une suppression concurrente qui a déjà vidé la racine sans l'avoir encore retirée, dont chaque entrée disparue est ignorée.

## Responsabilités et frontières des composants

`RemoteCloneBudget` décide seul ; les appelants ne changent pas. Aucune dépendance entre modules ne change (ARCH-0068).

## Modèle de domaine et invariants

Invariant : une mesure nulle signifie que le système a signalé l'absence de la racine avant le parcours.

## Traitements et interactions

Un seul contrôle de la racine, sans suivre les liens, sert avant le parcours et à la fin du listage de la racine.

## États et transitions

Non applicable : aucun état nouveau.

## Contrats d'interface

Non applicable : classe interne au module.

## Persistance et intégrité

Non applicable : aucune donnée écrite.

## Transactions, concurrence et idempotence

Quand une éviction concurrente a retiré la racine avant la fin de son listage, l'entrée devient inutilisable. Si l'autre processus tient encore le bail d'éviction, la matérialisation en cours échoue (hors périmètre de la proposition) : la fenêtre de cet échec s'élargit à la durée de la mesure. Une éviction supprime le contenu avant la racine : si la racine existe encore à la fin de son listage, la taille de l'entrée peut être sous-comptée, sans effet sur ce qui est publié.

## Sécurité et isolation

Règle 1 (fail-closed) : un contrôle qui ne peut pas être fait échoue. Règle 7 : les deux messages sont fixes, sans chemin ; la cause reste attachée à l'exception.

## Erreurs et reprise

« remote repository clone root disappeared while it was measured » pour une racine disparue, « remote repository clone root cannot be read » pour une racine dont les attributs sont illisibles.

## Observabilité

Non applicable : aucun journal.

## Performance et mesure

Une lecture d'attributs de plus par mesure. Non mesuré.

## Compatibilité, migration et retour arrière

Aucune migration ; retour arrière par annulation du commit.

## Diagrammes

Non applicable : le diagramme du changement `refuser-la-disparition-de-la-racine-du-clone` reste exact, le contrôle s'ajoute à la fin du listage de la racine.

## Décisions

**D1 — La racine est relue à la fin de son listage.** [Décision] Le contrôle vit dans `TreeMeter.postVisitDirectory`, pour valoir pour tout parcours du compteur. Le placer dans `checkpoint()` après le parcours aurait été équivalent, mais hors de portée d'un test déterministe.

**D2 — Seule une `NoSuchFileException` vaut absence.** [Décision] `Files.readAttributes` sans suivi des liens remplace `Files.exists`, qui confond absence et échec de lecture.

## Qualification des capacités

Qualifiée sous Windows et sous Linux par les tests du module.

## Risques et compromis

- [Une racine en cours de suppression sous Windows répond par un refus d'accès] → la mesure échoue, ce qui est le résultat voulu.

## Vérification

`./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=com.minos.integration.git.*Test" "-Dsurefire.failIfNoSpecifiedTests=false"` sous Windows et sous WSL Ubuntu ; gates nommés dans la proposition ; `run_gates.py`. La couverture du scope `m25-remote-distributed-indexing` est mesurée par la CI.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/analyse-git.md` (traçabilité) et `docs/project/audits/2026-11-15/SUIVI.md`.

## Traçabilité

Exigence unique : analyse-git › La mesure du budget d'un clone distant échoue quand sa racine disparaît. Tests : `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java`. Les scénarios repris de l'exigence en vigueur gardent leurs tests.

| Scénario | Conception | Tâche | Test |
|---|---|---|---|
| Racine supprimée pendant un parcours réel | D1 | 1.1 | `aMeasuredRootRemovedWhileItIsListedFailsTheMeasure` |
| Racine dont l'existence ne peut pas être établie | D2 | 1.2 | `aMeasuredRootWhoseExistenceCannotBeDecidedFailsTheMeasure` |
| Racine qui n'existe pas encore | D2 | 1.2 | `aMeasuredRootThatDoesNotExistYetHasAnEmptyMeasure` |

## Questions ouvertes

Aucune.
