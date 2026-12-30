# Section 10 — Exigences qualité

> Preuves : DATA-0010, ARCH-0016, ARCH-0068, ARCH-0056, SEC-0071.

---

## 10.1 Tableau des qualités

| Identifiant | Qualité | Sous-qualité | Priorité |
|-------------|---------|-------------|---------|
| Q-1 | Exactitude / Honnêteté | Traçabilité, absence de résultat inventé | 1 |
| Q-2 | Confidentialité | Isolement local, chiffrement tenant | 2 |
| Q-3 | Extensibilité | Ajout de langage / provider | 3 |
| Q-4 | Stabilité des surfaces | Rétrocompatibilité CLI / MCP / API | 4 |
| Q-5 | Performance de requête | Latence p50 / p95 | 5 |
| Q-6 | Résilience | Promotion atomique, fail-closed | 6 |
| Q-7 | Maintenabilité | Frontières Maven, tests qualifiés | 7 |

---

## 10.2 Scénarios qualité

La « Méthode de vérification » cite une preuve du dépôt (`chemin#membre`), ou dit « Non automatisé » avec sa raison : rien
ne vérifie alors le seuil. `scripts/docs/check-capability-dossiers.py` contrôle que chaque preuve citée existe et que
[le relevé condensé](../quality/scenarios.md) liste les mêmes scénarios ; il ne juge pas si le test prouve le scénario.

### QS-1 — Relation sans preuve (usage)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-1 Exactitude |
| Stimulus | Un document SCIP porte une relation entre deux symboles |
| Environnement | Ingestion d'un index SCIP |
| Réponse | Chaque drapeau de la relation SCIP devient une relation factuelle avec son `Evidence`, de type `DIRECT_REFERENCE`, `TYPE_RELATIONSHIP` ou `PROVIDER_FACT` ; elle est `RESOLVED` si le symbole cible est connu |
| Mesure | Relations sans `Evidence`. L'ingestion SCIP en pose une sur chaque relation ; le domaine ne l'exige que d'une relation dérivée ou heuristique (`Relationship`) |
| Seuil | 0 relation issue d'un drapeau SCIP sans `Evidence` ; 0 relation dérivée ou heuristique acceptée sans `Evidence`. Les tests cités ne vérifient ni le type d'`Evidence`, ni le refus d'une relation heuristique (seule une relation dérivée est éprouvée) : cela se lit dans le code |
| Méthode de vérification | `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapterTest.java#normalizesEveryScipRelationshipFlagAsASeparateFactualRelation` et `minos-domain/src/test/java/com/minos/domain/CoreDomainInvariantTest.java#nonFactualRelationshipRequiresConfidenceAndEvidence` |
| Propriétaire | Équipe MINOS |

---

### QS-2 — Code source ne quitte pas le poste (usage)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-2 Confidentialité |
| Stimulus | L'utilisateur invoque `minos find-symbol <projet> <symbole>` en mode natif |
| Environnement | Poste développeur sans configuration cloud |
| Réponse | Aucun appel réseau sortant n'est émis par le processus MINOS |
| Mesure | Connexions sortantes pendant une session de requête ; elles n'ont pas été mesurées |
| Seuil | 0 connexion réseau sortante |
| Méthode de vérification | Non automatisé : aucune capture réseau n'est faite, ni en local ni en CI |
| Propriétaire | Équipe MINOS |

---

### QS-3 — Ajout d'un provider sans modifier le cœur (changement)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-3 Extensibilité |
| Stimulus | Un nouvel `IndexerProvider` SCIP pour un langage de plus |
| Environnement | Codebase courante |
| Réponse | Aucun fichier de `minos-domain` ni `minos-engine` n'est modifié |
| Mesure | Diff git : 0 fichier touché dans `minos-domain/` et `minos-engine/` |
| Seuil | 0 modification dans les couches ≤ moteur |
| Méthode de vérification | Non automatisé : se relit sur le diff de la pull request qui ajoute le provider |
| Propriétaire | Équipe MINOS |

---

### QS-4 — Un script qui lit le JSON de la CLI continue de fonctionner (changement)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-4 Stabilité des surfaces |
| Stimulus | Un script invoque `minos find-symbol` et `minos architecture` avec `--format json` après un changement du produit |
| Environnement | Projet de test TypeScript importé d'un index SCIP versionné, `MINOS_HOME` neuf |
| Réponse | Les commandes répondent avec les mêmes codes de sortie et le même format JSON |
| Mesure | Écarts entre les sorties normalisées, codes de sortie compris, et la référence versionnée `cli-json.golden` |
| Seuil | 0 écart. Un changement voulu de la référence se justifie par écrit : c'est une règle de relecture, qu'aucun test ne contrôle |
| Méthode de vérification | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged` ; aucun test ne rejoue un script sur une ancienne distribution |
| Propriétaire | Équipe MINOS |

---

### QS-5 — Latence repeated query (usage)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-5 Performance |
| Stimulus | 20 requêtes successives `find-symbol` sur un snapshot déjà en mémoire |
| Environnement | Mode natif, poste développeur |
| Réponse | Toutes les requêtes après la première sont servies depuis `SnapshotReadView` |
| Mesure | Latence p50 et p95. La [mesure ponctuelle du 26 juillet 2026](../../project/history/adr/0022-maven-reactor-and-module-boundaries.md#qualification-finale-s2) (p50 = 3,88 ms, p95 = 5,34 ms ; Windows, OpenJDK 24.0.1) ne décrit pas ce scénario : le snapshot était alors rechargé à chaque requête |
| Seuil | p50 ≤ 5 ms, p95 ≤ 10 ms |
| Méthode de vérification | Non automatisé : aucun contrôle ne rejoue cette latence, et la mesure ponctuelle date d'avant la mise en cache de la vue du snapshot |
| Propriétaire | Équipe MINOS |

---

### QS-6 — Snapshot corrompu détecté (défaillance)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-6 Résilience |
| Stimulus | Le fichier du snapshot actif est tronqué (crash disque) |
| Environnement | Lecture du snapshot actif, stockage local natif |
| Réponse | `SnapshotIntegrityService` constate que l'empreinte SHA-256 diffère ; la lecture échoue |
| Mesure | Lecture refusée avec « active symbol snapshot checksum mismatch » ; vues construites ou mises en cache |
| Seuil | 0 vue servie, construite ou mise en cache depuis un fichier tronqué |
| Méthode de vérification | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreIntegrityTest.java#aTruncatedSnapshotIsAChecksumMismatch` ; aucun test ne prouve le code de sortie ni le message de `minos mcp` sur un snapshot tronqué |
| Propriétaire | Équipe MINOS |

---

### QS-7 — Dépendance interdite entre modules (changement)

| Champ | Valeur |
|-------|--------|
| Qualité | Q-7 Maintenabilité |
| Stimulus | Une classe de `minos-nexus` utilise une classe de `minos-engine`, que Maven lui rend visible au travers de `minos-application` |
| Environnement | Le code compile ; tests de `minos-app`, sur les classes compilées de tous les modules |
| Réponse | Le test échoue et nomme les deux modules ; les dépendances permises sont lues dans `scripts/architecture/module-boundaries.json` |
| Mesure | Utilisations d'un module non permis dans le bytecode |
| Seuil | 0 utilisation non permise |
| Méthode de vérification | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleOnlyUsesItsAllowedModules` |
| Propriétaire | Équipe MINOS |
