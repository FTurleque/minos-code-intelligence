# Section 3 — Contexte et périmètre

> Preuves : ARCH-0017, ARCH-0020, ARCH-0027, ARCH-0069, BE-0065, SEC-0070, `MinosCli.java` (USAGE),
> `minos-mcp/pom.xml`, `minos-nexus/pom.xml`, `minos-integration-git/pom.xml`.
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 3.1 Frontière du système

MINOS Code Intelligence est un **composant local** qui s'exécute sur le poste du développeur ou dans un conteneur Docker.
Il **reçoit** des requêtes de ses consommateurs (CLI, MCP, API Java, NEXUS) et **émet** des résultats JSON structurés.
Il **ne stocke pas** de code sur un serveur distant et **ne s'authentifie pas** auprès de services cloud en mode standard.

---

## 3.2 Acteurs et systèmes externes

| Acteur / Système | Stéréotype | Direction | Description |
|-----------------|-----------|-----------|-------------|
| Développeur | `«Person»` | → MINOS | Invoque la CLI ou le plugin IntelliJ |
| Agent IA (Claude Code, Copilot, Codex) | `«Person»` | → MINOS MCP | Consomme les outils MCP STDIO |
| Plugin IntelliJ | `«Software System»` | → CLI JSON | Client Java 21 externe négociant le protocole CLI JSON versionné (ARCH-0027) |
| Orchestrateur NEXUS | `«Software System»` | ← MINOS | Reçoit l'export JSON du snapshot normalisé (ARCH-0020) |
| Dépôt GitHub / GitLab | `«Software System»` | → MINOS | Source de révisions distantes immuables, matérialisées par `minos remote materialize` (SEC-0070). `minos remote index` est refusé sur tous les OS, par décision ([SEC-0070](../adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)) |
| Navigateur local | `«Person»` | → explorateur MINOS | Consulte l'index sémantique sur la boucle locale, si `minos explorer serve` est lancé ([ARCH-0082](../adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md)) |
| Docker Daemon | `«Software System»` | → MINOS | Backend de requête MCP optionnel (ARCH-0069) ; n'exécute aucun provider ([SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) |
| Indexeur SCIP Java | `«Software System»` | → MINOS | Processus externe produisant un artefact `.scip` ; bloqué sous Windows natif, lancé dans une distribution WSL2 (SEC-0074) |
| Indexeur SCIP TypeScript | `«Software System»` | → MINOS | Processus externe produisant un artefact `.scip` |
| Indexeurs SCIP polyglottes (Go, Rust, C/C++, .NET, Python) | `«Software System»` | → MINOS | Processus externes, qualifiés avec contraintes (BE-0065) ; versions, langages et capacités dans le [catalogue généré](../../developer/generated/product-facts.md#providers-qualifiés) |
| PostgreSQL / pgvector | `«Software System»` | ↔ MINOS | Backend de stockage avancé optionnel |

---

## 3.3 Interfaces sortantes

| Interface | Protocole | Sens | Consommateur |
|-----------|----------|------|-------------|
| CLI JSON | Document JSON / STDOUT | MINOS → | IntelliJ, scripts |
| MCP STDIO | JSON-RPC 2.0 / STDIO | MINOS → | Agents IA |
| API Java (`minos-api`) | Appel de méthode JVM | MINOS → | Intégrateurs Java |
| Contrat JSON NEXUS | Document JSON / STDOUT | MINOS → | Orchestrateur NEXUS |
| Explorateur sémantique (optionnel) | HTTP en boucle locale, lecture seule | MINOS → | Navigateur de la même machine |

---

## 3.4 Diagramme C4 — Context

```mermaid
flowchart LR
    dev(["Développeur"])
    agent(["Agent IA<br/>Claude Code, Copilot, Codex"])
    ide["Plugin IntelliJ<br/>client Java 21 externe"]
    nav(["Navigateur<br/>même machine"])

    minos[["MINOS<br/>moteur local-first<br/>de code intelligence"]]

    nexus["Orchestrateur NEXUS"]
    git["GitHub / GitLab"]
    scip["Indexeurs SCIP<br/>providers du catalogue généré"]
    docker["Docker Daemon<br/>backend de requête MCP"]
    pg[("PostgreSQL / pgvector")]

    dev -->|"CLI"| minos
    ide -->|"CLI JSON versionné"| minos
    agent -->|"MCP STDIO"| minos
    nav -.->|"HTTP en boucle locale, optionnel"| minos

    minos -->|"export JSON local"| nexus
    minos -.->|"matérialise des révisions, optionnel"| git
    minos -->|"lance les indexeurs"| scip
    minos -.->|"optionnel"| docker
    minos -.->|"optionnel"| pg
```

Traits pleins : usage courant. Traits pointillés : optionnel.
