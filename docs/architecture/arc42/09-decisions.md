# Section 9 — Décisions architecturales

> Index des ADR existants dans `docs/architecture/adr/`. Ne pas reproduire les ADR ici.
> Pour lire un ADR complet, suivre le lien de la colonne « Fichier ».

---

## Index des ADR

| Identifiant | Titre | Statut | Date | Remplace / Complète |
|-------------|-------|--------|------|---------------------|
| [DATA-0006](../adr/DATA-0006-promouvoir-les-index-de-maniere-atomique.md) | Promouvoir les index fournisseur de manière atomique | acceptée | 2026-07-22 | — |
| [DATA-0007](../adr/DATA-0007-attribuer-identites-projet-workspace-dans-registre-local.md) | Attribuer les identités projet/workspace dans un registre local | acceptée | 2026-07-22 | — |
| [DATA-0010](../adr/DATA-0010-normalized-relationship-semantics.md) | Ne jamais présenter une déduction comme un fait : symboles, relations, tests liés et impact | acceptée | 2026-07-24 | Remplace DATA-0009, DATA-0012, BE-0015 |
| [ARCH-0016](../adr/ARCH-0016-stable-cli-contract.md) | Tenir des contrats publics stables : CLI, API Java, constantes et réponses bornées | acceptée | 2026-07-24 | Remplace ARCH-0018, BE-0011, ARCH-0086 |
| [ARCH-0017](../adr/ARCH-0017-mcp-stdio-read-only.md) | Exposer MINOS par un serveur MCP local, en STDIO et en lecture seule | acceptée | 2026-07-24 | — |
| [DATA-0019](../adr/DATA-0019-cross-repository-identity-and-git-facts.md) | Résoudre les relations entre dépôts uniquement par identité exacte et séparer les faits Git | acceptée | 2026-07-24 | — |
| [ARCH-0020](../adr/ARCH-0020-minos-nexus-json-boundary.md) | Intégrer NEXUS par un contrat JSON local versionné | acceptée | 2026-07-24 | — |
| [ARCH-0027](../adr/ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md) | Traiter le plugin IntelliJ comme un client externe du protocole CLI versionné | acceptée | 2026-07-27 | — |
| [DATA-0034](../adr/DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md) | Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact | acceptée | 2026-07-29 | — |
| [BE-0039](../adr/BE-0039-reprise-indexation-apres-interruption.md) | Reprendre une indexation interrompue au lieu de tout réindexer | acceptée | 2026-09-26 | — |
| [ARCH-0042](../adr/ARCH-0042-racine-de-composition.md) | Composer l'application dans `minos-bootstrap` et n'exposer aux surfaces que des cas d'usage | acceptée | 2026-09-27 | Remplace ARCH-0057, ARCH-0087 |
| [ARCH-0056](../adr/ARCH-0056-ports-de-lecture-des-snapshots.md) | Lire le snapshot actif par une vue neutre, mise en cache et reconstructible | acceptée | 2026-10-05 | Remplace DATA-0024 |
| [SEC-0061](../adr/SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) | Écrire un fichier privé à deux niveaux de confidentialité | acceptée | 2026-10-23 | — |
| [ARCH-0064](../adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) | Cœur agnostique du langage, indexeurs branchés et négociés par capacités, SCIP protocole privilégié | acceptée | 2026-10-23 | Remplace ADR-0001, ADR-0002, ARCH-0008, BE-0014, BE-0026 |
| [BE-0065](../adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) | Qualifier les providers SCIP sur preuve et les livrer dans le paquet | acceptée | 2026-10-23 | Remplace ADR-0032, ADR-0040, SEC-0080 |
| [ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) | Modules, dépendances déclarées et propriété des packages | acceptée | 2026-10-23 | Remplace ADR-0022, ADR-0044, ADR-0055, ADR-0062, ARCH-0058 |
| [ARCH-0069](../adr/ARCH-0069-backends-mcp-natif-et-docker.md) | Choisir explicitement le backend MCP, natif ou Docker, sans repli de Docker vers le natif | acceptée | 2026-10-23 | Remplace ADR-0021, ADR-0037 |
| [SEC-0070](../adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) | Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable | acceptée | 2026-10-23 | Remplace ADR-0033, ADR-0036, ADR-0038, ADR-0041 |
| [SEC-0071](../adr/SEC-0071-plan-de-controle-d-equipe-embarque.md) | Embarquer le plan de contrôle d'équipe, sur activation explicite et sans service hébergé | acceptée | 2026-10-23 | Remplace ADR-0035, ADR-0036 |
| [ARCH-0072](../adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) | Publier un graphe de programme honnête sur ses capacités, avec un provider Java de référence | acceptée | 2026-10-23 | Remplace ADR-0028, ADR-0036, BE-0030 |
| [SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) | Bloquer scip-java sous Windows natif et indexer du Java depuis Windows par WSL2 | acceptée | 2026-10-31 | Remplace ADR-0060, SEC-0079 |
| [SEC-0075](../adr/SEC-0075-exposer-au-runtime-docker-seulement-les-projets-inscrits.md) | Le runtime Docker n'expose que les projets inscrits | acceptée | 2026-11-01 | — |
| [SEC-0076](../adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) | scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé | acceptée | 2026-10-31 | Complète SEC-0074 |
| [GEN-0077](../adr/GEN-0077-socle-d-execution-java-21-et-maven.md) | Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur | acceptée | 2026-11-06 | Remplace GEN-0067 |
| [ARCH-0082](../adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md) | Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule | acceptée | 2026-11-13 | — |
| [SEC-0083](../adr/SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md) | N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant | acceptée | 2026-12-22 | Complète la décision du 2026-10-13 sur les filtres de l'analyse locale |
| [SEC-0084](../adr/SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md) | Tracer un échec interne par une référence et par un journal privé désactivé par défaut | acceptée | 2026-11-15 | — |
| [DATA-0090](../adr/DATA-0090-port-de-connaissance-et-persistance-des-snapshots-etendue-des-declarations.md) | Garder lisible tout snapshot publié, y persister l'étendue des déclarations, et borner sa taille et sa mémoire | acceptée | 2026-12-25 | Remplace DATA-0085 |
| [GEN-0088](../adr/GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md) | Tenir le registre d'ADR au format Archgate, selon trois gabarits | acceptée | 2026-12-22 | Remplace GEN-0073 |
| [BE-0089](../adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md) | Garder la recherche sémantique optionnelle, locale et heuristique, et n'ajouter un index approché que sur mesure | acceptée | 2026-12-24 | Remplace BE-0031 |

## ADR archivés

Les ADR remplacés, rejetés ou reclassés, avec leur sort, sont listés dans [`docs/project/history/adr/`](../../project/history/adr/README.md).
