---
paths:
  - "docs/architecture/adr/**"
  - "docs/architecture/arc42/09-decisions.md"
  - "openspec/changes/**/design.md"
---

# Règles — Quand écrire un ADR (et quand ne pas en écrire)

Référence humaine : section « Quand écrire un ADR » de `docs/architecture/adr/README.md` et
[GEN-0088](../../docs/architecture/adr/GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md). Format, gabarits
et index : `.claude/rules/documentation.md` (section ADR) et la commande `/minos:adr`.

## Le filtre : trois questions, trois « oui »

Un ADR mémorise une **décision d'architecture durable, encore en vigueur et coûteuse à inverser**, dont les
raisons se perdraient sans lui. Avant d'en créer un, répondre aux trois questions. Un seul « non » suffit : ce
n'est pas un ADR.

1. **Décision** : fixe-t-il un choix entre plusieurs options réelles ? Un constat, une mesure, un plan ou un état
   d'avancement n'est pas une décision.
2. **Portée et durée** : contraint-il durablement plusieurs modules, une surface publique (CLI, API Java, MCP,
   NEXUS, plugin), un format persisté, un modèle de confiance ou de sécurité, la toolchain ou la livraison ?
3. **Coût du retour arrière** : l'inverser casserait-il des données, des contrats, des garanties de sécurité ou
   une part importante du code ?

## Ce n'est pas un ADR

| Contenu | Où l'écrire |
|---|---|
| état d'un jalon, preuve de qualification, SHA, mesure datée | `docs/project/history/` ou le suivi d'audit |
| récit de la mise en œuvre d'un ADR | `docs/project/history/adr/mise-en-oeuvre/{ID}.md` |
| plan, backlog, ordre de travail | `docs/project/roadmap/` ou un changement OpenSpec |
| exigence et scénarios d'un comportement | `openspec/specs/` par un changement OpenSpec |
| étude, comparaison, option sans décision | `docs/project/research/` |
| description d'un mécanisme, mode d'emploi | `docs/developer/` ou `docs/user/` |
| convention locale, nommage, style | `.claude/rules/` ou une règle de linter |
| correctif, fonctionnalité, classe | le commit et la PR |

## Avant d'écrire : modifier plutôt que créer

- **Un ADR existant couvre déjà le sujet** : le citer, ou clarifier son texte si son sens ne change pas. Jamais
  d'ADR jumeau.
- **La décision change en entier** : le nouvel ADR est accepté, l'ancien est remplacé et part en archive.
- **La décision change en partie** : pas d'« amendement » qui cohabite avec l'original. Écrire un **ADR
  consolidé** qui réunit toute la décision en vigueur et remplace les deux. À tout moment, une décision se lit en
  **un seul** ADR actif.
- **Plusieurs ADR se lisent toujours ensemble** : les regrouper dans l'un d'eux, qui garde son numéro. Reprendre
  chaque règle sans en changer le sens, écrire dans `References` quels points viennent de quel ADR, archiver les
  autres, et corriger les points cités dans le code, les gates, la documentation et `.claude/` (règles, agents,
  commandes, skills) : y chercher chaque numéro archivé, sous les formes `ADR NNNN` et `{PRÉFIXE}-NNNN`.
  `check-adr-citations.py` refuse un numéro archivé, inconnu ou sans son identifiant complet dans
  `docs/architecture/` et `.claude/` ; ailleurs, la recherche reste manuelle. `check-archived-change-links.py`
  refuse un lien ou une ancre cassés, pas un numéro cité sans lien.
  Faire comparer ancien et nouveau texte, règle par règle, par un relecteur qui ne les a pas écrits : portées,
  exceptions et critère qui prime se perdent sans bruit.

## Cycle de vie

- « Proposée » est un état transitoire. Une proposition qui n'est portée par aucun changement OpenSpec en cours est
  archivée comme rejetée. Seul le propriétaire accepte une décision, à une date écrite.
- Une décision exécutée une fois pour toutes (migration, renommage, déplacement) et qui n'impose plus de règle au
  code est archivée. Si elle impose encore une règle, l'ADR ne garde que cette règle.
- Un ADR retiré n'est **jamais supprimé** : il part dans `docs/project/history/adr/` par `git mv`, avec un bandeau
  qui dit ce qui le remplace. Son numéro reste unique, jamais réutilisé ni renuméroté. Archgate ne lit pas
  l'archive.

## Forme d'un ADR actif

- Il suit le gabarit le plus court qui explique le choix, dans `docs/architecture/adr/gabarit/` : `adr-light.md`
  (effet circonscrit, retour simple), `template.md` (standard : plusieurs modules ou options) ou `adr-extended.md`
  (migration difficile à inverser, risque majeur). Le risque prime sur le nombre de modules.
- `Decision` s'ouvre par `**Statut : acceptée (AAAA-MM-JJ).** Origine : …` et porte une ligne
  `Périmètre : … Hors périmètre : …`. Ses points numérotés sont cités par le code et les gates : garder leur numéro.
  Elle seule peut ajouter des sous-sections propres au sujet, pour grouper ses points.
- Une alternative est sourcée, ou présentée comme une analyse datée. Aucune raison historique n'est inventée.
- Rédigé au présent : il dit ce qui est décidé aujourd'hui, sans récit du chantier ni « auparavant »,
  « désormais » ou « mis à jour pour… ». Livraisons, mesures datées et preuves vont dans la fiche de mise en œuvre,
  citée dans `References`.
- Il porte des `Do's and Don'ts` vérifiables. Une contrainte qui se lit dans des fichiers a sa **règle Archgate
  compagnon** (`{ID}-{slug}.rules.ts`), qui lit les mêmes sources que le gate Python correspondant ; sinon,
  `Compliance and Enforcement` dit comment elle est tenue (test, revue, gate de CI).
- Un ADR sans contrainte vérifiable ni conséquence sur le code est suspect : c'est probablement une étude ou une
  documentation.

## Contrôles

Tenus par `GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.rules.ts` (`archgate check`) :

- fichier nommé `{PRÉFIXE}-{NNNN}-{slug}.md`, `id` égal au début du nom, préfixe cohérent avec `domain` ;
- numéro unique dans le registre **et** dans les archives ;
- chaque ADR actif figure dans l'index `docs/architecture/adr/README.md` ;
- titre `#` identique au `title` ;
- les six sections dans l'ordre du gabarit, leurs sous-sections communes, le statut et le périmètre ;
- les trois gabarits présents et conformes ;
- les fonctions recopiées dans les règles, identiques à `gabarit/fonctions-communes.ts` ;
- aucune archive dans le registre.

À vérifier en revue, faute de contrôle automatique : le niveau de gabarit adapté au risque, les sous-sections
`Critères de décision`, `Alternatives` et `Réversibilité` des niveaux standard et extended, l'exactitude des sources,
l'absence de récit de chantier.
