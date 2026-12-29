# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DOC-12 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd` ; tag `v1.3.0` = `2631623029b0a87559cde4574317de615867de0e`, ancêtre du HEAD.

| Fait | Preuve |
|---|---|
| Catalogue : 63 entrées au tag, 72 au HEAD | `docs/developer/generated/product-facts.md` |
| Ajouts nommés dans les notes : `architecture-check`, `change-impact`, `hotspots`, `minos_change_impact`, `minos_git_activity`, `minos_projects`, `minos_snapshot_freshness`, `minos_source` | `docs/user/release-notes/unreleased.md` |
| Ajout non nommé : `explorer serve` | même fichier |
| Absents aussi : pgAdmin, `semantic projection`, champ `resumableRuns` de `doctor`, refus natif de scip-java, neutralisation des sorties texte, collation périmée, budget mémoire des vues, zone de travail PostgreSQL | recherche littérale dans le même fichier |
| Le job qui joue le contrôle clone tout l'historique | `.github/workflows/pr-ci.yml:61`, `fetch-depth: 0` |
| La note est renommée avant le tag, dans la PR de release | `.claude/skills/minos-release-promotion/SKILL.md:21-23` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Fonctions livrées, non annoncées | `main` depuis `v1.3.0` | `unreleased.md` | groupe 2 |
| Commandes livrées, absentes du catalogue | `semantic projection`, `mcp` | catalogue généré | notes ici, catalogue dans `aligner-la-reference-publique-sur-le-catalogue` |

## Exigences couvertes

- `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé : D1, D2, D3
- `chaine-de-livraison` › Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles : D4, D5

## Objectifs et non-objectifs

Objectif : aucune commande ni aucun outil MCP n'atteint une release sans être annoncé. Non-objectif : détecter par script un changement de comportement sans nouvelle entrée.

## Responsabilités et frontières des composants

`product-facts.py` rend déjà le catalogue ; il lit en plus le catalogue du tag par `git show` et les notes. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, migration, performance : non applicables, le contrôle lit des fichiers versionnés et rend un verdict.

## Contrats d'interface

Refus : nom de l'entrée et chemin des notes attendues, code 2, celui de toute erreur levée sous `main` par ce script ; le code 1 reste réservé à un catalogue périmé. Une entrée de commande est cherchée comme suite de mots dans un code en ligne : `minos explorer serve --port …` annonce `explorer serve`. Un retrait d'entrée n'est pas jugé ici : ARCH-0016 l'interdit sur les contrats publics.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | D'où viennent les deux catalogues et les notes comparés ? | Qualité et gouvernance, documentation | `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé | dossier `chaine-de-livraison` |
| Activité ou décision | flowchart (activité) | Quand une entrée du catalogue est-elle refusée ? | Qualité et gouvernance | la même | dossier `chaine-de-livraison` |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### D'où viennent les deux catalogues et les notes comparés ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé

```mermaid
flowchart LR
  STATUS["STATUS.md : dernière release"]
  TAG[("tag vX.Y.Z : product-facts.md")]
  CAT["catalogue calculé depuis les sources"]
  NOTES["unreleased.md et notes de versions plus hautes"]
  PF["product-facts.py --check"]
  STATUS -->|"nom du tag"| PF
  TAG -->|"git show"| PF
  CAT --> PF
  NOTES --> PF
```

### Quand une entrée du catalogue est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : la même

```mermaid
flowchart TD
  S(["Dernière release de STATUS.md"]) --> T{"Tag et catalogue du tag lisibles ?"}
  T -->|"non"| KO(["Refus nommé"])
  T -->|"oui"| E["Pour chaque entrée du catalogue courant"]
  E --> A{"Déjà au tag ?"}
  A -->|"oui"| OK(["Accepté"])
  A -->|"non"| N{"Nommée dans unreleased.md ou une note plus haute ?"}
  N -->|"non"| KO
  N -->|"oui"| OK
```

## Décisions

- **D1.** [Décision] La base est le catalogue du tag, immuable, et non une liste tenue à la main. Conséquence : un clone sans tags échoue avec le remède, y compris pour un candidat Windows local.
- **D2.** [Décision] Les notes d'une version plus haute que la dernière release comptent : la PR de release renomme `unreleased.md` avant que le tag existe, et le contrôle doit y rester vert.
- **D3.** [Décision] La recherche ne lit que le code en ligne, borné en début et en fin de mot, pour qu'un mot courant comme « hotspots » en prose ne suffise pas.
- **D4.** [Décision] Le reste se rapproche à la main, à partir des changements archivés depuis le tag. Écarté : un gate sur l'archive OpenSpec, dont la plupart des changements ne sont pas visibles d'un utilisateur.
- **D5.** [Décision] Nommer une entrée nouvelle au catalogue n'est pas annoncer une fonction nouvelle. Pour `minos mcp`, livré depuis longtemps, la note écrit « `minos --help` liste désormais `minos mcp` ». Écarté : une liste d'exceptions dans le gate.

Primitives cherchées : `product-facts.py` sait déjà lire l'aide et le catalogue ; la dernière release se lit comme dans `presenter-la-derniere-release-dans-les-pages-d-accueil`. Aucune dépendance nouvelle.

## Qualification des capacités

Aucune requalification. Les notes reprennent les limites déjà écrites dans `docs/user/semantic-explorer.md` et `docs/user/inspecter-postgresql-avec-pgadmin.md`.

## Risques et compromis

- Le tag est lu dans l'historique : une étiquette déplacée fausserait la base → les tags `vX.Y.Z` sont immuables.
- Une annonce fausse passe le gate, qui ne lit que des noms → relecture du changement avant son intégration.

## Vérification

`python scripts/docs/test_product_facts.py`, `python scripts/docs/product-facts.py --check`, puis `python .claude/scripts/run_gates.py`. Non vérifiable avant la prochaine release : la PR de release réelle.

## Documentation durable à mettre à jour

`docs/user/release-notes/unreleased.md`, `docs/developer/quality-gates.md`, `.claude/skills/minos-release-promotion/SKILL.md`, dossier `docs/architecture/diagrams/capacites/chaine-de-livraison.md` et son index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé | Ajout non annoncé ; Note renommée avant le tag ; Tag illisible | D1 à D3, activité | 1.1, 1.2 | à écrire dans `scripts/docs/test_product_facts.py` |
| idem | Dépôt après correction | composants | 2.2 | `python scripts/docs/product-facts.py --check` |
| `chaine-de-livraison` › Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles | Explorateur sémantique ; Livraison déjà publiée ; Commande ancienne, nouvelle au catalogue | D4, D5 | 2.1, 2.2 | tableau « Rapprochement » de ce design |

## Questions ouvertes

Aucune.
