# Section 9 — Décisions architecturales

> Index des ADR existants dans `docs/architecture/adr/`. Ne pas reproduire les ADR ici.
> Pour lire un ADR complet, suivre le lien de la colonne « Fichier ».

---

## Index des ADR

| Identifiant | Titre | Statut | Date | Remplace / Complète |
|-------------|-------|--------|------|---------------------|
| [DATA-0006](../adr/DATA-0006-promouvoir-les-index-de-maniere-atomique.md) | Promouvoir les index fournisseur de manière atomique | acceptée | 2026-07-22 | — |
| [DATA-0007](../adr/DATA-0007-attribuer-identites-projet-workspace-dans-registre-local.md) | Attribuer les identités projet/workspace dans un registre local | acceptée | 2026-07-22 | — |
| [ARCH-0008](../adr/ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) | Négocier les indexeurs par capacités explicites | acceptée | 2026-07-22 | — |
| [DATA-0009](../adr/DATA-0009-normalized-symbol-identity.md) | Modéliser les identités de symboles sans inventer de canonicité | acceptée | 2026-07-24 | — |
| [DATA-0010](../adr/DATA-0010-normalized-relationship-semantics.md) | Normaliser les relations avec provenance, preuve et confiance explicites | acceptée | 2026-07-24 | — |
| [BE-0011](../adr/BE-0011-bounded-code-search-context.md) | Borner explicitement la recherche et le contexte de code | acceptée | 2026-07-24 | — |
| [DATA-0012](../adr/DATA-0012-explainable-related-tests.md) | Conserver les tests liés comme dérivations explicables | acceptée | 2026-07-24 | — |
| [BE-0014](../adr/BE-0014-safe-incremental-indexing.md) | N’utiliser l’indexation incrémentale que sous preuve explicite de capacité | acceptée | 2026-07-24 | — |
| [BE-0015](../adr/BE-0015-conservative-impact-analysis.md) | Traiter l’analyse d’impact comme une estimation potentielle du graphe observé | acceptée | 2026-07-24 | — |
| [ARCH-0016](../adr/ARCH-0016-stable-cli-contract.md) | Stabiliser la CLI comme surface d’exposition du cœur métier | acceptée | 2026-07-24 | — |
| [ARCH-0017](../adr/ARCH-0017-mcp-stdio-read-only.md) | Exposer MINOS par un serveur MCP local, en STDIO et en lecture seule | acceptée | 2026-07-24 | — |
| [ARCH-0018](../adr/ARCH-0018-versioned-public-java-api.md) | Versionner une API Java publique indépendante des modèles internes | acceptée | 2026-07-24 | — |
| [DATA-0019](../adr/DATA-0019-cross-repository-identity-and-git-facts.md) | Résoudre les relations entre dépôts uniquement par identité exacte et séparer les faits Git | acceptée | 2026-07-24 | — |
| [ARCH-0020](../adr/ARCH-0020-minos-nexus-json-boundary.md) | Intégrer NEXUS par un contrat JSON local versionné | acceptée | 2026-07-24 | — |
| [DATA-0024](../adr/DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) | Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire | acceptée | 2026-07-26 | — |
| [BE-0026](../adr/BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) | Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité | acceptée | 2026-07-26 | — |
| [ARCH-0027](../adr/ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md) | Traiter le plugin IntelliJ comme un client externe du protocole CLI versionné | acceptée | 2026-07-27 | — |
| [BE-0029](../adr/BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md) | Garder la couche sémantique optionnelle, reconstruisible et distincte des faits structurés | acceptée | 2026-07-27 | — |
| [BE-0030](../adr/BE-0030-java-ast-reference-provider-with-explicit-capability-limits.md) | Livrer un provider Java de référence fondé sur l'AST du JDK, aux limites de capacité explicites | acceptée | 2026-07-28 | — |
| [BE-0031](../adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) | Utiliser un modèle d'embeddings appris et local, et n'ajouter un index vectoriel approché que sur mesure | acceptée | 2026-07-28 | — |
| [DATA-0034](../adr/DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md) | Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact | acceptée | 2026-07-29 | — |
| [BE-0039](../adr/BE-0039-reprise-indexation-apres-interruption.md) | Reprendre une indexation interrompue au lieu de tout réindexer | acceptée | 2026-09-26 | — |
| [ARCH-0042](../adr/ARCH-0042-racine-de-composition.md) | Câbler les adaptateurs dans une racine de composition dédiée, `minos-bootstrap` | acceptée | 2026-09-27 | — |
| [GEN-0043](../adr/GEN-0043-retrait-des-artefacts-de-jalon.md) | Politique de retrait des scripts et workflows de jalon | acceptée | 2026-09-28 | — |
| [ARCH-0056](../adr/ARCH-0056-ports-de-lecture-des-snapshots.md) | Exposer un port de lecture de snapshot indépendant du store mémoire | acceptée | 2026-10-05 | — |
| [ARCH-0057](../adr/ARCH-0057-finaliser-les-frontieres-hexagonales.md) | Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés | acceptée | 2026-10-05 | — |
| [ARCH-0058](../adr/ARCH-0058-declarer-les-usages-de-modules.md) | Déclarer chaque module utilisé | acceptée | 2026-10-09 | — |
| [SEC-0061](../adr/SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) | Écrire un fichier privé à deux niveaux de confidentialité | acceptée | 2026-10-23 | — |
| [ARCH-0064](../adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) | Cœur agnostique du langage et de l'indexeur, SCIP protocole privilégié | acceptée | 2026-10-23 | Remplace ADR-0001, ADR-0002 |
| [BE-0065](../adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) | Qualifier les providers SCIP sur preuve et les livrer dans le paquet | acceptée | 2026-10-23 | Remplace ADR-0032, ADR-0040 |
| [ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) | Modules, dépendances et propriété des packages | acceptée | 2026-10-23 | Remplace ADR-0022, ADR-0044, ADR-0055, ADR-0062 |
| [ARCH-0069](../adr/ARCH-0069-backends-mcp-natif-et-docker.md) | Choisir explicitement le backend MCP, natif ou Docker, sans repli de Docker vers le natif | acceptée | 2026-10-23 | Remplace ADR-0021, ADR-0037 |
| [SEC-0070](../adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) | Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable | acceptée | 2026-10-23 | Remplace ADR-0033, ADR-0036, ADR-0038, ADR-0041 |
| [SEC-0071](../adr/SEC-0071-plan-de-controle-d-equipe-embarque.md) | Embarquer le plan de contrôle d'équipe, sur activation explicite et sans service hébergé | acceptée | 2026-10-23 | Remplace ADR-0035, ADR-0036 |
| [ARCH-0072](../adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) | Publier un graphe de programme honnête sur ses capacités | acceptée | 2026-10-23 | Remplace ADR-0028, ADR-0036 |
| [SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) | Bloquer scip-java sous Windows natif et retenir WSL2 pour indexer du Java depuis Windows | acceptée | 2026-10-31 | Remplace ADR-0060 ; complété par SEC-0079 |
| [SEC-0075](../adr/SEC-0075-exposer-au-runtime-docker-seulement-les-projets-inscrits.md) | Le runtime Docker n'expose que les projets inscrits | acceptée | 2026-11-01 | — |
| [SEC-0076](../adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) | scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé | acceptée | 2026-10-31 | Complète SEC-0074 |
| [GEN-0077](../adr/GEN-0077-socle-d-execution-java-21-et-maven.md) | Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur | acceptée | 2026-11-06 | Remplace GEN-0067 |
| [SEC-0079](../adr/SEC-0079-indexation-java-depuis-windows-par-wsl2.md) | Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié | acceptée | 2026-11-08 | Complète SEC-0074 |
| [SEC-0080](../adr/SEC-0080-forcage-nominatif-d-une-dependance-du-verrou-de-scip-java.md) | Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou | acceptée | 2026-11-11 | Complète BE-0065 |
| [ARCH-0082](../adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md) | Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule | acceptée | 2026-11-13 | — |
| [SEC-0083](../adr/SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md) | N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant | acceptée | 2026-12-22 | Complète la décision du 2026-10-13 sur les filtres de l'analyse locale |
| [SEC-0084](../adr/SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md) | Tracer un échec interne par une référence et par un journal privé désactivé par défaut | acceptée | 2026-11-15 | — |
| [DATA-0085](../adr/DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md) | Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire | acceptée | 2026-12-22 | Remplace DATA-0081 |
| [ARCH-0086](../adr/ARCH-0086-langue-des-constantes-des-contrats-publics.md) | Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1 | acceptée | 2026-11-17 | — |
| [ARCH-0087](../adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) | Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition | acceptée | 2026-11-24 | — |
| [GEN-0088](../adr/GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md) | Tenir le registre d'ADR au format Archgate, selon trois gabarits | acceptée | 2026-12-22 | Remplace GEN-0073 |

## ADR archivés

Les ADR remplacés, rejetés ou reclassés, avec leur sort, sont listés dans [`docs/project/history/adr/`](../../project/history/adr/README.md).
