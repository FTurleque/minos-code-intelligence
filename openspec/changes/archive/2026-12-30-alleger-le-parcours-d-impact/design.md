**Profil :** complet — le parcours d'une analyse exposée par trois surfaces change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Intelligence de code » (`minos-application`, package `com.minos.impact`).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, fichier `minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java`.

| Fait | Preuve |
|---|---|
| Ordre des candidats : profondeur, confiance décroissante, signature du chemin, identifiant | `:56-60` |
| Parcours complet, puis tri et coupe | `:81-82`, `:129-130`, `:245-260` |
| Chaque relation suivie crée une liste copiée, une étape et une signature | `:224-241` |
| La copie est double : `append`, puis `List.copyOf` dans le constructeur de `Candidate` | `:372-377`, `:414-418` |
| La signature joint les identifiants de relation par U+0000, par concaténations successives | `:379-381` |
| Le candidat est comparé au meilleur connu seulement après cette construction | `:189-192`, `:390-404` |
| Les chemins ne sont lus que par `toImpactedSymbol`, pour les symboles et tests retenus | `:295-304` |
| Rapports de référence comparés par empreinte | `ImpactReferenceReportsTest`, `AdvancedImpactReferenceReportsTest` |
| Un banc mesure déjà durée et octets alloués d'un impact | `minos-bootstrap/src/test/java/com/minos/bootstrap/scalability/SnapshotScalabilityBenchmark.java` |

Mesures de l'audit, non rejouées ici : graphe synthétique de 66 000 symboles et 256 000 relations, profondeur 32 : 3 930 Mio alloués avec
une limite de 10 000 et 3 928 Mio avec une limite de 1 ; profondeur 4 : 31 Mio. Aucun projet réel dense n'a été mesuré.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| `limit` borne la réponse, pas le travail | `rankWithinLimit` | attente de l'appelant | Coût réduit par ce changement ; travail complet assumé (D3) |

## Exigences couvertes

- tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu : D1, D3, D4.

## Objectifs et non-objectifs

Objectif : un coût mémoire qui suit les symboles et relations du snapshot, pas la longueur des chemins. Non-objectif : un temps garanti.

## Responsabilités et frontières des composants

`ImpactAnalysisService` seul. `ImpactPathStep`, `ImpactedSymbol` et `ImpactAnalysisReport`, publics, ne changent pas. Aucune dépendance de module nouvelle (ARCH-0068).

## Modèle de domaine et invariants

Le type privé `Candidate` porte : symbole, profondeur, confiance, candidat parent (absent pour une racine) et relation suivie, qui donne la confiance de l'étape.
Il est immuable, et un symbole n'est développé qu'une fois son meilleur candidat connu : le lien vers le parent ne change plus.

## Traitements et interactions

Voir les vues.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

Aucun changement. Un constructeur visible du package reçoit l'observateur des constructions de chemin (D4) ; le constructeur public sans
argument, aujourd'hui implicite, est alors écrit.

## Persistance et intégrité

Non applicable : aucune donnée écrite.

## Transactions, concurrence et idempotence

L'état du parcours reste local à l'appel.

## Sécurité et isolation

Un index hostile peut décrire un graphe dense. La réduction du coût abaisse ce que coûte un appel valide ; aucun refus n'est ajouté.

## Erreurs et reprise

Inchangées.

## Observabilité

Inchangée.

## Performance et mesure

Aucun seuil de durée. La preuve est un compte de chemins construits (D4). La tâche 2.1 mesure octets alloués et durée avant et après, sur un graphe
synthétique et sur le plus gros snapshot réel disponible, et consigne le résultat ici.

Mesure du 30 décembre 2026, sous Windows, Java 21, programme jetable non versionné : 33 couches, relations tirées au hasard à graine fixe vers la
couche précédente, identifiants de la forme `rel:` et empreinte, vue de lecture et index construits avant la mesure. Même programme, mêmes options
(`-Xmx640m`, 7 appels), classes d'avant puis d'après. Octets alloués par le fil appelant au dernier appel, durée médiane. Le poste était chargé par d'autres
builds : les durées sont des ordres de grandeur.

| Graphe | Profondeur, limite | Alloué avant | Alloué après | Durée avant | Durée après |
|---|---|---|---|---|---|
| 66 000 symboles, 256 000 relations | 32, 1 | 3 513 Mio | 72 Mio | 2,5 s | 0,7 s |
| même graphe | 32, 10 000 | 3 516 Mio | 76 Mio | 1,9 s | 0,6 s |
| même graphe | 4, 10 000 | 31 Mio | 12 Mio | 0,1 s | 0,1 s |
| 8 250 symboles, 256 000 relations | 32, 1 | 3 496 Mio | 55 Mio | 1,1 s | 0,2 s |
| même graphe | 32, 10 000 | 3 498 Mio | 64 Mio | 1,2 s | 0,2 s |
| même graphe | 4, 10 000 | 27 Mio | 8 Mio | moins de 0,1 s | moins de 0,1 s |

