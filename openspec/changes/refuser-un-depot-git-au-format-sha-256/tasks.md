## 1. Refus

- [ ] 1.1 GIT-OID-01 — Rouge : `GitObjectFormatTest` (`minos-integration-git`, package `com.minos.integration.git`), un test par scénario des deux premières exigences ; la configuration `extensions.objectformat` est écrite par le test dans un dépôt créé par JGit, le propriétaire refusé est simulé comme dans `GitIntelligenceTrustTest`. Chaque refus vérifie le texte exact et l'absence du chemin temporaire et de la valeur déclarée ; un dépôt SHA-1 est lu dans la même classe. Vérifier : `./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=GitObjectFormatTest" "-Dsurefire.failIfNoSpecifiedTests=false"` échoue sur les refus et passe sur SHA-1
- [ ] 1.2 GIT-OID-01 — Correction : `UnsupportedObjectFormatException` dans `com.minos.domain.git` (`minos-domain`), contrôle dans `TrustedRepositoryOpening.adopt` après les deux contrôles de propriétaire, configuration du dépôt lue une fois. Vérifier : 1.1 passe, tous les tests de `minos-integration-git` passent, `python scripts/architecture/check-module-boundaries.py` et `python scripts/quality/check-remote-distributed-consistency.py` passent. Mutations à tuer : contrôle placé avant le propriétaire ; contrôle limité à `sha256` ; condition sur `core.repositoryformatversion`
- [ ] 1.3 GIT-OID-01 — Rouge puis correction, surfaces : test dans `MinosMcpGitActivityTest` (port Git du test qui lève l'exception) et tests sur un vrai dépôt dans `minos-app` pour `git-activity` (code 1, sortie standard vide), `hotspots`, l'API Java et `minos_git_activity` ; puis `McpClientFailure.GitObjectFormatUnsupported` et sa traduction dans `MinosApplicationMcpBackend`, avant la capture de `IOException`. Vérifier : `./mvnw -B -ntp -pl minos-mcp,minos-app -am test` ; les tests existants du texte commun sont inchangés ; `python scripts/architecture/check-module-boundaries.py` passe sans modifier `module-boundaries.json`
- [ ] 1.4 GIT-OID-01 — Rouge puis correction, commit distant : cas 40, 63, 64 et 65 caractères dans `RemoteRepositoryRequestTest`, puis le message dédié dans `RemoteRepositoryRequest` ; un test de la CLI vérifie qu'aucune entrée n'apparaît sous `remote-cache`. Les identifiants de 40 et 64 caractères des tests se fabriquent par répétition d'un caractère, jamais en clair : Gitleaks lit les longues chaînes hexadécimales. Vérifier : `./mvnw -B -ntp -pl minos-engine,minos-cli -am test` et `python scripts/quality/check-remote-distributed-consistency.py`

## 2. Preuves face à Git

- [ ] 2.1 GIT-OID-01 — Test de caractérisation des révisions SHA-1 : dépôt créé par l'exécutable Git (configuration isolée, D8), comparaison à `git rev-parse HEAD` et `git rev-list HEAD`, puis après `git pack-refs --all` et `git gc`. Ce test passe dès l'écriture : prouver qu'il voit un écart en comparant une fois à un identifiant altéré. Vérifier : il échoue, et n'est pas sauté, quand Git est introuvable
- [ ] 2.2 GIT-OID-01 — Test sentinelle (D7) sur un dépôt `git init --object-format=sha256` avec un commit, dont le message d'échec cite l'étape 10 de la feuille de route. Vérifier : il passe avec JGit 7.8.1 ; appliqué une fois à un dépôt SHA-1, il échoue avec ce message

## 3. Clôture

- [ ] 3.1 Mettre à jour les pages et le dossier listés au design, vues du changement reportées à leur destination, preuves au format `chemin#membre`. Réécrire l'étape 10 de la feuille de route : refus clair livré, critère « Terminée quand » devenu « un dépôt SHA-256 est refusé en nommant son format, et les révisions d'un dépôt SHA-1 sont celles de Git », lecture de ce format rouverte par le test sentinelle quand JGit la permettra. Vérifier : `python scripts/docs/check-capability-dossiers.py`
- [ ] 3.2 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque test cité existe et a été exécuté, aucun n'est compté s'il est sauté
- [ ] 3.3 Relecture de sécurité par l'agent `minos-security-reviewer`. Vérifier : chaque remarque est corrigée ou motivée dans le design
- [ ] 3.4 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict`. Vérifier : tout passe
- [ ] 3.5 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- Le test sentinelle et la comparaison avec Git passent sous Linux dans `Verify (ubuntu-24.04)`.
- La zone Git de `check-jacoco.py` reste au-dessus de ses planchers sur les rapports de la CI.

## Workflow follow-up

- Si `borner-la-memoire-des-lectures-d-un-depot-analyse` est intégré avant à la branche de campagne, reprendre cette branche et rejouer les tests de `minos-integration-git`.
- Archiver par `openspec archive refuser-un-depot-git-au-format-sha-256 -y`, puis vérifier que la spec garde sa section `## Documentation liée`.
