# Explorer l'index sémantique dans un navigateur

`minos explorer serve` ouvre, sur le poste, une page web **en lecture seule** qui liste les documents de l'index
sémantique d'un projet, montre le contenu indexé de chacun à côté de sa source actuelle, lance une recherche,
trouve les documents voisins d'un document et affiche une carte 2D des documents quand elle a été préparée. Rien
n'est indexé, vectorisé, projeté ni modifié par cette page : l'index se construit toujours par
`minos ide semantic-index-sync <projet>`, la carte par `minos semantic projection prepare <projet>`.

La surface est optionnelle. Tant que la commande n'est pas lancée, MINOS n'écoute sur aucun port ; le serveur MCP
reste en STDIO.

## Matrice de support

| Usage | État |
|---|---|
| Liste, détail, voisins, recherche — installation native, stockage local | Livré, testé automatiquement sous Windows et Linux ; démarrage vérifié depuis la distribution Windows empaquetée ; **parcours dans un navigateur à valider par le propriétaire** |
| Idem — installation native, PostgreSQL externe | Lectures testées contre PostgreSQL/pgvector ; parcours complet non qualifié |
| Service `minos-explorer` du runtime Docker connecté | Démarrage, publication du port et contrôles d'accès relevés sur Docker Desktop (Windows) avec un `MINOS_HOME` vide ; **non qualifié avec des données réelles, PostgreSQL géré ni un hôte Linux** ; un outil de qualification existe |
| Runtime Docker hors ligne (`compose-mcp.prod.yaml`) | Non supporté : aucun service d'exploration |
| Poste natif dont le backend MCP est Docker | Refusé par la commande, qui renvoie vers le service Docker |
| Mode équipe (`MINOS_HOSTED_MODE=enabled`) | Refusé : la surface n'a pas d'autorisation par projet ; une valeur autre que `enabled` ou `disabled` est refusée comme erreur d'usage |
| Accès depuis une autre machine, TLS, comptes utilisateurs | Non supporté, sans cible |
| Carte 2D (PCA) — installation native, stockage local | Livrée, testée automatiquement sous Windows et Linux ; états parcourus dans Chrome sous Windows ; **qualification partielle** : Linux et les autres navigateurs ne sont pas parcourus, les mesures portent sur des index `local-hash` synthétiques |
| Carte 2D — installation native, PostgreSQL externe | Lecture des vecteurs par lots testée contre PostgreSQL/pgvector par la CI ; préparation complète **non qualifiée** sur ce stockage |
| Carte 2D — runtime Docker | **Non supportée** : dépend de la qualification du service `minos-explorer` |
| UMAP, t-SNE, rendu WebGL, vue 3D | Non supportés, sans engagement |

## Démarrer

```bash
minos explorer serve
```

La commande écrit sur la sortie d'erreur l'adresse à ouvrir, puis sert jusqu'à `Ctrl+C` :

```text
MINOS explorer is listening on port 51234 (loopback only), read-only. Stop it with Ctrl+C.
Open this address in a browser of this machine; it carries the session token, do not share it:
http://127.0.0.1:51234/#token=…
```

- Le port est choisi par le système. `--port <n>` (0 à 65535) en impose un ; c'est la seule option.
- L'adresse porte le **jeton de la session** dans son fragment (`#token=…`). Le navigateur ne l'envoie à aucun
  serveur et la page le retire de la barre d'adresse dès son chargement. Il vaut pour cette exécution seulement :
  relancer la commande en crée un autre.
- Sans ce jeton, la page affiche « Accès refusé ». Rouvrez l'adresse imprimée par la commande.
- L'adresse s'ouvre aussi par un lien cliqué dans une autre page ou une autre application : la page et ses trois
  ressources (`app.css`, `map.js`, `app.js`) ne portent aucune donnée. Toute requête d'API venue d'un autre site reste
  refusée.

Codes de sortie : `0` arrêt demandé, `1` port indisponible, `2` erreur d'usage ou démarrage refusé.

## Ce que montre la page

- **En-tête** : projet, état de l'index (`READY`, `STALE`, `MISSING`, `DISABLED`, `NO_ACTIVE_SNAPSHOT`), provider,
  modèle, dimensions, snapshot indexé et snapshot actif. Un bandeau nomme la commande à lancer quand l'index
  n'est pas prêt.