Les rapports d'avant et d'après ont la même empreinte sur les six lignes. Le budget des vues estime ces graphes à 338 et 282 Mio : il
les admet à partir d'un tas de 676 et 564 Mio (50 %, réglage par défaut), ou de 423 et 353 Mio au réglage maximal de 80 %. Avec `-Xmx400m`, les
deux versions répondent aussi.

Snapshot réel non disponible : le worktree n'en contient aucun, et `SnapshotScalabilityBenchmark` demande un corpus préparé hors du dépôt. Il n'a
pas été lancé.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : rétablir la copie.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui profite d'un parcours moins coûteux ? | Surfaces, Intelligence de code, Persistance | Le chemin d'un symbole impacté n'est construit que s'il est rendu | `docs/architecture/diagrams/capacites/tests-lies-et-impact.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | À quel moment un chemin est-il construit ? | Surfaces, Intelligence de code | même exigence | même dossier |
| Activité ou décision | flowchart (activité) | Que devient un candidat atteint par une relation ? | Intelligence de code | même exigence | même dossier |
| Domaine | classDiagram (UML) | Non applicable : `Candidate` est privé, aucun record public ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Qui profite d'un parcours moins coûteux ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; seul `ImpactAnalysisService` change · Exigences : tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["minos impact, minos change-impact, minos ide impact-v2"]
    mcp["minos_impact, minos_impact_v2, minos_change_impact"]
  end
  subgraph intel["Intelligence de code : minos-application"]
    query["LocalProjectImpactQuery"]
    change["ChangeImpactService"]
    adv["AdvancedImpactService"]
    service["ImpactAnalysisService"]
  end
  subgraph pers["Persistance : minos-engine"]
    edges["IncomingRelationships"]
  end
  cli --> query
  cli --> change
  cli --> adv
  mcp --> query
  mcp --> change
  mcp --> adv
  adv --> query
  query --> service
  change --> service
  service --> edges
```

Toutes les voies d'impact passent par le même parcours : une seule correction les couvre. L'API Java, omise, suit la voie de `LocalProjectImpactQuery`.

### À quel moment un chemin est-il construit ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu

```mermaid
sequenceDiagram
  autonumber
  actor U as Appelant
  participant Q as LocalProjectImpactQuery
  participant S as ImpactAnalysisService
  participant E as IncomingRelationships
  U->>Q: analyzeImpact(projet, symbole, profondeur, limite)
  Q->>S: analyze(vue, requête)
  alt racine inconnue, externe ou générée
    S-->>Q: UsageException
    Q-->>U: erreur d'usage, aucun parcours
  else racine locale
    loop chaque candidat retiré de la file
      S->>E: incoming(symbole)
      E-->>S: relations entrantes
      S->>S: candidats liés à leur parent, sans chemin
    end
    S->>S: rankWithinLimit
    S->>S: chemin de chaque symbole ou test rendu
    S-->>Q: ImpactAnalysisReport
    Q-->>U: rapport identique à celui d'avant
  end
```

Le chemin naît après la coupe : la limite de résultats borne enfin le nombre de chemins construits.

### Que devient un candidat atteint par une relation ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu

```mermaid
flowchart TD
  debut(["relation entrante suivie"]) --> lien["Candidat : parent, relation, profondeur, confiance"]
  lien --> connu{"symbole déjà atteint ?"}
  connu -->|"non"| garde["Retenu et mis en file"]
  connu -->|"oui"| prof{"profondeur ou confiance différente ?"}
  prof -->|"oui, meilleur"| garde
  prof -->|"oui, moins bon"| rejet(["Écarté, aucun chemin construit"])
  prof -->|"non"| ids["Comparer les identifiants de relation, de la racine vers la feuille"]
  ids -->|"meilleur"| garde
  ids -->|"égal ou moins bon"| rejet
  garde --> rendu{"rendu dans la limite ?"}
  rendu -->|"non"| fin(["Aucun chemin construit"])
  rendu -->|"oui"| chemin(["Chemin reconstruit par les parents"])
```

La comparaison par identifiants ne sert qu'entre candidats de même profondeur, 32 au plus. Un candidat atteint par `RELATED_TEST` passe la même
comparaison une seconde fois, parmi les seuls chemins de test du symbole : il peut donc être rendu comme test sans être le meilleur chemin.

## Décisions

### D1 — Lien vers le parent, comparaison étape par étape

[Décision de conception] Deux chemins comparés ont la même longueur, puisque la profondeur passe avant. Comparer leurs identifiants un à un, de la racine vers
la feuille, donne l'ordre de la chaîne jointe par U+0000 : ce séparateur est le plus petit caractère, donc un identifiant préfixe d'un autre passe
devant dans les deux cas. Seul un identifiant qui contiendrait U+0000 pourrait différer. [Existant vérifié] Aucun producteur n'en crée : les trois
classes qui calculent un identifiant de relation (`DependencyDerivationService`, `RelatedTestDerivationService` dans `minos-engine`,
`ScipRelationshipNormalizer` dans `minos-provider-scip`) écrivent toutes `rel:` suivi d'une empreinte SHA-256 en hexadécimal. `SnapshotEntityCodec` relit
l'identifiant enregistré sans contrôler ses caractères : seul un snapshot écrit par un autre outil que MINOS pourrait en contenir.
Écarté : garder la signature en cache, qui garde le coût par relation.

