# Design

**Profil :** complet, des scripts et le gabarit de l'installeur changent de comportement.

## Contexte

Motivation : voir `proposal.md`. Partie touchée : Distribution (`scripts/install`, `docker/scripts`, `packaging/windows`). Windows seulement.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| Le dossier natif est réécrit avec les seules clés de l'installeur | `scripts/install/configure-runtime-settings.ps1` (`Write-Properties`) |
| La configuration Docker remet le fichier à `local` avant le workflow de base | `docker/scripts/configure-docker-mcp.ps1` (`$BaseProperties`) |
| Les services gérés le réécrivent, avec restauration sur échec | `docker/scripts/configure-m30-docker-services.ps1` (`Write-MinosProperties`, `Restore-RuntimeStateSnapshot`) |
| Le mode Standard transmettait toujours `local` | `packaging/windows/minos-installer.iss.template` (`EffectiveStorageBackend`) |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La documentation annonçait le remplacement du fichier | `docs/user/configuration.md` | décision du propriétaire | Page mise à jour |

## Exigences couvertes

- installeur-windows › L'installeur conserve les réglages qu'il ne gère pas : D1.
- installeur-windows › Le stockage ne change que par un choix explicite : D2, D3.

## Objectifs et non-objectifs

Objectif : un passage de l'installeur ne perd aucun réglage qu'il n'a pas demandé. Non-objectif : valider les réglages ajoutés.

## Responsabilités et frontières des composants

L'installeur dit s'il y a un choix ; chaque script relit le fichier qu'il écrit. Un script livré n'importe pas de bibliothèque : la lecture est une fonction recopiée, gardée par `check-twin-script-functions.py`.

## Modèle de domaine et invariants

Non applicable : aucun type.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable : aucun état nouveau.

## Contrats d'interface

`-StorageBackend` admet `''` (défaut, aucun choix), `local` ou `postgresql`, sur `configure-runtime-settings.ps1`, `switch-mcp-backend.ps1` et `configure-docker-mcp.ps1`.

## Persistance et intégrité

Même format. Les clés gérées viennent d'abord, les lignes conservées ensuite, en UTF-8 sans BOM.

## Transactions, concurrence et idempotence

Un second passage donne le même fichier. La configuration Docker rétablit le fichier trouvé quand elle échoue avant l'enregistrement, au passage suivant si le script est tué ; les services gérés gardent leur restauration.

## Sécurité et isolation

La copie du fichier, qui peut porter un mot de passe, est restreinte à l'utilisateur avant d'être écrite. Les droits d'un fichier existant sont conservés par la réécriture. Les messages de refus ne portent aucun chemin.

## Erreurs et reprise

Fichier non UTF-8 ou trop grand : échec avant écriture. Base Docker non gérée sans choix : refus, avec les deux choix nommés.

## Observabilité

Le script annonce le stockage retenu.

## Performance et mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune migration. Une installation antérieure du programme remplace de nouveau le fichier.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | Non applicable : les mêmes scripts, voir la vue V3 du dossier | | | | |
| Séquence nominale et refus | Non applicable : la vue d'activité la remplace (script) | | | | |
| Activité ou décision | flowchart (activité) | Quel stockage et quelles lignes écrit un passage ? | Distribution | les deux | dossier `installeur-windows` |
| Domaine | Non applicable : aucun type | | | | |
| États | Non applicable : aucun état nouveau | | | | |
| Persistance | Non applicable : même format de propriétés | | | | |
| Packages | Non applicable : hors du reactor | | | | |
| Cas d'utilisation | Non applicable : aucune commande nouvelle | | | | |
| Déploiement | Non applicable : aucun artefact ni processus ajouté | | | | |
| Contexte externe | Non applicable : aucun système nouveau | | | | |

### Quel stockage et quelles lignes écrit un passage de l'installeur ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : « Le stockage ne change que par un choix explicite », « L'installeur conserve les réglages qu'il ne gère pas »

```mermaid
flowchart TD
  A["passage sur un minos.properties"] --> L{"fichier lisible par MINOS ?"}
  L -->|"non"| R["refus, fichier inchangé"]
  L -->|"oui, ou absent"| C{"stockage choisi ?"}
  C -->|"oui"| E["clés de stockage remplacées"]
  C -->|"non"| D{"base gérée par Docker ?"}
  D -->|"dossier natif, oui"| N["local"]
  D -->|"dossier Docker, oui"| K["services gérés reconduits"]
  D -->|"dossier Docker, base non gérée"| R
  D -->|"sinon"| G["stockage enregistré, ou local sans fichier"]
  E --> W["écrire les clés gérées puis les lignes conservées"]
  N --> W
  K --> W
  G --> W
```

