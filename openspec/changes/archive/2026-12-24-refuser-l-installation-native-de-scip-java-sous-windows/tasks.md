## 1. Refus

- [x] 1.1 Rouge : ajouter à `ManagedScipProviderRuntimeManagerToolchainTest` les deux scénarios Windows et l'assertion Linux (installation-des-providers › L'installation native de scip-java sous Windows est refusée avant tout travail) ; vérifier que les deux tests Windows échouent
- [x] 1.2 Correction selon D1 et D2 ; vérifier par `./mvnw -B -ntp -pl minos-provider-scip -am test`

## 2. Documentation

- [x] 2.1 Retirer la commande native des pages utilisateur, des README des deux distributions et de la vue d'exécution, et corriger la consigne du corpus selon D3 ; vérifier par `check-current-docs.py` et une recherche de `tools install scip-java`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [x] 3.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 3.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, dans `docs/architecture/diagrams/capacites/installation-des-providers.md` : ajouter la ligne de l'exigence, limiter la vue d'installation à Linux et réviser l'écart E4 (verrou absent sous Windows), puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive refuser-l-installation-native-de-scip-java-sous-windows -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
