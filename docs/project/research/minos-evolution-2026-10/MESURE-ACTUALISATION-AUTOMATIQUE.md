# Mesure — mettre l'index à jour quand les fichiers changent

Date : 30 décembre 2026. Statut : **étude, aucune capacité livrée**.
Origine : tâches U5-02 et U5-03 de la [roadmap de l'étude](ROADMAP.md), changement OpenSpec
`actualiser-l-index-quand-les-fichiers-changent`. Code du produit mesuré : commit `9a8253ac2`.

## En bref

La question était : une commande `minos watch`, qui réindexe un projet après chaque pause de travail, vaut-elle la
peine d'être développée ? La règle de décision a été écrite avant la mesure.

**Verdict : la règle n'est pas tenue. `minos watch` n'est pas développé.** Deux raisons, chacune suffisante :

1. **Le minimum n'est pas mesuré.** L'indexation TypeScript n'a pas pu tourner sous WSL2 : ni Node.js ni l'indexeur
   n'y sont installés. Le cinquième critère y est `NOT_RUN`.
2. **Sous Windows, aucun mécanisme ne tient les cinq critères.** Une mise à jour finit rarement avant la rafale
   suivante, et l'un des deux mécanismes bloque des renommages de dossiers.

Voir les modifications n'est pas le problème : rien n'a été manqué, et la relecture périodique tient les quatre
premiers critères sur les deux systèmes. Le problème est la durée d'une mise à jour, car aucun indexeur n'est
incrémental : tout le projet est réindexé à chaque fois.

**Réserve.** Le poste n'était pas au repos (voir « Charge du poste »). Les durées sous Windows sont donc trop longues,
et le cinquième critère serait à remesurer avant toute réouverture. La première raison ne dépend pas de la charge.

## La règle, écrite avant la mesure

Un même mécanisme doit tenir les cinq critères sous Windows **et** sous WSL2. TypeScript mesuré sur les deux systèmes
est le minimum ; sinon, arrêt.

| Critère | Mesure demandée | Seuil |
|---|---|---|
| Modifications manquées sans signal de perte | 200 modifications | 0 |
| Opérations de l'utilisateur bloquées | 50 suppressions et renommages de répertoires | 0 |
| Délai de détection médian | 30 écritures isolées | 5 s au plus |
| Délai de détection au 95e centile | les mêmes | 10 s au plus |
| Mises à jour finies avant la rafale suivante | séance rejouée, TypeScript, environ 1 500 fichiers | la moitié au moins |

## Ce qui a été mesuré

| | Windows | WSL2 |
|---|---|---|
| Système | Windows 10 Pro 10.0.19045 | Ubuntu, noyau 6.18.58.1, WSL 3.0.5.0 |
| Processeur | AMD Ryzen 7 5700G, 16 processeurs logiques | le même |
| Mémoire | 51 Go | 25 Go |
| Disque | SSD NVMe, disque local | système de fichiers de Linux |
| Java | 21.0.12.1 | 21.0.13.1 |
| Indexeur | scip-typescript 0.4.0, bac à sable réel | absent |
| Durée de la mesure | 60 min | 17 min |

Les deux mécanismes comparés sont `watch-service` (`java.nio.file.WatchService`, un abonnement par répertoire) et
`polling` (relecture de la taille et de la date toutes les 2 s). Le projet généré compte environ 1 500 fichiers
TypeScript, et 1 653 avec les dossiers d'essai de la détection ; la petite fixture en compte une dizaine. Le banc a réussi son contrôle de justesse avant chaque mesure.

La détection a été jouée deux fois sur le grand projet, dans les deux ordres : le verdict porte donc sur 400
modifications, 100 opérations et 60 écritures, le double de ce que la règle demande.

## Verdict critère par critère

### Windows

| Critère | Seuil | `watch-service` | `polling` |
|---|---|---|---|
| Modifications manquées | 0 | 0 sur 400 — **tenu** | 0 sur 400 — **tenu** |
| Opérations bloquées | 0 | 50 sur 100 — **non tenu** | 0 sur 100 — **tenu** |
| Délai médian | 5 s | 2 ms — **tenu** | 1 352 ms — **tenu** |
| Délai au 95e centile | 10 s | 3 ms — **tenu** | 1 994 ms — **tenu** |
| Mises à jour finies à temps | la moitié | 4 rafales sur 20 — **non tenu** | 3 rafales sur 20 — **non tenu** |
| Les cinq | | **non tenu** | **non tenu** |

### WSL2

| Critère | Seuil | `watch-service` | `polling` |
|---|---|---|---|
| Modifications manquées | 0 | 0 sur 400 — **tenu** | 0 sur 400 — **tenu** |
| Opérations bloquées | 0 | 0 sur 100 — **tenu** | 0 sur 100 — **tenu** |
| Délai médian | 5 s | moins de 1 ms — **tenu** | 1 233 ms — **tenu** |
| Délai au 95e centile | 10 s | 1 ms — **tenu** | 1 952 ms — **tenu** |
| Mises à jour finies à temps | la moitié | `NOT_RUN` | `NOT_RUN` |
| Les cinq | | **non mesuré** | **non mesuré** |

Les délais sont arrondis à la milliseconde inférieure. Aucune des 60 écritures isolées n'est restée sans signal, pour
aucun mécanisme, sur aucun système. Aucun fichier exclu n'a provoqué de signal.

Raison du `NOT_RUN`, telle que MINOS la donne : `managed scip-typescript 0.4.0 is not installed; machine prerequisite
(not shipped by MINOS): Node.js is not available in PATH`.

## La séance rejouée

La séance est **synthétique** : le projet n'a aucune séance réelle enregistrée. Elle compte 20 rafales et 142
écritures, avec des pauses de 5 à 180 s. Sa pause médiane est de 30 s : tenir le critère revient à peu près à finir
une mise à jour, détection et attente comprises, en 30 s. Ce point de bascule vient de la séance choisie. La conclusion
vaut pour elle, pas pour tous les usages : avec des pauses plus longues, le résultat serait meilleur.

| Windows, environ 1 500 fichiers | `watch-service` | `polling` |
|---|---|---|
| Rafales suivies d'une mise à jour finie à temps | 4 sur 20 | 3 sur 20 |
| Mises à jour finies à temps, sur celles lancées | 4 sur 15 | 3 sur 14 |
| Durée d'une mise à jour : médiane (de… à…) | 34 s (33 à 57) | 54 s (43 à 74) |
| Part de la séance passée à indexer | 62 % | 77 % |
| Part de la séance où l'index est à jour | 35 % | 20 % |

L'écart entre les deux colonnes ne permet pas de comparer les mécanismes : les séances se sont suivies, et la charge du
poste a changé entre elles.

**Et sur un poste calme ?** La fin de la première séance donne un indice : les autres programmes s'étaient presque arrêtés,
et les huit dernières mises à jour ont pris 33 à 34 s. Avec les 2 s d'attente, il faut alors une pause de plus de 35 s.
Or 8 pauses sur 20 dépassent 35 s, et une autre les égale : moins que les 10 nécessaires. Une mise à jour en cours peut
aussi retarder la suivante : 8 est donc un maximum. C'est un calcul, pas une mesure : il suggère que le critère serait
encore manqué.

## Durée d'une mise à jour sous Windows

Cinq mises à jour après la modification d'un seul fichier, pendant que le poste était chargé (médianes) :

| Étape | Petite fixture | Environ 1 500 fichiers |
|---|---|---|
| Préparation, dont l'empreinte | 1,9 s | 9,7 s |
| Indexeur | 6,3 s | 35,2 s |
| Publication | 1,6 s | 10,7 s |
| Vérification | 0,3 s | 3,5 s |
| Rétention | moins de 0,1 s | moins de 0,1 s |
| **Total** (de… à…) | **10,2 s** (10,0 à 10,3) | **60,2 s** (46,5 à 66,3) |
| Projet inchangé | 0,4 s | 6,7 s |

L'étape sémantique vaut zéro, car aucun fournisseur d'embeddings n'est configuré. L'indexeur n'a jamais modifié
l'arbre surveillé : une surveillance ne se relancerait pas elle-même.

## Effet sur le travail de l'utilisateur

Sous Windows, `watch-service` a bloqué **tous les renommages** de répertoires qui contiennent un sous-répertoire
surveillé : 25 sur 25 à chaque tour, aucune des suppressions. La même série sans détecteur n'a jamais échoué : le
blocage vient des abonnements. Sous WSL2, rien n'a été bloqué. Sur la petite fixture, le résultat est le même.

La relecture périodique ne bloque rien. Sur le grand projet, un passage dure 50 à 63 ms sous Windows et 14 à 17 ms sous
WSL2 (médianes des deux tours).

## Charge du poste

La règle du banc demande un poste au repos et refuse plus de 10 % de charge. **Cette condition n'a pas été remplie** :
d'autres programmes compilaient et testaient du Java, et le banc a écrit son avertissement sous les deux systèmes. La
mesure est publiée avec cette réserve, sans attendre un poste calme, parce que le minimum manquait déjà.

Charge totale du processeur, banc compris, relevée toutes les 6 à 20 s environ :

| Moment | Médiane | De… à… |
|---|---|---|
| Avant, pendant 1 min | 74 % | 10 à 97 % |
| Windows, toute la mesure | 76 % | 2 à 100 % |
| — fin de la première séance, seul moment calme | 8 % | 2 à 48 % |
| — seconde séance | 76 % | 21 à 100 % |
| WSL2, toute la mesure | 75 % | 22 à 100 % |

Ce que cela change :

- la charge allonge les mises à jour, donc elle a pu coûter des rafales au cinquième critère sous Windows ;
- elle n'explique pas les renommages bloqués, puisque le témoin joué au même moment n'échoue jamais ;
- elle ne peut qu'aggraver les délais et les modifications manquées, et ces critères sont tenus malgré elle.

## Ce qui n'est pas mesuré

- L'indexation TypeScript sous WSL2 : `NOT_RUN`, voir plus haut.
- L'indexation Java sous WSL2 : `NOT_RUN`. L'indexeur est présent, mais MINOS refuse de le lancer, car un fichier de son
  installation n'est pas celui attendu ; il demande de le réinstaller par `minos tools install scip-java`.
- Java sous Windows : `NOT_RUN`, cette indexation n'existe que par WSL2 (SEC-0074).
- Les autres langages, un partage réseau, les embeddings, un projet réel et une séance réelle.
- Sous Windows, l'effet d'une variable `JAVA_HOME` sur le bac à sable : le banc refuse de partir quand elle existe.

## Pour rouvrir l'idée

La décision revient au propriétaire. Il faudrait :

1. un poste au repos pendant environ deux heures ;
2. sous WSL2, Node.js pour Linux installé sous `/usr`, puis `minos tools install scip-typescript` ;
3. de préférence, une séance d'édition réelle enregistrée, fixée avant la mesure ;
4. la même règle, sans changer un seuil au vu des chiffres de cette page.

Le mécanisme à retenir serait `polling` : l'autre bloque des renommages sous Windows. Le gain décisif viendrait
d'ailleurs : une mise à jour nettement plus courte que 30 s, donc un indexeur incrémental ou une étape d'indexation plus
rapide.

## Refaire la mesure

Mode d'emploi, définitions et limites du banc : `benchmarks/watch/README.md`.
