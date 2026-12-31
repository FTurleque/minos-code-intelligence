# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DOC-12 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, avant la campagne ; le relevé à jour est dans « Rapprochement » ; tag `v1.3.0` = `2631623029b0a87559cde4574317de615867de0e`, ancêtre du HEAD.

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

`product-facts.py` rend déjà le catalogue ; il lit en plus le catalogue du tag par `git show` et les notes, avec `--check` seulement. Il lit le catalogue généré du tag, pas ses sources Java : l'emplacement des déclarations MCP peut changer d'une release à l'autre. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, migration, performance : non applicables, le contrôle lit des fichiers versionnés et rend un verdict.

## Contrats d'interface

Refus : nom de l'entrée et chemin des notes attendues, code 2, celui de toute erreur levée sous `main` par ce script ; le code 1 reste réservé à un catalogue périmé. Une entrée est cherchée en tête d'un code en ligne, après `minos` ou `minos.cmd` au plus, et suivie d'une espace ou de la fin : `minos explorer serve --port …` annonce `explorer serve`. C'est la règle du guide de la CLI ; une suite de mots au milieu d'un code ne suffit pas, sinon `minos ide health` annoncerait `health`. Un retrait d'entrée n'est pas jugé ici : ARCH-0016 l'interdit sur les contrats publics.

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
- **D3.** [Décision] La recherche ne lit que le code en ligne, borné en début et en fin de nom, pour qu'un mot courant comme « hotspots » en prose ne suffise pas.
- **D4.** [Décision] Le reste se rapproche à la main, à partir des changements archivés depuis le tag. Écarté : un gate sur l'archive OpenSpec, dont la plupart des changements ne sont pas visibles d'un utilisateur.
- **D5.** [Décision] Nommer une entrée nouvelle au catalogue n'est pas annoncer une fonction nouvelle. Pour `minos mcp`, livré depuis longtemps, la note écrit « `minos --help` liste désormais `minos mcp` ». Écarté : une liste d'exceptions dans le gate.

Primitives cherchées : `product-facts.py` sait déjà lire l'aide et le catalogue ; la dernière release se lit par `published_releases` de `scripts/docs/check-current-docs.py`. Aucune dépendance nouvelle.

## Qualification des capacités

Aucune requalification. Les notes reprennent les limites déjà écrites dans `docs/user/semantic-explorer.md` et `docs/user/inspecter-postgresql-avec-pgadmin.md`.

## Risques et compromis

- Le tag est lu dans l'historique : une étiquette déplacée fausserait la base → les tags `vX.Y.Z` sont immuables.
- Une annonce fausse passe le gate, qui ne lit que des noms → relecture du changement avant son intégration.

## Vérification

`python scripts/docs/test_product_facts.py`, `python scripts/docs/product-facts.py --check`, puis `python .claude/scripts/run_gates.py`. Non vérifiable avant la prochaine release : la PR de release réelle.

## Documentation durable à mettre à jour

`docs/user/release-notes/unreleased.md`, `docs/developer/quality-gates.md`, `.claude/skills/minos-release-promotion/SKILL.md` (texte remis au pilote, tâche 2.3), dossier `docs/architecture/diagrams/capacites/chaine-de-livraison.md` et son index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `chaine-de-livraison` › Une commande ou un outil MCP ajouté depuis la dernière release est annoncé | Ajout non annoncé ; Note renommée avant le tag ; Tag illisible | D1 à D3, activité | 1.1, 1.2 | `scripts/docs/test_product_facts.py#test_every_addition_that_no_note_names_is_refused_by_its_name`, `scripts/docs/test_product_facts.py#test_the_prose_a_comment_or_a_longer_name_does_not_announce`, `scripts/docs/test_product_facts.py#test_the_note_of_the_next_version_announces_before_its_tag_exists`, `scripts/docs/test_product_facts.py#test_the_note_of_the_latest_release_or_of_an_older_one_does_not_announce`, `scripts/docs/test_product_facts.py#test_an_absent_tag_is_refused_with_the_command_that_fetches_it`, `scripts/docs/test_product_facts.py#test_a_tag_without_a_readable_catalogue_is_refused`, `scripts/docs/test_product_facts.py#test_the_check_refuses_an_addition_that_the_real_notes_do_not_announce` |
| idem | Dépôt après correction | composants | 2.2 | `python scripts/docs/product-facts.py --check` |
| `chaine-de-livraison` › Les notes de la prochaine version annoncent avec leurs limites les livraisons visibles | Explorateur sémantique ; Livraison déjà publiée ; Commande ancienne, nouvelle au catalogue | D4, D5 | 2.1, 2.2 | tableau « Rapprochement » de ce design |

