## 1. Déduplication

- [ ] 1.1 Mesure de départ : sur le corpus de `SemanticHybridIntelligenceTest`, compter pour chaque requête les éléments de contexte qui partagent un `sourceId` parmi les dix premiers, au HEAD ; consigner le relevé, la commande et le commit dans le design (« État vérifié au HEAD ») ; vérifier que le relevé est reproductible par `./mvnw -B -ntp -pl minos-bootstrap -am test`
- [ ] 1.2 Rouge : tests de `minos-application` pour les huit scénarios des deux exigences, avec un classement de test qui contient le `SYMBOL` et le `CHUNK` d'un même symbole, plus l'assertion positive que la recherche hybride les rend bien tous deux (recherche-semantique › Le contexte hybride ne rend qu'un document par symbole ; › Une omission de doublon dans le contexte hybride est déclarée) ; garder dans le test le calcul actuel comme référence pour le scénario « Aucun doublon » ; vérifier que les scénarios de doublon échouent et que « Aucun doublon » passe déjà
- [ ] 1.3 Correction selon D1 à D4 dans `HybridContextBuilder` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` et le scope JaCoCo de `HybridContextBuilder`
- [ ] 1.4 Relire les goldens de `minos-app/src/test/resources/characterization/` qui portent un contexte hybride et les régénérer seulement si une ligne change, différence expliquée ; vérifier par `./mvnw -B -ntp -pl minos-app -am test`

## 2. Documentation

- [ ] 2.1 Décrire la règle et sa forme non lue dans `docs/developer/semantic-hybrid-intelligence.md`, ajouter la limitation à `docs/user/mcp.md`, noter le changement dans `docs/user/release-notes/unreleased.md` ; reporter les deux vues du design dans `docs/architecture/diagrams/capacites/recherche-semantique.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » ; vérifier par `python scripts/docs/check-current-docs.py`, `python scripts/quality/check-semantic-retrieval-consistency.py` et `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [ ] 3.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 3.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `recherche-semantique` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive dedupliquer-le-contexte-hybride -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
