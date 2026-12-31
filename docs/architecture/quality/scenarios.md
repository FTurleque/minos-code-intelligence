# Scénarios qualité

> Référence : [Section 10 — Exigences qualité](../arc42/10-exigences-qualite.md)

Ce fichier liste les scénarios qualité en format tabulaire condensé pour les revues. « Non automatisé » veut dire que rien
ne vérifie le seuil. `scripts/docs/check-capability-dossiers.py` contrôle les preuves citées et l'accord avec la section 10.

---

## Synthèse

| Réf | Qualité | Stimulus | Seuil | Vérification |
|-----|---------|---------|-------|-------------|
| QS-1 | Exactitude | Relation entre deux symboles dans un document SCIP | 0 relation issue d'un drapeau SCIP sans `Evidence` ; 0 relation dérivée ou heuristique acceptée sans | `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapterTest.java#normalizesEveryScipRelationshipFlagAsASeparateFactualRelation` et `minos-domain/src/test/java/com/minos/domain/CoreDomainInvariantTest.java#nonFactualRelationshipRequiresConfidenceAndEvidence` ; le refus d'une relation heuristique n'est pas éprouvé |
| QS-2 | Confidentialité | Requête `find-symbol` en mode natif | 0 connexion réseau sortante | Non automatisé : aucune capture réseau n'est faite, ni en local ni en CI |
| QS-3 | Extensibilité | Un nouvel `IndexerProvider` SCIP pour un langage de plus | 0 fichier modifié dans `minos-domain`/`minos-engine` | Non automatisé : se relit sur le diff de la pull request qui ajoute le provider |
| QS-4 | Stabilité surfaces | Script qui lit le JSON de `find-symbol` et `architecture` | 0 écart avec la référence versionnée | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged` ; aucun rejeu sur une ancienne distribution |
| QS-5 | Performance | 20 requêtes `find-symbol` successives sur un snapshot déjà en mémoire | p50 ≤ 5 ms, p95 ≤ 10 ms | Non automatisé : aucun contrôle ne rejoue cette latence, et la mesure ponctuelle date d'avant la mise en cache de la vue du snapshot |
| QS-6 | Résilience | Snapshot actif tronqué | 0 vue servie depuis un fichier tronqué | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreIntegrityTest.java#aTruncatedSnapshotIsAChecksumMismatch` ; le code de sortie de `minos mcp` n'est pas prouvé |
| QS-7 | Maintenabilité | Une classe de `minos-nexus` utilise une classe de `minos-engine`, visible par transitivité | 0 utilisation non permise | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleOnlyUsesItsAllowedModules` |

---

## Scénarios manquants identifiés

| # | Scénario à créer | Qualité | Priorité |
|---|-----------------|---------|---------|
| SM-1 | Chiffrement tenant : données illisibles sans clé | Q-2 Confidentialité | Haute |
| SM-2 | Rotation de clé tenant sans perte d'audit | Q-2 Confidentialité | Haute |
| SM-3 | Indexation incrémentale sur fichier modifié unique | Q-5 Performance | Moyenne |
| SM-4 | Requête MCP après redémarrage sans snapshot | Q-6 Résilience | Moyenne |
| SM-5 | Export NEXUS sur snapshot vide | Q-1 Exactitude | Faible |
