**Profil :** complet — trois scripts livrés et le gabarit de l'installeur changent de comportement.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : Distribution.

## État vérifié au HEAD

[Existant vérifié] au commit `b8ca52440`, avant correction.

| Fait | Preuve |
|---|---|
| Une seule valeur, tirée de `ownership`, servait aux deux Codex ; le mode n'était pas lu | `scripts/install/detect-mcp-clients.ps1:103-112`, `:363`, `:372` |
| Codex Desktop est détecté dès que `.codex\config.toml` existe | même fichier, `:304-310` |
| Une case « déjà configuré » est cochée et désactivée | `packaging/windows/minos-installer.iss.template:446-447` |
| « Suivant » refuse deux cases Codex cochées, sans regarder si elles sont verrouillées | même gabarit, `:1521-1528` |
| Le préflight ne tourne qu'une fois, en quittant la page du mode MCP | même gabarit, `:1513-1517` |
| Aucun paramètre `/CODEX=` n'existe ; le mode silencieux garde les cases posées par le préflight | même gabarit : les seuls `{param:…}` sont `:863` et `:866` |
| Le mode enregistré vaut `cli` ou `toml`, jamais `desktop` | `scripts/install/configure-codex-mcp.ps1:202`, `:228`, `:274`, `:283` |
| Un bloc conforme n'était enregistré que si l'état manquait ; le setup exige ensuite le mode `toml` | `scripts/install/configure-codex-mcp.ps1:199-206`, `scripts/install/configure-mcp-clients-setup.ps1:120-126` |
| Trois lectures du mode échouaient sur un état sans mode | `scripts/install/configure-codex-mcp.ps1:213`, `:319-321` |
| Sous un nom personnalisé, le motif cherché portait deux barres inverses et ne correspondait jamais ; la table `.env` n'était pas renommée | `scripts/install/invoke-named-mcp-script.ps1:35-36`, `scripts/install/configure-codex-mcp.ps1:178`, `:216` |
| Le choix transmis ne lit que les cases cochées et actives | même gabarit, `:1159-1160` |

Mode silencieux : Inno Setup y rejoue `NextButtonClick` et abandonne l'installation sur un refus. [Proposition] tirée du fonctionnement connu d'Inno Setup, non reproduite ici : la mise à jour silencieuse d'un tel poste échouait donc aussi.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « celle d'un client déjà configuré par MINOS […] est cochée et verrouillée » : deux Codex l'étaient pour une seule intégration | `docs/user/mcp.md`, « Préflight » | détecteur, ci-dessus | Corrigé ici (D1, D2) |

## Exigences couvertes

- installeur-windows › Une seule case Codex est présentée comme déjà configurée : D1, D2, D3, D5.
- installeur-windows › Configurer Codex Desktop enregistre son mode : D4.
- installeur-windows › La désinstallation retire le bloc Codex borné par les marqueurs MINOS : D4.
- installeur-windows › Un nom de serveur MCP personnalisé vaut pour toute la configuration : D6.

## Objectifs et non-objectifs

Objectif : aucun état enregistré ne peut ouvrir la page sur deux cases Codex cochées. Non-objectif : changer de mode Codex dans l'assistant.

## Responsabilités et frontières des composants

Le détecteur dit quel Codex est configuré. Le gabarit décide des cases. `configure-codex-mcp.ps1` reste seul à écrire l'état.

## Modèle de domaine et invariants

Invariant : au plus une des sections `CodexCli` et `CodexDesktop` porte `AlreadyManaged=1`.

## Traitements et interactions

Voir les deux vues d'activité.

## États et transitions

Non applicable : lecture d'un état enregistré, sans transition.

## Contrats d'interface

Le fichier INI du préflight garde ses sections et ses clés. La section agrégée `Codex` garde son sens : une intégration Codex est suivie, quel que soit son mode.

## Persistance et intégrité

Le format de `codex-mcp-integration.json` ne change pas. Un bloc conforme ne fait réécrire que l'état, jamais `config.toml`.

## Transactions, concurrence et idempotence

Relancer la configuration sur un bloc conforme et un état `toml` ne modifie rien.

## Sécurité et isolation

Aucun effet : ni processus, ni droit, ni donnée nouvelle. La valeur lue est comparée à une liste fermée et n'est pas affichée.

## Erreurs et reprise

`Set-StrictMode` fait échouer la lecture d'une propriété absente : le mode se lit par `PSObject.Properties`, dans le détecteur comme dans `configure-codex-mcp.ps1#Get-StateMode`.

