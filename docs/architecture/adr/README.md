# Architecture Decision Records

MINOS utilise les Architecture Decision Records (ADR) pour documenter les **choix techniques structurants et durables**.

Les ADR décrivent l’architecture courante et son raisonnement. Les preuves, mesures, SHA et résultats de validation propres à un jalon sont conservés séparément dans [`../../project/history/milestones/`](../../project/history/milestones/README.md).

## Statuts

- **proposée** — en évaluation, sans valeur de règle ;
- **acceptée** — décision en vigueur.

Le statut et sa date ouvrent la section `Decision`. Un ADR **remplacé**, **rejeté** ou **reclassé** quitte le registre pour les [archives](../../project/history/adr/README.md).

## Quand écrire un ADR

Un ADR mémorise une **décision d'architecture durable, encore en vigueur, coûteuse à inverser**, dont les raisons se perdraient sans lui. Il faut répondre aux trois questions, sinon ce n'est pas un ADR :

1. **Décision** : quel choix entre plusieurs options réelles est fixé ? Un constat, une mesure, un plan ou un état d'avancement n'est pas une décision.
2. **Portée et durée** : contraint-il durablement plusieurs modules, une surface publique (CLI, API Java, MCP, NEXUS, plugin), un format persisté, un modèle de confiance ou de sécurité, la toolchain ou la livraison ?
3. **Coût du retour arrière** : l'inverser casserait-il des données, des contrats, des garanties de sécurité ou une part importante du code ?

| Ce n'est pas un ADR | Où l'écrire |
|---|---|
| état d'un jalon, preuve de qualification, SHA, mesure datée | `docs/project/history/` ou le suivi d'audit |
| plan, backlog, ordre de travail | `docs/project/roadmap/` ou un changement OpenSpec |
| exigence et scénarios d'un comportement | `openspec/specs/` par un changement OpenSpec |
| étude, comparaison, option sans décision | `docs/project/research/` |
| description d'un mécanisme, mode d'emploi | `docs/developer/` ou `docs/user/` |
| convention locale, nommage, style | `.claude/rules/` ou une règle de linter |
| correctif, fonctionnalité, classe | le commit et la PR |

**Cycle de vie.** Une proposition qui n'est portée par aucun changement OpenSpec ne reste pas indéfiniment au registre : elle est archivée comme rejetée. Un ADR amendé ne coexiste pas avec son amendement : si l'amendement couvre toute la décision, il remplace l'ancien ; s'il est partiel, un **ADR consolidé** réunit la décision en vigueur et remplace les deux. Un ADR retiré part dans [`docs/project/history/adr/`](../../project/history/adr/README.md) avec un bandeau qui dit ce qui le remplace ; il n'est jamais supprimé. Une décision réalisée une fois pour toutes, qui n'impose plus de règle au code, est archivée ; si elle impose encore une règle, l'ADR garde cette règle.

**Contrôle.** Un ADR actif dont la contrainte se vérifie par lecture de fichiers porte une règle Archgate compagnon (`{ID}-{slug}.rules.ts`) qui lit les mêmes sources que le gate Python correspondant ; sinon sa section `Compliance and Enforcement` dit comment la décision est tenue.

## Format

Chaque ADR suit la convention [GEN-0088](GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md) : fichier `{PRÉFIXE}-{NNNN}-{slug}.md`, en-tête YAML en ligne 1 (`id`, `title`, `domain`, `rules`, `files` facultatif), titre `#` égal au `title`, texte en français. Le préfixe est celui du domaine (`ARCH`, `BE`, `DATA`, `GEN`, `SEC`) ; le numéro est unique, archives comprises, et ne change jamais.

Choisir le gabarit le plus court qui explique le choix ; le risque prime sur le nombre de modules :

| Gabarit | Quand | Longueur visée |
|---|---|---|
| [Light](gabarit/adr-light.md) | effet durable circonscrit, retour simple, arbitrage court | 1 page |
| [Standard](gabarit/template.md) | plusieurs modules ou plusieurs options, avec un compromis à expliquer | 2 à 3 pages |
| [Extended](gabarit/adr-extended.md) | migration difficile à inverser, risque majeur, engagement transverse coûteux | 4 à 8 pages |

