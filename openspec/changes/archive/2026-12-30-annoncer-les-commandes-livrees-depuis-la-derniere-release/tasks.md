# Tasks

## 1. Contrôle des ajouts (AUD-DOC-12)

- [x] 1.1 Rouge : ajouter à `scripts/docs/test_product_facts.py`, sur un dépôt Git temporaire étiqueté par le test lui-même (`subprocess`, identité et `tag.gpgSign=false` locales à ce dépôt, jamais par le shell de l'agent), les trois scénarios d'auto-test de `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé, chaque refus apparié à un cas accepté ; constater l'échec
- [x] 1.2 Correction : lire la dernière release, le catalogue du tag et les notes dans `scripts/docs/product-facts.py`, et refuser une entrée non annoncée ; vérifier que 1.1 passe, puis que l'auto-test échoue quand l'appel est retiré, quand un tag illisible est accepté, quand la prose suffit et quand la note de la dernière release compte

## 2. Notes de la prochaine version

- [x] 2.1 Constater que `product-facts.py --check` refuse le dépôt sur `explorer serve` ; lister les changements archivés depuis `v1.3.0` (`git log --diff-filter=A v1.3.0..HEAD -- openspec/changes/archive`), ceux de la campagne compris, et consigner dans `design.md`, section « Rapprochement », un tableau : changement, visible ou non, section des notes. Le pilote le reprend dans la description de la pull request
- [x] 2.2 Compléter `docs/user/release-notes/unreleased.md` : explorateur, carte 2D (`minos semantic projection`), API Java d'exploration, pgAdmin, `resumableRuns`, refus natif de scip-java, neutralisation des sorties texte, collation périmée, budget mémoire des vues, zone de travail PostgreSQL, et ce que 2.1 a trouvé ; garder « `minos --help` liste désormais `minos mcp` », que `aligner-la-reference-publique-sur-le-catalogue` y a écrit (D5) ; limites de qualification reprises des pages utilisateur ; vérifier par `python scripts/docs/product-facts.py --check` et par `git grep` de chaque nom cité dans le code
- [x] 2.3 Décrire le contrôle et le remède d'un clone sans tags dans `docs/developer/quality-gates.md` ; ajouter le rapprochement au point 6 de `.claude/skills/minos-release-promotion/SKILL.md` ; vérifier par relecture contre D2
- [x] 2.4 Reporter les deux vues et les deux exigences dans `docs/architecture/diagrams/capacites/chaine-de-livraison.md`, en-tête « Relevé au commit » et nombre de l'index compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité avec les noms de tests, preuves manquantes nommées
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/docs/test_product_facts.py`, les auto-tests des gates de documentation touchés, `openspec validate --all --strict` et `archgate check` ; vérifier qu'ils passent. Le pilote lance la série complète sur le résultat intégré
- [x] 3.3 Écrire dans `design.md`, section « Pour le suivi de l'audit », la ligne à reporter : AUD-DOC-12, implémenté et archivé par ce changement, ou ce qui reste. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` la reporte dans le suivi ; vérifier que chaque preuve citée existe

## Workflow follow-up

- Archiver sur la branche de campagne, avant le push, puis vérifier que la spec garde sa section `## Documentation liée`.

## À vérifier après la fusion

- À la prochaine release : la pull request de release passe le contrôle après le renommage des notes.
