# Proposition

## Why

La feuille de route garde l'idée « Profils d'outils MCP : ne montrer à l'assistant que les outils utiles », sous condition d'une « mesure sur des tâches réelles » (`docs/project/governance/ROADMAP.md`, « Idées de fonctionnalités » ; étude d'octobre, tâches U6-01 à U6-03). [Existant vérifié] Le serveur publie 37 outils à chaque session. Mesurée au commit `7099ce05b`, la réponse `tools/list` pèse 34 112 octets, que beaucoup de clients placent dans le contexte de l'assistant à chaque session.

Le constat AUD-ARC-21 (information) note par ailleurs que le catalogue tient dans une seule classe et demande de la découper par famille au prochain travail sur les outils.

## What Changes

Type : fonctionnel, additif, avec un découpage interne sans effet visible. Partie touchée : Surfaces et contrats ; Distribution pour une étiquette d'image.

- `minos mcp` accepte `--tools <all|core>`. Le défaut reste `all` : sans l'option, rien ne change pour un client déjà configuré.
- `core` publie quinze outils, choisis pour qu'aucune description ne renvoie à un outil absent.
- Une valeur inconnue est refusée avant toute ouverture de `MINOS_HOME`.
- Avec le backend Docker, un conteneur trop ancien pour connaître l'option est refusé, au lieu d'ignorer le choix en silence.
- Le catalogue est découpé par famille d'outils (AUD-ARC-21), sans changer un octet de `tools/list`.
- La documentation décrit `core` sans le recommander : seule la mesure sur tâches réelles peut le faire.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : choix des outils au lancement du MCP (exigences ajoutées).

## Hors périmètre

- Les quatre profils de U6-01, un profil défini par l'utilisateur ou une liste d'outils à la carte.
- U6-02, réponses par références à dérouler : aucun besoin mesuré.
- Changer le catalogue pendant une session (`listChanged` reste faux).
- Écrire l'option dans les configurations gérées par l'installeur Windows.
- Ajouter, retirer ou renommer un outil ; réduire le texte des descriptions.
- Un contrôle d'accès : le choix allège le catalogue, il ne protège rien.

## Statut des informations

| Affirmation | Statut | Source |
|---|---|---|
| Une évolution de surface est additive | Exigence | ARCH-0016 |
| `tools/list` : 34 112 octets pour 37 outils, 16 341 pour les 15 de `core` | Existant vérifié, mesuré le 30 décembre 2026 | goldens `mcp-tools-list` et `mcp-core-tools` |
| Le gain pour l'assistant | Question | mesure U6-03, `NOT_RUN` sans budget du propriétaire |
| Deux valeurs, `all` par défaut | Proposition | design, D1 et D2 |

## Impact

- **Modules** : `minos-mcp`, `minos-cli`, `minos-app`.
- **Surfaces** : CLI et MCP, additives. API Java, IntelliJ et NEXUS inchangés.
- **ADR** : aucun nouveau ; une puce de DATA-0034 clarifiée, décision inchangée ; ARCH-0016 et ARCH-0017 respectés, ARCH-0042 pour l'entrée `ServiceLoader`.
- **Coût d'inversion** : une option publique et le sens du mot `core`.
- **Gates** : cinq scripts lisent le texte de `MinosMcpTools.java` et deux scopes JaCoCo le couvrent (liste dans le design).
- **Plateformes** : Windows et Linux. L'installeur Windows ne connaît pas `--tools` : selon le client, une entrée modifiée est conservée sans être gérée, réécrite sans le choix (Codex Desktop), ou conservée puis supprimée à la désinstallation. À documenter.
- **Documentation durable** : dossier `surfaces-publiques.md`, `docs/user/mcp.md`, `docs/user/cli.md`, `docs/developer/public-surfaces.md`, notes de version, ligne de la feuille de route.

### Dépendances et ordre

- **Après** `aligner-la-reference-publique-sur-le-catalogue`, qui corrige l'aide et les nombres d'outils que ce changement réécrit.
- **Après** tout changement actif qui modifie une description d'outil (`prouver-les-bornes-et-le-masque-des-sorties`, `classer-les-resultats-hybrides-par-rang`, `compacter-le-contexte-hybride`) et après `chercher-dans-la-documentation-et-la-configuration`, qui ajoute un 37e outil, hors de `core` ; pour ne découper le catalogue qu'une fois. Si l'un d'eux arrive après, il écrit dans les classes de familles, et le test de fermeture de `core` est rejoué.
- Indépendant de `documenter-minos-a-cote-du-mcp-d-intellij`, hors texte commun de `docs/user/mcp.md`.

## Questions ouvertes

- [Question] `core` mérite-t-il d'être recommandé, ou proposé par l'installeur ? À trancher par le propriétaire après la mesure U6-03 ; aucune exigence n'en dépend.
