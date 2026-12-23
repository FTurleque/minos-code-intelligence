---
id: ARCH-0082
title: "Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule"
domain: architecture
rules: false
---

# Exposer l'exploration sémantique par une surface HTTP locale, optionnelle et en lecture seule

## Context

L'index sémantique range des extraits de code avec leur vecteur numérique (embedding), pour les retrouver par le sens. L'explorer demande une page : liste des documents, recherche, carte des vecteurs. Un navigateur ne sait pas parler à la CLI, à l'API Java ni au serveur MCP en STDIO. Il lui faut une écoute HTTP, que MINOS n'ouvre sur aucune de ces surfaces.

Ouvrir un port expose du code indexé. La recherche sémantique n'est soumise à aucun contrôle de permission, et les permissions d'équipe ne couvrent pas la lecture du code. Il n'existe donc aucune autorisation par projet sur laquelle adosser un accès distant.

D'autres décisions bornent aussi le choix :

- [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md) : le MCP reste en STDIO et en lecture seule, et un serveur HTTP ne devient pas obligatoire.
- [GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md), point 7 : aucun framework serveur dans le domaine ni les services ; une couche réseau est un adaptateur périphérique.
- [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) : une surface ne dépend d'aucun adaptateur, et un module ne se crée pas pour reproduire un package.
- [ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md) : avec le backend Docker, `MinosApplication` n'est pas ouverte côté hôte.
- [SEC-0071](SEC-0071-plan-de-controle-d-equipe-embarque.md) : pas de serveur HTTP propre au plan de contrôle, et aucun secret en argument.
- [BE-0031](BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) : aucune construction d'index n'est déclenchée en silence.

### Critères de décision

1. Le code indexé n'est lisible ni depuis une autre machine ni par une page tierce ouverte dans le navigateur. Ce critère prime.
2. La recherche est celle des services de MINOS, sur les deux stockages (fichiers locaux et PostgreSQL).
3. Les autres surfaces fonctionnent sans celle-ci, et aucune dépendance serveur n'est ajoutée.

### Alternatives

Étudiées le 2026-11-13 dans l'[étude de l'explorateur vectoriel](../../project/research/explorateur-vectoriel-2026-11/README.md), section 4, à côté de l'option A retenue :

- **B. Application web séparée qui lit PostgreSQL** — écartée : elle sort les identifiants de base de MINOS, duplique la logique de recherche, ajoute une chaîne d'outils et ne couvre pas le stockage local.
- **C. Export statique d'un fichier HTML** — écarté : il n'ouvre aucun port, mais il ne permet pas la recherche en langage naturel et produit un fichier qui contient du code indexé.
- **D. Framework serveur** — écarté : contraire à GEN-0077 pour un besoin que le JDK couvre.

## Decision

**Statut : acceptée (2026-11-13).** Origine : décision du propriétaire du 2026-11-13 (option A), changement `explorer-l-index-semantique-dans-un-navigateur`.

```mermaid
flowchart LR
    commande["minos explorer serve"] -->|démarre et arrête| surface["minos-explorer : HTTP en boucle locale"]
    navigateur["navigateur de la même machine"] -->|"jeton, Host et Origin contrôlés"| surface
    surface -->|lecture seule| application["services de minos-application"]
```

1. **Une surface HTTP d'exploration, optionnelle.** Elle n'existe que lorsqu'une commande explicite la démarre (`minos explorer serve`). Aucune autre surface n'en dépend, et le MCP reste en STDIO.
2. **Boucle locale uniquement.** Le serveur écoute sur `127.0.0.1` et `::1`, les adresses que seule la machine elle-même peut joindre. Aucune option n'élargit l'écoute. En runtime Docker, le port n'est publié que sur la boucle locale de l'hôte.
3. **La boucle locale n'est pas une authentification.** Toute requête d'API exige un jeton de session aléatoire généré au démarrage, transmis par en-tête, jamais par cookie ni par argument de commande. L'en-tête `Host` est contrôlé contre une liste fermée. Une requête qui porte un `Origin` étranger est refusée. Aucun en-tête CORS, qui autoriserait un autre site à lire les réponses, n'est émis.
4. **Lecture seule.** Aucune route ne modifie un index, une projection, un projet ou une configuration. Toute préparation (index, projection) est une commande distincte.
5. **Adaptateur périphérique sans framework.** La surface s'appuie sur le serveur HTTP du JDK (`jdk.httpserver`) et sur les services de `minos-application`. Elle ne dépend d'aucun adaptateur de stockage. Ses ressources web sont embarquées dans le jar : aucune ressource n'est chargée d'un tiers.
6. **API versionnée et additive**, sous un préfixe de version (`/api/v1/`).
7. **Aucun accès distant ni multi-utilisateur.** Quand le mode équipe est activé (`MINOS_HOSTED_MODE=enabled`), la surface refuse de démarrer. Un accès distant exige une décision séparée, qui définit l'authentification et l'autorisation par projet.
8. **Un module de surface.** La surface vit dans le module `minos-explorer`, au même rang que `minos-mcp`. Aucun autre module ne porte d'écoute HTTP.