## Rapprochement

[Existant vérifié] Relevé le 30 décembre 2026 au commit `4df97455e` : catalogue de 77 entrées (37 outils MCP, 40 commandes) contre 63 au tag, soit 14 ajouts, tous nommés dans les notes ; 169 changements archivés depuis `v1.3.0` (`git log --no-renames --diff-filter=A v1.3.0..HEAD -- openspec/changes/archive`), dont 49 ont une section dans `docs/user/release-notes/unreleased.md`. Les changements archivés après ce commit sont à ajouter par celui qui les livre.

### Changements visibles

| Changement | Visible | Section des notes |
|---|---|---|
| `borner-les-gros-snapshots-au-tas` | oui | Mémoire des index chargés |
| `forcer-guava-dans-le-classpath-de-scip-java` | oui | scip-java : à réinstaller sous Linux et WSL2 |
| `garder-les-chemins-de-jdk-hors-des-messages` | oui | scip-java : à réinstaller sous Linux et WSL2 |
| `explorer-l-index-semantique-dans-un-navigateur` | oui | Explorer l'index sémantique dans un navigateur ; API Java : exploration de l'index sémantique |
| `inspecter-postgresql-avec-pgadmin` | oui | Runtime Docker : inspecter PostgreSQL avec pgAdmin |
| `projeter-l-index-semantique-en-2d` | oui | Carte 2D de l'index sémantique |
| `borner-les-caches-applicatifs-par-le-tas` | oui | Mémoire des index chargés |
| `dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete` | oui | Mémoire des index chargés |
| `cabler-les-adaptateurs-embarques-par-la-racine-de-composition` | oui | API Java : fabriques statiques des cas d'usage retirées |
| `centraliser-la-politique-de-lancement-de-l-explorateur` | oui | Explorer l'index sémantique dans un navigateur |
| `distinguer-l-erreur-d-usage-de-l-echec-interne` | oui | API Java : reclassement d'une erreur d'argument interne ; MCP : genre de symbole inconnu |
| `injecter-les-collaborateurs-des-cas-d-usage` | oui | API Java : fabriques statiques des cas d'usage retirées |
| `porter-l-historique-d-import-derriere-un-port` | oui | API Java : fabriques statiques des cas d'usage retirées |
| `tracer-les-echecs-internes-des-surfaces` | oui | Diagnostic des échecs internes |
| `retirer-la-racine-de-composition-de-la-facade` | oui | API Java : accesseurs internes de `MinosApplication` retirés |
| `neutraliser-le-nom-d-un-projet-affiche` | oui | CLI : valeurs d'un dépôt dans les sorties texte |
| `neutraliser-les-valeurs-du-depot-affichees` | oui | CLI : valeurs d'un dépôt dans les sorties texte |
| `nommer-les-projets-dont-le-montage-est-retire` | oui | Runtime Docker : état et retrait d'un projet |
| `signaler-une-collation-ou-une-extension-perimee` | oui | Runtime Docker : base PostgreSQL existante ; Runtime Docker : état et retrait d'un projet |
| `nommer-les-refus-et-versionner-les-documents-semantiques` | oui | Schéma PostgreSQL 7 et format local 3 de l'index sémantique ; Refus nommés à l'ouverture |
| `refuser-l-installation-native-de-scip-java-sous-windows` | oui | scip-java : à réinstaller sous Linux et WSL2 |
| `decrire-les-outils-mcp-sans-jalon` | oui | MCP : descriptions des tools et instructions du serveur |
| `designer-un-symbole-par-son-nom-qualifie` | oui | MCP : symbole désigné par son nom qualifié |
| `dire-quand-la-migration-postgresql-est-refusee` | oui | Runtime Docker : base PostgreSQL existante |
| `lister-les-projets-par-le-mcp` | oui | MCP : liste des projets enregistrés |
| `croiser-activite-git-et-centralite` | oui | CLI : activité et centralité par module |
| `dedupliquer-le-contexte-hybride` | oui | Contexte hybride : un élément par symbole |
| `diagnostiquer-un-stockage-postgresql-indisponible` | oui | Diagnostic d'un stockage indisponible |
| `dire-la-fraicheur-du-snapshot-par-le-mcp` | oui | MCP : fraîcheur du snapshot |
| `estimer-l-impact-de-fichiers-modifies` | oui | CLI et MCP : impact de fichiers modifiés |
| `lire-une-source-indexee-par-le-mcp` | oui | MCP : lecture d'une source indexée ; CLI : chemin refusé par `minos get-source` |
| `rendre-l-activite-git-par-le-mcp` | oui | MCP : activité Git |
| `segmenter-les-identifiants-de-la-recherche-hybride` | oui | Recherche hybride : mots d'un identifiant composé |
| `verifier-des-regles-d-architecture` | oui | CLI : règles d'architecture |
| `accelerer-l-ouverture-confinee-sous-windows` | oui | Windows : lecture des fichiers d'un projet plus rapide |
| `attribuer-les-modules-d-un-index-importe` | oui | Import SCIP : module de chaque symbole |
| `rendre-le-code-d-un-symbole-dans-le-contexte-hybride` | oui | Contexte hybride : un élément par symbole |
| `rendre-seulement-un-remote-reconnu` | oui | Activité Git : adresse du dépôt distant |
| `borner-la-memoire-des-lectures-d-un-depot-analyse` | oui | Activité Git : textes très longs |
| `debloquer-la-page-des-clients-ia` | oui | Installateur Windows |
| `aligner-la-reference-publique-sur-le-catalogue` | oui | CLI : aide générale |
| `alleger-le-parcours-d-impact` | oui | Impact : moins de mémoire sur un projet dense |
| `chercher-dans-la-documentation-et-la-configuration` | oui | Recherche dans la documentation et la configuration |
| `choisir-les-outils-exposes-par-le-mcp` | oui | MCP : choisir les outils publiés |
| `comparer-deux-snapshots-d-un-projet` | oui | CLI : comparer deux index |
| `eprouver-le-jar-distribue-dans-un-hote-java` | oui | API Java : backend PostgreSQL dans une application hôte |
| `nommer-un-mot-de-passe-postgresql-indisponible` | oui | Diagnostic d'un stockage indisponible |
| `refuser-un-depot-git-au-format-sha-256` | oui | Dépôts Git au format SHA-256 : refus clair |
| `rendre-la-sante-d-un-depot` | oui | CLI : santé d'un dépôt ; Dépôt Git présent mais inutilisable |

