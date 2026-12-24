# Design

**Profil :** court. Aucun service ni port ne change ; le seul comportement modifié est celui d'un script de banc lancé à la
main.

## Contexte

[Existant vérifié] au commit `85a989325` : deux services optionnels du fichier Compose connecté publient un port sur
`127.0.0.1`, `minos-explorer` (`MINOS_EXPLORER_PORT`, 8765 par défaut) et `minos-pgadmin` (`MINOS_PGADMIN_PORT`, 5050 par
défaut). Chaque profil s'active seul ou avec l'autre.

## Décisions

- **D1.** [Décision] Le scénario existant est précisé (« seul profil activé ») et un scénario couvre les deux profils ensemble. Écarté : retirer « seul port publié », qui garde pgAdmin d'ouvrir un autre port.
- **D2.** [Décision] `prepare-corpus.ps1` compare les chemins avec leur séparateur final : le dépôt et ses sous-dossiers sont refusés, un voisin de même préfixe est accepté.
- **D3.** [Décision] La recherche d'un outil ignore l'absence de son dossier : le contrôle qui suit donne le message d'aide. Un dossier présent mais illisible donne le même message.

## Diagrammes

Non applicable : profil court. La vue de déploiement du dossier `distribution-docker` montre déjà les deux ports.

## Vérification

`python scripts/install/test_mcp_lifecycle_pgadmin.py`, `python .claude/scripts/run_gates.py`. Pour le script : les six cas
d'une copie exécutée dans un faux dépôt, avant et après correction.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `distribution-docker` › pgAdmin est un service optionnel publié sur la seule boucle locale | pgAdmin activé, pgAdmin et explorateur activés | D1 | 1.1, 1.2 | `scripts/install/test_mcp_lifecycle_pgadmin.py` (`test_compose_resolves_one_loopback_port_with_the_profile`, `test_compose_resolves_one_loopback_port_per_optional_service`) |

## Questions ouvertes

Aucune.