Périmètre : `minos-explorer`, la commande `minos explorer serve` et le service Docker optionnel `minos-explorer`. Hors périmètre : écoute sur une interface non locale, TLS et comptes utilisateurs, exposition du plan de contrôle d'équipe et écriture par HTTP, tous exclus par cette décision ; la langue des constantes de l'API ([ARCH-0016](ARCH-0016-stable-cli-contract.md)).

## Do's and Don'ts

### Do

- Démarrer la surface HTTP par une commande explicite, et l'arrêter avec elle.
- Contrôler `Host`, `Origin` et le jeton de session sur chaque requête d'API.
- Servir les ressources web depuis le jar, avec une politique de sécurité de contenu qui interdit les scripts en ligne et les origines tierces.
- Insérer tout contenu indexé comme texte, jamais comme balisage.
- Faire déléguer chaque route aux services MINOS existants, bornes comprises.
- Faire évoluer l'API HTTP de façon additive sous son préfixe de version.
- Placer tout le code de la surface HTTP dans le module `minos-explorer`.

### Don't

- Ne pas rendre la surface HTTP nécessaire à la CLI, au MCP ou à l'API Java.
- Ne pas offrir d'option d'écoute sur une interface non locale.
- Ne pas traiter la boucle locale comme une authentification.
- Ne pas exposer de route qui écrit, synchronise un index ou prépare une projection.
- Ne pas transmettre au navigateur d'identifiants PostgreSQL, d'adresse de fournisseur ni de chemin absolu.
- Ne pas introduire de framework serveur ni de ressource chargée d'un CDN.
- Ne pas démarrer la surface quand le mode équipe est activé.

## Consequences

### Positive

- L'index sémantique s'explore sans outil tiers, sur les deux stockages.
- Aucune dépendance serveur n'est ajoutée, et la recherche reste celle des services existants.
- La consultation et la préparation restent séparées, comme pour le MCP.

### Negative

- MINOS a une écoute réseau à qualifier et à maintenir sur Windows et Linux.
- L'interface web apporte un second langage (JavaScript) dans le dépôt, sans chaîne de build par choix.
- Le runtime Docker exige un service et un réseau d'entrée supplémentaires.

### Risks

- Un contrôle incomplet de `Host` ou d'`Origin` exposerait du code indexé à une page tierce. Des tests de refus le couvrent.
- Le module `jdk.httpserver` doit figurer dans le runtime embarqué de la distribution Windows. `scripts/release/build-windows-distribution.ps1` l'ajoute explicitement.
- Un processus local peut occuper les fils de connexion sans jeton. La surface coupe ces connexions après 10 secondes et se rétablit seule.
- L'adresse d'accès, jeton compris, est écrite une fois sur la sortie d'erreur. En Docker, elle reste dans le journal du conteneur jusqu'à sa suppression.

Un besoin d'accès distant ou à plusieurs utilisateurs impose de réexaminer la décision.

### Réversibilité

La surface se retire en supprimant le module `minos-explorer`, sa commande et son service Docker : aucune autre surface n'en dépend et elle ne possède aucune donnée. Les clients écrits contre `/api/v1/` cesseraient de fonctionner.

## Compliance and Enforcement

### Automated Enforcement

- `ExplorerServerTest` (`minos-explorer`) : boucle locale, jeton, `Host`, `Origin`, absence de CORS et de cookie, en-têtes et bornes.
- `ExplorerRoutesTest` et `ExplorerProjectionRoutesTest` (`minos-explorer`) : `MINOS_HOME` inchangé après les requêtes, aucun chemin absolu, inventaire des méthodes, toute autre méthode que `GET` refusée par `405` sur les routes de projection.
- `ExplorerSessionTest` (`minos-explorer`) et `ExplorerLaunchRouteProviderTest` (`minos-app`) : refus de démarrer en mode équipe.
- `WebResourcesContentTest` (`minos-explorer`) : contenu inséré comme texte, aucune ressource externe, aucun corps envoyé vers une route de projection.
- `ModuleArchitectureTest` (`minos-app`) : seule la route de l'assemblage atteint la surface (point 1), la surface n'utilise aucun adaptateur de stockage (point 5) et aucun autre module n'ouvre d'écoute réseau (point 8).
- `ExplorerComposeServiceContractTest` (`minos-app`) : service Docker optionnel et port publié sur la boucle locale de l'hôte seulement.
- `scripts/architecture/check-module-boundaries.py` (job `invariants`) : la surface ne dépend d'aucun adaptateur.
- Règle Archgate `no-server-framework-in-poms` de GEN-0077 : aucun framework serveur. Aucune règle compagnon n'est propre à cet ADR.