- **Liste** : les documents par clé stable, 50 par page (« Page suivante »). Nature `CHUNK` (extrait de source),
  `SYMBOL` (synthèse du symbole) ou `FILE` (résumé du fichier), fichier, symbole, module, langage, lignes.
- **Filtres** : nature, module, langage, préfixe de fichier. Un filtre retire des lignes ; il ne change ni un
  score ni un rang. Module et langage viennent du snapshot actif : si l'index n'est pas aligné sur lui, ils
  sont « non résolus » et un filtre sur ces champs ne retient rien.
- **Recherche** : mode sémantique (similarité cosinus, de −1 à 1) ou hybride (score de 0 à 1 : sémantique 50 %,
  lexical 35 %, graphe 15 %). Le classement et les scores sont ceux de `minos ide semantic-search` et de la recherche
  hybride ; les limitations rendues par le service sont affichées telles quelles. La recherche exige un index
  `READY`.
- **Détail** : le *contenu indexé* (le texte qui a été vectorisé) et, dans un bloc séparé, la *source actuelle*
  relue sur le disque aux mêmes lignes. Un `CHUNK` porte les lignes de son symbole ; son contenu et la source
  affichée comprennent en plus jusqu'à deux lignes de contexte avant et après. La page dit si elles sont identiques, si la source a changé depuis
  l'indexation, ou si le fichier est introuvable. Pour `SYMBOL` et `FILE`, le contenu indexé est une synthèse :
  il ne se compare pas à la source.
- **Documents similaires** : les voisins d'un document, classés par similarité cosinus avec son vecteur
  **stocké**. Aucun appel au provider d'embeddings : l'action fonctionne même s'il est arrêté.

Un score est un signal de classement heuristique, pas un fait structurel : la proximité de deux documents n'est
ni un appel ni une dépendance.

## Carte 2D

Le bouton « Carte 2D » affiche un point par document, placé par une **projection** de son vecteur sur deux axes
(analyse en composantes principales, PCA). La page ne calcule jamais cette projection : elle lit celle qui a été
préparée par une commande, et dit ce qu'elle montre.

```bash
minos semantic projection prepare <projet>
minos semantic projection status <projet>
```

`prepare` exige un index `READY`. Il lit les vecteurs stockés par lots, sans appeler le provider d'embeddings ni
la recherche, écrit sa progression sur la sortie d'erreur et publie la projection d'un seul coup : une
préparation interrompue ne laisse aucune projection partielle, et la projection précédente reste lisible.

| Option de `prepare` | Défaut | Effet |
|---|---|---|
| `--kinds CHUNK[,SYMBOL,FILE]` | `CHUNK` | natures de documents projetées ; `SYMBOL` et `CHUNK` décrivent le même symbole et se superposent |
| `--max-points <n>` | 100 000 | plafond de points ; au-delà, un échantillon reproductible est tiré |
| `--seed <n>` | 42 | graine de l'échantillon et du calcul : même index, mêmes options, même graine donnent le même fichier |
| `--max-memory-mb <n>` | 256 | budget de mémoire de travail ; dépassé, la commande échoue sans rien publier |
| `--format text\|json` | `text` | forme du rapport |

Deux stratégies de calcul. Quand les vecteurs de l'échantillon tiennent dans ce qui reste du budget
`--max-memory-mb`, `prepare` lit l'index deux fois (sélection, puis copie de l'échantillon en mémoire) et fait
toutes les itérations sur cette copie : le rapport annonce `"strategy":"in-memory"` et `"passes":2`. Sinon, il
relit l'index à chaque étape (4 à 43 lectures) et le rapport annonce `"strategy":"streamed"` avec une
limitation qui nomme `--max-memory-mb` : la commande ne dépasse jamais le budget pour économiser des lectures.
Les deux stratégies publient la même projection ; `iterations` donne le nombre d'itérations d'ajustement. Un
échantillon plus grand demande plus de mémoire : pour 100 000 points à 768 dimensions, il faut compter près de
300 Mio, que le budget par défaut ne contient pas.

Codes de sortie des deux commandes : `0` succès (quel que soit l'état lu par `status`), `1` échec (projet
inconnu, index non `READY`, budget dépassé, index modifié pendant la préparation, autre préparation en cours),
`2` erreur d'usage.

