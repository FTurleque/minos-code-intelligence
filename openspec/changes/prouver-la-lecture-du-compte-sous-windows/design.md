**Profil :** complet — une méthode change de visibilité et des tests exécutables changent.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : Git et indexation distante ; Surfaces et contrats pour le test MCP.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| La lecture du jeton est privée, donc jamais appelée seule par un test | `minos-integration-git/src/main/java/com/minos/integration/git/ProcessAccount.java:78` |
| Le refus d'un jeton élevé a son propre message | même fichier, `:59-61` |
| Une `IOException` quelconque suffit quand le propriétaire est un groupe | `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java:38-42`, `:51-55` |
| Le cas « non élevé » construit son jeton à la main | même fichier, `:88-97` |
| Le test MCP choisit son attente par la même condition | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java:232-239` |
| La documentation connaît l'élévation du runner, pour un autre test | `docs/developer/testing.md:152` |
| Le cas non élevé a une preuve manuelle sous Windows 10 | `openspec/changes/archive/2026-12-26-rendre-l-activite-git-par-le-mcp/design.md:255-256` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une moitié de test propre à une situation est derrière un `if` | les deux classes de test | `docs/developer/testing.md`, « Variables d'environnement des tests » : jamais derrière un `if` | Deux tests à hypothèse (D2) |
| La capacité est dite qualifiée sur les deux systèmes, sans preuve en CI du cas Windows non élevé | design archivé ci-dessus | journal de la CI | L'écrire dans `testing.md` et dans l'écart E7 (D3) |

## Exigences couvertes

- analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible : D1, D2, D3.

## Objectifs et non-objectifs

Objectif : qu'une régression de la lecture du jeton rougisse la CI Windows, même élevée. Non-objectif : prouver en CI la réponse complète d'un compte non élevé.

## Responsabilités et frontières des composants

`ProcessAccount` garde la décision. Sa méthode `token()` devient visible du package `com.minos.integration.git`, pour son test seulement ; rien d'autre ne l'appelle.

## Modèle de domaine et invariants

Non applicable : le record `Token` ne change pas.

## Traitements et interactions

Voir la séquence et la vue d'activité.

## États et transitions

Non applicable : lecture sans état.

## Contrats d'interface

Aucun contrat public. Le texte fixe de `minos_git_activity` ne change pas.

## Persistance et intégrité

Non applicable : rien n'est écrit, c'est l'objet de l'exigence.

## Transactions, concurrence et idempotence

Non applicable : lecture ponctuelle.

## Sécurité et isolation

Le refus fail-closed est conservé. La cause n'est affirmée que dans le test du package : la réponse MCP ne la porte pas, et un message d'échec de test ne doit pas citer le nom du compte.

## Erreurs et reprise

Trois causes distinctes existent déjà : jeton illisible, compte sans nom, propriétaire par défaut inconnu. Le test élevé exige la troisième.

## Observabilité

Le rapport de surefire compte le cas sauté avec sa raison.

## Performance et mesure

Non applicable : aucun effet.

## Compatibilité, migration et retour arrière

Aucune.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel test tient quelle étape de la lecture du compte ? | Git et indexation distante, Surfaces et contrats | analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | aucune : vue propre au changement |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment le compte est-il lu sans écrire, et quand est-ce refusé ? | Git et indexation distante | analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | `docs/architecture/diagrams/capacites/analyse-git.md`, vue « Dans quel ordre un dépôt analysé est-il ouvert, contrôlé et lu ? » |
| Activité ou décision | flowchart (activité) | Quels cas s'exécutent selon le système et l'élévation ? | Git et indexation distante | analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | `docs/developer/testing.md`, en prose |
| Domaine | classDiagram (UML) | Non applicable : aucun type public, port ni record n'est ajouté ou modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ni schéma n'est touché | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance entre modules ou packages ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande, opération ni outil MCP n'est ajouté | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus, conteneur ni port réseau | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Quel test tient quelle étape de la lecture du compte ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible (pointillés) · Exigences : analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible

```mermaid
flowchart LR
  mcp["MinosMcpWriteProtectedHomeTest (minos-mcp)"] --> tool["minos_git_activity"]
  tool --> open["TrustedRepositoryOpening"]
  open --> owner["NewFileOwner"]
  owner --> read["ProcessAccount.read"]
  read --> token["ProcessAccount.token"]
  read --> decide["ProcessAccount.ownerOfNewFiles"]
  token --> nt["NTSystem (JDK)"]
  test["ProcessAccountTest"] --> read
  test --> decide
  test -.->|"cible : comparaison directe"| token
