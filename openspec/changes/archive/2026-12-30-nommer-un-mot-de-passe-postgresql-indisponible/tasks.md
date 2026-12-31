## 1. Codes de cause (AUD-QUA-36)

- [x] 1.1 Rouge : dans `minos-engine`, tester le code de chaque défaut du fichier et la lecture d'un fichier valide (le refus par droits de lecture sous Linux, saut explicite si le compte lit tout) ; dans `minos-storage`, tester le mot de passe manquant, et l'URL et l'utilisateur manquants inchangés (persistance-snapshots › Un mot de passe PostgreSQL indisponible a son propre code) ; vérifier que les tests échouent sur le type de l'exception, pas à la compilation : ajouter d'abord les deux valeurs à `StorageOpenCause`
- [x] 1.2 Correction selon D1 et D2, Javadoc de `StorageOpenCause` à jour ; adapter l'assertion `PostgresConnectionFactoryConfigurationTest` sur le mot de passe, et dans `StorageBackendConfigurationTest` les deux tests `rejectsRelativeSecretPathTraversalOutsideMinosHome` et `rejectsRelativeSecretSymlinkThatEscapesMinosHomeWhenSupported` : le code et l'absence de chemin se lisent sur l'échec, l'ancien texte et le nom du fichier sur `getCause()` ; adapter aussi `PostgresStorageBackendProviderTest` sur le mot de passe manquant ; vérifier par les classes touchées et leurs voisines (`-Dtest` : `StorageOpenFailureTest`, `PublicErrorMessages*Test`, `com.minos.storage.*Test`, `Postgres*Test`), dont `StorageOpenFailureTest#theMessageIsBuiltFromTheCodeAloneAndIsPublic`, qui parcourt les nouveaux codes

## 2. Textes et surfaces

- [x] 2.1 Rouge : dans `minos-app`, à côté de `PostgresUnavailableDoctorTest`, écrire par `MinosCliRunner` les scénarios de surfaces-publiques › Un refus de configuration PostgreSQL reste lisible en sortie publique ; chaque assertion d'absence (chemin, URL, `IOException`) est appariée à la présence du code ou du texte attendu ; pour `doctor`, affirmer la sortie texte et JSON ; pour « Autre commande », affirmer le code porté par l'exception que `project list` laisse sortir, et affirmer la ligne `MINOS bootstrap failed` dans `StorageUnavailableCliTest` (`minos-cli`), qui atteint `MinosLauncher.launch`, avec un échec injecté pour chacun des deux codes (ce contrôle de rendu est vert dès 1.1) ; vérifier que seuls le préfixe d'URL et le paramètre au nom sensible restent rouges après 1.2, et consigner le rouge des cas de mot de passe sur le code d'avant 1.2 (« Serveur externe sans vérification TLS » est vert dès le départ)
- [x] 2.2 Correction selon D3 ; adapter les assertions de `PostgresJdbcUrlPolicyShapeTest` ; vérifier par les classes de 1.2, `PostgresConfigurationRefusalTest`, `StorageUnavailableCliTest`, `OpenFailureTranslationTest` et `MinosApplicationTest`, puis `python scripts/architecture/check-private-io.py`, `python scripts/architecture/check-module-boundaries.py` et `python scripts/remediation/check-post-mne.py`, qui exige `duplicate parameter`, `"verify-full"` et `ALLOWED_URL_PARAMETERS = Set.of("sslmode")` dans `PostgresJdbcUrlPolicy.java` ; préparer pour la relecture de sécurité de la campagne (`minos-security-reviewer`) la liste des textes changés, dans design.md
- [x] 2.3 Documentation : ajouter les deux codes au tableau de `docs/user/troubleshooting.md` avec ce qu'il faut vérifier (fichier présent, non vide, régulier, lisible, UTF-8, et dans `MINOS_HOME` si le chemin est relatif ; réglage à retirer si le stockage est local), corriger la ligne `STORAGE_OPEN_FAILED`, remplacer dans `docs/user/cli.md` « l'un des cinq codes `POSTGRES_*` » par une formule sans nombre, compléter les notes de version ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 2.4 Reporter les quatre vues à leur destination du tableau « Vues du changement », en faisant évoluer les vues existantes, preuves citées par `chemin#membre`, relevé et index à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, l'auto-test `scripts/docs/test_check_capability_dossiers.py`, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [x] 3.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## À vérifier avant le push

Hors des tâches : série complète des gates et `./mvnw verify`, lancés par le pilote sur le résultat intégré.

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- `AbsoluteSecretFileTest#aSecretTheAccountMayNotReadHasTheCodeOfAnUnavailableFile` exécuté, non sauté, dans « Verify (ubuntu-24.04) ».
- Scopes JaCoCo `m30-storage-backend-selection` et `m30-postgresql-pgvector` au-dessus de leurs planchers dans les jobs « Verify ».
- Suivi de l'audit : statut d'AUD-QUA-36, écrit une fois en fin de campagne.

## Workflow follow-up

- À l'archivage, déplacer sous « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » des dossiers `persistance-snapshots` et `surfaces-publiques`, retirer ces deux sections, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive nommer-un-mot-de-passe-postgresql-indisponible -y`, puis vérifier que les deux specs de référence gardent leur section `## Documentation liée`.
