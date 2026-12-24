# Design

**Profil :** court. Aucun comportement exécutable ne change : le changement porte sur des dossiers, leur index et le
texte d'exigences.

## Contexte

Motivation et périmètre : voir `proposal.md`. Les diagrammes sont durables, ils sont donc dessinés directement dans les
dossiers de capacité et non recopiés ici.

## Décisions

### D1 — Une exigence n'est corrigée que si une source la contredit

[Décision] Une exigence est modifiée lorsqu'un ADR accepté, une autre exigence en vigueur ou la configuration et les
tests du dépôt montrent qu'elle est périmée. Un désaccord entre code et spec sans source qui tranche est soumis au
propriétaire : réécrire la spec pour suivre le code effacerait un défaut possible.

### D2 — Aucun décompte écrit en dur quand il peut être lu

[Décision] Le nombre de tests d'une classe et la version du schéma PostgreSQL sont remplacés par une formule stable. Les
décomptes du cliquet A11 restent chiffrés : les faire baisser est l'objet de l'exigence.

### D3 — La négociation est spécifiée telle qu'elle est testée

[Proposition] L'exigence ajoutée reprend l'ordre et les motifs que `IndexerRegistryTest` et
`ProjectIndexingUseCaseTest` vérifient déjà. À confirmer par le propriétaire à la relecture.

### D4 — Tableau de couverture relu, pas contrôlé

[Décision] Le tableau des dix vues ouvre `## Vues`. `check-capability-dossiers.py` ne le lit pas : dire si une vue est
utile est une question de sens, que la revue juge.

## Désaccords tranchés par le propriétaire

[Décision] du 2026-12-23. Les onze désaccords entre code et spec sans source écrite ont été soumis au propriétaire.

| Exigence | Désaccord | Décision |
|---|---|---|
| `installeur-windows` › La désinstallation retire le bloc Codex borné par les marqueurs MINOS | Un bloc modifié par l'utilisateur est conservé avec un avertissement | Spec précisée |
| `installeur-windows` › Un échec de retrait Docker est journalisé et annoncé | Docker absent n'est pas annoncé si l'installation n'utilisait pas Docker | Spec précisée |
| `analyse-git` › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | La configuration du dépôt est chargée avant le contrôle | Spec précisée |
| `socle-d-execution` › Le runtime Node livré est maintenu et de même majeur sur chaque plateforme | La qualification de l'image importe un artefact sans lancer de provider Node | Spec précisée |
| `chaine-de-livraison` › Chaque artefact publié d'une release a une provenance attestée | Les fichiers `.sha256` ne sont pas attestés | Spec précisée |
| `audit-qualite-code` › SpotBugs produit des rapports exploitables et un contrôle bloquant explicite | Le mode bloquant compare à une base figée | Spec précisée |
| `controle-tenant-heberge` › Les refus chaînés sont bornés en octets | La borne appliquée est un quart de la limite et un débit par membre | La règle du code fait foi, spec précisée |
| `persistance-snapshots` › Un pointeur actif illisible fait échouer l'ouverture de façon explicite | Le message ne nomme pas le fichier | Code à corriger, changement distinct |
| `persistance-snapshots` › Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte | Le message ne nomme pas l'étape | Code à corriger, changement distinct |
| `controle-tenant-heberge` › Une chaîne d'audit stockée altérée est refusée à la lecture | Le message ne nomme pas une chaîne altérée | Code à corriger, changement distinct |
| `recherche-semantique` › Une synchronisation sans changement n'écrit rien | La version des documents n'est ni stockée ni comparée | Code à corriger, changement distinct |

Le changement distinct est `nommer-les-refus-et-versionner-les-documents-semantiques`.

## Vérification

| Contrôle | Commande |
|---|---|
| Spécifications | `openspec validate --all --strict` |
| Dossiers | `python scripts/docs/check-capability-dossiers.py` |
| Documentation | `python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check` |
| Gates | `python .claude/scripts/run_gates.py --fast` |
| Syntaxe Mermaid | analyse des 161 diagrammes des dossiers par la bibliothèque `mermaid`, hors dépôt |
| Noms de code des diagrammes | recherche de chaque identifiant dans les sources suivies par Git |

