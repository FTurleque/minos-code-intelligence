---
id: SEC-0083
title: "N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant"
domain: security
rules: false
---

# N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant

## Context

Un pilote `filter.<nom>` de Git est une commande. JGit l'exécute pour comparer le contenu d'un fichier (`clean`) et pour l'écrire à l'extraction (`smudge`), quand les attributs du dépôt désignent ce pilote. La commande vient de la configuration **fusionnée** du dépôt, de l'utilisateur et du système : par ses seuls attributs, un dépôt choisit lequel des pilotes installés sur le poste s'exécute sur son contenu.

MINOS lit des dépôts qui ne sont pas de confiance par deux chemins :

- l'analyse d'un dépôt **local**, que l'utilisateur a désigné. La décision du 2026-10-13 (changement `ouvrir-le-depot-git-sans-executer-ses-filtres`, D3) y neutralise les pilotes déclarés par le dépôt et garde ceux de l'utilisateur et du système ;
- la matérialisation d'un dépôt **distant**, désigné par une requête, que cette décision ne couvre pas.

L'indexation de code n'a pas besoin des objets qu'un filtre produit, comme les binaires de git-lfs.

### Critères de décision

1. Un dépôt distant ne déclenche l'exécution d'aucune commande sur le poste. Ce critère prime.
2. L'analyse locale garde son comportement.
3. Le contenu indexé reste aussi proche que possible d'un `git clone` natif.

### Alternatives

Étudiées dans le design du changement `couvrir-le-clone-distant-par-l-ouverture-de-confiance` (2026-11-15) :

- **Option A, étendre D3 au clone distant** — écartée : les pilotes de l'utilisateur et du système s'exécuteraient comme dans un `git clone` natif, et le dépôt distant garderait la main sur celui qui s'exécute.
- **Isoler la configuration de l'utilisateur par un `SystemReader` dédié** — écarté : c'est un état statique du processus, qui changerait aussi l'analyse locale faite dans la même JVM (serveur MCP).

## Decision

**Statut : acceptée (2026-12-22).** Origine : décision du propriétaire sur la recommandation du 2026-11-15 (option B), constat AUD-SEC-01 de l'audit du 2026-11-15.

1. La matérialisation d'un dépôt distant (clone, extraction, revalidation) n'exécute **aucun** pilote `filter.*`, quelle que soit la configuration qui le déclare.
2. Le dépôt cloné s'ouvre par **une seule ouverture de confiance**, `TrustedRepositoryOpening`, commune à l'analyse locale et à la matérialisation distante. Elle contrôle le propriétaire avant toute lecture de l'index ou du contenu et refuse en cas de doute ; la configuration est analysée avant ce contrôle, jamais exécutée. Elle porte deux politiques :
   - « dépôt local » neutralise les pilotes que la configuration du dépôt déclare ;
   - « dépôt distant » neutralise tous les pilotes de la configuration effective.

   Dans les deux cas, chaque pilote est redirigé en mémoire vers un filtre intégré qui recopie son entrée, et `useJGitBuiltin` est forcé à faux : un pilote qui demande un filtre intégré enregistré ne contourne pas la redirection.
3. Le clone ne fait **pas** l'extraction. Il récupère les objets et positionne HEAD ; l'extraction suit, sur le dépôt ouvert par l'ouverture de confiance, avec le même moniteur de budget.
4. La revalidation d'une extraction, après clone et à chaque réutilisation du cache, passe par la même ouverture. Une entrée du cache extraite avec un filtre appliqué n'est pas propre sur le contenu brut et se rematérialise.
5. Aucun appel JGit n'ouvre un dépôt analysé hors de cette ouverture.
6. Limite déclarée : un dépôt distant dont des fichiers passent par un filtre est indexé sur leur contenu brut. Un fichier suivi par git-lfs est indexé sur son pointeur, et `docs/user/remote-indexing.md` le dit. Les conversions de fins de ligne de `core.autocrlf` s'appliquent encore : ce ne sont pas des commandes.

Périmètre : `minos-integration-git`, clone, extraction et cache des dépôts distants. Hors périmètre : les filtres de l'utilisateur dans l'analyse locale, qui restent ceux de la décision du 2026-10-13.

## Do's and Don'ts

### Do

- Ouvrir tout dépôt analysé ou matérialisé par `TrustedRepositoryOpening`, avec la politique « dépôt distant » pour un dépôt obtenu par une requête.
- Extraire un dépôt distant après la redirection des pilotes, jamais avant.
- Écrire `useJGitBuiltin = false` sur chaque pilote redirigé.

### Don't

- Ne pas appeler `Git.open` ni `new FileRepositoryBuilder` en dehors de l'ouverture de confiance.
- Ne pas isoler la configuration de l'utilisateur par `SystemReader.setInstance`.
- Ne pas laisser `CloneCommand` extraire le contenu d'un dépôt distant.
- Ne pas exécuter un filtre de l'utilisateur sur un dépôt distant pour retrouver des objets de git-lfs.

## Consequences

### Positive

- Aucune commande externe ni filtre intégré demandé par un dépôt distant ne s'exécute, sous Windows comme sous Linux.
- Le contrôle de propriétaire et la neutralisation des filtres n'ont qu'une implémentation.
- Une ouverture directe réintroduite est refusée par la CI.

### Negative

- Un dépôt distant qui utilise git-lfs est indexé sur ses pointeurs, à la différence d'un `git clone` natif.
- Un clone sans extraction suivi d'une extraction séparée diffère de `CloneCommand` pour le cas limite de HEAD ; les tests du matérialiseur le gardent.

### Risks

- Un nouvel élément de configuration de JGit qui désignerait un filtre échapperait à la redirection. Les tests couvrent un pilote de l'utilisateur et un filtre intégré ; une montée de version de JGit impose de relire ce point.

### Réversibilité

Revenir à l'option A remplace l'exigence « aucun pilote exécuté » par son contraire et rouvre l'exécution de commandes choisies par un dépôt distant. L'ouverture unique et le gate resteraient.

## Compliance and Enforcement

### Automated Enforcement

- `RemoteMaterializationFilterTest` (`minos-integration-git`) : clone, filtre intégré, revalidation du cache et dépôt d'un autre compte, dans une JVM fille au répertoire personnel redirigé.
- `GitIntelligenceTrustTest` (`minos-integration-git`) : l'analyse locale garde les filtres de l'utilisateur.
- `scripts/quality/check-remote-distributed-consistency.py` (job `invariants`) refuse `Git.open(` et `new FileRepositoryBuilder` dans le code principal de `minos-integration-git`, hors du fichier de l'ouverture.

### Manual Enforcement

- Tout nouvel appel JGit qui lit l'index ou le contenu d'un dépôt analysé passe par l'ouverture de confiance (`.claude/rules/securite.md`, règle 5).

## References

- Changements OpenSpec : `couvrir-le-clone-distant-par-l-ouverture-de-confiance` ; `ouvrir-le-depot-git-sans-executer-ses-filtres` (D3, analyse locale).
- Vue : [`analyse-git.md`](../diagrams/capacites/analyse-git.md) ; utilisateur : [`remote-indexing.md`](../../user/remote-indexing.md).
- Mise en œuvre : [fiche SEC-0083](../../project/history/adr/mise-en-oeuvre/SEC-0083.md).
- Décision liée : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (code non fiable et indexation distante).
