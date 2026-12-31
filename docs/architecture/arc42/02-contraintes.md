# Section 2 — Contraintes

> Preuves : `pom.xml` (versions enforcer), GEN-0077, ARCH-0017, ARCH-0064, ARCH-0069, SEC-0071,
> `minos-storage/pom.xml`, `scripts/dev/start-test-postgres.sh`, ARCH-0068.
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 2.1 Contraintes techniques imposées

| Réf | Contrainte | Nature | Preuve |
|-----|-----------|--------|--------|
| CT-1 | **Java 21** requis (range `[21,22)`) | Imposée — enforcer Maven | `pom.xml` `<requireJavaVersion>` |
| CT-2 | **Maven 3, à partir de 3.9**, requis (range `[3.9,4.0)`) | Imposée — enforcer Maven | `pom.xml` `<requireMavenVersion>` |
| CT-3 | **Reactor Maven multi-module** : 14 modules enfants + parent | Imposée — ARCH-0068 | `pom.xml` `<modules>` |
| CT-4 | Direction de dépendances Maven stricte : `domain → engine → infra → adapters → services → surfaces → app` | Imposée — ARCH-0068 | Structure `pom.xml` des modules |
| CT-5 | **SCIP** comme protocole d'interopérabilité d'indexation privilégié | Imposée — ARCH-0064 | `minos-provider-scip/pom.xml` |
| CT-6 | **MCP STDIO read-only** — aucune mutation de projet via MCP | Imposée — ARCH-0017 | `MinosMcpServer.java` |
| CT-7 | **Shaded JAR** produit par `minos-app` ; point d'entrée `com.minos.cli.MinosLauncher` | Imposée — ARCH-0068 | `minos-app/pom.xml` shade plugin |
| CT-8 | **JGit** confiné à `minos-integration-git` | Imposée — ARCH-0068 | `minos-integration-git/pom.xml` |
| CT-9 | **PostgreSQL / pgvector** : backend optionnel, qualifié sous Linux contre un serveur de test démarré hors de la JVM (`scripts/dev/start-test-postgres.sh`) | Préférence qualifiée | `PostgresTestSupport`, `.github/workflows/pr-ci.yml` |
| CT-10 | Aucun framework serveur (Spring, Quarkus…) dans le cœur | Imposée — GEN-0077 | Absence de dépendance framework dans `pom.xml` |

---

## 2.2 Contraintes métier

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CM-1 | **Local-first** : aucune donnée de code ne quitte le poste en mode standard | Imposée |
| CM-2 | Agnosticisme du langage et de l'indexeur : aucune décision par `if(java)…if(python)` dans le cœur | Imposée — ARCH-0064 |
| CM-3 | Une relation dérivée ou heuristique est refusée à la construction (`Relationship`) dès que la preuve (`Evidence`) ou la confiance manque ; une relation factuelle peut n'en porter aucune, et le normaliseur SCIP en pose toujours une | Imposée — DATA-0010 |
| CM-4 | Aucune suppression d'un ADR accepté ; un ADR amendé est remplacé par un nouvel ADR ou un ADR consolidé, puis archivé | Imposée — GEN-0088, point 5 |
| CM-5 | Le mode équipe est **opt-in** et n'affecte pas le mode local | Imposée — SEC-0071 |

---

## 2.3 Contraintes réglementaires et de confidentialité

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CR-1 | Le code source privé ne doit pas être envoyé à un service cloud sans consentement explicite | Imposée |
| CR-2 | Les clés de chiffrement tenant sont fournies en externe (`MINOS_TEAM_KEY_<KEY_ID>`) ; MINOS ne les génère pas | Imposée — SEC-0071 |
| CR-3 | La chaîne d'audit tenant est vérifiée par HMAC-SHA-256 ; les événements d'audit sont chaînés et une altération est refusée à la lecture | Imposée — SEC-0071 ; spec [`controle-tenant-heberge`](../../../openspec/specs/controle-tenant-heberge/spec.md) |

---

## 2.4 Contraintes organisationnelles

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CO-1 | Versions CI-friendly Maven : `${revision}`, override `-Drevision=<version>` en release | Imposée — ARCH-0068 |
| CO-2 | Tests unitaires Surefire + tests d'intégration Failsafe qualifient chaque jalon | Imposée |
| CO-3 | Un changement passe la CI sous Windows (Server 2022) et sous Linux (Ubuntu 24.04) | Imposée — [politique de toolchain](../../developer/TOOLCHAIN_POLICY.md), checks `Verify` de `.github/required-checks.json` |
| CO-4 | Le plugin IntelliJ est un client externe Java 21 isolé, pas un module interne | Imposée — ARCH-0027 |

---

## 2.5 Préférences (non imposées)

- Utilisation de PostgreSQL/pgvector comme backend de stockage avancé, optionnel (ARCH-0068).
- Recherche sémantique par vecteurs locale (optionnelle, reconstruisible — BE-0089).
- Mode Docker pour `minos mcp` : un backend de requête en lecture seule (ARCH-0069). Il n'exécute aucun provider ; indexer reste le rôle du runtime natif ([SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)).