### Changements sans annonce propre

| Changements | Visible | Raison |
|---|---|---|
| `executer-le-front-de-l-explorateur-en-test`, `ajuster-la-projection-sur-l-echantillon-en-memoire`, `paginer-l-index-semantique-local-sans-le-charger`, `retirer-le-comptage-par-page-des-lectures-postgresql`, `fiabiliser-la-surface-de-l-explorateur`, `trancher-la-langue-du-contrat-de-l-explorateur`, `decouper-le-script-de-l-explorateur`, `rendre-le-survol-de-la-carte-independant-du-nombre-de-points`, `liberer-la-table-de-symboles-avec-sa-vue`, `mesurer-la-projection-et-l-explorateur-au-banc`, `mesurer-la-description-des-documents-de-l-explorateur` | non | Part de l'explorateur ou de la carte, jamais publiés avant : décrits par leur section, sans ligne propre |
| `compter-toute-vue-admise-et-lier-le-rapatriement-postgresql`, `normaliser-les-noms-de-tests-lies-sans-recompilation`, `reduire-les-lectures-de-la-voie-wsl`, `decouper-l-executeur-d-indexation-et-le-codec-de-snapshot`, `refuser-un-nom-de-secret-herite-et-une-garde-illisible`, `supprimer-les-vues-miroirs-de-la-cli`, `unifier-le-contrat-des-codes-de-sortie`, `tester-la-logique-d-interface-du-plugin`, `injecter-les-ports-des-operations-locales`, `tenir-le-contrat-de-la-facade-par-le-garde`, `reclasser-minos-nexus-en-module-de-contrat`, `aligner-les-compose-sur-l-absence-de-provider-en-docker` | non | Code du produit modifié sans changement de sortie ni action de l'utilisateur |
| `couvrir-le-clone-distant-par-l-ouverture-de-confiance`, `refuser-la-disparition-de-la-racine-du-clone`, `refuser-une-mesure-partielle-du-clone` | réservé | Lecture d'un dépôt Git distant : sujet repris par un autre changement de la campagne, qui écrira ses notes |
| `actualiser-l-index-quand-les-fichiers-changent`, `etudier-un-quota-disque-par-job-sous-linux` | non | Étude ou mesure : rien n'est développé |
| `documenter-les-reglages-de-configuration`, `documenter-minos-a-cote-du-mcp-d-intellij`, `decrire-le-choix-exclusif-du-backend-mcp`, `presenter-la-derniere-release-dans-les-pages-d-accueil`, `controler-la-version-de-java-des-pages-de-prerequis`, `corriger-les-ports-annonces-et-le-corpus-du-banc` | non | Documentation utilisateur seule : le produit ne change pas |
| `actualiser-le-document-de-mutation`, `actualiser-le-dossier-des-frontieres-de-modules`, `aligner-la-documentation-courante-apres-le-sprint-11`, `aligner-la-documentation-courante-apres-le-sprint-12`, `aligner-la-documentation-courante-apres-le-sprint-13`, `aligner-la-prose-d-architecture-sur-le-code`, `aligner-la-prose-de-la-facade-apres-le-sprint-10`, `aligner-le-suivi-et-les-liens-apres-le-sprint-14`, `aligner-les-gardes-de-la-chaine-d-approvisionnement-sur-leurs-lecteurs`, `aligner-les-specs-sur-le-registre-regroupe`, `ancrer-le-plancher-de-l-ouverture-de-confiance`, `borner-la-couverture-des-zones-de-decembre`, `borner-la-couverture-des-zones-nouvelles`, `borner-la-qualification-docker-aux-pr-concernees`, `citer-les-preuves-de-dossier-par-membre`, `comparer-les-greffons-gradle-au-verrou`, `comparer-les-supertypes-de-la-facade-par-nom-qualifie`, `completer-le-garde-de-configuration-git`, `completer-les-vues-des-capacites`, `compter-comme-sautes-les-tests-propres-a-une-plateforme`, `compter-comme-sautes-les-tests-sans-lien-symbolique`, `compter-l-ancien-chemin-d-un-renommage-dans-la-portee`, `compter-les-diagrammes-de-l-index-des-dossiers`, `confirmer-les-ecritures-de-configuration-git`, `consigner-les-pieges-des-montees-de-version`, `corriger-les-references-du-registre-d-adr`, `decrire-l-action-sonar-epinglee`, `decrire-le-garde-de-frontieres-decoupe`, `deriver-les-modules-de-regles-du-garde`, `dire-ce-que-valent-les-tableaux-de-sprint`, `donner-une-source-unique-aux-tables-du-garde-de-frontieres`, `doter-chaque-gate-d-un-auto-test`, `epingler-les-fins-de-ligne-des-scripts-posix`, `epingler-les-plugins-d-agent`, `eprouver-l-assemblage-des-operations-locales`, `eprouver-la-lecture-des-supertypes-de-la-facade`, `eprouver-les-secrets-d-etape-et-le-volume-de-test`, `exiger-l-empreinte-des-distributions-des-wrappers`, `faire-echouer-les-preuves-de-verrou-muettes`, `fermer-les-contournements-des-garde-fous-d-agent`, `fixer-la-version-de-la-cli-openspec`, `fixer-le-perimetre-des-liens-courants`, `garder-la-memoire-d-agent-aux-lecons-durables`, `garder-les-frontieres-des-e-s-et-de-jgit`, `geler-les-dossiers-dates-d-audit`, `ignorer-un-numero-de-liste-apres-temurin`, `isoler-l-analyse-sonarcloud-du-code-de-la-pr`, `juger-le-secret-d-un-env-de-job`, `lever-les-reserves-des-gates-d-epinglage`, `lire-l-en-tete-et-les-throws-de-la-facade-dans-a11`, `lire-les-ecritures-d-import-dans-les-regles-de-frontieres`, `lire-les-ecritures-restantes-d-un-nom-dans-les-frontieres`, `lire-les-methodes-generiques-de-la-facade-dans-a11`, `lire-les-noms-coupes-autour-d-un-point-dans-les-frontieres`, `lire-les-valeurs-fausses-dans-rebase-exec`, `lire-toutes-les-ecritures-de-la-facade-dans-a11`, `plancher-de-couverture-du-budget-de-clone`, `proteger-les-adaptateurs-embarques-contre-le-retrait-de-leur-entree`, `prouver-la-lecture-du-compte-sous-windows`, `prouver-le-cablage-de-toutes-les-regles-du-garde`, `prouver-les-bornes-et-le-masque-des-sorties`, `prouver-les-scenarios-qualite`, `prouver-les-tests-temporises-par-un-signal`, `refuser-la-superclasse-et-eprouver-les-throws-de-la-facade`, `refuser-un-saut-decide-par-la-presence-du-lien`, `refuser-une-refspec-qui-force-le-push`, `relever-les-planchers-de-la-frontiere-des-providers`, `relire-arc42-contre-le-code`, `reparer-le-corpus-du-banc-et-le-catalogue-genere`, `retirer-la-branche-develop`, `retirer-les-nombres-du-dossier-des-frontieres`, `sauter-un-test-sans-lien-seulement-sous-windows`, `separer-le-jeton-sonarcloud-de-la-compilation-de-la-pr`, `solder-les-restes-de-java-25-et-de-develop`, `stabiliser-les-mesures-de-tas`, `synchroniser-les-tests-de-bail-par-un-signal`, `tenir-exacts-gradle-et-la-trace-du-bail-distant`, `tenir-la-regle-d-ecriture-du-cache-maven`, `tenir-les-champs-et-types-imbriques-de-la-facade-dans-a11`, `tenir-par-auto-test-l-appel-des-regles-de-jalon`, `tenir-par-auto-test-la-version-d-openspec`, `tenir-par-auto-test-les-regles-des-gardes`, `tester-postgresql-sans-testcontainers`, `verifier-une-preuve-par-sa-methode-exacte`, `verrouiller-l-empreinte-de-maven-dans-l-image`, `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` | non | Tests, gates, CI, dépendances de construction, architecture ou documentation interne |

