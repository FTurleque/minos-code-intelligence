# Suivi de l'audit du 15 novembre 2026

Suivi de la correction des constats de [`findings.md`](findings.md), dans l'ordre de [`sprints.md`](sprints.md). Une ligne par constat ; la preuve d'une fermeture est une commande ou une assertion de test, pas « la CI est verte ».

## État au 2026-12-30

La campagne [`AUDIT-S33-S39`](../../sprints/campaigns/AUDIT-S33-S39.json) a implémenté et archivé les changements qui traitent les 29 constats ouverts hors AUD-SEC-25 et AUD-PERF-19 (sections « Sprint 33 » à « Sprint 39 »). Aucun n'est fermé : la fermeture revient à la prochaine vérification. La CI et la fusion de la campagne restent à relever.

## État au 2026-12-28

La vérification du 27/12 ([`versions/2026-12-27/`](versions/2026-12-27/etat.md), commit `7380c26c`) compte 31 constats ouverts. Deux, AUD-SEC-25 et AUD-PERF-19, sont corrigés par la PR #956 ; leur fermeture revient à l'auditeur. Les 29 autres et les évolutions restantes de la [feuille de route](../../governance/ROADMAP.md) sont **spécifiés, non implémentés** : 39 changements OpenSpec créés, et `lire-l-etendue-d-une-declaration` mis à jour (section « Vérification du 27/12 »).

**Échéance.** `reevaluer-les-derogations-osv` est à fusionner avant le 2027-01-14 : les deux dérogations expirent le 2027-01-15.

## État au 2026-12-25

La vérification du 25/12 ([`versions/2026-12-25/`](versions/2026-12-25/etat.md)) ouvre quatre constats Faibles, traités par le sprint 23 (section « Sprint 23 »).

Les quatre constats du sprint 21 (AUD-DEP-22, AUD-TST-25, AUD-QUA-31, AUD-QUA-32) sont passés à « Fermé » dans `findings.json` et `findings.md`, sur décision du propriétaire, au vu de la PR #937 et des mutations de l'auditeur rejouées sur `d6986ce0`. Cette fermeture est celle du mainteneur : la prochaine vérification de l'auditeur la confirme ou la rouvre.

## État au 2026-12-24

Les sprints 1 à 21 sont implémentés et leurs changements archivés. Les quatre constats de la seconde vérification du 23/12 ([`versions/2026-12-23-soir/`](versions/2026-12-23-soir/etat.md)) sont traités par le sprint 21. Leur clôture dans `findings.json` reste à l'auditeur (section « Sprint 21 »).

## État au 2026-12-16