```

### Comment le compte est-il lu sans écrire, et quand est-ce refusé ?

Type : sequenceDiagram (UML, séquence) · Portée : existant · Exigences : analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible

```mermaid
sequenceDiagram
  participant O as TrustedRepositoryOpening
  participant N as NewFileOwner
  participant P as ProcessAccount
  participant S as Système
  O->>N: propriétaire attendu
  N->>S: créer le fichier témoin
  S-->>N: refus, répertoire en lecture seule
  N->>P: read()
  alt Linux
    P->>S: propriétaire de /proc/self
    P-->>N: compte
  else Windows, jeton non élevé
    P->>S: NTSystem, puis recherche domaine et nom
    P-->>N: compte
  else Windows, jeton élevé
    P-->>N: IOException, propriétaire par défaut inconnu
    N-->>O: refus du fichier témoin, cause ajoutée
  end
```

### Quels cas s'exécutent selon le système et l'élévation ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible

```mermaid
flowchart TB
  d{"système ?"} -->|"Linux"| l["compte affirmé ; refus élevé et jeton : sautés"]
  d -->|"Windows"| j["jeton comparé à NTSystem, toujours joué"]
  j --> g{"propriétaire d'un fichier neuf = groupe ?"}
  g -->|"oui, élevé (CI)"| r["refus affirmé par sa cause ; compte : sauté"]
  g -->|"non (poste)"| c["compte affirmé ; refus : sauté"]
```

## Décisions

### D1 — Rendre `token()` visible du package

[Décision de conception] C'est la seule étape non prouvée quand le runner est élevé. Écarté : injecter un lecteur de jeton dans `ProcessAccount`, une interface de plus sans second usage.

### D2 — Deux tests à hypothèse au lieu d'un `if`

[Décision de conception] `assumeTrue` et `assumeFalse` sur le propriétaire d'un fichier neuf : le cas non joué est compté comme sauté. `check-test-platform-guards.py` refuse les retours anticipés, pas cette hypothèse ; le rejouer le confirme. L'indépendance vis-à-vis de `user.name` s'affirme sur `token()` sous Windows et sur le compte ailleurs.

### D3 — Écrire la limite plutôt que créer un compte en CI

[Décision de conception] Créer un compte et lui donner les droits du build coûte plus à maintenir que la preuve manuelle, et une régression reste fail-closed. Réversible.

### D4 — Ne pas affirmer la cause dans le test MCP

[Existant vérifié] La réponse est un texte fixe par exigence. Le test MCP élevé n'affirme que ce texte ; la cause est tenue par `ProcessAccountTest`.

## Qualification des capacités

Linux : qualifiée en CI. Windows élevé : refus qualifié en CI. Windows non élevé : lecture du jeton qualifiée en CI, réponse complète qualifiée sur un poste seulement (partielle).

## Risques et compromis

Un runner Windows non élevé à l'avenir jouerait l'autre moitié : les deux restent justes, seul le test sauté change.

## Vérification

`./mvnw -B -ntp -pl minos-integration-git,minos-mcp -am test` dans un processus Windows non élevé, décomptes consignés ici. Le refus élevé se lit dans les jobs « Verify », après le push.

## Documentation durable à mettre à jour

`docs/developer/testing.md` (saut conservé, cas prouvé sur un poste seulement), dossier `analyse-git.md` (écart E7, preuves).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | Processus Windows élevé | D2, D4, séquence | 1.2 | à écrire : `ProcessAccountTest` ; joué par la CI Windows, après le push |
| même exigence | Jeton lu sous Windows | D1 | 1.1, 1.2 | à écrire : `ProcessAccountTest` |
| même exigence | Cas que le système courant ne peut pas jouer | D2, activité | 1.2, 2.2 | décompte des sautés sous Windows non élevé ; jobs « Verify » après le push |
| même exigence | Répertoire de données en lecture seule | D2, D3 | 2.1, 2.2 | `MinosMcpWriteProtectedHomeTest` sous Linux et sur un poste Windows non élevé |

Les autres scénarios gardent leurs preuves dans le dossier de capacité.

## Questions ouvertes

Aucune.
