# ADR archivés et fiches de mise en œuvre

Historique des décisions d'architecture. Les décisions en vigueur sont dans le [registre](../../../architecture/adr/README.md), selon la convention [GEN-0088](../../../architecture/adr/GEN-0088-tenir-le-registre-d-adr-selon-trois-gabarits.md).

Un ADR archivé garde le texte de son époque : seuls ses liens et son bandeau d'archive changent. Son numéro n'est jamais réutilisé. Une fiche de mise en œuvre reçoit des ajouts datés tant que son ADR est en vigueur ; son texte existant n'est pas réécrit. Archgate ne lit aucun de ces documents.

## ADR archivés

| ADR | Décision | Sort |
|---|---|---|
| [0001](0001-language-and-indexer-agnostic-core.md) | Conserver un cœur MINOS agnostique du langage et de l'indexeur | remplacé par ARCH-0064 |
| [0002](0002-scip-preferred-interoperability-protocol.md) | Utiliser SCIP comme protocole d'interopérabilité sémantique privilégié | remplacé par ARCH-0064 |
| [0003](0003-glean-behind-code-knowledge-store.md) | Isoler le backend de connaissance et traiter Glean comme backend avancé optionnel | remplacé par DATA-0066 |
| [0004](0004-stack-java-maven-core-sans-framework.md) | Implémenter le cœur MINOS en Java 25 avec Maven, sans framework serveur | remplacé par GEN-0067 |
| [0005](0005-aligner-java-24-environnement-developpement.md) | Aligner MINOS sur Java 24 avec l'environnement de développement | remplacé par GEN-0067 |
| [0013](0013-factual-architecture-intelligence.md) | Séparer les faits d’architecture de leur interprétation | reclassé : exigence de sortie de l'analyse d'architecture, tenue par la capacité OpenSpec `program-graph-et-architecture`, pas une décision d'architecture |
| [0021](0021-native-runtime-autonomous-indexing.md) | Utiliser un runtime MINOS natif pour l'indexation autonome | remplacé par ARCH-0069 |
| [0022](0022-maven-reactor-and-module-boundaries.md) | Imposer les frontières MINOS par un reactor Maven progressif | remplacé par ARCH-0068 |
| [0023](0023-decomposed-local-snapshot-persistence.md) | Décomposer la persistance locale des snapshots sans changer le format disque | remplacé par DATA-0066 |
| [0025](0025-measurement-gated-storage-backend-evolution.md) | Gouverner l’évolution du backend par des mesures reproductibles | remplacé par DATA-0066 |
| [0028](0028-capability-honest-program-graph-and-bounded-advanced-analysis.md) | Capability-honest program graph and bounded advanced analysis | remplacé par ARCH-0072 |
| [0032](0032-evidence-gated-polyglot-scip-providers.md) | Evidence-gated polyglot SCIP providers | remplacé par BE-0065 |
| [0033](0033-immutable-remote-revisions-and-verified-worker-artifacts.md) | Immutable remote revisions and verified worker artifacts | remplacé par SEC-0070 |
| [0035](0035-opt-in-tenant-control-plane-with-external-keys.md) | Opt-in tenant control plane with external keys | remplacé par SEC-0071 |
| [0036](0036-fail-closed-production-boundaries-and-measured-program-graph.md) | Fail-closed production boundaries and measured ProgramGraph convergence | remplacé par SEC-0070, SEC-0071, ARCH-0072 (§ 3, § 4, § 1-2) |
| [0037](0037-first-class-native-and-docker-runtime-backends.md) | Traiter native et Docker comme backends MCP explicites et fail-closed | remplacé par ARCH-0069 |
| [0038](0038-aggregate-worker-resource-containment.md) | Confiner les ressources des workers non fiables de manière agrégée et fail-closed | remplacé par SEC-0070 |
| [0040](0040-distribution-auto-portante-indexeurs-embarques.md) | Livrer les indexeurs dans le paquet, pas après l'installation | remplacé par BE-0065 |
| [0041](0041-indexation-distante-de-code-non-fiable.md) | Indexation distante de code non fiable : quota d'écriture OS ou fermeture assumée | remplacé par SEC-0070 |
| [0044](0044-un-package-un-module.md) | Un package, un module | remplacé par ARCH-0068 |
| [0045](0045-constructeur-unique-et-point-d-entree-nomme.md) | Constructeur unique et point d'entrée nommé ; racine de composition regroupée par domaine | reclassé : convention de code tenue par `.claude/rules/java-production.md` (constructeur unique, point d'entrée nommé) ; la refonte de la racine de composition est réalisée |
| [0046](0046-format-de-snapshot-v3-chaines-utf8.md) | Format de snapshot V3 : chaînes UTF-8, lecture de tous les formats antérieurs | remplacé par DATA-0066 |
| [0047](0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md) | Snapshot en mémoire : dédoublonnage des chaînes, table de chaînes, pagination ou mappage | remplacé par DATA-0066 |
| [0048](0048-evaluation-comparative-reproductible.md) | Évaluer les changements sur un protocole commun | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0049](0049-retrieval-hybride-explicable.md) | Faire évoluer le classement hybride par profils mesurés | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0050](0050-unites-recherche-contexte-budgete.md) | Assembler un contexte cohérent, compact et traçable | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0051](0051-embeddings-cpu-optionnels.md) | Évaluer un provider d'embeddings CPU léger et local | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0052](0052-fraicheur-hors-mcp.md) | Actualiser les index hors du chemin MCP en lecture seule | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0053](0053-mcp-profils-progressifs.md) | Réduire le coût de découverte MCP avec des profils explicites | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0054](0054-bridge-intellij-symbolique-optionnel.md) | Étudier un bridge IntelliJ de lecture symbolique | rejeté (proposition sans mise en œuvre ni changement OpenSpec) ; l'étude reste dans `docs/project/research/minos-evolution-2026-10/` |
| [0055](0055-unifier-les-adaptateurs-de-stockage.md) | Réunir les adaptateurs dans minos-storage | remplacé par ARCH-0068 |
| [0059](0059-migrer-le-socle-vers-java-25-lts.md) | Migrer le socle MINOS vers Java 25 LTS et garder la baseline par un gate | remplacé par GEN-0067 |
| [0060](0060-scip-java-windows-natif-bloque-indexation-java-par-docker.md) | scip-java sous Windows : non prêt en natif, indexation Java par le runtime Docker | remplacé par SEC-0074 (le runtime Docker ne lance aucun provider) |
| [0062](0062-confirmer-l-adr-0044-et-geler-les-racines-de-packages.md) | Confirmer les emplacements de l'ADR 0044 et ne créer de package que sous les racines de son module | remplacé par ARCH-0068 |
| [0063](0063-ecrire-les-adr-au-format-archgate-dans-le-registre-arc42.md) | Écrire les ADR au format Archgate dans le registre arc42 | remplacé par GEN-0073 |
| [DATA-0066](DATA-0066-port-de-connaissance-et-persistance-des-snapshots.md) | Port de connaissance et persistance des snapshots : format V3, compatibilité, dédoublonnage | remplacé par DATA-0078 |
| [GEN-0067](GEN-0067-socle-d-execution-java-25-et-maven.md) | Socle d'exécution : Java 25, Maven par le wrapper, sans framework serveur | remplacé par GEN-0077 |
| [GEN-0073](GEN-0073-tenir-le-registre-d-adr-au-format-archgate.md) | Tenir le registre d'ADR au format Archgate, à l'emplacement arc42 | remplacé par GEN-0088 |
| [DATA-0078](DATA-0078-port-de-connaissance-et-persistance-des-snapshots-plafonds-de-taille.md) | Port de connaissance et persistance des snapshots : format V3, plafonds de taille, compatibilité, dédoublonnage | remplacé par DATA-0081 |
| [DATA-0081](DATA-0081-port-de-connaissance-et-persistance-des-snapshots-budget-memoire-des-vues.md) | Port de connaissance et persistance des snapshots : format V3, plafonds de taille, budget de mémoire des vues, compatibilité, dédoublonnage | remplacé par DATA-0085 |
| [DATA-0085](DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md) | Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire | remplacé par DATA-0090 |
| [ARCH-0008](ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) | Négocier les indexeurs par capacités explicites | remplacé par ARCH-0064 (points 9 à 13) |
| [ARCH-0018](ARCH-0018-versioned-public-java-api.md) | Versionner une API Java publique indépendante des modèles internes | remplacé par ARCH-0016 (points 4 à 6) |
| [ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) | Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés | remplacé par ARCH-0042 (points 8 à 14) |
| [ARCH-0058](ARCH-0058-declarer-les-usages-de-modules.md) | Déclarer chaque module utilisé | remplacé par ARCH-0068 (§ 6) |
| [ARCH-0086](ARCH-0086-langue-des-constantes-des-contrats-publics.md) | Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1 | remplacé par ARCH-0016 (points 10 à 13) |
| [ARCH-0087](ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) | Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition | remplacé par ARCH-0042 (points 15 à 21) |
| [BE-0011](BE-0011-bounded-code-search-context.md) | Borner explicitement la recherche et le contexte de code | remplacé par ARCH-0016 (points 7 à 9) |
| [BE-0014](BE-0014-safe-incremental-indexing.md) | N’utiliser l’indexation incrémentale que sous preuve explicite de capacité | remplacé par ARCH-0064 (point 16) |
| [BE-0015](BE-0015-conservative-impact-analysis.md) | Traiter l’analyse d’impact comme une estimation potentielle du graphe observé | remplacé par DATA-0010 (point 4) |
| [BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) | Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité | remplacé par ARCH-0064 (points 3, 4, 9, 14 et 15) |
| [BE-0029](BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md) | Garder la couche sémantique optionnelle, reconstruisible et distincte des faits structurés | remplacé par BE-0031 (points 3, 5 et 10 à 18) |
| [BE-0031](BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) | Garder la recherche sémantique optionnelle, locale et heuristique, et n'ajouter un index approché que sur mesure | remplacé par BE-0089 |
| [BE-0030](BE-0030-java-ast-reference-provider-with-explicit-capability-limits.md) | Livrer un provider Java de référence fondé sur l'AST du JDK, aux limites de capacité explicites | remplacé par ARCH-0072 (§ 5) |
| [DATA-0009](DATA-0009-normalized-symbol-identity.md) | Modéliser les identités de symboles sans inventer de canonicité | remplacé par DATA-0010 (point 1) |
| [DATA-0012](DATA-0012-explainable-related-tests.md) | Conserver les tests liés comme dérivations explicables | remplacé par DATA-0010 (point 3) |
| [DATA-0024](DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) | Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire | remplacé par ARCH-0056 (points 5 et 8 à 11) |
| [GEN-0043](GEN-0043-retrait-des-artefacts-de-jalon.md) | Politique de retrait des scripts et workflows de jalon | reclassé : règle de maintenance des scripts, dans [`docs/developer/milestone-artifacts.md`](../../../developer/milestone-artifacts.md) |
| [SEC-0079](SEC-0079-indexation-java-depuis-windows-par-wsl2.md) | Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié | remplacé par SEC-0074 (points 5 à 13) |
| [SEC-0080](SEC-0080-forcage-nominatif-d-une-dependance-du-verrou-de-scip-java.md) | Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou | remplacé par BE-0065 (points 17 à 23) |

