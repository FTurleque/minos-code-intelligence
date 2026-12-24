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

### Preuves obtenues le 2026-12-24, sous Windows

| Contrôle | Résultat |
|---|---|
| `python scripts/install/test_mcp_lifecycle_pgadmin.py` | 42 tests, 0 échec, 1 sauté (refus d'un hôte autre que Windows) |
| `prepare-corpus.ps1` du commit `85a989325`, copie dans un faux dépôt, PowerShell 7 | dossier voisin de même préfixe refusé ; dossier d'outil absent : erreur de `Get-ChildItem`, sans l'aide |
| Le même script corrigé, PowerShell 7 et Windows PowerShell 5.1 | dépôt, sous-dossier et sous-dossier d'une autre casse refusés ; dossier voisin accepté ; aide affichée, dossier d'outil vide ou absent |
| `python .claude/scripts/run_gates.py` | 97 gates sur 97 |
| `openspec validate --all --strict` | 24 éléments valides, 0 en échec |
| `archgate check --base origin/main` | 10 règles sur 10 |

La préparation complète d'un corpus n'a pas été exécutée. L'exécution sous Linux reste à prouver par la CI.

## Questions ouvertes

Aucune.
