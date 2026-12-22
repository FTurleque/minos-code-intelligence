---
id: ARCH-0017
title: "Exposer MINOS par un serveur MCP local, en STDIO et en lecture seule"
domain: architecture
rules: true
files: ["minos-mcp/src/main/**"]
---

# Exposer MINOS par un serveur MCP local, en STDIO et en lecture seule

## Context

Les agents d'IA et les IDE appellent des outils externes par un protocole standard, le Model Context Protocol (MCP). MINOS doit y répondre pour que ces clients interrogent le code indexé.

Cette ouverture ne doit ni imposer un serveur HTTP, ni créer une logique métier parallèle, ni permettre à un client de modifier un projet sans que l'utilisateur l'ait demandé.

### Critères de décision

1. Un appel MCP ne modifie ni un projet ni son code. Ce critère prime.
2. Aucun service réseau n'est nécessaire pour utiliser MINOS.
3. Les réponses sont celles du cœur métier, avec leurs preuves et leurs limitations.

### Alternatives

Étudiées au jalon M10 en juillet 2026 ([`DECISION_M10.md`](../../project/history/milestones/m10/DECISION_M10.md)) :

- **Serveur HTTP** — écarté : il introduit une écoute réseau, une authentification, un framework web et une configuration de déploiement, alors que le besoin est un serveur local lancé comme sous-processus.
- **Analyses propres au serveur MCP** — écartées : la surface divergerait des services que les autres interfaces utilisent.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M10 (serveur MCP).

MINOS expose un serveur MCP local par l'entrée et la sortie standard du processus (**STDIO**), en lecture seule, construit sur le SDK Java MCP officiel. STDIO répond au besoin sans ouvrir de port.

- Les outils MCP délèguent aux services MINOS existants.
- La surface MCP ne duplique pas le métier.
- Les schémas, les résultats et les erreurs sont bornés.
- Les preuves et les limitations sont conservées dans les réponses.
- Aucun outil MCP de ce contrat ne modifie un projet ou du code.

Le journal de diagnostic privé et facultatif des échecs internes ([SEC-0084](SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md)) n'est pas un état de la consultation. Il ne s'écrit qu'après un échec interne, quand son réglage est actif, dans `MINOS_HOME/logs/internal-failures/`, par la façade `InternalFailureReporter` de `minos-application`. Le code de `minos-mcp/src/main` n'écrit rien lui-même.

Périmètre : `minos-mcp`. Hors périmètre : le choix entre runtime natif et runtime Docker ([ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md)) et la surface HTTP optionnelle d'exploration ([ARCH-0082](ARCH-0082-surface-http-locale-optionnelle-de-consultation.md)).

## Do's and Don'ts

### Do

- Appeler un service MINOS existant depuis chaque outil `minos_*`.
- Donner une borne à chaque schéma, résultat et erreur.
- Rendre les preuves et les limitations avec le résultat.

### Don't

- Ne pas modifier un projet ou du code depuis un outil MCP.
- Ne lancer aucun processus et n'écrire aucun fichier depuis `minos-mcp/src/main`. La sonde client `MinosMcpHandshakeProbe` fait exception tant qu'elle n'importe que le client du SDK.
- Ne rien écrire sur la sortie standard hors du transport MCP.
- Ne pas rendre un serveur HTTP obligatoire.

## Consequences

### Positive

- Les IDE, les agents et les orchestrateurs utilisent MINOS comme fournisseur local de connaissance du code, sans déployer de service réseau dans le cœur.
- Le serveur fonctionne sur un répertoire de données monté en lecture seule.

### Negative

- Un client MCP ne peut pas indexer un projet : l'utilisateur doit passer par la CLI ou l'API Java.
- Un client distant ne peut pas joindre le serveur, qui n'existe que comme sous-processus local.

### Risks

- Une écriture sur la sortie standard hors du transport corrompt le protocole. La règle `mcp-stdout-reserved-for-transport` la refuse.
- Un service appelé par un outil pourrait écrire à l'insu de `minos-mcp`. Les tests sur un `MINOS_HOME` protégé en écriture réduisent ce risque.

### Réversibilité

Ajouter un autre transport ne demande pas de toucher aux services, puisque les outils ne font que déléguer. Autoriser une écriture romprait la garantie sur laquelle reposent les montages en lecture seule du runtime Docker. Un ADR qui remplace celui-ci est nécessaire dans les deux cas.

## Compliance and Enforcement

### Automated Enforcement

- `MinosMcpReadOnlyHomeTest` et `MinosMcpWriteProtectedHomeTest` (`minos-mcp`), par `./mvnw verify` : les outils répondent sur un `MINOS_HOME` protégé en écriture sans le modifier, et n'inspectent pas les runtimes des fournisseurs.
- `M29DockerQueryImageContractTest` (`minos-app`) et `scripts/ci/qualify-docker-release.sh` (workflow `docker-release-validation.yml`) : la qualification interroge le serveur MCP sur un répertoire de données monté en lecture seule.
- Règles Archgate de `ARCH-0017-mcp-stdio-read-only.rules.ts`, par `archgate check --adr ARCH-0017`, sur `minos-mcp/src/main/java`. Aucun gate Python ne fait ces deux contrôles ; `check-private-io.py` ne couvre que les écritures brutes, avec une liste de tolérance.
  - `mcp-no-process-or-file-write` refuse, commentaires et littéraux effacés, tout lancement de processus (`ProcessBuilder`, `Runtime.getRuntime().exec`) et toute écriture de fichier (`Files.write*`, `newOutputStream`, création, copie, déplacement ou suppression, `FileOutputStream`, écritures par `PrivateLocalStorage` ou `DurableAtomicFile`), hors de `MinosMcpHandshakeProbe`.
  - `mcp-stdout-reserved-for-transport` refuse tout `System.out`, `System.setOut` ou `FileDescriptor.out` hors des arguments de `new StdioServerTransportProvider(...)`.

### Manual Enforcement

- Tout outil `minos_*` nouveau ou modifié est en lecture seule, délègue à un service existant et borne sa réponse.

## References

- Vues : [démarrage du serveur MCP](../diagrams/seq-mcp-startup.md), [`surfaces-publiques.md`](../diagrams/capacites/surfaces-publiques.md).
- Décision et contrat du jalon : [`DECISION_M10.md`](../../project/history/milestones/m10/DECISION_M10.md), [`MCP_SERVER.md`](../../project/history/milestones/m10/MCP_SERVER.md).
