---
id: SEC-0075
title: "Le runtime Docker n'expose que les projets inscrits"
domain: security
rules: false
---

# Le runtime Docker n'expose que les projets inscrits

## Context

Le backend MCP Docker lit les projets de l'hôte dans deux conteneurs :

- `minos-mcp`, le plan de requête, sans réseau (`network_mode: none`) ;
- `minos-admin`, le plan d'administration, qui a une sortie réseau pour les dépendances.

Monter une racine des projets entière sur `/workspace/projects` rend visible de ces conteneurs tout ce que contient cette racine : autres dépôts, copies de travail d'agents, fichiers divers, inscrits ou non dans un registre MINOS. Refuser les racines dangereuses (profil, racine de volume, dossiers de MINOS) réduit les pires cas sans changer ce modèle.

On ne peut pas construire une racine qui ne contiendrait que les dépôts voulus. Docker Desktop ne suit ni lien symbolique ni jonction d'un dossier monté. Sous Linux, un lien de cible absolue est résolu dans l'espace de noms du conteneur. La seule exposition minimale est donc un montage par projet.

### Critères de décision

1. Un dossier que l'utilisateur n'a pas exposé n'est visible d'aucun conteneur. Ce critère prime.
2. La frontière tient sans dépendre d'un filtre dans MINOS.
3. L'index et les sources restent cohérents.
4. Une installation existante garde ses projets inscrits et leurs chemins.

### Alternatives

Étudiées dans le design du changement `exposer-seulement-les-projets-inscrits-a-docker` (2026-11-01) :

- **Garder la racine et filtrer dans MINOS** — écarté : un défaut du filtre suffit à lire un autre dépôt. La frontière doit être le montage.
- **Copier les projets dans un volume** — écarté : l'index et les sources divergent.
- **Refuser les paramètres hérités de racine** — écarté : les installations scriptées existantes casseraient sans gain de sécurité.

## Decision

**Statut : acceptée (2026-11-01).** Origine : décision du propriétaire (D12) sur le changement `exposer-seulement-les-projets-inscrits-a-docker`.

Chaque projet exposé a son propre montage en lecture seule ; aucune racine n'est montée.

1. **Aucune racine des projets n'est montée.** Les fichiers Compose livrés ne montent aucun dossier de projets. `/workspace/projects` ne contient que des montages en lecture seule, un par projet exposé, identiques dans `minos-mcp` et `minos-admin`. Une table vide est valide.
2. **La table des montages est la seule source de ces montages.** Elle est tenue dans `<données Docker>/runtime/project-paths.properties` (format 2). Seul le bootstrap Docker l'écrit, par les E/S privées. Il refuse, sans écrire :
   - un nom hors de `[a-z0-9][a-z0-9._-]{0,62}`, ou un doublon sans tenir compte de la casse ;
   - un chemin de montage qui en préfixe un autre ;
   - un dossier hôte relatif, égal à un autre ou qui en contient un autre ;
   - plus de 64 montages.
3. **Le fichier Compose des montages est généré** depuis la table, avant chaque démarrage de `minos-mcp`, chaque `minos-admin` et chaque validation. Il n'est jamais édité à la main. Chaque scalaire y est une chaîne JSON, `$` doublé. Un dossier hôte disparu est omis, avec un avertissement qui nomme le montage.
4. **Un dossier exposé est contrôlé côté hôte à l'ajout et avant chaque montage.** Il est absolu, existant et sans `$`. Il n'est ni un point de reparse (lien symbolique ou jonction), ni placé sous un parent qui en est un. Il est refusé :
   - s'il est une racine de volume, le profil ou l'un de ses parents ;
   - s'il est, contient ou se trouve dans `%LOCALAPPDATA%`, `%APPDATA%` ou un dossier de MINOS.
