# Tasks

Origine : feuille de route, « Pont avec l'IDE ouvert », retirée par le propriétaire le 28 décembre 2026. Aucun constat d'audit, aucune exigence.

## 1. Documenter l'usage côte à côte

- [ ] 1.1 Relire en entier `https://www.jetbrains.com/help/idea/mcp-server.html` et sa version 2026.1, la plus ancienne que le plugin accepte ; corriger le tableau du design si une capacité a changé, et noter la date de lecture. Si la page est injoignable, garder le tableau du design et sa date de lecture, le 28 décembre 2026, et le dire dans le design
- [ ] 1.2 Ajouter à la fin de `docs/user/intellij-plugin.md` la section « Utiliser MINOS à côté du serveur MCP d'IntelliJ » selon D3 et D4 ; vérifier que chaque phrase sur IntelliJ est dans le tableau du design et qu'aucune ne compare qualité ou vitesse
- [ ] 1.3 Ajouter dans `docs/user/mcp.md`, section « GitHub Copilot dans IntelliJ / JetBrains », une phrase avec un lien relatif vers cette section ; vérifier que l'ancre existe et que `python scripts/docs/check-current-docs.py` passe

## 2. Retirer l'idée

- [ ] 2.1 Retirer la ligne « Pont avec l'IDE ouvert » de `docs/project/governance/ROADMAP.md` et ajouter la note datée de D5 au lot U7 de `docs/project/research/minos-evolution-2026-10/ROADMAP.md` ; vérifier que `git grep -n "Pont avec l'IDE" -- docs/project/governance` ne rend rien et que `python scripts/docs/product-facts.py --check` passe

## 3. Clôture

- [ ] 3.1 Rejouer `python .claude/scripts/run_gates.py` en entier et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 3.2 Relire le diff : documentation seule, aucun fichier du plugin ni aucun ADR modifié

## Workflow follow-up

- Archiver avec `openspec archive documenter-minos-a-cote-du-mcp-d-intellij --skip-specs`, puis relire `ROADMAP.md`, que d'autres changements modifient aussi.
