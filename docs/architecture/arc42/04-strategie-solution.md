# Section 4 — Stratégie de solution

> Preuves : ADR cités dans cette section, `pom.xml` (reactor), `minos-domain/pom.xml`,
> `minos-engine/pom.xml`.
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 4.1 Principes architecturaux

| # | Principe | ADR |
|---|---------|-----|
| PA-1 | **Agnosticisme du langage et de l'indexeur** : le domaine et le moteur ignorent toute technologie d'indexation spécifique | ARCH-0064 |
| PA-2 | **Négociation par capacités explicites** : un provider déclare ses `IndexerCapability`s ; le moteur sélectionne selon les capacités requises, jamais par nom de langage | ARCH-0064 |
| PA-3 | **Honnêteté des relations** : toute relation porte un `ResolutionStatus` et une `Origin` (provider, run) ; une `Evidence` est exigée d'une relation dérivée ou heuristique, et le normaliseur SCIP en pose une sur chaque relation factuelle | DATA-0010 |
| PA-4 | **Local-first** : aucune communication réseau implicite en mode standard | aucun ADR général ; couche sémantique : BE-0089, points 2 et 10 |
| PA-5 | **Surfaces read-only** : MCP ne mute ni projet, ni code | ARCH-0017 |
| PA-6 | **Promotion atomique des index** : un snapshot est promu atomiquement ou pas du tout | DATA-0006 |
| PA-7 | **Frontières Maven comme garde-fous** : les dépendances interdites ne compilent pas | ARCH-0068 |
| PA-8 | **Fail-closed** : une configuration inconnue ou invalide produit une erreur visible, jamais un fallback silencieux | ARCH-0069 |
| PA-9 | **Couche sémantique optionnelle et reconstruisible** : MINOS reste pleinement utilisable sans embeddings | BE-0089 |
| PA-10 | **Analyse d'impact conservative** : toute limitation est déclarée explicitement dans le rapport | DATA-0010 |

---

## 4.2 Style de décomposition

MINOS applique une architecture **hexagonale (ports & adapters)** organisée en couches Maven :

```
minos-domain          ← modèle de domaine pur, zéro dépendance externe
minos-engine          ← ports (interfaces) et services de requête provider-indépendants
minos-runtime-local   ← infrastructure d'exécution locale de processus providers
minos-storage         ← adaptateurs de stockage : local (fichiers, mémoire) et PostgreSQL / pgvector (optionnel)
minos-provider-scip   ← adapter SCIP : ingestion et lifecycle providers Java/TS/polyglot
minos-integration-git ← adapter Git (JGit)
minos-application     ← services applicatifs partagés (architecture, impact, recherche…)
minos-bootstrap       ← racine de composition : câble les adaptateurs derrière les ports (ARCH-0042)
minos-nexus           ← module de contrat NEXUS (export JSON) ; ni surface ni adaptateur (ARCH-0068 § 2)
minos-cli             ← surface CLI stable
minos-api             ← surface API Java publique versionnée
minos-mcp             ← surface MCP STDIO (SDK Java MCP)
minos-explorer        ← surface HTTP locale d'exploration, optionnelle et en lecture seule (ARCH-0082)
minos-app             ← assemblage final distribué (lanceur, JAR ombré, backends optionnels)
```

La direction des dépendances est strictement ascendante : les couches basses ignorent les couches hautes.

---

## 4.3 Technologies structurantes

| Technologie | Rôle | Module |
|------------|------|--------|
| Java 21 | Langage et runtime | Tous |
| Maven 3 (à partir de 3.9) | Build, frontières et releases CI-friendly | `pom.xml` racine |
| SCIP (protobuf) | Protocole d'indexation sémantique | `minos-provider-scip` |
| SDK Java MCP | Transport MCP STDIO | `minos-mcp` |
| JGit | Intégration Git locale | `minos-integration-git` |
| PostgreSQL / pgvector | Stockage avancé optionnel | `minos-storage` |
| Jackson | Sérialisation JSON (NEXUS, MCP, output) | `minos-storage`, `minos-application`, `minos-provider-scip` |
| JUnit 5 / JaCoCo | Tests et couverture | Tous |
| Conteneur pgvector de test (`scripts/dev/start-test-postgres.sh`) | Serveur des tests d'intégration PostgreSQL, démarré hors de la JVM | `minos-storage` (tests) |
| Inno Setup et jpackage | Distribution Windows : setup, `minos.exe` et son runtime Java | `packaging/windows/`, `scripts/release/` |

La version d'une bibliothèque se lit dans le `pom.xml` racine ou dans celui du module.

---

## 4.4 Mécanismes atteignant les objectifs qualité

| Objectif qualité | Mécanisme | ADR |
|-----------------|----------|-----|
| Exactitude | `ResolutionStatus` et `Origin` sur chaque relation, `Evidence` selon PA-3, `ProviderCapabilityProfile` par provider | DATA-0010, ARCH-0064 |
| Isolement local | Aucun SDK réseau dans `minos-domain`/`minos-engine` | aucun : se lit dans leurs `pom.xml` |
| Extensibilité | `IndexerRegistry`, `IndexerProvider` SPI, `ProviderCapabilityProfile` | ARCH-0064 |
| Stabilité des surfaces | `minos-api` versionné, contrat CLI JSON négocié, MCP read-only | ARCH-0016, ARCH-0017, ARCH-0027 |
| Performance de requête | `SnapshotReadView` en mémoire, index reconstruits depuis le snapshot au premier besoin | ARCH-0056 |
| Résilience | Promotion atomique des snapshots, intégrité vérifiée, fail-closed | DATA-0006, ARCH-0069 |
| Sécurité tenant | Chiffrement AES-256-GCM, HMAC-SHA-256 audit, clés externes | SEC-0071 |

---

## 4.5 Liens vers les ADR principaux

- [ARCH-0064](../adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) — Agnosticisme du langage et de l'indexeur, négociation par capacités
- [ARCH-0017](../adr/ARCH-0017-mcp-stdio-read-only.md) — MCP STDIO read-only
- [ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) — Reactor Maven et frontières
- [BE-0089](../adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md) — Couche sémantique optionnelle
- [ARCH-0069](../adr/ARCH-0069-backends-mcp-natif-et-docker.md) — Backends natif et Docker
