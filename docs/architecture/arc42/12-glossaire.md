# Section 12 — Glossaire

> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## Termes métier

| Terme | Définition |
|-------|-----------|
| **Code Intelligence** | Ensemble des capacités permettant de naviguer, comprendre et analyser du code source : définitions, références, implémentations, callers/callees, impact, architecture |
| **Snapshot** | Image point-in-temps des faits de code indexés (symboles, relations) pour un projet, promue atomiquement |
| **Capacité (IndexerCapability)** | Fonctionnalité déclarée explicitement par un provider : `SYMBOLS`, `REFERENCES`, `IMPLEMENTATION_RELATIONS`, `CALL_RELATIONS`, etc. |
| **Provider** | Composant qui implémente le port `IndexerProvider` pour un outil d'indexation donné (ex : SCIP Java) |
| **Fact** | Donnée structurée et traçable (symbole, relation) issue d'un provider d'indexation |
| **Impact** | Estimation conservative de l'ensemble des symboles potentiellement affectés par la modification d'un symbole donné |
| **Tenant** | Unité d'isolement dans le mode équipe opt-in (workspace partagé, RBAC, audit) |
| **Workspace** | Espace de travail partagé entre membres d'un tenant |

---

## Termes techniques

| Terme | Définition |
|-------|-----------|
| **SCIP** | Source Code Intelligence Protocol — protocole Protobuf agnostique du langage pour représenter les résultats d'indexation sémantique (symboles, occurrences, relations) |
| **Glean** | Fact store open-source de Meta pour la Code Intelligence ; envisagé derrière le port `CodeKnowledgeStore` (DATA-0085), aucun adaptateur n'est livré |
| **MCP** | Model Context Protocol — protocole JSON-RPC 2.0 STDIO permettant aux agents IA de consommer MINOS comme fournisseur de contexte |
| **NEXUS** | Orchestrateur externe consommant l'export JSON de snapshot normalisé MINOS |
| **Shaded JAR** | JAR autonome contenant MINOS et toutes ses dépendances (produit par `maven-shade-plugin` dans `minos-app`) |
| **CodeKnowledgeReader** | Port de lecture du moteur : les lectures de la connaissance du code dont ont besoin les cas d'usage de requête, sans écriture (ARCH-0056) |
| **CodeKnowledgeStore** | Port du moteur qui étend `CodeKnowledgeReader` avec la voie d'écriture de l'ingestion, provider-indépendant |
| **SnapshotReadView** | Vue de lecture du snapshot actif, construite une fois et mise en cache par le store, permettant des requêtes sans I/O par `CodeKnowledgeReader` |
| **SnapshotQueryView** | Vue du snapshot actif qui expose l'index mémoire ; dépréciée depuis 1.3.0 au profit de `SnapshotReadView`, conservée sans retrait programmé |
| **Evidence** | Type du domaine portant une preuve d'une relation : type de preuve, description, extrémités, emplacement et poids facultatifs. Le provider est porté par `Origin` |
| **ResolutionStatus** | État de résolution d'un symbole ou d'une relation (`RESOLVED`, `PARTIALLY_RESOLVED`, `UNRESOLVED`, `HEURISTIC`) |
| **ProgramGraph** | Graphe de programme capability-honest : nœuds et arêtes typés, avec capacités et limitations déclarées |
| **EmbeddingProvider** | Port SPI pour les providers de vecteurs sémantiques (optionnel) |
| **HMAC-SHA-256** | Algorithme de signature utilisé pour les tokens bearer `mht1` et la chaîne d'audit tenant |
| **AES-256-GCM** | Algorithme de chiffrement symétrique utilisé pour le control plane tenant |
| **JGit** | Bibliothèque Java pure implémentant le protocole Git, utilisée par `minos-integration-git` |
| **Serveur PostgreSQL de test** | Conteneur pgvector démarré par `scripts/dev/start-test-postgres.sh` (ou `.ps1`) sur `127.0.0.1`, auquel se connectent les tests d'intégration PostgreSQL |
| **CI-friendly version** | Pattern Maven `${revision}` permettant de définir la version au build sans modifier les POM |
| **ProcessBuilder** | API Java utilisée par `minos-runtime-local` pour lancer les processus indexeurs externes |

---

## Acronymes

| Acronyme | Développement |
|---------|--------------|
| ADR | Architecture Decision Record |
| CLI | Command-Line Interface |
| MCP | Model Context Protocol |
| SCIP | Source Code Intelligence Protocol |
| SPI | Service Provider Interface |
| RBAC | Role-Based Access Control |
| ANN | Approximate Nearest Neighbor |
| JVM | Java Virtual Machine |
| JAR | Java Archive |
| JDBC | Java Database Connectivity |
| STDIO | Standard Input / Output |
| JSON | JavaScript Object Notation |
| HMAC | Hash-based Message Authentication Code |
| GCM | Galois/Counter Mode (chiffrement authentifié) |
| NEXUS | Nom propre — orchestrateur externe MINOS |
| CPG | Code Property Graph |
