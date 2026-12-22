---
id: ARCH-0020
title: "Intégrer NEXUS par un contrat JSON local versionné"
domain: architecture
rules: false
---

# Intégrer NEXUS par un contrat JSON local versionné

## Context

NEXUS est un moteur voisin qui prépare le contexte donné à un agent : il classe les informations, les sélectionne et tient un budget de taille. MINOS possède les faits normalisés sur le code : symboles, relations, preuves et provenance. NEXUS a besoin de ces faits, mais chaque moteur doit rester utilisable sans l'autre.

Au moment du choix, MINOS s'exécute sur Java 24 et NEXUS sur Java 21. MINOS a depuis une baseline Java 21 ([GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md)). La décision ne change pas, car elle évite aussi le couplage des modèles et le partage des responsabilités.

### Critères de décision

1. Chaque fait et chaque responsabilité ont un seul propriétaire. Ce critère prime.
2. Aucun moteur n'impose à l'autre son runtime ni ses modèles internes.
3. L'échange fonctionne sans réseau.

### Alternatives

Étudiées au jalon M13 en juillet 2026 ([`DECISION_M13.md`](../../project/history/milestones/m13/DECISION_M13.md)) :

- **Dépendance Maven de NEXUS vers MINOS** — écartée : elle impose à NEXUS le runtime de MINOS et couple les modèles internes.
- **Réimplémenter dans NEXUS la connaissance de MINOS** — écarté : la normalisation serait dupliquée et il y aurait deux sources de vérité.
- **Laisser MINOS choisir le contexte final** — écarté : le classement, les contraintes et le budget appartiennent à NEXUS.
- **NEXUS lance directement le JAR de MINOS** — écarté : NEXUS devrait connaître le chemin du JAR et son runtime Java, et orchestrer un processus.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M13 (intégration NEXUS).

MINOS et NEXUS communiquent par un contrat JSON local, versionné et explicitement orchestré.

```mermaid
flowchart LR
    minos["MINOS : nexus-export --root (projet)"] -->|"JSON sur stdout, contrat v1"| orchestrateur["orchestrateur : shell, IDE, JARVIS ou script"]
    orchestrateur -->|stdin| nexus["NEXUS : minos-import (projet)"]
```

- MINOS reste propriétaire des faits sur le code, de leur provenance, de leurs preuves et de leurs limitations.
- NEXUS reste propriétaire du classement, de la sélection et du budget de contexte.
- Aucun couplage Maven ni modèle interne partagé n'est introduit.
- Aucun réseau n'est requis pour cette frontière.
- NEXUS ne lance pas MINOS depuis son cœur. L'orchestration appartient au shell, à l'IDE, à JARVIS ou à un script.
- Les faits importés conservent `sourceProvider=minos`.

Périmètre : `minos-nexus` et la commande `minos nexus-export`. Hors périmètre : le code de NEXUS, qui vit dans son propre dépôt.

## Do's and Don'ts

### Do

- Faire évoluer le format exporté par une version de contrat explicite.
- Exporter la provenance, les preuves et les limitations avec chaque fait.
- Relier les deux commandes par un orchestrateur externe.

### Don't

- Ne pas ajouter de dépendance Maven entre MINOS et NEXUS, ni nommer un type NEXUS dans le contrat.
- Ne pas exiger de réseau pour cette frontière.
- Ne pas faire lancer MINOS par le cœur de NEXUS.
- Ne pas calculer dans MINOS un classement ou un budget destiné à NEXUS.

## Consequences

### Positive

- Les deux moteurs restent indépendants et peuvent évoluer sur des runtimes Java différents.
- Le contrat se teste et se versionne sans lancer NEXUS.

### Negative

- Un orchestrateur doit relier les deux commandes et traiter leurs erreurs.
- Le contrat ne transporte pas nécessairement toute la richesse des faits de MINOS.

### Risks

- Une évolution incompatible du format casserait l'import de NEXUS. Elle demande une nouvelle version du contrat et un essai entre les deux dépôts.

### Réversibilité

Le contrat ne persiste aucune donnée dans MINOS. Le remplacer par un autre transport touche `minos-nexus`, la commande `nexus-export` et l'import de NEXUS, donc deux dépôts à la fois. Un ADR qui remplace celui-ci est nécessaire.

## Compliance and Enforcement

### Automated Enforcement

- `NexusExportContractTest` (`minos-nexus`), par `./mvnw verify` : la version du contrat et le producteur sont figés, et les composants exportés ne dépendent d'aucun type NEXUS.

### Manual Enforcement

- Toute modification du format exporté par `nexus-export` passe par une version de contrat explicite.

## References

- Guide : [`nexus.md`](../../user/nexus.md) ; vue : [contexte C4](../diagrams/c4-context.md).
- Décision et contrat du jalon : [`DECISION_M13.md`](../../project/history/milestones/m13/DECISION_M13.md), [`NEXUS_INTEGRATION.md`](../../project/history/milestones/m13/NEXUS_INTEGRATION.md).
- Décision liée : [GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md) (Java 21).
