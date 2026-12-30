# Section 8 — Concepts transverses

> Preuves : ARCH-0016, ARCH-0017, ARCH-0020, ARCH-0027, ARCH-0056, ARCH-0064, ARCH-0069,
> BE-0089, DATA-0006, DATA-0010, DATA-0034, DATA-0085, SEC-0070, SEC-0071,
> `minos-domain/src/main/java/com/minos/domain/Evidence.java`,
> `minos-storage/src/main/java/com/minos/storage/codec/SnapshotIntegrityService.java`,
> `minos-application/src/main/java/com/minos/application/semantic/EmbeddingProvider.java`.
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 8.1 Identité et accès

- **Mode local** : aucune authentification requise pour la CLI, l'API Java et le MCP. MINOS s'exécute dans le contexte de l'utilisateur système.
- **Explorateur HTTP (optionnel)** : chaque session a son jeton, tiré au démarrage et porté par l'adresse à ouvrir ; une requête d'API sans ce jeton est refusée (ARCH-0082).
- **Mode équipe (opt-in)** : bearer token `mht1` signé HMAC-SHA-256. Rôles : OWNER, ADMIN, CONTRIBUTOR, VIEWER, AUDITOR. Le tenant identity est dérivé du token, jamais accepté comme paramètre d'appel (SEC-0071).
- Le token MCP est fourni via la variable d'environnement `MINOS_TEAM_TOKEN`, jamais en argument de tool (SEC-0071).

---

## 8.2 Sécurité

| Mécanisme | Description | ADR |
|-----------|-------------|-----|
| Chiffrement tenant | AES-256-GCM par tenant, clé dérivée de `MINOS_TEAM_KEY_<KEY_ID>` | SEC-0071 |
| Audit chain | HMAC-SHA-256 sur chaque événement d'audit ; événements chaînés, une altération est refusée à la lecture | SEC-0071 ; spec [`controle-tenant-heberge`](../../../openspec/specs/controle-tenant-heberge/spec.md) |
| Fail-closed | Configuration backend inconnue → erreur immédiate, jamais de fallback silencieux | ARCH-0069 |
| MCP read-only | Aucun tool MCP ne mute le code ou le projet | ARCH-0017 |
| Isolation des artefacts distants | Sources GitHub/GitLab épinglées par SHA de commit, artefacts worker vérifiés | SEC-0070 |

---

## 8.3 Données

- **Modèle de domaine** : `Symbol`, `Relationship`, `Evidence`, `SymbolLocation`, `ProgramGraph` — tous dans `minos-domain`, sans dépendance externe.
- **Snapshots** : sérialisés en binaire dans un format versionné, promus atomiquement, intégrité vérifiée par `SnapshotIntegrityService`. Le format écrit et ceux qui restent lisibles : [dossier `persistance-snapshots`](../diagrams/capacites/persistance-snapshots.md).
- **Relations** : portent obligatoirement `ResolutionStatus`, `RelationshipKind`, `InformationNature` et `Origin` ; `Evidence` et une confiance sont exigées d'une relation dérivée ou heuristique, et le normaliseur SCIP pose une `Evidence` sur chaque relation factuelle (DATA-0010). `RelationshipDirection` est un critère de recherche, pas un champ de la relation.
- **Observations runtime** : conservées séparées des facts statiques, corrélées au snapshot exact de référence (DATA-0034).
- **Vecteurs sémantiques** : stockés avec provider/modèle/dimensions et version des documents, alignés sur le snapshot actif (BE-0089).

---

## 8.4 Interfaces et versionnement

| Surface | Contrat | Versionnement |
|---------|---------|--------------|
| CLI | `MinosCli.run(String[], Appendable, Appendable)` | Stable depuis M9, breaking changes interdits (ARCH-0016) |
| MCP | SDK Java MCP (version dans le `pom.xml` racine), outils nommés `minos_*` | Lecture seule ; schémas, résultats et erreurs bornés (ARCH-0017) |
| API Java | `minos-api` artefact Maven | Versionné indépendamment des modèles internes (ARCH-0016) |
| CLI JSON (IDE) | Protocole JSON versionné négocié par `minos ide handshake` | `protocolVersion` explicite (ARCH-0027) |
| NEXUS | Contrat JSON local versionné | `contractVersion` dans chaque export (ARCH-0020) |
| Backend MCP | `backend.properties` format 1 | `formatVersion=1`, fail-closed sur inconnu (ARCH-0069) |

---

## 8.5 Gestion des erreurs

- Les services retournent des types portant les limitations et le `ResolutionStatus` (non des exceptions de bas niveau).
- `ImpactAnalysisReport` porte une liste de `ImpactLimitation` explicites.
- `IndexerNegotiationResult` indique les capacités absentes ou partielles.
- En CLI, les exit codes sont : 0 = succès, 1 = erreur d'exécution, 2 = erreur d'usage, 3 = résultat partiel (un seul sens pour toutes les commandes : `project list` et la résolution par nom de `inspect`, `project inspect` et `index-status`, quand des entrées du registre sont illisibles, comptées et affichées ; voir `docs/user/cli.md`).
- En MCP, l'échec d'un outil est un résultat marqué `isError`, avec un message public ; le serveur continue de répondre.

---

## 8.6 Résilience

