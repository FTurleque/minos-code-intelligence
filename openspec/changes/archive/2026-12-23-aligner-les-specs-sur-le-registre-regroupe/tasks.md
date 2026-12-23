## 1. Citations des spécifications

- [x] 1.1 Écrire les deltas des trois capacités ; vérifier qu'aucune exigence de référence ne cite ADR 0043, 0057, 0058 ni ARCH-0087 après archivage, et que la commande du scénario « Prose en vigueur » se termine avec le code 1

## 2. Clôture

- [x] 2.1 Rejouer `python .claude/scripts/run_gates.py`, `openspec validate --all --strict` et `ModuleArchitectureTest` ; vérifier qu'ils passent
- [x] 2.2 Mettre à jour l'écart E6 du dossier `audit-qualite-code` ; vérifier par `check-capability-dossiers.py`
