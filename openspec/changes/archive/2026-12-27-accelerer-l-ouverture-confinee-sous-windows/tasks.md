## 1. Preuves avant correction

- [x] 1.1 Écrire les tests adverses de « L'ouverture confinée refuse un parent qui sort de la racine à tout niveau » dans `minos-engine`, à côté de `ConfinedFileOpenerWindowsJunctionTest` ; vérifier qu'ils passent sur le code actuel, puis, sur une copie sans les attributs des parents, que ceux dont la cible est dans la racine échouent (une cible hors de la racine reste refusée par le chemin réel du fichier) ; le scénario du nom court est sauté explicitement si le volume ne crée pas de noms 8.3 ; un refus de confinement que seule la résolution des parents porterait arrête le change
- [x] 1.2 Rouge : test des deux compteurs de « Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin » ; vérifier qu'il échoue parce que le compte croît avec la profondeur

## 2. Correction

- [x] 2.1 Retirer la résolution des parents selon D1 et D2, Javadoc à jour ; vérifier par `./mvnw -B -ntp -pl minos-engine,minos-application -am test`, `python scripts/remediation/check-p0-p2.py`, `python scripts/architecture/check-private-io.py`, puis les mêmes tests sous WSL ; relecture de sécurité indépendante du diff, chaque remarque corrigée ou motivée dans le design
- [x] 2.2 Mesurer l'empreinte du même corpus avant et après sous Windows, comparer les deux empreintes (identiques) et consigner les durées dans le design

## 3. Documentation

- [x] 3.1 Reporter les vues et les preuves dans le dossier `stockage-prive-et-secrets.md`, corriger toute durée devenue fausse (`docs/user/mcp.md`) et compléter les notes de version ; vérifier par `python scripts/docs/check-capability-dossiers.py` et `python scripts/docs/check-current-docs.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [x] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `stockage-prive-et-secrets` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive accelerer-l-ouverture-confinee-sous-windows -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
