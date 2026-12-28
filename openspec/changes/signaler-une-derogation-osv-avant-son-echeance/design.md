# Design

**Profil :** complet, un gate et une étape de workflow sont ajoutés.

## Contexte

Suite de `reevaluer-les-derogations-osv` pour AUD-DEP-23. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Interrogation d'OSV par lots, pages comprises, avec un refus de toute réponse inexploitable | `scripts/quality/check-embedded-tools-advisories.py:211-226` (`fetch_json`), `:307-340` (`query_advisories`) |
| Codes de la veille : 0, 1 (alerte), 2 (service illisible) | `scripts/quality/check-embedded-tools-advisories.py`, `run` |
| Auto-test de la veille, sans réseau, dans `invariants` | `.github/workflows/pr-ci.yml:149` |
| Workflow hebdomadaire, un job, hors des contrôles exigés | `.github/workflows/embedded-tools-advisories.yml` |
| Squelette commun des gates, qui n'est pas lui-même un gate | `scripts/quality/gate_cli.py:1-20` |
| OSV-Scanner lit un fichier de dérogations par dossier de verrou | `docs/developer/supply-chain.md:185`, `:329` |

Cherché dans l'existant : la lecture de TOML est dans la bibliothèque standard (`tomllib`), la CI utilise Python 3.13. Aucun
script du dépôt ne lit les coordonnées d'un verrou npm ou Gradle pour OSV ; le verrou de scip-java a son propre lecteur, lié à une
table de groupes. OSV-Scanner v2.7.0 relève en interne ses dérogations inutilisées (`UnusedIgnoredVulns`), mais rien n'y signale
une échéance proche.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une dérogation du catalogue inutile ou échue fait échouer la veille ; celle d'un `osv-scanner.toml` non | `scripts/quality/check-embedded-tools-advisories.py`, `load_waivers` et `evaluate` | les `osv-scanner.toml` | ce changement |

## Exigences couvertes

`audit-qualite-code` › Une dérogation OSV mal formée est refusée à chaque pull request : D1, D2.
`audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile : D1, D3, D4, D5.

## Objectifs et non-objectifs

Objectif : une décision prise avant le blocage. Non-objectif : lire tous les formats de verrou que connaît OSV-Scanner.

## Responsabilités et frontières des composants

`check-osv-waivers.py` lit les dérogations et les verrous voisins. `osv_client.py` reçoit, sans changement de comportement, ce
que la veille du catalogue contient déjà pour parler à OSV : `Query`, `ServiceUnavailable`, `fetch_json`, `query_advisories` et
leurs constantes. Comme `gate_cli.py`, ce module n'est pas un gate et est exercé par les auto-tests des deux scripts.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, compatibilité : non applicables, le script lit des fichiers et rend un
verdict ; il n'écrit rien.

## Contrats d'interface

| Commande | Réseau | Codes |
|---|---|---|
| `python scripts/quality/check-osv-waivers.py [--root <dossier>]` | aucun | 0 conforme, 1 dérogation mal formée |
| `python scripts/quality/check-osv-waivers.py --watch [--root <dossier>]` | API OSV | 0 rien à signaler, 1 forme, échéance ou avis inutile, 2 service illisible |

Verrous lus : `*package-lock.json`, `gradle.lockfile`, `buildscript-gradle.lockfile`, `verification-metadata.xml`. Autres verrous :
non lus, déclarés dans la docstring ; un dossier qui n'a que ceux-là est refusé plutôt qu'accepté sans contrôle.

## Sécurité et isolation

Le script n'envoie à OSV que des noms et versions de paquets publics, déjà versionnés. Aucun secret, aucune permission de plus
que `contents: read`.

## Erreurs et reprise

Une forme invalide arrête la veille avant toute requête : un verdict partiel ressemblerait à un verdict complet. Code 2 : relancer
le workflow. Une échéance proche se signale chaque lundi jusqu'à la décision.

## Observabilité

La sortie liste chaque dérogation lue avec son fichier, son avis, sa date et son état, y compris en cas de succès.

## Performance et mesure

Moins de 450 coordonnées à interroger au HEAD, par lots, une fois par semaine. Aucun objectif chiffré.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui lit les dérogations, et quand ? | Qualité et gouvernance, Providers, Plugin IntelliJ | les deux exigences du delta | dossier `audit-qualite-code`, vue des contrôles complétée |
| Activité ou décision | flowchart (activité) | Quand la veille signale-t-elle une dérogation ? | Qualité et gouvernance | `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile | dossier `audit-qualite-code` |
| Contexte externe | — | Non applicable : le service OSV est déjà interrogé par la même veille ; il figure dans la vue de composants | — | — | — |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type public, statut, format écrit ni module | — | — | — |
| Cas d'utilisation, Déploiement | — | Non applicable : aucune commande produit, aucun processus déployé | — | — | — |

