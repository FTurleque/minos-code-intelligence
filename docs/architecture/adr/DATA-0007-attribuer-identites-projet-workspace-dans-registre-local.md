---
id: DATA-0007
title: "Attribuer les identités projet/workspace dans un registre local"
domain: data
rules: false
---

# Attribuer les identités projet/workspace dans un registre local

## Context

MINOS doit reconnaître un même projet d'une exécution à l'autre et regrouper plusieurs projets dans un espace de travail, le **workspace**. Il lui faut donc une identité durable pour chacun.

Le chemin local ne convient pas : le modèle de domaine validé au jalon M0 pose qu'un chemin ne constitue pas à lui seul l'identité d'un projet. MINOS est aussi conçu pour fonctionner d'abord sur le poste, sans imposer de service.

### Critères de décision

1. L'identité d'un projet enregistré survit au redémarrage et ne dépend ni de son nom, ni de son chemin, ni du fournisseur qui l'indexe. Ce critère prime.
2. Aucune base de données ni aucun service n'est imposé.
3. Une même information n'est écrite qu'à un seul endroit.

### Alternatives

Écartées par les documents des jalons M0 et M1 du 2026-07-22 :

- **Prendre le chemin local comme identité** — écarté : un chemin désigne un emplacement, pas un projet ([modèle de domaine](../../project/history/milestones/m0/MODELE_DOMAINE.md), section Project).
- **Stocker le registre dans une base SQL ou embarquée** — écarté : le besoin du jalon M1 ne la justifie pas.
- **Écrire aussi la liste des projets dans le workspace** — écarté : la même relation existerait dans deux fichiers indépendants, qui pourraient se contredire ([registre local](../../project/history/milestones/m1/IGNORE_AND_REGISTRY.md)).

## Decision

**Statut : acceptée (2026-07-22).** Origine : jalon M1 (incrément M1.2).

Un registre local, tenu dans des fichiers, attribue et conserve les identités :

1. Le registre attribue un UUID à chaque projet et à chaque workspace lors de sa première création.
2. Ces UUID sont persistés et relus. Ils ne sont jamais dérivés du chemin, du nom ou du fournisseur d'indexation.
3. Le chemin canonique sert uniquement à rendre idempotent l'enregistrement d'une même racine locale : l'enregistrer deux fois rend le même projet.
4. L'emplacement du registre est configurable et distinct du code du projet analysé.
5. Chaque projet persiste son éventuel `workspaceId`. La liste des projets d'un workspace est dérivée de ces enregistrements, pour garder une seule source de vérité.
6. Chaque fichier du registre est écrit dans un fichier temporaire, puis promu de façon atomique lorsque le système de fichiers le permet, avec repli par remplacement.
7. Le registre reste indépendant de SCIP, de Glean et de tout fournisseur d'indexation.

Périmètre : registre local des projets et des workspaces (`minos-storage`). Hors périmètre : la réconciliation d'un projet déplacé et l'identité des symboles ([DATA-0010](DATA-0010-normalized-relationship-semantics.md)).

## Do's and Don'ts

### Do

- Relire l'UUID persisté d'un projet ou d'un workspace déjà enregistré.
- Chercher par chemin canonique avant de créer un projet, pour ne pas enregistrer deux fois la même racine.
- Calculer la liste des projets d'un workspace à partir du `workspaceId` de chaque projet.
- Écrire chaque fichier du registre par fichier temporaire, puis promotion.

### Don't

- Ne pas calculer une identité à partir du chemin, du nom ou du fournisseur d'indexation.
- Ne pas faire dépendre le registre de SCIP, de Glean ou d'un fournisseur d'indexation.
- Ne pas déclarer qu'un projet déplacé est le même projet sans preuve explicite.

## Consequences

### Positive

- Un redémarrage de MINOS conserve l'identité d'un projet enregistré.
- Deux racines différentes ont deux identités distinctes, même si elles portent le même nom.
- Aucune base SQL ou embarquée n'est nécessaire.

### Negative

- Un projet déplacé physiquement n'est pas reconnu automatiquement comme le même projet : cette réconciliation demande une preuve explicite.
- La décision ne garantit pas les opérations concurrentes de plusieurs processus : elle ne demande que la synchronisation dans une instance de JVM.

### Risks

- Deux processus qui écrivent le registre en même temps peuvent se gêner. Le code réduit ce risque au-delà de la décision (voir « Écarts constatés ») ; un registre partagé entre plusieurs postes imposerait de la réexaminer.

### Réversibilité

Changer de support de stockage est possible tant que les UUID existants sont repris tels quels. Changer la règle d'attribution invaliderait les identités déjà enregistrées, et avec elles les snapshots et états rattachés à ces UUID.

## Compliance and Enforcement

### Automated Enforcement

- `LocalProjectRegistryTest` (`minos-storage`) : identité stable après recréation du registre, appartenance à un workspace relue depuis le projet, refus d'un workspace inconnu ou d'une identité différente du nom de fichier.
- `InterProcessLocalProjectRegistryTest` (`minos-storage`) : une seule identité pour une même racine enregistrée en parallèle.
- `scripts/architecture/check-private-io.py` (job `invariants`) : les écritures privées passent par les primitives confinées, dont la promotion atomique.

### Manual Enforcement

- Aucune identité n'est dérivée du chemin ou du nom.
- Le registre n'acquiert aucune dépendance vers un fournisseur.

### Écarts constatés

Relevés le 2026-10-23 et toujours présents au 2026-12-22 ; la décision reste en vigueur tant qu'un nouvel ADR ou une correction du code n'a pas tranché.

- Le point 6 prévoit un repli par remplacement. L'écriture du registre passe par `DurableAtomicFile.replace`, qui échoue sans repli quand le système de fichiers refuse le déplacement atomique. Preuve : `minos-storage/src/main/java/com/minos/storage/local/registry/LocalProjectRegistry.java:551` et `minos-engine/src/main/java/com/minos/io/DurableAtomicFile.java:199-200`.
- La décision ne garantit pas la concurrence entre processus, alors que le code la prend en charge par un verrou du système d'exploitation. Preuve : `minos-storage/src/main/java/com/minos/storage/local/registry/InterProcessLocalProjectRegistry.java:25-32`.

## References

- Jalon : [`IGNORE_AND_REGISTRY.md`](../../project/history/milestones/m1/IGNORE_AND_REGISTRY.md) (M1.2), [`MODELE_DOMAINE.md`](../../project/history/milestones/m0/MODELE_DOMAINE.md) (M0).
- Décision liée : [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (écriture de fichiers privés).
- Mise en œuvre : [fiche DATA-0007](../../project/history/adr/mise-en-oeuvre/DATA-0007.md).
