# Proposal

## Why

`scripts/release/qualify-offline-install.ps1` sait prouver qu'une machine sans réseau installe MINOS et indexe un projet TypeScript. Mais quand il réussit, il affiche le chemin de la preuve puis la supprime, sauf avec `-Keep`, et la procédure écrite pour le propriétaire ne passe pas cette option. La preuve ne dit pas non plus de quel paquet elle parle. L'essai réseau coupé n'a jamais été fait, alors que la page d'installation affirme déjà le résultat.

## What Changes

Type : outillage, avec un essai manuel. Partie touchée : « Distribution ».

- La preuve est écrite hors du dossier jetable et survit au nettoyage, quel que soit le verdict.
- Elle identifie le paquet (nom, version, SHA-256), la date, le système et le verdict, sans chemin du poste.
- Une répétition réseau joignable porte son propre verdict et son propre code de sortie.
- La documentation dit ce qui est établi aujourd'hui ; elle n'affirme le critère qu'avec un relevé daté.
- L'essai réseau coupé reste au propriétaire, après la fusion ; d'ici là, les documents disent « outil prêt, essai à faire ».

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `chaine-de-livraison` : deux exigences ajoutées.

## Hors périmètre

- Lancer cet essai en CI, ou dans un conteneur Windows sans réseau : non vérifié, et l'AppContainer pourrait n'y pas fonctionner.
- L'option `--offline` évoquée par BE-0065.
- Les indexeurs autres que scip-typescript : scip-java est bloqué sous Windows natif (SEC-0074), les autres ne sont pas livrés.
- La conformité de `network-observer.ps1` et de `qualify-seeding-container.ps1`, inchangés.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Sur `PASS`, le dossier qui contient `evidence.json` est supprimé sans `-Keep` | [Existant vérifié] | `scripts/release/qualify-offline-install.ps1:267`, `:275-279` |
| La preuve ne contient que le nom, le résultat et le détail de chaque contrôle | [Existant vérifié] | même fichier, `:54-55`, `:267` |
| Une répétition réussie sort en code 0, comme une qualification | [Existant vérifié] | même fichier, `:269-274` |
| L'essai réseau coupé n'est pas fait | [Existant vérifié] | `docs/project/audits/archive/2026-09/S23-SUIVI.md`, « Reste à faire » ; aucun relevé trouvé depuis |
| La page d'installation dit le critère « rempli tel quel » | [Existant vérifié] | `docs/user/production-installation.md`, tableau « Ce que le poste doit avoir » |
| ADR-0040 est remplacé par BE-0065 | [Existant vérifié] | `docs/architecture/adr/`, BE-0065 |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** : aucune du produit. Le code de sortie d'une répétition réussie passe de 0 à 3 ; aucun script ni workflow du dépôt n'appelle cet outil. Une répétition en échec garde désormais son dossier jetable.
- **ADR** : aucun nouveau ; BE-0065 s'applique.
- **Gates à rejouer** : `scripts/quality/check-twin-script-functions.py` (fonctions d'assertion copiées dans le nouveau test, à déclarer dans `TWINS`) et son auto-test, `scripts/docs/check-capability-dossiers.py`.
- **Plateformes** : la qualification est propre à Windows ; le test de ses fonctions tourne sous Windows PowerShell 5.1 et PowerShell 7, y compris sous Linux.
- **Documentation durable et diagrammes** : dossier `chaine-de-livraison.md` et pages citées au design.
- **Autres changements** : `reconcilier-l-etat-du-projet-et-le-registre-des-risques` et `citer-les-adr-en-vigueur-dans-l-architecture` peuvent toucher les mêmes pages ; le second intégré reprend le texte du premier.

## Questions ouvertes

Aucune. La date de l'essai appartient au propriétaire.
