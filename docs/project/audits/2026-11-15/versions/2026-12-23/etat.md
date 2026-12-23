# État de l'audit au 23 décembre 2026

Vérification de l'audit du 15/11 sur `origin/main` au commit `d9a8508e` (PR #921), 337 fichiers modifiés depuis la vérification du 19/12 (`e09fc586`) : niveaux Light et Extended du gabarit d'ADR (PR #907) ; refonte du registre d'ADR en trois gabarits (GEN-0088, qui remplace GEN-0073), ADR réécrits, regroupés ou raccourcis et ADR archivés déplacés vers `docs/project/history/` (PR #915, #920, changement OpenSpec archivé `2026-12-23-aligner-les-specs-sur-le-registre-regroupe`) ; écarts relevés par les ADR (PR #916 : `doctor` liste les runs interrompus à reprendre, contrat v1 de `ProviderPlatformApi`, plan d'administration Docker) ; fonctions communes des règles Archgate (PR #918) ; montées Dependabot (PR #909 à #919 : Jackson 2.23.1, JGit gardé en 7.8.1, Dependency-Check 13.1.0, images Docker dont pgvector 1.0.0, actions GitHub) ; `openspec archive` sans confirmation (PR #921). Le suivi du mainteneur ([`SUIVI.md`](../../SUIVI.md)) est inchangé : aucun sprint 19 déclaré. Quatre vérificateurs indépendants : registre d'ADR et documentation, gates et garde-fous d'agent, code Java, dépendances et chaîne d'approvisionnement. Gates rejoués dans des copies versionnées : `run_gates.py --fast` 33 sur 33, 42 auto-tests `test_*.py` et 25 `--self-test` verts, `openspec validate --all --strict` 23 sur 23 (CLI 2.4.2 par npx). Build Maven complet (`mvnw.cmd -B -ntp -fae verify`, JDK 21.0.13, Windows) sur l'arbre `d9a8508e` : **BUILD SUCCESS** en 35 min, 15 modules sur 15, 5 089 tests (14 de plus qu'au 16/12 : runs interrompus de `doctor`, contrat de `ProviderPlatformApi`), 0 échec, 0 erreur, 381 sautés. **Non rejoués ce jour** : la CLI Archgate (règle GEN-0088 exécutée par un banc qui imite son contexte), CI sur GitHub, Docker et la reprise après changement de glibc, PostgreSQL, réseau (sommes amont, digests, correspondance SHA → tag des actions).

## Bilan

| Statut | 19/12 | 23/12 |
|---|---:|---:|
| Fermé | 31 | 31 |
| Fermé avec réserve | 69 | 70 |
| Partiel | 0 | 0 |
| Ouvert | 5 | 10 |
| Info | 11 | 11 |

Sur 111 constats à traiter : **101 fermés** (31 sans réserve), 0 partiel et 10 ouverts. **10 restent à traiter**, tous Faibles : les quatre du 16/12 (sprint 19, pas commencé) et six nouveaux ce jour, rangés au sprint 20. AUD-QUA-28 est fermé avec réserve : la refonte du registre aligne le gabarit, GEN-0088, l'index, les règles et `/minos:adr`. SEC-0083 et DATA-0085 sont acceptées : cette part des réserves d'AUD-SEC-01 et de cinq constats de performance est levée. Toutes les autres fermetures tiennent, références d'ADR relocalisées. Les 11 constats Info tiennent tous.

## Notes par axe

Même barème, calculé sur les constats non fermés. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des 70 fermetures « avec réserve » ne sont pas comptées, et la performance n'est mesurée qu'en mémoire.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | 19/12 | 23/12 | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 99 | 98 | 12 / 14 | 2 faible |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 98 | 97 | 23 / 26 | 3 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 98 | 97 | 18 / 21 | 3 faible |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 14 / 14 | rien |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 100 | 98 | 15 / 17 | 2 faible |

## Confirmé par rejeu

- `run_gates.py --fast` 33 sur 33 dans quatre copies versionnées de `d9a8508e` ; 42 auto-tests `test_*.py` et 25 `--self-test` verts ; gates de chaîne d'approvisionnement et leurs auto-tests verts (108, 33, 78, 124 et 60 cas) ; `openspec validate --all --strict` 23 sur 23. Aucun script modifié ne retire un contrôle : chaque chaîne remplacée (identifiant d'ADR) est encore refusée par mutation.
- **AUD-QUA-28** : GEN-0088 (acceptée le 2026-12-22) remplace GEN-0073, archivée ; les trois gabarits, l'index, `.claude/rules/adr.md`, `.claude/rules/documentation.md`, `/minos:adr` et `archgate.md` disent la même chose (identifiant `<PRÉFIXE-NNNN>`, statut en tête de Decision, fiche `mise-en-oeuvre/{ID}.md`). La règle GEN-0088, exécutée par un banc qui imite Archgate, passe sur les 30 ADR et rougit sur dix mutations (identifiant à trois chiffres, ancien format de statut, section « Mise en œuvre », numéro réutilisé, ADR absent de l'index…).
- **ADR acceptés** : SEC-0083 et DATA-0085 sont acceptées le 2026-12-22 avec la même numérotation des points ; la part « ADR à faire accepter » des réserves d'AUD-SEC-01, AUD-PERF-04, -05, -06, -09 et -14 est levée.
- **Relocalisation des références** : toutes les décisions citées par les constats existent encore, dans l'ADR consolidé ou dans `docs/project/history/adr/` (par exemple ARCH-0087 → ARCH-0042 points 19 à 21, ARCH-0058 → ARCH-0068 § 6, SEC-0079 → SEC-0074 points 5 à 13, SEC-0080 → BE-0065 points 17 à 23) ; aucune décision perdue dans les regroupements comparés texte contre texte. Les deux index (registre et arc42) listent les mêmes 30 ADR ; 58 ADR archivés et 29 fiches de mise en œuvre sont indexés.
- **Code Java** : seuls `ProjectInspectionService.resumableRuns()`, `ResumableRunInventory` et `ResumableRunsSource` changent de comportement ; les autres fichiers ne changent que par des renvois d'ADR en commentaire. Frontière A11 tenue (paramètre ou retour de type moteur ajouté à `MinosApplication` → rc=1, type moteur importé dans `DoctorCommand` → rc=1). `doctor` n'écrit ni chemin ni cause dans sa sortie ; tests : aucun run, projet illisible, registre non listable, interruption.
- **Dépendances** : verrou du plugin IntelliJ cohérent après #911 (BOM, lock et sommes 2.23.1 alignés) ; actions de #919 épinglées par SHA complet, permissions inchangées ; mutations des preuves d'AUD-DEP-02, -05, -09, -10, -12, -17, -19, AUD-QUA-21 et AUD-SEC-02 toutes rouges. JGit reste en 7.8.1 par une règle `ignore` de Dependabot (`dependabot.yml:17-20`).
- **Configuration Claude** (#921) : `Bash(openspec archive*)` est retiré de `ask` sans motif ajouté à `allow` ; la commande retombe sur le mode de permission de la session, et `ai-configuration.md:80` le dit.

## Désaccords avec le suivi

- **Sprint 19** : le suivi ne déclare aucun sprint 19 ; ses quatre constats restent ouverts et rejoués comme tels (garde des dossiers datés, preuve par sous-chaîne, formes de saut, mutants de la règle OpenSpec). Le cinquième, AUD-QUA-28, est traité au passage par la refonte du registre sans que le suivi le dise.
- **Références périmées après la refonte** : `.claude/agents/minos-architecture-reviewer.md` et `.claude/rules/java-production.md` citent encore ARCH-0058 et ARCH-0018, archivées, alors que `.claude/rules/adr.md:48-50` exige de corriger ces renvois ; une ancre cassée dans `milestone-artifacts.md`, deux preuves fichier:ligne fausses dans des « Écarts constatés » réécrits, un chemin vers l'ancien dossier `adr/archive/` (AUD-QUA-29). Aucun gate ne contrôle les liens de `docs/` hors dossiers de capacités et archives OpenSpec.
- **Gabarit Light** : `/minos:adr` donne ARCH-0020 comme modèle du gabarit Light, alors qu'il suit le gabarit standard ; aucun ADR ne suit le gabarit Light (AUD-QUA-30).
- **Règles Archgate** : la règle GEN-0088 et les fonctions communes (#918) ne tournent pas en CI ; un fichier `ARCH-089-….md` à trois chiffres n'est vu par aucune règle (réserve d'AUD-QUA-28). La règle de GEN-0043 est, elle, reprise par `check-milestone-identifiers.py`, branché en CI, mais l'auto-test ne vérifie pas son appel (AUD-TST-24).
- **Chaîne d'approvisionnement** : `supply-chain.md:268` décrit encore sonarqube-scan-action v8.5.1, son commit et ses garanties, alors que `pr-ci.yml:746` épingle la v9.0.0 (AUD-DEP-20). La montée de pgvector 1.0.0 change la glibc de l'image ; la reprise est écrite (`docker-runtime.md:372-405`) mais rien ne détecte une collation ou une extension périmée (AUD-DEP-21).
- **Dossiers de capacités datés** : l'en-tête de dossiers modifiés le 23/12 n'a pas été mis à jour (réserve d'AUD-ARC-16, aggravée).

## Constats qui ont changé de statut depuis le 19/12

Statut du 19/12 : celui de l'auditeur, identique au dépôt.

| ID | Sév. | 19/12 | 23/12 | PR | Réserve |
|---|---|---|---|---|---|
| AUD-QUA-28 | Faible | Ouvert | Fermé avec réserve | PR #907 et #915 (registre tenu selon trois gabarits, GEN-0088 remplace GEN-0073), aligné par la PR #920 | (1) Les règles se jouent à la demande, hors CI (archgate.md:11 et :85, GEN-0088:107) : run_gates.py --fast reste vert (33/33) avec un lien d'index cassé ; seul `archgate check` le voit. Archgate lui-même n'a pas été exécuté (banc d'émulation). (2) Un ADR nommé avec trois chiffres échappe à toutes les règles : registryAdrs ne retient que ADR_FILE `\d{4}` (GEN-0088…rules.ts:17, :39-44) ; `ARCH-089-nouvelle-decision.md` avec `id: ARCH-089` → 0 violation (rejoué) — c'est précisément l'identifiant que visait le constat. (3) Une copie de fonction commune renommée, ou non déclarée en tête de ligne, échappe à rule-helpers-match-template (comparaison par nom, :106-118 ; `ligne`→`ligneX` modifiée → 0 violation). (4) Les sous-sections propres aux niveaux (Critères, Alternatives, Réversibilité, Architecture et migration, Suivi) ne sont pas contrôlées (rules/adr.md:95-97, déclaré) : aucun ADR ne suit le gabarit Light (voir nouveau constat). |

## Constats nouveaux (sprint 20) : 6

Identifiants vérifiés libres dans le dépôt.

**AUD-SEC-22** (Faible, Sécurité) — `minos doctor` (texte) écrit le nom affiché du projet sans neutraliser les séquences de contrôle, comme `project` et `index-status`

- Preuve : minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java:302-306 (renderResumableRunsText : `.append(offered.projectName())` brut) ; le nom vient de RegisteredProject.displayName (ProjectInspectionService.java:176), que ProjectRegistryLimits.requireName (minos-engine/.../registry/ProjectRegistryLimits.java:14-25) ne contrôle que pour NUL et la taille : ESC, BEL, CSI 8 bits, saut de ligne et override bidirectionnel passent. La règle existe pourtant : DegradedEntry.printable (minos-domain/.../DegradedEntry.java:37-52) remplace ces caractères avant tout affichage d'une valeur lue dans un fichier (CliCommandSupport.java:223-241). Même défaut, antérieur, dans ProjectCommand.java:195 (`name: `) et :218 (`projectName: `). DoctorCommandResumableRunsTest n'essaie qu'un nom `demo`.
- Impact : Un nom de projet qui contient une séquence de contrôle (nom de dossier par défaut, ProjectCommand.java:264, ou `--name`) est exécuté par le terminal ; un saut de ligne fabrique une ligne `verdict: READY` dans la sortie texte de doctor, que l'on lit pour décider. Le JSON n'est pas concerné (DeterministicJson échappe ces caractères). Exploitation locale, sur un nom choisi lors de l'inscription.
- Action : Passer projectName par DegradedEntry.printable dans renderResumableRunsText, ProjectCommand.renderProject et renderIndexStatus, ou refuser les caractères de contrôle dans ProjectRegistryLimits.requireName. Ajouter un cas de test avec un nom qui contient \u001b et \n.

**AUD-DEP-20** (Faible, Dépendances) — La montée majeure sonarqube-scan-action v8.5.1 -> v9.0.0 (#919) laisse supply-chain.md décrire l'ancienne action, son commit et ses garanties

- Preuve : .github/workflows/pr-ci.yml:746 `SonarSource/sonarqube-scan-action@df8fcbf68e4d0aa897a60b23717c13dec6bfe079 # v9.0.0` (v19 : 70bad232… # v8.5.1) et commentaire :741-743 inchangé ; docs/developer/supply-chain.md:268 « Action du scanner retenue le 2026-11-24 : `v8.5.1`, commit `70bad232163b09d998ea0707ee80c0ec80798c16` … scanner CLI (version 8.5.0.16571 par défaut) … `skipSignatureVerification` garde sa valeur par défaut, `false` ». Aucun gate ne lie ce paragraphe au workflow : check-current-docs, check-workflow-pins rc=0 ; mutation `# v8.5.1` mis sur la SHA v9 -> check-workflow-pins rc=0 (le commentaire de version n'est jamais comparé). Absent de findings-19.json (0 occurrence de v8.5.1 / 70bad232).
- Impact : L'action qui reçoit SONAR_TOKEN change de version majeure sans que la relecture écrite (avis de sécurité, vérification de signature du scanner, découpage des arguments sans shell) soit refaite ; la documentation affirme des garanties mesurées sur une autre version.
- Action : Relire les notes de version de la v9.0.0 (entrées, défaut de skipSignatureVerification, version du scanner CLI, avis GHSA) et réécrire supply-chain.md:268 avec la nouvelle version et le commit résolu ; éventuellement ajouter à la règle Sonar de check-workflow-pins (ou à check-current-docs) l'égalité entre la SHA du workflow et celle citée dans supply-chain.md.

**AUD-DEP-21** (Faible, Dépendances) — Changement de glibc de l'image pgvector 1.0.0 (#914) : MINOS ne détecte ni la version de collation périmée ni l'extension vector non mise à jour ; la reprise est une procédure manuelle

- Preuve : docker/compose-mcp.connected.yaml:359 passe de `pgvector/pgvector:0.8.7-pg17@…` à `1.0.0-pg17@sha256:5b07d56d…` ; docs/user/docker-runtime.md:372-405 (nouvelle section) : « MINOS ne reconstruit pas ces index lui-même » (:380), REINDEX DATABASE / REFRESH COLLATION VERSION / ALTER EXTENSION vector UPDATE à lancer à la main (:392-402) ; production-installation.md:527 et supply-chain.md:161 y renvoient. Aucun code ne lit `datcollversion`, `pg_database_collation_actual_version` ni `extversion` (rg sur *.java, *.ps1, *.sh, *.py : 0) ; le migrateur ne fait que `CREATE EXTENSION IF NOT EXISTS vector` (minos-storage/…/PostgresSchemaMigrator.java:49), qui ne met pas à jour une extension existante. Les clés primaires sont en partie textuelles (PostgresSchemaMigrator.java:89 `PRIMARY KEY(project_id, snapshot_id)` avec snapshot_id text, :103 `stable_key text`) et l'explorateur pagine par `ORDER BY stable_key` (docs/developer/semantic-explorer.md:43). Mutation : section entière retirée de docker-runtime.md -> tous les gates de chaîne d'approvisionnement et check-current-docs rc=0. Dependabot n'ignore pas les majeures pgvector (.github/dependabot.yml:81-93, pas de bloc ignore) : la majeure 1.0 a été prise volontairement.
- Impact : Après une mise à niveau du runtime Docker sur une base existante, si l'opérateur ne lit pas la section, les index sur du texte restent rangés selon l'ancienne glibc (recherches ou unicité pouvant manquer une ligne) et l'extension reste en 0.8.7, sans diagnostic MINOS : seul un WARNING PostgreSQL à la connexion, que le client JDBC ne remonte pas.
- Action : Faire lire par `doctor` / l'action Status du runtime Docker (et par le script d'Upgrade) `datcollversion` contre `pg_database_collation_actual_version(oid)` et `extversion` contre `default_version` de pg_available_extensions, et rendre un diagnostic actionnable qui renvoie à la section ; ajouter ce contrôle à la qualification A→B (qualify-docker-upgrade.ps1) pour qu'une PR d'image qui change de glibc le montre. À défaut, écrire cette limite dans un ADR (Docker / stockage).

**AUD-QUA-29** (Faible, Qualité) — La refonte du registre d'ADR laisse des références périmées : ADR archivés cités par la configuration Claude, ancre cassée, preuves fichier:ligne fausses et chemin vers l'ancien dossier adr/archive

- Preuve : (a) docs/developer/milestone-artifacts.md:39 (page ajoutée par la reclassification de GEN-0043) lie `quality-gates.md#garde-des-numéros-de-jalon-check-milestone-identifierspy` ; le titre réel est « Garde des numéros de jalon dans les noms de production (`check-milestone-identifiers.py`) » (quality-gates.md:114) : ancre absente. Contrôle des liens relatifs et ancres sur tout le dépôt (hors dossiers d'audit 2026-11-15) : c'est la seule rupture nouvelle par rapport à e09fc586 (21 contre 20, les 20 autres préexistantes dans audits/archive). (b) BE-0031…md:142 cite `SemanticSearchService.java:20` pour le plafond de 8 Mio ; la ligne 20 est `MAX_QUERY_CACHE_ENTRIES = 256`, la constante 8 Mio est à :22 — l'ADR du 19/12 citait correctement :22 (BE-0031:117 à e09fc586). (c) ARCH-0082…md:131 cite `docs/user/docker-runtime.md:400` (« Service non qualifié ») : la ligne 400 est une ligne vide ; le texte est à :435. (d) docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md:63 (fichier modifié dans la période) cite `docs/architecture/adr/archive/0046-format-de-snapshot-v3-chaines-utf8.md`, dossier supprimé ; le fichier est docs/project/history/adr/0046-…md. Aucun gate ne les voit : check-current-docs, check-capability-dossiers et check-archived-change-links ne couvrent pas docs/developer, les ADR ni les ancres ; un lien ajouté de docs/developer/archgate.md vers ARCH-0087 supprimé laisse run_gates.py --fast à 33/33 (rejoué). Recoupé par un second vérificateur : .claude/agents/minos-architecture-reviewer.md:14 « (ADR 0042, 0058) », :18 « ADR 0068/0058 », :19 « (ADR 0016, 0017, 0018) » ; .claude/rules/java-production.md:13 « (ADR 0042, 0058) ». ARCH-0058 et ARCH-0018 sont archivés dans la période (docs/project/history/adr/ARCH-0058-declarer-les-usages-de-modules.md : « Superseded by ARCH-0068 (§ 6) » ; ARCH-0018-versioned-public-java-api.md : « Superseded by ARCH-0016 (points 4 à 6) »). Le fichier de l'agent a pourtant été modifié dans la même période (:23), et les scripts ont été réalignés (0057/0058/0087 -> ARCH-0042/ARCH-0068). .claude/rules/adr.md:48-50 exige, au regroupement, de « corriger les points cités dans le code, les gates et la documentation ». Aucun gate ne lit les numéros d'ADR cités dans .claude/.
- Impact : Le lecteur suit un lien qui n'ouvre pas la section, ou une preuve `fichier:ligne` qui ne montre pas ce qu'elle annonce, dans des ADR dont les Écarts se disent « preuves relues le 2026-12-22 » ; la refonte (une centaine de fichiers déplacés ou réécrits) ne repose que sur la relecture pour les liens hors capacités et archives OpenSpec.
- Action : Corriger l'ancre (#garde-des-numéros-de-jalon-dans-les-noms-de-production-check-milestone-identifierspy), BE-0031:142 (:22), ARCH-0082:131 (:435, ou citer la section sans numéro de ligne) et TASKS.md:63 ; étendre check-archived-change-links.py (ou un gate jumeau) aux .md courants de docs/ et .claude/, ancres comprises. Remplacer 0058 par ARCH-0068 § 6 (minos-architecture-reviewer.md:14, :18 ; java-production.md:13) et 0018 par ARCH-0016 points 4 à 6 (:19) ; ajouter .claude/ au périmètre du `git grep` de la procédure de regroupement.

**AUD-QUA-30** (Faible, Qualité) — La commande /minos:adr donne ARCH-0020 comme modèle du gabarit Light, alors qu'il suit le gabarit standard ; aucun ADR du registre ne suit le gabarit Light

- Preuve : .claude/commands/minos/adr.md:20 « Modèles par niveau : ARCH-0020 (light), SEC-0083 (standard), ARCH-0042 (extended) » ; ARCH-0020-minos-nexus-json-boundary.md porte `### Critères de décision` (:16), `### Alternatives` (:22) et `### Réversibilité` (:83), sous-sections du seul gabarit standard (gabarit/template.md:14,18,48), absentes de gabarit/adr-light.md (Context sans sous-section, Consequences sans Réversibilité, :10-41). Inventaire des 30 ADR (titres ###, fins de ligne CRLF retirées) : les 30 ont Critères/Alternatives/Réversibilité, 6 ont en plus Architecture et migration + Suivi (ARCH-0042, ARCH-0068, BE-0065, DATA-0085, GEN-0077, SEC-0070), aucun n'a la forme Light. La règle GEN-0088 ne contrôle que les sous-sections communes (rules.ts:23-28), donc ne voit pas l'écart (déclaré : rules/adr.md:95-97).
- Impact : Un rédacteur ou un agent qui suit /minos:adr pour un arbitrage court copie un ADR standard comme « modèle Light » : le niveau choisi et le modèle cité divergent, et le gabarit Light n'a aucun exemple réel dans le registre.
- Action : Citer un modèle Light réel (en réécrire un, p. ex. ARCH-0020 ou SEC-0075, au gabarit Light) ou retirer « (light) » de adr.md:20 ; éventuellement faire déclarer le niveau dans l'en-tête et le contrôler par la règle.

**AUD-TST-24** (Faible, Tests) — check-milestone-identifiers : l'appel des règles reprises de la règle Archgate GEN-0043 (gates permanents, workflows de jalon) n'est pas couvert par l'auto-test

- Preuve : scripts/quality/check-milestone-identifiers.py:433 `failures += check_permanent_gates(arguments.root) + check_milestone_workflows(arguments.root)` ; le --self-test (:310-352, appelé par self_test :355) appelle les deux règles directement. Mutant sur copie de d9a8508e : ligne :433 remplacée par `pass` -> --self-test rc=0 (« SELF-TEST SUCCESS … permanent gates, subprocess gates and milestone workflows »), gate rc=0 même avec scripts/quality/check-m24-x.py ajouté, alors que la copie saine refuse ce fichier (rc=1). GEN-0043 et sa règle Archgate sont archivés dans la période (docs/project/history/adr/GEN-0043-retrait-des-artefacts-de-jalon.md) : cette ligne est désormais la seule garde de ces deux règles.
- Impact : Une régression du câblage de main() retirerait en silence l'interdiction des numéros de jalon dans les gates permanents et des workflows de jalon automatiques ; ni l'auto-test ni le dépôt propre ne rougiraient.
- Action : Ajouter au --self-test un cas qui exécute main() (ou check complet) sur un arbre temporaire contenant `scripts/quality/check-m24-x.py` et un workflow `m0-x.yml` en `on: push`, et qui attend rc=1 avec les deux messages.

## Non-régression des constats dont un fichier ou un ADR cité a changé

| ID | Statut | Réserve au 23/12 |
|---|---|---|
| AUD-TST-02 | Fermé | — |
| AUD-TST-09 | Fermé avec réserve | Inchangée. |
| AUD-DEP-02 | Fermé avec réserve | Inchangée : l'état i/lf du clone et des worktrees du mainteneur reste invérifiable (src sans .git). |
| AUD-SEC-01 | Fermé avec réserve | Levé le 23/12 : SEC-0083 est acceptée depuis le 2026-12-22 (SEC-0083:36). Reste : La case de la tâche 2.4 reste `[ ]` dans le changement archivé (tasks.md:13) alors que le suivi la dit faite ; la mesure 73/80-19/26 n'est qu'un commentaire, rapport agrégé non lu ici (le build Maven du jour ne produit pas ce rapport agrégé). |
| AUD-DEP-05 | Fermé avec réserve | Nouvelle réserve : docs/developer/supply-chain.md:268 décrit encore l'action retenue en v8.5.1 / commit 70bad232… et ses garanties (scanner 8.5.0.16571, signature GPG par défaut) : la v9.0.0 n'a pas été requalifiée par écrit (voir nouveau constat). Comportement de la v9 non vérifiable hors ligne. |
| AUD-DEP-03 | Fermé avec réserve | Inchangée (secrets Dependabot pour Docker Hub, DOCKER_LOGIN_KEPT) ; le résultat de la qualification A→B sur #914 (pgvector 0.8.7 -> 1.0.0) n'est pas lisible ici. |
| AUD-DEP-06 | Fermé | Réserve antérieure inchangée (récits datés STATUS/ROADMAP, verify-ruleset non rejoué contre GitHub). |
| AUD-DEP-01 | Fermé avec réserve | Inchangée sur le fond : l'image admin embarque toujours les toolchains et le scip-java autonome (Dockerfile.mcp.release:270, :295 `cs bootstrap`) qu'aucun service n'exécute. Les numéros de ligne cités dans la preuve ont bougé (FROM admin :74, Coursier :270-295). |
| AUD-QUA-02 | Fermé avec réserve | Réserve du 20/11 inchangée ; code Java du journal non relu dans ma part, tests Java non exécutés. |
| AUD-SEC-02 | Fermé | — |
| AUD-PERF-10 | Fermé avec réserve | Réserve du 29/11 maintenue. Pas de mesure de performance navigateur. |
| AUD-PERF-04 | Fermé avec réserve | Levé le 23/12 : DATA-0085 est acceptée depuis le 2026-12-22 (DATA-0085:55), même numérotation des points ; la mention « DATA-0085 Proposed » ci-dessous ne vaut plus. Reste : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : Réserves (1), (2), (4), (5) du 19/11 maintenues : DATA-0085 toujours Proposed (DATA-0085:9) ; décodage complet d'un index vectoriel local plus lourd que sa part refait à chaque recherche ; inventaire jugé au fichier entier ; mesure 7.2 non faite (DATA-0085:154 |
| AUD-PERF-05 | Fermé avec réserve | Levé le 23/12 : DATA-0085 est acceptée depuis le 2026-12-22 (DATA-0085:55), même numérotation des points ; la mention « DATA-0085 Proposed » ci-dessous ne vaut plus. Reste : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : DATA-0085 est Proposed. La mesure 2.1 n'est pas faite. Les tests PostgreSQL n'ont pas été rejoués ici (pas de build, pas de serveur). |
| AUD-PERF-06 | Fermé avec réserve | Levé le 23/12 : DATA-0085 est acceptée depuis le 2026-12-22 (DATA-0085:55), même numérotation des points ; la mention « DATA-0085 Proposed » ci-dessous ne vaut plus. Reste : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : DATA-0085 (points 14 et 18) est Proposed. La part « inclure l'index des arêtes entrantes dans requireCacheCoversPersistable » est écartée par ce texte non accepté. Une vue évincée mais encore tenue par une requête n'est plus comptée : c'est un risque déclaré, |
| AUD-PERF-09 | Fermé avec réserve | Inchangée (mesure 3.1 non faite, DATA-0085 Proposed) ; non rejoué (Docker absent). \| Levé le 23/12 : DATA-0085 est acceptée depuis le 2026-12-22 (DATA-0085:55), même numérotation des points ; la mention « DATA-0085 Proposed » ci-dessous ne vaut plus. Reste : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : DATA-0085 est Proposed. La ligne MINOS_MCP_SCRATCH_SIZE manque dans docker/.env.example (seuls MEM_LIMIT, PIDS_LIMIT et CPUS y figurent, l.12-14), reste annoncé par le suivi. La mesure 3.1 n'est pas faite (non reproduit). Le calcul « 2 tas + zone ≤ 3 Gio » ign |
| AUD-PERF-07 | Fermé avec réserve | Réserve du 29/11 maintenue telle quelle. Non mesuré. |
| AUD-PERF-08 | Fermé avec réserve | Réserve du 29/11 maintenue telle quelle. Non mesuré. |
| AUD-TST-08 | Fermé avec réserve | Inchangée (classes UI sans test par décision) ; Gradle non exécuté. |
| AUD-TST-10 | Fermé avec réserve | Inchangée ; aucune mutation PIT rejouée. |
| AUD-ARC-02 | Fermé avec réserve | Réserve inchangée en nature. La référence ARCH-0087 est archivée (docs/project/history/adr/). La règle vit désormais dans ARCH-0042:106-108 (points 19 à 21) et :189 (A11). |
| AUD-ARC-01 | Fermé avec réserve | Inchangée. L'ADR citée ARCH-0087 est archivée sous docs/project/history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md. Le contrat en vigueur est ARCH-0042-racine-de-composition.md, points 15 à 18 (:93-102). |
| AUD-ARC-03 | Fermé | — |
| AUD-ARC-06 | Fermé | Non rejoué : ExitCodeContractParityTest (JUnit, pas de Maven ici). |
| AUD-ARC-08 | Fermé | — |
| AUD-ARC-04 | Fermé | — |
| AUD-QUA-03 | Fermé avec réserve | Mêmes réserves : contrat v1 bilingue jusqu'à une v2. ARCH-0086 est archivé sous docs/project/history/adr/ARCH-0086-langue-des-constantes-des-contrats-publics.md ; la règle vit dans ARCH-0016. Les tests de contrat Java n'ont pas été rejoués. |
| AUD-ARC-07 | Fermé avec réserve | Inchangée (route de l'explorateur en prose). Maven/ArchUnit non exécutés. |
| AUD-DEP-07 | Info | Le décompte « 104 usages » de la preuve d'origine est maintenant 106. |
| AUD-SEC-06 | Info | Pas de test HTTP rejoué (pas de Maven). |
| AUD-SEC-07 | Info | Références de ligne de la preuve obsolètes (docker-runtime.md:385-395 -> :439-442). |
| AUD-SEC-08 | Info | La réserve « java résolu par le PATH de la distribution » est maintenue. La frontière de confiance est maintenant décrite par SEC-0074 ; SEC-0079 est archivé sous docs/project/history/adr/. |
| AUD-SEC-10 | Info | Numéros de ligne décalés (+~47 par rapport à la preuve :780-842). |
| AUD-TST-12 | Info | Décomptes de tests Java (4 315, 36 classes PostgreSQL) non recomptés dans ma part. |
| AUD-ARC-11 | Fermé avec réserve | Résidu FileProgramGraphProvider inchangé et consigné (ARCH-0042:207). |
| AUD-PERF-14 | Fermé avec réserve | Levé le 23/12 : DATA-0085 est acceptée depuis le 2026-12-22 (DATA-0085:55), même numérotation des points ; la mention « DATA-0085 Proposed » ci-dessous ne vaut plus. Reste : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : NON MESURÉ : le temps d'une page (SUIVI Sprint 9, tâche 1.4 [ ] dans openspec/changes/archive/2026-11-20-liberer-la-table-de-symboles-avec-sa-vue/tasks.md:14, qui n'a pas de mesure avant/après). C'est une réserve de performance, pas de correction : la table (O |
| AUD-ARC-12 | Fermé avec réserve | Inchangée. |
| AUD-TST-13 | Fermé | — |
| AUD-ARC-13 | Fermé | Les références ARCH-0087:85 et :101 de la vérification précédente pointent vers un ADR archivé (docs/project/history/adr/ARCH-0087-…). Les emplacements à jour sont ARCH-0042:107 et :189. Le message du garde cite « ADR 0042, point 13 » alors que la règle est le point 20 : référence imprécise, sans effet sur la garde. javap n'a pas été rejoué. |
| AUD-ARC-14 | Fermé avec réserve | Réserve inchangée (hors périmètre du garde). La trace « ARCH-0087:99 » se trouve désormais dans l'ADR archivé docs/project/history/adr/ARCH-0087-…. |
| AUD-ARC-15 | Fermé | L'ARCH-0087 cité est archivé ; la Javadoc pointe maintenant vers ARCH-0042. |
| AUD-ARC-16 | Fermé avec réserve | Réserve (1) maintenue et un peu aggravée : l'en-tête (:4) dit toujours « le dernier au commit 0e969844c, 2026-12-12 » alors que le dossier est modifié par le changement archivé le 2026-12-23 ; persistance-snapshots.md (:128 modifié) garde l'en-tête 64d131e4. |
| AUD-DEP-09 | Fermé avec réserve | Inchangée : authenticité des sommes non vérifiable hors ligne. |
| AUD-DEP-10 | Fermé avec réserve | Inchangée (motif dans une substitution de commande entre guillemets, find/bash -c ; build Docker et M29DockerAdministrationContractTest non exécutés). |
| AUD-DEP-11 | Fermé avec réserve | Maintenue : mutation instantané -> 20991231T000000Z : check-toolchain-baseline, check-tools-manifest, check-workflow-pins, check-image-pins, check-current-docs, check-ci-wiring tous rc=0 ; seul le test Java M29 (non exécuté) l'arrêterait. Conforme à la retenue écrite. |
| AUD-DEP-12 | Fermé avec réserve | Inchangée (code-audit-couverture.md:362 hors liste, formes non lues de la règle 14). |
| AUD-QUA-08 | Fermé | — |
| AUD-SEC-12 | Fermé avec réserve | Pas de Maven : l'IT d'empaquetage et le test-jar construit ne sont pas rejoués. |
| AUD-TST-14 | Fermé avec réserve | Inchangée : le garde seul ne rougit pas. |
| AUD-QUA-09 | Fermé | Réserve d'étiquetage de version antérieure non retravaillée. |
| AUD-ARC-17 | Fermé avec réserve | Inchangée. |
| AUD-TST-15 | Fermé avec réserve | Réserve du 29/11 maintenue. Non compilé ni exécuté (pas de Maven). |
| AUD-ARC-18 | Fermé avec réserve | Inchangée : la protection est portée par l'auto-test, pas par le garde. |
| AUD-DEP-17 | Fermé avec réserve | Réserve résiduelle de DEP-10 seulement (formes de shell déclarées hors périmètre) ; les deux cas de la preuve d'origine sont maintenant rouges. |
| AUD-ARC-19 | Fermé avec réserve | Inchangée (limites de revue écrites). |
| AUD-QUA-13 | Fermé avec réserve | Réserves (1) à (3) inchangées. SEC-0079 est archivé (docs/project/history/adr/SEC-0079-…) ; l'ADR en vigueur est docs/architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md (point 6 à :93). |
| AUD-SEC-16 | Fermé avec réserve | Réserves inchangées (eval, Set-Alias non suivis et documentés). |
| AUD-SEC-17 | Fermé avec réserve | Inchangées (chargement réel depuis les commits épinglés non mesurable ici). |
| AUD-SEC-18 | Fermé avec réserve | Inchangées (limites déclarées). |
| AUD-ARC-20 | Fermé | — |
| AUD-TST-16 | Fermé avec réserve | Inchangée (survivants côté sur-refus de la lecture des supertypes, non rejoués). |
| AUD-QUA-15 | Fermé avec réserve | Même famille, déplacée : audits/README.md:9 dit le sprint 19 « pas encore commencé » alors que GEN-0088:41 se donne pour origine le constat AUD-QUA-28 (sprint 19) et que la PR #915 l'a traité ; SUIVI.md, inchangé, ne le consigne pas. Numéros de PR non vérifiables sans GitHub. |
| AUD-SEC-19 | Fermé avec réserve | Inchangées : (a) clé coupée dans --exec, (c) `New-Item -Path Env:,C:\` et GIT_CONFIG_* dans --exec, non suivis et déclarés. |
| AUD-TST-17 | Fermé avec réserve | Inchangée (M22 de _shell.py côté sur-demande, non rejoué). |
| AUD-QUA-18 | Fermé avec réserve | Non vérifié dans cette part. |
| AUD-QUA-21 | Fermé avec réserve | Inchangée (formes déclarées `Temurin LTS 25`, `Temurin 21-25`). |
| AUD-DEP-19 | Fermé avec réserve | Reste vert : `classpath(platform("com.fasterxml.jackson:jackson-bom:2.23.0"))` seul dans build.gradle.kts:17 -> check-toolchain-baseline rc=0 (classpath() du buildscript non lu) ; LockMode.STRICT de Gradle devrait l'arrêter au build (non exécuté). Sommes de versions non verrouillées encore présentes (jackson 2.21.7 et 2.22.4, jars compris, déjà là le 19/12) : orphelines ou résolues hors verrou, non tranchable sans Gradle. |
| AUD-QUA-22 | Fermé avec réserve | Inchangée pour le reste (dates d'état dans plusieurs fichiers vivants) ; relu seulement pour la ligne :9. |
| AUD-QUA-23 | Fermé avec réserve | Limite déclarée inchangée (texte des mémoires non lu). |
| AUD-TST-19 | Fermé avec réserve | Inchangée (`<` -> `<=` à égalité non couvert ; non rejoué, code identique). |
| AUD-QUA-26 | Fermé avec réserve | Inchangée : la preuve `chemin#méthode` reste lue par sous-chaîne (AUD-QUA-27 rejoué : `#same` et `#Test` passent) ; en-tête du dossier toujours au commit 64d131e4. |
| AUD-TST-20 | Fermé avec réserve | Inchangée : formes non lues par le gate (AUD-TST-22, toujours ouvert). |
| AUD-SEC-20 | Fermé avec réserve | Inchangées ; la lecture de version reste fragile (mutants P2/P7 de AUD-TST-23 toujours vivants). |
| AUD-SEC-21 | Ouvert | — |
| AUD-QUA-27 | Ouvert | — |
| AUD-TST-22 | Ouvert | — |
| AUD-TST-23 | Ouvert | — |

## Code nouveau revu

- **Registre d'ADR** (PR #907, #915, #918, #920) : trois gabarits (Light, Standard, Extended), GEN-0088, 30 ADR en vigueur, 58 archivés, 29 fiches de mise en œuvre ; règles Archgate avec fonctions communes. Restes : AUD-QUA-29, AUD-QUA-30.
- **`doctor` et runs interrompus** (PR #916) : `ResumableRunInventory`, `ResumableRunsSource`, section de `DoctorCommand` ; lecture dégradée volontaire (BE-0039 § 6). Le nom affiché du projet est écrit sans neutraliser les séquences de contrôle, comme dans `project` et `index-status` (AUD-SEC-22).
- **Gates** : renvois d'ADR mis à jour dans les scripts d'architecture et de cohérence ; règle de GEN-0043 reprise dans `check-milestone-identifiers.py` (AUD-TST-24).
- **Dépendances et images** (PR #909 à #919) : montées sans défaut de verrou ; deux restes documentaires ou de détection (AUD-DEP-20, AUD-DEP-21).

## Ce qui reste

- **Sprint 19** (pas commencé) : AUD-SEC-21, AUD-QUA-27, AUD-TST-22, AUD-TST-23.
- **Sprint 20** : AUD-SEC-22, AUD-DEP-20, AUD-DEP-21, AUD-QUA-29, AUD-QUA-30, AUD-TST-24.
- **Réserves de fermeture** (non comptées dans la note) : voir le tableau de non-régression et le fichier `findings.md`.
- **Tâches manuelles** : la case 2.4 d'AUD-SEC-01 et les cases 2.4 et 5.3 des garde-fous restent décochées dans les archives (le suivi porte la preuve) ; montée du `ref` d'Archgate à chacune de ses publications ; échéance de la dérogation OSV au 2027-01-15.
- **Mesures manuelles** : référence du banc (AUD-PERF-13), jeu de 100 000 documents, mesures PIT de minos-storage et minos-explorer, rotation des journaux sous Docker, reprise d'une base existante après le changement de glibc.
