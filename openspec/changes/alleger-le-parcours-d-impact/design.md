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

Le type privé `Candidate` porte : symbole, profondeur, confiance, candidat parent (absent pour une racine), relation suivie et sa confiance.
Il est immuable : remplacer le meilleur candidat d'un symbole ne modifie pas le chemin de ceux qui en descendent déjà, comme aujourd'hui.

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
    cli["minos impact, minos change-impact"]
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

La comparaison par identifiants ne sert qu'entre candidats de même profondeur, 32 au plus.

## Décisions

### D1 — Lien vers le parent, comparaison étape par étape

[Décision de conception] Deux chemins comparés ont la même longueur, puisque la profondeur passe avant. Comparer leurs identifiants un à un, de la racine vers
la feuille, donne l'ordre de la chaîne jointe par U+0000 : ce séparateur est le plus petit caractère, donc un identifiant préfixe d'un autre passe
devant dans les deux cas. Seul un identifiant qui contiendrait U+0000 pourrait différer ; la tâche 1.2 vérifie qu'aucun producteur de relation n'en crée.
Écarté : garder la signature en cache, qui garde le coût par relation.

### D2 — Pas de plafond de symboles visités

[Décision] Prise par le coordinateur selon la recommandation, réversible, non posée au propriétaire. Après D1, la mémoire du parcours suit le nombre de symboles et de relations du
snapshot déjà chargé. Un plafond ajouterait une limitation publique et une valeur sans source. À reprendre si la mesure 2.1 montre qu'un snapshot
accepté par le budget des vues épuise encore le tas.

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
| Un ordre différent à égalité | scénario « Chemins de même profondeur et de même confiance », écrit et vert avant la correction |
| Les candidats parents restent en mémoire | ils y étaient déjà, avec leur chemin ; la mesure 2.1 le confirme |

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test` ; `python scripts/architecture/check-module-boundaries.py`.

## Documentation durable à mettre à jour

Dossier `tests-lies-et-impact.md` (trois vues, traçabilité, relevé) ; index `docs/architecture/diagrams/capacites/README.md` (nombre de diagrammes) ; `docs/user/release-notes/unreleased.md`.

## Traçabilité

Exigence de toutes les lignes : tests-lies-et-impact › Le chemin d'un symbole impacté n'est construit que s'il est rendu.

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ci-dessus | Limite de résultats basse | D3, D4, séquence | 1.1, 1.3 | à écrire, `ImpactAnalysisServiceTest` |
| ci-dessus | Tous les résultats rendus | D4 | 1.1, 1.3 | à écrire, `ImpactAnalysisServiceTest` |
| ci-dessus | Plusieurs racines | D4 | 1.1, 1.3 | à écrire, `ImpactAnalysisServiceTest` (`analyzeRoots`, visible du package) |
| ci-dessus | Chemins de même profondeur et de même confiance | D1, activité | 1.2 | à écrire, `ImpactAnalysisServiceTest` |
| ci-dessus | Rapports de référence | D1 | 1.3 | `ImpactReferenceReportsTest`, `AdvancedImpactReferenceReportsTest` (existants) |

## Questions ouvertes

Coût sur un projet réel dense : mesuré par la tâche 2.1, sans effet sur la correction.