Les clés que l'écrivain ne gère pas ne passent par aucune de ces branches : elles sont recopiées.

## Décisions

### D1 — Recopier les lignes non gérées, sans réécrire les propriétés

[Décision] La fonction `Read-PropertiesEntries` lit clés et valeurs comme `java.util.Properties` ; la conservation et la lecture du stockage en partent. Écarté : charger puis réécrire toutes les propriétés, qui perd commentaires et forme.

### D2 — Un choix explicite est une page affichée ou un paramètre

[Décision] Mode avancé non silencieux dans l'installeur, `-StorageBackend` pour un script. Écarté : comparer avec la valeur enregistrée au registre, qui ignore une modification à la main.

### D3 — Refuser une base Docker non gérée sans choix

[Proposition] Les services gérés remplaceraient son adresse ; le refus ne modifie rien. Écarté : la remplacer en silence, ou la conserver dans un runtime qui ne la configure pas.

### D4 — Une copie sur disque, restaurée au démarrage

[Décision] La configuration Docker copie le fichier à côté de lui, droits réduits à l'utilisateur, avant de le neutraliser ; elle la retire quand le marqueur est écrit. Écarté : relire le stockage du marqueur, qui ne rend ni le compte ni le schéma. Compromis : une modification à la main faite entre un passage tué et le suivant est remplacée par la copie.

## Qualification des capacités

Partielle : les scripts sont exécutés sous Windows PowerShell 5.1 et `pwsh` ; le gabarit n'est vérifié que sur son texte et par compilation, jamais dans un installeur lancé. Linux : sans objet.

## Risques et compromis

- [Une mise à jour avancée d'un PostgreSQL externe redemande le mot de passe] → comportement inchangé ; la page est présélectionnée d'après le fichier.

## Vérification

`python scripts/install/test_runtime_settings_storage.py`, `python scripts/install/test_docker_script_contexts.py`, `python scripts/quality/test_check_twin_script_functions.py`, `verify-installer-template.ps1`. Essai d'un installeur réel : non fait.

## Documentation durable à mettre à jour

Dossier `installeur-windows` (vue, traçabilité), `docs/user/configuration.md`, `docs/user/production-installation.md`, `docs/user/docker-runtime.md`, `docs/user/troubleshooting.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| Conserve les réglages | Deux passages | D1 | 1.1 | `test_the_settings_added_by_hand_survive_two_passes` |
| Conserve les réglages | Fichier absent ou vide | D1 | 1.1 | `test_an_absent_or_empty_file_gives_local_storage` |
| Conserve les réglages | Services Docker gérés | D1 | 1.1 | `test_the_managed_services_writer_keeps_the_hand_settings` |
| Conserve les réglages | Fichier illisible refusé | D1 | 1.1 | `test_a_file_that_is_not_utf8_is_refused_and_left_as_it_is` |
| Choix explicite | PostgreSQL externe conservé | D2 | 1.2 | `test_without_an_explicit_choice_the_storage_is_kept` |
| Choix explicite | Retour à local choisi | D2 | 1.2 | `test_an_explicit_local_choice_removes_the_postgresql_keys_only` |
| Choix explicite | Base gérée hors du natif | D2 | 1.2 | `test_the_managed_docker_database_is_never_kept_in_the_native_home` |
| Choix explicite | Mise à jour du runtime Docker | D2 | 1.3 | `test_the_docker_configuration_keeps_the_managed_storage_and_the_hand_settings` |
| Choix explicite | Base Docker non gérée | D3 | 1.3 | `test_the_docker_configuration_refuses_to_replace_an_unmanaged_database` |
| Choix explicite | Échec de la configuration Docker | D3 | 1.3 | `test_a_failed_docker_configuration_restores_the_settings` |
| Choix explicite | Gabarit de l'installeur | D2 | 1.4 | `verify-installer-template.ps1` |
| Choix explicite | Mot de passe en clair | D1 | 1.6 | `test_a_password_in_clear_follows_the_storage`, `test_the_docker_writers_drop_a_password_in_clear` |
| Choix explicite | Noms de la base gérée | D2 | 1.6 | `test_the_managed_database_keeps_its_user_database_and_schema` |
| Choix explicite | Script tué pendant le workflow | D4 | 1.6 | `test_a_killed_configuration_is_repaired_by_the_next_one` |
| Choix explicite | Démarrage en échec après un choix local | D4 | 1.6 | `test_a_failed_start_after_a_local_choice_keeps_local` |
| Choix explicite | Stockage écrit avec des échappements | D1 | 1.6 | `test_the_storage_is_read_as_the_filter_reads_it` |

## Questions ouvertes

La recherche sémantique doit-elle suivre la même règle ? Recommandation : oui, par un changement suivant.
