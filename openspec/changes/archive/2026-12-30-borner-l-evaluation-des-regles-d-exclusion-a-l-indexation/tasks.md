# Tasks

## 1. Budget cumulé

- [x] 1.1 Rouge : `ProjectIgnoreRulesHostileInputTest#theIndexRefusesBeyondABudgetSharedByAllThePaths`, sans budget avant la correction
- [x] 1.2 Correction : budget dans `ProjectIgnoreRules#load` et remise du refus par les parcours
- [x] 1.3 Documentation : dossier de capacité et notes de version

## 2. Clôture

- [x] 2.1 Matrice de traçabilité du design tenue, sans ligne sans preuve
- [x] 2.2 Dossier durable de la capacité mis à jour ; `python scripts/docs/check-capability-dossiers.py`
- [x] 2.3 `openspec validate --all --strict`
- [x] 2.4 Documents à mettre à jour avant archivage listés dans le design, et faits

## Workflow follow-up

- Archiver le changement après revue (`openspec archive <change> -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
