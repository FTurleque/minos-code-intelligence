---
name: fusion-pr-sans-suppression-anticipee
description: Fusion d'une PR MINOS — vérifier MERGED avant toute suppression de branche ; auto-merge seulement sur accord du propriétaire ; accord explicite par PR ; mise à jour d'une série de PR
metadata:
  type: feedback
---

Ne jamais enchaîner `gh pr merge` et la suppression de la branche distante dans une même commande : vérifier d'abord `state == MERGED` (et `mergeStateStatus == CLEAN` avant la fusion, une PR BEHIND est refusée). Chaque fusion demande un accord explicite pour cette PR : un accord donné pour d'autres ne la couvre pas.

**Why:** une fusion refusée (branche BEHIND) suivie de la suppression de la branche ferme la PR, et repousser la branche ne permet pas de la rouvrir : il faut en ouvrir une autre. GitHub supprime de toute façon la branche distante à la fusion sur ce dépôt.

**How to apply:**
- Avant `gh pr merge --merge`, lire les checks et `mergeStateStatus` ; après, lire `state` et `mergeCommit`. Le propriétaire fusionne souvent lui-même : relire l'état de la PR avant d'agir.
- La fusion automatique est permise par le réglage du dépôt. Ne l'activer que si l'accord du propriétaire la nomme pour cette PR (l'accord d'une campagne FURY le dit) ; sinon, attendre qu'il signale le CI vert.
- En série, chaque fusion rend les autres PR BEHIND, et chacune refait un CI complet : fusionner d'abord celle dont le CI a tourné sur un `main` à jour. `gh pr update-branch` lancé aussitôt après une fusion peut prendre l'ancien `main` : vérifier par `git merge-base --is-ancestor <fusion> <nouvelle tête>`.
- Les PR d'une série qui modifient des lignes voisines du `SUIVI.md` se heurtent : écrire le suivi dans une seule.

Voir [[pr-empilees-sans-ci]].
