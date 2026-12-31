# Design

**Profil :** court, documentation seule.

## Contexte

Constat AUD-DOC-02 de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`. [Existant vérifié] au commit `010973bbd` :

- l'écran « Mode MCP » est à choix exclusif, « Un seul backend est actif à la fois. Les clients IA utilisent toujours le même point d'entrée minos.exe mcp. » (`packaging/windows/minos-installer.iss.template:1323-1334`) ;
- la page des clients IA suit le choix natif comme le choix Docker, et n'est sautée que sans configuration (`ShouldSkipPage`, `:1448`), alors que `mcp.md:122` la réserve au mode natif ;
- `docs/user/mcp.md:109-120` montre deux cases, `:148` parle d'un mode natif « décoché », `:242` du « setup 1.0.1 » et `:337` du « candidat 1.0.1 » ;
- `docs/user/README.md:227` présente Docker comme une « option séparée » ;
- `docs/user/production-installation.md:40`, `:219` et `:423` citent la racine des projets Docker ; sa section 5 et le `README.md` racine décrivent déjà le bon choix.

## Décisions

- **D1.** [Décision] Pas de gate : une phrase fausse se réécrit de trop de façons pour une règle littérale, et l'installateur a déjà ses contrôles. L'exigence se vérifie par `git grep` et relecture.
- **D2.** [Décision] La source décrite est le modèle de l'installateur au HEAD, relu page par page ; l'installateur n'est pas exécuté.
- **D3.** [Décision] Le titre de section de `mcp.md` perd son numéro de version. Un lien vers son ancienne ancre serait signalé par le contrôle des liens.

## Diagrammes

Non applicable : aucun composant, flux ni comportement ne change.

## Vérification

Les commandes `git grep` des scénarios, `python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check`, `python scripts/docs/check-capability-dossiers.py`, `openspec validate --all --strict` et `python .claude/scripts/run_gates.py --fast` ; la série complète des gates est lancée en fin de sprint, sur le résultat intégré. Non vérifié : l'écran réel d'un installateur construit.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `distribution-docker` › Le guide utilisateur décrit un seul backend MCP actif et aucune racine des projets | Choix du backend | D1, D2 | 1.1, 1.2 | `git grep` du scénario : 3 lignes au commit `a0c71aeaf`, aucune après ; section « Configuration automatique depuis `setup.exe` » de `docs/user/mcp.md` et section 4 de `docs/user/README.md`, relues contre `packaging/windows/minos-installer.iss.template:1323-1334` et `:1448-1462` |
| idem | Racine des projets | D1 | 1.1, 1.3 | `git grep` du scénario : 3 lignes au commit `a0c71aeaf`, aucune après ; section « Projets du runtime Docker » de `docs/user/production-installation.md` |
| idem | Migration d'un ancien runtime | D1 | 1.3 | `docs/user/docker-runtime.md`, section « Mise à jour d'une installation qui montait une racine », non modifiée |

Preuves manquantes : l'écran d'un installateur construit n'a pas été observé, et aucun test automatique ne garde ces phrases (D1).

## Pour le suivi de l'audit

| Constat | Statut à reporter | Preuve |
|---|---|---|
| AUD-DOC-02 | Implémenté par `decrire-le-choix-exclusif-du-backend-mcp` ; à dire « archivé » une fois l'archivage fait | `docs/user/mcp.md` (« Configuration automatique depuis `setup.exe` »), `docs/user/README.md` (section 4), `docs/user/production-installation.md` (« Projets du runtime Docker ») ; les deux `git grep` des scénarios ne rendent rien |

## Questions ouvertes

Aucune.
