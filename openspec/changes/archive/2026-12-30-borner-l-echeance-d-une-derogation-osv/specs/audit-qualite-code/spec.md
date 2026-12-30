## MODIFIED Requirements

### Requirement: La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile
La veille hebdomadaire SHALL échouer quand une dérogation d'un `osv-scanner.toml` arrive à échéance dans 21 jours ou moins, échoit à plus de 180 jours, ou quand OSV ne rend plus son avis pour aucune version des verrous de son dossier. Sa sortie SHALL nommer le fichier, l'avis et la cause. Un service injoignable SHALL être un échec distinct d'une alerte, jamais lu comme « avis disparu ». Aucune de ces dates SHALL NOT faire échouer une pull request.

#### Scenario: Échéance à la borne
- **GIVEN** une dérogation dont l'avis est toujours rendu et dont l'échéance est dans exactement 21 jours
- **WHEN** `python scripts/quality/test_check_osv_waivers.py` lance la veille avec des réponses simulées
- **THEN** la veille échoue avec le code 1 et nomme le fichier, l'avis et la date

#### Scenario: Échéance au-delà de la borne
- **GIVEN** la même dérogation, dont l'échéance est dans 22 jours
- **WHEN** le même auto-test est exécuté
- **THEN** la veille réussit et liste la dérogation avec sa date

#### Scenario: Avis qui ne vise plus rien
- **GIVEN** des réponses simulées où l'avis n'est rendu pour aucune version des verrous du dossier, mais l'est pour un verrou d'un autre dossier
- **WHEN** le même auto-test est exécuté
- **THEN** la veille échoue avec le code 1 et dit de retirer la dérogation

#### Scenario: Service injoignable
- **GIVEN** une interrogation qui échoue
- **WHEN** le même auto-test est exécuté
- **THEN** la veille se termine avec le code 2, dit qu'aucun verdict n'est rendu sur l'utilité des dérogations, affiche celles dont l'échéance est proche ou à plus de 180 jours et ne demande d'en retirer aucune

#### Scenario: Échéance à 180 jours
- **GIVEN** une dérogation dont l'avis est toujours rendu et dont l'échéance est dans exactement 180 jours
- **WHEN** le même auto-test est exécuté
- **THEN** la veille réussit

#### Scenario: Échéance au-delà de 180 jours
- **GIVEN** la même dérogation, dont l'échéance est dans 181 jours
- **WHEN** le même auto-test lance la veille, puis le gate sans le mode veille
- **THEN** la veille échoue avec le code 1 en nommant le fichier, l'avis et la date
- **AND** le gate sans le mode veille réussit sans interroger aucun service