Les quatre changements du sprint 18 sont fusionnés (PR #903) et archivés. La clôture des cinq constats dans `findings.json` reste à l'auditeur (section « Sprint 18 »).

## État au 2026-12-15

Les quatre constats du sprint 16 (AUD-QUA-22, AUD-QUA-23, AUD-QUA-24, AUD-TST-19) sont passés à « Fermé » dans `findings.json` et `findings.md`, sur décision du propriétaire, au vu de la PR #886 et de ses gates rejoués sur `d2f47e65`. Cette fermeture est celle du mainteneur : la prochaine vérification de l'auditeur la confirme ou la rouvre. La vérification du même jour ([`versions/2026-12-15/etat.md`](versions/2026-12-15/etat.md), PR #900) ouvre cinq constats Faibles, regroupés au sprint 18 (section « Sprint 18 »).

## État au 2026-12-14

Les sprints 16 et 17 sont fusionnés (PR #886 et #889) et leurs changements archivés. Les montées de dépendances du jour passent par la PR #895, qui écarte JGit 8.0 (Java 25) et pgvector 1.0.0 (version majeure non essayée).

## État au 2026-12-13

La vérification du 13/12 ([`ETAT-2026-12-13.md`](ETAT-2026-12-13.md), commit `062da0d9`) confirme les sept fermetures du sprint 15 et compte 91 constats fermés sur 95 : quatre constats nouveaux, tous Faibles, forment le sprint 16. Trois changements les traitent (section « Sprint 16 »), implémentés et en attente de fusion. Deux PR de restes ont été fusionnées depuis le sprint 15, sans constat propre :

- PR #883 (2026-12-13) : instantané apt de l'image de release au 2026-11-21 ; plancher de couverture de `TrustedRepositoryOpening` tiré des rapports JaCoCo agrégés des deux systèmes, ce qui solde la tâche 2.4 d'AUD-SEC-01 ;
- PR #884 (2026-12-13) : `refuser-une-mesure-partielle-du-clone`, archivé le 2026-12-13, réponse aux réserves de la revue de sécurité d'AUD-SEC-11.

Les statuts de `findings.json` sont ceux de l'auditeur : les quatre constats y restent « Ouvert » jusqu'à sa prochaine vérification.

## État au 2026-12-12

Les quinze sprints sont fusionnés et archivés. La vérification du 06/12 ([`ETAT-2026-12-06.md`](ETAT-2026-12-06.md), commit `bf4ecbb0`) compte 84 constats fermés sur 91 et sept ouverts, tous Faibles, rangés dans le sprint 15. Quatre changements les traitent (PR #878 à #881), archivés le 2026-12-12 (section « Sprint 15 »). Les statuts de `findings.json` sont ceux de l'auditeur : ils restent « Ouvert » jusqu'à sa prochaine vérification.

## État au 2026-12-06

Les quatorze sprints sont fusionnés et archivés. Sprint 14 : les sept constats sont traités, six par les PR #866, #867, #868 et #872 (épinglage des plugins d'agent, AUD-SEC-17), AUD-QUA-15 par la PR de spécification #863 ; leurs quatre changements sont archivés le 2026-12-06. Le 2026-12-06, le propriétaire constate le chargement des trois plugins depuis leurs commits épinglés (tâche 2.4) et la demande de confirmation à l'édition des hooks de l'agent (tâche 5.3 du sprint 13) ; ARCH-0087 reçoit les compléments de « Compliance and Enforcement » et de « Mise en œuvre » des sprints 11 à 14 (D5 option a). Restent des tâches manuelles (section « Tâches manuelles »). Hors constat, une dérogation OSV à l'avis GHSA-c6wh-w8c3-cv3g sur `glob` de scip-python court jusqu'au 2027-01-15 (PR #869).

## État au 2026-12-02

Les sprints 1 à 12 sont fusionnés et archivés ; le sprint 13 est fusionné (PR #860 à #862), ses trois changements restent à archiver. La vérification du 02/12 ([`ETAT-2026-12-02.md`](ETAT-2026-12-02.md), commit `b64e8ff6`) compte 77 constats fermés sur 84 et sept ouverts, rangés dans le sprint 14 et spécifiés par quatre changements.

## État au 2026-11-28

Les sprints 1 à 12 sont fusionnés et leurs changements archivés. Le sprint 12 solde les huit constats Faibles de la vérification du 27/11 par cinq changements (PR #831, #832, #833, #834 et #838, archivés le 2026-11-28). AUD-ARC-17 a en outre cinq changements de suite, fusionnés (PR #835, #836 et #837) et archivés le 2026-11-28.

## État au 2026-11-26

Les sprints 1 à 11 sont fusionnés et archivés. Le sprint 11 solde les onze constats Faibles de la vérification du 25/11 ([`ETAT-2026-11-25.md`](ETAT-2026-11-25.md)) par huit changements (PR #821 à #828, archivés le 2026-11-26). Les tâches non faites sont des mesures, des preuves manuelles et des décisions, nommées dans la colonne « Statut » de chaque sprint et dans « Tâches manuelles ».

## État au 2026-11-15

Les huit sprints sont **spécifiés et contre-vérifiés** : 40 changements OpenSpec actifs sous `openspec/changes/`, qui couvrent les 47 constats à traiter. Aucun n'est implémenté.

- `openspec validate --all --strict` : 62 éléments valides sur 62 (40 changements, 22 capacités).
- `python scripts/docs/check-capability-dossiers.py` : 22 dossiers pour 22 capacités. `python .claude/scripts/run_gates.py --fast` : 26 gates sur 26.
- Chaque sprint a été relu contre le code du HEAD `89be3fb4` par un vérificateur indépendant de son rédacteur, puis corrigé : une cinquantaine d'erreurs bloquantes (tâche fausse ou inapplicable telle qu'écrite) et une centaine de mineures, toutes reprises sauf une, rejetée après relecture.
- Rédaction et contre-vérification sont des **lectures du code** : aucun build, test ni `archgate check` n'a été exécuté, et aucun chiffre de performance ou de couverture n'est mesuré. Les « rouges attendus au HEAD » des tâches sont déduits, non observés. Chaque changement porte ses tâches de mesure.
- Les corrections n'ont pas été contre-vérifiées une seconde fois.

Statut des constats à la relecture : 39 confirmés (dont AUD-PERF-09, confirmé à la lecture mais non reproduit), 8 partiels (AUD-TST-09, AUD-PERF-13, AUD-DEP-01, AUD-TST-08, AUD-ARC-04, AUD-ARC-09, AUD-QUA-03, AUD-QUA-04), aucun périmé.

## Sprint 1 — Remettre la mesure à niveau sur les zones nouvelles (spécifié, fusionné et archivé le 2026-11-15)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-TST-01 | `borner-la-couverture-des-zones-nouvelles` | Fait (PR #739, archivé) | `wsl-lane` omettait `com/minos/cli/WslWorkerLaunch` ; `SemanticCorpusQueryService` et `SemanticIndexBudget` ne sont dans aucun scope ; `ExplorerCommandLine` et `ExplorerLaunchRoute` restent au scope global. Un plancher de classe est un seul nombre (la plus basse des deux mesures moins environ 5 points) et sa classe figure aussi dans `prefixes`. Le changement ajoute `target/m21-quality/**` à l'artefact de `pr-ci.yml`. |
| AUD-TST-02 | `executer-le-front-de-l-explorateur-en-test` | Fait (PR #741, archivé) ; Node v22.23.4 sur le runner `ubuntu-24.04` | Analyse syntaxique des puits infaisable sans dépendance npm : preuve par exécution (`node:vm`, faux DOM). `check-ci-wiring.py` découvre seul tout script à `--self-test` : le câblage suit immédiatement la création du gate. Le rejet du presse-papiers (`app.js:412-413`) tient en deux lignes de code applicatif (une modifiée, une ajoutée) ; la traduction du badge en ajoute huit (table `STATE_BADGE` et son commentaire) et en modifie une. Le badge d'en-tête affiche l'état d'index par un libellé (table `STATE_BADGE`), sans renommer les constantes du contrat. |
| AUD-PERF-13 | `mesurer-la-projection-et-l-explorateur-au-banc` | Fait (PR #740, archivé, constat partiel) ; reste manuel : la référence complète, PostgreSQL compris, sur la machine de référence, et son extrait ici (tâches 2.3, 3.1, 3.2) | Une mesure rejouable de la projection existe hors du banc (`SemanticProjectionMeasurementTest`, local, 256 dimensions). La synchronisation ne construit pas d'index au-delà de 192 Mio de vecteurs ni de 250 000 documents (`SemanticIndexBudget.java:15-19`) : tous les jeux du banc sont synthétiques, écrits directement dans le magasin. PostgreSQL est joint par la configuration du produit, sans test-jar de `minos-storage`. |
| AUD-TST-04 | `compter-comme-sautes-les-tests-propres-a-une-plateforme` | Fait (PR #742, archivé) ; les tests Windows des trois modules sont comptés sautés par `Verify (ubuntu-24.04)` | Cinquième site : `CommandLocatorTest.java:90`. Le « gate du suivi » était un `grep` : un gate est spécifié sur le `return` sans valeur, avec liste fermée de quatre sites légitimes. |
| AUD-TST-05 | `faire-echouer-les-preuves-de-verrou-muettes` | Fait (PR #743, archivé) | Assertions plutôt que « mode requis » ; stderr du fils vidé dans un tampon borné. |
| AUD-TST-07 | idem | Fait (PR #743, archivé) | Le concurrent doit être un autre fil (`FileIndexStateStore` est ré-entrant). Le compteur de verrous retenus n'existe que sur `ProjectIndexLease`. La preuve par copie mutée est manuelle, hors scénario. |
| AUD-TST-09 | `doter-chaque-gate-d-un-auto-test` | Fait (PR #738, archivé, constat partiel) | Dix-huit gates sans auto-test, pas dix : les dix du constat ont un `--self-test` par mutations (`scripts/quality/literal_gate.py`) ; huit autres (`check-minos-01.py`, `check-mnd.py`, `check-mne.py`, `check-p0-p2.py`, `check-post-mne.py`, `check-post228-hardening.py`, `check-audit-remediation-v2.py`, `check-supply-chain.py`) restent dans la liste fermée `GATES_WITHOUT_SELF_TEST` de `check-ci-wiring.py` (suite : les doter ou les retirer). |
| AUD-DEP-02 | `epingler-les-fins-de-ligne-des-scripts-posix` | Fait (PR #737, archivé) ; reste manuel : la remise à niveau du clone principal et des worktrees existants (tâche 3.1) | `git add --renormalize .` ne change rien pour les `*.sh` (déjà LF dans l'index) : renormalisation ciblée sur `mvnw.cmd`. `minos.cmd` passera en CRLF sous Linux, sans consommateur. L'attribut ne corrige pas un clone existant. |

Fusionnés dans l'ordre `epingler-…`, `doter-…`, `borner-…`, `mesurer-…`, `executer-…`, `compter-…`, `faire-echouer-…` (PR #737 à #743), puis archivés.

**Constat de suivi, hors sprint** : la garde `if (!createSymbolicLink(…)) return;` termine en silence 34 tests dans 14 fichiers de `minos-engine` et `minos-storage` quand la création du lien échoue. Elle n'est traitée par aucun changement.

## Sprint 2 — Sécurité et chaîne d'intégration (fusionné et archivé le 2026-11-19)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-01 | `couvrir-le-clone-distant-par-l-ouverture-de-confiance` | Fait (PR #764, archivé) ; option B, ADR SEC-0083 `Proposed` ; rapport JaCoCo agrégé relu (tâche 2.4) : 73 lignes sur 80 et 19 branches sur 26 sur les deux systèmes, plancher de classe posé par la PR #883 et tenu par l'auto-test du gate (AUD-TST-19) | Un `SystemReader` dédié est un état statique du processus et casserait l'analyse locale : clone sans extraction, ouverture de confiance à deux politiques de filtres, puis extraction. Comportement lu dans les sources de JGit 7.8.1, non observé par un test. La redirection écrit aussi `useJGitBuiltin = false`. Le gate littéral sur `Git.open(` parcourt tout le code principal du module. Rouge observé : 4 tests sur 4 (filtre utilisateur et filtre intégré exécutés au clone, filtre `clean` à la revalidation, propriétaire étranger accepté). `core.autocrlf` s'applique encore à l'extraction (test normalisé). |
| AUD-SEC-05 | `refuser-un-nom-de-secret-herite-et-une-garde-illisible` | Fait (PR #763, archivé) ; reste : rapport JaCoCo agrégé Windows (tâche 2.3) | Filtre dans le code **et** test des listes. `InstallationProcessEnvironment` applique déjà le motif. Rouge observé : 2 tests sur 6 échouaient parce que les variables étaient transmises. |
| AUD-QUA-05 | idem | Fait (PR #763, archivé) ; arbitrage D2 selon le design | Site oublié : `isWindowsSystemRoot` (`WindowsAppContainerWorkerSandboxBackend.java:777-782`). Les scénarios jugent la réponse des deux prédicats, l'appelant lisant l'environnement réel. Rouge observé : 3 tests sur 8, dont l'ancien code levait une exception qui reprenait la valeur de la variable. Les quatre autres appelants de `isWindowsSystemRoot` n'accordent plus rien sur une racine système illisible. |
| AUD-DEP-05 | `separer-le-jeton-sonarcloud-de-la-compilation-de-la-pr` | Fait (PR #749, archivé) ; restes : mesure 1.2, journal du job d'analyse (1.4), type du jeton (2.1) ; repris par le sprint 10 (PR #812, job d'analyse sans code de la PR) | L'analyse est elle-même un but Maven sur l'arbre de la PR : entrée nominative du gate avec raison. L'exigence interdit aussi tout secret dans un `env:` de job ou de workflow, hors l'identifiant Docker Hub. Le comportement de `sonar:sonar` lancé seul n'est pas mesuré : mesure sur une PR d'essai avant la correction, repli `install -DskipTests` prévu. |
| AUD-DEP-03 | `borner-la-qualification-docker-aux-pr-concernees` | Fait (PR #751, archivé) ; D1 portée calculée et D6 selon le design, décision du propriétaire du 2026-11-19 ; restes : durées (1.1), images tirées (3.1), secrets Dependabot Docker Hub (3.2) | Un filtre de chemins laisse un check exigé en attente : portée calculée dans le workflow, liste d'exclusion fermée. Un job exigé à `needs:` porte `if: always()`, contrôlé par `check-ci-wiring.py`. La qualification manuelle se lance toujours sur le SHA à taguer. |
| AUD-DEP-04 | `solder-les-restes-de-java-25-et-de-develop` | Fait (PR #748, archivé) ; reste : journal de la qualification A → B sans JDK 25 (1.4) | Aucun candidat publié n'est en Java 25. La règle Archgate de GEN-0077 lit `PREVIOUS_JAVA` : elle est modifiée dans la même tâche. |
| AUD-DEP-06 | idem | Fait (PR #748, archivé) ; `verify-ruleset.py` contre GitHub rend 0 le 2026-11-19, aucune branche `develop` | Deux phrases oubliées (`STATUS.md:9`, `ROADMAP.md:9`). Deux contrôles ajoutés à `check-current-docs.py`, dans l'auto-test créé par `doter-chaque-gate-d-un-auto-test`. |
| AUD-DEP-01 | `aligner-les-compose-sur-l-absence-de-provider-en-docker` | Fait (PR #750, archivé, constat partiel) ; D2 : toolchains gardées avec leur raison, décision du propriétaire du 2026-11-19 ; reste : plan d'administration relu dans le journal de la qualification (1.3) | Commentaires contraires confirmés, plus `docker/Dockerfile.mcp.release:262-263`. « Toolchains qu'aucun service n'exécute » est contredit : le service `minos-provider-probe` les sonde sur l'image d'administration. Le test est borné au bloc `minos-admin`. |

Ordre : `solder-…`, `refuser-…`, `separer-…`, `aligner-…`, `borner-…` (après mesure et décision), `couvrir-…` (après décision et ADR). `solder-…` (groupe 2) et `couvrir-…` (groupe 3) passent après `doter-chaque-gate-d-un-auto-test`.

## Sprint 3 — Diagnostic et robustesse des surfaces (fusionné et archivé le 2026-11-19)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-QUA-02 | `tracer-les-echecs-internes-des-surfaces` (MCP, CLI, API Java, worker WSL) ; `fiabiliser-la-surface-de-l-explorateur` (explorateur) | Fait (PR #757 et #762, archivés) ; ADR SEC-0084 ; reste : échec réel du worker sur une distribution WSL (5.4) | Journal privé non supporté en conteneur (données en lecture seule) ; ligne stderr enrichie partout. Le journal est un fichier privé par échec sous `logs/internal-failures/`, borné à 200 entrées, écrit par les primitives existantes. Les surfaces passent par une façade de `minos-application` (`InternalFailureReporter`) : tables A11 et pom de l'explorateur inchangés. Côté CLI, seuls le cadre commun et le lanceur sont couverts. |
| AUD-QUA-01 | `distinguer-l-erreur-d-usage-de-l-echec-interne` (MCP, API Java) ; `fiabiliser-…` (explorateur) | Fait (PR #759 et #762, archivés) | `UsageException` dans `minos-domain`, sous-classe non finale d'`IllegalArgumentException` (89 clauses `catch` existantes). `DocumentNotFoundException` en hérite : un document inconnu reste `INVALID_REQUEST`. Un genre de symbole inconnu change de réponse côté MCP. `IndexChangedException` et `RefusedException` sont exclues de la trace. |
| AUD-SEC-02 | `fiabiliser-la-surface-de-l-explorateur` | Fait (PR #762, archivé) ; reste : rotation observée sur un conteneur (4.3) | `minos-mcp`, `minos-postgres` et `minos-ollama` n'ont pas de rotation non plus ; lot limité à l'explorateur et pgAdmin. |
| AUD-SEC-03 | idem | Fait (PR #762, archivé) ; borne des lectures abandonnées portée à 8 ; lecture PostgreSQL réellement bloquée non observée | Un `statement_timeout` toucherait la fabrique de connexions partagée : libération du créneau à l'abandon et borne des lectures abandonnées. |
| AUD-SEC-04 | idem | Fait (PR #762, archivé) | Seuls `.` et `..` sont refusés ; une clé de document contient `/`. L'IAE de `URLDecoder` sur un échappement cassé est enveloppée. |

Ordre : `tracer-…`, `distinguer-…`, `fiabiliser-…` (exige les deux premiers).

Avec le journal privé actif, seule une requête en échec interne ajoute un fichier ; réglage absent, rien n'est écrit. Cette lecture de l'exigence « Données inchangées après consultation » est portée par l'ADR à écrire.

## Sprint 4 — Performance de l'explorateur et de la projection (fusionné et archivé le 2026-11-19)

Prérequis non livrés : `mesurer-la-projection-et-l-explorateur-au-banc` (AUD-PERF-13) et `executer-le-front-de-l-explorateur-en-test` (AUD-TST-02). Chaque changement commence par une mesure « avant » et n'écrit aucun gain comme acquis. Les mesures portent sur des index que la synchronisation construit (32 768 documents à 768 dimensions, 98 304 à 256) ; au-delà, les jeux sont synthétiques et dits tels. Le critère de sortie « gain mesuré sur un index réel » n'est tenable qu'à ces tailles.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-PERF-01 | `retirer-le-comptage-par-page-des-lectures-postgresql` | Fusionné (PR #760) et archivé ; décision D1 retenue (2026-11-17) ; reste manuel : référence sur la machine de référence, jeu de 100 000 documents | Site oublié : `storedDocument` (`PostgresSemanticReadQueries.java:177-179`). Compte tenu à l'écriture (colonne `document_count`, migration de schéma 6) ; `PostgresSchemaUpgradeFromV4Test` encode la version 5 et est adapté. Plan vérifié par `PREPARE` puis `EXPLAIN (ANALYZE) EXECUTE`, essayé sur PostgreSQL (voir « Réalisé »). **Réalisé** : colonne `document_count` (migration 6) tenue à l'écriture, requêtes de page scindées ; `PostgresSchemaUpgradeFromV1Test` fixait aussi la liste des versions. Plan lu au HEAD : le `COUNT` est un `SubPlan` rejoué à chaque ligne rendue (`loops=201` pour une page de 200). Tests PostgreSQL exécutés contre un serveur réel (407 verts). Mesure sur ce poste (jeu synthétique `local-hash`, 25 000 documents à 768 dimensions, une exécution, bruitée) : préparation de la projection 2 098 s → 163 s pour 43 passes dans les deux cas, liste p50 133 → 7,3 ms, détail 31 → 7,4 ms. Jeu de 100 000 documents non mesuré. |
| AUD-PERF-02 | `ajuster-la-projection-sur-l-echantillon-en-memoire` | Fusionné (PR #761) et archivé ; décision D4 retenue (2026-11-17) ; reste manuel : référence sur la machine de référence et sur un index construit par la synchronisation | Tout échantillon d'un index constructible pèse au plus 96 Mio en `float` et tient dans le budget par défaut : le chemin en mémoire est le cas courant, le parcours en flux le repli sous un budget abaissé. `passes` reste le nombre de parcours de l'index ; le record public `PreparationReport` gagne deux composants. **Réalisé** : copie de l'échantillon en matrice `float` quand il tient dans le budget (2 parcours de l'index au lieu de 43), parcours en flux conservé sinon et annoncé (`strategy`, `iterations`, `limitations`). Mesure sur ce poste (jeux synthétiques `local-hash`, une exécution, bruitée) : local 25 000 documents à 768 dimensions 20,8 → 3,2 s, 98 304 à 256 dimensions 28,6 → 4,7 s, PostgreSQL 25 000 à 768 dimensions 163,5 → 10,2 s ; mémoire de travail rapportée × 2,9 à 4,5 ; en flux sous 64 Mio, 31,1 s (sans changement). Les 40 itérations sont toutes faites sur ces jeux. |
| AUD-PERF-03 | `paginer-l-index-semantique-local-sans-le-charger` | Fusionné (PR #758) et archivé ; D3 retenue, D4 reportée, index d'offsets non retenu (2026-11-17) ; reste manuel : référence sur la machine de référence | Le constat porte sur un index constructible dont le poids en cache dépasse 256 Mio et qui est relu à chaque requête ; l'existence d'un tel index est déduite du calcul du poids, non observée. Les voisins passent par `search`, non couvert par l'action de l'audit. **Réalisé** : liste, détail et voisins parcourent le fichier quand le cache ne tient pas l'index ; décodage complet sous verrou par projet. Mesure sur ce poste (jeux synthétiques `local-hash`, une exécution, bruitée) : le jeu du banc à contenu court tient dans le cache et ne montre pas le défaut ; avec un contenu de 2 000 caractères (option ajoutée au banc), liste 764 → 11 ms, détail 687 → 47 ms, voisins 1 369 → 658 ms (p50) ; sur l'index que le cache tient, le détail avant le premier chargement passe de 8-13 à 22-37 ms. Le jeu local de 100 000 documents n'est plus refusé (`expectRefusal` retiré). |
| AUD-PERF-10 | `rendre-le-survol-de-la-carte-independant-du-nombre-de-points` | Fait (PR #746 ; script de la carte séparé par `decouper-le-script-de-l-explorateur`, PR #747 ; archivés) ; D3 confirmée, décision du propriétaire du 2026-11-19 ; reste : parcours dans un navigateur (4.2) | Le clic et `drawMap` ont le même défaut : la liste filtrée est réallouée à chaque événement et à chaque image. Le cas réel le plus lourd est 250 000 points. Mesure sous Node (jeux synthétiques, canevas 800 × 600) : points examinés par recherche de 250 000 à 214 et de 1 000 000 à 826, recherche de 4,5 ms à 0,04 ms à 250 000 points ; le tracé reste linéaire et inchangé. Relevé complet dans le design du changement. |

Ordre : `paginer-…`, `retirer-…`, `ajuster-…`, `rendre-…`.

## Sprint 5 — Budget mémoire et PostgreSQL (fusionné et archivé le 2026-11-17)

AUD-PERF-05 et AUD-PERF-06 reprennent AUD-PERF-16 et AUD-PERF-17 de l'audit du 10 octobre, ouverts le 11/11 dans [`../2026-10-10/ETAT-2026-10-13.md`](../archive/2026-10-10/ETAT-2026-10-13.md) sans décision.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-PERF-05 | `compter-toute-vue-admise-et-lier-le-rapatriement-postgresql` | Fusionné (PR #769, archivé) ; mesure 2.1 non faite ; ADR DATA-0085 Proposed | Avec le filtre `(project_id, snapshot_id, sha256)`, une ligne absente relance la résolution ; `check-mne.py` exige deux chaînes de la branche restructurée. |
| AUD-PERF-06 | idem | Fusionné (PR #769, archivé) ; D1 et D3 selon la recommandation du design, en attente du propriétaire ; mesure 3.1 non faite | Le port rend une vue que l'appelant ne ferme pas : aucun signal de libération. Six tests existants encodent « rechargée à chaque lecture » et sont adaptés. Seuils publiés : la vue tient jusqu'à 131 061 relations sous le plafond du cache et 410 681 sous le budget, à zéro symbole et zéro occurrence. |
| AUD-PERF-09 | `dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete` | Fusionné (PR #770, archivé) ; D1 (2 JVM, `384m`) et D2 selon la recommandation ; restes : ligne de `docker/.env.example`, mesure 3.1 (non reproduit) | « 400 Mio » ne dit pas pour combien de JVM ; contrôle de l'espace disponible plutôt que traduction d'`ENOSPC`. Les scripts de cycle de vie ne reportent pas la variable de taille dans le `.env` régénéré : motif et validation étendus. Le rendu du refus par l'explorateur est hors périmètre. |
| AUD-PERF-04 | `borner-les-caches-applicatifs-par-le-tas` | Fusionné (PR #777, archivé ; mesure 1.1 : PR #775) ; parts du tas et D3 décidées par le propriétaire le 2026-11-17 ; restes : mesure 7.2, recherche en flux d'un index trop lourd (limite déclarée) | Deux caches oubliés (empreintes du provider Java, 128 Mio ; vecteurs de requête, 8 Mio). Somme calculée sur les constantes : 1 185,6 Mio sous PostgreSQL pour 1 075,2 Mio de tas. Le plafond de 256 Mio borne le cache de l'index vectoriel, pas le poids d'un index : une exigence refuse le décodage complet d'un index plus lourd que sa part du tas (ordre de 600 à 700 Mio au budget de construction, calculé, non mesuré). Les symboles d'une page sont lus par parcours, sans index dérivé dans la vue. |
| AUD-DEP-08 | `compter-l-ancien-chemin-d-un-renommage-dans-la-portee` (créé le 2026-11-17) | Fusionné (PR #767, archivé) | Constat relevé le 17/11 après la clôture du sprint 2. La fonction de diff est partagée : la portée du plugin IntelliJ est corrigée avec celle de Docker. `--no-renames` plutôt qu'une analyse de `--name-status`. |

Ordre : `compter-…`, `dimensionner-…`, `borner-…` (sa mesure 1.1 peut tourner tôt). Après le sprint 4, qui touche les mêmes stores.

## Sprint 6 — Voie WSL2 et hygiène des tests (fusionné et archivé le 2026-11-18)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-PERF-07 | `reduire-les-lectures-de-la-voie-wsl` | Fait (PR #772, archivé) | La voie utilise l'empreinte du projet enregistré, pas l'empreinte de scope : empreinte racine portée, repli d'une capture par run. |
| AUD-PERF-08 | idem | Fait (PR #772, archivé) | Six lectures côté Windows au HEAD (sept sur entrée identique), trois après : le critère est borné à « au plus deux lectures entre l'acceptation du paquet et son retour », la lecture préalable du manifeste restant hors périmètre. Aucune comparaison d'empreinte au manifeste n'est retirée ; deux relectures du disque le sont, sur décision du propriétaire. |
| AUD-PERF-11 | `normaliser-les-noms-de-tests-lies-sans-recompilation` | Fait (PR #768, archivé) | Test de caractérisation avant réécriture (ordre filtre / minuscules, U+212A). |
| AUD-TST-06 | `prouver-les-tests-temporises-par-un-signal` | Fait (PR #771, archivé) | Le test de cadence garde un fil réel et juge la borne haute sur le temps mesuré par `System.nanoTime()` ; les deux exigences en vigueur restent prouvées. L'égalité des périodes entre plugin et runtime est une limite déclarée. |
| AUD-TST-03 | `relever-les-planchers-de-la-frontiere-des-providers` | Fait (PR #773, archivé) ; D2 : option A (code de chaque plateforme séparé) | Mesurer, tester, puis relever ; un plancher de classe est un seul nombre. Le plancher de 0,50 n'est pas garanti sur les deux systèmes. |
| AUD-TST-08 | `tester-la-logique-d-interface-du-plugin` | Fait (PR #774, archivé), D1 option A | `docs/user/intellij-plugin.md:335` déclare déjà ces classes non couvertes par construction. Hors bornes, un réglage rend la valeur de repli. Seule l'analyse de la chaîne saisie reste à extraire ; quatre classes restent sans test. |
| AUD-TST-10 | `actualiser-le-document-de-mutation` | Fait (PR #776, archivé) ; restent les mesures `code-audit.yml` (manuelles) | Le relevé daté du 8 octobre n'est pas régénéré : seule la source d'état est réalignée. Aucun PIT du plugin sur le poste. |

Ordre : `normaliser-…`, `prouver-…`, `reduire-…`, `relever-…` (après `borner-la-couverture-des-zones-nouvelles` et `refuser-un-nom-de-secret-…`), `tester-…`, `actualiser-…`. Fusionnés dans cet ordre (PR #768 à #776), puis archivés.

## Sprint 7 — Application : sortir les adaptateurs et réduire la façade (fusionné et archivé le 2026-11-19)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-ARC-01 | `cabler-les-adaptateurs-embarques-par-la-racine-de-composition` | Fait (PR #785, archivé) ; D1 : adaptateurs en place sous deux tables du garde, décision du propriétaire du 2026-11-19 | Déplacer les classes exigerait de descendre trois ports dans le moteur et de passer à 15 ou 16 modules. Câblage par le composeur **sans déplacement**, deux tables à cliquet ; la table compte 17 classes (`SourceStateKeyMemo` comprise). La liste de production des fournisseurs, relations comprises, est instanciée par `minos-bootstrap`. |
| AUD-ARC-02 | `injecter-les-collaborateurs-des-cas-d-usage` | Fait en partie (PR #787, archivé) ; le groupe 4 est repris et fait par le sprint 10 (PR #816) | Trois types sont d'abord déplacés dans `com.minos.application.indexing`, sans quoi la façade crée un cycle de packages. La façade est ajoutée et les fabriques `of` retirées d'un seul tenant : rupture de classes internes, antérieure à la décision sur les accesseurs publics. Accès des tests par un `test-jar` de `minos-application`. |
| AUD-ARC-03 | `porter-l-historique-d-import-derriere-un-port` | Fait (PR #782, archivé) ; D2 : l'historique reste un fichier de `MINOS_HOME`, décision du propriétaire du 2026-11-19 | L'enregistrement `IndexHistory` existe deux fois. Magasin dans `com.minos.storage.home` ; deux tests existants sont portés dans `minos-storage`. |
| AUD-ARC-05 | `centraliser-la-politique-de-lancement-de-l-explorateur` | Fait (PR #788, archivé) ; D3 : pas de renommage de `McpBackend*`, décision du propriétaire du 2026-11-19 | Renommage de `McpBackendConfiguration` écarté. Une valeur non reconnue de `MINOS_HOSTED_MODE` n'a pas le même message selon le site. `HostedMode` vit dans `com.minos.application`. |
| AUD-ARC-06 | `unifier-le-contrat-des-codes-de-sortie` | Fait (PR #779, archivé) | 28 fichiers de production, 67 occurrences, 31 fichiers de test. `minos-explorer` ne peut pas dépendre de `minos-cli` : test de parité dans `minos-app`. |
| AUD-QUA-04 | `supprimer-les-vues-miroirs-de-la-cli` | Fait (PR #780, archivé, constat partiel) | Deux couples seulement sont des copies strictes ; les cinq autres vues assainissent des diagnostics et passent sous un test de parité. |

Ordre : `unifier-…`, `supprimer-…`, `porter-…`, `cabler-…` (écrit l'ADR en `Proposed`), `injecter-…` (le fait passer `Accepted`), `centraliser-…` (après `fiabiliser-la-surface-de-l-explorateur`). `porter`, `cabler` et `injecter` touchent `MinosApplicationComposer` et son test : fusion dans cet ordre.

## Sprint 8 — Garde de frontières, contrats et documentation (fusionné et archivé le 2026-11-19)

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-ARC-08 | `reclasser-minos-nexus-en-module-de-contrat` | Fait (PR #783, archivé) ; D1 requalifier et D2 garder `NexusSemanticSignalService`, décisions du propriétaire du 2026-11-17 | Absorber nexus contredirait ARCH-0068 et l'API Java documentée. Quatre règles (deux du garde, deux d'ArchUnit) portent sur surfaces ∪ modules de contrat ; règle « surface ↛ surface » ajoutée. |
| AUD-ARC-04 | `donner-une-source-unique-aux-tables-du-garde-de-frontieres` | Fait (PR #791, archivé, constat partiel) ; source unique `scripts/architecture/module-boundaries.json` | A17 ne compare que `ALLOWED`. Une seule des six tables citées est recopiée ; trois copies non citées ne sont comparées par rien. Les règles Archgate d'ARCH-0058 et d'ARCH-0068 lisent ces tables : chaque lecteur bascule dans la tâche qui retire son littéral. |
| AUD-ARC-09 | `decouper-l-executeur-d-indexation-et-le-codec-de-snapshot` | Fait (PR #784 codec, PR #786 exécuteur ; archivé, constat partiel) ; reste : `SnapshotScalabilityBenchmark` non rejoué | 49 méthodes et 4 constructeurs, non 81 ; 37 et 20 commits confirmés par `git log --oneline --follow`. Codec découpé par responsabilité. Sans delta de spec (comportement constant), deux PR. |
| AUD-QUA-03 | `trancher-la-langue-du-contrat-de-l-explorateur` | Fait (PR #781, archivé, constat partiel) ; option A, ADR ARCH-0086 ; reste : notes de version de la release qui livrera l'explorateur | Les erreurs portent déjà un `code`. La CLI sérialise aussi ces valeurs, et la nature de document entre dans la table. Aucun renommage dans v1. La liste fermée des codes se relève après le sprint 3. |
| AUD-ARC-07 | `aligner-la-prose-d-architecture-sur-le-code` | Fait (PR #792, archivé) ; la route de l'explorateur de `minos-app` est corrigée en prose, non gardée | Les trois « 14 » sont vrais au HEAD ; seul le scénario « 13 modules » de `frontieres-de-modules` est faux. `minos-domain` omet la racine `diagnostics`. |

Ordre : `reclasser-…`, `decouper-…` (lot `minos-engine` après `reduire-les-lectures-de-la-voie-wsl`), `trancher-…`, `donner-…` (après le sprint 7), `aligner-…` (en dernier).

Fusionnés dans l'ordre `reclasser-…` (PR #783), `decouper-…` (PR #784, puis #786), `donner-…` (PR #791), `aligner-…` (PR #792), `trancher-…` (PR #781), puis archivés. La PR #790 relève le JDK de distribution Ubuntu épinglé par `scripts/ci/install-linux-sandbox-toolchain.sh`, remplacé par Ubuntu le 2026-11-18.

## Sprint 9 — Reprises de la vérification du 19/11 (fusionné et archivé le 2026-11-20)

Les deux constats de ce sprint ne figurent pas dans les versions suivies de `findings.md`, `findings.json` et `sprints.md` : ils viennent de la vérification du 19/11 et portent les numéros qui suivent ceux de l'audit. AUD-ARC-11 (faible) : la règle A19 ne liait pas `EMBEDDED_ADAPTER_CLASSES` à `INFRASTRUCTURE_API_USERS`. AUD-PERF-14 (faible, résidu d'AUD-PERF-04) : la `WeakHashMap` de `SemanticCorpusQueryService` retenait la table de symboles d'une vue évincée jusqu'à l'accès suivant.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-ARC-11 | `proteger-les-adaptateurs-embarques-contre-le-retrait-de-leur-entree` | Fait (PR #796, archivé) ; D2 option a, décision du propriétaire du 2026-11-20 | Mutation en mémoire des 17 entrées : 4 retraits silencieux, non 1 (`OllamaEmbeddingProvider`, `JavaAstSupport`, `JavaProgramModel`, `FileProgramGraphProvider`). L'inclusion des utilisateurs d'API dans la liste des adaptateurs couvre les trois premiers ; `FileProgramGraphProvider` ne nomme aucune API du JDK et reste à la revue (D2). |
| AUD-PERF-14 | `liberer-la-table-de-symboles-avec-sa-vue` | Fait (PR #797, archivé) ; D1 option C, décision du propriétaire du 2026-11-20 ; mesure du temps d'une page non faite (fixture trop petite, tâche 1.4) | Purger la `WeakHashMap` avant le chargement ne suffit pas : la collecte déclenchée par le chargement suivant libère la vue, pas la valeur. Une table par projet laisse retenue celle du projet évincé. Le service lit les symboles par les index de la vue, sans table propre (D1) ; les deux backends construisent leurs vues par `SnapshotReadView.indexed`. |

Fusionnés dans l'ordre #796 puis #797, puis archivés.

## Sprint 10 — Reprises de la vérification du 20/11, et constats partiels (fusionné et archivé le 2026-11-24)

Les quatre constats du sprint 10 ne figurent pas dans les versions suivies de `findings.md`, `findings.json` et `sprints.md` : ils viennent de la vérification du 20/11 et portent les numéros qui suivent ceux de l'audit. Les partiels AUD-DEP-05 (sprint 2) et AUD-ARC-02 (sprint 7) sont repris ici.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-11 | `refuser-la-disparition-de-la-racine-du-clone` | Fait (PR #811, archivé) ; revue de sécurité manuelle (tâche 1.4) faite le 2026-12-12 en lecture seule au commit `6142537a4`, favorable avec réserves ; les deux réserves sur la mesure sont traitées par `refuser-une-mesure-partielle-du-clone` (PR #884, archivé le 2026-12-13) | La racine passe aussi par `postVisitDirectory`, pas seulement par `visitFileFailed` ; un test par `checkpoint()` reste vert au HEAD (contrôle d'existence avant le parcours) ; relancer l'exception d'origine écrirait un chemin absolu. Un frère supprimé pendant la marche n'échoue sur Windows et Linux que si c'est un répertoire. `RemoteCloneBudget` n'est dans aucun scope JaCoCo. |
| AUD-TST-13 | `prouver-le-cablage-de-toutes-les-regles-du-garde` | Fait (PR #814, archivé) ; auto-test du garde de 51 s à 21 s | 10 retraits d'appel silencieux sur 13 règles non espionnées, non 8 ; A2 est déjà protégée par `PomRulesOnRealPomsTest`. Une liste d'espions recopiée ou dérivée des appels de `main()` ne voit ni la règle suivante ni l'appel retiré ; un espion qui délègue ne voit pas une erreur avalée. `gate_runner.py` n'est exercé par aucun auto-test, contrairement à sa docstring. |
| AUD-ARC-12 | `decrire-le-garde-de-frontieres-decoupe` | Fait (PR #810, archivé) ; deux exigences prouvées par commande, aucun gate (D2) | 18 passages dans 6 fichiers, dont le dossier de capacité (écarts E1, E4, E9), l'en-tête `files:` d'ARCH-0058, ARCH-0087 et le skill `minos-literal-gates` ; quatre puces fausses dans ARCH-0068, non deux. |
| AUD-PERF-15 | `mesurer-la-description-des-documents-de-l-explorateur` | Fait (PR #813, archivé) ; page la plus lente 44 ms en médiane, sous le seuil de 250 ms : aucune correction ; restes : snapshot réel, Linux, PostgreSQL (manuels) | Un CHUNK porte le symbole qu'il découpe : seuls les documents FILE paient le tri. Une page ne demande chaque fichier qu'une fois : la mémoïsation par requête ne fait rien gagner. Aucun banc ne mesure ce coût ; `docs/developer/semantic-explorer.md` décrit encore la table retirée. |
| AUD-DEP-05 | `isoler-l-analyse-sonarcloud-du-code-de-la-pr` | Fait (PR #812, archivé) ; job SonarCloud sans code de la PR, 28 rapports importés dont `minos-app` ; restes : PR d'essai comparée, type du jeton, ruleset (manuels) | La PR #749 a séparé les étapes, pas les jobs : `.mvn/maven.config` de la PR est relu à chaque appel du wrapper, et le dépôt local est purgé après l'analyse. `Verify` ne publie pas les classes dont un scanner hors Maven a besoin ; un `sonar-project.properties` venu de la PR serait lu. |
| AUD-ARC-02 | `retirer-la-racine-de-composition-de-la-facade` | Fait (PR #816, archivé) ; ARCH-0087 `Accepted` | Aucun appelant de production hors du package ; 216 appels dans 54 fichiers de test de 7 modules. Rendre les accesseurs package-private ou passer par le `Builder` ne suffit pas. Le report du 2026-11-19 n'est porté par aucune décision acceptée ; `runtimeObservationStore` sert trois tests, non un. |

Fusionnés dans l'ordre #810, #814, #816, #811, #812, #813, puis archivés. La PR #815 rend la construction de l'image d'administration plus tolérante aux 429 de Maven Central (préchargement de scip-java réessayé, distribution Maven reprise sur un miroir lent) ; un 429 qui dure plus de cinq minutes la fait encore échouer.

## Sprint 11 — Reprises de la vérification du 25/11 (fusionné et archivé le 2026-11-26)

Onze constats Faibles de la vérification du 25/11, au commit `75e10c68`. Chaque preuve a été relue au HEAD et les mutations rejouées sur des copies, sans build Maven ni Docker : les rouges des tests Java et de l'IT d'empaquetage sont déduits, non observés. `openspec validate --all --strict` : 30 éléments sur 30 ; `check-capability-dossiers.py` : 22 dossiers ; `run_gates.py --fast` : 30 sur 30.

La colonne « Écart » décrit l'état au commit de la spécification.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-ARC-13 | `tenir-le-contrat-de-la-facade-par-le-garde` | Fait (PR #823, archivé) ; ARCH-0087 complété le 2026-12-06 (tâche 4.2) | L'option « méthode package-private relayée par l'accès de test » seule ne ferme pas le trou et casse `MinosApplicationTestAccessTest` si le relais garde le nom : relais `decoratedProjectIndexing`, puis A11 étendu aux paramètres en cliquet à zéro. `ProjectInspectionService` expose `view` et `statusView`. `java-api.md:358` présente la méthode comme remplaçant public. Méthode absente de v1.3.0 : aucune rupture publiée. |
| AUD-SEC-12 | idem | Fait (PR #823, archivé) | Élargir, compléter ou supprimer `<includes>` laisse le garde vert. Les deux contrôles sont retenus, non l'un ou l'autre : le garde lit `<includes>` et refuse une seconde exécution `test-jar` ; l'IT affirme que le jar ne contient, hors `META-INF/`, que la classe d'accès. |
| AUD-ARC-14 | `injecter-les-ports-des-operations-locales` | Fait (PR #824, archivé) ; D5 option a, ARCH-0087 complété le 2026-12-06 (tâche 3.3) | `LocalProjectSymbolQuery` ne lit qu'un accesseur public. `LocalProjectOperations` lit aussi `projectInspectionService()`. Les constructeurs sont des remplaçants documentés (`java-api.md`, notes de version) : conservés, ils délèguent. Un cliquet sur le nombre d'accesseurs figerait à tort la façade ; le design propose une règle ArchUnit sur les lecteurs. 5 accesseurs sans lecteur, dont `hostedControlPlaneService()` sans aucun appelant. |
| AUD-ARC-15 | `aligner-la-prose-de-la-facade-apres-le-sprint-10` | Fait (PR #821, archivé) | Deux sites de plus : `ARCH-0042:401` (« ARCH-0087 (Proposed) ») et `docs/developer/public-surfaces.md:12` (stéréotype `composition root`). La mémoire d'agent est en tâche sans exigence (fichier traité comme figé par la spécification courante). |
| AUD-QUA-08 | idem | Fait (PR #821, archivé) ; D1 option a | La rétention ne suit que l'import publié (`LocalProjectOperations.java:140-142`). |
| AUD-ARC-16 | `actualiser-le-dossier-des-frontieres-de-modules` | Fait (PR #825, archivé) | E3 cite le mauvais fichier et la spécification exige encore « quatre » ; `quality-gates.md` n'a de puce ni pour A19 ni pour A20 et ne dit rien de `MainWiringTest` ; « A4 à A6 » oublie A1 ; `.claude/rules/java-production.md:11` s'arrête à A16. La question ouverte du dossier sur les étapes CI est périmée. Hors périmètre, pour `/minos:docs-sync` : « 154 cas » de `STATUS.md:19` et `ROADMAP.md:23`. |
| AUD-TST-14 | `deriver-les-modules-de-regles-du-garde` | Fait (PR #822, archivé) | Avec `from module_boundary_extra import check_extra_rule`, forme d'import du garde, l'auto-test rougit déjà ; le trou vaut pour un module non importé ou importé par `import`. Dérivation par glob de `module_boundary_*.py`, fail-closed sur un glob vide. |
| AUD-DEP-09 | `exiger-l-empreinte-des-distributions-des-wrappers` | Fait (PR #826, archivé) | `mvnw.cmd:137-150` a le même fail-open que `mvnw`. L'URL `https` et `distributionType=only-script` ne sont pas gardés non plus. La fixture `distributionSha256Sum=00` de l'auto-test cassera avec la règle. |
| AUD-DEP-10 | `verrouiller-l-empreinte-de-maven-dans-l-image` | Fait (PR #827, archivé) | `set -ux` et un contrôle déplacé après `unzip` passent aussi. Six `ARG` d'empreinte dans `Dockerfile.mcp.release`, dont le paquet NuGet de scip-dotnet que l'audit omet. `fetch-verified.sh` écarté (contexte de construction, reprise de la PR #815). |
| AUD-DEP-11 | `consigner-les-pieges-des-montees-de-version` | Fait (PR #828, archivé) ; reste : appliquer le skill à la prochaine PR Dependabot Temurin ou wrapper (tâche 3.3) | `.gitattributes:36` épingle déjà `*.cmd eol=crlf` en copie de travail ; rien ne garde l'index. Règle générale : tout fichier à `eol=` épinglé est `i/lf`. L'instantané apt reste au skill (date de l'image non lisible hors ligne). |
| AUD-DEP-12 | idem | Fait (PR #828, archivé) | `code-audit-couverture.md` est un relevé daté, exact à sa date : non modifié. Aucune table de faits ne lit la version du wrapper : règle de `check-toolchain-baseline.py` sur une liste fermée de documents courants. |

Fusionnés dans l'ordre #821, #822, #823, #824, #825, #826, #827, #828, puis archivés. La construction de l'image d'administration, non exigée par le ruleset, a échoué sur des HTTP 429 de Maven Central (PR #823 et #827) et passé à la relance.

**Recouvrements.** `MinosApplication.java` et `docs/user/java-api.md` : `aligner-la-prose-…`, `tenir-le-contrat-…`, `injecter-les-ports-…`. Garde de frontières, `test_check_module_boundaries.py` et dossier `frontieres-de-modules.md` : `deriver-…`, `tenir-…`, `injecter-…`, `actualiser-…`. `check-toolchain-baseline.py`, skill `minos-dependency-update`, GEN-0077 et dossier `socle-d-execution` : `exiger-…` et `consigner-…`. Aucune exigence `MODIFIED` n'est modifiée par deux changements.

**ADR.** Aucun créé. Planifiés en tâche : compléter « Mise en œuvre » et « Compliance » d'ARCH-0087 (`tenir-…`, `injecter-…`) et de GEN-0077 (`exiger-…`, `consigner-…`) ; deux parenthèses de mise en œuvre d'ARCH-0042 (`aligner-…`).

## Sprint 12 — Reprises de la vérification du 27/11 (fusionné et archivé le 2026-11-28)

Huit constats Faibles de la vérification du 27/11, au commit `4f4cac81`. Chaque preuve a été relue au HEAD ; les mutations des gardes (A11 générique, clés de somme, contrôle Node après `tar`, `set +o errexit`) ont été rejouées sur des copies (rc=0 confirmé), sans build Maven ni Docker. Non rejoués : l'import joker d'A11 et le retrait du pin `eol=crlf` (établis par l'audit). `openspec validate --all --strict` : 27 éléments sur 27 ; `check-capability-dossiers.py` : 22 dossiers ; `run_gates.py --fast` : 30 sur 30. Contre-vérification indépendante (agent `minos-spec-verifier`) : neuf corrections reportées dans les changements, dont la règle du nom de base qui aurait rendu le Dockerfile du HEAD rouge.

La colonne « Écart » décrit l'état au commit de la spécification.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-QUA-09 | `aligner-la-documentation-courante-apres-le-sprint-11` | Fait (PR #834, archivé) | Le titre « version 1.3.0 » de la table est faux : au tag `v1.3.0`, les fabriques `ProjectIndexingUseCase.of(…)` sont publiques ; elles sont retirées par `76afac5ed` (2026-11-18). Deux autres sections (`java-api.md:380`, `:390`) portent le même titre faux. `unreleased.md` n'annonce aucune de ces ruptures. |
| AUD-QUA-10 | idem | Fait (PR #834, archivé) | Le décompte des règles est 332 (335 avec l'auto-test du lanceur partagé) : nombre retiré, non remplacé. La phrase de la ligne AUD-ARC-13 du sprint 11 sur `statusView` est à corriger par le coordinateur (les deux méthodes existent). |
| AUD-ARC-17 | `lire-les-methodes-generiques-de-la-facade-dans-a11` | Fait (PR #832, archivé) ; cinq changements de suite fusionnés (PR #835, #836 et #837) et archivés ; texte d'ARCH-0087 appliqué le 2026-12-06 (PR #874) ; reste : limites de lecture du garde (« Reste » ci-dessous) | L'expression proposée par l'audit ne voit pas `<T extends ProjectRegistry> void f(T r)` (la borne porte le type) et coupe une borne imbriquée. Un import joker d'un package du moteur et une méthode statique publique qui rend un type du moteur contournent aussi A11 : refusés par la même exigence. |
| AUD-ARC-18 | `retirer-les-nombres-du-dossier-des-frontieres` | Fait (PR #838, archivé) ; exigence partielle (nombres en chiffres ; preuves d'écart sans auto-test) | Des nombres aussi dans E1 et la ligne de traçabilité des cycles connus ; E2 déjà résolu ; E8 cite des accesseurs retirés. Spécification (E1, E4, E8) inchangée. |
| AUD-TST-15 | `eprouver-l-assemblage-des-operations-locales` | Fait (PR #831, archivé) ; les deux classes de test passent sans cas sauté sur les deux `Verify` | Les sept collaborateurs ont des types distincts : une permutation ne compile pas ; le risque réel est une autre instance du même port ou une rétention oubliée. |
| AUD-DEP-16 | `aligner-les-gardes-de-la-chaine-d-approvisionnement-sur-leurs-lecteurs` | Fait (PR #833, archivé) | `mvnw` lit `distributionSha256Sum= <somme>` (valeur réduite) : la règle porte sur la clé, pas sur les espaces de la valeur. Le wrapper Gradle garde la lecture des propriétés Java. |
| AUD-DEP-17 | idem | Fait (PR #833, archivé) | Refuser tout `cd` avant le contrôle casserait un `RUN` légitime : comparaison par nom de base non précédé de `/` (la boucle d'URL du `RUN` Maven le nomme), `set +o errexit` reconnu, fichier contrôlé égal à la cible du `curl`. |
| AUD-DEP-18 | idem | Fait (PR #833, archivé) | `mvnw` et `*.sh` sont déjà tenus (`eol=lf` exigé) : le trou ne vaut que pour les fichiers batch, exigés `eol=crlf` par extension plutôt que par liste fermée. |

**Découpage.** Cinq changements fusionnables seuls : documentation (QUA-09, QUA-10), règle A11, dossier des frontières, tests de `minos-application`, gardes de la chaîne d'approvisionnement (DEP-16 à 18, trois sections aux fichiers disjoints, une seule CI au lieu de trois PR qui se mettent en retard).

**Ordre d'implémentation conseillé.** `aligner-les-gardes-…` et `eprouver-l-assemblage-…` d'abord (aucun fichier partagé) ; puis `aligner-la-documentation-courante-…`, `lire-les-methodes-generiques-…`, et `retirer-les-nombres-…` en dernier, parce qu'il réécrit le dossier `frontieres-de-modules.md` où les deux précédents ajoutent une ligne à l'archivage.

**Recouvrements.** Dossier `frontieres-de-modules.md` : `aligner-la-documentation-…`, `lire-les-methodes-…`, `retirer-les-nombres-…`, `eprouver-l-assemblage-…`. Dossier `controles-de-fusion.md` : `aligner-la-documentation-…` et `aligner-les-gardes-…`. Parmi les cinq changements des constats, une seule exigence `MODIFIED` (`frontieres-de-modules` › « La table de rupture de la façade ne promet aucun remplaçant absent », `aligner-la-documentation-…`) ; les sept autres sont `ADDED`.

**ADR.** Aucun créé. Planifiés en tâche : « Compliance and Enforcement » de GEN-0077 et BE-0065 (`aligner-les-gardes-…`) ; une ligne A11 ajoutée à la proposition de mise à jour d'ARCH-0087 déjà attendue du sprint 11 (`lire-les-methodes-…`).

**Décisions.** Chacune est appliquée selon la recommandation du design. Pour AUD-DEP-16, le propriétaire a en outre retenu le 2026-11-27 le refus d'une dernière ligne sans saut de ligne final.

| Constat | Question | Retenu |
|---|---|---|
| AUD-QUA-09 | Ligne de la fabrique décorée : « aucun remplaçant public », suppression, ou méthode rendue publique | « Aucun remplaçant public », titre « prochaine version » |
| AUD-QUA-10 | Nombre retiré ou lu par `product-facts.py` ; gate ou commande de la spécification | Retiré ; commande rejouée à la clôture, sans gate |
| AUD-QUA-10 | Joindre `STATUS.md:47`, la roadmap `storage-hexagonal` (réserves d'AUD-DEP-04 et -06) et `quality-gates.md:232` (« 27 cas », 38 au HEAD) | Non : passage `/minos:docs-sync` à part (PR #851) |
| AUD-ARC-17 | Garde Python ou règle ArchUnit sur les signatures effacées ; import joker refusé ou résolu ; retours statiques dans la règle | Garde Python, bornes lues ; joker refusé ; retours statiques refusés |
| AUD-ARC-18 | Dossier seul ou aussi les scénarios de la spécification (E1, E4, E8) | Dossier seul |
| AUD-DEP-16 à 18 | Forme de `mvnw` pour le seul wrapper Maven ; nom de base et cible du `curl` ; pin des fichiers batch par extension | Les trois, comme proposé |

**Preuves de CI relevées dans les journaux.** PR #831 : `LocalOperationsAssemblyTest` et `LocalProjectOperationsRetentionTest` sans échec ni cas sauté sous Ubuntu et Windows. PR #833 : le job `Static invariants (single run)` exécute les trois gates et leurs auto-tests ; `M29DockerAdministrationContractTest` passe sans cas sauté sur les deux `Verify`.

**Suites d'AUD-ARC-17.** Les 12 exigences ajoutées et l'exigence modifiée sont dans la spécification `frontieres-de-modules` et dans la traçabilité de son dossier.

| Changement OpenSpec | PR | Tâche manuelle ARCH-0087 (faite le 2026-12-06) |
|---|---|---|
| `lire-toutes-les-ecritures-de-la-facade-dans-a11` | #835 | 2.1 |
| `tenir-les-champs-et-types-imbriques-de-la-facade-dans-a11` | #836 | 2.1 |
| `lire-les-ecritures-d-import-dans-les-regles-de-frontieres` | #837 | 3.4 |
| `lire-les-noms-coupes-autour-d-un-point-dans-les-frontieres` | #837 | 2.4 |
| `lire-les-ecritures-restantes-d-un-nom-dans-les-frontieres` | #837 | 4.6 |

**Proposition de texte pour ARCH-0087, « Compliance and Enforcement » (appliquée le 2026-12-06).** Elle réunit les tâches du tableau et les lignes d'A11 de `lire-les-methodes-generiques-de-la-facade-dans-a11`, à ajouter après la puce « Contrôle automatique de la façade » :

> - Contrôle automatique des membres de la façade (règle **A11**) : échouent, dans `MinosApplication`, un paramètre d'une méthode ou d'un constructeur public qui nomme un type de `minos-engine` ou `MinosApplicationComposer` ; une méthode publique statique qui rend l'un de ces types (les bornes de paramètre de type d'une méthode ou d'un constructeur génériques comptent comme rendues et prises) ; un champ public de ces types ; un de ces types nommé dans la déclaration de la classe (paramètre de type, borne, `extends`, `implements`, `permits`) ou dans la clause `throws` d'une méthode ou d'un constructeur public ; un type imbriqué public autre que `Builder` ; un import joker, statique ou non, d'un package de `minos-engine` ou des membres d'un de ses types. Un type obtenu par `import static` compte comme un type importé. Un membre est lu quels que soient ses annotations, la casse de son nom et ses retours à la ligne ; un en-tête public que le garde ne lit pas le fait échouer.
> - Contrôle automatique des imports par joker : un joker sur un type du module visé (**A11**, **A13**) ou sur les membres d'une classe d'adaptateur (**A2**) échoue ; pour **A19**, un joker sur `java.net.http`, `javax.tools`, `com.sun.source` ou un de leurs sous-packages nomme l'API, comme `import java.net.*;` dans une source qui nomme `HttpURLConnection`.
> - Lecture des sources par le garde : un import est lu où qu'il soit dans sa ligne ; un nom est lu en entier quand des blancs, des retours à la ligne ou des commentaires entourent ses points, quand une annotation de type l'interrompt et quand il est écrit avec des échappements Unicode.
> - Contrôle automatique des supertypes de la façade (règle **A11**) : la déclaration de `MinosApplication` n'a aucune clause `extends`, bornes de paramètre de type exclues, et n'implémente que les interfaces de `FACADE_SUPERTYPES` (`AutoCloseable`), liste fermée où une entrée inutilisée échoue ; ajouter une interface demande de relire ses méthodes `default` (`refuser-la-superclasse-et-eprouver-les-throws-de-la-facade`).
> - Revue : une méthode héritée d'une interface de `FACADE_SUPERTYPES` (interfaces du JDK), un type membre hérité nommé sans import, un identificateur contenant un caractère que le compilateur ignore et un type nommé dans une annotation (le garde les retire avant toute lecture ; `minos-engine` n'en déclare aucune) échappent à la lecture de la source.

**Reste.** Aucun texte en attente : la proposition ci-dessus et celle du sprint 11 sont appliquées dans ARCH-0087 (PR #874). Limites écrites dans les designs et non traitées : les trois cas de la dernière puce ; les règles Archgate compagnes d'ARCH-0068 lisent les déclarations `package` telles qu'elles sont écrites ; `FOREIGN_IMPORT` d'ARCH-0027 est ancré en début de ligne. Les preuves relevées dans les designs sont des exécutions sous Windows ; Linux n'y est pas mesuré.

**Hors constat.** Les PR #839 à #852 comprennent un changement OpenSpec qui ne porte aucun constat, `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` (PR #844, archivé par la PR #848) : dix-neuf exigences `MODIFIED` de `frontieres-de-modules`, dont seul l'auto-test désigné par leurs scénarios change.

| PR | Objet |
|---|---|
| #839 | Archivage des cinq changements du sprint 12 |
| #840 | Lecture A11 de la façade isolée dans son module du garde de frontières |
| #841 | Archivage des cinq changements de suite d'AUD-ARC-17 |
| #842 | Garde de push : branche du dossier où le push s'exécute |
| #843 | Gates de baseline et de fins de ligne factorisés |
| #844 | Changement `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` |
| #845 | Hooks : fichiers et sessions jugés dans leur arbre de travail |
| #846 | Garde de push : commandes PowerShell |
| #847 | Index des audits aligné et audit du 10 octobre archivé |
| #848 | Archivage du changement de la PR #844 |
| #849 | Hooks : audit en cours suivi, cache IntelliJ refusé |
| #850 | Garde de push : variable ou substitution en destination refusée |
| #851 | Restes documentaires de l'audit du 15 novembre (`STATUS.md`) |
| #852 | Roadmap : états du chantier stockage et suivi |

## Sprint 13 — Reprises de la vérification du 29/11 (fusionné le 2026-12-02 et archivé le 2026-12-06)

Quatre constats Faibles de la vérification du 29/11 ([`ETAT-2026-11-29.md`](ETAT-2026-11-29.md)), au commit `b635b9bd`, soldés par trois changements fusionnés : PR #860 (2026-12-01), #861 et #862 (2026-12-02). La vérification du 02/12 ([`ETAT-2026-12-02.md`](ETAT-2026-12-02.md)) ferme les quatre constats, AUD-QUA-14 sans réserve, les trois autres avec réserve. La colonne « Écart » décrit l'état au commit de la spécification.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-ARC-19 | `lire-l-en-tete-et-les-throws-de-la-facade-dans-a11` | Fait (PR #861), 10 tâches sur 10 ; archivé | Neuf écritures passent A11 : les quatre de l'audit, `permits`, la racine de composition dans `implements`, `throws` d'une méthode statique, d'un constructeur et d'une méthode à crochets après les paramètres. |
| AUD-QUA-13 | `aligner-la-documentation-courante-apres-le-sprint-12` | Fait (PR #860), 13 tâches sur 13 ; archivé | La séquence du dossier de la voie WSL appelle aussi `viaWsl` ; six références `fichier:ligne` de ce dossier désignent un autre code. |
| AUD-QUA-14 | idem | Fait (PR #860) | Le changement omis vient de la PR #844 (archivé par la PR #848), non des PR #839 à #841. |
| AUD-SEC-16 | `fermer-les-contournements-des-garde-fous-d-agent` | Fait (PR #862), 21 tâches sur 21 (5.3 constatée le 2026-12-06) ; archivé | Au-delà de l'audit : une demande de confirmation masque un refus de la même commande (`--force-with-lease` vers `main`), un motif `refs/heads/*` passe, d'autres écritures du programme et d'autres enveloppes passent. |

**Découpage et ordre.** Trois changements, fusionnés dans l'ordre prévu : documentation (PR #860, qui versionne les fichiers du vérificateur), garde de frontières (PR #861), garde-fous d'agent (PR #862, spécification et correctif dans la même PR).

**Recouvrements.** Spécification `frontieres-de-modules` et son dossier : `aligner-la-documentation-…` et `lire-l-en-tete-…`, une exigence `ADDED` chacun. `SUIVI.md` : les mêmes. Aucune exigence `MODIFIED`. Capacité nouvelle : `garde-fous-d-agent`.

**ADR.** Aucun créé. `lire-l-en-tete-…` complète la proposition de texte d'ARCH-0087.

**Restes.**

- Tâche 5.3 : constatée le 2026-12-06 ; l'édition de `.claude/hooks/guard_bash.py` et celles d'un ADR `Accepted` font afficher la demande de confirmation au propriétaire, session en mode automatique comprise.
- Texte d'ARCH-0087 : appliqué le 2026-12-06 (proposition de la section « Sprint 12 », complétée par les sprints 13 et 14).

**Décisions retenues.** AUD-QUA-13 : les fabriques retirées sont tenues par une commande de recherche rejouée à la clôture, sans gate. AUD-SEC-16 : les quatre décisions du design sont appliquées selon sa recommandation et portées par la spécification du changement (PR #862) : programme variable suivi de `push` jugé comme `git push` ; enveloppes et clés de configuration jugées comme proposé ; capacité `garde-fous-d-agent` ; spécification et correctif dans la même PR.

**Hors constat, traité par la PR #859 (fusionnée le 2026-12-01).** `v1.3.0` est publiée depuis le 2026-11-10 ; `README.md`, `STATUS.md`, `ROADMAP.md` et `docs/user/` la présentent comme publiée, et le `pom.xml` porte `1.4.0-SNAPSHOT`. Le plugin IntelliJ ne suit pas cette ligne : sa version vient du workflow de release, sa valeur par défaut est `1.0.1-SNAPSHOT` (`minos-intellij/build.gradle.kts:37`). Les deux restes relevés alors, la note de version 1.3.0 absente et la base « Temurin 25 » de `STATUS.md` et `ROADMAP.md`, sont devenus AUD-QUA-17 et AUD-QUA-16 (sprint 14).

## Sprint 14 — Reprises de la vérification du 02/12 (spécifié le 2026-12-02, fusionné les 2026-12-05 et 2026-12-06, archivé le 2026-12-06)

Sept constats de la vérification du 02/12 ([`ETAT-2026-12-02.md`](ETAT-2026-12-02.md)), au commit `b64e8ff6` : une Moyenne (AUD-SEC-17) et six Faibles. Chaque preuve a été relue au HEAD. Rejoués : les écritures de configuration git envoyées au garde (quinze commandes, Bash et PowerShell) ; la lecture du `marketplace.json` d'`ai-toolkit-registry` par l'API GitHub et la documentation officielle des marketplaces de Claude Code ; les notes des releases GitHub `v1.1.0` à `v1.3.0`. Non rejoués, établis par l'audit : la façade à superclasse et les six mutants du garde (le code lu suffit à montrer que la superclasse n'est pas ouverte et que les cas manquent). Non fait : build Maven, mesure sous Linux, prototype d'une correction, lecture du `marketplace.json` d'Archgate. `openspec validate --all --strict` : 29 éléments sur 29 ; `check-capability-dossiers.py` : 22 dossiers ; `run_gates.py --fast` : 30 sur 30. Contre-vérification indépendante (agent `minos-spec-verifier`) : trois points bloquants et une vingtaine de mineurs, reportés dans les changements. Les bloquants : le gate de baseline n'a pas d'option `--self-test` (son auto-test est `test_check_toolchain_baseline.py`) ; cinq arbres temporaires de l'auto-test de la façade la déclarent sans `implements` et rougiraient sous le cliquet ; deux cas de signature illisible ne tuaient pas les mutants visés.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-17 | `epingler-les-plugins-d-agent` | Fait (PR #872) ; archivé ; 2.4 constatée par le propriétaire le 2026-12-06 (`/plugin`). Claude Code du poste : 2.1.335 (application de bureau), 2.1.337 (CLI) ; les trois plugins ont une source relative, aucun n'est retiré ; la distribution Archgate remplace son commit à chaque publication (écart E4 du dossier `garde-fous-d-agent.md`) | `enabledPlugins` n'accepte qu'un booléen : on épingle le marketplace, dont le commit épingle les plugins à source relative. Un `ref` égal à un SHA exige Claude Code 2.1.324, le poste a 2.1.292. `/.claude/` est déjà dans `CODEOWNERS`. La source du plugin Archgate n'est pas lue. |
| AUD-SEC-18 | `confirmer-les-ecritures-de-configuration-git` | Fait (PR #868) ; archivé | Passent aussi `git config core.hooksPath`, `--global`, `--add`, `git config set`, `--rename-section`, `git remote set-url --push`, `GIT_CONFIG_PARAMETERS`, `env`, `export NOM`, `declare -x`, `$env:` et `Set-Item env:` en PowerShell. Confirmer tout `git config` gênerait `user.*` : la clé écrite est jugée, comme pour `-c` ; une clé sans point ou une option inconnue demande confirmation. `HOME=` et `XDG_CONFIG_HOME=` restent déclarés non suivis. |
| AUD-ARC-20 | `refuser-la-superclasse-et-eprouver-les-throws-de-la-facade` | Fait (PR #867) ; archivé | Au commit de la spécification, une interface du même module à méthode `default` passait aussi ; la liste fermée des types de `implements` (`FACADE_SUPERTYPES`) la refuse. Cette liste est lue par nom simple : une interface d'un autre package nommée comme l'un de ses types passe encore (réserve de la vérification du 06/12). Exiger `final` ne ferme aucune fuite. |
| AUD-TST-16 | idem | Fait (PR #867) ; archivé | Le mutant 6 est équivalent tant que les annotations sont retirées avant lecture. Les cas ajoutés passent au HEAD : le rouge est celui des mutants rejoués en copie. Une parenthèse non refermée dans les paramètres échoue avant la lecture des `throws`, et `CommitUncertainException` manque au moteur temporaire : les cas sont écrits en conséquence. |
| AUD-QUA-15 | aucun | Fait par la PR de spécification du sprint 14 | Section « Sprint 13 » réécrite, « État au 2026-12-02 » ajouté ; restes nommés (7.4 constatée verte, 5.3, archivage, `design.md:94`, ARCH-0087). |
| AUD-QUA-16 | `aligner-la-documentation-courante-apres-le-sprint-13` | Fait (PR #866) ; archivé | La règle 14 de `check-toolchain-baseline.py` tient déjà les versions de Maven des mêmes documents : une règle 15 sur le majeur de Temurin la suit. |
| AUD-QUA-17 | idem | Fait (PR #866) ; archivé | `unreleased.md` n'existait pas au tag `v1.3.0` ; la procédure de release ne nomme pas le fichier à écrire. Les titres « version 1.3.0 » de `java-api.md` sont à confronter au tag (le sprint 12 en a trouvé un faux). |

**Découpage.** Quatre changements fusionnables seuls : plugins d'agent (chaîne d'approvisionnement de l'environnement, gate nouveau), garde de push (`guard_bash.py`), règle A11 (AUD-ARC-20 et AUD-TST-16 touchent le même module du garde et le même auto-test), documentation (AUD-QUA-16 et AUD-QUA-17). AUD-QUA-15 ne demande qu'une réécriture de ce suivi, faite ici.

**Ordre d'implémentation conseillé.** `refuser-la-superclasse-…` et `aligner-la-documentation-…` d'abord (aucun fichier partagé avec les autres) ; puis `confirmer-les-ecritures-…` ; puis `epingler-les-plugins-…`, après la décision D1 et la mise à niveau de Claude Code du poste. Les deux derniers modifient `docs/developer/ai-configuration.md` : le second se rebase sur le premier.

**Archivage.** `epingler-…` et `confirmer-…` après `fermer-les-contournements-…`, qui crée la capacité `garde-fous-d-agent` et son dossier ; `refuser-la-superclasse-…` après `lire-l-en-tete-…`.

**Recouvrements.** `docs/developer/ai-configuration.md` : `epingler-…`, `confirmer-…`. Dossier `garde-fous-d-agent.md` : `fermer-les-contournements-…`, `epingler-…`, `confirmer-…`. Dossier `frontieres-de-modules.md` et proposition ARCH-0087 de ce suivi : `lire-l-en-tete-…`, `refuser-la-superclasse-…`. Toutes les exigences sont `ADDED`, sans titre en double ; aucune `MODIFIED`.

**ADR.** Aucun créé. Planifiés en tâche : une ligne de « Compliance and Enforcement » de GEN-0077 (règle 15, `aligner-la-documentation-…`) ; une ligne de la proposition ARCH-0087 (supertypes de la façade, `refuser-la-superclasse-…`). L'épinglage des plugins ne remplit pas le filtre d'un ADR : il vit dans la règle 10 de `.claude/rules/securite.md` et dans `supply-chain.md`.

**Décisions retenues (le 2026-12-05, selon la recommandation du design).**

| Constat | Question | Recommandation du design |
|---|---|---|
| AUD-SEC-17 | D1 : épinglage par SHA complet, Claude Code 2.1.324 minimum, poste mis à niveau avant la fusion | Oui |
| AUD-SEC-17 | D2 : plugin Archgate dont la source serait externe et sans `sha` | Le retirer d'`enabledPlugins` tant qu'il n'est pas épinglé |
| AUD-SEC-18 | D1 : confirmation sur la clé écrite, sur tout `git config`, ou retrait de la confirmation de `-c` | Sur la clé écrite |
| AUD-ARC-20 | D1 : liste fermée des types de `implements` en plus du refus d'`extends` | Oui, `AutoCloseable` seul |
| AUD-QUA-16 | D1 : règle 15 de `check-toolchain-baseline.py`, ou correction seule | Règle 15 |
| AUD-QUA-17 | D2 : notes 1.1.0 et 1.2.0 courtes, ou absence assumée | Notes courtes |

**Hors constat.** La PR #869 déroge, jusqu'au 2027-01-15, à l'avis GHSA-c6wh-w8c3-cv3g sur `glob` 7.2.3, verrouillé pour scip-python : publié le 2026-12-04, il faisait échouer `osv-scan` sur toute PR, et sa correction change de version majeure sous scip-python (raison et échéance dans `docs/developer/supply-chain.md`). Trois inexactitudes relevées dans `docs/user/java-api.md` sont corrigées par la PR #871 (2026-12-06) : la table des codecs donne les packages de la 1.2.0 (`com.minos.store`, `com.minos.registry`) ; `providerCatalog()` et `scipArtifactImporter()`, jamais publics en 1.2.0, ne figurent plus parmi les accesseurs retirés ; la section NEXUS décrit `KnowledgeExportUseCase.of(application)`, présent au tag `v1.3.0`, au lieu de `MinosApplication.knowledgeExport()`, qui lui est postérieur.

**Tâches manuelles.** Faites le 2026-12-06 : chargement des trois plugins depuis les commits épinglés constaté par `/plugin` (tâche 2.4 d'`epingler-…`) ; texte d'ARCH-0087 appliqué.

## Sprint 15 — Reprises de la vérification du 06/12 (fusionné et archivé le 2026-12-12)

Sept constats Faibles de la vérification du 06/12 ([`ETAT-2026-12-06.md`](ETAT-2026-12-06.md)), au commit `bf4ecbb0`, relus au HEAD `ab708c62` et traités par quatre changements, fusionnés par les PR #878 à #881.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-19 | `completer-le-garde-de-configuration-git` | Fait (PR #878) ; archivé | `mkdir` et `md` acceptent aussi `-Name` sur `Env:` ; la forme `-c` ne reconnaissait que le texte `commit.gpgsign=false`, pas les autres valeurs que git tient pour fausses. |
| AUD-TST-17 (garde git) | idem | Fait (PR #878) ; archivé | Deux mutants : option inconnue et actions contradictoires de `git config`. |
| AUD-TST-17 (façade) | `eprouver-la-lecture-des-supertypes-de-la-facade` | Fait (PR #879) ; archivé | Sept mutants de la lecture des supertypes, tous du côté du sur-refus. |
| AUD-QUA-18 | `aligner-le-suivi-et-les-liens-apres-le-sprint-14` | Fait (PR #881) ; archivé | La ligne d'AUD-ARC-20 du sprint 14 laissait aussi croire qu'une interface du module à méthode `default` passe A11. |
| AUD-QUA-19 | idem | Fait (PR #881) ; archivé | Jackson, JGit, les liaisons SCIP et le SDK MCP avaient dérivé comme le pilote PostgreSQL, dans trois vues arc42 : toutes ces versions sont retirées au profit des POM. |
| AUD-QUA-20 | idem | Fait (PR #881) ; archivé | Quinze liens cassés sur dix-huit dans les archives, et non douze sur quinze ; aucune cible n'a disparu, la liste de tolérance du gate est vide. |
| AUD-QUA-21 | `comparer-les-greffons-gradle-au-verrou` | Fait (PR #880) ; archivé | La liste fermée de documents de la règle 15 est conservée et déclarée. |
| AUD-DEP-19 | idem | Fait (PR #880) ; archivé | La comparaison porte sur la déclaration, le verrou du script de build et les sommes ; les sommes SpotBugs 6.5.12 et 6.5.13 sont sans objet. |

**Découpage.** Quatre changements fusionnables seuls : garde de configuration git, auto-tests de la façade, règles 11 et 15 de `check-toolchain-baseline.py`, documentation et liens. AUD-TST-17 se partage entre les deux premiers, selon le garde touché.

**Recouvrements.** `docs/developer/quality-gates.md` est modifié par plusieurs changements, dans des sections distinctes : le second fusionné se met à jour sur le premier. Le gate des liens archivés s'applique à l'archivage des quatre changements : leurs artefacts citent les fichiers d'audit par leur chemin, sans lien relatif.

**ADR.** Aucun n'est créé. `comparer-les-greffons-…` complète la section « Compliance and Enforcement » de GEN-0077, sans toucher à la décision.

**Décisions du propriétaire (le 2026-12-12).**

| Constat | Question | Décision |
|---|---|---|
| AUD-SEC-19 | Écriture de configuration qui désactive la signature : confirmation, refus ou limite déclarée | Refus (`deny`) |
| AUD-QUA-20 | Corriger les huit liens relevés, ou tous les liens cassés des archives, avec ou sans gate | Tous les liens, et un gate qui refuse un lien cassé |
| AUD-QUA-18 | Verser au dépôt les fichiers de la vérification du 06/12 | Oui, dans la branche d'`aligner-le-suivi-…` |

**Restes.** Aucune tâche ouverte dans les quatre changements. Les jobs du plugin IntelliJ passent sous Linux et Windows sans les sommes SpotBugs retirées (PR #880). Les tâches manuelles des sprints précédents sont inchangées (section « Tâches manuelles »).

## Sprint 16 — Reprises de la vérification du 13/12 (fusionné le 2026-12-13, archivé le 2026-12-14)

Quatre constats Faibles de la vérification du 13/12 ([`ETAT-2026-12-13.md`](ETAT-2026-12-13.md)), relus au HEAD `062da0d9` et traités par trois changements dans une seule PR.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-QUA-22 | `garder-la-memoire-d-agent-aux-lecons-durables` | Fait (PR #886, archivé) | La date du dernier archivage, recopiée dans l'index des audits, est la part qui se périme : l'index renvoie au suivi au lieu de la porter. |
| AUD-QUA-23 | idem | Fait (PR #886, archivé) | Cinq fichiers `project_*`, non trois ; le format de mémoire de l'agent propose lui-même le type `project`, d'où un gate. |
| AUD-QUA-24 | `ignorer-un-numero-de-liste-apres-temurin` | Fait (PR #886, archivé) | Dans une citation (`> 9. …`), un numéro à un chiffre était lu aussi ; après « Temurin 21, » en fin de ligne, le numéro de l'élément suivant l'était comme second majeur. |
| AUD-TST-19 | `ancrer-le-plancher-de-l-ouverture-de-confiance` | Fait (PR #886, archivé) | Les minimums ne portaient que sur les branches : un plancher de lignes abaissé serait resté vert. Le minimum est déclaré par compteur. |

**Découpage.** Trois changements indépendants, un commit par sujet, une seule PR : aucun ne touche le produit livré et un CI complet par changement n'apprendrait rien de plus.

**ADR.** Aucun créé. `ignorer-un-numero-…` ne change ni la décision de GEN-0077 ni sa ligne de contrôle.

**Décisions du propriétaire (le 2026-12-13).**

| Constat | Question | Décision |
|---|---|---|
| AUD-QUA-23 | Réduire la mémoire aux leçons durables, ou assouplir la règle | Réduire |
| AUD-QUA-23 | Un gate pour tenir la règle | Oui, `check-agent-memory.py` |

**Restes.** Aucune tâche ouverte : les trois changements sont fusionnés (PR #886) et archivés ; le scope `m25-remote-distributed-indexing` passe sous Linux (lignes 87,2 %, branches 72,1 %) et sous Windows (87,1 %, 72,0 %). Les cases 2.4 et 5.3 des `tasks.md` archivés plus anciens restent décochées : une archive ne se réécrit pas, la preuve est dans ce suivi.

## Sprint 17 — Réserves de fermeture corrigeables (fusionné et archivé le 2026-12-14)

Aucun constat n'est ouvert à la vérification du 13/12 : ce sprint traite les réserves de fermeture qui se corrigent dans le code, sur décision du propriétaire (le 2026-12-14). Les mesures manuelles et les décisions déjà prises restent hors périmètre.

| Réserve | Changement OpenSpec | Statut |
|---|---|---|
| Tests muets sans lien symbolique (constat de suivi, sprint 1) | `compter-comme-sautes-les-tests-sans-lien-symbolique` | Fait (PR #889, archivé) |
| AUD-TST-06, absences affirmées après un délai fixe | `synchroniser-les-tests-de-bail-par-un-signal` | Fait (PR #889, archivé) |
| AUD-SEC-11, budget de clone sans plancher de classe | `plancher-de-couverture-du-budget-de-clone` | Fait (PR #889, archivé) |
| AUD-SEC-19, `rebase --exec` ne refusait que `=false` | `lire-les-valeurs-fausses-dans-rebase-exec` | Fait (PR #889, archivé) |
| AUD-ARC-20, supertypes comparés par nom simple | `comparer-les-supertypes-de-la-facade-par-nom-qualifie` | Fait (PR #889, archivé) |
| AUD-SEC-17, AUD-DEP-10, AUD-DEP-19, AUD-ARC-16 | `lever-les-reserves-des-gates-d-epinglage` | Fait (PR #889, archivé) |

AUD-QUA-17 n'appelle aucune correction : les trois inexactitudes de `java-api.md` sont déclarées corrigées.

**Restes.** Aucune tâche ouverte : le plancher de `RemoteCloneBudget` tient sous Linux et sous Windows, et les jobs du plugin IntelliJ passent sans les sommes retirées. Les aides à sonde suivies d'`assumeTrue` sautent aussi sous Linux au lieu d'échouer : non durcies (reprises par le sprint 18, AUD-TST-20).

## Sprint 18 — Reprises de la vérification du 15/12 (fusionné et archivé le 2026-12-16)

Cinq constats Faibles, sans prérequis d'un sprint antérieur, relus au HEAD `48c3a4484` et traités par quatre changements. Leurs sources sont [`sprints.md`](sprints.md), [`findings.json`](findings.json) et la vérification figée [`versions/2026-12-15/`](versions/2026-12-15/etat.md) (PR #900).

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-QUA-25 | `tenir-exacts-gradle-et-la-trace-du-bail-distant` | Fusionné | Le motif « Gradle X.Y.Z » de l'action ne lit pas la forme de `code-audit.md` ; la version est aussi recopiée dans le skill `minos-dependency-update`, hors de la liste des documents contrôlés. |
| AUD-QUA-26 | idem | Fusionné | Aucun des quatre tests réécrits n'est cité par le dossier : la case 2.3 de `synchroniser-les-tests-de-bail-par-un-signal` était fausse à l'archivage. L'archive n'est pas réécrite. |
| AUD-TST-20 | `sauter-un-test-sans-lien-seulement-sous-windows` | Fusionné | 52 sites dans 37 fichiers, contre « au moins 27 », dont deux réussites muettes que le gate ne peut pas voir ; six autres fichiers créent un lien sans garde ; l'action laisse trois des six formes et la sonde suivie d'`assumeTrue` ; deux modules n'ont pas le `test-jar` de l'aide. |
| AUD-TST-21 | `tenir-par-auto-test-les-regles-des-gardes` | Fusionné | Le mutant de l'ancre `\A` est équivalent (lecture par `match`) : aucun test ne peut le tuer. L'ordre des deux types proposé ne tue pas le mutant de la clé en double. |
| AUD-SEC-20 | `fixer-la-version-de-la-cli-openspec` | Fusionné | La règle écrit « 2.4.x » et non plus « 2.2.x » ; des skills versionnés seraient masqués par les skills personnels ; la comparaison au schéma officiel date de la version 1.14.3 et `schema.yaml` amont diffère. |

**Découpage.** Un changement par thème : exactitude documentaire (QUA-26 n'a pas de delta et rejoint QUA-25), tests de liens (un seul changement : la règle du gate ne passe au vert qu'une fois les fichiers migrés), auto-tests des gardes, version d'OpenSpec.

**Ordre d'implémentation.** Libre. Recommandé : `tenir-par-auto-test-les-regles-des-gardes`, `tenir-exacts-gradle-et-la-trace-du-bail-distant`, `sauter-un-test-sans-lien-seulement-sous-windows`, `fixer-la-version-de-la-cli-openspec`.

**Recouvrements.** `quality-gates.md` est modifié par les changements Gradle, liens et OpenSpec, dans des sections différentes ; `controles-de-fusion` par les changements liens (`MODIFIED`) et gardes (`ADDED`), sur des titres différents ; `garde-fous-d-agent` par les changements gardes (`MODIFIED`) et OpenSpec (`ADDED`).

**ADR.** Aucun. Une ligne à ajouter à « Compliance and Enforcement » de GEN-0077 pour les versions de Gradle.

**Décisions du propriétaire** (retenues le 2026-12-16, selon la recommandation).

| Constat | Question | Décision |
|---|---|---|
| AUD-SEC-20 | Versionner les skills dans le dépôt, ou fixer la version de la CLI par la documentation | Documentation et gate de cohérence (D1, D2) |
| AUD-SEC-20 | Signaler au début de session un poste à une autre version | Oui (D3) |

**Preuves obtenues sur le poste (Windows).** Mutants J1, J2, M04, M08, M09, M22, M23, G03, G04, G06 et G13 tués ; six formes de garde de lien réinjectées et refusées ; `mvnw -pl minos-app,minos-provider-scip,minos-integration-git -am test` sans échec (5057 tests, 382 sautés).

**Preuves de la CI (PR #903, comparée à `main` `5147f94f1`).** `Verify` vert sur les deux systèmes ; 5075 tests contre 5072, les trois de plus étant ceux de `requireSupport` ; tests sautés inchangés (173 sous Ubuntu, 382 sous Windows) ; les deux tests PostgreSQL de liens s'exécutent sous Ubuntu. Les échecs du premier passage (`429` de Maven Central) ont été levés par relance.

## Sprint 19 — Reprises des vérifications du 16/12 et du 19/12 (fusionné et archivé le 2026-12-23)

Quatre constats Faibles, indépendants, relus au HEAD `ae1ec65a1` et traités par quatre changements dans une seule PR (campagne [`AUDIT-S19-S20`](../../sprints/campaigns/AUDIT-S19-S20.json)). AUD-QUA-28, cinquième constat du sprint, est fermé avec réserve depuis le 23/12 et n'est pas repris.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-21 | `geler-les-dossiers-dates-d-audit` | Fusionné | Aucun. |
| AUD-QUA-27 | `verifier-une-preuve-par-sa-methode-exacte` | Fusionné | 22 citations de cinq dossiers à corriger, au-delà des deux dossiers nommés par le constat : 18 homonymes et 4 noms non définis. |
| AUD-TST-22 | `refuser-un-saut-decide-par-la-presence-du-lien` | Fusionné | `@EnabledIf` reste une limite déclarée. |
| AUD-TST-23 | `tenir-par-auto-test-la-version-d-openspec` | Fusionné | Aucun. |

**ADR.** Aucun nouveau. Deux preuves fausses d'AUD-QUA-29 (sprint 20) sont corrigées ici, dans BE-0031 et ARCH-0082, sans changer leur décision.

**Preuves obtenues sur le poste (Windows).** Chaque règle a son test rouge avant la correction. Les mutants P2, P7, S2 et S4 font échouer l'auto-test. Les six formes de saut sur un lien, injectées dans une copie des sources, sont refusées. La suppression d'un homonyme cité, sur une copie du dépôt, fait échouer le gate des dossiers. `run_gates.py` complet : 97 gates sur 97.

**Limites.** Le gate des dossiers prouve qu'une définition unique existe, non que le test cité s'exécute ni qu'il est pertinent. Aucune source Java ne change : aucun build Maven n'a été lancé sur le poste, `Verify` le fait en CI.

## Sprint 20 — Reprises de la vérification du 23/12 (fusionné et archivé le 2026-12-23)

Six constats Faibles, relus au HEAD `ae1ec65a1` et traités par cinq changements dans une seule PR (campagne [`AUDIT-S19-S20`](../../sprints/campaigns/AUDIT-S19-S20.json)). Leurs sources sont [`sprints.md`](sprints.md), [`findings.json`](findings.json) et la vérification figée [`versions/2026-12-23/`](versions/2026-12-23/etat.md).

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-22 | `neutraliser-le-nom-d-un-projet-affiche` | Fusionné | Cinq sorties de plus que la proposition : `project list`, `semantic status` et `hybrid status`, les graphes Mermaid et DOT, le module racine, l'amorce Docker. |
| AUD-DEP-20 | `decrire-l-action-sonar-epinglee` | Fusionné | L'avis `GHSA-f79p-9c5r-xg88` a une borne basse (≥ 4) ; le retrait d'`unzip` porte sur deux autres actions du même dépôt. |
| AUD-DEP-21 | `signaler-une-collation-ou-une-extension-perimee` | Fusionné | `Status` échouait sur un runtime sans projet exposé et comptait plusieurs montages pour un seul : corrigé ici. |
| AUD-QUA-29 | `corriger-les-references-du-registre-d-adr` | Fusionné | Les preuves de BE-0031 et d'ARCH-0082 sont corrigées par la PR du sprint 19. Un ADR archivé de plus était cité par `.claude/rules/java-production.md` (0045). |
| AUD-QUA-30 | idem | Fusionné | Aucun ADR du registre ne suit le gabarit light : la commande renvoie au gabarit. |
| AUD-TST-24 | `tenir-par-auto-test-l-appel-des-regles-de-jalon` | Fusionné | Le retrait de l'appel de la troisième règle, `check(root)`, survivait aussi : il est couvert. |

**ADR.** Aucun.

**Décision du propriétaire** (2026-12-23). AUD-DEP-21 : avertir par `Status` et `Start`, sans modifier la base ; un serveur PostgreSQL externe n'est pas contrôlé.

**Preuves obtenues sur le poste (Windows).** `mvnw -pl minos-cli,minos-application -am test` sans échec (4632 tests, 381 sautés). Chaque règle a son test rouge avant la correction ; pour AUD-TST-24, le rouge est le mutant. Le contrôle PostgreSQL est joué sous PowerShell 5.1 et 7, par une doublure de `docker`, puis sur un conteneur de test à versions altérées. `run_gates.py` complet : 97 gates sur 97.

**Limites et suites possibles.**

- AUD-SEC-22 : les autres valeurs lues dans un dépôt (chemins, branches, modules, symboles, messages d'échec) sont couvertes par le changement `neutraliser-les-valeurs-du-depot-affichees` ([PR 926](https://github.com/FTurleque/minos-code-intelligence/pull/926), fusionnée et archivée le 2026-12-23). Les valeurs de l'hôte (`doctor`, `tools`) restent hors périmètre, et aucun gate n'impose `TerminalText` à une nouvelle commande.
- `remove-project-mount` nomme les projets encore inscrits sous le montage retiré : changement `nommer-les-projets-dont-le-montage-est-retire` ([PR 928](https://github.com/FTurleque/minos-code-intelligence/pull/928), fusionnée et archivée le 2026-12-23). Avec PostgreSQL ou une inscription illisible, la commande dit seulement que la liste n'a pas pu être établie.
- L'installateur Docker démarre PostgreSQL sans passer par `Start` : l'avertissement n'apparaît qu'au `Status` ou au `Start` suivant.
- La qualification Docker A → B n'utilise que le stockage local.
- `archgate check --adr GEN-0088` répond « réussi » sans exécuter de règle quand aucun ADR ne diffère de la base ; `--base <commit>` les exécute.
- Une montée de l'action SonarCloud échoue au gate tant que sa relecture n'est pas écrite.

## Sprint 23 — Reprises de la vérification du 25/12 (fusionné le 2026-12-25, PR #945, et archivé)

Quatre constats Faibles de la vérification figée [`versions/2026-12-25/`](versions/2026-12-25/etat.md), traités dans une seule PR (campagne [`AUDIT-S23-S29`](../../sprints/campaigns/AUDIT-S23-S29.json)). Ils restent « Ouvert » dans `findings.json` : leur fermeture revient au propriétaire ou à l'auditeur.

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-SEC-23 | `juger-le-secret-d-un-env-de-job` | Implémenté et archivé | Deux formes voisines passaient aussi : l'`env:` d'un conteneur ou d'un service de job, et une référence à `secrets` d'une étape écrite autrement que `secrets.NOM`. Le même changement les refuse. |
| AUD-QUA-33 | `dire-quand-la-migration-postgresql-est-refusee` | Implémenté et archivé | `configure-docker-mcp.ps1` a sa propre garde, avec le même défaut. L'exigence sur l'inscription illisible affirmait aussi que l'ancien runtime est conservé. |
| AUD-QUA-34 | commit « dire où s'exécute le gate de BE-0089 » | Corrigé | Aucun : le job `invariants` lance l'auto-test, qui évalue d'abord le dépôt. |
| AUD-QUA-35 | `compter-les-diagrammes-de-l-index-des-dossiers` | Implémenté et archivé | Deux nombres faux : `controles-de-fusion` et `persistance-snapshots`. |

**ADR.** Aucun nouveau. BE-0089 : correction factuelle approuvée par le propriétaire le 2026-12-25, sans changement de décision.

**Preuves obtenues sur le poste (Windows).** Chaque règle nouvelle a son test rouge avant la correction. `run_gates.py` : 97 gates sur 97.

**Limites.**

- Les secrets qu'un job passe à un workflow réutilisable (`secrets:`) ne sont pas jugés ; aucun workflow n'en passe.
- La garde précoce de la migration ne lit pas une valeur Properties échappée ou continuée sur la ligne suivante. Par l'installeur, une telle valeur n'est pas refusée.
- Aucun gate ne lit la colonne « Vues dessinées » de l'index des dossiers.

## Sprint 21 — Reprises de la seconde vérification du 23/12 (archivé le 2026-12-24)

Quatre constats Faibles, traités par quatre changements dans une seule PR (campagne [`AUDIT-S21-S22`](../../sprints/campaigns/AUDIT-S21-S22.json)). Leurs sources sont [`sprints.md`](sprints.md), [`findings.json`](findings.json) et la vérification figée [`versions/2026-12-23-soir/`](versions/2026-12-23-soir/etat.md).

| Constat | Changement OpenSpec | Statut | Écart constaté à l'analyse |
|---|---|---|---|
| AUD-DEP-22 | `tenir-la-regle-d-ecriture-du-cache-maven` | Implémenté et archivé | La release n'exige que les runs de `windows-installer.yml` et de `windows-in-place-upgrade.yml` sur son commit, pas celui de `Verify` : elle écrit l'entrée du cache si `Verify` ne l'a pas enregistrée. |
| AUD-TST-25 | `fixer-le-perimetre-des-liens-courants` | Implémenté et archivé | Aucun : les quatre mutants survivaient à l'ancien auto-test. |
| AUD-QUA-31 | `dire-ce-que-valent-les-tableaux-de-sprint` | Implémenté et archivé | Aucun. |
| AUD-QUA-32 | `citer-les-preuves-de-dossier-par-membre` | Implémenté et archivé | 99 citations de ligne dans 17 dossiers ; sept désignaient un autre code que celui de la phrase, et cinq affirmations étaient fausses. Leur liste est dans le design archivé. |

**ADR.** Aucun.

**Décisions du propriétaire** (2026-12-24). AUD-DEP-22 : `release-windows.yml` reste une exception nommée, aucun workflow modifié. AUD-QUA-31 : les tableaux restent versionnés et sont expliqués par [`sprints/README.md`](../../sprints/README.md). AUD-QUA-32 : les citations de ligne sont interdites dans les dossiers de capacité.

**Preuves obtenues sur le poste (Windows).** Chaque règle a son test rouge avant la correction ; pour AUD-TST-25, le rouge est le mutant. Le retrait de l'appel de chaque règle nouvelle fait échouer son auto-test. `run_gates.py --fast` : 33 gates sur 33.

**Limites.**

- Le contrôle du cache ne lit pas le contenu d'une action locale, ni un cache enregistré par une autre action.
- Une zone de `docs/` créée plus tard n'a pas son cas dans l'auto-test des liens tant qu'il n'est pas ajouté.
- Hors Java, Kotlin, Python et JavaScript, le membre cité par un dossier est cherché comme mot entier. Aucun gate ne dit qu'une preuve prouve sa phrase.

## Sprint 22 — Refus nommés et version des documents sémantiques (fusionné le 2026-12-24 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `nommer-les-refus-et-versionner-les-documents-semantiques` | aucun cité | Fusionné (PR #939), archivé |

Les reprises de textes et de banc de la campagne sont suivies à part (`corriger-les-ports-annonces-et-le-corpus-du-banc`, PR #941, archivé).

## Sprint 24 — Projets et symboles par le MCP (fusionné le 2026-12-26 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `lister-les-projets-par-le-mcp`, `decrire-les-outils-mcp-sans-jalon`, `designer-un-symbole-par-son-nom-qualifie` | aucun | Fusionnés (PR #946), archivés |

## Sprint 25 — Source, fraîcheur et activité Git par le MCP (fusionné le 2026-12-26 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `lire-une-source-indexee-par-le-mcp`, `dire-la-fraicheur-du-snapshot-par-le-mcp`, `rendre-l-activite-git-par-le-mcp` | aucun | Fusionnés (PR #947), archivés |

## Sprint 26 — Diagnostic d'un stockage PostgreSQL indisponible (fusionné le 2026-12-26 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `diagnostiquer-un-stockage-postgresql-indisponible` | aucun | Fusionné (PR #948), archivé |

## Sprint 28 — Impact, règles d'architecture et activité (fusionné le 2026-12-26 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `estimer-l-impact-de-fichiers-modifies`, `verifier-des-regles-d-architecture`, `croiser-activite-git-et-centralite` | aucun | Fusionnés (PR #950), archivés |

Les sprints 27 et 29 n'ont pas de tableau : leurs changements sont passés aux sprints 30 et 32.

## Sprint 30 — Recherche hybride par mots (fusionné le 2026-12-27 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `segmenter-les-identifiants-de-la-recherche-hybride`, `dedupliquer-le-contexte-hybride` | aucun | Fusionnés (PR #951), archivés ; la même pull request porte `rendre-le-code-d-un-symbole-dans-le-contexte-hybride`, archivé |

## Sprint 31 — Lecture sous Windows, adresse Git et index importés (fusionné le 2026-12-27 et archivé)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `accelerer-l-ouverture-confinee-sous-windows` | AUD-PERF-19 | Fusionné (PR #956), archivé ; à fermer par l'auditeur |
| `rendre-seulement-un-remote-reconnu` | AUD-SEC-25 | Fusionné (PR #956), archivé ; à fermer par l'auditeur |
| `reparer-le-corpus-du-banc-et-le-catalogue-genere`, `attribuer-les-modules-d-un-index-importe` | aucun | Fusionnés (PR #956), archivés |

## Sprint 32 — Lecture d'une déclaration entière (écarté le 2026-12-27)

`lire-l-etendue-d-une-declaration` est écarté, avec 0 tâche faite sur 18 : la mesure a dépassé le seuil fixé (avec l'index sémantique, les noms de types se retrouvaient moins bien, 0,790 contre 0,838). Décision du propriétaire du 2026-12-28 : suspendre, puis reprendre après le nouveau classement des résultats. Le changement reste actif.

## Vérification du 27/12 — constats restants et évolutions (spécifié le 2026-12-28)

Constats de [`versions/2026-12-27/`](versions/2026-12-27/etat.md), preuves relues sur `010973bbd`. Au 2026-12-28, aucun changement n'était implémenté ; la colonne « Statut » est mise à jour au 2026-12-30. Les numéros de sprint sont ceux de la vérification du 27/12.

### Constats

| Constat | Sprint | Changement OpenSpec | Statut |
|---|---|---|---|
| AUD-SEC-25, AUD-PERF-19 | 31 | aucun | Corrigés par la PR #956, à fermer par l'auditeur |
| AUD-DEP-23 | 33 | `reevaluer-les-derogations-osv`, puis `signaler-une-derogation-osv-avant-son-echeance` | Implémenté et archivé |
| AUD-SEC-27 | 33 | `borner-l-accord-d-une-campagne-fury` | Implémenté et archivé |
| AUD-SEC-28 | 33 | `confirmer-toute-creation-de-tag` | Implémenté et archivé |
| AUD-TST-26, AUD-TST-27, AUD-TST-28 | 33 | `prouver-les-bornes-et-le-masque-des-sorties` | Implémenté et archivé |
| AUD-TST-29 | 33 | `prouver-la-lecture-du-compte-sous-windows` | Implémenté et archivé |
| AUD-TST-30 | 33 | `borner-la-couverture-des-zones-de-decembre` | Implémenté et archivé |
| AUD-TST-31 | 33 | `borner-l-accord-d-une-campagne-fury` (partie FURY), `eprouver-les-secrets-d-etape-et-le-volume-de-test` (reste) | Implémenté et archivé |
| AUD-SEC-24, AUD-SEC-26 | 34 | `borner-la-memoire-des-lectures-d-un-depot-analyse` | Implémenté et archivé |
| AUD-QUA-36 | 34 | `nommer-un-mot-de-passe-postgresql-indisponible` | Implémenté et archivé |
| AUD-PERF-18 | 34 | `alleger-le-parcours-d-impact` | Implémenté et archivé ; réduit le coût, sans plafond de symboles |
| AUD-DOC-02 | 35 | `decrire-le-choix-exclusif-du-backend-mcp` | Implémenté et archivé |
| AUD-DOC-03, AUD-DOC-04, AUD-DOC-05 | 35 | `reconcilier-l-etat-du-projet-et-le-registre-des-risques` | Implémenté et archivé |
| AUD-DOC-06 | 35 | `controler-la-version-de-java-des-pages-de-prerequis` | Implémenté et archivé |
| AUD-DOC-07 | 35 | `presenter-la-derniere-release-dans-les-pages-d-accueil` | Implémenté et archivé |
| AUD-DOC-12 | 35 | `annoncer-les-commandes-livrees-depuis-la-derniere-release` | Implémenté et archivé ; à livrer avec la 1.4.0 |
| AUD-DOC-13 | 35 | `documenter-les-reglages-de-configuration` | Implémenté et archivé |
| AUD-DOC-14 | 35 | `presenter-la-derniere-release-dans-les-pages-d-accueil` (date), `reconcilier-l-etat-du-projet-et-le-registre-des-risques` (plan) | Implémenté et archivé |
| AUD-DOC-01 | 36 | `relire-arc42-contre-le-code` | Implémenté et archivé ; Moyenne |
| AUD-DOC-08, AUD-DOC-09 | 36 | `aligner-la-reference-publique-sur-le-catalogue` | Implémenté et archivé |
| AUD-DOC-10, AUD-DOC-15 | 36 | `citer-les-adr-en-vigueur-dans-l-architecture` | Implémenté et archivé |
| AUD-DOC-11 | 36 | `prouver-les-scenarios-qualite` | Implémenté et archivé |
| AUD-DOC-16 | 36 | `borner-l-accord-d-une-campagne-fury` | Implémenté et archivé |
| AUD-TST-06 (réserve) | – | `stabiliser-les-mesures-de-tas` | Implémenté et archivé |

### Évolutions de la feuille de route

| Sujet | Changement OpenSpec |
|---|---|
| Étape 7, stockage et frontières | `eprouver-le-jar-distribue-dans-un-hote-java`, `garder-les-frontieres-des-e-s-et-de-jgit`, puis `clore-le-chantier-stockage-et-frontieres` |
| Étape 8, explorateur | `mesurer-l-explorateur-sur-un-index-reel-et-sous-linux`, `qualifier-le-service-docker-de-l-explorateur` |
| Étape 9, déclaration entière | `lire-l-etendue-d-une-declaration`, suspendu jusqu'à `classer-les-resultats-hybrides-par-rang`, puis remesuré |
| Étape 10, Git SHA-256 | `refuser-un-depot-git-au-format-sha-256` |
| Recherche et contexte | `mesurer-la-pertinence-sur-un-corpus-annote`, puis `classer-les-resultats-hybrides-par-rang`, `compacter-le-contexte-hybride`, `chercher-dans-la-documentation-et-la-configuration` |
| Idées de fonctionnalités | `comparer-deux-snapshots-d-un-projet`, `rendre-la-sante-d-un-depot`, `choisir-les-outils-exposes-par-le-mcp`, `actualiser-l-index-quand-les-fichiers-changent` (commence par une mesure) |
| IDE ouvert | `documenter-minos-a-cote-du-mcp-d-intellij` ; le pont lui-même est retiré |
| Preuves et études | `conserver-la-preuve-d-installation-hors-ligne`, `etudier-un-quota-disque-par-job-sous-linux` |
| Recherche approchée des vecteurs (DT-06) | aucun : p95 de 103 ms pour un seuil de 2 500 ms, besoin non démontré |

### Ordre conseillé

1. `reevaluer-les-derogations-osv`, puis `signaler-une-derogation-osv-avant-son-echeance`.
2. `borner-l-accord-d-une-campagne-fury`, puis `confirmer-toute-creation-de-tag` ; en parallèle, les bornes et les preuves de tests. `borner-la-couverture-des-zones-de-decembre` suit les deux autres changements de tests.
3. `presenter-la-derniere-release-dans-les-pages-d-accueil` avant le reste de la documentation utilisateur ; `relire-arc42-contre-le-code` avant les trois autres changements d'architecture.
4. Étapes 7, 8 et 10. `clore-le-chantier-stockage-et-frontieres` passe en dernier de l'étape 7.
5. `mesurer-la-pertinence-sur-un-corpus-annote`, `classer-les-resultats-hybrides-par-rang`, puis l'étape 9.
6. Idées de fonctionnalités. `choisir-les-outils-exposes-par-le-mcp` suit tout changement qui touche le catalogue MCP.

### Décisions du propriétaire (2026-12-28)

| Sujet | Décision |
|---|---|
| Étape 9 | Suspendre, reprendre après le nouveau classement |
| Git SHA-256 | Refus clair maintenant |
| Quota disque | Étude courte sous Linux ; SEC-0070 inchangé |
| Pont avec l'IDE ouvert | Retiré ; usage des deux serveurs MCP côte à côte documenté |
| Mise à jour automatique de l'index | Mesurer, puis décider |
| Comparaison d'états | Les trois snapshots déjà gardés |
| Corpus de pertinence | 80 à 100 requêtes, MINOS et fixtures, relues par le propriétaire |
| Classement par défaut | Aucune catégorie de requêtes dégradée |
| Dérogation undertow-core | Nouvelle échéance au 2027-04-15 |
| R-23 et R-24 | À clore, avec la limite écrite pour R-24 |
| Documentation et configuration | Liste fermée de formats, sans fichier ignoré ni nom de secret |
| Vue compacte | Au moins 20 % de tokens en moins, au plus 2 points de rappel perdus |

### Limites

- Aucun test ni mutation n'a été joué pour cette spécification : les rouges et les verts annoncés dans les tâches restent à obtenir.
- L'échec du pilote PostgreSQL dans un hôte Java isolé a été reproduit sur un JAR du 10/11, pas sur celui de `010973bbd`.
- Lu, non reproduit et hors périmètre : un fichier de mot de passe PostgreSQL invalide semble bloquer aussi le stockage local (`StorageBackendConfiguration.java:74-81`).

## Sprint 33 — Bornes et preuves de tests (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `prouver-les-bornes-et-le-masque-des-sorties` | AUD-TST-26, AUD-TST-27, AUD-TST-28 | Implémenté et archivé |
| `prouver-la-lecture-du-compte-sous-windows` | AUD-TST-29 | Implémenté et archivé |
| `eprouver-les-secrets-d-etape-et-le-volume-de-test` | AUD-TST-31 (avec le sprint 39) | Implémenté et archivé |
| `borner-la-couverture-des-zones-de-decembre` | AUD-TST-30 | Implémenté et archivé ; planchers à lire sur les rapports de la CI |
| `stabiliser-les-mesures-de-tas` | AUD-TST-06 (réserve) | Implémenté et archivé |

## Sprint 34 — Lectures bornées et message d'un secret absent (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `borner-la-memoire-des-lectures-d-un-depot-analyse` | AUD-SEC-24, AUD-SEC-26 | Implémenté et archivé |
| `nommer-un-mot-de-passe-postgresql-indisponible` | AUD-QUA-36 | Implémenté et archivé |
| `alleger-le-parcours-d-impact` | AUD-PERF-18 | Implémenté et archivé ; coût réduit, sans plafond de symboles |

`borner-la-lecture-d-un-depot-git`, suite de la campagne sans constat d'audit ni tableau, est implémenté et archivé.

## Sprint 35 — Documentation utilisateur et projet (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `presenter-la-derniere-release-dans-les-pages-d-accueil` | AUD-DOC-07, AUD-DOC-14 (pages d'accueil) | Implémenté et archivé |
| `controler-la-version-de-java-des-pages-de-prerequis` | AUD-DOC-06 | Implémenté et archivé |
| `decrire-le-choix-exclusif-du-backend-mcp` | AUD-DOC-02 | Implémenté et archivé |
| `documenter-les-reglages-de-configuration` | AUD-DOC-13 | Implémenté et archivé ; limite acceptée : le script prouve la présence d'un réglage, pas l'exactitude de son défaut |
| `documenter-minos-a-cote-du-mcp-d-intellij` | aucun | Implémenté et archivé |

Preuves reportées depuis les designs :

- AUD-DOC-02 : `docs/user/mcp.md`, `docs/user/README.md`, `docs/user/production-installation.md`.
- AUD-DOC-06 : règle 16 de `scripts/quality/check-toolchain-baseline.py` et `JavaMentionTest`.
- AUD-DOC-07 et la date d'AUD-DOC-14 : règles de dernière release et de dates de `scripts/docs/check-current-docs.py`.
- AUD-DOC-13 : `docs/user/configuration.md` et `scripts/docs/product-facts.py`.

`debloquer-la-page-des-clients-ia`, suite de la campagne sans constat d'audit ni tableau, est implémenté et archivé ; non essayé dans un installateur lancé.

## Sprint 36 — Architecture et référence publique (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `relire-arc42-contre-le-code` | AUD-DOC-01 | Implémenté et archivé |
| `aligner-la-reference-publique-sur-le-catalogue` | AUD-DOC-08, AUD-DOC-09 | Implémenté et archivé ; limites acceptées : la syntaxe du guide se relit contre l'aide, un nombre en toutes lettres n'est pas lu |
| `prouver-les-scenarios-qualite` | AUD-DOC-11 | Implémenté et archivé |

## Sprint 37 — Stockage, Git SHA-256 et quota disque (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `eprouver-le-jar-distribue-dans-un-hote-java` | aucun | Implémenté et archivé |
| `garder-les-frontieres-des-e-s-et-de-jgit` | aucun | Implémenté et archivé |
| `refuser-un-depot-git-au-format-sha-256` | aucun | Implémenté et archivé |
| `etudier-un-quota-disque-par-job-sous-linux` | aucun | Étude partielle, sous WSL2 seulement, archivée ; DT-13 close sans essai le 2026-12-30 (décision du propriétaire) |

## Sprint 38 — Évolutions de la feuille de route (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `chercher-dans-la-documentation-et-la-configuration` | aucun | Implémenté et archivé ; pertinence non mesurée |
| `comparer-deux-snapshots-d-un-projet` | aucun | Implémenté et archivé ; éprouvé en TypeScript et Java |
| `rendre-la-sante-d-un-depot` | aucun | Implémenté et archivé |
| `choisir-les-outils-exposes-par-le-mcp` | aucun | Implémenté et archivé ; mesure U6-03 `NOT_RUN` |
| `actualiser-l-index-quand-les-fichiers-changent` | aucun | Mesure publiée et archivée, règle non tenue : aucun code produit |

## Sprint 39 — Dispositif, preuves manquantes et clôtures (implémenté et archivé, pull request de la campagne, numéro à compléter après la fusion)

| Changement OpenSpec | Constat | Résultat |
|---|---|---|
| `reevaluer-les-derogations-osv` | AUD-DEP-23 | Implémenté et archivé |
| `signaler-une-derogation-osv-avant-son-echeance` | AUD-DEP-23 | Implémenté et archivé |
| `borner-l-accord-d-une-campagne-fury` | AUD-SEC-27, AUD-DOC-16, AUD-TST-31 (partie FURY) | Implémenté et archivé |
| `confirmer-toute-creation-de-tag` | AUD-SEC-28 | Implémenté et archivé |
| `citer-les-adr-en-vigueur-dans-l-architecture` | AUD-DOC-10, AUD-DOC-15 | Implémenté et archivé |
| `conserver-la-preuve-d-installation-hors-ligne` | aucun | Implémenté et archivé ; essai hors ligne à faire par le propriétaire |
| `mesurer-l-explorateur-sur-un-index-reel-et-sous-linux` | aucun | Implémenté et archivé ; relevés complets à faire par le propriétaire |
| `qualifier-le-service-docker-de-l-explorateur` | aucun | Implémenté et archivé ; service non qualifié |
| `annoncer-les-commandes-livrees-depuis-la-derniere-release` | AUD-DOC-12 | Implémenté et archivé ; reste la première pull request de release réelle |
| `clore-le-chantier-stockage-et-frontieres` | aucun | Implémenté et archivé ; SH-09, SH-10 et SH-12 restent à relever |
| `reconcilier-l-etat-du-projet-et-le-registre-des-risques` | AUD-DOC-03, AUD-DOC-04, AUD-DOC-05, AUD-DOC-14 (plan) | Implémenté et archivé |

Reste au propriétaire : essai d'installation hors ligne, relevés complets de l'explorateur, qualification du service Docker de l'explorateur et parcours dans un navigateur. Reportés à une campagne suivante : `mesurer-la-pertinence-sur-un-corpus-annote`, `classer-les-resultats-hybrides-par-rang` et `compacter-le-contexte-hybride`.

## Recouvrements entre changements

- **Exigences `MODIFIED`** (six, chacune modifiée par un seul changement) :
  - `persistance-snapshots` › « Un snapshot de la taille de ce dépôt est admis au cache de vues » (`compter-toute-vue-admise-…`) ;
  - `frontieres-de-modules` › « Les accesseurs de MinosApplication typés moteur sont tenus par un cliquet » (`injecter-…`) ;
  - `frontieres-de-modules` › « Les surfaces n'assemblent pas le cycle d'indexation » et « Les types du moteur nommés par une surface le sont par liste fermée » (`reclasser-…`) ;
  - `frontieres-de-modules` › « Les types du moteur utilisés par le bytecode d'une surface le sont par liste fermée » (`donner-une-source-unique-…`, à archiver après `reclasser-…`) ;
  - `frontieres-de-modules` › « Les adaptateurs de stockage forment un seul module » (`aligner-la-prose-…`).
  Toutes les autres exigences sont `ADDED`, sans titre en double.
- **`app.js`** : `executer-le-front-…`, puis `rendre-le-survol-…`, puis `trancher-la-langue-…`.
- **`ExplorerSession` / `ExplorerServer`** : `fiabiliser-la-surface-…` avant `centraliser-la-politique-…`.
- **`IndexingRunExecutor.java`** : `reduire-les-lectures-de-la-voie-wsl` avant `decouper-l-executeur-…`.
- **`WslLinuxWorker`** : `tracer-les-echecs-internes-…` et `reduire-les-lectures-…` (rebase du second fusionné).
- **`check-jacoco.py`** : `borner-la-couverture-…` avant `relever-les-planchers-…`.
- **`ProviderProcessEnvironment`** : `refuser-un-nom-de-secret-…` avant `relever-les-planchers-…`.
- **`check-workflow-pins.py` et `release-promotion-gate.yml`** : `solder-les-restes-…`, `separer-le-jeton-…`, puis `borner-la-qualification-docker-…`.
- **Tables du garde de frontières** : `cabler-…`, `injecter-…`, `porter-…`, `centraliser-…` et `reclasser-…` avant `donner-une-source-unique-…`.
- **Migration PostgreSQL** : une seule, numéro 6 (`retirer-le-comptage-par-page-…`).

## ADR à écrire

Aucun numéro n'est réservé : chaque ADR prend le prochain numéro libre de `docs/architecture/adr/README.md` au moment de son écriture.

| Domaine | Sujet | Changement qui le planifie |
|---|---|---|
| SEC | Filtres Git à la matérialisation d'un dépôt distant | `couvrir-le-clone-distant-par-l-ouverture-de-confiance` |
| SEC | Journal de diagnostic privé et opt-in des échecs internes | `tracer-les-echecs-internes-des-surfaces` (écrit : SEC-0084) |
| DATA | ADR consolidé qui remplace DATA-0081 (parts du tas des caches, vue hors cache, zone de travail) | premier changement implémenté du sprint 5 |
| ARCH | Adaptateurs embarqués par l'application et façade réduite | `cabler-…` (`Proposed`), `injecter-…` (`Accepted`) |
| ARCH | Langue des constantes des contrats publics | `trancher-la-langue-du-contrat-de-l-explorateur` |

« Mise en œuvre » à compléter sans réécrire la décision : SEC-0079, GEN-0077, ARCH-0042, ARCH-0057, ARCH-0058, ARCH-0068.

## Décisions du propriétaire

Chaque design donne les options et une recommandation. Au 2026-11-24, toutes sont tranchées selon la recommandation jusqu'au sprint 9, sauf le retrait de `compositionRoot()` et des 15 accesseurs (sprint 7), repris par le sprint 10 ; celles du sprint 10 sont retenues selon la recommandation le 2026-11-24 ; celles du sprint 11 sont retenues selon la recommandation le 2026-11-25, D5 d'`injecter-les-ports-des-operations-locales` (trace dans ARCH-0087) est retenue selon la recommandation le 2026-12-06 :

| Sprint | Décision | Recommandation du design |
|---|---|---|
| 1 | Corriger le rejet du presse-papiers d'`app.js` dans un sprint annoncé sans code applicatif | Oui, dans un groupe de tâches isolé |
| 1 | Garder la mesure existante de la projection à côté du banc | Oui, telle quelle |
| 2 | Filtres Git au clone distant : pilotes de l'utilisateur appliqués, ou aucun pilote exécuté | Aucun pilote exécuté (contenu brut, pointeurs LFS) |
| 2 | Qualification Docker : portée calculée, maintien sur toute PR, ou retrait du ruleset | Portée calculée, après mesure de durée |
| 2 | Toolchains et lanceur scip-java de l'image d'administration | Écrire la raison maintenant, instruire le retrait à part |
| 3 | Une `IllegalArgumentException` interne de l'API Java passe de `INVALID_REQUEST` à `EXECUTION_FAILURE` | Oui, avec note de version |
| 3 | Suffixe de référence sur l'erreur générique du MCP | Oui |
| 4 | Colonne `document_count` et migration de schéma 6 (retour arrière non transparent) | Oui |
| 4 | Classer les voisins sans rétention quand le cache ne peut pas tenir l'index | Oui |
| 5 | Sort d'une vue admise au-dessus du plafond du cache | Retenue seule par le store et comptée |
| 5 | Parts du tas par cache, marge de décodage comprise | À fixer après la mesure |
| 5 | Refus explicite d'un index vectoriel plus lourd que sa part du tas | Oui |
| 5 | Variable de taille de la zone de travail reprise par les scripts, ou taille fixe | Reprise par les scripts |
| 6 | Plugin IntelliJ : pas de fixture de plateforme, ou `BasePlatformTestCase` | Pas de fixture |
| 6 | Voie WSL : vérifier les octets écrits plutôt que relire le disque (deux relectures) | Oui, pendant la copie |
| 6 | Classe de la frontière des providers qui n'atteint pas 0,50 sur un système | Ranger le code propre à un système dans un scope dédié |
| 7 | Emplacement des 17 classes d'adaptateur | En place, sous deux tables du garde |
| 7 | Retrait du public de `compositionRoot()` et des 15 accesseurs | Retrait en une version, documenté |
| 8 | Requalifier `minos-nexus` ou l'absorber | Requalifier |
| 8 | Langue du contrat de l'explorateur | Anglais pour toute constante nouvelle, valeurs françaises de v1 figées |
| 9 | Retrait silencieux de l'entrée de `FileProgramGraphProvider` (aucune API du JDK) | Résidu accepté, écrit dans ARCH-0087 |
| 9 | Table de symboles de l'explorateur : lectures de la vue, ou table attachée à la vue | Lectures de la vue, sans table |
| 10 | AUD-SEC-11 : racine du clone refusée dans `visitFileFailed` et `postVisitDirectory`, message sans chemin | Oui, comparaison `equals` à la racine, comme `ProviderWriteQuotaSupervisor` (décision du propriétaire du 2026-11-24) |
| 10 | AUD-TST-13 : liste des règles attendues | Toutes les `check_*` des modules du garde, cliquet des exceptions vide ; auto-test propre de `gate_runner.py` (décision du propriétaire du 2026-11-24) |
| 10 | AUD-ARC-12 : gate contre la récidive de prose | Aucun gate nouveau, commande de la spécification rejouée à la clôture (décision du propriétaire du 2026-11-24) |
| 10 | AUD-PERF-15 : mesurer d'abord ou corriger d'emblée | Mesurer d'abord, corriger au-delà de 250 ms en médiane par un index par fichier déjà trié dans la vue (décision du propriétaire du 2026-11-24) |
| 10 | AUD-DEP-05 : job d'analyse séparé, `workflow_run` ou exception écrite | Job séparé sans code de la PR, scanner autonome épinglé (décision du propriétaire du 2026-11-24) |
| 10 | AUD-ARC-02 : retrait en une version, dépréciation ou report écrit | Retrait en une version, accès de test par un `test-jar`, ARCH-0087 `Accepted` (décision du propriétaire du 2026-11-24) |
| 11 | AUD-ARC-13 : contrat sur les seuls retours, A11 étendu aux paramètres, ou méthode package-private | Méthode package-private relayée (`decoratedProjectIndexing`), puis A11 sur les paramètres en cliquet à zéro ; `Builder` et services hors règle (retenue le 2026-11-25) |
| 11 | AUD-SEC-12 : contrôle par le garde ou par l'IT | Les deux (retenue le 2026-11-25) |
| 11 | AUD-ARC-14 : injection, cliquet de nombre ou dette écrite ; lecture d'ARCH-0087 § 2.2 | `Dependencies` injectées, constructeurs publics conservés, règle ArchUnit sur les lecteurs des ports, 5 accesseurs sans lecteur retirés ; retenue le 2026-11-25 ; trace dans ARCH-0087 (D5) : option a, retenue le 2026-12-06 |
| 11 | AUD-QUA-08 : documenter l'absence de remplaçant ou exposer une rétention à la demande | Documenter (retenue le 2026-11-25) |
| 11 | AUD-ARC-16 : statu quo, auto-test léger sur le dépôt réel, ou plus aucune liste | Auto-test léger dans `test_check_module_boundaries_documents.py`, sans gate ni étape CI (retenue le 2026-11-25) |
| 11 | AUD-TST-14 : dériver les modules ou contrôler une liste | Dériver par glob, fail-closed sur un glob vide (retenue le 2026-11-25) |
| 11 | AUD-DEP-09 : gate hôte ; somme du `gradle-wrapper.jar` | `check-toolchain-baseline.py`, `only-script` exigé, pas de somme pour le jar (validé par `setup-gradle`) ; ligne de mise en œuvre dans GEN-0077 (retenue le 2026-11-25) |
| 11 | AUD-DEP-10 : test Java ou gate Python ; `fetch-verified.sh` | Règle de `check-tools-manifest.py` sur les `ARG` d'empreinte du catalogue ; `fetch-verified.sh` écarté (retenue le 2026-11-25) |
| 11 | AUD-DEP-11 et AUD-DEP-12 : gate `i/lf` ; versions de Maven écrites | Règle générale `eol=` → `i/lf` dans `check-posix-script-eol.py` ; plus de numéro de correctif dans les documents, règle sur une liste fermée ; instantané apt par le skill seul (retenue le 2026-11-25) |

## Tâches manuelles

- **Mesures de référence** : banc complet deux fois sur la machine de référence avec PostgreSQL, avant la première PR du sprint 4 ; mesures avant et après des sprints 4 et 5 ; durée de la qualification Docker ; `sonar:sonar` lancé seul sur une PR d'essai.
- **CI et GitHub** : lecture des rapports JaCoCo des deux jobs `Verify` ; type du jeton SonarCloud ; `verify-ruleset.py` contre GitHub ; secrets Dependabot Docker Hub ; `code-audit.yml` pour `minos-storage`, `minos-explorer` et le plugin.
- **Poste** : remise à niveau du clone et des worktrees après l'attribut `eol=lf` ; échec réel du worker sur une distribution WSL préparée ; rotation des journaux sous Docker ; parcours de la carte dans un navigateur.
- **Sprint 11** : application du skill `minos-dependency-update` à la prochaine PR Dependabot d'image Temurin ou de wrapper Maven (AUD-DEP-11).
- **Sprint 14** : montée du `ref` d'Archgate à chacune de ses publications.

## Restes de la spécification

- `docker/.env.example` est cité par une tâche de `dimensionner-la-zone-de-travail-…` sans avoir été lu (lecture refusée sur le poste).
- La lecture du type `test-jar` par le garde de frontières est planifiée par `injecter-…` ; son état au HEAD n'a pas été tranché entre rédacteur et vérificateur.
- L'affectation des 14 méthodes sans phase d'`IndexingRunExecutor` et les noms des trois tables ajoutées au garde par le sprint 7 sont des propositions, à arrêter à l'implémentation.