| État rendu par `status` et par la page | Sens | Action |
|---|---|---|
| `ABSENTE` | aucune projection n'est préparée | `minos semantic projection prepare <projet>` |
| `PRETE` | la projection décrit l'index courant | — |
| `PERIMEE` | l'index a changé depuis la préparation ; la page n'affiche la carte que sur demande, marquée « périmée » | relancer `prepare` |
| `ECHOUEE` | le fichier de projection est illisible (tronqué, altéré, autre format), raison `PROJECTION_UNREADABLE` | relancer `prepare` |
| `ECHOUEE`, raison `PROJECTION_TOO_LARGE` | la projection décodée dépasserait sa part du tas (1 %) : elle est refusée avant d'être lue | relancer `prepare` avec moins de points (`--max-points`), ou relever le tas |

Une projection lue garde ses points en mémoire, environ 116 octets par point. Le processus qui la sert lui donne
1 % de son tas : sous le tas par défaut du plan de requête Docker (1 076 Mio), une projection d'environ 65 000
points (clés de 40 caractères) au plus est lue ; au-delà, l'état est `ECHOUEE` avec la raison
`PROJECTION_TOO_LARGE`.

Ce que dit la carte :

- **Compteur** : « *x* points affichés sur *y* documents », et, s'il y a échantillonnage, « échantillon de *x*
  sur *y* (graine *g*) ».
- **Méthode** : PCA, sa version, la graine et la part de variance portée par chaque axe. Une part faible signifie
  que deux axes résument mal les vecteurs : la carte est alors peu lisible, et le dit.
- **Couleur** : par nature de document, avec la légende et l'effectif de chaque nature. Le filtre « Nature »
  masque des points sans rien recalculer.
- **Recherche** : les documents classés sont mis en évidence, les autres atténués ; la colonne « Carte » de la
  table dit « hors carte » pour un résultat absent de la projection ou masqué.
- **Interactions** : molette ou `+` et `−` pour le zoom, glisser ou flèches pour déplacer, clic pour ouvrir le
  document, double-clic ou `0` pour recentrer. La table reste la voie d'accès complète au clavier.

La position d'un point est une projection : deux points proches sur la carte ne sont pas nécessairement proches
dans l'index, et le classement d'une recherche est toujours calculé sur les vecteurs d'origine. La carte ne trace
aucun lien et ne nomme aucun groupe.

Limites : la couleur par module ou par langage n'est pas proposée ; la page n'affiche pas une préparation en
cours (la commande écrit sa progression, et une seconde préparation du même projet est refusée) ; la carte ne se
rafraîchit pas d'elle-même après une préparation : refermez puis rouvrez « Carte 2D » ; la projection est un
fichier dérivé sous `MINOS_HOME/semantic-projections/`, supprimable sans perte.

Les valeurs par défaut de `prepare` (100 000 points, 256 Mio, 40 itérations au plus) et le repère de durée (30 s
pour 25 000 documents à 256 dimensions sur stockage local) sont **provisoires** (le repère de durée précède la stratégie en mémoire) : ils reposent sur des mesures
faites sous Windows sur des index `local-hash` synthétiques. Aucune mesure n'existe sur un index réel, sur
PostgreSQL à 100 000 documents, sous Linux ni avec un modèle d'embeddings appris. La carte a été parcourue sous
Windows dans Chrome seulement.

Stockage local et taille de l'index : la liste lit le fichier d'index sans le charger en mémoire, et le détail
le parcourt jusqu'au document demandé ; les voisins et la recherche classent les vecteurs du fichier sans
retenir l'index quand il est trop lourd pour le cache de 256 Mio du stockage local. Un index que ce cache tient
est lu une fois puis gardé : le premier détail, avant ce chargement, parcourt le fichier. Sur des jeux
synthétiques `local-hash` à 768 dimensions (32 768 documents, contenu de 2 000 caractères), mesurés sous
Windows sur un seul poste et bruités, la liste passe d'environ 760 à 11 ms et le détail d'environ 690 à 47 ms ;
aucune mesure n'existe sur un index réel. La taille maximale reste celle que l'indexation construit.