## Observabilité

Le motif de la case désactivée est affiché sous elle.

## Performance et mesure

Non applicable : aucun appel ajouté.

## Compatibilité, migration et retour arrière

Aucune migration. Les états livrés portent tous un mode.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui écrit, lit et utilise le mode Codex enregistré ? | Distribution | installeur-windows › Une seule case Codex est présentée comme déjà configurée | aucune : V3 du dossier couvre les parties |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : la décision d'un script est montrée par la vue d'activité, comme le demande `openspec/config.yaml` | | | |
| Activité ou décision | flowchart (activité) | Quelle case Codex est cochée ou désactivée à l'ouverture de la page ? | Distribution | installeur-windows › Une seule case Codex est présentée comme déjà configurée | `docs/architecture/diagrams/capacites/installeur-windows.md`, même titre |
| Activité ou décision | flowchart (activité) | Que fait la configuration de Codex Desktop selon le bloc et l'état trouvés ? | Distribution | installeur-windows › Configurer Codex Desktop enregistre son mode | `docs/architecture/diagrams/capacites/installeur-windows.md`, même titre |
| Domaine | classDiagram (UML) | Non applicable : aucun type, port ni record | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ne change | | | |
| Packages | flowchart (packages) | Non applicable : hors du reactor Maven | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande ni outil ajouté | | | |
| Déploiement | flowchart (déploiement) | Non applicable : l'installeur livre les mêmes fichiers et ne lance aucun processus de plus | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau | | | |

### Qui écrit, lit et utilise le mode Codex enregistré ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible (pointillés) · Exigences : installeur-windows › Une seule case Codex est présentée comme déjà configurée

```mermaid
flowchart LR
  subgraph DIST["Distribution"]
    CDX["configure-codex-mcp.ps1"]
    DET["detect-mcp-clients.ps1"]
    ISS["minos-installer.iss.template"]
  end
  ST["codex-mcp-integration.json"]
  INI["minos-mcp-preflight.ini"]
  CDX -->|"mode, ownership"| ST
  ST -->|"ownership"| DET
  ST -.->|"mode (cible)"| DET
  DET --> INI
  INI -->|"SetMcpAvailability"| ISS
  ISS -.->|"ReserveCodexRow (cible)"| ISS
```

Le mode était déjà écrit ; il n'était pas lu.

### Quelle case Codex est cochée ou désactivée à l'ouverture de la page ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : installeur-windows › Une seule case Codex est présentée comme déjà configurée

```mermaid
flowchart TD
  A["les deux Codex sont détectés"] --> B{"état Codex géré, pour cette installation ?"}
  B -->|"non"| N["deux cases décochées et actives"]
  B -->|"oui"| M{"mode enregistré ?"}
  M -->|"cli"| C["Codex CLI cochée et verrouillée, Desktop décochée et désactivée"]
  M -->|"toml"| D["Codex Desktop cochée et verrouillée, CLI décochée et désactivée"]
  M -->|"absent ou inconnu"| N
  N --> S{"l'utilisateur coche les deux ?"}
  S -->|"oui"| R["Suivant refusé, il peut décocher"]
  S -->|"non"| P["Suivant passe"]
  R --> S
  C --> P
  D --> P
```

Le refus ne concerne plus que des cases que l'utilisateur peut décocher. Si l'un des deux Codex n'est pas détecté, sa case reste désactivée et ne cède pas son état à l'autre (D5).

### Que fait la configuration de Codex Desktop selon le bloc et l'état trouvés ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : installeur-windows › Configurer Codex Desktop enregistre son mode

```mermaid
flowchart TD
  A["configure-codex-mcp.ps1 -Mode desktop"] --> B{"section MINOS dans config.toml ?"}
  B -->|"sans marqueurs"| X["refus, config.toml et état inchangés"]
  B -->|"absente"| W["sauvegarde, bloc écrit, état toml"]
  B -->|"marquée, périmée"| W
  B -->|"marquée, conforme"| M{"mode de l'état ?"}
  M -->|"toml"| K["rien à écrire"]
  M -->|"état absent, autre mode ou sans mode"| S["état toml seul réécrit"]
```

Le dernier cas ne réécrivait l'état que s'il manquait : sinon, le setup, qui vérifie le mode, annonçait un échec.

## Décisions

### D1 — Le mode enregistré désigne le Codex configuré

[Décision de conception] `Get-ManagedCodexMode` remplace le booléen du détecteur : `cli` désigne Codex CLI, `toml` Codex Desktop.

