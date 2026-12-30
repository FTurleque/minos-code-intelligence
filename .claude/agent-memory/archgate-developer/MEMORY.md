Mémoire partagée et versionnée : leçons durables seulement, types `feedback` et `reference`. Jamais de type `project` ou `user` ni d'état de chantier (numéros de PR, sprints, « reste à faire ») : il va dans le `SUIVI.md` de l'audit en cours ou dans OpenSpec. Gate : `scripts/quality/check-agent-memory.py`.

- [Fusion de PR sans suppression anticipée](feedback_fusion_pr.md) — vérifier MERGED avant de supprimer la branche ; auto-merge sur accord seulement ; accord par PR ; série et BEHIND
- [Archiver dès la fusion](feedback_archivage_openspec.md) — archivage et SUIVI sans attendre la demande ; lire SUIVI avant de spécifier ; `openspec list` vide après mise à jour
- [PR empilées sans CI](reference_pr_empilees_sans_ci.md) — base ≠ main = aucun check ; re-cibler puis fermer et rouvrir ; Gitleaks lit toutes les branches
- [Pannes de CI sans lien avec la PR](reference_ci_pannes_externes.md) — 429/404/503 de miroirs, JDK Ubuntu épinglé, avis OSV nouveau, `UNSTABLE`
- [Pièges d'outillage sous Windows](reference_outillage_windows.md) — Git Bash pour les gates, `tar` et lecteur, worktree, filtre binaire, garde de push
- [review-context sans texte d'ADR](reference_review_context_sans_texte.md) — Archgate 0.18 et 0.61 : lire Decision/Do's des ADR soi-même pour la revue
- [Imbrication Python vue par le superviseur](reference_superviseur_imbrication_python.md) — mesurée sur l'indentation ; vérifier à l'AST, ne pas reformater pour la taire
- [Vérifier un garde qui lit du shell](reference_garde_shell_verification.md) — comparer à ParseInput, rejouer en CRLF, entrées aléatoires (exception = commande laissée passer)
