---
id: ARCH-0087
title: "Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition"
domain: architecture
rules: false
---

# Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition

> **Archivé le 2026-12-23** : Superseded by [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) (points 15 à 21), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-11-24
- **Remplacé par** : [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md), points 15 à 21

## Context

La racine de composition, `minos-bootstrap`, est le seul module non adaptateur qui connaît une classe concrète d'adaptateur ([ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md)). Deux points de `minos-application` échappent à cette règle si rien d'autre n'est décidé.

D'abord, `minos-application` contient elle-même trois familles d'adaptateurs :

- le client d'embeddings `OllamaEmbeddingProvider`, qui appelle un serveur HTTP ;
- l'analyseur de sources Java, soit treize classes `Java*`, `FingerprintConstrainedJavaProgramGraphProvider` et `SourceStateKeyMemo`, qui utilisent le compilateur du JDK ;
- `FileProgramGraphProvider`, qui lit un graphe de programme dans un fichier déposé à côté du projet, le « sidecar ».

Ensuite, la façade `MinosApplication` tient la racine de composition et les ports du moteur. Une méthode publique qui les rend donne un accès technique au moteur à toute surface et à tout code tiers. Un cas d'usage qui reçoit l'application entière dépend de tout ce qu'elle expose.

### Critères de décision

1. Seule la racine instancie un adaptateur, et un garde le vérifie. Ce critère prime.
2. Une capacité absente se voit : elle ne se désactive jamais en silence.
3. Une surface n'atteint aucun port du moteur par la façade.
4. Le coût reste proportionné : un seul langage de graphe de programme et un seul fournisseur d'embeddings appris existent.

### Alternatives

Pour les adaptateurs embarqués, étudiées le 2026-11-19 (changement `cabler-les-adaptateurs-embarques-par-la-racine-de-composition`, D1 et D2) :

- **Un ou deux modules adaptateurs** — écarté pour l'instant : il faudrait descendre trois ports et `DeterministicJson` dans `minos-engine`, ouvrir au moteur une racine de package `program`, porter le reactor à quinze ou seize modules, déplacer les tests et les portées JaCoCo. Neuf gates citent ces fichiers par leur chemin.
- **Des packages gardés dans `minos-application`** — écarté : les mêmes neuf gates casseraient, sans frontière plus forte.
- **Une valeur par défaut pour les fabriques du port** — écartée : elle désactiverait une capacité en silence.

Pour la façade, étudiées le 2026-11-24 (changement `retirer-la-racine-de-composition-de-la-facade`, D1 et D2) :

- **Déprécier les accesseurs pendant une version, puis les retirer** — écarté : double travail pour un appelant tiers que rien n'atteste, alors que `MinosApplication` n'est pas l'API Java versionnée.
- **Garder les accesseurs sous une liste fermée** — écarté : la surface publique ne se réduit pas.
- **Laisser les tests ouvrir eux-mêmes le stockage** — écarté : ils ne prouveraient plus le câblage réel.

## Decision

**Statut : acceptée (2026-11-24).** Origine : décision du propriétaire sur une proposition du 2026-11-18, constats AUD-ARC-01 et AUD-ARC-02 de l'audit du 15 novembre 2026.

Les adaptateurs restent où ils sont, mais seule la racine les construit, et la façade n'expose que des cas d'usage.

### 1. Adaptateurs embarqués : câblés par la racine, sans déplacement

1. Les adaptateurs embarqués restent à leur chemin dans `minos-application`. `minos-bootstrap` seul les instancie, par trois fabriques du port `MinosApplicationComposer` :
   - `embeddingProvider(EmbeddingProviderSettings)` rend le fournisseur appris pour des réglages déjà lus et validés par l'application. Le résultat est vide quand la racine ne fournit pas l'identifiant demandé ; l'application refuse alors le réglage (« unsupported semantic provider »), sans repli.
   - `programGraphProviders(ProjectFingerprintSnapshotStore)` rend la liste de production des fournisseurs du graphe de programme, fournisseur de relations compris.
   - `completeProgramGraphProviders(List<ProgramGraphProvider>)` complète une liste. L'analyseur de sources Java s'ajoute à côté du fournisseur de relations quand aucun analyseur Java n'est donné, et le lecteur de sidecar s'ajoute quand il manque. Les fournisseurs reçus gardent leur ordre et passent en premier. L'assembleur refuse une liste vide avant de demander la complétion.
