# Section 2 — Contraintes

> Preuves : `pom.xml` (versions enforcer), ADR-0004, ADR-0005, ADR-0017, ADR-0021, ADR-0035, ADR-0037,
> `minos-storage/pom.xml`, `scripts/dev/start-test-postgres.sh`, ADR-0022.
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 2.1 Contraintes techniques imposées

| Réf | Contrainte | Nature | Preuve |
|-----|-----------|--------|--------|
| CT-1 | **Java 21** requis (range `[21,22)`) | Imposée — enforcer Maven | `pom.xml` `<requireJavaVersion>` |
| CT-2 | **Maven 3, à partir de 3.9**, requis (range `[3.9,4.0)`) | Imposée — enforcer Maven | `pom.xml` `<requireMavenVersion>` |
| CT-3 | **Reactor Maven multi-module** : 14 modules enfants + parent | Imposée — ADR-0022 | `pom.xml` `<modules>` |
| CT-4 | Direction de dépendances Maven stricte : `domain → engine → infra → adapters → services → surfaces → app` | Imposée — ADR-0022 | Structure `pom.xml` des modules |
| CT-5 | **SCIP** comme protocole d'interopérabilité d'indexation privilégié | Imposée — ADR-0002 | `minos-provider-scip/pom.xml` |
| CT-6 | **MCP STDIO read-only** — aucune mutation de projet via MCP | Imposée — ADR-0017 | `MinosMcpServer.java` |
| CT-7 | **Shaded JAR** produit par `minos-app` ; point d'entrée `com.minos.cli.MinosLauncher` | Imposée — ADR-0022 | `minos-app/pom.xml` shade plugin |
| CT-8 | **JGit** confiné à `minos-integration-git` | Imposée — ADR-0022 | `minos-integration-git/pom.xml` |
| CT-9 | **PostgreSQL / pgvector** : backend optionnel, qualifié sous Linux contre un serveur de test démarré hors de la JVM (`scripts/dev/start-test-postgres.sh`) | Préférence qualifiée | `PostgresTestSupport`, `.github/workflows/pr-ci.yml` |
| CT-10 | Aucun framework serveur (Spring, Quarkus…) dans le cœur | Imposée — ADR-0004 | Absence de dépendance framework dans `pom.xml` |

---

## 2.2 Contraintes métier

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CM-1 | **Local-first** : aucune donnée de code ne quitte le poste en mode standard | Imposée |
| CM-2 | Agnosticisme du langage et de l'indexeur : aucune décision par `if(java)…if(python)` dans le cœur | Imposée — ADR-0001 |
| CM-3 | Une relation dérivée ou heuristique est refusée à la construction (`Relationship`) dès que la preuve (`Evidence`) ou la confiance manque ; une relation factuelle peut n'en porter aucune, et le normaliseur SCIP en pose toujours une | Imposée — ADR-0010 |
| CM-4 | Aucune suppression d'un ADR accepté ; remplacements uniquement par nouvel ADR | Imposée — politique ADR |
| CM-5 | Le mode équipe est **opt-in** et n'affecte pas le mode local | Imposée — ADR-0035 |

---

## 2.3 Contraintes réglementaires et de confidentialité

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CR-1 | Le code source privé ne doit pas être envoyé à un service cloud sans consentement explicite | Imposée |
| CR-2 | Les clés de chiffrement tenant sont fournies en externe (`MINOS_TEAM_KEY_<KEY_ID>`) ; MINOS ne les génère pas | Imposée — ADR-0035 |
| CR-3 | La chaîne d'audit tenant est vérifiée par HMAC-SHA-256 ; les événements sont immuables | Imposée — ADR-0035 |

---

## 2.4 Contraintes organisationnelles

| Réf | Contrainte | Nature |
|-----|-----------|--------|
| CO-1 | Versions CI-friendly Maven : `${revision}`, override `-Drevision=<version>` en release | Imposée — ADR-0022 |
| CO-2 | Tests unitaires Surefire + tests d'intégration Failsafe qualifient chaque jalon | Imposée |
| CO-3 | Un changement passe la CI sous Windows (Server 2022) et sous Linux (Ubuntu 24.04) | Imposée — ADR-0035 |
| CO-4 | Le plugin IntelliJ est un client externe Java 21 isolé, pas un module interne | Imposée — ADR-0027 |

---

## 2.5 Préférences (non imposées)

- Utilisation de PostgreSQL/pgvector comme backend de stockage avancé (mesures requises avant promotion — ADR-0025).
- Recherche sémantique par vecteurs locale (optionnelle, reconstruisible — BE-0089).
- Mode Docker pour `minos mcp` : un backend de requête en lecture seule (ADR-0037). Il n'exécute aucun provider ; indexer reste le rôle du runtime natif ([SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)).
