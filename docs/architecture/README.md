# Documentation d'architecture MINOS Code Intelligence

> Structure arc42 v8 — diagrammes C4 (Mermaid) — ADR Markdown  
> Version : 1.4.0-SNAPSHOT · Java 21 · Maven multi-module reactor  
> Relecture contre le code : la date et le commit sont en tête des sections 01, 02, 03, 04, 07, 08 et 12 ; les autres sections ne citent pas de commit

---

## Organisation des sections

| Section | Fichier | Résumé |
|---------|---------|--------|
| 01 | [Introduction et objectifs](arc42/01-introduction-objectifs.md) | Mission, parties prenantes, objectifs qualité |
| 02 | [Contraintes](arc42/02-contraintes.md) | Contraintes métier, techniques, réglementaires, organisationnelles |
| 03 | [Contexte et périmètre](arc42/03-contexte-perimetre.md) | Frontière système, acteurs, diagramme C4 Context |
| 04 | [Stratégie de solution](arc42/04-strategie-solution.md) | Principes, style de décomposition, mécanismes qualité |
| 05 | [Vue des blocs](arc42/05-vue-blocs.md) | Diagrammes C4 Container et Component |
| 06 | [Vue d'exécution](arc42/06-vue-execution.md) | Scénarios nominal, erreur et exploitation |
| 07 | [Vue de déploiement](arc42/07-vue-deploiement.md) | Environnements, nœuds, protocoles |
| 08 | [Concepts transverses](arc42/08-concepts-transverses.md) | Sécurité, résilience, observabilité, persistance… |
| 09 | [Décisions](arc42/09-decisions.md) | Index des ADR |
| 10 | [Exigences qualité](arc42/10-exigences-qualite.md) | Arbre qualité, scénarios |
| 11 | [Risques et dette](arc42/11-risques-dette.md) | Registre priorisé |
| 12 | [Glossaire](arc42/12-glossaire.md) | Termes métier, techniques et acronymes |

## ADR

- [Index des ADR](adr/README.md)
- Gabarits : [light](adr/gabarit/adr-light.md), [standard](adr/gabarit/template.md), [extended](adr/gabarit/adr-extended.md)
- [ADR archivés et fiches de mise en œuvre](../project/history/adr/README.md)

## Scénarios qualité

- [Scénarios](quality/scenarios.md)

## Registre des risques

- [Registre](risks/register.md)

---

## Conventions de notation

| Stéréotype | Usage |
|-----------|-------|
| `«Person»` | Acteur humain |
| `«Software System»` | Système logiciel externe |
| `«Container»` | Processus ou artefact exécutable |
| `«Component»` | Unité de code dans un Container |
| `«interface»` | Port ou SPI défini par le domaine MINOS |
| `«adapter»` | Implémentation d'un port pour un fournisseur externe |
| `«node»` | Nœud d'infrastructure ou d'exécution |
| `«database»` | Stockage persistant |

Tous les diagrammes sont en Mermaid. Aucun diagramme ASCII ni image binaire n'est généré.

## Évolution proposée — octobre 2026

[Étude arc42 et vue C4 Component](../project/research/minos-evolution-2026-10/README.md) · [Roadmap](../project/research/minos-evolution-2026-10/ROADMAP.md) · [ADR 0048–0054, rejetés](../project/history/adr/README.md).

Ces vues sont une cible proposée, distincte de l'architecture actuellement livrée. La base de conception est develop au 4 octobre 2026, notamment l'ADR-0042 (composition minos-bootstrap).

## Évolution acceptée — stockage et frontières

[ARCH-0068](adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) (qui remplace l'ADR 0055), [ARCH-0056](adr/ARCH-0056-ports-de-lecture-des-snapshots.md), [ARCH-0042](adr/ARCH-0042-racine-de-composition.md) et leur [backlog](../project/roadmap/storage-hexagonal-2026-10/README.md). La cible est séparée des diagrammes générés décrivant les POMs actuels.
