---
name: archiver-des-la-fusion
description: Après la fusion du dernier changement OpenSpec d'un lot, archiver et mettre à jour le SUIVI sans attendre la demande ; pièges de l'archivage et des branches fusionnées en squash
metadata:
  type: feedback
---

Une PR fusionnée est suivie, sans que l'utilisateur le demande, de l'archivage de ses changements OpenSpec et de la mise à jour du `SUIVI.md` de l'audit. Avant de spécifier un constat, lire `SUIVI.md` et `openspec list` : il peut l'être déjà.

**Why:** des changements fusionnés sont restés actifs des jours faute d'archivage, et des constats déjà spécifiés ont été redemandés.

**How to apply:**
- Archiver dans l'ordre de fusion (`openspec archive -y <changement>`), puis ajouter une ligne de traçabilité par exigence au dossier de capacité : `check-capability-dossiers.py` la refuse avant l'archivage et l'exige après.
- Une exigence dont le code n'est pas livré sort du delta avant l'archivage.
- Valider avec `--strict` avant d'archiver : sans lui, une exigence de plus de 500 caractères n'est qu'un avertissement. Une exigence refusée après l'archivage se corrige en annulant l'archivage, puis en corrigeant le delta et en réarchivant.
- Une branche d'archivage mise à jour avec un `main` fusionné en squash voit réapparaître, sans conflit, les dossiers actifs déjà archivés : `openspec list` doit être vide après chaque mise à jour.
- Les statuts de `findings.json` appartiennent à l'auditeur : ne pas les modifier.

Voir [[fusion-pr-sans-suppression-anticipee]].