Archgate lit ce dossier (`.archgate/config.json`, `paths.adrs`) ; une règle Archgate vit à côté de son ADR (`{ID}-{slug}.rules.ts`).

## Index

### Architecture (`ARCH`)

| ADR | Décision | Statut | Date |
|---|---|---|---|
| [ARCH-0008](ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) | Négocier les indexeurs par capacités explicites | acceptée | 2026-07-22 |
| [ARCH-0016](ARCH-0016-stable-cli-contract.md) | Stabiliser la CLI comme surface d’exposition du cœur métier | acceptée | 2026-07-24 |
| [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md) | Exposer MINOS par un serveur MCP local, en STDIO et en lecture seule | acceptée | 2026-07-24 |
| [ARCH-0018](ARCH-0018-versioned-public-java-api.md) | Versionner une API Java publique indépendante des modèles internes | acceptée | 2026-07-24 |
| [ARCH-0020](ARCH-0020-minos-nexus-json-boundary.md) | Intégrer NEXUS par un contrat JSON local versionné | acceptée | 2026-07-24 |
| [ARCH-0027](ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md) | Traiter le plugin IntelliJ comme un client externe du protocole CLI versionné | acceptée | 2026-07-27 |
| [ARCH-0042](ARCH-0042-racine-de-composition.md) | Câbler les adaptateurs dans une racine de composition dédiée, `minos-bootstrap` | acceptée | 2026-09-27 |
| [ARCH-0056](ARCH-0056-ports-de-lecture-des-snapshots.md) | Exposer un port de lecture de snapshot indépendant du store mémoire | acceptée | 2026-10-05 |
| [ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) | Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés | acceptée | 2026-10-05 |
| [ARCH-0058](ARCH-0058-declarer-les-usages-de-modules.md) | Déclarer chaque module utilisé | acceptée | 2026-10-09 |
| [ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) | Cœur agnostique du langage et de l'indexeur, SCIP protocole privilégié | acceptée | 2026-10-23 |
| [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) | Modules, dépendances et propriété des packages | acceptée | 2026-10-23 |
| [ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md) | Choisir explicitement le backend MCP, natif ou Docker, sans repli de Docker vers le natif | acceptée | 2026-10-23 |
| [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) | Publier un graphe de programme honnête sur ses capacités | acceptée | 2026-10-23 |
| [ARCH-0082](ARCH-0082-surface-http-locale-optionnelle-de-consultation.md) | Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule | acceptée | 2026-11-13 |
| [ARCH-0086](ARCH-0086-langue-des-constantes-des-contrats-publics.md) | Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1 | acceptée | 2026-11-17 |
| [ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) | Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition | acceptée | 2026-11-24 |

### Moteur et providers (`BE`)

| ADR | Décision | Statut | Date |
|---|---|---|---|
| [BE-0011](BE-0011-bounded-code-search-context.md) | Borner explicitement la recherche et le contexte de code | acceptée | 2026-07-24 |
| [BE-0014](BE-0014-safe-incremental-indexing.md) | N’utiliser l’indexation incrémentale que sous preuve explicite de capacité | acceptée | 2026-07-24 |
| [BE-0015](BE-0015-conservative-impact-analysis.md) | Traiter l’analyse d’impact comme une estimation potentielle du graphe observé | acceptée | 2026-07-24 |
| [BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) | Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité | acceptée | 2026-07-26 |
| [BE-0029](BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md) | Garder la couche sémantique optionnelle, reconstruisible et distincte des faits structurés | acceptée | 2026-07-27 |
| [BE-0030](BE-0030-java-ast-reference-provider-with-explicit-capability-limits.md) | Livrer un provider Java de référence fondé sur l'AST du JDK, aux limites de capacité explicites | acceptée | 2026-07-28 |
| [BE-0031](BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) | Utiliser un modèle d'embeddings appris et local, et n'ajouter un index vectoriel approché que sur mesure | acceptée | 2026-07-28 |
| [BE-0039](BE-0039-reprise-indexation-apres-interruption.md) | Reprendre une indexation interrompue au lieu de tout réindexer | acceptée | 2026-09-26 |
| [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) | Qualifier les providers SCIP sur preuve et les livrer dans le paquet | acceptée | 2026-10-23 |