- **Promotion atomique** des snapshots : un snapshot est visible seulement après promotion complète (DATA-0006).
- **Snapshot actif en mémoire** (`SnapshotReadView`) : requêtes rapides sans I/O pour chaque appel, par le port de lecture `CodeKnowledgeReader` (ARCH-0056).
- **Indexation incrémentale** : planifiée uniquement sous preuve explicite de capacité provider (ARCH-0064).
- **Compaction et rétention** : `SnapshotCompactionService`, `SnapshotRetentionService` maintiennent la taille sous contrôle.
- **Fail-closed** sur les configurations inconnues (ARCH-0069).

---

## 8.7 Configuration

| Configuration | Localisation | Description |
|-------------|-------------|-------------|
| MINOS_HOME | Variable d'environnement | Répertoire de données (snapshots, vectors, runtime obs) |
| backend.properties | `$MINOS_HOME/runtime/` | Backend MCP : `native` ou `docker`, format 1 |
| MINOS_HOSTED_MODE | Variable d'environnement | Active le mode équipe (`enabled`) |
| MINOS_TEAM_KEY_<KEY_ID> | Variable d'environnement | Clé maître tenant 256 bits |
| MINOS_TEAM_TOKEN | Variable d'environnement | Bearer token pour les tools MCP équipe |
| revision | Property Maven | Version CI-friendly (`-Drevision=<version>`) |

---

## 8.8 Observabilité

- **`minos doctor`** : diagnostic du poste — ouverture du stockage, état et version des providers, commandes trouvées, confinement, prérequis WSL2 sous Windows, runs à reprendre.
- **`minos index-status`** : état du snapshot actif et métadonnées d'index.
- **`minos providers`** : capacités et état runtime de chaque provider.
- **Exit codes** : observables par les scripts et CI.
- **Journal privé des échecs internes**, désactivé par défaut (`MINOS_DIAGNOSTIC_LOG=enabled`), sous `MINOS_HOME/logs/internal-failures/` ([SEC-0084](../adr/SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md)).
- **Limitations déclarées** dans chaque résultat : `ImpactLimitation`, `CapabilitySupportLevel`.
- Pas de framework d'observabilité réseau (pas de Prometheus, Jaeger) en mode local standard.

---

## 8.9 Persistance

| Store | Technologie | Module |
|-------|------------|--------|
| Snapshots | Fichiers binaires à format versionné | `minos-storage` |
| Vector store | Fichiers locaux | `minos-storage` |
| Runtime observations | Fichiers locaux | `minos-storage` |
| Control plane tenant | Fichier chiffré AES-256-GCM | `minos-storage` |
| Fingerprints | Fichiers locaux (`FileProjectFingerprintSnapshotStore`) | `minos-storage` |
| State d'index | Fichiers locaux (`FileIndexStateStore`) | `minos-storage` |
| Backend avancé (opt-in) | PostgreSQL / pgvector | `minos-storage` |

---

## 8.10 Performance et concurrence

- La `SnapshotReadView` du snapshot actif est construite au premier besoin, mise en cache par le store et partagée en lecture seule : les cas d'usage n'y voient que les lectures de `CodeKnowledgeReader`, jamais l'index mémoire ni ses écritures (ARCH-0056). L'ancienne `SnapshotQueryView`, dépréciée, partage la même vue et le même index.
- Les index en mémoire (symboles, relations) sont reconstruits depuis les facts persistés.
- **Mesure ponctuelle** d'une requête répétée, [relevée le 26 juillet 2026](../../project/history/adr/0022-maven-reactor-and-module-boundaries.md#qualification-finale-s2) : première = 22,6 ms, p50 = 3,88 ms, p95 = 5,34 ms. Le snapshot était alors rechargé à chaque requête, avant la mise en cache de sa vue. Elle n'est pas rejouée : ce n'est pas une référence.
- La recherche sémantique linéaire est volontaire ; une structure ANN n'est introduite que sous mesures (BE-0089).
- L'indexation des providers est un processus externe non bloquant pour la requête.

---

## 8.11 Tests

- **Surefire** : tests unitaires par module.
- **Failsafe** : tests d'intégration dans `minos-app`, sur le JAR ombré (points d'entrée, composition, journalisation, notices).
- **PostgreSQL de test** : les tests de `minos-storage` se connectent à un serveur démarré hors de la JVM (`scripts/dev/start-test-postgres.sh` ou `.ps1`), une base par classe ; sautés et comptés sans serveur, en échec en mode requis (`-Dminos.postgresql.tests.required=true`).
- JaCoCo produit un rapport de couverture agrégé dans `target/site/jacoco-aggregate`.
- Qualification de chaque jalon : tests + replay providers + handshake MCP + distribution.

---

## 8.12 Déploiement et rollback

- Release par `-Drevision=<version>` sur le reactor Maven.
- Artefacts : shaded JAR `minos-code-intelligence-<version>-all.jar`, ZIP Windows, setup Windows (Inno Setup).
- Retour à une version antérieure : reprendre l'ancien programme ne suffit pas, car une version lit les formats de ses aînées, pas l'inverse. Les conditions et la sauvegarde à prendre sont dans le guide d'installation, [« Revenir à une version antérieure »](../../user/production-installation.md#13-bis-revenir-à-une-version-antérieure).
- La bascule backend (natif → Docker) est transactionnelle : prepare → validate → handshake → écriture atomique (ARCH-0069, § 6).
