**Profil :** complet — un script de qualification change de sortie et de code.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Distribution » (`scripts/release`).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, par lecture ; le script n'a pas été exécuté pour ce changement.

| Fait | Preuve |
|---|---|
| Le dossier de travail contient l'installation, le `MINOS_HOME` et la preuve | `scripts/release/qualify-offline-install.ps1:7-8`, `:121-125` |
| Sans `-AllowOnline`, un réseau joignable arrête le script en code 2 avant de créer ce dossier | même fichier, `:106-113`, `:121` |
| Les détails viennent en partie des sorties de MINOS et de messages d'exception | même fichier, `:208`, `:213`, `:219`, `:258-260` |
| `network-observation.json` décrit aussi des connexions d'autres processus du poste | même fichier, `:239`, `:255` |
| Les verdicts et le nettoyage sont écrits en fin de script | même fichier, `:266-283` |
| Le modèle « fonctions chargées par un script, testées en 5.1 et 7 » existe | `scripts/release/release-signature.ps1`, `test-release-signature.ps1` ; `pr-ci.yml`, « Release signature guard and manifest state tests » |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Critère présenté comme rempli, essai non fait | `docs/user/production-installation.md`, ligne TypeScript | `docs/project/audits/archive/2026-09/S23-SUIVI.md`, « Reste à faire » | Texte corrigé (2.1), essai demandé au propriétaire, après la fusion |
| Une exception à la création du dossier jetable ou à l'ouverture du port témoin sort du script sans preuve | `scripts/release/qualify-offline-install.ps1:121-132`, avant le `try` | exigence « Toute exécution qui a commencé » | `try` élargi (1.2) |
| La feuille de route renvoie à un ADR remplacé | `docs/project/governance/ROADMAP.md:283` | BE-0065 | Tâche 2.1 |

## Exigences couvertes

- chaine-de-livraison › La qualification hors ligne conserve une preuve rattachée au paquet : D1, D2, D3.
- chaine-de-livraison › Une répétition en ligne ne vaut jamais qualification hors ligne : D4.

## Objectifs et non-objectifs

Objectif : qu'un essai fait une fois laisse une preuve utilisable. Non-objectif : ajouter des contrôles à la qualification.

## Responsabilités et frontières des composants

- `scripts/release/offline-evidence.ps1` (nouveau) : verdict, code de sortie, identité du paquet, retrait des chemins, écriture de la preuve. Aucune action sur le réseau ni sur l'installation.
- `qualify-offline-install.ps1` : exécute les contrôles, puis appelle ces fonctions.

## Modèle de domaine et invariants

Non applicable : aucun type du produit. Invariant du script : `OFFLINE QUALIFICATION PASS` n'est affiché qu'après l'écriture de la preuve.

## Traitements et interactions

Voir la vue d'activité. Le SHA-256 du paquet est calculé avant l'installation ; la version est lue dans le nom `minos-<version>-windows-x64.zip`, et un nom d'une autre forme est refusé au lancement.

## États et transitions

Non applicable : trois verdicts terminaux, décrits par la vue d'activité.

## Contrats d'interface

- Nouveau paramètre `-EvidenceDirectory` ; défaut : `target/qualification/offline-install/` du dépôt, ignoré par Git.
- `-WorkDirectory` : un chemin qui existe déjà, même vide, est refusé au lancement, avant la sonde ; un dossier gardé ne sert donc pas deux fois. Comme `-EvidenceDirectory`, un chemin relatif part du dossier courant de l'appelant.
- Dossier jetable : supprimé pour les codes 0 et 3, sauf `-Keep` ; gardé pour tout code 1. Aujourd'hui une répétition en échec le supprime (`:272`), ce qui détruit le diagnostic.
- Codes : 0 qualification réussie, 1 échec, 2 non faite, 3 répétition réussie.

## Persistance et intégrité

Fichier `offline-<version>-<date UTC>-<suffixe aléatoire>.json`, écrit à côté puis renommé, jamais par-dessus un fichier existant :

| Champ | Contenu |
|---|---|
| `formatVersion` | `1` |
| `package` | `name`, `version`, `sha256` |
| `date` | instant UTC du début |
| `system` | version de Windows et de PowerShell |
| `verdict` | `PASS`, `FAIL` ou `REHEARSAL` |
| `checks` | nom, résultat et détail de chaque contrôle |

