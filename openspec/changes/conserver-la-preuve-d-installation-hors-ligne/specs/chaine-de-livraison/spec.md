## ADDED Requirements

### Requirement: La qualification hors ligne conserve une preuve rattachée au paquet
Toute exécution de la qualification hors ligne qui a commencé SHALL écrire une preuve hors de son dossier jetable et la conserver après le nettoyage. La preuve SHALL porter le nom, la version et le SHA-256 du paquet, la date, la version du système, le verdict et chaque contrôle. Elle SHALL NOT contenir de chemin du poste ni de nom de compte. Une preuve impossible à écrire SHALL faire échouer la qualification.

#### Scenario: Succès sans option
- **GIVEN** un réseau injoignable et une exécution réussie sans demander de garder le dossier jetable
- **WHEN** le script se termine
- **THEN** le dossier jetable est supprimé, la preuve existe au chemin affiché, et son SHA-256 est celui du paquet

#### Scenario: Contrôle en échec
- **GIVEN** un réseau injoignable et une exécution où un contrôle échoue
- **WHEN** le script se termine
- **THEN** la preuve porte le verdict d'échec et le contrôle concerné, le dossier jetable est gardé et le code de sortie est 1

#### Scenario: Dossier jetable impossible à créer
- **GIVEN** un réseau injoignable et un dossier jetable qui ne peut pas être créé
- **WHEN** la qualification est lancée
- **THEN** la preuve porte le verdict d'échec et le code de sortie est 1

#### Scenario: Deux exécutions du même paquet
- **GIVEN** une preuve déjà écrite pour ce paquet
- **WHEN** la qualification est exécutée de nouveau
- **THEN** une seconde preuve est écrite et la première est inchangée

#### Scenario: Preuve impossible à écrire
- **GIVEN** un dossier de preuves qui n'est pas inscriptible
- **WHEN** tous les contrôles réussissent
- **THEN** le script n'annonce pas de succès, garde le dossier jetable et sort en code 1

#### Scenario: Chemins retirés
- **GIVEN** un contrôle dont le détail cite le dossier jetable, le profil de l'utilisateur ou le dossier du paquet
- **WHEN** la preuve est écrite
- **THEN** ces chemins y sont remplacés par des étiquettes

### Requirement: Une répétition en ligne ne vaut jamais qualification hors ligne
Quand le réseau est joignable et que la répétition est autorisée, la preuve SHALL porter un verdict de répétition, distinct du succès, et le script SHALL sortir par un code distinct de celui d'une qualification réussie. Quand le réseau est joignable sans cette autorisation, le script SHALL s'arrêter avant toute installation, sans écrire de preuve.

#### Scenario: Répétition réussie
- **GIVEN** un réseau joignable et la répétition autorisée
- **WHEN** tous les autres contrôles réussissent
- **THEN** la preuve porte `REHEARSAL`, le code de sortie est 3 et le dossier jetable est supprimé, sauf demande de le garder

#### Scenario: Répétition en échec
- **GIVEN** un réseau joignable, la répétition autorisée et un autre contrôle en échec
- **WHEN** le script se termine
- **THEN** la preuve porte `REHEARSAL` et le contrôle en échec, le code de sortie est 1 et le dossier jetable est gardé

#### Scenario: Réseau joignable sans autorisation
- **GIVEN** un réseau joignable et aucune autorisation de répéter
- **WHEN** le script est lancé
- **THEN** il annonce que la qualification n'a pas été faite, n'installe rien, n'écrit aucune preuve et sort en code 2