2. Les fabriques sont abstraites, sans valeur par défaut.
3. Deux listes fermées, qui ne font que rétrécir, tiennent la frontière. Elles sont des sections de `scripts/architecture/module-boundaries.json`, lues par la règle A19 du garde.
   - `infrastructureApiUsers` (table `INFRASTRUCTURE_API_USERS`) liste les fichiers de `minos-application` qui nomment `java.net.HttpURLConnection` ou un type de `java.net.http`, `javax.tools` ou `com.sun.source`.
   - `embeddedAdapterClasses` (table `EMBEDDED_ADAPTER_CLASSES`) liste les classes d'adaptateur embarquées avec leur justification. Aucune autre source de production de `minos-application` ne les nomme.
   - La première liste est incluse dans la seconde, par le nom simple des classes. Une entrée d'adaptateur ne quitte la seconde qu'après que sa classe a cessé de nommer l'API ou a quitté `minos-application`.
4. **Cible conditionnelle.** Le déplacement dans un ou deux modules adaptateurs s'ouvre par un changement dédié quand arrive un second langage de graphe de programme ou un second fournisseur appris ([ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) § 5).

### 2. Façade réduite

1. Les cas d'usage reçoivent leurs collaborateurs (`Dependencies`) et non l'application. La façade `MinosApplication` expose les cas d'usage, construits à la première demande.
2. `MinosApplication` ne déclare aucune méthode publique d'instance qui rend un type de `minos-engine` ou `MinosApplicationComposer`. Sa racine de composition et ses ports sont privés au package `com.minos.application`, et la façade seule les lit. Les surfaces passent par les services applicatifs et les cas d'usage. Retirer ces accesseurs rompt une classe interne, sans période de dépréciation, et `docs/user/java-api.md` documente la rupture.
3. Les tests des autres modules lisent un port d'une application ouverte par `MinosApplicationTestAccess`. C'est la seule classe du `test-jar` de `minos-application`, admis en portée `test` seulement. Aucun jar livré ne la contient.

Périmètre : `minos-application`, `minos-bootstrap` et les modules qui consomment la façade. Hors périmètre : l'API Java versionnée `com.minos.api`, les paramètres du `Builder` de la façade, les signatures des services que la façade rend, tenues chez leurs consommateurs par [ARCH-0058](ARCH-0058-declarer-les-usages-de-modules.md) § 3.

## Do's and Don'ts

### Do

- Demander à `MinosApplicationComposer` tout adaptateur embarqué dont l'application a besoin.
- Lire et valider les réglages dans `minos-application` avant d'appeler une fabrique du port.
- Retirer des deux listes toute entrée qui ne correspond plus aux sources.
- Exposer à une surface un service applicatif ou un cas d'usage, jamais un port du moteur.
- Relire les méthodes `default` d'une interface avant de l'ajouter à `FACADE_SUPERTYPES`.

### Don't

- Ne pas instancier une classe d'`EMBEDDED_ADAPTER_CLASSES` dans une autre source de production de `minos-application`.
- Ne pas nommer une API d'infrastructure surveillée dans un nouveau fichier de `minos-application` sans l'inscrire dans la table, avec la décision qui le justifie.
- Ne pas donner de valeur par défaut aux fabriques du port.
- N'inscrire aucune entrée dans `MINOS_APPLICATION_ENGINE_ACCESSORS`.
- Ne pas déclarer le `test-jar` de `minos-application` dans une autre portée que `test`, ni y publier une autre classe ou une déclaration de service.

## Consequences

### Positive

- La règle d'ARCH-0042 est vérifiée par un garde pour les adaptateurs restés dans l'application.
- Un service ne choisit pas ses fournisseurs : `ProgramGraphService` les reçoit de la racine.

### Negative

- Des classes internes changent de façon incompatible, en source et en binaire : `ProgramGraphService`, le port `MinosApplicationComposer` et les accesseurs de `MinosApplication`. `docs/user/java-api.md` donne le remplacement de chaque accesseur.
- Les tests des modules consommateurs dépendent du `test-jar` de `minos-application`.
- Des adaptateurs restent dans un module applicatif. Leur emplacement ne dit pas leur rôle ; la liste du garde le dit.

