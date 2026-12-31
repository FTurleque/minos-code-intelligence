**Profil :** court — étude et textes ; aucun comportement exécutable ne change.

## Contexte

Motivation : `proposal.md` (Why). État vérifié au commit `010973bbd` :

- le quota d'écriture de Linux est déclaré `SUPERVISED_HARD_KILL`, mémoire et processus `OS_ENFORCED` (`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxBubblewrapWorkerSandboxBackend.java:191-201`) ;
- `/tmp` du bac à sable est un `--tmpfs` sans taille (même fichier, `:315-316`) ;
- R-11 est « résiduel / assumé » et DT-13 demande un quota « portable » (`docs/architecture/risks/register.md:16`, `:58`).

Essai du 2026-12-28, sous WSL2 (noyau 6.18, bubblewrap 0.9.0, compte ordinaire) : un `tmpfs` monté dans un espace de noms utilisateur avant bubblewrap arrête l'écriture à la taille demandée (1 Mio, essai sans bubblewrap) ; lié dans bubblewrap avec dix entrées au plus, il refuse la dixième création par `No space left on device` ; le processus parent lit ensuite le résultat. **Non vérifiés** : la borne en octets sous bubblewrap, Ubuntu 24.04 et sa restriction des espaces de noms, le coût en mémoire.

## Écarts

Non applicable : l'écart entre « portable » et l'ADR-0041 est l'objet de la proposition.

## Exigences couvertes

Non applicable : aucune exigence (`skip_specs: true`).

## Objectifs et non-objectifs

Non applicable : voir « What Changes » et « Hors périmètre » de la proposition.

## Responsabilités et frontières des composants

Non applicable : aucun composant modifié.

## Modèle de domaine et invariants

Non applicable : aucun type modifié.

## Traitements et interactions

Non applicable : aucun traitement modifié.

## États et transitions

Non applicable : aucun état modifié.

## Contrats d'interface

Non applicable : aucun contrat modifié.

## Persistance et intégrité

Non applicable : aucune donnée persistée.

## Transactions, concurrence et idempotence

Non applicable : aucun code.

## Sécurité et isolation

Non applicable au produit : la posture de SEC-0070 ne change pas. Les essais exécutent des commandes d'écriture écrites pour l'étude et une indexation hors ligne d'un projet d'essai du dépôt.

## Erreurs et reprise

Non applicable : aucun code.

## Observabilité

Non applicable : aucun code.

## Performance et mesure

Non applicable au produit ; les mesures de l'étude sont décrites en D2.

## Compatibilité, migration et retour arrière

Non applicable : des textes, rétablis par l'historique Git.

## Diagrammes

Non applicable : profil court.

## Décisions

### D1 — Une étude, pas une spécification

[Décision] du propriétaire, 2026-12-28 : aucun besoin de code distant non fiable, étude courte sous Linux, SEC-0070 inchangé.

### D2 — Cinq questions, dans l'ordre, avec arrêt

[Décision de conception] La première réponse négative à une question marquée « arrêt » termine l'étude. Une question sans réponse sur la cible ne l'arrête pas, mais interdit la conclusion positive.

| N° | Question | Réponse attendue | Arrêt |
|---|---|---|---|
| Q1 | Sur un Ubuntu 24.04 préparé comme le demande déjà `docs/user/remote-indexing.md` (bubblewrap, profil AppArmor `bwrap-userns-restrict`), un compte ordinaire monte-t-il un `tmpfs` borné dans un espace de noms utilisateur, **sans droit ni réglage supplémentaire** ? | commande et sortie ; sinon, le réglage supplémentaire nécessaire | oui, si un droit ou un réglage supplémentaire est exigé |
| Q2 | Sous bubblewrap, les octets **et** les entrées sont-ils bornés, à la borne exacte et juste au-delà ? | deux essais par dimension | oui |
| Q3 | Toutes les racines où un provider écrit peuvent-elles tenir dans ce montage, et MINOS peut-il lire l'artefact après la fin du job ? | liste des racines de la supervision, une réponse chacune | oui |
| Q4 | Que coûte ce montage dans la limite mémoire du job, face au plafond actuel de 8 Gio, qui est une valeur du code et non un besoin mesuré ? | pic mémoire d'un index réel, dans les deux montages | non |
| Q5 | Une image de fichier montée par `fuse2fs` évite-t-elle ce coût, sans droit d'administrateur ? | oui, non ou non essayé, avec la raison | non |

### D3 — Borne de l'étude

[Décision de conception] Les essais se font sous WSL2 seulement. Ce poste n'a pas d'Ubuntu 24.04 natif, et AppArmor est désactivé dans le noyau de WSL2 : Q1 n'y a donc pas de réponse valable pour la cible. Ce qui n'est pas répondu est écrit « non répondu ».

### D4 — Trois conclusions possibles

[Décision de conception]

- **Négative** : DT-13 est fermée, avec renvoi à la note ; la ligne de la feuille de route est retirée.
- **Positive** : DT-13 est réécrite en « durcissement Linux possible, sans besoin confirmé » et garde la note pour preuve. Rien n'est implémenté.
- **Partielle** : DT-13 garde les seules questions sans réponse. C'est l'issue attendue si Q2 et Q3 tiennent sous WSL2, puisque Q1 reste ouverte.

Dans les trois cas, le mot « portable » disparaît, R-11 reste résiduel et assumé, et seul le propriétaire peut rouvrir SEC-0070.

## Qualification des capacités

Non applicable : aucune capacité n'est qualifiée par une étude.

## Risques et compromis

Non applicable au produit. Risque de l'étude : conclure depuis WSL2 seul ; la conclusion positive y est donc interdite.

## Vérification

La note répond aux cinq questions, chacune avec sa commande, sa sortie et sa machine, ou « non répondu ». Les textes réécrits n'emploient plus « portable » et ne contiennent aucune revendication positive d'`OS_ENFORCED` pour le quota d'écriture ; la négation de R-11 (« jamais présenté comme `OS_ENFORCED` ») reste. Gates documentaires verts.

## Documentation durable à mettre à jour

- `docs/project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md` (nouveau) ;
- `docs/architecture/risks/register.md` (R-11, DT-13) ;
- `docs/project/governance/ROADMAP.md`, ligne « Quota disque imposé par le système » et limite R-11.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| Aucune (`skip_specs: true`) | Q1, Q2 | D2, D3 | 1.1 | note, « Q1 » et « Q2 », essai A |
| Aucune | Q3 | D2, D3 | 1.2 | note, « Q3 », essai B |
| Aucune | Q4, Q5 | D2, D3 | 1.3 | note, « Q4 » et « Q5 », essais C et D |
| Aucune | conclusion partielle et textes | D4 | 2.1, 2.2, 3.3 | note, « Conclusion » et « Ce qui reste à décider » ; R-11 et DT-13 du registre ; feuille de route |

Note : `docs/project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md`.

## Questions ouvertes

Aucune.
