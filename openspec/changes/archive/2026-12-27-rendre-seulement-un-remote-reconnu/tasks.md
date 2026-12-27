## 1. Règle

- [x] 1.1 Rouge : tests des scénarios « Valeur hors grammaire » et « Formes courantes conservées », avec des valeurs factices, et un test aléatoire à graine fixe qui place un marqueur dans une adresse hors grammaire et vérifie son absence de la sortie ; vérifier que le premier échoue (analyse-git › Le remote rendu ne contient ni identifiant ni chemin local)
- [x] 1.2 Correction selon D1 et D2 ; vérifier par `./mvnw -B -ntp -pl minos-integration-git,minos-application,minos-mcp,minos-api,minos-cli,minos-app -am test` et `python scripts/quality/check-remote-distributed-consistency.py` ; relecture de sécurité indépendante du diff, chaque remarque corrigée ou motivée dans le design

## 2. Documentation

- [x] 2.1 Mettre à jour le dossier `analyse-git.md`, `docs/developer/multi-repo-git.md`, `docs/user/java-api.md` et les notes de version, sans décrire d'adresse exploitable ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [x] 3.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste
  - Faits : dossier `analyse-git.md`, `docs/developer/multi-repo-git.md`, `docs/user/java-api.md`, `docs/user/cli.md`, notes de version. Reste à l'archivage : relire le relevé du dossier (base citée).

## Workflow follow-up

- À l'archivage, ajouter au dossier `analyse-git` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive rendre-seulement-un-remote-reconnu -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
