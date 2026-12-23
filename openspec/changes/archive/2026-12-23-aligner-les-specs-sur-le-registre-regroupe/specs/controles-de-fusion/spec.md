## MODIFIED Requirements

### Requirement: Un check exigé peut toujours rendre un verdict
`check-ci-wiring.py` SHALL refuser un contexte exigé dont le workflow est déclenché par `pull_request` avec un filtre `paths:` ou `paths-ignore:`, car un tel check resterait en attente sur toute PR hors filtre. Un `if:` de niveau job SHALL rester admis. Une cible introuvable SHALL être un échec et jamais « rien à vérifier » (`docs/developer/milestone-artifacts.md`).

#### Scenario: Workflow filtré par chemins
- **WHEN** le workflow d'un contexte exigé déclare `paths:` sous `pull_request`
- **THEN** `check-ci-wiring.py` se termine avec le code 1 et nomme le workflow et le filtre

#### Scenario: Job renommé
- **WHEN** le `name:` du job `invariants` change sans que la liste soit mise à jour
- **THEN** `check-ci-wiring.py` se termine avec le code 1 sur le contexte `Static invariants (single run)`

#### Scenario: Workflow introuvable
- **WHEN** le workflow déclaré pour un contexte n'existe pas
- **THEN** la commande se termine avec le code 1 (jamais 0)
