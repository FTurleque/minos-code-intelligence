## 1. Contrôles purs

- [ ] 1.1 Rouge : `scripts/ci/test_docker_explorer_checks.py`, à partir d'une description `docker inspect` conforme, un cas par écart des trois exigences (port sur `0.0.0.0`, `::` ou vide ; second port ; données ou racine inscriptibles ; capacités ; privilèges ; pilote, taille ou nombre de fichiers du journal ; port PostgreSQL ; liste vide ; base sans document, nombre différent du total de l'explorateur, compte absent, index sémantique local présent ; statut HTTP inattendu ; jeton ou mot de passe dans une preuve). Chaque cas vérifie le motif, et le cas conforme réussit. Vérifier : le test échoue faute de module
- [ ] 1.2 Correction : `scripts/ci/docker_explorer_checks.py`, bibliothèque standard seule ; un champ absent de la description est un échec, pas une conformité. Câbler le test dans le job des invariants. Vérifier : 1.1 passe sous Windows et Linux, `python scripts/quality/check-ci-wiring.py` passe. Mutations à tuer : chaque contrôle retiré à son tour ; champ absent accepté

## 2. Qualification

- [ ] 2.1 AUD-SEC-02 — Rouge : dans `M29DockerReleaseCiGateContractTest`, exiger l'appel de `qualify-docker-explorer.sh` après la construction de l'image de requête et avant l'écriture de `qualification.json`, l'emploi de `docker/compose-mcp.connected.yaml` et du profil `explorer`, et l'absence de `docker run` pour ce service. Vérifier : `./mvnw -B -ntp -pl minos-app -am test "-Dtest=M29Docker*" "-Dsurefire.failIfNoSpecifiedTests=false"` échoue
- [ ] 2.2 AUD-SEC-02 — Correction : `scripts/ci/qualify-docker-explorer.sh` et son appel, selon les six étapes du design, `config/minos.properties` et rafale compris. Vérifier : 2.1 passe ; le script est exécuté sur un hôte Linux avec Docker ; après un `SIGINT`, puis un `SIGTERM`, envoyés en cours d'exécution, aucun conteneur, volume, réseau ni dossier de l'exécution ne reste
- [ ] 2.3 Précharger l'image PostgreSQL épinglée dans le pas connecté de `docker-release-validation.yml`, sans la nommer une seconde fois : elle est lue dans le fichier Compose. Vérifier : `python scripts/quality/check-workflow-pins.py` et `python scripts/quality/check-image-pins.py` passent, et leurs auto-tests aussi
- [ ] 2.4 Preuve : workflow exécuté sur la tête de la PR. Vérifier : `explorer` vaut `PASS`, l'artefact ne contient ni jeton ni mot de passe, la durée ajoutée est écrite dans le design. Prouver deux échecs, sur une branche jetable ou en local : index vide, puis `config/minos.properties` sans `minos.storage.backend`

## 3. Relevé manuel

- [ ] 3.1 **(manuelle)** Docker Desktop pour Windows, installation réelle avec PostgreSQL géré : démarrer le profil `explorer`, ouvrir la page, relever liste, détail, recherche, carte et `LogConfig`. Vérifier : relevé écrit dans ce changement, sans jeton ni nom de projet privé ; à défaut, « non qualifié sous Docker Desktop » reste écrit

## 4. Clôture

- [ ] 4.1 Mettre à jour les documents listés au design, vues reportées au dossier. Vérifier : `python scripts/docs/check-capability-dossiers.py` ; `docs/user/docker-runtime.md` ne dit « qualifié » que pour ce que 2.4 et 3.1 ont montré
- [ ] 4.2 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque test cité a été exécuté ; l'exécution du workflow est citée par son numéro
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier et `openspec validate --all --strict`. Vérifier : tout passe
- [ ] 4.4 Relecture par l'agent `minos-security-reviewer`. Vérifier : chaque remarque est corrigée ou motivée dans le design
- [ ] 4.5 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste

## Workflow follow-up

- La tâche 3.1 attend le propriétaire ; le reste peut être fusionné avant elle.
- Archiver par `openspec archive qualifier-le-service-docker-de-l-explorateur -y`, puis vérifier la section `## Documentation liée` de la spec.
