## ADDED Requirements

### Requirement: Chaque release publiée a sa note de version
Chaque version publiée par un tag final `vX.Y.Z` (préversions exclues) SHALL avoir une note `docs/user/release-notes/X.Y.Z.md`, en français, qui ne décrit que ce que contient le tag. Le `README.md` SHALL renvoyer à la note de la dernière release publiée.

#### Scenario: Notes des releases publiées
- **WHEN** `git tag -l | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | while read t; do test -f "docs/user/release-notes/${t#v}.md" || echo "$t"; done` est exécutée
- **THEN** elle n'affiche rien
- **AND** sur une copie du dépôt sans `1.3.0.md`, elle affiche `v1.3.0`

#### Scenario: Lien du README vers la dernière release
- **WHEN** `t=$(git tag -l | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1); git grep -n "release-notes/${t#v}.md" README.md` est exécutée
- **THEN** la recherche rend au moins une ligne
