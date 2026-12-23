---
id: ARCH-0058
title: "Déclarer chaque module utilisé"
domain: architecture
rules: false
files: ["scripts/architecture/check-module-boundaries.py", "scripts/architecture/module-boundaries.json", "minos-app/src/test/java/**/ModuleArchitectureTest.java", "minos-app/src/test/java/**/ModuleBoundaryPolicy.java"]
---

# Déclarer chaque module utilisé

> **Archivé le 2026-12-23** : Superseded by [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) (§ 6), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-10-09
- **Remplacé par** : [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md), § 6

## Context

Une politique borne les dépendances entre modules, mais elle ne voit que celles que les POM **déclarent**. Or Maven laisse une classe utiliser un module atteint par une dépendance transitive : si A déclare B et si B déclare C, une classe de A compile en utilisant C. Un module peut donc dépendre d'un autre sans que la politique ni une relecture de POM le montrent.

L'audit du 8 octobre 2026 (constat MINOS-AUD-H08) a trouvé de tels usages dans `minos-storage-local`, `minos-nexus`, `minos-mcp` et `minos-runtime-local`. Pour deux d'entre eux, l'usage caché visait des ports et des services du moteur que ces modules auraient dû atteindre par des cas d'usage.

Le constat proposait deux autres réponses. Tolérer l'usage transitif du domaine et interdire aux surfaces les ports du moteur laisserait des dépendances invisibles. Documenter le statu quo laisserait la règle à l'état de mesure facultative.

## Decision

**Statut : acceptée (2026-10-09).** Origine : constat MINOS-AUD-H08 de l'audit du 8 octobre 2026.

Déclarer est la seule réponse qui rend chaque dépendance visible et contrôlable.

1. **Tout module utilisé est déclaré**, dans le POM et dans la politique de frontières. Cette politique a une seule source, `scripts/architecture/module-boundaries.json`. Le garde `check-module-boundaries.py` et le test `ModuleArchitectureTest` la lisent tous les deux, sans copie. Chacun refuse un fichier absent, illisible, à clé inconnue, en double ou manquante, à famille ou module inconnu, ou à entrée de dette sans raison.
2. **La règle stricte est obligatoire.** `ModuleArchitectureTest.everyModuleOnlyUsesItsAllowedModules` s'exécute dans `clean verify`. Une classe qui utilise un module que son module ne déclare pas fait échouer le build.
3. **Pour une surface, l'arête vers `minos-engine` est un constat, pas un droit.** L'objectif reste le point 6 d'[ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) : les surfaces consomment des cas d'usage de `minos-application`. Les types du moteur qu'une surface ou un module de contrat utilise encore figurent dans une liste fermée, qui ne peut que rétrécir. En ajouter un demande la même justification qu'une nouvelle arête : une ligne avec sa raison, relue.

Périmètre : tous les modules du reactor, sources de production et classes compilées. Hors périmètre : la direction des dépendances et les familles de modules ([ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 2), le plugin `minos-intellij`.

## Do's and Don'ts

### Do

- Ajouter dans le même changement l'arête au POM et à la section `allowedDependencies` de `module-boundaries.json`.
- Faire passer un besoin nouveau d'une surface par un cas d'usage de `minos-application`.
- Baisser le compteur ou retirer l'entrée d'un type du moteur dès qu'une surface cesse de l'utiliser, dans les deux vues du fichier.
- Retirer une arête du POM et de la politique quand plus aucune classe ne l'utilise.

### Don't

- Ne pas utiliser un module atteint seulement par une dépendance transitive.
- Ne pas recopier une table de la politique dans un test ou un script.
- Ne pas ajouter un type à la liste d'une surface pour corriger une erreur de compilation ou de garde.

## Consequences

### Positive

- Une dépendance indirecte ne sert plus en silence : la règle nomme la classe et la dépendance.
- La dette des surfaces se lit dans les POM et dans une liste, et une arête retirée ne peut pas revenir sans être vue.

### Negative

- Les POM portent des arêtes entre surfaces et moteur que l'architecture cible n'a pas.
- Un usage légitime demande une édition visible de la politique.

### Risks

- La lecture des sources et celle du bytecode ne voient pas exactement les mêmes usages : un appel chaîné n'apparaît que dans le bytecode, un argument générique que dans les sources. Les deux vues sont donc tenues.
- Revenir en arrière se limite à retirer la règle stricte et à laisser les arêtes déclarées, sans effet sur les données ni sur les contrats publics.

## Compliance and Enforcement

### Automated Enforcement

- `ModuleArchitectureTest.everyModuleOnlyUsesItsAllowedModules` (`minos-app`, jobs `Verify`) : aucun usage d'un module non déclaré.
- `ModuleArchitectureTest.surfacesUseOnlyListedEngineTypes` (`minos-app`, jobs `Verify`) : règle A11 sur le bytecode, appels chaînés compris.
- `scripts/architecture/check-module-boundaries.py` (job `invariants`) : règle A2 sur `allowedDependencies` ; règle A11 sur `engineTypesNamedBySurface`, avec le nombre de fichiers par type, un appel d'accesseur de `MinosApplication` comptant comme un usage du type rendu ; règle A17, qui refuse que `ModuleArchitectureTest` cesse de charger la politique par `ModuleBoundaryPolicy.load` ou déclare une table littérale. Auto-tests : `scripts/architecture/test_check_module_boundaries*.py`.
- `ARCH-0058-declarer-les-usages-de-modules.rules.ts`, règle `allowed-dependency-tables-identical` : second exécutant d'A17. Elle refuse aussi une section `allowedDependencies` absente, vide ou illisible. Elle se lance par `archgate check`, hors CI.

### Manual Enforcement

- Toute arête et tout type du moteur ajoutés à la politique portent une raison qui tient.

## References

- Changements OpenSpec : `figer-la-dette-de-frontieres-par-des-cliquets`, `rendre-les-cliquets-d-architecture-etanches`, `donner-une-source-unique-aux-tables-du-garde-de-frontieres`.
- Constat : [`code-audit-constats.md`](../../../developer/quality/code-audit-constats.md), MINOS-AUD-H08.
- Description des règles : [`quality-gates.md`](../../../developer/quality-gates.md) ; vues arc42 : [section 5](../../../architecture/arc42/05-vue-blocs.md).
- Mise en œuvre et mesures datées : [fiche ARCH-0058](mise-en-oeuvre/ARCH-0058.md).
- Décisions liées : [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) (racine de composition), [ADR 0022](0022-maven-reactor-and-module-boundaries.md) (politique d'origine, archivée).
