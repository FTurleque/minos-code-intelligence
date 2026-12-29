# Tasks

Relevé au commit `010973bbd` ; relire les lignes citées avant de commencer.

## 1. Primitives d'entrée-sortie (SH-08)

- [ ] 1.1 Rouge : dans `scripts/architecture/test_check_module_boundaries_adapters.py`, écrire les cinq scénarios de frontieres-de-modules › Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique, chacun apparié à un arbre accepté, plus un commentaire et un littéral qui citent `com.minos.storage` sans être refusés. Constater l'échec
- [ ] 1.2 Correction : liste fermée et fonction `check_io_primitive_isolation` dans `module_boundary_adapters.py`, sur le modèle de `check_storage_package_isolation` ; appel dans `run_rules` et ligne de rapport. Vérifier que le garde passe sur l'arbre réel
- [ ] 1.3 Preuve par mutation, sur une copie : retirer l'appel dans `run_rules` fait échouer `MainWiringTest` ; permettre `com.minos.domain` entier fait échouer le cas du joker ; limiter la lecture au package sans ses sous-packages fait échouer le cas du sous-package ; retirer le contrôle d'entrée périmée puis celui du package vide fait échouer leur cas

## 2. JGit (SH-11)

- [ ] 2.1 Rouge : écrire les quatre scénarios de frontieres-de-modules › JGit n'est nommé en production que par le module d'intégration Git, avec la déclaration en `<dependencies>`, en `<profile>` et en `<dependencyManagement>`, puis dans le POM racine. Constater l'échec
- [ ] 2.2 Correction : fonction `check_jgit_ownership`, POM et sources, appelée dans `run_rules` ; écrire dans la docstring la limite de D4. Vérifier que le garde passe sur l'arbre réel
- [ ] 2.3 Preuve par mutation, sur une copie : retirer l'appel ; ne lire que les POM ; ne lire que les sources ; ne pas lire les profils ; ne pas lire le POM racine ; lire aussi les tests ; retirer le contrôle de règle aveugle. Chaque mutation fait échouer au moins un cas nommé

## 3. Documentation

- [ ] 3.1 Reporter la cartographie et la vue de packages dans le dossier `stockage-prive-et-secrets`, après avoir relu les consommateurs au HEAD. Vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 3.2 Décrire les deux règles dans `docs/developer/quality-gates.md` (tableau des fichiers et liste) et dans le paragraphe « Règles du garde » du dossier `frontieres-de-modules`, avec la vue des composants et l'ordre des règles, sans aucun décompte de la politique. Vérifier par `test_check_module_boundaries_documents.py`
- [ ] 3.3 ARCH-0042, « Écarts constatés », point 12 : cartographie de `com.minos.io` faite, constat D1 et sa condition de réexamen, date du relevé refaite, tâches de `TASKS.md` citées sans numéro de ligne. Le point 12 de la décision reste ouvert. ARCH-0068 : ajouter les deux règles aux contrôles automatiques et retirer JGit des contrôles manuels. La décision des deux ADR ne change pas, aucun autre passage n'est touché. Vérifier par `archgate check`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests réels et le résultat de chaque mutation
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py`, `check-private-io.py` (liste blanche inchangée) et `openspec validate --all --strict`
- [ ] 4.3 Écrire dans `design.md` les preuves de SH-08 et SH-11 que `clore-le-chantier-stockage-et-frontieres` cite (tests, règles, mutations) ; lister les documents encore à mettre à jour avant archivage

## Workflow follow-up

- Dans le commit d'archivage, ajouter les lignes des deux exigences au dossier `frontieres-de-modules`, puis vérifier que la spec garde sa section `## Documentation liée`.

## À vérifier après la fusion

- Les auto-tests du garde sont verts sous Linux, dans le job `invariants` de la pull request.
