## ADDED Requirements

### Requirement: La mémoire d'une lecture de source suit sa taille et non son nombre de lignes
La lecture d'un extrait ou d'une plage d'une source SHALL NOT créer d'objet par ligne du fichier. Tout fichier admis par la limite de taille SHALL être lu, quel que soit son nombre de lignes. Les numéros de ligne, le contenu, `truncated` et les totaux rendus SHALL rester ceux d'une lecture ligne à ligne, pour les fins de ligne `\n`, `\r\n` et `\r`.

#### Scenario: Fichier à la taille maximale fait de lignes courtes
- **GIVEN** un fichier de 16 Mio fait de lignes très courtes, et une JVM fille dont le tas ne suffirait pas à un objet par ligne
- **WHEN** une plage de sa fin est lue dans cette JVM
- **THEN** la plage est rendue avec ses numéros de ligne et le total exact de lignes

#### Scenario: Fichier au-delà de la taille maximale
- **GIVEN** un fichier de 16 Mio plus un octet
- **WHEN** une plage est lue
- **THEN** la lecture est refusée comme avant ce changement

#### Scenario: Fins de ligne et cas limites
- **GIVEN** un même texte écrit avec `\n`, `\r\n`, `\r`, puis un mélange des trois, avec et sans fin de ligne finale, ainsi qu'un fichier vide et un fichier d'une seule fin de ligne
- **WHEN** chaque plage et chaque extrait possible est lu
- **THEN** le résultat est égal à celui d'une lecture de référence par `BufferedReader.readLine`, champ par champ

#### Scenario: Caractères hors ASCII et séquences invalides
- **GIVEN** un fichier qui contient des caractères de deux, trois et quatre octets et une séquence UTF-8 invalide
- **WHEN** un extrait est lu
- **THEN** le contenu, `estimatedTokens` et `totalFileTokens` sont ceux de la lecture de référence
