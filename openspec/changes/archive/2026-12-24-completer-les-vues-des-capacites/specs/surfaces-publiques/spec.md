## MODIFIED Requirements

### Requirement: Tout échec d'ouverture de l'API Java est une erreur publique classée et redactée
Toute exception levée à l'ouverture d'une façade de l'API Java SHALL être traduite en `MinosApiException` : erreur de configuration en requête invalide, état indisponible en indisponibilité, erreur d'E/S en échec d'E/S, toute autre exception en échec d'exécution. Le message MUST passer par la politique de redaction publique et l'erreur MUST NOT exposer de cause interne.

#### Scenario: Backend de stockage inconnu
- **WHEN** la configuration désigne un backend de stockage non supporté et qu'un appelant ouvre une façade de l'API Java
- **THEN** il reçoit une `MinosApiException` de requête invalide, et non une exception d'exécution brute

#### Scenario: Racine de composition absente ou ambiguë
- **WHEN** l'ouverture échoue parce que la racine de composition est absente ou ambiguë
- **THEN** l'appelant reçoit une `MinosApiException` d'indisponibilité

#### Scenario: Exception imprévue
- **WHEN** l'ouverture lève une exception d'exécution qui n'est ni une valeur refusée ni un état indisponible
- **THEN** l'appelant reçoit une `MinosApiException` de code `EXECUTION_FAILURE`, sans cause interne

#### Scenario: Valeur de configuration sensible
- **WHEN** la valeur de configuration fautive ressemble à un chemin ou à un secret
- **THEN** le message public ne recopie pas cette valeur

#### Scenario: Les trois façades
- **WHEN** l'ouverture échoue pour une façade principale, multi-dépôts ou de plateforme de providers
- **THEN** les trois rapportent la même classe d'erreur publique

#### Scenario: Aucune ressource conservée
- **WHEN** l'ouverture échoue
- **THEN** l'application partiellement ouverte est fermée et aucune ressource n'est conservée