Non mesuré : rendu visuel de chaque diagramme, exécution des tests Java cités, relecture une à une des preuves
antérieures à ce changement.

## Traçabilité

| Exigence | Source qui tranche |
|---|---|
| `frontieres-de-modules` › Les types du moteur nommés par une surface le sont par liste fermée | `scripts/architecture/module-boundaries.json` |
| `frontieres-de-modules` › Les familles de l'indexation ne sont plus nommées par les surfaces | sortie de `check-module-boundaries.py` |
| `frontieres-de-modules` › Le contrôle hébergé est consommé par une façade applicative | garde exécuté sur une copie du dépôt |
| `frontieres-de-modules` › L'activité Git est consommée par une requête applicative | garde exécuté sur une copie du dépôt |
| `audit-qualite-code` › PIT ne mute qu'un périmètre déclaré et ajustable sans modifier de POM | `pom.xml:396`, `docs/developer/quality/code-audit.md:40` |
| `persistance-snapshots` › L'état d'indexation conserve l'offre de reprise quel que soit le backend | `persistance-snapshots` › Une migration rejouée laisse le schéma à la version courante |
| `stockage-prive-et-secrets` › Une lecture du registre des projets n'écrit rien | module `minos-storage` du reactor |
| `stockage-prive-et-secrets` › La lecture par canal et la publication de répertoire échouent fermées | `ConfinedFileOpenerChannelTest`, `DurableAtomicFileMoveDirectoryTest` |
| `stockage-prive-et-secrets` › La liste de tolérance des écritures brutes ne fait que se resserrer | clause relative à un changement archivé, invérifiable |
| `controle-tenant-heberge` › La lecture de l'audit et du plan de rétention exige la permission du rôle | SEC-0071 |
| `surfaces-publiques` › Tout échec d'ouverture de l'API Java est une erreur publique classée et redactée | `minos-api/src/test/java/com/minos/api/OpenFailureTranslationTest.java:58` |
| `client-intellij` › Le lanceur par défaut documenté existe dans une installation standard | `scripts/docs/check-current-docs.py:335` |
| `installation-des-providers` › scip-java sous Windows n'est pas déclaré prêt sans exécution qualifiée sous le bac à sable | `installation-des-providers` › Sous Linux, scip-java n'est prêt que s'il peut construire hors ligne |
| `confinement-code-non-fiable` › Un test propre à une plateforme est compté comme sauté sur l'autre | cinq tests dans `LinuxBubblewrapWorkerSandboxBackendTest` |
| `distribution-docker` › Une racine unique migre vers un montage par projet inscrit | `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée |
| `journalisation` › Le journal privé reçoit la pile d'un échec interne sans chemin absolu ni secret | SEC-0084 |
| `journalisation` › Le journal privé est borné en nombre d'entrées et en profondeur | SEC-0084, `InternalFailureJournalTest` |
| `decouverte-et-negociation` › La négociation retient un provider qualifié pour chaque langage ou refuse l'indexation | `IndexerRegistryTest`, `ProjectIndexingUseCaseTest` |
| `audit-qualite-code` › SpotBugs produit des rapports exploitables et un contrôle bloquant explicite | décision du propriétaire, `scripts/quality/audit-report-summary.py:127` |
| `controle-tenant-heberge` › Les refus chaînés sont bornés en octets | décision du propriétaire, `minos-engine/src/main/java/com/minos/hosted/HostedAuthorizationService.java:167` |
| `installeur-windows` › La désinstallation retire le bloc Codex borné par les marqueurs MINOS | décision du propriétaire, `scripts/install/configure-codex-mcp.ps1:253` |
| `installeur-windows` › Un échec de retrait Docker est journalisé et annoncé | décision du propriétaire, `packaging/windows/minos-installer.iss.template:1634` |
| `analyse-git` › Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | décision du propriétaire, `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:101` |
| `socle-d-execution` › Le runtime Node livré est maintenu et de même majeur sur chaque plateforme | décision du propriétaire, `scripts/ci/qualify-docker-release.sh:303` |
| `chaine-de-livraison` › Chaque artefact publié d'une release a une provenance attestée | décision du propriétaire, `.github/workflows/release-windows.yml:285` |