### Livraisons sans changement OpenSpec

| Commit | Visible | Section des notes |
|---|---|---|
| `325e86e24`, runs interrompus dans `doctor` | oui | CLI : indexations à reprendre dans `minos doctor` |
| `47e287f5e` et `c8d2ff4dd`, mise à jour par l'installateur | oui | Installateur Windows |
| `4411c1bab`, image pgvector `1.0.0-pg17` | oui | Runtime Docker : base PostgreSQL existante |
| `138d6aea6`, sous-modules et état du dépôt | réservé | lecture des dépôts Git, comme ci-dessus |

`AddProject` est dans l'arbre du tag `v1.3.0` (`docker/scripts/mcp-lifecycle.ps1`) : les notes ne l'annoncent pas. `minos mcp` y était exécutable, hors de l'aide : les notes disent que `minos --help` le liste désormais, et que seule sa ligne d'aide est nouvelle.

## Pour le suivi de l'audit

Ligne à reporter : AUD-DOC-12, implémenté par le changement `annoncer-les-commandes-livrees-depuis-la-derniere-release`, à dire archivé après son archivage. Preuves : `scripts/docs/product-facts.py#check_announcements`, `scripts/docs/test_product_facts.py#AnnouncedAdditionsTest`, `docs/user/release-notes/unreleased.md`. Reste : le texte du skill `minos-release-promotion` (tâche 2.3) et la première pull request de release réelle.

## Questions ouvertes

Aucune.