Avec le provider `local-hash`, un badge permanent rappelle que l'index est une référence déterministe (hachage de
tokens) et non le produit d'un modèle de langage (limite `LOCAL_HASH_EMBEDDING_NOT_LANGUAGE_MODEL`).

## Ce que la surface refuse

| Situation | Réponse |
|---|---|
| Requête d'API sans le jeton de session | `401`, sans détail |
| En-tête `Host` autre que `127.0.0.1:<port>`, `localhost:<port>` ou `[::1]:<port>` | `403` |
| Requête d'API venant d'un autre site (`Origin` étranger, ou `Sec-Fetch-Site` autre que `same-origin` et `none`) | `403`, corps vide, aucun en-tête CORS |
| Page demandée sous un autre `Host`, avec un `Origin` étranger, ou autrement que par un `GET` depuis un autre site | `403` et un texte qui dit de coller l'adresse imprimée par la commande |
| Méthode d'écriture (`PUT`, `PATCH`, `DELETE`) | `405` : aucune route n'écrit |
| Toute méthode autre que `GET` sur la projection d'un projet | `405` : aucune requête ne prépare ni ne modifie une projection |
| Curseur de liste émis pour un index remplacé depuis | `409` : la lecture reprend à la première page |
| Plus de 4 requêtes d'API simultanées | `503` de code `BUSY` |
| Requête de plus de 30 s | `503` de code `TIMEOUT` : la surface libère aussitôt la place de la requête, même si la lecture sous-jacente ne s'interrompt pas |
| Plus de 8 lectures abandonnées qui n'ont pas rendu la main | `503` de code `BUSY`, sans appeler de service, jusqu'à ce qu'une de ces lectures se termine |
| Segment de chemin `.` ou `..` (même encodé en `%2E`) | `400` de code `INVALID_REQUEST`, avant tout appel de service |
| Échec interne | `500` de code `INTERNAL_ERROR`, message terminé par `(ref <référence>)` |
| Connexion depuis une autre machine | refusée : l'écoute est limitée à `127.0.0.1` et `::1` |

Aucune option n'élargit l'écoute. Aucune réponse, erreur ni ligne de journal ne contient la racine absolue d'un
projet.

**Codes d'erreur.** Toute erreur de l'API porte un code d'une liste fermée, en anglais : `BUSY`,
`DOCUMENT_NOT_FOUND`, `INDEX_CHANGED`, `INTERNAL_ERROR`, `INVALID_PROJECT_REFERENCE`, `INVALID_REQUEST`,
`METHOD_NOT_ALLOWED`, `NOT_FOUND`, `PROJECT_NOT_FOUND`, `PROJECT_REFERENCE_AMBIGUOUS`, `TIMEOUT`,
`UNSUPPORTED_MEDIA_TYPE`. La page affiche le libellé français du code ; le message anglais qui l'accompagne est un
diagnostic pour les développeurs et n'est jamais affiché. Un code que la page ne connaît pas s'affiche sous la forme
« La requête a échoué (code …). ». Les refus `401` et `403` ne portent pas de code.

**Lignes de la commande.** La sortie d'erreur de `minos explorer serve` porte, avec le préfixe `explorer: ` :
`refused request: <raison>` (`host`, `origin` ou `token`) à la première requête refusée de chaque raison, puis au plus
une ligne `refused requests: <raison> (<n> since the previous line)` par raison et par minute ; `request failed (route=…,
type=…, rootCause=…, at=…, ref=…)` pour un échec interne, avec la même référence que la réponse `500` (jamais le
message de l'exception, l'adresse, un paramètre ni le jeton) ; `abandoned reads still running: <n> (limit <m>)` quand
des lectures abandonnées bloquent la surface. Une erreur d'argument que le contrat ne prévoit pas (un défaut interne)
est un `500`, non un `400`. Avec `MINOS_DIAGNOSTIC_LOG=enabled`, la pile d'un échec interne est écrite dans le journal
privé ([Diagnostiquer un échec interne](diagnostic-d-un-echec-interne.md)) ; en Docker, `MINOS_HOME` est en lecture
seule et ce journal n'existe pas.

Le contenu indexé est affiché comme texte, jamais interprété comme HTML ; la page ne charge aucune
ressource d'un autre site.