### Qui lit les dérogations, et quand ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les deux exigences du delta

```mermaid
flowchart LR
  subgraph gouv["Qualité et gouvernance"]
    inv["pr-ci.yml, invariants"]
    eta["embedded-tools-advisories.yml, chaque lundi"]
    cat["check-embedded-tools-advisories.py"]
    wai["check-osv-waivers.py (cible)"]
    cli["osv_client.py (cible)"]
  end
  subgraph files["Providers et Plugin IntelliJ"]
    toml["osv-scanner.toml"]
    lock["verrous du même dossier"]
  end
  osv[["API OSV"]]
  inv -.->|"forme seule"| wai
  eta --> cat
  eta -.->|"--watch"| wai
  wai -.-> toml
  wai -.-> lock
  cat -.-> cli
  wai -.->|"veille seulement"| cli
  cli -.-> osv
```

Trait plein : existant ; pointillé : ajouté. Une pull request ne dépend jamais du réseau ni de la date.

### Quand la veille signale-t-elle une dérogation ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile

```mermaid
flowchart TD
  D(["check-osv-waivers.py --watch"]) --> F{"Toutes les dérogations bien formées ?"}
  F -->|"non"| K1(["Code 1 : fichier et entrée"])
  F -->|"oui"| S{"OSV répond pour toutes les coordonnées ?"}
  S -->|"non"| K2(["Code 2 : aucun verdict"])
  S -->|"oui"| E{"Échéance dans 21 jours ou moins ?"}
  E -->|"oui"| A["Alerte : à réévaluer"]
  E -->|"non"| V{"Avis rendu pour un verrou du dossier ?"}
  A --> V
  V -->|"non"| R["Alerte : à retirer"]
  V -->|"oui"| N{"Autre dérogation ?"}
  R --> N
  N -->|"oui"| E
  N -->|"non"| B{"Une alerte au moins ?"}
  B -->|"oui"| K3(["Code 1 : fichier, avis, cause"])
  B -->|"non"| OK(["Code 0 : dérogations listées"])
```

Les deux causes se cumulent : une dérogation à la fois proche de son échéance et inutile donne les deux messages.

## Décisions

- **D1.** [Proposition] Un script à deux modes, appelé par la veille existante. Écartés : un second workflow planifié ; étendre `check-embedded-tools-advisories.py`, dont l'exigence et la table ne parlent que du catalogue.
- **D2.** [Proposition] La forme se juge à chaque PR, la date jamais. Une échéance passée fait déjà échouer `osv-scan` si l'avis est encore signalé.
- **D3.** [Proposition] Seuil de 21 jours, dans une constante : trois passages du lundi avant l'échéance.
- **D4.** [Proposition] Une dérogation est utile si OSV rend exactement son identifiant pour au moins une coordonnée des verrous de son dossier. OSV-Scanner compare l'identifiant à l'identique (`ShouldIgnore`, v2.7.0). Écarté : lire la plage de l'avis soi-même.
- **D5.** [Proposition] L'étape ajoutée au workflow porte `if: ${{ !cancelled() }}` : une alerte du catalogue ne doit pas cacher celle d'une dérogation.

## Qualification des capacités

Qualifié pour les quatre formes de verrou lues ; non supporté pour les autres, refusé.

## Risques et compromis

- [OSV-Scanner lit un verrou que le script ignore] → une dérogation utile serait dite inutile à tort ; la liste des verrous lus est écrite dans le message.
- [Déplacer du code de la veille existante] → son auto-test, inchangé dans ses cas, prouve le même comportement.

## Vérification

`python scripts/quality/test_check_osv_waivers.py`, `python scripts/quality/check-embedded-tools-advisories.py --self-test`, le gate sur
le dépôt, la veille lancée une fois à la main contre l'API réelle, puis `workflow_dispatch` après la fusion.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md` (« Traiter une alerte »), `docs/developer/quality-gates.md`, dossier `audit-qualite-code`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `audit-qualite-code` › Une dérogation OSV mal formée est refusée à chaque pull request | Dérogation incomplète ou trop large ; Fichier illisible ou sans verrou ; Échéance passée sur une pull request | D1, D2 | 2.1, 2.2 | à écrire : `scripts/quality/test_check_osv_waivers.py` |
| même exigence | Dépôt conforme | D1 | 2.3 | à écrire : étape du job `invariants` |
| `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile | Échéance à la borne ; Échéance au-delà de la borne | D3, vue d'activité | 3.1, 3.2 | à écrire : même auto-test |
| même exigence | Avis qui ne vise plus rien ; Service injoignable | D4, vue d'activité | 3.1, 3.2 | à écrire : même auto-test |

## Questions ouvertes

- [Question] Délai de 21 jours : recommandation de le garder ; le changer ne touche que la constante, l'exigence et ses deux scénarios de borne.
