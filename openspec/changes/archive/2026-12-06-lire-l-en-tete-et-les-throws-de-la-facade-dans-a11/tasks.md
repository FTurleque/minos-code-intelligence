# Tasks

## 1. Déclaration de la classe (AUD-ARC-19)

- [x] 1.1 Rouge : dans `scripts/architecture/test_check_module_boundaries_facade.py`, écrire les cas de la déclaration (paramètre de type borné, `extends`, `implements`, `permits`, racine de composition, type importé, qualifié, coupé, échappé) et de la déclaration introuvable (frontieres-de-modules › La déclaration de la façade et ses clauses `throws` ne contournent pas A11) ; vérifier qu'ils échouent parce que le garde accepte
- [x] 1.2 Correction : lire la déclaration dans `module_boundary_facade.py` (D1, D3, D4) ; vérifier que les cas de 1.1 passent

## 2. Clauses `throws` (AUD-ARC-19)

- [x] 2.1 Rouge : écrire les cas `throws` (méthode d'instance, statique, constructeur, crochets après les paramètres) et les cas acceptés (`IOException`, `Builder`) ; vérifier que les refus attendus échouent
- [x] 2.2 Correction : lire la fin de signature (D2) ; vérifier que tout l'auto-test de la façade passe
- [x] 2.3 Preuve : `python scripts/architecture/check-module-boundaries.py` rend 0 sur le dépôt ; rejouer en copie une mutation de chaque forme sur la vraie `MinosApplication.java`, en CRLF, LF et CR seul, et constater le code 1
- [x] 2.4 Documentation : docstrings du module et de `check_minos_application_accessors` (limites comprises, D5), ligne de `module_boundary_facade.py` du tableau et puce A11 de `docs/developer/quality-gates.md` ; vérifier par `python scripts/architecture/test_check_module_boundaries_documents.py`
- [x] 2.5 Compléter la proposition de texte pour ARCH-0087 dans `docs/project/audits/2026-11-15/SUIVI.md` (déclaration de la classe et `throws` ; annotations dans la puce « Revue ») sans modifier l'ADR ; vérifier par relecture

## 3. Clôture

- [x] 3.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des tests ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 `openspec validate --all --strict` et `python .claude/scripts/run_gates.py --fast`
- [x] 3.3 Lister les documents à mettre à jour avant archivage (dossier, `quality-gates.md`, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver le changement après revue (`openspec archive lire-l-en-tete-et-les-throws-de-la-facade-dans-a11 -y`), puis, dans le même commit, ajouter la ligne de traçabilité de l'exigence dans `docs/architecture/diagrams/capacites/frontieres-de-modules.md` (sans décompte en chiffres) ; vérifier `check-capability-dossiers.py`, `test_check_module_boundaries_documents.py` et la section `## Documentation liée`. Le gate refuse la ligne avant l'archivage et son absence après.
- **(manuelle)** Le propriétaire décide du texte d'ARCH-0087.
