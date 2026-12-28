# Tasks

Relevé au commit `010973bbd` ; relire les lignes citées avant de commencer. Un seul build Maven à la fois.

## 1. Pilote PostgreSQL (SH-10, `minos-storage`)

- [ ] 1.1 Rouge : écrire `PostgresDriverLoadingTest` dans `com.minos.storage.postgresql.support` (frontieres-de-modules › Le pilote PostgreSQL est celui du chargeur de MINOS). MINOS et le pilote sont dans un chargeur isolé, le chargeur de contexte est celui de la plateforme, le port est fermé. Constater l'échec : cause `java.sql.SQLException`, « No suitable driver ». Contrôle positif, dans un second chargeur isolé neuf : charger d'abord `org.postgresql.Driver` par ce chargeur rend déjà `PSQLException`, avant le correctif. Ne pas prendre le chargeur de contexte pour contrôle : `DriverManager` ne cherche les pilotes qu'une fois par JVM, et d'autres tests de Surefire l'ont peut-être déjà employé
- [ ] 1.2 Correction : dans `PostgresConnectionFactory`, remplacer `DriverManager::getConnection` par l'appel direct du pilote (D1) ; traiter le retour `null` par une `SQLException` sans état de classe `08`, avec son test ; mettre à jour la Javadoc de `ConnectionSource`. Vérifier que 1.1 passe et que `git grep -n DriverManager -- 'minos-*/src/main/*'` ne rend plus rien (une ligne d'import et une d'appel au relevé)
- [ ] 1.3 Preuve : `./mvnw -B -ntp -pl minos-storage -am test`, puis les tests PostgreSQL avec Docker et `-Dminos.postgresql.tests.required=true` (scénario « Connexion sur le classpath ordinaire ») ; sans Docker sur le poste, nommer la preuve manquante et la prendre dans `Verify (ubuntu-24.04)`. Rejouer `check-module-boundaries.py` et `check-jacoco.py` sur le rapport de la CI

## 2. JAR distribué dans un hôte (SH-10, `minos-app`)

- [ ] 2.1 Écrire `ShadedJarEmbeddedHostIT` dans `com.minos.packaging` : `LocalMinosApi` sur un `MINOS_HOME` neuf, liste vide, fermeture ; `StorageBackends.open` en `postgresql` sur un port fermé, avec la classe et le chargeur de la cause vérifiés (D2, D4). Chaque test crée son chargeur isolé, garde le contexte de la plateforme et juge la première ouverture. Vérifier que la racine de composition vient du chargeur isolé
- [ ] 2.2 Y ajouter `PlatformAccessControlDiscovery` : l'unique implémentation est `WindowsIcaclsAccessControl`, sur les deux systèmes (stockage-prive-et-secrets › Le mécanisme d'ACL Windows est un port découvert, fail-closed, scénario « JAR distribué »). Y ajouter l'identité de chemin capturée sous Windows, et sous les deux systèmes l'unique déclaration `ExecutionPathIdentityProvider` du JAR
- [ ] 2.3 Y ajouter l'absence et le doublon (D3), chacun apparié à l'ouverture réussie du backend `local` dans le même chargeur ; vérifier qu'aucun message ne contient le chemin du répertoire temporaire
- [ ] 2.4 Preuve par mutation, sur une copie de travail non commitée. Rendre la découverte au chargeur de contexte dans `StorageBackendSelection#minosClassLoader`, puis dans `MinosApplicationComposers#resolve`, puis remettre `DriverManager` : chaque mutation, jouée seule avec un JAR reconstruit, fait échouer `ShadedJarEmbeddedHostIT` à la première ouverture d'un chargeur neuf. Restaurer, puis `./mvnw -B -ntp -pl minos-app -am verify` passe sous Windows
- [ ] 2.5 Relever le passage de `ShadedJarEmbeddedHostIT` dans `Verify (ubuntu-24.04)` et `Verify (windows-2022)`, avec le numéro du run

## 3. Documentation (SH-10)

- [ ] 3.1 `docs/user/java-api.md` : écrire ce qui est éprouvé dans un hôte Java (JAR distribué, chargeur isolé) et ce qui ne l'est pas (extensions d'un autre chargeur, OSGi, serveur d'applications) ; `docs/user/release-notes/unreleased.md` : le correctif du pilote. Vérifier par `check-current-docs.py`
- [ ] 3.2 ARCH-0042, point 6 : dire que le pilote JDBC suit la même règle ; clarification, la décision ne change pas. Vérifier par `archgate check`
- [ ] 3.3 Reporter la vue des chargeurs dans le dossier `frontieres-de-modules` et le pilote dans sa vue d'ouverture. Passer à « couverte » la ligne du port d'ACL du dossier `stockage-prive-et-secrets` si 2.5 est obtenue. Vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict`
- [ ] 4.3 Donner à `clore-le-chantier-stockage-et-frontieres` les preuves de SH-10 (tests, SHA, run) ; lister les documents encore à mettre à jour avant archivage

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier `frontieres-de-modules`, puis vérifier que la spec garde sa section `## Documentation liée`.
