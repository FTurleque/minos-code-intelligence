# Registre des risques

Dernière réconciliation : **30 décembre 2026**. **PR #227 intégrée**, puis **PR #228 intégrée** dans `develop` après qualification du head `1a551ff72f95db4e14e8a9597d897491b9c1589a`, merge signé `a042e97ac5e3e2ab7207fa603d85563ea1f71712`.

Le réaudit complet de ce merge a ouvert une remédiation quota/readiness distincte (R-23 et R-24), intégrée par la PR #229 ; les deux risques sont clos, avec la limite écrite pour R-24 (voir ci-dessous). La version historique détaillée du registre avant la campagne post-#226 est conservée intégralement dans [`../../project/history/reconciliations/risk-register-pre-post226-audit-20260821.md`](../../project/history/reconciliations/risk-register-pre-post226-audit-20260821.md).

Réaudit complémentaire **30 août 2026** : les 17 issues Sonar signalées sur la PR #259 ont été corrigées (PR #262), la mise en cache du handshake `MinosCliClient` a été durcie contre un remplacement de binaire en place (PR #263), `docs/architecture/arc42/11-risques-dette.md` a été réconcilié avec cet état réel (PR #264), et un gate `Docker upgrade evidence gate` bloquant a été introduit pour empêcher une promotion `main` sans preuve d'upgrade A→B réelle pour le SHA candidat exact (PR #265, voir **R-25** ci-dessous, clos le 2026-11-15).

## Risques actifs / résiduels

| Réf | Titre | P | I | Exposition | Statut | Mitigation durable |
|---|---|---:|---:|---:|---|---|
| R-04 | ANN non encore décidé | Faible | Moyen | Faible | Watchlist | Aucun claim ANN ; décision uniquement après mesure. |
| R-09 | Disponibilité des primitives sandbox / délégation cgroup | Moyenne | Élevé | Moyenne | Mitigé / capability-honest | Linux sonde bubblewrap/userns/cgroup ; Windows exige désormais un probe réel AppContainer + Job Object avant qualification ; absence de primitive qualifiée => fail-closed. |
| R-10 | Dérive future de provenance supply-chain | Faible | Élevé | Moyenne | Mitigé / surveillé | Actions par SHA, images/dépendances épinglées ou checksummées quand la garantie est revendiquée, gates packaging/release. |
| R-11 | Pas de quota disque kernel par job | Moyenne | Élevé pour hostile | Moyenne | Résiduel / assumé | Quota d'écriture supervisé + kill du job ; jamais présenté comme `OS_ENFORCED`. Le worker hostile/distant reste fail-closed (SEC-0070). Aucun mécanisme retenu sous Windows (SEC-0070, « Context » et § 5) ; sous Linux, [étude partielle du 2026-12-29](../../project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md), rien d'implémenté (DT-13). |
| R-12 | Disponibilité de la frontière forte CLI IntelliJ | Faible | Moyen | Faible | Mitigé / capability-honest | Job Object Windows / systemd scope Linux ; absence => fail-closed ; launchers d'autorité depuis racines système qualifiées. |
| R-13 | Graphe transitif Coursier scip-java non locké repository-owned | Faible | Moyen | Faible | Assumé / observable | Coordonnée/version et launcher épinglés ; l'ensemble des jars résolus est comparé à une empreinte SHA-256 du catalogue avant toute exécution (`SCIP_JAVA_CLASSPATH_SHA256`) ; aucune claim bit-reproducible sans lock transitif. Dans l'image Docker d'administration, le lanceur hors verrou n'est exécuté que pour afficher sa version (`minos-provider-probe`), sur aucun code de projet : aucun provider n'indexe en conteneur (SEC-0074). |
| R-20 | Fallback Windows de lecture confinée moins fort que `openat` | Faible | Moyen | Faible | Résiduel / capability-honest | `NOFOLLOW_LINKS`, revalidation et rejet `isOther()` ; seule `SecureDirectoryStream` revendique la preuve handle-relative. |
| R-28 | Release Windows non signée par Authenticode : l'installateur, les zips et les exécutables qu'ils contiennent ne portent aucune signature d'éditeur (AUD-DEP-06) | Certaine | Faible (avertissement SmartScreen « éditeur inconnu » au premier lancement) | Faible | **Accepté jusqu'au 2027-10-24** (décision du propriétaire, 2026-10-24) | Motif : aucun service de signature n'est accessible à un mainteneur individuel établi en France au 2026-10-24. Azure Artifact Signing n'est ouvert qu'aux particuliers des États-Unis et du Canada et aux organisations ; SignPath Foundation exige une licence OSI pour tout le projet ; un certificat OV exige un module matériel, donc un runner auto-hébergé. Ce qui protège à la place : l'attestation de provenance `actions/attest-build-provenance` du job `publish` de `release-windows.yml` sur chaque fichier publié, vérifiable par `gh attestation verify <fichier> --repo FTurleque/minos-code-intelligence`, et les sommes SHA-256 publiées. L'état est écrit, jamais présumé : manifeste de release (`"authenticode": {"required": false, "state": "unsigned"}`), texte de la release (`scripts/release/release-integrity-notes-unsigned.md`), `docs/user/production-installation.md`. Le garde-fou `MINOS_REQUIRE_SIGNED_RELEASE` reste en place : activer la signature sera un réglage et un mode de signature (avec son ADR), pas un chantier. Révision : à la création d'une structure juridique dans l'Union européenne, ou dès que des utilisateurs bloquent sur SmartScreen ; au plus tard le 2027-10-24. |

