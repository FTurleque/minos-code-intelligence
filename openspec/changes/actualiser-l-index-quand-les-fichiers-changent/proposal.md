# Proposition

## Why

La feuille de route garde l'idée « Mise à jour quand les fichiers changent : un index à jour sans y penser », sous condition d'une « mesure du coût » (`docs/project/governance/ROADMAP.md`, « Idées de fonctionnalités » ; étude d'octobre, tâches U5-02 à U5-04). La fraîcheur est livrée : MINOS sait dire que l'index est périmé, pas le remettre à jour seul.

[Existant vérifié] Aucun indexeur du catalogue n'est incrémental : chaque mise à jour réindexe tout le projet. Une surveillance peut donc coûter plus qu'elle n'apporte. [Décision] Le propriétaire a tranché le 28 décembre 2026 : mesurer d'abord, et s'arrêter pour sa décision si le résultat est défavorable.

## What Changes

Type : fonctionnel, additif, **conditionné à une mesure**. Partie touchée : Découverte et indexation ; Surfaces et contrats.

- Groupe 1 : mesurer la durée d'une mise à jour, le délai et la fiabilité de la détection, par langage et par système. **Le développement s'arrête là si la règle chiffrée, écrite d'avance dans le design (D6), n'est pas tenue.**
- Ensuite seulement, une commande au premier plan `minos watch <projet>` : elle attend une période de calme après la dernière modification, puis lance l'indexation habituelle, une à la fois, jusqu'à Ctrl+C.
- Un échec garde le snapshot actif ; une modification pendant l'indexation donne une seule indexation de rattrapage.
- Le serveur MCP ne surveille ni n'indexe jamais.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `decouverte-et-negociation` : mise à jour de l'index sur modification des fichiers (exigences ajoutées).

## Hors périmètre

- Une indexation incrémentale : elle dépend des indexeurs, pas de la surveillance.
- Un service résident, un démarrage automatique, un lancement par le MCP, par le plugin ou par l'installeur.
- La surveillance d'un projet Java depuis Windows natif : cette indexation n'existe que par WSL2 (SEC-0074).
- La voie WSL2, l'indexation distante et l'enregistrement automatique d'un projet.
- La partie « exploitation » de U5-04 (file d'attente affichée par `doctor` et le plugin).
- Augmenter la rétention des snapshots.

## Statut des informations

| Affirmation | Statut | Source |
|---|---|---|
| Mesurer, puis arrêt pour décision si défavorable | Décision du propriétaire | 28 décembre 2026 |
| Aucun indexeur incrémental | Existant vérifié | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ScipIndexerCatalog.java:240`, `:260`, `:278`, `:323` |
| Une seule orchestration d'indexation | Exigence | decouverte-et-negociation › Le produit n'a qu'une orchestration d'indexation |
| Durée de calme par défaut, mécanisme de détection | Question | groupe 1 |
| Commande au premier plan nommée `watch` | Proposition | design, D1 |

## Impact

- **Modules** : groupe 1, sources de test et `benchmarks/` seulement ; ensuite `minos-application`, `minos-cli`, `minos-app`, et `minos-engine` si la politique d'exclusion ou l'empreinte doivent s'ouvrir davantage.
- **Surfaces** : CLI, additive (ARCH-0016). MCP, API Java, IntelliJ et NEXUS inchangés.
- **ADR** : aucun nouveau. ARCH-0017 (MCP sans effet), DATA-0006 (promotion atomique), SEC-0070 et SEC-0074 sont respectés. Un service résident demanderait un ADR ; il est hors périmètre.
- **Coût d'inversion** : une commande publique, aucun format persisté.
- **Gates** : `check-module-boundaries.py`, `check-current-docs.py`, `product-facts.py --check`, `check-capability-dossiers.py`, puis `run_gates.py` complet.
- **Plateformes** : la détection diffère entre Windows et Linux ; les deux sont mesurées et testées.
- **Documentation durable** : dossier `decouverte-et-negociation.md`, `docs/user/autonomous-indexing.md`, `docs/user/cli.md`, notes de version, feuille de route.

### Dépendances et ordre

- Le groupe 1 peut commencer seul, sur un poste au repos. Les groupes suivants viennent après `aligner-la-reference-publique-sur-le-catalogue`, qui réécrit l'aide des commandes.
- Interaction avec `comparer-deux-snapshots-d-un-projet` : chaque mise à jour consomme un des deux historiques ; trois mises à jour effacent un état de référence. À documenter dans les deux pages.
- `comparer-deux-snapshots-d-un-projet` et `rendre-la-sante-d-un-depot` touchent aussi `MinosCli`, `MinosCliRunner` et `docs/user/cli.md` : intégrer l'un après l'autre à la branche de campagne.

## Questions ouvertes

- [Question] Rouvrir l'idée après un arrêt : par le propriétaire, au vu de la mesure publiée.
- [Question] Durée de calme par défaut : fixée par la mesure (tâche 1.4), sans effet sur les exigences.
