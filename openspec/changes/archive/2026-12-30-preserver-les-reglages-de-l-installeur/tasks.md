## 1. Conserver les réglages et le stockage

- [x] 1.1 « L'installeur conserve les réglages qu'il ne gère pas » : tests rouges dans `test_runtime_settings_storage.py`, puis `Get-PreservedPropertiesLines` dans les trois écrivains, déclarée dans `TWINS` ; 14 tests verts sous Windows PowerShell 5.1 et `pwsh`
- [x] 1.2 « Le stockage ne change que par un choix explicite », dossier natif : `-StorageBackend` sans valeur par défaut ; même suite verte
- [x] 1.3 Même exigence, dossier Docker : stockage géré reconduit, base non gérée refusée, fichier rétabli sur échec ; `test_docker_script_contexts.py` passe un choix explicite dans son harnais (16 tests verts)
- [x] 1.4 Installeur : stockage transmis depuis une page affichée seulement ; `verify-installer-template.ps1` vert, gabarit rendu compilé par ISCC
- [ ] 1.5 **(manuelle)** Mettre à jour une installation réelle avec un réglage ajouté à la main
- [x] 1.6 Relecture sécurité : mot de passe en clair géré comme le stockage, noms de la base gérée transmis, copie sur disque, engagement au marqueur, lecture décodée ; tests rouges puis 20 verts sous les deux PowerShell

## 2. Documentation

- [x] 2.1 Pages `docs/user/`, notes de version et dossier `installeur-windows`

## 3. Clôture

- [x] 3.1 Matrice de traçabilité relue ; `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py --fast`
