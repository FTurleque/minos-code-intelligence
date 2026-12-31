# Tasks

Origine : feuille de route, « Mise à jour quand les fichiers changent » (U5-02 et U5-03 de l'étude d'octobre 2026 ; aucun constat d'audit). Exigences de `decouverte-et-negociation`, citées par leur titre. **Le groupe 1 peut arrêter le changement.** La règle de décision est écrite d'avance dans le design, D6 : ne pas la modifier après avoir vu une mesure.

## 1. Mesurer, puis décider

- [x] 1.1 Écrire le banc de mesure hors du produit : un `main` dans les sources de test de `minos-bootstrap`, non joué par Surefire comme `SnapshotScalabilityBenchmark`, et son mode d'emploi dans `benchmarks/` ; il mesure les points 1 à 4 du design pour les deux mécanismes de D2 et écrit ses résultats hors du dépôt ; vérifier sur une fixture qu'une modification omise exprès est bien comptée comme manquée
- [x] 1.2 Mesurer sous Windows, au moins TypeScript, sur un projet généré d'environ 1 500 fichiers et sur une petite fixture, poste au repos et sans autre build ; appliquer les nombres de répétitions de D6 ; noter version, matériel, nombre de fichiers et dispersion ; Java y est `NOT_RUN` (SEC-0074) — fait le 30 décembre 2026, avec une réserve : le poste n'était pas au repos, d'autres programmes l'occupaient ; la charge est publiée comme limite
- [x] 1.3 Mesurer sous WSL2, sur son propre système de fichiers, avec le bac à sable réel : au moins TypeScript, Java si son indexeur y est prêt ; étiqueter le résultat « WSL2 » ; un langage dont l'indexeur manque est `NOT_RUN`, jamais estimé — fait le 30 décembre 2026 : détection mesurée ; indexation `NOT_RUN` pour TypeScript (indexeur et Node.js absents) et pour Java (installation refusée par MINOS)
- [x] 1.4 Publier la mesure et son verdict dans `docs/project/research/minos-evolution-2026-10/`, critère par critère selon D6 ; si la règle est tenue, écrire dans le design le mécanisme retenu, la durée de calme et ses bornes, déduits de la mesure
- [x] 1.5 Appliquer la règle. Tenue : écrire « poursuivre » et le périmètre mesuré dans le design. Non tenue ou minimum non mesuré : s'arrêter, n'écrire aucun code des groupes 2 et 3, remplacer ces groupes et la tâche 4.1 par une section « Non réalisé » en puces sans case, mettre à jour l'idée de `ROADMAP.md` avec le résultat, puis clore par 4.2 à 4.4 et archiver avec `--skip-specs`. Vérifier : le verdict cite chaque critère avec sa valeur — fait : « s'arrêter »

## Non réalisé

La règle D6 n'est pas tenue. Elle demande TypeScript mesuré sous Windows et sous WSL2 ; l'indexation n'a pas pu être mesurée sous WSL2, où ni Node.js ni l'indexeur ne sont installés. Sous Windows, aucun mécanisme ne tient les cinq critères. Rien de ce qui suit n'est écrit :

- le service de surveillance et sa source d'événements (`ProjectWatchService`, `SourceChangeFeed`, `WatchListener`) ;
- la commande `minos watch`, son arrêt propre et ses tests ;
- la documentation utilisateur, les notes de version et les vues du dossier `decouverte-et-negociation` ;
- les tests de la matrice de traçabilité du design : aucune exigence n'est couverte ni intégrée.

## 4. Clôture

- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `archgate check` sur le résultat du changement ; vérifier qu'ils passent, et que les règles exécutées sont en nombre non nul. La série complète, auto-tests compris, revient au pilote sur le résultat intégré, avant le push
- [x] 4.3 Valider les spécifications par `openspec validate --all --strict`
- [x] 4.4 Lister les documents à mettre à jour avant archivage (`STATUS.md`, `ROADMAP.md`, notes de version, dossier) ; vérifier que chacun est fait ou nommé comme reste — fait : `ROADMAP.md`, la page de mesure et le `README.md` de l'étude sont à jour ; `STATUS.md`, notes de version et dossier ne changent pas, car rien n'est livré

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- `WatchFeasibilityTest`, qui contrôle la justesse du banc, passe sous Linux dans `Verify (ubuntu-24.04)`.
- Propriétaire : rouvrir ou abandonner l'idée, au vu de la mesure publiée.

## Workflow follow-up

- La règle de D6 n'est pas tenue : `openspec archive actualiser-l-index-quand-les-fichiers-changent --skip-specs`, pour n'intégrer aucune exigence.
