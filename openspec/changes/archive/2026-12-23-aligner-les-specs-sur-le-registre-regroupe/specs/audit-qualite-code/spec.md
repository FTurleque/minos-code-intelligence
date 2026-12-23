## MODIFIED Requirements

### Requirement: Les règles d'architecture obligatoires reprennent uniquement des décisions établies
Les règles d'architecture exécutées par défaut SHALL correspondre chacune à une décision acceptée du registre d'ADR et SHALL la citer, sous son numéro ou sous celui d'un ADR qu'elle remplace. Une règle sans décision établie SHALL rester opt-in.

#### Scenario: Règles établies évaluées par défaut
- **WHEN** `clean verify` exécute les tests de `minos-app`
- **THEN** sont vérifiés : aucun package compilé par deux modules (ADR 0044) ; aucun adaptateur vers l'application, la racine de composition, une surface ou l'assemblage (ADR 0042) ; l'application sans adaptateur, racine ni surface (ADR 0042) ; aucune surface vers la racine de composition, un adaptateur ou l'assemblage à la compilation (ADR 0042) ; le domaine sans dépendance interne et le moteur limité au domaine (ADR 0022) ; aucune classe n'utilise un module que son module ne déclare pas (ADR 0068 § 6)

#### Scenario: Violation d'une frontière établie
- **WHEN** une classe d'un adaptateur référence une classe de `minos-application`
- **THEN** `clean verify` échoue sur la règle correspondante et nomme la classe, la dépendance et l'ADR

#### Scenario: Usage d'un module non déclaré
- **WHEN** une classe utilise un module que son module atteint seulement par une dépendance transitive
- **THEN** `clean verify` échoue sur `everyModuleOnlyUsesItsAllowedModules`, qui liste tous les usages non déclarés de tous les modules (ADR 0068 § 6)
