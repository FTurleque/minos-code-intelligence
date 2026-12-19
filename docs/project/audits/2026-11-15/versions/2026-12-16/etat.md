# État de l'audit au 16 décembre 2026

Vérification de l'audit du 15/11 sur `origin/main` au commit `a7b430d2` (PR #904), 15 commits depuis la vérification du 15/12 (`40c0128d`) : versions datées de l'audit (PR #900, vérification du 15/12), sprint 18 qui traite les cinq constats ouverts le 15/12 par quatre changements (PR #903, archivés par la PR #904, spécifiés par la PR #902), gel des dossiers datés d'audit par le garde de chemins et règle OpenSpec alignée (PR #899), relecture par modèle limitée à l'agent principal (PR #901). Le suivi du mainteneur ([`SUIVI.md`](../../SUIVI.md)) a été confronté au code par trois vérificateurs indépendants : tests Java et gate de plateforme, garde-fous d'agent et auto-tests, outillage et documentation. Gates rejoués dans une copie versionnée : `run_gates.py --fast` 33 sur 33. Build Maven complet (`mvnw.cmd -B -ntp -fae verify`, JDK 21.0.13, Windows) sur l'arbre `a7b430d2` : **BUILD SUCCESS** en 52 min, 15 modules sur 15, 5 075 tests (trois de plus qu'au 15/12, ceux de `requireSupport`, comme le dit le suivi), 0 échec, 0 erreur, 381 sautés. **Non rejoués ce jour** : CI sur GitHub et numéros de PR, démon Docker, PostgreSQL, réseau (chargement réel des plugins épinglés), `openspec validate` (outil absent), session réelle de Claude Code et parseur PowerShell (pwsh absent).

## Bilan

| Statut | 15/12 | 16/12 |
|---|---:|---:|
| Fermé | 30 | 31 |
| Fermé avec réserve | 65 | 69 |
| Partiel | 0 | 0 |
| Ouvert | 5 | 4 |
| Info | 11 | 11 |

Sur 104 constats à traiter : **100 fermés** (31 sans réserve), 0 partiel et 4 ouverts. **4 restent à traiter**, tous Faibles et tous nouveaux ce jour. Les cinq constats du sprint 18 sont confirmés fermés : AUD-TST-21 sans réserve, AUD-QUA-25, AUD-QUA-26, AUD-TST-20 et AUD-SEC-20 avec réserve. La relecture du code nouveau fait apparaître 4 défauts courts, rangés dans un sprint 19. Les 11 constats Info tiennent tous.

## Notes par axe

Même barème, calculé sur les constats non fermés. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des 69 fermetures « avec réserve » ne sont pas comptées, et la performance n'est mesurée qu'en mémoire.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 12 / 13 | 1 faible |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 22 / 23 | 1 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 18 / 20 | 2 faible |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 14 / 14 | rien |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 15 / 15 | rien |

## Confirmé par rejeu

- `run_gates.py --fast` 33 sur 33 sur une copie versionnée ; `check-current-docs.py`, `check-capability-dossiers.py` (23 dossiers pour 23 specs) et `check-archived-change-links.py` rc=0 ; 59 fichiers `.md` modifiés, aucun lien cassé ni ancre manquante. Non rejoué : `openspec validate --all --strict` (outil absent ici).
- **AUD-TST-21** : les mutants G03, G04, G06, G13 de `guard_bash.py`, M04, M08, M09, M22, M23 de `check-agent-memory.py` et J1, J2 de `check-jacoco.py` sont tous tués par les nouveaux auto-tests, et restent tous verts quand on remet les auto-tests du 15/12 : rouge avant vert prouvé. M06 est équivalent (`HEADER.match` ancre déjà au début) ; la variante `search` sans `\A` est tuée. Fermé sans réserve.
- **AUD-TST-20** : plus aucune sonde dans `minos-*/src/test` ; 63 fichiers passent par `TestSymbolicLinks` (20 au 15/12) et les lignes `assume*`/`abort` passent de 102 à 52 ; les six formes de la preuve et la sonde suivie d'`assumeTrue` sont refusées par le gate (rc=1). Nombre d'assertions et de tests identique avant et après dans les 46 fichiers modifiés ; le `test-jar` de l'aide est ajouté en portée test dans les deux `pom.xml`.
- **AUD-QUA-25** : `STATUS.md:291` redit « Docker 29.9.3 » ; `code-audit.md:184` et le skill `minos-dependency-update` renvoient au fichier du wrapper ; la règle 2 lit « Gradle X.Y.Z » dans les six documents de la liste fermée (`check-toolchain-baseline.py:732-754`), et « Gradle 9.9.3 » remis à `STATUS.md:320` donne rc=1 ; 124 tests d'auto-test, 8 mutants sur 9 tués. **AUD-QUA-26** : `persistance-snapshots.md:324` cite `RemoteIndexLeaseTest` et les quatre tests de bail réécrits, méthodes existantes.
- **AUD-SEC-20** : version 2.4.1 écrite exactement dans `.claude/rules/openspec.md:8` et `supply-chain.md:342` ; c'est la version `latest` sur npm et les cinq empreintes du schéma amont, recalculées sur le paquet, sont identiques au tableau ; la règle 6 de `check-agent-plugins.py`, branchée dans `pr-ci.yml:235`, échoue sur six versions modifiées ; `session_start.py:30-48` signale un poste à une autre version sans rien bloquer.
- **Non-régression** : les 32 constats dont un fichier a changé tiennent. Réserves levées en partie : la (b) d'AUD-SEC-19 (mutants G03 à G13), celle d'AUD-QUA-23 (mutants du gate de mémoire), J1/J2 d'AUD-TST-19, la partie « CLI 2.2.x » d'AUD-SEC-17. AUD-TST-04 et AUD-TST-06 : la forme sur deux lignes reste refusée, aucun délai fixe ajouté.

## Désaccords avec le suivi

- **Statuts** : le mainteneur a laissé cette fois la clôture des cinq constats à l'auditeur (`SUIVI.md`, « État au 2026-12-16 ») ; la vérification en ferme un sans réserve (AUD-TST-21) et quatre avec réserve.
- **Index des audits** : `audits/README.md:9` dit encore « sprints 1 à 17 » alors que le sprint 18 est fusionné et archivé ; corrigé ici. La section « Sprint 18 » du suivi n'a pas de paragraphe des restes.
- **Écarts déclarés par le suivi** : ceux d'AUD-QUA-25 (forme de `code-audit.md`, skill hors liste) et d'AUD-QUA-26 (case 2.3 fausse à l'archivage, archive non réécrite) sont confirmés ; M06 est bien équivalent. Le nombre de sites d'AUD-TST-20 (52 dans 37 fichiers) est cohérent avec le recomptage.
- **Gel des versions datées (PR #899)** : la règle écrite (`documentation.md:105-107`, `ai-configuration.md:35`) dit qu'un dossier daté ne se modifie plus, mais le garde ne juge que l'existence du fichier : un fichier nouveau dans un dossier daté existant passe sans confirmation (AUD-SEC-21).
- **Dossiers de capacités datés** : les quatre dossiers modifiés le 16/12 gardent un en-tête antérieur et un en-tête remplacé par une valeur fausse laisse le gate vert (réserve d'AUD-ARC-16, aggravée).
- **Relevés datés** : un relevé « Gradle 9.9.3 le … » écrit dans STATUS est maintenant refusé par la règle 2, alors que `quality-gates.md:158` dit que les relevés datés ne sont pas contrôlés (réserve d'AUD-QUA-25).

## Constats qui ont changé de statut depuis le 15/12

Statut du 15/12 : celui de l'auditeur, identique au dépôt (le mainteneur a laissé la clôture à l'auditeur).

| ID | Sév. | 15/12 | 16/12 | PR | Réserve |
|---|---|---|---|---|---|
| AUD-QUA-25 | Faible | Ouvert | Fermé avec réserve | PR #903 (tenir-exacts-gradle-et-la-trace-du-bail-distant), archivé le 2026-12-16 (PR #904) | Restent verts (rc=0 rejoué) : la forme d'origine de code-audit.md « wrapper Gradle (9.6.1 à l'origine, 9.9.3 aujourd'hui) », « Gradle : 9.9.3 », « Gradle (9.9.3) », « Gradle wrapper 9.9.3 », cellule « \| Gradle \| 9.9.3 \| » — limites écrites (docstring :14-16, quality-gates.md:158, GEN-0077:101) ; « Gradle 9.9.3 » réinjecté dans le skill minos-dependency-update, dans GEN-0077, README.md ou quality-gates.md (hors liste fermée, non déclaré pour le skill, que le constat visait). Mutant survivant : `\bgradle` → `gradle` (ne diffère que pour « xgradle 9.9.3 », quasi équivalent). Comme pour Temurin (réserve AUD-QUA-16), un relevé daté « qualifié sous Gradle 9.9.3 le 2026-11-13 » écrit dans STATUS fait échouer le gate (rc=1) : aucune échappatoire autre que la reformulation, alors que quality-gates.md:158 dit « les relevés datés ne sont pas contrôlés ». code-audit.md:184 a perdu la date d'introduction du wrapper (« Depuis le 8 octobre 2026 (H09) »), sans incidence. |
| AUD-QUA-26 | Faible | Ouvert | Fermé avec réserve | PR #903 (tenir-exacts-gradle-et-la-trace-du-bail-distant), archivé le 2026-12-16 (PR #904) | Aucun gate ne tient l'exigence : retirer RemoteIndexLeaseTest de la ligne :324 laisse check-capability-dossiers à rc=0 (rejoué), et passer la ligne à « couverte » aussi. La vérification `chemin#méthode` n'est qu'une recherche de sous-chaîne : `RemoteIndexLeaseTest.java#same` ou `#Test` passe (rc=0) — voir nouveau constat. L'en-tête persistance-snapshots.md:4 reste « Relevé au commit 64d131e4 (2026-11-04) » malgré la ligne du 16/12 (réserve AUD-ARC-16). La case 2.3 fausse de l'archive 2026-12-14 n'est pas réécrite (choix déclaré). |
| AUD-TST-20 | Faible | Ouvert | Fermé avec réserve | PR #903 (sauter-un-test-sans-lien-seulement-sous-windows), archivé le 2026-12-16 (PR #904) | Le gate reste contournable par des formes non écrites dans ses limites (docstring :36-39, dossier :106) ; voir le constat nouveau : saut décidé par la présence du lien via assumeTrue(Files.isSymbolicLink(a)) ou assumeTrue(Files.exists(a, NOFOLLOW_LINKS)) après un catch vide, abort(...) ou throw TestAbortedException hors catch sur un drapeau du catch, négation `== false`, `else { return; }`, @EnabledIf sur une sonde. Aucune de ces formes n'est présente au HEAD. La voie « saut sous Windows » n'est prouvée que par le nom de système injecté (design.md:144-145) ; les 5075 tests et 173/382 sautés de la CI de la PR #903 sont une affirmation du design, non rejouée ici (pas de Maven). |
| AUD-TST-21 | Faible | Ouvert | Fermé | PR #903 (tenir-par-auto-test-les-regles-des-gardes), archivé le 2026-12-16 (PR #904) | PowerShell n'est pas exécuté réellement (pwsh absent, 2 tests sautés) ; Windows non mesuré ici (le suivi affirme les mutants tués sur le poste, SUIVI.md:465). |
| AUD-SEC-20 | Faible | Ouvert | Fermé avec réserve | PR #903 (fixer-la-version-de-la-cli-openspec), archivé le 2026-12-16 (PR #904) | (1) Le dépôt fixe la version, pas le texte des skills ni la version réellement installée : le hook ne fait que signaler (limite déclarée, supply-chain.md:353, check-agent-plugins.py:29-31). (2) Le gate ne lit que `` `openspec` X.Y.Z `` dans la règle et `@fission-ai/openspec@X` dans la section : « openspec 2.2.x » sans accents graves dans la règle, ou une commande d'installation sans version ajoutée dans la section, laissent le gate à rc=0. (3) Quatre mutants de la règle 6 et du hook survivent à leurs auto-tests (voir constat nouveau). (4) Non mesuré : l'affirmation du suivi qu'un skill versionné serait masqué par un skill personnel (SUIVI.md:448), et le comportement réel sur un poste Windows (shutil.which sur `openspec.cmd`). |

## Constats nouveaux (sprint 19) : 4

Identifiants vérifiés libres dans le dépôt.

**AUD-SEC-21** (Faible, Sécurité) — Le gel des versions datées d'un audit (guard_paths.py) laisse ajouter sans confirmation un fichier ou un sous-dossier dans un dossier daté existant, alors que la documentation ne libère que la création d'un nouveau dossier

- Preuve : .claude/hooks/guard_paths.py:64 (CREATED_FREELY couvre tout `docs/project/audits/<x>/versions/`) et :103 (`not (tree / relative).exists()` porte sur le FICHIER, pas sur le dossier daté). Rejoué au hook par événement JSON sur copie de a7b430d2 : `versions/2026-12-15/etat.md` (existant) -> ask ; `versions/2026-12-15/nouveau.md` et `versions/2026-12-15/sous/nouveau.md` -> aucune décision (passe), alors que .claude/rules/documentation.md:105-107 dit « un dossier daté ne se modifie plus » et ai-configuration.md:35 « un nouveau dossier se crée sans confirmation ». test_claude_hooks_worktree.py:131-136 ne teste que la réécriture d'un fichier existant. Effet de bord : `docs/project/audits/archive/versions/x.md` (nouveau) passait en ask avant #899 et passe maintenant (chemin théorique, aucun `archive/versions/` au HEAD ; un audit archivé `archive/<date>/versions/` reste en ask). Le `..` est normalisé par _common.locate (:57) : `versions/nouveau/../2026-12-15/etat.md` -> ask. Recoupé par un second vérificateur : .claude/hooks/guard_paths.py:64 CREATED_FREELY `^(docs/architecture/adr/|docs/project/audits/[^/]+/versions/)` et :102-103 `if CREATED_FREELY.match(relative) and not (tree / relative).exists(): continue` : le test porte sur le fichier, pas sur le dossier daté. Rejoué (événement Write) : `versions/2026-12-15/ajout.md` (dossier existant) → aucune décision (passe) ; `versions/2026-12-15/etat.md` → ask ; `versions/2026-12-16/etat.md` → passe. docs/developer/ai-configuration.md:35 « un nouveau dossier se crée sans confirmation » ; .claude/rules/documentation.md:105-107 « un dossier daté ne se modifie plus ».
- Impact : Défense en profondeur seulement (les écritures shell ne sont pas suivies, limite déclarée) : un agent peut compléter en silence l'état figé d'une vérification passée (par ex. ajouter un findings corrigé dans versions/2026-12-15/), ce que la règle et la page annoncent impossible sans confirmation. Pas de sur-refus constaté (README.md de versions/ et fichiers vivants de l'audit passent).
- Action : Juger l'existence du dossier daté et non du fichier : extraire `^docs/project/audits/[^/]+/versions/\d{4}-\d{2}-\d{2}/` et ne laisser passer que si ce dossier n'existe pas ; exclure `archive/` de CREATED_FREELY (`audits/(?!archive/)[^/]+/versions/`) ; ajouter à test_claude_hooks_worktree.py « nouveau fichier dans un dossier daté existant -> ask » et « nouveau fichier sous audits/archive/versions/ -> ask ».

**AUD-QUA-27** (Faible, Qualité) — check-capability-dossiers ne vérifie une preuve `chemin#méthode` que par sous-chaîne : un nom tronqué ou homonyme passe, et la ligne ajoutée au dossier socle-d-execution cite un test porté par trois classes

- Preuve : scripts/docs/check-capability-dossiers.py:131-140 `if member not in read(file)` (docstring :23 « names a member that appears in that file », :132 « a renamed or invented test is not a proof ») ; docs/developer/openspec-detailed-uml.md:86 promet le refus d'« une méthode citée absente de son fichier ». Copie a7b430d2 : persistance-snapshots.md:324 `RemoteIndexLeaseTest.java#same` puis `#Test` → rc=0. socle-d-execution.md:62 (ajout du 16/12) cite `test_check_toolchain_baseline.py#test_a_missing_document_is_refused`, défini trois fois (MavenMentionTest :388, GradleMentionTest :455, TemurinMentionTest :601) : suppression de la méthode de GradleMentionTest → gate rc=0 et auto-test OK. Même ambiguïté dans garde-fous-d-agent.md pour 12 méthodes de test_guard_bash_hook.py définies deux fois. Absent de findings-15.json.
- Impact : La traçabilité exigence → preuve, sur laquelle reposent les fermetures documentaires (dont AUD-QUA-26), accepte une preuve tronquée, inventée par préfixe ou qui désigne un autre test ; un test supprimé ou renommé n'est pas détecté tant qu'un homonyme ou une sous-chaîne subsiste.
- Action : Exiger que le membre soit un identifiant défini (`def <m>(`, `void <m>(`, `<m>(` en Java/Python, borné par \b) ; accepter `Classe.méthode` pour lever les homonymes et l'utiliser à socle-d-execution.md:62 ; ajouter à test_check_capability_dossiers.py les cas « préfixe » et « nom dans un commentaire ».

**AUD-TST-22** (Faible, Tests) — Le gate des gardes de test laisse passer un saut décidé par la présence du lien (assume sur isSymbolicLink/NOFOLLOW_LINKS) ou un abort hors catch, formes absentes des limites qu'il déclare

- Preuve : scripts/quality/check-test-platform-guards.py:200 (LINK_PRESENCE) n'est lu que par guarded_returns (:278), donc pour `if (...) return;` seulement ; decided_skips (:283-299) ne regarde que les assume* et ignore isSymbolicLink (LINK_QUERIES :194, exclu de calls_link :216) ; SKIP_OR_PASS (abort, TestAbortedException) n'est appliqué que dans les catch (:286-287) ; NEGATED_LINK_CALL (:190-191) et la règle des variables (:276) exigent un `!`. Mutants injectés dans minos-engine/src/test/java/com/minos/io/OpenRegularFileNoFollowTest.java d'une copie, tous rc=0 : `try { Files.createSymbolicLink(a, b); } catch (IOException e) { } assumeTrue(Files.isSymbolicLink(a));` ; même chose avec `assumeTrue(Files.exists(a, LinkOption.NOFOLLOW_LINKS))` ; `boolean linked = true; try { Files.createSymbolicLink(a, b); } catch (IOException e) { linked = false; } if (!linked) Assumptions.abort("x");` ; même drapeau avec `throw new TestAbortedException(...)` ou `if (linked == false) return;` ; `if (linked) { } else { return; }` ; `@EnabledIf("canLinkHere")` sur une sonde. La spec (openspec/specs/controles-de-fusion/spec.md:883) exige de refuser « un saut … décidé par la réussite d'une création de lien (… présence du lien testée après coup) » et d'« écrire les formes qu'il ne lit pas » ; docstring :36-39 et dossier controles-de-fusion.md:106 ne citent que l'aide sans « link », la valeur passée par plusieurs affectations ou un champ, l'échec avalé sans saut.
- Impact : Un test de confinement par lien peut à nouveau sauter sous Linux (compté sauté au lieu d'échouer) sous une forme aussi courte que la sonde retirée, sans que le gate ni la liste de ses limites le signalent. Aucune occurrence au HEAD : risque de régression seulement.
- Action : Étendre la règle (d) aux assume* et aux abort/TestAbortedException dont l'argument ou la condition lit isSymbolicLink ou NOFOLLOW_LINKS dans une méthode de test ; appliquer SKIP_OR_PASS (pas seulement return) à `if (...)` décidé par une variable de lien, et accepter `== false` et la branche else ; ajouter un cas refusé par forme à --self-test ; écrire dans la docstring et le dossier :106 ce qui reste non lu (@EnabledIf, aliases).

**AUD-TST-23** (Faible, Tests) — Quatre mutants de la règle de version OpenSpec et du signal de session survivent à leurs auto-tests

- Preuve : Mutants sur copies de a7b430d2, test_check_agent_plugins.py (32 tests) ou test_claude_hooks_worktree.py (25 tests) restent OK : P2 `EXACT_VERSION.fullmatch` -> `match` (check-agent-plugins.py:171 : `2.4.1-rc.1` ou `2.4.1.0` acceptés comme exacts) ; P7 section absente -> page entière lue (:166-167 : une page sans section « CLI OpenSpec » mais avec `@fission-ai/openspec@2.4.1` ailleurs passe, alors que la spec garde-fous-d-agent:325 exige l'échec ; le cas « no section » de :199-208 n'a aucune version, il échoue par « writes no version ») ; S2 code de retour ignoré (session_start.py:45) ; S4 version non ancrée (:44). Tués : P1 (:183), P3, P4 (section_of), P5 (règle 6 non appelée), P6, S1, S3.
- Impact : La règle « section absente échoue » et la lecture d'une version exacte ne sont protégées par aucun test isolé : une régression passerait en silence. Comportement actuel correct ; S2/S4 ne feraient que sur-signaler.
- Action : Ajouter à test_check_agent_plugins.py une page sans la section mais avec `@fission-ai/openspec@2.4.1` sous un autre titre (refus nommant supply-chain.md), et `2.4.1-rc.1` / `2.4.1.0` dans la règle (refus) ; à test_claude_hooks_worktree.py une doublure qui sort en 1 en imprimant 2.5.0 et une qui imprime « openspec 2.5.0 (latest) » (aucun signal).

## Non-régression des constats dont un fichier a changé

| ID | Statut | Réserve au 16/12 |
|---|---|---|
| AUD-TST-04 | Fermé | — |
| AUD-DEP-04 | Fermé | — |
| AUD-DEP-06 | Fermé | Réserve antérieure inchangée (récits « fusionnés dans `develop` » de STATUS/ROADMAP, verify-ruleset non rejoué contre GitHub). |
| AUD-TST-06 | Fermé | — |
| AUD-ARC-12 | Fermé avec réserve | Inchangée. |
| AUD-ARC-16 | Fermé avec réserve | Réserve (1) aggravée : un dossier de plus (persistance-snapshots) et quatre dossiers à en-tête périmé dans cette livraison ; en-tête remplacé par `deadbeef` (1999-01-01) dans socle-d-execution.md → check-capability-dossiers rc=0 (rejoué). Réserves (2) et (3) inchangées. |
| AUD-DEP-09 | Fermé avec réserve | Inchangée : authenticité des sommes non vérifiable ici (pas d'accès services.gradle.org / Maven Central). |
| AUD-DEP-12 | Fermé avec réserve | Inchangée : code-audit-couverture.md:362 (commande datée du 8 octobre, « Maven 3.10.0 ») hors liste ; formes non lues de la règle 14. |
| AUD-QUA-09 | Fermé | Réserve d'étiquetage de version antérieure non retravaillée. |
| AUD-QUA-10 | Fermé | — |
| AUD-DEP-16 | Fermé | — |
| AUD-SEC-16 | Fermé avec réserve | Réserves du 15/12 inchangées (eval, Set-Alias non suivis, documentés ; 5.3 manuelle déclarative). |
| AUD-SEC-17 | Fermé avec réserve | La partie de la réserve du 15/12 sur la CLI OpenSpec « 2.2.x » est levée par AUD-SEC-20 (version exacte 2.4.1 tenue par la règle 6). Restent : chargement réel depuis les commits épinglés non mesurable ici, épinglage Archgate non durable (documenté), marketplace.json non lu. |
| AUD-SEC-18 | Fermé avec réserve | Réserves inchangées (limites déclarées, session réelle non constatée). |
| AUD-QUA-15 | Fermé avec réserve | docs/project/audits/README.md:9 dit encore « Les sprints 1 à 17 sont fusionnés » et « 5 constats … rangés au sprint 18 », sans dire que le sprint 18 est fusionné (SUIVI.md:7) : retard d'un sprint, même famille que la réserve (1). Les numéros de PR (#899, #901, #903, #904) ne sont pas vérifiables sans GitHub. |
| AUD-QUA-16 | Fermé avec réserve | Inchangée (prose hors liste fermée ; relevé daté refusé dans la liste) ; la même limite s'applique désormais à la règle 2 (Gradle). |
| AUD-QUA-17 | Fermé avec réserve | Inchangée (aucun gate sur les notes de version) ; non retravaillée. |
| AUD-SEC-19 | Fermé avec réserve | Réserve (b) levée. Restent (a) la clé coupée par guillemets ou antislash dans le texte de --exec (asymétrie déclarée) et (c) `New-Item -Path Env:,C:\ -Name …`, GIT_CONFIG_* et `git config commit.gpgsign false` dans --exec (« Non suivis »), non rejoués ici puisque le code est identique. |
| AUD-TST-17 | Fermé avec réserve | Réserve inchangée (survivant M22 de _shell.py:590 côté sur-demande, non rejoué ici). |
| AUD-QUA-19 | Fermé avec réserve | Inchangée : aucun gate ne tient l'exigence. |
| AUD-QUA-20 | Fermé | Réserve antérieure (ancre, `<a href>`, `*.MD`) inchangée. |
| AUD-QUA-21 | Fermé avec réserve | Inchangée (formes déclarées `Temurin LTS 25`, `Temurin 21-25`, hors liste). |
| AUD-DEP-19 | Fermé avec réserve | Inchangée (somme d'une version abandonnée réintroduite non vue, classpath() du buildscript non lu) ; non rejoué ce jour. |
| AUD-QUA-23 | Fermé avec réserve | Réserve sur la couverture de l'auto-test levée. Reste la limite déclarée (check-agent-memory.py:20-21) : le gate ne lit que le type et l'index, pas le texte (état daté, chemin absolu, e-mail passent ; non rejoué, code identique). |
| AUD-QUA-24 | Fermé | — |
| AUD-TST-19 | Fermé avec réserve | Réserve principale levée. Survivant mineur toujours vert : `<` -> `<=` dans trust_boundary_floor_problems (check-jacoco.py:476-477, aucun cas à égalité). Le survivant « scope d'ancrage absent ignoré » (:467-469) n'a pas été rejoué. La tâche 2.4 de l'archive du 2026-11-19 n'est pas relue ici. |

## Code nouveau revu

- **Sprint 18** (PR #903, archivé par #904) : quatre changements. Gradle lu dans les six documents de la liste fermée ; ligne du bail distant au dossier `persistance-snapshots` ; ~50 tests Java migrés vers `TestSymbolicLinks.requireSupport` et gate étendu (des formes passent encore : AUD-TST-22) ; auto-tests des gardes complétés ; version 2.4.1 de la CLI OpenSpec écrite, contrôlée par la règle 6 de `check-agent-plugins.py` et signalée en session (des mutants survivent : AUD-TST-23).
- **Configuration IA** (PR #899) : `guard_paths.py` fige les versions datées d'un audit (contournable par un fichier nouveau : AUD-SEC-21) ; règle OpenSpec alignée.
- **Superviseur** (PR #901) : relecture par modèle limitée à l'agent principal (`on_subagent_stop`, clé reconnue par le plugin épinglé) ; la documentation ne le dit pas, sans constat.
- **Dossiers de capacités** : `check-capability-dossiers.py` vérifie une preuve `chemin#méthode` par sous-chaîne (AUD-QUA-27).

## Ce qui reste

- **Sprint 19** : AUD-SEC-21, AUD-QUA-27, AUD-TST-22, AUD-TST-23.
- **Réserves de fermeture** (non comptées dans la note) : voir le tableau de non-régression et le fichier `findings.md`.
- **Tâches manuelles** : la case 2.4 d'AUD-SEC-01 et les cases 2.4 et 5.3 des garde-fous restent décochées dans les archives (le suivi porte la preuve) ; montée du `ref` d'Archgate à chacune de ses publications ; échéance de la dérogation OSV au 2027-01-15.
- **ADR à faire accepter** : SEC-0083 et DATA-0085.
- **Mesures manuelles** : référence du banc (AUD-PERF-13), jeu de 100 000 documents, mesures PIT de minos-storage et minos-explorer, rotation des journaux sous Docker.
