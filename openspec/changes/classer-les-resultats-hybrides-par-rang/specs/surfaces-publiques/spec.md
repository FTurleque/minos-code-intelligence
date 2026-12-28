## ADDED Requirements

### Requirement: Le profil de classement hybride est le même et visible sur chaque surface
Pour un même profil, une même requête et une même limite, le MCP, la CLI, l'API Java et l'export NEXUS SHALL rendre les mêmes documents hybrides, dans le même ordre, avec le même score et le même `rankingMode`. `minos hybrid status` SHALL rendre le profil appliqué dans `rankingProfile`. Aucun champ existant SHALL être retiré ni renommé.

#### Scenario: Même classement sur quatre surfaces
- **GIVEN** un projet indexé et le profil `rank-fusion`
- **WHEN** la même requête passe par `minos_hybrid_search`, `minos ide hybrid-search`, l'API Java et l'export NEXUS
- **THEN** les clés stables, les scores et `rankingMode` sont identiques

#### Scenario: Profil visible sans requête
- **GIVEN** `MINOS_HYBRID_RANKING_PROFILE` absent
- **WHEN** `minos hybrid status <projet> --format json` est exécuté
- **THEN** `rankingProfile` porte le profil par défaut

#### Scenario: Champs conservés
- **GIVEN** la réponse de `minos_hybrid_search` avant ce changement
- **WHEN** la même requête est exécutée sous chacun des deux profils
- **THEN** chaque champ d'avant est présent, sous le même nom et du même type
