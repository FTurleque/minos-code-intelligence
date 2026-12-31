# Tasks

## 1. Masque des adresses

- [x] 1.1 Rouge : `IdentityMaskTest` : neuf formes rendues avant la correction
- [x] 1.2 Correction : passe des adresses ponctuées et règle de version dans `IdentityMask`
- [x] 1.3 Documentation : `docs/user/mcp.md`, dossier de capacité, notes de version

## 2. Clôture

- [x] 2.1 Matrice de traçabilité du design tenue, sans ligne sans preuve
- [x] 2.2 Dossier durable de la capacité mis à jour ; `python scripts/docs/check-capability-dossiers.py`
- [x] 2.3 `openspec validate --all --strict`
- [x] 2.4 Documents à mettre à jour avant archivage listés dans le design, et faits

## Workflow follow-up

- Archiver le changement après revue (`openspec archive <change> -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
