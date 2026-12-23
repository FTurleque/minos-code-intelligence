---
id: GEN-0088
title: "Tenir le registre d'ADR au format Archgate, selon trois gabarits"
domain: general
rules: true
files: ["docs/architecture/adr/**", "docs/project/history/adr/**", ".archgate/**"]
---

# Tenir le registre d'ADR au format Archgate, selon trois gabarits

## Context

Le registre des décisions de MINOS occupe l'emplacement que prévoit arc42 (section 9). Trois lecteurs s'en servent : les contributeurs, les agents et Archgate. Archgate impose un en-tête YAML en ligne 1 et nomme un ADR `{ID}-{slug}.md` ; ses résumés (`archgate review-context`) ne reprennent que les sections `Decision` et `Do's and Don'ts`.

Les numéros des ADR sont uniques dans tout le registre et cités par des centaines de liens, par le code et par des gates.

Un ADR se lit pour savoir ce qui est décidé et pourquoi. Un récit de chantier, des mesures datées ou une décision retirée, placés au même endroit, masquent la règle en vigueur.

### Critères de décision

1. Une décision en vigueur se lit en un seul endroit, sans son historique. Ce critère prime.
2. Les identifiants cités restent valides.
3. La forme se contrôle par lecture de fichiers.
4. La longueur d'un ADR suit le risque de la décision.

### Alternatives

Identifiant des ADR, étudié le 2026-10-23 ([GEN-0073](../../project/history/adr/GEN-0073-tenir-le-registre-d-adr-au-format-archgate.md)) :

- **`ADR-NNNN` pour tous** — écarté : l'identifiant et le nom de fichier sortent de la convention Archgate.
- **Préfixe du domaine et numérotation par domaine** (`ARCH-001`) — écarté : tout le registre serait renuméroté et ses citations cassées.

Gabarits et archives, décision du propriétaire du 2026-12-22 :

- **Un gabarit unique** — écarté : trop long pour un arbitrage court, trop court pour une migration difficile à inverser.
- **Une section « Mise en œuvre » dans chaque ADR** — écartée : elle grossit à chaque chantier et repousse la décision hors de vue.
- **Un sous-dossier `archive/` dans le registre** — écarté : des décisions retirées restent mêlées à l'architecture courante, alors que leur valeur est historique.

## Decision

**Statut : acceptée (2026-12-22).** Origine : décision du propriétaire, après le constat AUD-QUA-28 de l'audit du 2026-11-15.

1. `docs/architecture/adr/` est le registre unique des décisions en vigueur ou proposées. `.archgate/config.json` y pointe (`paths.adrs`) et déclare le domaine `security` (préfixe `SEC`). `.archgate/adrs/` ne contient qu'un `.gitkeep`, exigé par la CLI.
2. Un ADR s'appelle `{ID}-{slug}.md` et son `id` vaut `{PRÉFIXE}-{NNNN}` : préfixe du domaine (`architecture` → `ARCH`, `backend` → `BE`, `data` → `DATA`, `general` → `GEN`, `security` → `SEC`) et numéro à quatre chiffres, unique dans le registre et ses archives, pris à la suite de l'index, jamais renuméroté ni réutilisé. Le titre `#` reprend exactement le `title`.
3. Un ADR suit l'un des trois gabarits de `gabarit/` et le plus court qui explique le choix. Le risque prime sur le nombre de modules.

   | Gabarit | Quand | Longueur visée |
   |---|---|---|
   | `adr-light.md` | effet durable circonscrit, retour simple, arbitrage court | 1 page |
   | `template.md` (standard) | plusieurs modules ou plusieurs options, avec un compromis à expliquer | 2 à 3 pages |
   | `adr-extended.md` | migration difficile à inverser, risque majeur, engagement transverse coûteux | 4 à 8 pages |

   Les titres de section et de sous-section sont ceux du gabarit, dans son ordre ; seule `Decision` peut ajouter des sous-sections propres au sujet, pour grouper ses points. Le texte est en français. `Decision` s'ouvre par `**Statut : acceptée (AAAA-MM-JJ).**` ou `**Statut : proposée (AAAA-MM-JJ).**` et se termine par une ligne `Périmètre : … Hors périmètre : …`. Les points de `Decision` sont numérotés quand le code ou un gate les cite, et gardent leur numéro.
