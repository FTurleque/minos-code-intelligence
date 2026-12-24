# État de l'audit au 23 décembre 2026 (soir)

Seconde vérification du jour de l'audit du 15/11, sur `origin/main` au commit `1b44da71` (PR #930), 172 fichiers modifiés depuis celle du matin (`d9a8508e`) : sprint 19 (PR #924 : AUD-SEC-21, AUD-QUA-27, AUD-TST-22, AUD-TST-23) et sprint 20 (PR #925 : AUD-SEC-22, AUD-DEP-20, AUD-DEP-21, AUD-QUA-29, AUD-QUA-30, AUD-TST-24), changements archivés le 2026-12-23 ; hors audit, commentaires du POM (PR #922), cache Maven de la CI repris de main (PR #923), valeurs d'un dépôt neutralisées dans les sorties texte (PR #926), repli de scip-java sur un miroir (PR #927) et projets nommés au retrait d'un montage Docker (PR #928). Le suivi du mainteneur ([`SUIVI.md`](../../SUIVI.md), sections Sprint 19 et Sprint 20) et les tableaux de sprint `docs/project/sprints/SPR-19` et `SPR-20` ont été confrontés au code par quatre vérificateurs indépendants : gates et garde-fous d'agent, code Java, Docker et chaîne d'approvisionnement, documentation et suivi. Le dossier figé de la vérification du matin, `versions/2026-12-23/`, n'est pas modifié : celle-ci a le sien, `versions/2026-12-23-soir/`. Gates rejoués dans des copies versionnées : `run_gates.py --fast` 33 sur 33, auto-tests des gates verts, `openspec validate --all --strict` 23 sur 23. Build Maven complet (`mvnw.cmd -B -ntp -fae verify`, JDK 21.0.13, Windows) sur l'arbre `1b44da71` : **BUILD SUCCESS** en 36 min, 15 modules sur 15, 5 207 tests (118 de plus que le matin, dont ceux de la neutralisation des sorties texte et du retrait de montage), 0 échec, 0 erreur, 381 sautés : les tests JUnit d'AUD-SEC-22 et de la PR #926 passent. **Non rejoués ce jour** : CLI Archgate, tests PowerShell (pwsh absent), démon Docker et build de l'image, fiabilité du miroir de scip-java, CI sur GitHub et numéros de PR, réseau.

## Bilan

| Statut | 23/12 matin | 23/12 soir |
|---|---:|---:|
| Fermé | 31 | 38 |
| Fermé avec réserve | 70 | 73 |
| Partiel | 0 | 0 |
| Ouvert | 10 | 4 |
| Info | 11 | 11 |

Sur 115 constats à traiter : **111 fermés** (38 sans réserve), 0 partiel et 4 ouverts. **4 restent à traiter**, tous Faibles et tous nouveaux ce soir, rangés au sprint 21. Les dix constats des sprints 19 et 20 sont confirmés fermés : sept sans réserve (AUD-SEC-21, AUD-QUA-27, AUD-TST-22, AUD-TST-23, AUD-TST-24, AUD-SEC-22, AUD-QUA-30) et trois avec réserve (AUD-DEP-20, AUD-DEP-21, AUD-QUA-29). Toutes les autres fermetures tiennent. Les 11 constats Info tiennent tous.

## Notes par axe

Même barème, calculé sur les constats non fermés. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des 73 fermetures « avec réserve » ne sont pas comptées, et la performance n'est mesurée qu'en mémoire.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | 19/12 | 23/12 | 23/12 soir | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 99 | 98 | 100 | 14 / 14 | rien |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 98 | 97 | 98 | 26 / 28 | 2 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 98 | 97 | 99 | 21 / 22 | 1 faible |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 14 / 14 | rien |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 100 | 98 | 99 | 17 / 18 | 1 faible |

## Confirmé par rejeu

- `run_gates.py --fast` 33 sur 33 dans quatre copies versionnées de `1b44da71` ; auto-tests des gates de chaîne d'approvisionnement verts (118, 33, 95, 124 et 60 cas) ; `check-current-docs.py`, `check-capability-dossiers.py` et `check-archived-change-links.py` rc=0 ; `openspec validate --all --strict` 23 sur 23 ; les 12 changements archivés le 2026-12-23 ont toutes leurs tâches cochées.
- **Sprint 19** : chaque mutation de la preuve, de l'action et de la réserve passait au gate ou à l'auto-test de `d9a8508e` (rc=0) et échoue maintenant. AUD-SEC-21 : un fichier ajouté dans un dossier daté existant demande confirmation (`guard_paths.py:62-64`, `:103-104`), `..`, `//` et `./` normalisés, aucun sur-refus. AUD-QUA-27 : une preuve `chemin#méthode` doit désigner une définition unique (`check-capability-dossiers.py:380-404`). AUD-TST-22 : les sept formes relevées sont refusées et aucun des 993 fichiers de test ne casse. AUD-TST-23 : mutants P2, P7, S2, S4 tués. Fermés sans réserve.
- **AUD-TST-24** : un `main()` qui n'appelle plus les règles de GEN-0043 fait rougir l'auto-test (`check-milestone-identifiers.py:368-384`, `:447`). **AUD-QUA-30** : `/minos:adr` renvoie au gabarit Light sans exemple au registre. Fermés sans réserve.
- **AUD-SEC-22 et PR #926** : le nom d'un projet et les valeurs d'un dépôt passent par `TerminalText` dans `doctor`, `project`, `index-status` et les renderers ; sonde compilée sans Maven : ESC, 0x9B, U+2066, U+200B, saut de ligne et U+202E sortent neutralisés à `1b44da71`, bruts à `d9a8508e` ; trois mutants de la neutralisation rougissent ; contrat JSON identique octet pour octet sur tous les points de code et 20 000 chaînes aléatoires. Aucune écriture brute restante trouvée dans minos-cli ni minos-application/output.
- **AUD-DEP-20** : `supply-chain.md:296` décrit la v9.0.0 et son commit, et `check-workflow-pins.py:679-704` compare la page au workflow : sept mutations rouges, dont quatre que le gate de `d9a8508e` laissait passer. **AUD-DEP-21** : la requête de `mcp-lifecycle.ps1:946-952`, rejouée sur un PostgreSQL 16 local, détecte la collation périmée, la version jamais enregistrée et l'extension 0.8.7 face à 1.0.0 ; session en lecture seule, avertissement sans échec, aucune interpolation (identifiants validés à `:895`).
- **AUD-QUA-29** : toutes les références listées sont corrigées et `check-archived-change-links.py` lit maintenant les liens et ancres de `docs/` et `.claude/` : cinq mutations rouges (rc=0 à `d9a8508e`), onze mutants du code ajouté tués.
- **Hors audit** : repli de scip-java (#927) fail-closed, l'empreinte SHA-256 du catalogue étant vérifiée avant `cs launch` et `cs bootstrap --mode offline` (jar altéré ou dépôt injoignable → rc=1) ; cache Maven de main (#923) sans écriture possible depuis une PR, permissions `contents: read` ; retrait d'un montage (#928) sans chemin absolu dans la sortie.

## Désaccords avec le suivi

- **Statuts** : le mainteneur n'a changé aucun statut de `findings.json` et a laissé la clôture à l'auditeur ; la seule ligne de l'auditeur qu'il a réécrite, `audits/README.md:9`, est exacte.
- **Tableaux de sprint** : `docs/project/sprints/SPR-19/SUIVI.md` et `SPR-20/SUIVI.md` disent « Intégré localement » et « CI et fusion non vérifiées », alors que `SUIVI.md` dit les changements fusionnés et archivés ; ils sont déclarés générés (`documentation.md:31`) mais aucun outil du dépôt ne les génère (AUD-QUA-31). Le manifeste `campaigns/AUDIT-S19-S20.json` est cohérent avec le suivi mais lu par aucun script.
- **Bloc « État au » du suivi** : `SUIVI.md:5` est resté au 16/12 alors que les sections Sprint 19 et 20 sont datées du 23/12 (réserve d'AUD-QUA-22, aggravée).
- **Preuves des dossiers de capacités** : six preuves `fichier:ligne` de quatre dossiers sont décalées de 1 à 9 lignes par les PR #922 à #927 (AUD-QUA-32) ; neuf dossiers modifiés gardent leur en-tête « Relevé au commit » (réserve d'AUD-ARC-16, aggravée).
- **Cache Maven** : `supply-chain.md:274` affirme que seul Verify écrit le cache, sur main, alors que `release-windows.yml:130-134` l'écrit aussi ; aucun gate ne tient la règle (AUD-DEP-22).
- **Contrôle des liens courants** : l'auto-test ne fixe pas le périmètre de la règle 5 de `check-archived-change-links.py` ; exclure `docs/architecture`, `docs/user` ou `docs/project` le laisse vert (AUD-TST-25). Un lien cassé dans `README.md`, `AGENTS.md` ou `openspec/specs` passe toujours (réserve d'AUD-QUA-29).

## Constats qui ont changé de statut depuis le matin du 23/12

Statut du matin du 23/12 : celui de l'auditeur, identique au dépôt (le mainteneur n'a pas changé de statut).

| ID | Sév. | 23/12 matin | 23/12 soir | PR | Réserve |
|---|---|---|---|---|---|
| AUD-SEC-21 | Faible | Ouvert | Fermé | PR #924 (sprint 19), changement archivé le 2026-12-23 | — |
| AUD-QUA-27 | Faible | Ouvert | Fermé | PR #924 (sprint 19), changement archivé le 2026-12-23 | — |
| AUD-TST-22 | Faible | Ouvert | Fermé | PR #924 (sprint 19), changement archivé le 2026-12-23 | Formes non lues mais déclarées (@EnabledIf, aide sans « link », Boolean.FALSE.equals, ternaire, présence en variable) : limite écrite, pas un écart. |
| AUD-TST-23 | Faible | Ouvert | Fermé | PR #924 (sprint 19), changement archivé le 2026-12-23 | Mutants mineurs encore verts : ne garder qu'une des deux ancres de la regex de session_start.py:44 (`^\s*X.Y.Z` ou `X.Y.Z\s*$`) ; effet borné à un sur-signalement, sans blocage. |
| AUD-SEC-22 | Faible | Ouvert | Fermé | PR #925 (sprint 20), changement archivé le 2026-12-23 | Tests JUnit non exécutés (ni Maven ni JUnit ici ; dépôt Maven Central refusé par le proxy) : la fermeture repose sur la relecture et sur la sonde compilée. ProjectRegistryLimits.requireName (minos-engine/.../ProjectRegistryLimits.java:14-25) n'est pas modifié : le nom hostile est toujours accepté et stocké, la neutralisation se fait à l'affichage (choix conforme à l'action, première branche). Aucun cas de test n'utilise U+2066-2069 ni un caractère de largeur nulle : ils ne sont couverts que par la règle de catégorie FORMAT (le mutant qui la retire est tué par \u202e). |
| AUD-DEP-20 | Faible | Ouvert | Fermé avec réserve | PR #925 (sprint 20), changement archivé le 2026-12-23 | Le gate prouve l'accord des deux textes, pas leur vérité (docstring :30-33) : commentaire et page changés ensemble en `v8.5.1` sur la SHA v9 -> rc=0. Le contenu de la relecture (avis GHSA, scanner 8.5.0.16571 par défaut, signature GPG) et l'appartenance de df8fcbf6… au tag v9.0.0 ne sont pas vérifiables hors ligne. |
| AUD-DEP-21 | Faible | Ouvert | Fermé avec réserve | PR #925 (sprint 20), changement archivé le 2026-12-23 | Les 13 tests PowerShell de VersionCheckTests (test_mcp_lifecycle_pgadmin.py:756) sont sautés ici (pwsh absent) : 4/17 exécutés. La justesse de la requête n'est tenue par aucun test : la doublure docker rend une réponse fixée dès que `datcollversion` figure dans le SQL (:273) ; mutation `pg_database_collation_actual_version(oid)` -> `datcollversion` (comparaison à soi-même, jamais d'avertissement) : tests et 33 gates restent verts (pwsh ou non, par construction). La mise à jour elle-même ne déclenche pas le contrôle (l'installateur ne passe pas par Start, docker-runtime.md:390) et qualify-docker-upgrade.ps1 n'est pas étendu (écrit, design D6) ; bases postgres/template1 et collations par colonne non vues (écrit). |
| AUD-QUA-29 | Faible | Ouvert | Fermé avec réserve | PR #925 (sprint 20), changement archivé le 2026-12-23 | (1) Périmètre : les liens de README.md, AGENTS.md, CONTRIBUTING.md, openspec/specs/ et docs/project/audits/ (dont les documents vivants SUIVI.md et audits/README.md) ne sont pas lus. Un lien cassé ajouté dans chacun de ces fichiers donne rc=0 (rejoué). Aucun n'est cassé aujourd'hui : un contrôle ad hoc avec les fonctions du gate ne trouve rien. (2) Ce qui n'est pas lu est déclaré (quality-gates.md:195, rules/adr.md:52) : un numéro d'ADR cité sans lien, un `fichier:ligne`, un lien HTML. Les preuves `fichier:ligne` des dossiers de capacité ont d'ailleurs dérivé dans la période (voir le nouveau constat). (3) La relecture de BE-0031 et ARCH-0082 par `archgate check --base` n'a pas été rejouée ici (Archgate n'a pas été lancé). |
| AUD-QUA-30 | Faible | Ouvert | Fermé | PR #925 (sprint 20), changement archivé le 2026-12-23 | Le niveau d'un ADR n'est ni déclaré ni contrôlé. C'était l'action « éventuellement » du constat, et la limite reste déclarée dans rules/adr.md:95-97. |
| AUD-TST-24 | Faible | Ouvert | Fermé | PR #925 (sprint 20), changement archivé le 2026-12-23 | — |

## Constats nouveaux (sprint 21) : 4

Identifiants vérifiés libres dans le dépôt.

**AUD-DEP-22** (Faible, Dépendances) — Cache Maven (#923) : la règle « seul Verify écrit, sur main » n'est tenue par aucun gate, et supply-chain.md omet l'exception de release-windows.yml

- Preuve : docs/developer/supply-chain.md:274 « `Verify` … est le seul à écrire … Les autres workflows portent `cache-read-only: true` » ; or .github/workflows/release-windows.yml:130-134 (`cache: maven`, sans cache-read-only ; workflow_dispatch depuis main) écrit le cache Windows — exception écrite seulement dans .claude/rules/workflows-ci.md:18. Aucune occurrence de cache-read-only, cache/restore ni restore-keys dans scripts/. Mutations sur copie git-initialisée : `cache-read-only: true` retiré de m0-java-ci.yml:34 ; pr-ci.yml:480 mis à `false` (écriture depuis une PR) ; repli de windows-installer.yml remplacé par `actions/cache` (restaure et enregistre) -> check-workflow-pins, check-ci-wiring et run_gates.py --fast 33/33 restent verts.
- Impact : Pas d'empoisonnement de main : GitHub cloisonne une entrée écrite par une PR à sa référence (supply-chain.md:282). Mais la garantie de fiabilité qui motive #923 (entrée immuable complète, écrite par `clean verify`) repose sur la relecture : un workflow de main qui perd `cache-read-only: true`, ou release-windows lancé avant le Verify Windows d'un nouveau POM, fige une entrée incomplète sous la clé exacte ; la page affirme une règle sans exception que le code ne suit pas.
- Action : Ajouter à check-workflow-pins.py une règle : toute étape actions/setup-java à `cache: maven` porte `cache-read-only: true`, sauf le job Verify de pr-ci.yml (expression exacte sur refs/heads/main) et l'exception nommée release-windows.yml ; aucun `actions/cache` (save) dans un workflow pull_request ; auto-test rouge sur les trois mutations. Écrire l'exception release-windows (et pourquoi elle est sans risque : CI exact-head exigé avant) dans supply-chain.md:274.

**AUD-QUA-31** (Faible, Qualité) — Les tableaux de sprint SPR-19 et SPR-20 versionnés figent un état local (« Intégré localement », « CI et fusion non vérifiées ») que SUIVI.md contredit, et leur générateur n'est pas dans le dépôt

- Preuve : docs/project/sprints/SPR-19/SUIVI.md:4 et SPR-20/SUIVI.md:4 « Suivi local déclaré par le pilote. CI et fusion non vérifiées. » ; :8-11 et :8-12, colonne État « Intégré localement » pour les neuf changements. Or docs/project/audits/2026-11-15/SUIVI.md (sections Sprint 19 et Sprint 20) les dit « Fusionné », et les neuf sont archivés sous openspec/changes/archive/2026-12-23-*. .claude/rules/documentation.md:31 déclare ces fichiers « généré, jamais édité à la main ». Pourtant aucun script du dépôt ne lit ni n'écrit docs/project/sprints/ : grep « campaigns » et « FURY » ne renvoient que les deux SUIVI, le JSON, docs/project/README.md:9, documentation.md:31 et SUIVI.md de l'audit. Aucun gate ne lit campaigns/AUDIT-S19-S20.json. Son contenu (9 changements, vagues, verrous, 5 décisions datées) concorde avec SUIVI.md et les archives (nombres de tâches 7/7 … 10/10 exacts).
- Impact : Un lecteur ou un agent qui ouvre le tableau du sprint (lien de docs/project/README.md:9) lit que la fusion et la CI ne sont pas vérifiées, alors qu'elles le sont. C'est la même famille qu'AUD-QUA-15/18/22, sur un nouveau type de fichier qu'on ne peut ni régénérer depuis le dépôt ni corriger à la main sans enfreindre la règle.
- Action : Régénérer les tableaux après fusion (état « Fusionné, archivé ») ou les dater (« état à l'intégration locale du 2026-12-23 ») avec un renvoi à SUIVI.md ; nommer dans documentation.md l'outil qui les génère, ou ne pas les versionner ; éventuellement, faire lire les manifestes campaigns/*.json par un gate (changements existants ou archivés).

**AUD-QUA-32** (Faible, Qualité) — Des preuves `fichier:ligne` des dossiers de capacité sont décalées par les PR de la période (POM, workflows, PR #926, PR #927) ; aucun gate ne les lit

- Preuve : Relu au 1b44da71 et comparé au d9a8508e : audit-qualite-code.md:95 cite pom.xml:403-405, mais `<artifactId>pitest-maven` est passé de :404 à :403 (PR #922). :96 cite code-audit.yml:80-90, mais l'étape « Résumer les rapports » est passée de :80 à :81. controles-de-fusion.md:95 cite release-promotion-gate.yml:154, qui est maintenant `uses: actions/upload-artifact…` (le `if: always()` est à :153). socle-d-execution.md:76 cite check-tools-manifest.py:142 (`name = f"assembled …"` est passé à :151, PR #927). decouverte-et-negociation.md:65 cite ProjectIgnorePolicy.java:105-118 (onUnreadable passe à :106) et :114 cite ProviderWorkspaceFiles.java:118 (le chemin du message passe à :119, PR #926). Dans la même période, le mainteneur a retiré les numéros de ligne de distribution-docker.md (mcp-lifecycle.ps1:702, :1290) et recalé socle-d-execution.md:46 (Dockerfile.mcp.release:323-338). L'écart vient donc d'une correction partielle, pas d'une convention « relevé au commit ». quality-gates.md:195 déclare que « un `fichier:ligne` … cité sans lien » n'est pas lu.
- Impact : Une preuve citée par un dossier de capacité montre une ligne voisine au lieu du texte annoncé (de 1 à 9 lignes d'écart). C'est le défaut (b)/(c) d'AUD-QUA-29, transposé aux dossiers, qu'aucun contrôle ne tient.
- Action : Recaler les six citations, ou citer un symbole ou une section plutôt qu'une ligne, comme distribution-docker.md et ARCH-0082 ; à terme, faire lire par check-capability-dossiers.py les `chemin:ligne` des tables d'écarts (fichier présent, ligne non vide) ou les interdire au profit de `chemin#membre`, déjà contrôlé.

**AUD-TST-25** (Faible, Tests) — L'auto-test de check-archived-change-links ne fixe pas la frontière du périmètre des documents courants : exclure docs/architecture, docs/user ou docs/project entier du contrôle des liens ne rougit rien

- Preuve : scripts/docs/check-archived-change-links.py:53-54 `CURRENT_DIRECTORIES = ("docs", ".claude")`, `HISTORY = ("docs/project/history/", "docs/project/audits/")`. Les cas « courants » de test_check_archived_change_links.py n'écrivent que docs/developer/guide.md et .claude/rules/adr.md ; :224 ne vérifie que l'exclusion de history, d'audits/archive et des clones imbriqués. Mutants sur copie de 1b44da71 : `HISTORY = ("docs/project/",)` puis `("docs/project/", "docs/architecture/", "docs/user/", ".claude/agents/")` -> 44 tests OK ; le gate reste vert sur le dépôt (aucune rupture actuelle). Les autres mutants du gate (ancre non vérifiée, `.claude` retiré, suffixe -1 des titres répétés, catégories Unicode, ancre pure, ancre HTML, commentaires HTML, git illisible, arbre vide) sont tués.
- Impact : La règle 5, ajoutée pour AUD-QUA-29, pourrait perdre les ADR courants, la documentation utilisateur ou la feuille de route (docs/project/roadmap, sprints, governance) sans que la CI le voie ; ce sont justement les zones où la refonte des ADR a laissé des liens périmés.
- Action : Ajouter à test_history_audits_and_nested_checkouts_are_not_read le cas symétrique : un lien cassé dans docs/architecture/adr/X.md, docs/user/x.md, docs/project/roadmap/x.md, docs/project/governance/x.md et .claude/agents/x.md est refusé ; et un lien cassé dans docs/project/audits/<date>/SUIVI.md, exclu à dessein, reste accepté.

## Non-régression des constats dont un fichier ou un ADR cité a changé

| ID | Statut | Réserve au 23/12 (soir) |
|---|---|---|
| AUD-TST-09 | Fermé avec réserve | Inchangée. |
| AUD-SEC-05 | Fermé | Tests Java non rejoués (pas de Maven). |
| AUD-QUA-05 | Fermé | Tests Java non rejoués (pas de Maven, pas de Windows). |
| AUD-DEP-05 | Fermé avec réserve | Réserve du 23/12 matin levée : supply-chain.md:296 décrit la v9.0.0 et son commit, liés au workflow par le gate (AUD-DEP-20). Reste : comportement de la v9 non vérifiable hors ligne. |
| AUD-DEP-01 | Fermé avec réserve | Inchangée sur le fond (toolchains et lanceur qu'aucun service n'exécute toujours embarqués) ; le risque R-13 est réduit par l'empreinte du classpath (#927). |
| AUD-SEC-02 | Fermé | Mutation check-compose-limits non rejouée ici (hors part Java ; fichier inchangé). |
| AUD-SEC-03 | Fermé avec réserve | Réserve antérieure maintenue (pas de statement_timeout sous le délai de requête ; socketTimeout 120 s). Aucun test HTTP rejoué (pas de Maven). |
| AUD-SEC-04 | Fermé | Non rejoué (Maven absent). |
| AUD-PERF-09 | Fermé avec réserve | Inchangée (mesure 3.1 non faite ; non rejoué, pas de démon Docker). |
| AUD-TST-10 | Fermé avec réserve | Inchangée ; aucune mutation PIT rejouée. |
| AUD-ARC-08 | Fermé | — |
| AUD-QUA-03 | Fermé avec réserve | Mêmes réserves : contrat v1 bilingue jusqu'à une v2 ; tests de contrat Java non rejoués. |
| AUD-DEP-07 | Info | Décompte d'usages : 112 (106 le matin) ; SHA de actions/cache v6.1.0 non vérifiable hors ligne. |
| AUD-SEC-06 | Info | Pas de test HTTP rejoué (pas de Maven). |
| AUD-SEC-09 | Info | — |
| AUD-SEC-10 | Info | Numéros de ligne décalés par rapport à la preuve :780-842. |
| AUD-ARC-13 | Fermé | Le message du garde cite toujours « ADR 0042, point 13 » alors que la règle est le point 20 (référence imprécise, sans effet). javap non rejoué. |
| AUD-ARC-16 | Fermé avec réserve | Réserve (1) maintenue et étendue : 9 dossiers de capacités sont modifiés dans la période (audit-qualite-code, controle-tenant-heberge, controles-de-fusion, distribution-docker, frontieres-de-modules, garde-fous-d-agent, socle-d-execution, stockage-prive-et-secrets, surfaces-publiques ; 1 à 11 lignes chacun) sans que leur en-tête « Relevé au commit » (ligne 4) change : frontieres-de-modules.md:4 dit toujours « le dernier au commit `0e969844c`, 2026-12-12 », socle-d-execution.md:4 `3b516b1e` (2026-11-03), garde-fous-d-agent.md:4 `dd4aecd7` (2026-12-06). \| Réserve (1) maintenue. L'en-tête (:4) dit toujours « le dernier au commit `0e969844c`, 2026-12-12 », alors que le dossier a été modifié par les archivages du 2026-12-23. Les huit autres dossiers modifiés gardent eux aussi leur en-tête de relevé (64d131e4, 50ec096c, dd4aecd7, 3b516b1e) sans mention des compléments du 23/12. |
| AUD-DEP-09 | Fermé avec réserve | Inchangée : authenticité des sommes non vérifiable hors ligne. |
| AUD-DEP-10 | Fermé avec réserve | Inchangée (formes de shell hors périmètre ; build Docker et M29DockerAdministrationContractTest non exécutés). |
| AUD-DEP-11 | Fermé avec réserve | Maintenue telle quelle : seul le test Java M29 (non exécuté) figerait la date. |
| AUD-TST-14 | Fermé avec réserve | Inchangée : le garde seul reste rc=0 avec le module factice. |
| AUD-TST-15 | Fermé avec réserve | Réserve du 29/11 maintenue. Non compilé ni exécuté (pas de Maven/JUnit). |
| AUD-QUA-10 | Fermé | — |
| AUD-DEP-17 | Fermé avec réserve | Inchangée (réserve de DEP-10). Pour le classpath scip-java, limites écrites dans la docstring (check-tools-manifest.py:28-35) et rejouées vertes : jar lu directement dans le cache Coursier avant le contrôle, `cs` derrière une variable -> rc=0. |
| AUD-SEC-16 | Fermé avec réserve | Inchangées (eval, Set-Alias non suivis et documentés). |
| AUD-SEC-17 | Fermé avec réserve | Inchangées (chargement réel depuis les commits épinglés non mesurable ici). |
| AUD-SEC-18 | Fermé avec réserve | Inchangées (limites déclarées). |
| AUD-QUA-15 | Fermé avec réserve | Même famille, ailleurs. Le premier bloc « État au » de SUIVI.md (:5-7) date toujours du 2026-12-16 et dit « La clôture des cinq constats dans findings.json reste à l'auditeur », ce qui est périmé depuis le 19/12. SPR-19/SUIVI.md et SPR-20/SUIVI.md, versionnés, disent « Intégré localement » et « CI et fusion non vérifiées » (voir le nouveau constat). |
| AUD-QUA-16 | Fermé avec réserve | Inchangée (prose hors liste fermée). |
| AUD-SEC-19 | Fermé avec réserve | Inchangées : (a) clé coupée dans --exec, (c) `New-Item -Path Env:,C:\` et GIT_CONFIG_* dans --exec, non suivis et déclarés. |
| AUD-QUA-22 | Fermé avec réserve | Aggravée légèrement : SUIVI.md n'a pas reçu de bloc « État au 2026-12-23 ». Son état le plus récent (:5) reste au 16/12, alors que deux vérifications et deux sprints ont eu lieu depuis. |
| AUD-QUA-23 | Fermé avec réserve | Limite inchangée : le gate ne lit pas le sens du texte. |
| AUD-TST-19 | Fermé avec réserve | Inchangée (`<` -> `<=` à égalité non couvert ; non rejoué, code identique). |
| AUD-QUA-25 | Fermé avec réserve | Inchangée : formes non lues déclarées, relevé daté refusé. |
| AUD-QUA-26 | Fermé avec réserve | Partie « preuve lue par sous-chaîne » levée. Reste : l'en-tête du dossier dit toujours « Relevé au commit `64d131e4` (2026-11-04) » (persistance-snapshots.md:4). |
| AUD-TST-20 | Fermé avec réserve | Allégée : les formes de AUD-TST-22 sont maintenant refusées ; restent seulement les formes non lues que le gate déclare (@EnabledIf, aide sans « link », Boolean.FALSE.equals, ternaire, présence en variable). |
| AUD-SEC-20 | Fermé avec réserve | Réserve allégée : seule demeure la limite déclarée (CLI globale du poste, version signalée par session_start.py sans blocage). |
| AUD-QUA-28 | Fermé avec réserve | Réserves (1) à (4) du 23/12 inchangées : règles hors CI, ADR à trois chiffres invisible, copie renommée, sous-sections de niveau non contrôlées. Archgate n'a pas été rejoué ici. |

## Code nouveau revu

- **Sprints 19 et 20** (PR #924, #925) : gel des dossiers datés d'audit, preuve de dossier par définition unique, formes de saut refusées, auto-tests de la règle OpenSpec et des identifiants de jalon, neutralisation du nom de projet, relecture de l'action Sonar liée au workflow, signal de collation et d'extension PostgreSQL périmées, références d'ADR corrigées et liens courants contrôlés.
- **Sorties texte** (PR #926) : `TerminalText` neutralise toutes les valeurs venues d'un dépôt ou du registre.
- **Docker** (PR #927, #928) : repli de scip-java sur un miroir vérifié par empreinte ; projets nommés au retrait d'un montage.
- **CI** (PR #922, #923) : cache Maven repris de main ; la règle d'écriture du cache n'est tenue par aucun gate (AUD-DEP-22).

## Ce qui reste

- **Sprint 21** : AUD-DEP-22, AUD-QUA-31, AUD-QUA-32, AUD-TST-25.
- **Réserves de fermeture** (non comptées dans la note) : voir le tableau de non-régression et le fichier `findings.md`.
- **Tâches manuelles** : la case 2.4 d'AUD-SEC-01 et les cases 2.4 et 5.3 des garde-fous restent décochées dans les archives (le suivi porte la preuve) ; montée du `ref` d'Archgate à chacune de ses publications ; échéance de la dérogation OSV au 2027-01-15.
- **Mesures manuelles** : référence du banc (AUD-PERF-13), jeu de 100 000 documents, mesures PIT de minos-storage et minos-explorer, rotation des journaux sous Docker, reprise d'une base existante après le changement de glibc, tests PowerShell de l'action Status.
