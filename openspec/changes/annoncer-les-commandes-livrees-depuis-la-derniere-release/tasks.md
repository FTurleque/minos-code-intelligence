# Tasks

## 1. Contrôle des ajouts (AUD-DOC-12)

- [ ] 1.1 Rouge : ajouter à `scripts/docs/test_product_facts.py`, sur un dépôt Git temporaire étiqueté, les trois scénarios d'auto-test de `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé, chaque refus apparié à un cas accepté ; constater l'échec
- [ ] 1.2 Correction : lire la dernière release, le catalogue du tag et les notes dans `scripts/docs/product-facts.py`, et refuser une entrée non annoncée ; vérifier que 1.1 passe, puis que l'auto-test échoue quand l'appel est retiré, quand un tag illisible est accepté, quand la prose suffit et quand la note de la dernière release compte

## 2. Notes de la prochaine version

- [ ] 2.1 Constater que `product-facts.py --check` refuse le dépôt sur `explorer serve` ; lister les changements archivés depuis `v1.3.0` (`git log --diff-filter=A v1.3.0..HEAD -- openspec/changes/archive`) et consigner dans la PR un tableau : changement, visible ou non, section des notes
- [ ] 2.2 Compléter `docs/user/release-notes/unreleased.md` : explorateur, carte 2D (`minos semantic projection`), API Java d'exploration, pgAdmin, `resumableRuns`, refus natif de scip-java, neutralisation des sorties texte, collation périmée, budget mémoire des vues, zone de travail PostgreSQL, et ce que 2.1 a trouvé ; écrire « `minos --help` liste désormais `minos mcp` » si `aligner-la-reference-publique-sur-le-catalogue` est fusionné ou l'est dans la même version (D5) ; limites de qualification reprises des pages utilisateur ; vérifier par `python scripts/docs/product-facts.py --check` et par `git grep` de chaque nom cité dans le code
- [ ] 2.3 Décrire le contrôle et le remède d'un clone sans tags dans `docs/developer/quality-gates.md` ; ajouter le rapprochement au point 6 de `.claude/skills/minos-release-promotion/SKILL.md` ; vérifier par relecture contre D2
- [ ] 2.4 Reporter les deux vues et les deux exigences dans `docs/architecture/diagrams/capacites/chaine-de-livraison.md`, en-tête « Relevé au commit » et nombre de l'index compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité avec les noms de tests, preuves manquantes nommées
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 3.3 Vérifier que le suivi de l'audit dit AUD-DOC-12 corrigé, ou nommer le reste

## Workflow follow-up

- Archiver après fusion, puis vérifier que la spec garde sa section `## Documentation liée`.
- À la prochaine release : constater que la PR de release passe le contrôle après le renommage des notes.
