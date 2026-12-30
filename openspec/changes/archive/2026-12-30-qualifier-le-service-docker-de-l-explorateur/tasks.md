## 1. Contrôles purs

- [x] 1.1 Rouge : `scripts/ci/test_docker_explorer_checks.py`, à partir d'une description `docker inspect` conforme, un cas par écart des trois exigences (port sur `0.0.0.0`, `::` ou vide ; second port ; données ou racine inscriptibles ; capacités ; privilèges ; pilote, taille ou nombre de fichiers du journal ; port PostgreSQL ; liste vide ; base sans document, nombre différent du total de l'explorateur, compte absent, index sémantique local présent ; statut HTTP inattendu ; jeton ou mot de passe dans une preuve). Chaque cas vérifie le motif, et le cas conforme réussit. Vérifier : le test échoue faute de module
- [x] 1.2 Correction : `scripts/ci/docker_explorer_checks.py`, bibliothèque standard seule ; un champ absent de la description est un échec, pas une conformité. Câbler le test dans le job des invariants. Vérifier : 1.1 passe sous Windows et sous WSL, `python scripts/quality/check-ci-wiring.py` passe. Mutations à tuer : chaque contrôle retiré à son tour ; champ absent accepté

## 2. Qualification

- [x] 2.1 AUD-SEC-02 — Rouge : dans `M29DockerReleaseCiGateContractTest`, exiger l'appel de `qualify-docker-explorer.sh` après la construction de l'image de requête et avant l'écriture de `qualification.json`, l'emploi de `docker/compose-mcp.connected.yaml` et du profil `explorer`, et l'absence de `docker run` pour ce service. Vérifier : `./mvnw -B -ntp -pl minos-app -am test "-Dtest=M29Docker*" "-Dsurefire.failIfNoSpecifiedTests=false"` échoue
- [x] 2.2 AUD-SEC-02 — Correction : `scripts/ci/qualify-docker-explorer.sh` et son appel, selon les six étapes du design, `config/minos.properties` et rafale compris. Le nettoyage retire aussi le volume PostgreSQL, externe au Compose, que `down --volumes` garde, et les images construites pour l'essai. Vérifier : 2.1 passe ; le script est exécuté une fois sous WSL avec Docker et rend `PASS` ; après un `SIGINT`, puis un `SIGTERM`, envoyés en cours d'exécution, aucun conteneur, volume, réseau ni dossier de l'exécution ne reste. Si Docker n'est pas utilisable sous WSL, écrire dans le design « non exécuté » et la raison : Git Bash ne prouve pas les signaux
- [x] 2.3 Précharger l'image PostgreSQL épinglée dans le pas connecté de `docker-release-validation.yml`, sans la nommer une seconde fois : elle est lue dans le fichier Compose par une étape placée avant la connexion à Docker Hub, car le pas connecté n'exécute aucun code du dépôt. Vérifier : `python scripts/quality/check-workflow-pins.py` et `python scripts/quality/check-image-pins.py` passent, et leurs auto-tests aussi
- [x] 2.4 Preuve de l'échec : deux mutations locales de `docker_explorer_checks.py`, ou de ses entrées, reproduisent un index vide et un `config/minos.properties` sans `minos.storage.backend`. Vérifier : chacune donne l'échec nommé ; si 2.2 a été exécutée, écrire dans le design la durée relevée sur le poste et vérifier que les preuves ne contiennent ni jeton ni mot de passe

## 3. Clôture

- [x] 3.1 Mettre à jour les documents listés au design, vues reportées au dossier. Vérifier : `python scripts/docs/check-capability-dossiers.py` ; `docs/user/docker-runtime.md`, `docs/user/semantic-explorer.md` et `STATUS.md` gardent le service « non qualifié » et disent que l'outil de qualification existe ; ARCH-0082 n'est pas modifié
- [x] 3.2 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque test cité a été exécuté ; ce que seul le workflow prouvera est dit « après la fusion »
- [x] 3.3 Rejouer `python .claude/scripts/run_gates.py --fast` (le pilote lance la série complète sur le résultat intégré), `archgate check` et `openspec validate --all --strict`. Vérifier : tout passe
- [x] 3.4 Relecture par l'agent `minos-security-reviewer`. Vérifier : chaque remarque est corrigée ou motivée dans le design
- [x] 3.5 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- `docker-release-validation.yml` s'exécute avec l'étape de l'explorateur : `explorer` vaut `PASS`, l'artefact ne contient ni jeton ni mot de passe, la durée ajoutée tient dans la limite de 90 minutes. Relever le numéro du run.
- Propriétaire, Docker Desktop pour Windows, installation réelle avec PostgreSQL géré : profil `explorer`, page ouverte, liste, détail, recherche, carte et `LogConfig` relevés, sans jeton ni nom de projet privé.
- Propriétaire : écrire « qualifié » retire la condition sous laquelle ARCH-0082 accepte la sortie réseau du conteneur (« le service restant optionnel et non qualifié »). Cette décision est la sienne, après les deux points précédents.

## Workflow follow-up

- Archiver par `openspec archive qualifier-le-service-docker-de-l-explorateur -y`, puis vérifier la section `## Documentation liée` de la spec.
