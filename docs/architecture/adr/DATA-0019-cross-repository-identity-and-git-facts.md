---
id: DATA-0019
title: "Résoudre les relations entre dépôts uniquement par identité exacte et séparer les faits Git"
domain: data
rules: true
files: ["minos-mcp/src/main/**"]
---

# Résoudre les relations entre dépôts uniquement par identité exacte et séparer les faits Git

## Context

Un espace de travail (workspace) peut contenir plusieurs dépôts. Le code de l'un peut faire référence au code d'un autre, et l'historique Git de chacun dit qui a modifié quoi et quand. Ces deux sources se prêtent à des conclusions trop rapides :

- deux symboles de même nom dans deux dépôts ne sont pas forcément liés ;
- un fichier souvent modifié n'est pas forcément important dans l'architecture.

L'historique Git contient en outre l'adresse e-mail des auteurs. C'est une donnée personnelle, que les surfaces de MINOS peuvent transmettre à un tiers, par exemple à un modèle connecté par MCP.

### Critères de décision

1. MINOS ne publie que des liens prouvés et des faits observés. Ce critère prime.
2. Une donnée personnelle ne sort que sur demande explicite.
3. Les surfaces publiques restent versionnées et additives ([ARCH-0018](ARCH-0018-versioned-public-java-api.md)).

### Alternatives

Relations et activité, étudiées au jalon M12 ([`MULTI_REPO_GIT.md`](../../project/history/milestones/m12/MULTI_REPO_GIT.md)) :

- **Relier deux dépôts par le nom, le `qualifiedName` ou la similarité de chemin** — écarté : une ressemblance ne prouve pas une relation de code.
- **Convertir la fréquence de modification en importance** — écarté : une forte activité n'implique ni criticité, ni centralité, ni importance métier.

Adresse e-mail, étudiée le 2026-10-17 (changement OpenSpec `ne-plus-exposer-la-racine-absolue-ni-les-e-mails-d-auteurs`, D2) :

- **Remplacer l'adresse par une empreinte** — écarté : l'empreinte d'une adresse connue se retrouve par dictionnaire. Elle reste une donnée personnelle pseudonymisée.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M12 (multi-dépôts et Git) ; masquage de l'adresse e-mail décidé par le propriétaire le 2026-10-17 (constat AUD-SEC-10 de l'audit du 2026-10-10).

MINOS applique deux frontières strictes.

### Relations entre dépôts

Une relation n'est promue entre dépôts que si le couple `providerId + externalId` correspond exactement à une identité fournisseur locale, avec une cible unique et traçable. Toute ambiguïté reste non résolue.

### Faits Git

Les commits, auteurs, fichiers et zones modifiées sont exposés comme des faits Git bornés. Ils ne sont pas convertis automatiquement en centralité, criticité ou importance architecturale.

L'adresse e-mail d'un auteur n'est **pas** un fait Git exposé par défaut :

- le composant `authorEmail` reste présent, mais sa valeur par défaut est un masque fixe, `[masked]` (`GitIntelligence.MASKED_AUTHOR_EMAIL`) ;
- l'adresse réelle n'est rendue que sur demande explicite de l'appelant : option `--include-author-emails` de `git-activity`, cinquième composant de `GitActivityQuery` dans l'API Java ;
- le masquage s'applique à la source, dans la requête (`ActivityQuery.includeAuthorEmails`) et dans `GitIntelligenceService`. Aucune surface, présente ou future, ne reçoit l'adresse sans l'avoir demandée ;
- le décompte des auteurs distincts utilise l'adresse réelle en interne ;
- aucun outil MCP n'expose l'adresse.

`authorName`, `workTree` et `originRemote` restent exposés : le masquage ne les concerne pas.

Périmètre : analyse d'un workspace (`minos-application`), lecture Git (`minos-integration-git`) et surfaces CLI, API Java et MCP. Hors périmètre : la confiance accordée aux dépôts ouverts ([SEC-0083](SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md)).

## Do's and Don'ts

### Do

- Comparer le couple `providerId + externalId` entier et vérifier que la cible est unique avant de relier deux dépôts.
- Laisser non résolue, et la compter comme telle, toute cible absente ou multiple.
- Borner les commits, auteurs, fichiers et zones rendus.
- Faire demander l'adresse e-mail par l'appelant, et la masquer sinon.

### Don't

- Ne pas relier deux dépôts sur une ressemblance de nom.
- Ne pas déduire des faits Git une centralité, une criticité ou une importance architecturale.
- Ne pas exposer l'adresse e-mail d'un auteur par un outil MCP.
- Ne pas remplacer l'adresse par une empreinte.

## Consequences

### Positive

- MINOS enrichit la connaissance de plusieurs dépôts sans fabriquer de liens par ressemblance.
- L'activité de développement et la structure du code restent deux informations distinctes.
- L'adresse d'un auteur ne quitte pas MINOS par inadvertance.

### Negative

- Deux dépôts indexés avec des identités fournisseur différentes ne sont pas reliés, même s'ils le sont dans les faits.
- Un consommateur qui a besoin des adresses doit ajouter une option ou un paramètre.

### Risks

- Une nouvelle surface peut recopier une adresse sans nommer le champ, ce que la règle textuelle ne voit pas. `McpAuthorEmailGuardTest` couvre ce cas pour le MCP ; toute autre surface nouvelle se vérifie en revue.

### Réversibilité

Assouplir la résolution ne touche pas les snapshots : les relations entre dépôts sont une vue calculée à la demande. Rendre l'adresse par défaut serait un simple changement de valeur, mais les adresses déjà transmises à un tiers ne se reprennent pas.

## Compliance and Enforcement

### Automated Enforcement

- `WorkspaceIntelligenceServiceTest.resolvesOnlyExactProviderIdentityAcrossWorkspaceProjects` (`minos-bootstrap`) : l'identité exacte est résolue, le nom seul ne l'est pas. Aucun test ne couvre une cible multiple.
- `GitIntelligenceServiceTest` (`minos-integration-git`) : l'adresse est masquée par défaut, rendue sur demande, et deux adresses comptent pour deux auteurs.
- `McpAuthorEmailGuardTest` (`minos-app`, lancé par `mvnw verify`) : aucun outil du catalogue MCP ne rend l'adresse d'un auteur.
- Règle Archgate `mcp-exposes-no-author-email` (`DATA-0019-cross-repository-identity-and-git-facts.rules.ts`) : refuse toute mention de l'adresse d'auteur (`authorEmail`, `author_email`…) dans `minos-mcp/src/main`, littéraux compris et commentaires exclus. Aucun gate Python ne fait ce contrôle.

### Manual Enforcement

- Une résolution entre dépôts n'utilise que l'identité exacte `providerId + externalId`.
- Une surface nouvelle ne reçoit l'adresse e-mail que sur demande explicite.

## References

- Décision et preuves du jalon : [`DECISION_M12.md`](../../project/history/milestones/m12/DECISION_M12.md), [`MULTI_REPO_GIT.md`](../../project/history/milestones/m12/MULTI_REPO_GIT.md).
- Changement OpenSpec : [`ne-plus-exposer-la-racine-absolue-ni-les-e-mails-d-auteurs`](../../../openspec/changes/archive/2026-10-17-ne-plus-exposer-la-racine-absolue-ni-les-e-mails-d-auteurs/design.md).
- Vue : [`analyse-git.md`](../diagrams/capacites/analyse-git.md) ; utilisateur : [`java-api.md`](../../user/java-api.md), [`cli.md`](../../user/cli.md).