### Manual Enforcement

- Aucune option d'écoute non locale n'est ajoutée, et aucun fichier web ne cite de ressource externe.

### Écarts constatés

- **Écoute en conteneur (point 2), 2026-11-13.** Un port publié par Docker atteint le processus par l'interface du conteneur, pas par sa boucle locale. Dans le runtime Docker, la surface écoute donc sur cette interface. Aucune option utilisateur ne le permet : il faut la variable interne `MINOS_EXPLORER_CONTAINER_LISTEN=enabled`, posée par le fichier Compose, avec `MINOS_RUNTIME_LOCATION=docker`, sous Linux et avec un marqueur de conteneur. Toute autre combinaison est un refus de démarrage. Le port n'est publié que sur `127.0.0.1` de l'hôte, et les contrôles du jeton, de `Host` et d'`Origin` sont inchangés. Preuve : `minos-explorer/src/main/java/com/minos/explorer/ListeningPolicy.java:54`, `ExplorerUnitsTest`, `ExplorerSessionTest`. Suite : accepté par le propriétaire le 2026-11-13.
- **Sortie réseau du conteneur, 2026-11-13.** Le réseau d'entrée du service `minos-explorer` n'est pas interne : ce conteneur a une route sortante, que `minos-mcp` n'a pas. Couper la traduction d'adresse (masquerading) ne la ferme pas sur Docker Desktop. Preuve : `docker/compose-mcp.connected.yaml:561` et l'étiquette du service, ligne 173 ; `docs/user/docker-runtime.md`. Suite : accepté en l'état par le propriétaire le 2026-11-13, le service restant optionnel et non qualifié.
- **Service Docker non qualifié, 2026-11-13.** Le démarrage, la publication du port et les refus sont relevés sur Docker Desktop avec un `MINOS_HOME` vide seulement. Les données réelles, le PostgreSQL géré et un hôte Linux ne le sont pas, et la carte 2D n'est pas prise en charge dans ce runtime. Preuve : `docs/user/docker-runtime.md`, section « Service optionnel `minos-explorer` », matrice de `docs/user/semantic-explorer.md`. Suite : non datée.
- **Contrôle d'origine (point 3), 2026-11-14.** En plus d'`Origin`, la surface refuse toute requête dont l'en-tête `Sec-Fetch-Site`, par lequel le navigateur dit d'où vient la requête, vaut autre chose que `same-origin` ou `none`. Une seule lecture y échappe : le `GET` de la page d'accueil et de ses trois ressources statiques (`/`, `/app.css`, `/map.js`, `/app.js`), pour qu'un lien suivi depuis une autre page ouvre la surface. Ces quatre ressources ne portent aucune donnée, le jeton reste dans le fragment de l'adresse, et `Host` et `Origin` y sont contrôlés comme ailleurs. Toute route `/api/` garde les quatre contrôles. Un refus hors API répond par un texte fixe, sans motif. Preuve : `minos-explorer/src/main/java/com/minos/explorer/RequestGuard.java:67`, `ExplorerServerTest`. Suite : décision du propriétaire du 2026-11-14.
- **Adresse `::1` (point 2), 2026-11-13.** La surface écoute sur `::1` quand la machine a cette adresse, et ne démarre pas si le port y est déjà pris. Elle n'y écoute pas sur une machine sans IPv6. Preuve : `minos-explorer/src/main/java/com/minos/explorer/ExplorerServer.java:153`. Suite : aucune prévue.

## References

- Changements OpenSpec : `explorer-l-index-semantique-dans-un-navigateur` ; `projeter-l-index-semantique-en-2d` (carte 2D).
- Étude : [explorateur vectoriel](../../project/research/explorateur-vectoriel-2026-11/README.md).
- Guides : [utilisateur](../../user/semantic-explorer.md), avec la matrice de support, et [développeur](../../developer/semantic-explorer.md) ; vue : [`exploration-semantique.md`](../diagrams/capacites/exploration-semantique.md).
- Mise en œuvre : [fiche ARCH-0082](../../project/history/adr/mise-en-oeuvre/ARCH-0082.md).
- Décision liée : [BE-0031](BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) (recherche sémantique apprise).
