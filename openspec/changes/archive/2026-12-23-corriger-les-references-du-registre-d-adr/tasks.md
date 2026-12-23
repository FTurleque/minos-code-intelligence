## 1. Gate des liens (AUD-QUA-29)

- [x] 1.1 AUD-QUA-29 — Rouge : ajouter à `scripts/docs/test_check_archived_change_links.py` les quatre premiers scénarios (controles-de-fusion › Les liens et ancres des documents courants mènent à leur cible) ; vérifier que les refus attendus échouent
- [x] 1.2 AUD-QUA-29 — Étendre `check-archived-change-links.py` selon D1 et D2 ; vérifier que l'auto-test passe et que le gate signale l'ancre de `milestone-artifacts.md`

## 2. Références (AUD-QUA-29, AUD-QUA-30)

- [x] 2.1 AUD-QUA-29 — Corriger les références du tableau hors ADR, plus toute autre que le gate signale ; vérifier que le gate passe
- [x] 2.2 AUD-QUA-29 — Relire la preuve de BE-0031 et d'ARCH-0082, corrigée selon D3 dans la PR du sprint 19 ; vérifier que chacune mène au texte annoncé, puis par `archgate check --adr GEN-0088 --base 19798319d~1` (neuf règles exécutées)
- [x] 2.3 AUD-QUA-30 — Retirer « ARCH-0020 (light) » de `.claude/commands/minos/adr.md` et renvoyer à `gabarit/adr-light.md` ; vérifier qu'aucun autre fichier ne cite ARCH-0020 comme modèle Light
- [x] 2.4 AUD-QUA-29 — Ajouter `.claude/` au périmètre de la recherche dans la procédure de regroupement de `.claude/rules/adr.md`, et décrire le gate dans `docs/developer/quality-gates.md` ; vérifier par `check-current-docs.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent
- [x] 3.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 3.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive corriger-les-references-du-registre-d-adr -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
