## ADDED Requirements

### Requirement: Le guide utilisateur décrit un seul backend MCP actif et aucune racine des projets
`docs/user/mcp.md`, `docs/user/production-installation.md` et `docs/user/README.md` SHALL décrire un choix exclusif entre MCP natif, MCP Docker et aucune configuration, avec un point d'entrée unique pour les clients IA. Ils SHALL NOT présenter les deux backends comme actifs ensemble ni annoncer une racine des projets Docker à choisir ou à conserver.

#### Scenario: Choix du backend
- **GIVEN** `docs/user/mcp.md`
- **WHEN** un utilisateur lit la section sur la configuration par l'installateur
- **THEN** il y trouve les trois options de l'écran « Mode MCP » et la phrase qu'un seul backend est actif à la fois
- **AND** `git grep -n "activés simultanément\|mode natif est décoché\|option séparée" -- docs/user` ne rend rien

#### Scenario: Racine des projets
- **GIVEN** `docs/user/production-installation.md`
- **WHEN** `git grep -niE "racines? (des )?projets|racines et identité" -- docs/user/production-installation.md` est exécuté
- **THEN** la commande ne rend aucune ligne qui annonce une racine à choisir ou à conserver
- **AND** le guide renvoie à l'exposition projet par projet

#### Scenario: Migration d'un ancien runtime
- **GIVEN** `docs/user/docker-runtime.md`, qui décrit la migration d'un runtime montant une racine
- **WHEN** les pages sont corrigées
- **THEN** cette description reste
