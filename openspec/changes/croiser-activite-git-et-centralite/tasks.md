## 1. Service

- [ ] 1.1 Rouge : tests de `minos-application` pour le rattachement (modules imbriqués, préfixe de nom, racine, aucun module), l'absence de score et la somme conservée, avec un rapport d'activité et une vue d'architecture de test ; vérifier qu'ils échouent parce que le service n'existe pas
- [ ] 1.2 Correction selon D1 à D4 ; câblage dans `minos-bootstrap` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` et `python scripts/architecture/check-module-boundaries.py`

## 2. Commande

- [ ] 2.1 Rouge puis correction : tests de `minos-cli` (usage, bornes à 0, 1, 3650 et 3651, sorties texte et JSON, aucune identité d'auteur sur un dépôt Git de test), commande enregistrée, golden de `minos-app` ajouté après relecture ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`
- [ ] 2.2 Documentation : `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/multi-repo-git.md`, notes de version, `product-facts.md` régénéré ; vérifier par `python scripts/docs/check-current-docs.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 3.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/analyse-git.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 3.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [ ] 3.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 3.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive croiser-activite-git-et-centralite -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
