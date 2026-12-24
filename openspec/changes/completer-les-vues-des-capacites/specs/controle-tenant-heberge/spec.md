## MODIFIED Requirements

### Requirement: La lecture de l'audit et du plan de rétention exige la permission du rôle
Un membre dont le rôle n'accorde pas `AUDIT_READ` SHALL être refusé sur la lecture de la piste d'audit, et un membre sans `RETENTION_MANAGE` sur le plan de rétention, par une erreur d'autorisation. Conformément à SEC-0071, qui chaîne les mutations refusées et non les lectures, un refus en lecture SHALL NOT ajouter d'événement à la chaîne.

#### Scenario: VIEWER lisant l'audit
- **WHEN** un membre VIEWER demande la piste d'audit du tenant
- **THEN** la demande est refusée par une erreur d'autorisation qui nomme `AUDIT_READ`

#### Scenario: CONTRIBUTOR lisant le plan de rétention
- **WHEN** un membre CONTRIBUTOR demande le plan de rétention
- **THEN** la demande est refusée par une erreur d'autorisation qui nomme `RETENTION_MANAGE`

#### Scenario: AUDITOR
- **WHEN** un membre AUDITOR demande la piste d'audit puis le plan de rétention
- **THEN** la piste d'audit lui est rendue et le plan de rétention lui est refusé

### Requirement: Les refus chaînés sont bornés en octets
Le système SHALL ne chaîner un refus que si les octets estimés de tous les refus chaînés, lui compris,
ne dépassent pas le quart de la limite d'octets du magasin, et SHALL chaîner au plus 10 refus par minute, par
tenant et par membre, dans un même processus. Au-delà, le refus MUST rester appliqué, journalisé et livré en non chaîné, sans
modifier l'état persistant du tenant.

#### Scenario: Rafale de refus sous une limite d'octets basse
- **WHEN** un membre VIEWER enchaîne des centaines de refus à identifiants longs sur un magasin à limite d'octets basse
- **THEN** chaque appel lève un refus d'autorisation
- **AND** le propriétaire peut ensuite effectuer une mutation autorisée avec succès

#### Scenario: Refus au-delà du budget d'octets
- **WHEN** les refus déjà chaînés et le suivant dépassent ensemble le quart de la limite d'octets
- **THEN** le refus suivant est livré en non chaîné et journalisé
- **AND** la version et la chaîne persistantes du tenant ne changent pas

#### Scenario: Magasin sans limite déclarée
- **WHEN** le magasin ne déclare aucune limite d'octets
- **THEN** seuls le budget en nombre de refus et le débit par membre s'appliquent

#### Scenario: Débit d'un membre dépassé
- **GIVEN** un membre dont 10 refus ont été chaînés dans la dernière minute
- **WHEN** une nouvelle action lui est refusée
- **THEN** le refus est appliqué et livré en non chaîné, et la chaîne persistante ne change pas

#### Scenario: Rétention après saturation
- **WHEN** des refus ont consommé tout le budget d'octets de refus
- **THEN** la définition et l'application d'une rétention par un propriétaire restent possibles