4. Une règle Archgate vit à côté de son ADR (`{ID}-{slug}.rules.ts`, `rules: true`), porte un identifiant en kebab-case anglais, lit les mêmes sources que le gate Python correspondant, qui reste celui de la CI, et a été vue en échec sur une mutation. Quand elle ne regarde qu'une partie du dépôt, l'en-tête la borne par `files`.
5. Un ADR ne s'écrit que pour une décision entre options réelles, durable et coûteuse à inverser (« Quand écrire un ADR », dans l'index). Un ADR amendé ne coexiste pas avec son amendement : amendement total, le nouvel ADR remplace l'ancien ; amendement partiel, un ADR consolidé remplace les deux. Des décisions voisines qui se lisent toujours ensemble se regroupent dans l'un de leurs ADR : il garde son numéro, reprend chaque règle des autres sans en changer le sens, et ses `References` disent quels points viennent de quel ADR. Un ADR remplacé, rejeté ou reclassé part dans `docs/project/history/adr/`, avec un bandeau qui dit ce qui le remplace. Il n'est jamais supprimé.
6. Un ADR ne raconte pas son chantier. Ce qui a été livré, les mesures datées et les preuves de qualification vont dans une fiche `docs/project/history/adr/mise-en-oeuvre/{ID}.md`, citée dans `References`. La fiche se complète par des ajouts datés ; ce qu'elle contient déjà n'est pas réécrit. Un écart ouvert entre la décision et le code s'écrit sous « Écarts constatés », daté et prouvé, sans modifier la décision.
7. Une alternative est soit sourcée (étudiée à l'époque), soit présentée comme une analyse datée. Aucune raison historique n'est reconstituée.

Périmètre : `docs/architecture/adr/`, `docs/project/history/adr/`, `.archgate/`. Hors périmètre : la forme des changements OpenSpec, des audits et des documents d'architecture arc42.

## Do's and Don'ts

### Do

- Passer le filtre « Quand écrire un ADR » avant d'écrire ; sinon orienter le contenu vers l'historique, la roadmap, OpenSpec, une étude ou une règle.
- Copier le gabarit du niveau choisi, prendre le numéro suivant de l'index et nommer le fichier `{PRÉFIXE}-{NNNN}-{slug}.md`.
- Ouvrir `Decision` par le statut et sa date, la fermer par le périmètre.
- Remplacer par un ADR consolidé tout ADR modifié en partie, et archiver l'ancien avec son bandeau.
- Écrire les contrôles qui existent réellement, avec leur chemin ; écrire « Aucun » sinon.

### Don't

- Ne pas renuméroter un ADR ni réutiliser un numéro, archives comprises.
- Ne pas recréer d'archive dans le registre, ni de registre ou de pont dans `.archgate/adrs/` ; ne pas utiliser `archgate adr create`, qui numérote par domaine.
- Ne pas laisser un ADR amendé actif à côté de son amendement.
- Ne pas modifier une décision acceptée pour la faire coïncider avec le code : consigner l'écart.
- Ne pas écrire dans un ADR le récit d'un chantier, une mesure datée sans effet sur le choix, ni une alternative inventée.
- Ne pas déclarer `rules: true` sans règle compagnon vue en échec.

## Consequences

### Positive

- Un fichier par décision en vigueur, lu par les humains, l'index arc42, Archgate et les agents.
- La même information se trouve à la même place dans chaque ADR, et sa présence se contrôle.
- Les numéros historiques et leurs renvois restent valides ; le préfixe dit le domaine.

### Negative

- Les titres de section sont en anglais dans des documents en français.
- Comprendre comment une décision a été réalisée demande d'ouvrir une seconde page.
- `README.md` vit dans le dossier sans en-tête : Archgate le signale comme non lu, ce qui interdit le mode `--strict`.

### Risks

- Une évolution du schéma Archgate impose de reprendre les en-têtes : vérifier `archgate adr list` à chaque montée de version de la CLI.
- Une règle bornée par `files` ne s'exécute que si un fichier de son périmètre a changé, ou sur un arbre propre égal à la base.

### Réversibilité

Le format se change par un ADR qui remplace celui-ci, au prix d'une reprise de chaque ADR actif. Les numéros et les noms de fichiers ne dépendent pas des gabarits. Remettre les archives dans le registre est un `git mv` suivi du recalcul des liens et des chemins cités par les gates.

## Compliance and Enforcement

### Automated Enforcement

- `GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.rules.ts`, par `archgate check --adr GEN-0088` : nom, `id` et préfixe (`adr-id-matches-file-name`), numéro unique archives comprises (`adr-number-is-unique`), présence dans l'index (`adr-listed-in-index`), titre égal au `title` (`adr-heading-matches-title`), sections, statut et périmètre (`adr-follows-template`), trois gabarits conformes (`templates-follow-registry`), copies des fonctions communes identiques à [`gabarit/fonctions-communes.ts`](gabarit/fonctions-communes.ts) (`rule-helpers-match-template`), aucune archive dans le registre (`registry-holds-no-archive`), `.archgate/adrs/` vide (`archgate-adrs-holds-only-gitkeep`). Aucun gate Python ne contrôle la forme des ADR : ces règles se jouent à la demande, hors CI.
- `archgate adr list` : un ADR actif absent de la liste a un en-tête invalide.

### Manual Enforcement

- Un nouvel ADR passe le filtre, suit le gabarit adapté à son risque et figure dans `README.md` et dans `docs/architecture/arc42/09-decisions.md`.
- Le niveau choisi, l'exactitude des sources et l'absence de récit de chantier se jugent à la relecture.

## References

- Index du registre et critères : [`README.md`](README.md) ; usage de l'outil : [`archgate.md`](../../developer/archgate.md).
- Vues arc42 : [section 9](../arc42/09-decisions.md).
- Archives et fiches de mise en œuvre : [`docs/project/history/adr/`](../../project/history/adr/README.md).
- Documentation Archgate : `reference/configuration` (`paths.adrs`), `reference/adr-schema`, `guides/writing-adrs`, `guides/writing-rules`.
- Remplace : [GEN-0073](../../project/history/adr/GEN-0073-tenir-le-registre-d-adr-au-format-archgate.md).