C'est un fichier d'outillage, lu par une personne ; il n'entre pas dans les formats persistés du produit.

## Transactions, concurrence et idempotence

Deux exécutions écrivent deux fichiers.

## Sécurité et isolation

La preuve peut être jointe à un dépôt public. Les racines connues (dossier jetable, dépôt, dossier du paquet, dossier temporaire, profil de l'utilisateur) sont remplacées par des étiquettes, sans tenir compte de la casse ni du sens des barres. Ce qui suit le dossier du paquet, le dossier temporaire ou le profil disparaît avec eux. Tout autre chemin absolu de Windows, partage réseau ou `/mnt/<lettre>` devient `{path}`, et le compte et le nom du poste ont aussi leur étiquette. Un dossier de preuves placé dans le dossier jetable est refusé au lancement. Le fichier d'observation du réseau reste dans le dossier jetable : il nomme d'autres programmes du poste ; le contrôle hors ligne des connexions externes ne donne donc que leur nombre.

## Erreurs et reprise

Une exécution a commencé dès que le réseau a été jugé : la création du dossier jetable et l'ouverture du port témoin entrent dans le `try`. Une exception donne alors un contrôle en échec ; elle donne donc une preuve `FAIL`, ou `REHEARSAL` et un code 1 si le réseau est joignable. Une preuve impossible à écrire donne un échec, dossier jetable gardé ; une preuve absente après le nettoyage, un échec aussi. Une interruption par Ctrl+C ne laisse pas de preuve.

Le réseau est sondé de nouveau après les contrôles : s'il est revenu, c'est un contrôle en échec. Un installeur qui sort en erreur, ou une observation demandée par `-ObserveNetwork` sans échantillon pendant l'essai ou en erreur, est aussi un contrôle en échec.

## Observabilité

Le chemin de la preuve est la dernière ligne affichée avant le verdict.

## Performance et mesure

Non applicable : une empreinte d'un fichier de quelques centaines de mégaoctets.

## Compatibilité, migration et retour arrière

La commande documentée reste valable. Seul le code d'une répétition réussie change. Retour arrière : revenir au script précédent.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | D'où vient la preuve, et où survit-elle ? | Distribution | chaine-de-livraison › La qualification hors ligne conserve une preuve rattachée au paquet | `docs/architecture/diagrams/capacites/chaine-de-livraison.md`, nouvelle vue |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un script ; la vue d'activité la remplace | | | |
| Activité ou décision | flowchart (activité) | Quel verdict et quel code pour chaque situation ? | Distribution | les deux exigences | même dossier, nouvelle vue |
| Domaine | classDiagram (UML) | Non applicable : aucun type du produit | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état tenu | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : un fichier d'outillage plat, décrit par le tableau de « Persistance et intégrité » | | | |
| Packages | flowchart (packages) | Non applicable : aucun module touché | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande du produit | | | |
| Déploiement | flowchart (déploiement) | Non applicable : le contenu du paquet et son installation ne changent pas | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### D'où vient la preuve, et où survit-elle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : chaine-de-livraison › La qualification hors ligne conserve une preuve rattachée au paquet

```mermaid
flowchart LR
  paquet["minos-VERSION-windows-x64.zip"] --> script["qualify-offline-install.ps1"]
  script --> jetable[("dossier jetable : installation, MINOS_HOME, observation réseau")]
  script --> fonctions["offline-evidence.ps1"]
  paquet -->|"SHA-256"| fonctions
  fonctions --> preuve["target/qualification/offline-install"]
  jetable -. "supprimé après un succès" .-> fin["rien"]
  test["test-offline-evidence.ps1"] --> fonctions
```

### Quel verdict et quel code pour chaque situation ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : chaine-de-livraison › La qualification hors ligne conserve une preuve rattachée au paquet ; Une répétition en ligne ne vaut jamais qualification hors ligne

```mermaid
flowchart TB
  z{"dossier jetable déjà présent ?"} -->|"oui"| y["refusée au lancement, contenu intact, aucune preuve, code 1"]
  z -->|"non"| a{"réseau joignable ?"}
  a -->|"oui"| b{"répétition autorisée ?"}
  b -->|"non"| x["non faite, aucune preuve, code 2"]
  b -->|"oui"| r["contrôles, verdict REHEARSAL"]
  a -->|"non"| c["contrôles, puis nouvelle sonde du réseau"]
  c --> d{"tous réussis ?"}
  d -->|"oui"| p["verdict PASS"]
  d -->|"non"| f["verdict FAIL"]
  r --> e{"preuve écrite ?"}
  p --> e
  f --> e
  e -->|"non"| k1["échec, dossier jetable gardé, code 1"]
  e -->|"PASS"| k0["code 0, dossier jetable supprimé sauf -Keep"]
  e -->|"FAIL"| k1
  e -->|"REHEARSAL, autres contrôles réussis"| k3["code 3, dossier jetable supprimé sauf -Keep"]
  e -->|"REHEARSAL, un autre contrôle en échec"| k1
```

## Décisions

### D1 — Garder la preuve par défaut

[Décision de conception] Une option à ne pas oublier a déjà échoué. Le dossier jetable, volumineux, reste supprimé.

### D2 — Écrire sous `target/`, puis consigner

[Décision de conception] Le dossier est ignoré par Git et déjà employé pour les qualifications. Comme `clean` le supprime, la trace durable est une ligne de `docs/project/governance/STATUS.md` : version, SHA-256, date, verdict.

### D3 — Des fonctions séparées, testées sans réseau ni installation

[Décision de conception] Même modèle que `release-signature.ps1`. Le script complet demande une machine hors ligne et ne peut pas être un test de CI.

### D4 — Un code propre à la répétition

[Décision de conception] Un code 0 suffirait à la faire passer pour une qualification dans un script appelant.

### D5 — La documentation suit le relevé

[Décision de conception] Tant que l'essai n'est pas fait, la page dit que rien d'autre n'est requis pour TypeScript et que l'essai réseau coupé reste à faire. Après un `PASS`, elle cite la version et la date.

## Qualification des capacités

Aujourd'hui : établi par substituts (proxy témoin, observateur, conteneur sans réseau pour l'amorçage), pas par une machine coupée du réseau. Après l'essai du propriétaire : qualifié pour la version essayée, Windows et scip-typescript seulement.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| L'essai n'est pas fait avant la release 1.4.0 | la release reste possible, la documentation dit « non prouvé » |
| Un détail contient un chemin non prévu | test sur les racines connues ; relecture avant de publier la preuve |

