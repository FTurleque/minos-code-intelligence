---
name: sprint15-audit-2026-11-15
description: "Sprint 15 de l'audit du 15/11 (7 constats Faibles du 06/12) : PR #878 à #881 fusionnées le 2026-12-12, archivés par la PR #882, suites #883 et #884, pièges"
metadata:
  type: project
---

Les 7 constats ouverts de la vérification du 06/12 sont traités par quatre changements OpenSpec, fusionnés le 2026-12-12 :
#878 garde git, #879 auto-tests A11, #880 règles 11 et 15 de la toolchain, #881 suivi, arc42 et gate des liens archivés.
Archivés par la PR #882, fusionnée le même jour. Les statuts de `findings.json` attendent la prochaine vérification de l'auditeur.

Suites fusionnées le 2026-12-13 : #883 (instantané apt, plancher JaCoCo de `TrustedRepositoryOpening`), #884 (AUD-SEC-11, réserves
de la revue de sécurité de #811). Écart E6 du dossier `analyse-git` laissé ouvert ; aucun changement OpenSpec actif.

Décisions du propriétaire (2026-12-12) : écriture de `commit.gpgsign` à une valeur fausse refusée ; tous les liens cassés
des archives corrigés, plus un gate ; fichiers de vérification du 06/12 versés par #881.

**Why:** les PR sont fusionnées en squash. Une branche d'archivage préparée avant la fusion, puis mise à jour avec `main`,
voit réapparaître sans conflit les dossiers actifs des changements déjà archivés ; les gates restent verts.

**How to apply:** après chaque mise à jour d'une branche d'archivage, `openspec list` doit être vide. Le propriétaire
fusionne souvent lui-même : relire l'état de la PR avant d'agir. Lancer `run_gates.py` complet depuis Git Bash : sous
PowerShell, `bash` est celui de WSL et `test_fetch_verified.py` échoue sur un chemin `N:/`. Le garde de push refuse un nom de branche tenu par une variable : l'écrire en toutes
lettres. Voir [[sprint14-audit-2026-11-15]].