### D2 — Pas de plafond de symboles visités

[Décision] Prise par le coordinateur selon la recommandation, réversible, non posée au propriétaire. Après D1, la mémoire du parcours suit le nombre de symboles et de relations du
snapshot déjà chargé. Un plafond ajouterait une limitation publique et une valeur sans source. À reprendre si la mesure 2.1 montre qu'un snapshot
accepté par le budget des vues épuise encore le tas.

[Existant vérifié] Conclusion de la tâche 2.2 : la question ne se pose pas. Un symbole n'est développé qu'une fois, car un chemin meilleur de même
profondeur vient d'une profondeur déjà traitée ; il y a donc au plus un candidat par relation, de quelques dizaines d'octets, quand le budget des
vues compte 1 120 octets par relation (`SnapshotLimits`, `InMemoryCodeKnowledgeStore`). Les chemins rendus sont bornés par 10 000 résultats, autant
de tests et 32 étapes. Les deux graphes mesurés passent avec un tas de 400 Mio, plus petit que celui qui les ferait
admettre au réglage par défaut (« Performance et mesure »).

### D3 — Le parcours reste complet

[Décision de conception] S'arrêter à la limite de résultats changerait `MAX_DEPTH_REACHED`, les limitations sur les cibles externes ou générées, et le
meilleur chemin de test, qui dépendent de tout le parcours.

### D4 — Prouver par un compte

[Décision de conception] Un observateur, visible du package, est appelé à chaque construction de chemin. Écarté : un seuil d'octets, qui varie avec la JVM.

## Qualification des capacités

Impact : inchangée, partielle par ses limitations déclarées. Windows et Linux identiques.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un ordre différent à égalité | scénario « Chemins de même profondeur et de même confiance », et 1 000 graphes engendrés comparés à l'ancien algorithme gardé dans les tests ; les deux verts avant et après la correction |
| Les candidats parents restent en mémoire | ils y étaient déjà, avec leur chemin ; la mesure 2.1 le confirme |

## Vérification

Tests ciblés d'impact de `minos-application`, `minos-bootstrap`, `minos-cli`, `minos-mcp`, `minos-api` et `minos-app`, goldens compris ;
`python scripts/architecture/check-module-boundaries.py`. La suite entière est lancée par le pilote sur le résultat intégré.

Rouges relevés avant la correction, l'observateur posé là où l'ancien code copiait le chemin : 501 chemins construits pour 1 rendu (limite de 1), 501 pour 130
rendus (tous les résultats), 509 pour 1 rendu (trois racines). Deux comparaisons fausses, de la feuille vers la racine et sur la dernière relation seule, font
échouer le test des graphes engendrés, celui des identifiants préfixes et `ImpactReferenceReportsTest`.

## Documentation durable à mettre à jour

Dossier `tests-lies-et-impact.md` (trois vues, traçabilité, relevé) ; index `docs/architecture/diagrams/capacites/README.md` (nombre de diagrammes) ; `docs/user/release-notes/unreleased.md`.

Bilan : tous faits. Reste à l'archivage : déplacer dans « Traçabilité » la ligne de « Exigences à rattacher à l'archivage » du dossier.

## Traçabilité

Exigence de toutes les lignes : tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu.

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ci-dessus | Limite de résultats basse | D3, D4, séquence | 1.1, 1.3 | `ImpactPathConstructionTest#aLowResultLimitBuildsOnlyTheRenderedPaths` |
| ci-dessus | Tous les résultats rendus | D4 | 1.1, 1.3 | `ImpactPathConstructionTest#renderingEveryResultBuildsFewerPathsThanRelationshipsFollowed` |
| ci-dessus | Plusieurs racines | D4 | 1.1, 1.3 | `ImpactPathConstructionTest#severalRootsBuildOnlyTheRenderedPaths` (`analyzeRoots`, que `ChangeImpactService` appelle) |
| ci-dessus | Chemins de même profondeur et de même confiance | D1, activité | 1.2 | `ImpactPathConstructionTest#equalPathsAreOrderedByTheirRelationshipIdentifiersFromTheRoot`, `#generatedGraphsAnswerLikeTheTraversalThatBuildsEveryPath` |
| ci-dessus | Rapports de référence | D1 | 1.3 | `ImpactReferenceReportsTest`, `AdvancedImpactReferenceReportsTest` (existants), verts sous Windows ; Linux : job « Verify (ubuntu-24.04) », après le push |

## Statut d'audit

Statut proposé pour AUD-PERF-18 : corrigé par ce changement. Le parcours reste complet (D3), sans plafond de symboles visités (D2). Le suivi
de l'audit n'est pas modifié ici.

## Questions ouvertes

Coût sur un projet réel dense : non mesuré, faute de snapshot réel ; sans effet sur la correction.
