# Campagnes et tableaux de sprint

Une campagne réalise un ou plusieurs sprints de changements OpenSpec. Son plan et ses tableaux sont versionnés ici.

| Fichier | Contenu |
|---|---|
| [`campaigns/`](campaigns/)`<campagne>.json` | Le manifeste, écrit à la préparation de la campagne : sprints, changements, ordre, décisions et portée de l'accord du propriétaire. Le plan ne change plus une fois la campagne commencée |
| `<sprint>/SUIVI.md` | Le tableau du sprint, généré à partir du manifeste, des tâches cochées et du journal de la campagne |

## Ce que vaut un tableau

Le plugin d'agent FURY génère les tableaux ; il ne fait pas partie de ce dépôt. La première ligne de chaque tableau porte son marqueur et le nom de la campagne. Un tableau ne s'édite pas à la main.

Un tableau constate l'intégration locale à la date de son commit. Il est écrit avant la fusion de la pull request du sprint et n'est jamais mis à jour après elle.

| État | Sens |
|---|---|
| En attente | Le changement n'est pas proposé pour l'instant : il attend un autre changement, un verrou, une place ou l'ouverture de son sprint, ou il est suspendu |
| Prêt | Le changement est à réaliser ou en cours |
| Intégré localement | Ses tâches sont toutes cochées et le pilote de la campagne a déclaré ses commits intégrés à la branche du sprint |

La mention « CI et fusion non vérifiées » reste donc dans le tableau d'un sprint fusionné : elle dit ce que le générateur ne contrôle pas, pas l'état du sprint.

## Où lire la fusion et l'archivage

Le suivi de l'audit en cours fait foi pour la fusion et l'archivage : partir de l'[index des audits](../audits/README.md).
