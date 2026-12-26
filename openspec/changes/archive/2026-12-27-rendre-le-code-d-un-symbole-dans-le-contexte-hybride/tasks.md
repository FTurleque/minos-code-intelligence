## 1. Contenu rendu

- [x] 1.1 Rouge : dans `HybridContextDeduplicationTest` (`minos-application`), tests des scénarios « Lignes de source au rang des métadonnées », « Lignes de source classées au-delà du budget » et « Lignes de source non classées » ; dans `HybridContextSelectionTest` (`minos-bootstrap`), la règle livrée devient « lignes de source au rang du mieux classé » (recherche-semantique › Le contexte hybride ne rend qu'un document par symbole ; › Une omission de doublon dans le contexte hybride est déclarée). Preuve (2026-12-26) : 4 échecs avant correction, 2 dans chaque classe ; « Lignes de source non classées » passait déjà.
- [x] 1.2 Correction selon D1 à D3 dans `HybridContextBuilder` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` et le scope JaCoCo `semantic-hybrid-retrieval`. Preuve (2026-12-26) : 186 tests ciblés, 0 échec, 2 sautés ; scope à 0,981 en lignes et 0,879 en branches.
- [x] 1.3 Relire le golden `mcp-all-tools.golden` et le régénérer si la ligne `minos_hybrid_context` change, différence expliquée ; vérifier par `./mvnw -B -ntp verify`. Preuve (2026-12-26, Windows) : 5 666 tests, 0 échec, 391 sautés ; une seule ligne du golden change, neuf `SYMBOL` deviennent le `CHUNK` du même symbole.

## 2. Documentation

- [x] 2.1 Mettre à jour `docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md`, `docs/user/release-notes/unreleased.md`, `docs/project/governance/ROADMAP.md` et la vue d'activité du dossier `recherche-semantique.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`. Preuve (2026-12-26) : les deux contrôles passent.

## 3. Clôture

- [x] 3.1 Rejouer `python .claude/scripts/run_gates.py`, `openspec validate --all --strict` et `archgate check` ; vérifier qu'ils passent. Preuve (2026-12-26) : 97 gates sur 97, spécifications valides, aucune violation d'ADR.

## Workflow follow-up

- À l'archivage, mettre à jour les deux lignes de traçabilité du dossier `recherche-semantique`, puis rejouer `check-capability-dossiers.py`.