Le jeton protège d'une page web tierce et d'un autre processus qui ne le connaît pas. Il ne protège pas d'un
programme qui lit la sortie d'erreur de la commande ou la mémoire du navigateur : c'est la limite d'une surface
locale mono-utilisateur.

Un processus du poste peut rendre la surface indisponible sans jeton : des connexions qui n'achèvent jamais
leur requête occupent ses fils. La surface les coupe au bout de 10 secondes et répond de nouveau seule, mais une
requête arrivée pendant ce temps peut être coupée avec elles ; il suffit de la relancer.

Utilisez l'adresse `127.0.0.1` imprimée par la commande, pas `localhost` : avec un port imposé par `--port`,
la surface refuse de démarrer si un autre processus tient déjà ce port sur `::1`, mais elle n'écoute pas sur
`::1` quand la machine n'a pas cette adresse.

## Runtime Docker

Le fichier Compose du runtime connecté déclare un service optionnel `minos-explorer` (profil `explorer`) :
image de requête, données montées en lecture seule, port publié sur `127.0.0.1` de l'hôte seulement. Voir
[Runtime Docker](docker-runtime.md#service-optionnel-minos-explorer). Ce service n'est pas encore qualifié sur
une installation réelle ; l'outil qui le qualifiera sur un index PostgreSQL existe. Il lit `MINOS_HOME` en lecture seule : une projection y serait préparée par le service
d'administration `minos-admin`, seul à écrire les données ; ce parcours n'a pas été exercé.

## Dépannage

| Symptôme | Cause | Action |
|---|---|---|
| « Accès refusé » | adresse ouverte sans son fragment `#token=…`, ou commande relancée depuis | rouvrir l'adresse imprimée par la commande en cours |
| Texte « MINOS explorer : requête refusée. » | la page a été demandée sous un autre nom que `127.0.0.1`, `localhost` ou `[::1]`, ou par une autre page | coller l'adresse imprimée par la commande dans la barre d'adresse |
| `error: … the team mode is enabled` | `MINOS_HOSTED_MODE` ou `minos.hosted.mode` actif pour ce `MINOS_HOME` | la surface n'est pas disponible en mode équipe |
| `error: unsupported hosted mode: <valeur>` (code 2) | `MINOS_HOSTED_MODE` ou `minos.hosted.mode` porte une autre valeur que `enabled` ou `disabled` (casse indifférente) | corriger la valeur ; rien n'est ouvert tant qu'elle n'est pas reconnue |
| `error: this MINOS home runs on the Docker backend` | le lanceur de ce poste est basculé sur Docker | utiliser le service `minos-explorer`, ou repasser en backend natif |
| `error: the exploration surface could not listen on the requested port` | port déjà pris | autre `--port`, ou aucun pour un port libre |
| `error: MINOS_EXPLORER_CONTAINER_LISTEN is reserved to the MINOS Docker runtime` | variable interne du runtime Docker posée sur un poste | la retirer de l'environnement |
| Bandeau « L'index a changé pendant la consultation » | l'index a été reconstruit pendant la lecture | la liste reprend d'elle-même à la première page |
| Recherche en erreur, liste disponible | provider d'embeddings injoignable | vérifier le provider ; liste, détail et voisins restent disponibles |
| Colonnes module et langage « non résolu » | index `STALE` : il ne décrit plus le snapshot actif | `minos ide semantic-index-sync <projet>` |
| Carte : « Aucune projection n'est préparée » | état `ABSENTE` | `minos semantic projection prepare <projet>`, puis rouvrir la carte |
| Carte : « La projection est périmée » | l'index a été resynchronisé depuis la préparation | relancer `minos semantic projection prepare <projet>` |
| `error: semantic projection prepare failed: the semantic index of the project is …, not READY` | index absent, obsolète ou couche sémantique désactivée | `minos ide semantic-index-sync <projet>`, puis `prepare` |
| `… needs more than its memory budget …` | plafond de points trop haut pour le budget | baisser `--max-points` ou monter `--max-memory-mb` |
| `… another preparation of the projection of this project is running` | deux `prepare` simultanés sur le même projet | attendre la fin de la première |

Contrat de l'API HTTP et construction : [surface d'exploration](../developer/semantic-explorer.md).
