# Design

**Profil :** complet, le verdict d'une veille change.

## Contexte

Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876` : `scripts/quality/check-osv-waivers.py` ne compare la date du jour à
l'échéance que pour la borne basse de 21 jours (fonction `close_expiries`), et la forme n'en juge aucune.

## Écarts

Aucun écart entre code, tests et specs : la durée maximale est une règle nouvelle.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | Quand une échéance fait-elle échouer la veille ? | Qualité et gouvernance | `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile | dossier `audit-qualite-code` |
| Composants | — | Non applicable : même script, même workflow | — | — | — |
| Séquence, Domaine, États, Persistance, Packages, Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucun type, format persisté, module, acteur ni service nouveau | — | — | — |

### Quand une échéance fait-elle échouer la veille ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile

```mermaid
flowchart TD
  D(["Jours restants avant l'échéance, date UTC"]) --> B{"21 ou moins ?"}
  B -->|"oui"| R["Alerte : à réévaluer"]
  B -->|"non"| H{"plus de 180 ?"}
  H -->|"oui"| L["Alerte : date à rapprocher"]
  H -->|"non"| OK(["Aucune alerte de date"])
```

Les deux alertes de date se connaissent sans réseau : elles sont aussi affichées quand OSV est illisible.

## Décisions

- **D1.** [Décision] 180 jours, borne comprise : 180 passe, 181 alerte (propriétaire, 2026-12-30).
- **D2.** [Décision] Alerte de la veille seulement. Écarté : un refus en pull request, qui dépendrait de la date du jour.

## Qualification des capacités

Qualifiée par l'auto-test à réponses et date simulées. L'exécution planifiée reste à constater après la fusion.

## Risques et compromis

- [Une date trop lointaine reste active jusqu'au lundi suivant] → voulu : la veille est hebdomadaire et ne bloque pas.

## Vérification

`python scripts/quality/test_check_osv_waivers.py` et `python scripts/quality/check-osv-waivers.py`.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `audit-qualite-code` (V7).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile | Échéance à la borne | vue d'activité | 1.1 | `test_an_expiry_in_exactly_21_days_is_an_alert` |
| même exigence | Échéance au-delà de la borne | vue d'activité | 1.1 | `test_an_expiry_in_22_days_is_listed_and_accepted` |
| même exigence | Avis qui ne vise plus rien | inchangé | 1.1 | `test_an_advisory_returned_only_for_a_lock_of_another_directory_is_to_be_removed` |
| même exigence | Service injoignable | D1 | 1.1 | `test_an_unreachable_service_still_shows_an_expiry_beyond_180_days` |
| même exigence | Échéance à 180 jours | D1 | 1.1 | `test_an_expiry_in_exactly_180_days_is_listed_and_accepted` |
| même exigence | Échéance au-delà de 180 jours | D1, D2 | 1.1 | `test_an_expiry_beyond_180_days_is_an_alert`, `test_an_expiry_beyond_180_days_never_fails_a_pull_request` |

## Questions ouvertes

Aucune.