### D2 — L'autre case est désactivée par le gabarit

[Décision de conception] Les deux Codex partagent une intégration nommée ; en ajouter un second à côté du premier n'a pas de sens, et la case configurée ne se décoche pas. `ReserveCodexRow` décoche et désactive l'autre. Il protège aussi la page si le préflight déclarait un jour les deux. Écarté : rendre l'autre indisponible dans le détecteur, qui mentirait sur la détection. Écarté : supprimer le refus de « Suivant », encore utile quand aucun Codex n'est configuré.

### D3 — Sans mode connu, aucune case n'est verrouillée

[Décision de conception] Aucune version livrée n'écrit un tel état ; il vient d'un fichier modifié ou abîmé. Les deux cases restent décochées et actives : « Suivant » passe sans rien changer, et cocher un Codex relance sa configuration. Écarté : deviner le mode d'après `toolPath` ou `configPath`, une règle de plus pour un cas que rien ne produit. D4 tient cette promesse pour Desktop ; Codex CLI réécrivait déjà l'état.

### D4 — Un bloc conforme est adopté quel que soit le mode enregistré

[Décision de conception] Les marqueurs prouvent que MINOS a écrit le bloc : l'état seul est réécrit, avec `ownership=preexisting`, comme quand il manque. Au retrait, un état sans mode connu est traité comme un état absent : le bloc marqué est retiré après sauvegarde, sauf si l'empreinte enregistrée montre que l'utilisateur l'a modifié. L'avertissement et le fichier d'état restent, car une entrée ajoutée par Codex CLI peut subsister.

### D5 — Codex CLI configuré, mais commande inutilisable

[Décision de conception] Si `codex` a disparu, ou si sa sonde expire, la case CLI est indisponible et Desktop est proposé, décoché. Le détecteur ne le dit pas « déjà configuré » : le mode nomme l'autre. « Suivant » passe, et ne rien cocher ne change rien. Cocher Desktop échoue, sans rien modifier, si `config.toml` porte la section sans marqueurs que Codex CLI a écrite. Écarté : garder Desktop verrouillé, ce qui empêcherait de le configurer après le retrait de Codex CLI.

### D6 — Renommer toutes les formes du nom de serveur

[Décision de conception] `invoke-named-mcp-script.ps1` garde son principe : réécrire le nom dans le script appelé. Les quatre formes présentes sont couvertes : `'minos'`, `[mcp_servers.minos]`, `[mcp_servers.minos.env]` et le motif `mcp_servers\.minos`. `configure-mcp-clients.ps1` n'emploie que la première, qui était juste. Un bloc déjà écrit avec la mauvaise table est réparé si le script de configuration est relancé, car il n'est plus conforme. L'installeur ne le relance pas : il voit Codex Desktop déjà configuré et verrouille sa case. `docs/user/mcp.md` donne donc la marche à suivre, un retrait puis une nouvelle configuration ; elle vaut aussi pour un bloc ajouté à côté d'une section de l'utilisateur du même nom. Écarté : faire lire le contenu du bloc au détecteur, pour un cas limité aux noms personnalisés. Écarté : un paramètre de nom dans les deux scripts, plus large que le défaut.

## Qualification des capacités

Détection sous Windows PowerShell 5.1 et PowerShell 7 : voir « Vérification ». Page de l'installeur : partielle ; le gabarit compile et son texte est contrôlé, mais la page n'a jamais été vue dans un installeur lancé. Linux : non concerné.

## Risques et compromis

- Une sonde qui expire sur un poste chargé propose Codex Desktop alors que Codex CLI est configuré (D5).
- Un poste configuré avec un nom personnalisé avant ce changement n'est pas réparé par une simple mise à jour (D6).
- Pour changer de mode, il faut d'abord retirer l'intégration Codex ; `docs/user/mcp.md` donne la commande. Avant ce changement, la page se bloquait.

## Vérification

Relevé du 29 décembre 2026, Windows 10, dossiers utilisateur redirigés vers un dossier temporaire.