### Risks

- Une implémentation tierce du port doit fournir les trois fabriques.
- `FileProgramGraphProvider` ne nomme aucune API surveillée du JDK. Le garde ne voit que l'état courant des sources : seule la revue empêche de retirer son entrée de la liste.
- Quelques écritures échappent à la lecture des sources par le garde : une méthode héritée d'une interface de `FACADE_SUPERTYPES`, un type membre hérité nommé sans import, un identificateur qui contient un caractère ignoré par le compilateur, un type nommé dans une annotation.

### Réversibilité

Déplacer les adaptateurs dans un module reste possible et prévu par le point 1.4 : le port de composition ne change pas, le coût est celui des ports à descendre et des gates à mettre à jour. Rouvrir la façade se ferait sans donnée à restaurer, mais tout accesseur rendu public deviendrait un contrat à retirer de nouveau. Un ADR qui remplace celui-ci est nécessaire.

## Compliance and Enforcement

### Automated Enforcement

Dans `scripts/architecture/check-module-boundaries.py` (job `invariants`), avec ses auto-tests `scripts/architecture/test_check_module_boundaries*.py` :

- **A19, adaptateurs embarqués** : les deux listes, l'inclusion de la première dans la seconde, les imports par joker des API surveillées.
- **A11, signatures de la façade** : aucun type de `minos-engine` ni `MinosApplicationComposer` dans un retour public, d'instance ou statique, un paramètre public, un champ public, la déclaration de la classe ou une clause `throws` publique ; bornes de type comprises. Aucun type imbriqué public autre que `Builder`. Aucun import par joker de `minos-engine`. Un en-tête public que le garde ne sait pas lire le fait échouer.
- **A11, supertypes de la façade** : aucune clause `extends`, et seules les interfaces de `FACADE_SUPERTYPES` (`java.lang.AutoCloseable`), comparées par nom qualifié. Une entrée inutilisée échoue.
- **A11, accès des surfaces** : aucune surface de production n'atteint la racine de composition.
- **Test-jar** : portée `test` seule (`check_application_test_jar_scope`), une seule exécution du but `test-jar`, limitée à la classe `MinosApplicationTestAccess` (`check_application_test_jar_content`).

Autres contrôles :

- Gates `check-semantic-retrieval-consistency.py`, `check-p0-p2.py`, `check-advanced-provider-consistency.py` et `check-java-ast-provider-consistency.py` : l'instanciation a lieu dans `DefaultMinosApplicationComposer.java`.
- `ModuleArchitectureTest#onlyTheFacadeReadsItsPorts` (`minos-app`) : seule la façade lit ses ports privés au package.
- `ProgramGraphProviderCompositionTest` et `DefaultMinosApplicationComposerTest` (`minos-bootstrap`), `ProgramGraphProviderAssemblyTest` et `LearnedEmbeddingProviderSettingsTest` (`minos-application`) : comportement des fabriques.
- `MinosApplicationTestAccessTest` (`minos-application`) et `ApplicationTestAccessPackagingIT` (`minos-app`) : contenu du `test-jar`, du jar du module et du JAR ombré.

### Manual Enforcement

- Une nouvelle classe d'adaptateur dans `minos-application` passe par la liste du garde avec sa justification, ou va dans un module adaptateur.
- Le retrait de l'entrée `FileProgramGraphProvider` correspond à un vrai départ de la classe.

## References

- Changements OpenSpec : `cabler-les-adaptateurs-embarques-par-la-racine-de-composition` (§ 1), `injecter-les-collaborateurs-des-cas-d-usage` et `injecter-les-ports-des-operations-locales` (§ 2.1), `retirer-la-racine-de-composition-de-la-facade` et `tenir-le-contrat-de-la-facade-par-le-garde` (§ 2.2 et § 2.3).
- Vues arc42 : [section 5](../../../architecture/arc42/05-vue-blocs.md), [section 9](../../../architecture/arc42/09-decisions.md).
- Mise en œuvre et détail de la lecture des sources par le garde : [fiche ARCH-0087](mise-en-oeuvre/ARCH-0087.md).
- Décisions liées : [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) (racine de composition), [ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) (façade applicative), [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) (modules et packages).