### Données et persistance (`DATA`)

| ADR | Décision | Statut | Date |
|---|---|---|---|
| [DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md) | Promouvoir les index fournisseur de manière atomique | acceptée | 2026-07-22 |
| [DATA-0007](DATA-0007-attribuer-identites-projet-workspace-dans-registre-local.md) | Attribuer les identités projet/workspace dans un registre local | acceptée | 2026-07-22 |
| [DATA-0009](DATA-0009-normalized-symbol-identity.md) | Modéliser les identités de symboles sans inventer de canonicité | acceptée | 2026-07-24 |
| [DATA-0010](DATA-0010-normalized-relationship-semantics.md) | Normaliser les relations avec provenance, preuve et confiance explicites | acceptée | 2026-07-24 |
| [DATA-0012](DATA-0012-explainable-related-tests.md) | Conserver les tests liés comme dérivations explicables | acceptée | 2026-07-24 |
| [DATA-0019](DATA-0019-cross-repository-identity-and-git-facts.md) | Résoudre les relations entre dépôts uniquement par identité exacte et séparer les faits Git | acceptée | 2026-07-24 |
| [DATA-0024](DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) | Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire | acceptée | 2026-07-26 |
| [DATA-0034](DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md) | Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact | acceptée | 2026-07-29 |
| [DATA-0085](DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md) | Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire | acceptée | 2026-12-22 |

### Sécurité (`SEC`)

| ADR | Décision | Statut | Date |
|---|---|---|---|
| [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) | Écrire un fichier privé à deux niveaux de confidentialité | acceptée | 2026-10-23 |
| [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) | Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable | acceptée | 2026-10-23 |
| [SEC-0071](SEC-0071-plan-de-controle-d-equipe-embarque.md) | Embarquer le plan de contrôle d'équipe, sur activation explicite et sans service hébergé | acceptée | 2026-10-23 |
| [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) | Bloquer scip-java sous Windows natif et retenir WSL2 pour indexer du Java depuis Windows | acceptée | 2026-10-31 |
| [SEC-0075](SEC-0075-exposer-au-runtime-docker-seulement-les-projets-inscrits.md) | Le runtime Docker n'expose que les projets inscrits | acceptée | 2026-11-01 |
| [SEC-0076](SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) | scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé | acceptée | 2026-10-31 |
| [SEC-0079](SEC-0079-indexation-java-depuis-windows-par-wsl2.md) | Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié | acceptée | 2026-11-08 |
| [SEC-0080](SEC-0080-forcage-nominatif-d-une-dependance-du-verrou-de-scip-java.md) | Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou | acceptée | 2026-11-11 |
| [SEC-0083](SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md) | N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant | acceptée | 2026-12-22 |
| [SEC-0084](SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md) | Tracer un échec interne par une référence et par un journal privé désactivé par défaut | acceptée | 2026-11-15 |

### Gouvernance et socle (`GEN`)

| ADR | Décision | Statut | Date |
|---|---|---|---|
| [GEN-0043](GEN-0043-retrait-des-artefacts-de-jalon.md) | Politique de retrait des scripts et workflows de jalon | acceptée | 2026-09-28 |
| [GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md) | Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur | acceptée | 2026-11-06 |
| [GEN-0088](GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md) | Tenir le registre d'ADR au format Archgate, selon trois gabarits | acceptée | 2026-12-22 |

## Archives

Les ADR remplacés, rejetés ou reclassés et les fiches de mise en œuvre sont dans [`docs/project/history/adr/`](../../project/history/adr/README.md).

## Règle de rédaction

Un ADR dit, au présent :

1. le problème et les contraintes ;
2. les options et le critère qui les départage ;
3. la décision, son périmètre et ce qu'elle interdit ;
4. ses conséquences, ses risques et le coût d'un retour arrière ;
5. les contrôles qui existent réellement.

Un ADR ne raconte pas son chantier. Les livraisons, les nombres de tests, les mesures datées et les états intermédiaires vont dans une fiche [`mise-en-oeuvre/`](../../project/history/adr/README.md#fiches-de-mise-en-œuvre), citée dans `References`. Une mesure ne reste dans l'ADR que si elle justifie le choix.
