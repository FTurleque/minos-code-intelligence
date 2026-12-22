---
id: ARCH-0027
title: "Traiter le plugin IntelliJ comme un client externe du protocole CLI versionné"
domain: architecture
rules: true
files: ["minos-intellij/**"]
---

# Traiter le plugin IntelliJ comme un client externe du protocole CLI versionné

## Context

Un développeur veut consulter MINOS depuis IntelliJ sans passer par un terminal. Le plugin s'exécute dans la machine virtuelle Java (JVM) de l'IDE, dont la version est fixée par IntelliJ et non par MINOS : la plateforme visée est en Java 21, alors que MINOS est en Java 24 au moment du choix. La baseline de MINOS est depuis Java 21 elle aussi ([GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md)). C'est une frontière de processus, et non de version Java, qui sépare le plugin et MINOS.

Le plugin doit rester optionnel, ne pas dupliquer le métier et détecter proprement une incompatibilité avec la version de MINOS installée.

### Critères de décision

1. Le plugin et le moteur évoluent sans se casser, et une incompatibilité est dite clairement. Ce critère prime.
2. L'IDE ne devient pas une seconde implémentation du moteur.
3. Installer ou retirer le plugin n'a aucun effet sur MINOS.

### Alternatives

Étudiées au jalon M18 en juillet 2026 (texte d'origine de cet ADR) :

- **Faire dépendre le plugin des modules Maven de MINOS** — écarté : les cycles de JVM seraient couplés, des classes internes seraient exposées et l'IDE deviendrait une nouvelle composition du moteur.
- **Réimplémenter l'activité Git dans le plugin** — écarté : `GitIntelligenceService` la fournit déjà.
- **Garder un serveur MINOS résident pour l'IDE** — écarté tant qu'aucune mesure ne montre que le coût de démarrage des processus est un goulot.

## Decision

**Statut : acceptée (2026-07-27).** Origine : jalon M18 (MINOS pour IntelliJ).

Le plugin `minos-intellij` est un **client externe** :

1. Il est compilé indépendamment, en Java 21.
2. Il ne déclare aucune dépendance `com.minos:*`.
3. Il exécute la CLI MINOS locale dans des processus de fond.
4. Il exige d'abord `minos ide handshake --format json`, la commande par laquelle les deux côtés comparent leur version de protocole.
5. Le protocole porte l'identifiant `minos-ide` et une version entière, indépendante de `MinosApi.CONTRACT_VERSION`.
6. Les opérations métier réutilisent les commandes JSON stables existantes (`project`, `index-status`, `find-symbol`, `find-usages`, relations, `architecture`, `impact`, `index`, `doctor`).
7. La commande `git-activity` adapte à la CLI le `GitIntelligenceService` existant, sans réimplémentation de Git dans le plugin.

Le protocole IDE v1 décrit donc à la fois l'échange initial et le sous-ensemble de commandes et de schémas JSON autorisés pour le client IntelliJ.

### Compatibilité du protocole

Le client accepte uniquement `protocolVersion = "1"`. Une autre version bloque les requêtes et affiche une erreur de compatibilité qui contient la version attendue et la version reçue.

| Évolution | Effet sur la version |
|---|---|
| ajout d'un champ JSON optionnel | compatible, même version |
| ajout d'une capacité (`capability`) | compatible, même version |
| suppression ou renommage d'un champ consommé, changement sémantique | nouvelle version |
| changement d'une commande obligatoire | nouvelle version |

`MinosApi` peut évoluer indépendamment tant que le protocole IDE reste stable.

### Données et processus

- Le plugin ne touche jamais directement à `MINOS_HOME`, aux snapshots ni au pointeur actif. L'indexation et la réindexation passent par la CLI, qui prépare puis promeut l'index de manière atomique ([DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md)).
- Les processus sont lancés hors de l'EDT, le fil d'exécution de l'interface d'IntelliJ, avec un délai maximum et une possibilité d'annulation.
- Les arguments sont transmis séparément à `ProcessBuilder`. Aucune donnée du code source n'est interpolée dans une commande shell, hors l'adaptation Windows nécessaire aux lanceurs `.cmd` et `.bat`.

Périmètre : `minos-intellij`, et dans `minos-cli` les commandes `ide handshake` et `git-activity`. Hors périmètre : le contrat général de la CLI ([ARCH-0016](ARCH-0016-stable-cli-contract.md)).

## Do's and Don'ts

### Do

- Négocier le protocole avant toute requête, et afficher les versions attendue et reçue en cas de refus.
- Passer par une commande JSON stable de la CLI pour toute donnée affichée dans l'IDE.
- Donner à chaque processus un délai maximum et un moyen de l'annuler, hors de l'EDT.
- Changer la version du protocole quand un champ consommé disparaît, change de nom ou de sens, ou quand une commande obligatoire change.

### Don't

- Ne déclarer ni n'importer aucun artefact ou type `com.minos.*` hors de `com.minos.intellij`.
- Ne pas lire ni écrire `MINOS_HOME`, un snapshot ou le pointeur actif depuis le plugin.
- Ne pas réimplémenter Git dans le plugin.
- Ne pas créer de serveur résident avant une preuve mesurée du besoin.

## Consequences

### Positive

- Aucune classe interne de MINOS n'entre dans IntelliJ.
- Le plugin s'installe et se désinstalle sans effet sur MINOS.
- Le contrat se teste sans lancer un IDE.
- L'IDE affiche la même vérité métier que la CLI, l'API et le MCP.

### Negative

- Chaque requête lance un processus local.
- Le plugin doit analyser du JSON.

### Risks

- Le coût de démarrage des processus peut devenir un goulot. Une mesure qui le montrerait rouvrirait l'étude d'un serveur résident.
- Un changement sémantique sans changement de version ne serait pas détecté par l'échange initial. Seule la revue le tient.

### Réversibilité

Un serveur résident peut s'ajouter derrière le même protocole. Revenir à une dépendance directe lierait de nouveau la version Java de MINOS à celle d'IntelliJ et demanderait un ADR qui remplace celui-ci. Aucune donnée n'est à migrer.

## Compliance and Enforcement

### Automated Enforcement

- Workflow `.github/workflows/intellij-plugin.yml` (check exigé « IntelliJ plugin (gate) ») : refuse toute dépendance `implementation("com.minos:` dans `minos-intellij`.
- `scripts/architecture/check-module-boundaries.py` (job `invariants`) : `minos-intellij` est une racine de sources externe (`EXTERNAL_SOURCE_ROOTS`) incluse dans la recherche de cycles de packages (A8).
- Règles Archgate de `ARCH-0027-intellij-external-client-and-versioned-cli-protocol.rules.ts`, par `archgate check --adr ARCH-0027`, hors CI :
  - `plugin-declares-no-minos-artifact` refuse toute coordonnée `com.minos:*` (ou `group = "com.minos",`) dans les scripts Gradle, les verrous de dépendances, les catalogues de versions et les métadonnées de vérification du plugin. Elle élargit la recherche faite par le workflow.
  - `plugin-imports-only-its-own-package` refuse dans les sources du plugin tout import d'un type `com.minos.*` hors de `com.minos.intellij`. Aucun gate Python ne fait ce contrôle.
- `IdeCommandTest` (`minos-cli`) : la réponse JSON de `ide handshake` est stable.
- `MinosProtocolHandshakeTest` et `MinosCliClientTest` (`minos-intellij`), par `gradlew test` dans le même workflow : refus d'une version incompatible avec les versions attendue et reçue, et nouvelle négociation quand l'exécutable change.

### Manual Enforcement

- Un champ consommé supprimé ou renommé, ou une commande obligatoire modifiée, s'accompagne d'une nouvelle version du protocole `minos-ide`.

## References

- Vue : [`client-intellij.md`](../diagrams/capacites/client-intellij.md).
- Jalon : [`M18_EXECUTION.md`](../../project/roadmap/M18_EXECUTION.md).
- Décisions liées : [GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md) (Java 21 et plugin), [ARCH-0018](ARCH-0018-versioned-public-java-api.md) (API Java).