## Fiches de mise en œuvre

`mise-en-oeuvre/{ID}.md` rassemble ce que l'ADR ne raconte pas : livraisons, mesures datées, preuves de qualification, arbitrages de chantier. Le texte est repris tel quel de l'ADR au 2026-12-22. Une fiche garde le numéro de l'ADR dont elle vient, même quand un autre ADR a absorbé celui-ci : la colonne « Sort » ci-dessus dit lequel.

| Fiche | Décision |
|---|---|
| [ARCH-0008](mise-en-oeuvre/ARCH-0008.md) | Négocier les indexeurs par capacités explicites |
| [ARCH-0042](mise-en-oeuvre/ARCH-0042.md) | Câbler les adaptateurs dans une racine de composition dédiée, `minos-bootstrap` |
| [ARCH-0056](mise-en-oeuvre/ARCH-0056.md) | Exposer un port de lecture de snapshot indépendant du store mémoire |
| [ARCH-0057](mise-en-oeuvre/ARCH-0057.md) | Tenir les frontières hexagonales du monolithe par des cas d'usage partagés et des ports injectés |
| [ARCH-0058](mise-en-oeuvre/ARCH-0058.md) | Déclarer chaque module utilisé |
| [ARCH-0064](mise-en-oeuvre/ARCH-0064.md) | Cœur agnostique du langage et de l'indexeur, SCIP protocole privilégié |
| [ARCH-0068](mise-en-oeuvre/ARCH-0068.md) | Modules, dépendances et propriété des packages |
| [ARCH-0082](mise-en-oeuvre/ARCH-0082.md) | Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule |
| [ARCH-0086](mise-en-oeuvre/ARCH-0086.md) | Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1 |
| [ARCH-0087](mise-en-oeuvre/ARCH-0087.md) | Adaptateurs embarqués par l'application et façade réduite : câblage par la racine de composition |
| [BE-0026](mise-en-oeuvre/BE-0026.md) | Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité |
| [BE-0031](mise-en-oeuvre/BE-0031.md) | Utiliser un modèle d'embeddings appris et local, et n'ajouter un index vectoriel approché que sur mesure |
| [BE-0039](mise-en-oeuvre/BE-0039.md) | Reprendre une indexation interrompue au lieu de tout réindexer |
| [BE-0065](mise-en-oeuvre/BE-0065.md) | Qualifier les providers SCIP sur preuve et les livrer dans le paquet |
| [DATA-0006](mise-en-oeuvre/DATA-0006.md) | Promouvoir les index fournisseur de manière atomique |
| [DATA-0007](mise-en-oeuvre/DATA-0007.md) | Attribuer les identités projet/workspace dans un registre local |
| [DATA-0024](mise-en-oeuvre/DATA-0024.md) | Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire |
| [DATA-0034](mise-en-oeuvre/DATA-0034.md) | Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact |
| [DATA-0085](mise-en-oeuvre/DATA-0085.md) | Garder lisible tout snapshot publié, derrière le port de connaissance, et borner sa taille et sa mémoire |
| [GEN-0043](mise-en-oeuvre/GEN-0043.md) | Politique de retrait des scripts et workflows de jalon |
| [GEN-0077](mise-en-oeuvre/GEN-0077.md) | Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur |
| [SEC-0061](mise-en-oeuvre/SEC-0061.md) | Écrire un fichier privé à deux niveaux de confidentialité |
| [SEC-0070](mise-en-oeuvre/SEC-0070.md) | Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable |
| [SEC-0074](mise-en-oeuvre/SEC-0074.md) | Bloquer scip-java sous Windows natif et retenir WSL2 pour indexer du Java depuis Windows |
| [SEC-0076](mise-en-oeuvre/SEC-0076.md) | scip-java sous Linux : dépôt Maven désigné en lecture seule, Maven hors ligne, réseau fermé |
| [SEC-0079](mise-en-oeuvre/SEC-0079.md) | Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié |
| [SEC-0080](mise-en-oeuvre/SEC-0080.md) | Corriger un avis de sécurité transitif de scip-java par un forçage nominatif dans son verrou |
| [SEC-0083](mise-en-oeuvre/SEC-0083.md) | N'exécuter aucun filtre Git à la matérialisation d'un dépôt distant |
| [SEC-0084](mise-en-oeuvre/SEC-0084.md) | Tracer un échec interne par une référence et par un journal privé désactivé par défaut |
