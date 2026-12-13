---
name: sprint14-audit-2026-11-15
description: "Sprint 14 de l'audit du 15/11 : trois changements fusionnés le 2026-12-05 (#866-#868), dérogation OSV glob (#869) ; tout soldé par #866-#874 le 2026-12-06"
metadata:
  type: project
---

Sprint 14 (7 constats de la vérification du 02/12) : spécifié par la PR #863 (2026-12-02). Les six décisions ont été
retenues selon la recommandation du design le 2026-12-05. Fusionnés le 2026-12-05 : #866 (AUD-QUA-16/17),
#867 (AUD-ARC-20, AUD-TST-16), #868 (AUD-SEC-18). AUD-QUA-15 était déjà traité par #863. Les changements des
sprints 13 et 14 sont archivés par #870 (2026-12-06), capacité `garde-fous-d-agent` et son dossier créés.
AUD-SEC-17 : #872 (marketplaces épinglés par `ref` SHA, gate `check-agent-plugins.py`), archivé par #873 ; plus
aucun changement OpenSpec actif. La distribution Archgate remplace son unique commit à chaque publication : le
`ref` épinglé casse alors le chargement du plugin et doit être remonté (supply-chain.md « Plugins d'agent »).

Restes soldés par #874 (2026-12-06) : 2.4 et 5.3 constatées par le propriétaire (les demandes `ask` des hooks
s'affichent bien en mode automatique), ARCH-0087 complété (D5 option a). Ne restent que la veille du `ref` Archgate
et la dérogation `glob` (échéance 2027-01-15).

Un avis OSV publié en cours de route fait échouer le check exigé `osv-scan` sur **toute** PR, sans lien avec son
contenu : GHSA-c6wh-w8c3-cv3g sur glob 7.2.3 (verrou scip-python), dérogé jusqu'au 2027-01-15 par #869.

**Why:** l'utilisateur a demandé de spécifier des constats qui l'étaient déjà : toujours lire SUIVI.md et
`openspec list` avant de rédiger.

**How to apply:** pour un `osv-scan` rouge sur une PR qui ne touche aucune dépendance, lire le log (ligne
« Total N package affected »), puis proposer une dérogation à échéance dans le `osv-scanner.toml` du dossier du
verrou (supply-chain.md « Verrous npm ») dans une PR séparée ; pour un 429 Maven Central, `gh run rerun --failed`
une fois le run terminé. Les sous-agents parallèles partagent le scratchpad : leur donner des sous-dossiers nommés.
