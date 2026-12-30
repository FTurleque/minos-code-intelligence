# Tasks

Relevé au commit `010973bbd` ; relire les lignes citées avant de commencer. Un seul build Maven à la fois.

## 1. Pilote PostgreSQL (SH-10, `minos-storage`)

- [x] 1.1 Rouge : écrire `PostgresDriverLoadingTest` dans `com.minos.storage.postgresql.support` (frontieres-de-modules › Le pilote PostgreSQL est celui du chargeur de MINOS). MINOS et le pilote sont dans un chargeur isolé, le chargeur de contexte est celui de la plateforme, le port est fermé. Constater l'échec : cause `java.sql.SQLException`, « No suitable driver ». Contrôle positif, dans un second chargeur isolé neuf : charger d'abord `org.postgresql.Driver` par ce chargeur rend déjà `PSQLException`, avant le correctif. Ne pas prendre le chargeur de contexte pour contrôle : `DriverManager` ne cherche les pilotes qu'une fois par JVM, et d'autres tests de Surefire l'ont peut-être déjà employé
- [x] 1.2 Correction : dans `PostgresConnectionFactory`, remplacer `DriverManager::getConnection` par l'appel direct du pilote (D1) ; traiter le retour `null` par une `SQLException` sans état de classe `08`, avec son test (scénario « Pilote qui ne reconnaît pas l'URL ») ; mettre à jour la Javadoc de `ConnectionSource` et le commentaire du constructeur, qui dit que la production emploie toujours le `DriverManager` de JDBC. Vérifier que 1.1 passe et que `git grep -n DriverManager -- 'minos-*/src/main/*'` ne rend plus rien (une ligne d'import et une d'appel au relevé)
- [x] 1.3 Preuve : les tests du package `com.minos.storage.postgresql` sur la base de test (`scripts/dev/start-test-postgres.sh`, retirée ensuite par `--stop`) avec `-Dminos.postgresql.tests.required=true` (scénario « Connexion sur le classpath ordinaire »), dont un test du délai de socket, du schéma courant et du nom d'application d'une session réelle. Vérifier qu'aucun test PostgreSQL n'est sauté et que `check-module-boundaries.py` passe

## 2. JAR distribué dans un hôte (SH-10, `minos-app`)

- [x] 2.1 Écrire `ShadedJarEmbeddedHostIT` dans `com.minos.packaging` : `LocalMinosApi` sur un `MINOS_HOME` neuf, liste vide, fermeture ; `StorageBackends.open` en `postgresql` sur un port fermé, avec la classe et le chargeur de la cause vérifiés (D2, D4). Chaque test crée son chargeur isolé, garde le contexte de la plateforme et juge la première ouverture. Vérifier que la racine de composition vient du chargeur isolé
- [x] 2.2 Y ajouter `PlatformAccessControlDiscovery` : l'unique implémentation est `WindowsIcaclsAccessControl`, sur les deux systèmes (stockage-prive-et-secrets › Le mécanisme d'ACL Windows est un port découvert, fail-closed, scénario « JAR distribué »). Y ajouter l'identité de chemin capturée sous Windows, et sous les deux systèmes l'unique déclaration `ExecutionPathIdentityProvider` du JAR
- [x] 2.3 Y ajouter l'absence et le doublon (D3), chacun apparié à l'ouverture réussie du backend `local` dans le même chargeur ; vérifier qu'aucun message ne contient le chemin du répertoire temporaire
- [x] 2.4 Preuve par mutation, sur une copie de travail non commitée. Rendre la découverte au chargeur de contexte dans `StorageBackendSelection#minosClassLoader`, puis dans `MinosApplicationComposers#resolve`, puis remettre `DriverManager` : chaque mutation, jouée seule avec un JAR reconstruit, fait échouer `ShadedJarEmbeddedHostIT` à la première ouverture d'un chargeur neuf. Restaurer, puis `ShadedJarEmbeddedHostIT` et `ShadedJarCompositionRootIT` passent sous Windows. La suite entière de `minos-app` revient au pilote de la campagne

## 3. Documentation (SH-10)

- [x] 3.1 `docs/user/java-api.md` : écrire ce qui est éprouvé dans un hôte Java (JAR distribué, chargeur isolé) et ce qui ne l'est pas (extensions d'un autre chargeur, OSGi, serveur d'applications) ; `docs/user/release-notes/unreleased.md` : le correctif du pilote. Vérifier par `check-current-docs.py`
- [x] 3.2 ARCH-0042, point 6 : ajouter la phrase « Le pilote PostgreSQL suit la même règle : le backend appelle celui que le chargeur de MINOS a chargé, sans `DriverManager`. » ; clarification, la décision ne change pas. Vérifier par `archgate check`
- [x] 3.3 Reporter la vue des chargeurs dans le dossier `frontieres-de-modules` et le pilote dans sa vue d'ouverture. Passer à « couverte » la ligne du port d'ACL du dossier `stockage-prive-et-secrets` sur la preuve locale de 2.2, en la disant obtenue sous Windows. Vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast`, les auto-tests des gates touchés, `archgate check` et `openspec validate --all --strict`. La série complète revient au pilote, avant le push
- [x] 4.3 Écrire dans ce design les preuves de SH-10 que `clore-le-chantier-stockage-et-frontieres` cite (tests, commit de la branche de campagne, système), Linux étant dit « non prouvé avant la CI » ; lister les documents encore à mettre à jour avant archivage

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- `ShadedJarEmbeddedHostIT` passe dans `Verify (ubuntu-24.04)` et `Verify (windows-2022)` : relever le numéro du run.
- Les planchers JaCoCo de `com/minos/storage/postgresql/` tiennent sur les rapports de la CI.

## Workflow follow-up

- Dans le commit d'archivage, déplacer sous « Traçabilité » la ligne de « Exigences à rattacher à l'archivage » du dossier `frontieres-de-modules`, retirer cette section, puis vérifier que la spec garde sa section `## Documentation liée`.