## Vérification

`scripts/release/test-offline-evidence.ps1` en 5.1 et en 7 ; une répétition `-AllowOnline` réelle si un ZIP complet est présent. L'essai du propriétaire vient après la fusion.

Relevé du 2026-12-30 : **répétition réelle non faite**. Aucun ZIP Windows complet n'est présent dans les dossiers de build du poste. `scripts/release/test-offline-evidence.ps1` prouve donc seul les fonctions, et le script entier sur un paquet factice, sonde réseau remplacée, sous Windows PowerShell 5.1 et PowerShell 7. Rien n'est établi sur un paquet réel.

## Documentation durable à mettre à jour

- `docs/user/production-installation.md`, `docs/developer/quality-gates.md` (section « machine neuve, sans réseau »).
- `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md`.
- `.claude/skills/minos-release-promotion/SKILL.md`, point 4 : reporter la preuve.
- `docs/architecture/diagrams/capacites/chaine-de-livraison.md` : deux vues, traçabilité.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| chaine-de-livraison › La qualification hors ligne conserve une preuve rattachée au paquet | les sept scénarios | D1, D2, D3, activité | 1.1, 1.2, 1.3 | `scripts/release/test-offline-evidence.ps1`, cas « offline, success », « offline, failed check » (deux exécutions comprises), « offline, disposable directory impossible to create », « offline, evidence impossible to write », « existing working directory refused » (cinq cas), groupe « Paths removed from the details » |
| chaine-de-livraison › Une répétition en ligne ne vaut jamais qualification hors ligne | les quatre scénarios | D4, activité | 1.1, 1.2, 1.3 | même test, cas « online, rehearsal allowed », « online, failed rehearsal », « online, rehearsal not allowed », « installer in error, network back at the end, no sample of the run » |

## Questions ouvertes

Aucune.
