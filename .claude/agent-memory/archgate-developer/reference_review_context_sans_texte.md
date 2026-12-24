---
name: reference-review-context-sans-texte
description: archgate review-context (0.18 et 0.61) ne renvoie que id/titre/domaine des ADR, pas Decision ni Do's and Don'ts
metadata:
  type: reference
---

Avec Archgate 0.18 et 0.61, `archgate review-context` (avec `--run-checks`, ou avec `--verbose` en 0.61) renvoie pour chaque ADR seulement `id`, `title`, `domain`, `rules` : aucun texte de décision ni de Do's and Don'ts (en 0.61, `--verbose` ajoute ces clés mais elles sont vides). Les ADR couvrent `**/*`, donc chaque domaine reçoit tous les fichiers modifiés.

**How to apply:** pour la revue, lire soi-même les sections `## Decision` et `## Do's and Don'ts` des ADR pertinents dans `docs/architecture/adr/` (ou `archgate adr show <id>`) et les fournir aux relecteurs ; ne pas leur transmettre un briefing construit depuis le JSON, il serait vide.