| Contrôle | Avant correction | Après correction |
|---|---|---|
| `verify-mcp-client-preflight.ps1`, `pwsh` 7 | rouge : « CodexDesktop AlreadyManaged should be 0 (Codex state: cli). » | vert, scripts enchaînés compris |
| même script, `powershell.exe` 5.1 | rouge attendu non observé : sonde de 3 s expirée avant, sur un poste chargé | vert, scripts enchaînés compris |
| `verify-installer-template.ps1`, 5.1 et 7 | rouge : « Installer does not uncheck and disable the other Codex row when one is already configured. » | vert |
| même script, mutations de `ReserveCodexRow` : condition inversée, puis `exit;` seul (7) | rouge, les deux | vert, gabarit restauré |
| `verify-codex-mcp-integration.ps1`, 5.1 et 7 | rouge, une étape à la fois : mode non réécrit ; lecture du mode à la réparation ; lecture du mode au retrait | vert |
| même script, retrait avec un état sans mode, 5.1 et 7 | rouge : bloc laissé en place | vert |
| même script, noms `perso`, `per-so` et `minos`, 5.1 et 7 | rouge : section utilisateur non refusée ; puis, motif corrigé, table `[mcp_servers.minos.env]` sous `perso` | vert |
| `verify-mcp-client-backend-routing.ps1`, client JSON sous `per-so`, 5.1 et 7 | non observé : ce chemin était juste | vert |
| `verify-mcp-client-preflight.ps1`, commande `codex` absente ou expirée, 5.1 et 7 | non observé : cas ajoutés après la correction | vert |
| `verify-mcp-client-backend-routing.ps1`, 5.1 et 7 | non lancé | vert |
| Gabarit entier compilé avec Inno Setup 6 et 7, jetons remplacés, `/O-` | non lancé | code 0, rapporté par la relecture du change ; aucun installeur lancé |

Les scénarios existants du préflight gardent une sonde de 3 s : sur un poste à 100 % de processeur, ils échouent par intermittence. Les nouveaux cas prennent 20 s.

Décision du pilote : la preuve manuelle n'est pas une tâche ; elle reste dans `tasks.md`, « À vérifier avant la prochaine release ». La page n'a pas été vue dans un installeur lancé.

## Documentation durable à mettre à jour

Faits : `docs/user/mcp.md` (Préflight, « Passer d'un Codex à l'autre »), dossier `docs/architecture/diagrams/capacites/installeur-windows.md`. Relu, inchangé : `docs/user/production-installation.md`. À l'archivage : déplacer les lignes du dossier de « Exigences à rattacher à l'archivage » vers « Traçabilité ».

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| installeur-windows › Une seule case Codex est présentée comme déjà configurée | Codex CLI déjà configuré | D1, activité | 1.1, 1.2 | `scripts/install/verify-mcp-client-preflight.ps1`, cas `cli` |
| même exigence | Codex Desktop déjà configuré | D1, activité | 1.1, 1.2 | même script, cas `desktop` |
| même exigence | État sans mode connu | D3, activité | 1.1, 1.2 | même script, cas `without-mode` et `unknown-mode` |
| même exigence | Aucun Codex configuré | activité | 1.1 | même script, cas `untracked` |
| même exigence | Codex CLI configuré mais commande inutilisable | D5 | 1.3 | même script, cas `absent` et `expired` |
| même exigence | Autre case réservée dans le gabarit | D2 | 2.1, 2.2 | `scripts/install/verify-installer-template.ps1` ; texte du gabarit seulement |
| installeur-windows › Configurer Codex Desktop enregistre son mode | Bloc conforme, état d'un autre mode ou sans mode | D4, activité | 3.1, 3.2 | `scripts/install/verify-codex-mcp-integration.ps1`, états `cli mode` et `no mode` |
| même exigence | Bloc périmé, état sans mode | D4 | 3.1, 3.2 | même script, bloc à `enabled = false` |
| même exigence | Section sans marqueurs | D4 | 3.1 | même script, `unmanaged [mcp_servers.minos] section` |
| installeur-windows › La désinstallation retire le bloc Codex borné par les marqueurs MINOS | État sans mode connu | D4 | 3.3 | même script, cas `no mode` et `unknown mode` |
| même exigence | État sans mode, bloc modifié | D4 | 3.3 | même script, cas `no mode, modified block` |
| même exigence | Fichier d'état absent ; Bloc modifié par l'utilisateur ; Section non gérée | inchangé | 3.3 | même script, cas existants |
| installeur-windows › Un nom de serveur MCP personnalisé vaut pour toute la configuration | Tables Codex sous un nom personnalisé | D6 | 3.4 | même script, `Unexpected Codex tables for the server name` |
| même exigence | Section utilisateur du même nom | D6 | 3.4 | même script, `section was not refused` |
| même exigence | Client à configuration JSON | D6 | 3.4 | `scripts/install/verify-mcp-client-backend-routing.ps1`, nom `per-so` |

## Questions ouvertes

Aucune.
