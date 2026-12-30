## 1. Activité Git (AUD-SEC-24)

- [x] 1.1 Rouge : ajouter à `ActivityBudget` les sept bornes et garder le constructeur à quatre arguments, sans encore les appliquer ; écrire dans `minos-integration-git` les scénarios de analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée et de analyse-git › Un sujet de commit coupé finit sur un mot entier, et dans `minos-app` celui de l'adresse à cheval, par la sortie réelle de `minos_git_activity` ; créer les commits et les chemins longs par l'API d'objets de JGit, sans fichier sur le disque (un chemin de 4 096 caractères n'est pas créable partout) ; vérifier que les tests « au-delà » échouent et que ceux « à la borne exacte » passent déjà
- [x] 1.2 Correction selon D1, D2 et D3 ; vérifier que 1.1 passe et que `GitIntelligenceActivityBudgetTest`, `GitIntelligenceServiceTest`, `McpGitActivityTest` et `GitActivityRendererTest` passent sans autre changement
- [x] 1.3 Rouge puis correction selon D4 : JVM fille à tas réduit, lancée comme dans `GitIntelligenceTrustTest`, pour les deux scénarios de analyse-git › Un commit parcouru ne garde pas son message en mémoire ; consigner le tas choisi et l'échec obtenu avec 1.2 en place et sans la libération ; vérifier que le test échoue si l'une des deux libérations (commits du parcours, parents) est retirée, et le dire si le retrait de la seconde ne suffit pas à le faire échouer
- [x] 1.4 Rouge puis correction selon D6 : coût du parcours des arbres, en JVM fille au délai borné ; test d'un grand commit ordinaire, non déclaré tronqué, et du budget exact
- [x] 1.5 Rouge puis correction selon D4 pour les commits lus d'avance, au même tas que 1.3 ; vérifier que l'activité de l'historique réel du dépôt est identique avant et après
- [x] 1.6 Rouge puis correction selon D7 : auteur, puis committer illisible, dans la période demandée et hors d'elle ; ligne sans date et auteur sans nom ni adresse compris
- [x] 1.7 Compléter D6 : longueur des chemins, total de l'analyse, messages compris ; un test par terme du coût, qui échoue si ce terme est retiré ; vérifier que l'activité de l'historique réel du dépôt reste identique

## 2. Lecture de source (AUD-SEC-26)

- [x] 2.1 Écrire dans `LocalSourceReaderTest` la comparaison champ par champ avec une lecture de référence par `BufferedReader.readLine` (scénarios « Fins de ligne et cas limites » et « Caractères hors ASCII et séquences invalides » de surfaces-publiques › La mémoire d'une lecture de source suit sa taille et non son nombre de lignes), et le refus au-delà de 16 Mio ; vérifier qu'ils passent **avant** la correction
- [x] 2.2 Rouge puis correction selon D5 : JVM fille à tas réduit sur un fichier de 16 Mio ; consigner l'échec avant ; vérifier après correction ce test, ceux de 2.1, `LocalSourceReaderConfinementTest`, `ProjectQueryServiceIndexedSourceTest` et `SemanticDocumentFactorySourceReadsTest`

## 3. Vérification et documentation

- [x] 3.1 Vérifier par `./mvnw -pl minos-integration-git,minos-application,minos-api,minos-cli,minos-mcp,minos-app -am test -Dtest=…` toutes les classes de test des deux premiers modules, et celles des quatre autres qui touchent l'activité Git, la lecture de source, la recherche ou le contexte (la suite entière revient au pilote de la campagne) ; vérifier aussi par `python scripts/quality/check-remote-distributed-consistency.py`, `python scripts/architecture/check-private-io.py` et `python scripts/architecture/check-module-boundaries.py` ; préparer dans design.md, pour la relecture de sécurité de la campagne (`minos-security-reviewer`), la liste des textes retenus et de leur borne
- [x] 3.2 Compléter `docs/developer/multi-repo-git.md` (bornes de texte, deux totaux, `COMMIT_TEXT_TRUNCATED`, `COMMIT_IDENTITY_UNREADABLE`, coût du parcours) et les notes de version, sans décrire comment atteindre les bornes ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 3.3 Reporter les cinq vues à leur destination du tableau « Vues du changement », preuves citées par `chemin#membre`, relevé et index à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast`, les auto-tests des gates touchés (dossiers de capacité, dépôts distants, frontières de modules, langue des commentaires), `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe. La série complète des gates revient au pilote de la campagne
- [x] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Suivi de l'audit : statuts d'AUD-SEC-24 et d'AUD-SEC-26, écrits une fois en fin de campagne.

## Workflow follow-up

- À l'archivage, déplacer sous « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » des dossiers `analyse-git` et `surfaces-publiques`, retirer ces deux sections, relire la portée des vues V13 à V16 et V25, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive borner-la-memoire-des-lectures-d-un-depot-analyse -y`, puis vérifier que les deux specs de référence gardent leur section `## Documentation liée`.
