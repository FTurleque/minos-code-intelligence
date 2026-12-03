# Tasks

## 1. Base d'image Temurin (AUD-QUA-16)

- [ ] 1.1 Rouge : après décision D1 du propriétaire, ajouter à `scripts/quality/test_check_toolchain_baseline.py` les cas du scénario socle-d-execution › Le numéro de Temurin écrit dans la documentation courante est celui de la baseline (forme simple et forme en gras, refus et acceptation) ; constater qu'ils échouent faute de règle (si D1 retient la correction seule : constater que `git grep -n "Temurin 2[2-9]" docs/project/governance` rend deux lignes)
- [ ] 1.2 Correction : règle 15 du gate sur `MAVEN_DOCUMENTS`, nom conservé (`test_check_toolchain_baseline.py:344` le cite), expression qui tolère `**` comme `MAVEN_MENTIONS` (D1) ; constater d'abord que le gate rend 1 sur `STATUS.md:324` et `ROADMAP.md:136`, puis remplacer « Temurin 25 » par « Temurin 21 » aux deux endroits ; vérifier que le gate et son auto-test passent, puis `check-ci-wiring.py`, `check-current-docs.py` et `product-facts.py --check`
- [ ] 1.3 Documentation : règle 15 dans la description du gate de `docs/developer/quality-gates.md` (`:149-153`) ; ligne de « Compliance and Enforcement » de GEN-0077, sans réécrire la décision ; vérifier par relecture et `run_gates.py --fast`

## 2. Notes de version (AUD-QUA-17)

- [ ] 2.1 Relever `git diff --stat v1.2.0 v1.3.0` et confronter chaque section « version 1.3.0 » de `docs/user/java-api.md` (`:394` à `:500`) au code du tag ; corriger un titre que le tag contredit en « prochaine version » ; vérifier par relecture et `check-current-docs.py`
- [ ] 2.2 Écrire `docs/user/release-notes/1.3.0.md` à partir des notes de la release GitHub `v1.3.0`, de `STATUS.md` (« Release 1.3.0 ») et des ruptures confirmées en 2.1 ; écrire `1.1.0.md` et `1.2.0.md` selon D2 ; vérifier les liens relatifs et que rien de postérieur au tag (explorateur, carte, pgAdmin, audit du 15/11) n'y figure ; vérifier par la commande du scénario « Notes des releases publiées »
- [ ] 2.3 `README.md:39` et `:194` : renvoi à `1.3.0.md` et au dossier des notes, **sans retirer** les chaînes de la 1.0.1 qu'exigent `check-current-docs.py:88-91` et `product-facts.py:177-180` ; étape de la release dans `.claude/skills/minos-release-promotion/SKILL.md` (D3) ; vérifier par la commande du scénario « Lien du README vers la dernière release », `check-current-docs.py` et `product-facts.py --check`

## 3. Clôture

- [ ] 3.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des cas d'auto-test ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 3.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py` et `python .claude/scripts/run_gates.py --fast`
- [ ] 3.3 Lister les documents à mettre à jour avant archivage (dossiers `socle-d-execution.md` et `chaine-de-livraison.md`, `quality-gates.md`, GEN-0077, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver après revue ; ajouter dans le même commit les lignes de traçabilité des deux exigences aux dossiers `socle-d-execution.md` et `chaine-de-livraison.md` ; vérifier `check-capability-dossiers.py`.