5. **Une racine unique migre sans élargir l'exposition.** Chaque projet inscrit garde son chemin conteneur. Un projet inscrit à la racine elle-même, isolé, ou dont le dossier est refusé n'est pas monté. Le registre n'est pas réécrit. Une installation dont les projets sont stockés dans PostgreSQL n'est pas migrée, ce qui est une limite déclarée : la migration est refusée avant toute modification de la correspondance des projets et de leur inscription ; les fichiers du runtime peuvent déjà avoir été remplacés.
6. **Les paramètres hérités de racine ne montent rien.** `/DOCKERPROJECTSROOT`, `-ProjectsRoot` et la valeur `ProjectsRoot` enregistrée sont ignorés avec un avertissement.

Périmètre : fichiers Compose livrés, bootstrap Docker, `mcp-lifecycle.ps1` et installeurs Windows. Hors périmètre : le retrait de l'inscription d'un projet, car retirer un montage retire son exposition, pas son inscription ni son index ; l'ajout d'un montage à chaud, car `minos-mcp` est recréé.

## Do's and Don'ts

### Do

- Exposer un projet par `mcp-lifecycle.ps1 -Action AddProject`, qui contrôle le dossier puis l'ajoute à la table.
- Passer le fichier Compose généré des montages à chaque appel Compose du cycle de vie.
- Désigner un montage par son nom dans les diagnostics ; n'afficher un chemin hôte que sur demande explicite de l'utilisateur, sur son poste.

### Don't

- Ne pas monter un dossier de projets par une variable d'environnement ou dans un fichier Compose livré.
- Ne pas éditer à la main le fichier Compose des montages, ni écrire la table hors du bootstrap Docker.
- Ne pas monter la racine d'une installation migrée, un projet isolé ou un dossier refusé.

## Consequences

### Positive

- Un dossier que l'utilisateur n'a pas exposé n'est visible d'aucun conteneur, y compris `minos-admin` et sa sortie réseau.
- La migration ne réécrit pas le registre, local ou PostgreSQL.

### Negative

- Exposer ou retirer un projet recrée `minos-mcp` et interrompt les sessions MCP attachées.
- Un dossier placé sous l'ancienne racine et jamais inscrit n'est plus visible après la migration.
- Une installation dont les projets sont dans PostgreSQL doit être réinstallée, puis ses projets exposés un par un.

### Risks

- La création par Docker Desktop d'un point de montage imbriqué (`/workspace/projects/a/b`) sur un système de fichiers racine en lecture seule n'est pas vérifiée sous Windows.
- 64 montages restent sous les limites connues du partage de dossiers de Docker Desktop, sans mesure.

### Réversibilité

Si l'installation échoue après la migration, l'installeur restaure la table au format 1 avant de redémarrer l'ancien runtime. Une fois l'installation réussie, revenir à une racine montée rendrait de nouveau visibles des dossiers jamais exposés : ce retour demande un ADR qui remplace celui-ci. Le registre n'aurait rien à restaurer.

## Compliance and Enforcement

### Automated Enforcement

- `M29DockerAdministrationContractTest` (`minos-app`) : aucun `MINOS_PROJECTS_DIR` ni cible `/workspace/projects` dans les fichiers Compose livrés.
- `ProjectPathMappingMountTableTest` (`minos-domain`), `ProjectPathMappingStoreTest` (`minos-storage`), `ProjectPathMappingServiceTest` (`minos-application`) et `DockerRuntimeBootstrapTest` (`minos-cli`) : refus et écriture de la table.
- `scripts/install/test_docker_script_contexts.py` (job `invariants`) : fichier généré passé à Compose, contrôle du dossier avant le bootstrap.

### Manual Enforcement

- Tout nouvel appel Compose du cycle de vie passe le fichier des montages.
- Aucun montage de projets n'est ajouté ailleurs.

## References

- Changement OpenSpec : `exposer-seulement-les-projets-inscrits-a-docker`.
- Vues arc42 : [section 9](../arc42/09-decisions.md) ; vue : [`distribution-docker.md`](../diagrams/capacites/distribution-docker.md).
- Exploitation : [`docker-runtime.md`](../../user/docker-runtime.md).
- Décisions liées : [ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md) (backends MCP natif et Docker), [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (code non fiable), [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (le plan d'administration ne lance aucun provider).