## Risques résolus / reclassés récemment

| Réf | Ancien risque | Résolution |
|---|---|---|
| R-01 | Parité Docker incomplète | Résolu par M29 / PR #108. |
| R-02 | CI automatique de PR manquante | Résolu : PR Validation Linux/Windows, OSV, JaCoCo et workflows spécialisés. |
| R-03 | Provider sémantique réel manquant | Résolu par Ollama qualifié, avec fallback local-hash explicite. |
| R-05 | Plugin IntelliJ non qualifié | Résolu : build/tests/structure + Plugin Verifier. |
| R-06 | ADR-0036 non finalisé | Résolu après M28 et qualification sandbox. |
| R-07 | Tests cross-boundary insuffisants | Réduit : API/CLI/MCP/remote/packaging/PostgreSQL/IntelliJ/sandbox + tests adversariaux Windows/Linux. |
| R-08 | PostgreSQL backend non promu | Résolu par M30 et hardening transactionnel/TLS. |
| R-14 | Divergence autonome/snapshot autoritatif | Résolu par réconciliation fail-closed commune. |
| R-15 | Confusion d'identité stores file-backed | Résolu par validation UUID lookup/listing. |
| R-16 | Containment créé avant armement cleanup | Résolu : lifecycle englobe transform/validation/pré-start/exécution. |
| R-17 | Provenance launcher IntelliJ depuis un projet non fiable | Résolu par **PR #226**. |
| R-18 | Egress réseau d'un descendant repository-controlled dans un provider | Résolu par **PR #227** : aucun `ALLOW` implicite ; `networkPolicy()` reste `DENY` par défaut. |
| R-19 | Résolution d'exécutable influencée par le CWD via PATH relatif/vide | Résolu par **PR #227**. |
| R-21 | Exécutable d'autorité sandbox substituable via PATH absolu | Résolu par **PR #228** : commandes d'autorité Linux root-owned depuis racines système ; PowerShell/cmd ancrés à System32 ; `ComSpec` refusé. |
| R-23 | Perte de visibilité du quota filesystem managed-local-provider | Résolu, clos le 2026-12-28 (décision du propriétaire), par la PR #229 (tête `c24b58b5a94bd50d2b0bfad43a783a38d0ae5e27`, fusion `580f0906bd0b8b2b33cea2dae9a0880b6e1c6813`, contrôles verts sur Ubuntu 24.04 et Windows Server 2022) : une perte réelle de visibilité est une violation qui tue le job. Test : `ProviderWriteQuotaSupervisorTest#lossOfVisibilityIsAContainmentBreach`, sous POSIX. |
| R-24 | Stockage privé AppContainer hors budget et `READY` Windows trop optimiste | Résolu, clos le 2026-12-28 (décision du propriétaire), par la PR #229 (tête `c24b58b5a94bd50d2b0bfad43a783a38d0ae5e27`, fusion `580f0906bd0b8b2b33cea2dae9a0880b6e1c6813`, contrôles verts sur Ubuntu 24.04 et Windows Server 2022) : budget partitionné, registre privé non mutable, superviseur armé avant `ResumeThread`, probe réel avant qualification. Test : `WindowsAppContainerWorkerSandboxBackendTest#realWindowsSandboxUsesAppContainerJobLimitsAndBlocksNetworkHostWriteAndPrivateRegistryWrite`. **Limite** : aucun test ne dépasse réellement le budget de fichiers privés ; seuls le plan et le texte du lanceur sont contrôlés. |
| R-25 | Aucun runner self-hosted `minos-docker` enregistré : la promotion ne pouvait produire de preuve Docker A→B réelle pour le candidat | Clos le 2026-11-15 : la preuve A→B est produite sur un runner GitHub-hébergé (`ubuntu-24.04`) par `.github/workflows/release-promotion-gate.yml`, à chaque PR vers `main`, et un runner auto-hébergé est interdit par `scripts/remediation/check-audit-remediation-v2.py` ; la branche `develop` n'est plus utilisée. Le check `Docker upgrade evidence gate` reste exigé sur `main` (ruleset « Release promotion gate (main only) »). |
| R-26 | Runtime Java hors support : tous les livrables tournaient sur le JDK 24, sans correctif depuis juillet 2025 (AUD-DEP-01) | Résolu par la baseline Java 21 LTS (GEN-0077) : `maven.compiler.release` 21, enforcer `[21,22)`, images `eclipse-temurin:21`, gate `check-toolchain-baseline.py` ; la politique de toolchain date la fin de support (décembre 2029) et ouvre le changement suivant douze mois avant. |
| R-29 | Un avis OSV sur le classpath verrouillé de scip-java 0.13.2 (`scip-java-classpath.lock.json`, AUD-DEP-03) : `GHSA-xxph-c9ww-hj94` (guava 33.6.0-jre) | Résolu le 2026-11-10 (PR #711) par un forçage nominatif ([ADR BE-0065](../adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md), changement OpenSpec `forcer-guava-dans-le-classpath-de-scip-java`) : guava est forcé en 33.7.2-jre dans le verrou (entrée `forcedVersions` avec l'avis et sa raison, somme SHA-256 égale à celle de Maven Central, vérifiée à l'installation), l'installation applique le forçage par `--force-version`, et une indexation Java réelle hors ligne sous bubblewrap le prouve (`qualify-linux-offline-maven-index.sh`, WSL2, 2026-11-10 : « artifact produced, designated repository unchanged »). La dérogation de `embedded-tools-advisory-waivers.json` est retirée. Le forçage se retire dès qu'une version de scip-java embarque guava ≥ 33.7.2. |
| R-30 | Un avis OSV sur le verrou de scip-python (`scip-python-package-lock.json`, AUD-DEP-03) : `GHSA-g3hv-75wg-m249` (CVE-2026-118764, minimatch 3.1.5) | Résolu le 2026-11-11 : GitHub a restreint l'avis aux versions `>= 7.0.0, < 11.0.1` (mise à jour du 2026-11-04, reprise par OSV le même jour) ; minimatch 3.1.5, apporté par glob 7.2.3 dans l'arbre de scip-python, n'est plus déclaré affecté (requête OSV sur `minimatch@3.1.5` : aucun avis). La dérogation `osv-scanner.toml` de `minos-provider-scip` est retirée et le verrou est inchangé. |
| R-27 | Quatre CVE (CVE-2026-71290, CVE-2026-64607, CVE-2026-54399, CVE-2026-54428) de `httpclient5` 5.5.1 et `httpcore5` 5.3.6, recopiés dans `docker-java-transport-zerodep` 3.7.1 qu'embarquait Testcontainers 2.0.5 (MINOS-AUD-H03, AUD-DEP-14) | Résolu le 2026-11-10 (PR #713) par le changement OpenSpec `tester-postgresql-sans-testcontainers` : Testcontainers et docker-java ne font plus partie des dépendances ; les tests PostgreSQL se connectent à un conteneur démarré par le job CI ou par `scripts/dev/start-test-postgres.(sh\|ps1)`. Preuve : `./mvnw -B -ntp dependency:tree` sans `org.testcontainers` ni `com.github.docker-java` (13 modules). Le rapport `-Paudit-dependency-check-tests` sans les quatre CVE est attendu du job Dependency-Check de la CI. |
| R-22 | Contrat hostile réutilisé par erreur pour le provider local | Résolu par **PR #228** : qualification managed-local distincte et sélecteur distant hostile inchangé. |

## Dette technique active

| Réf | Description | Priorité | État |
|---|---|---:|---|
| DT-06 | Décider ANN uniquement après mesure d'un besoin réel | Faible | Watchlist |
| DT-08 | Augmenter progressivement les seuils JaCoCo avec des tests comportementaux utiles | Faible | Continu |
| DT-09 | Étudier un lock transitif repository-owned pour Coursier si la reproductibilité bit-à-bit devient contractuelle | Faible | Watchlist |
| DT-11 | Instabilité ponctuelle apt/mirror GitHub-hosted pour le toolchain sandbox Linux | Faible | Mitigé / surveillé par timeout + fallback miroir |
| DT-12 | Évaluer une primitive Windows native handle-relative/file-identity si une équivalence stricte `openat` devient nécessaire | Faible | Watchlist ; aucun faux claim |
| DT-13 | Quota d'écriture par job imposé par le noyau, sous Linux seulement : questions laissées sans réponse par l'[étude du 2026-12-29](../../project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md) | Moyenne | Étude partielle, essais sous WSL2 seulement ; rien d'implémenté, aucun besoin confirmé. Sans réponse : montage sans droit ni réglage supplémentaire sur Ubuntu 24.04 natif (Q1), coût en mémoire sur un grand projet (Q4), voie `fuse2fs` (Q5). **Question au propriétaire :** essayer Q1 sur un Ubuntu 24.04 natif, ou fermer DT-13 ? Aucune des deux réponses ne rouvre SEC-0070 |

## Barrières anti-régression de la remédiation courante

- `ProviderWriteQuotaSupervisor` tue le job sur perte réelle de visibilité et possède un test adversarial FD-ouvert/répertoire illisible ;
- le budget Windows reste borné à la somme du quota roots explicites et du quota stockage privé AppContainer ;
- le stockage registre privé AppContainer reçoit un deny d'écriture avant reprise du child ;
- le stockage fichier privé est supervisé avant `ResumeThread` et une perte de visibilité tue le Job Object ;
- la découverte Windows doit réussir un probe réel AppContainer/Job Object ;
- la qualification provider gérée dépend du sandbox réellement utilisé à l'exécution ;
- le worker distant reste basé sur `supportsUntrustedCode()` et exige toujours le hard filesystem quota hostile ;
- les jobs « Verify » (Linux et Windows) de `pr-ci.yml` exécutent `mvn verify`, les tests réels et la couverture ciblée ; le job `invariants` du même fichier joue les gates documentaires ;
- le gate post-#228 exige que STATUS, ROADMAP et ce registre présentent #228 comme intégrée avec head `1a551ff72f95db4e14e8a9597d897491b9c1589a` et merge `a042e97ac5e3e2ab7207fa603d85563ea1f71712`.

Un risque n'est pas clos par la seule présence du code sur sa branche : la clôture exige la qualification de la tête exacte, puis une fusion explicite.
