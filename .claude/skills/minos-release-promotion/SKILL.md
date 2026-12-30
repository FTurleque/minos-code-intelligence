---
name: minos-release-promotion
description: Préparer et contrôler (sans jamais publier de soi-même) une fusion vers main ou une release MINOS — pré-requis d'ascendance, checks exigés, preuves Docker et Windows, qualification hors ligne, plugin IntelliJ, tags immuables, notes. À utiliser quand l'utilisateur parle de release, de candidat, de promotion vers main, de tag vX.Y.Z, de publication Windows ou Docker, ou demande « est-on prêt à promouvoir ».
---

# Release et promotion

**Ce skill contrôle et prépare ; il ne publie, ne tague et ne promeut jamais sans demande explicite de l'utilisateur, et il ne contourne aucun ruleset.** Les hooks refusent déjà : push direct sur `main`, suppression ou déplacement d'un tag `vX.Y.Z`, `gh pr merge --admin`, modification d'une release publiée.

## Principes (docs/developer/supply-chain.md, docs/developer/TOOLCHAIN_POLICY.md)
- **Releases immuables** : tags `vX.Y.Z`, jamais retaguées, jamais supprimées. Un défaut dans une release se corrige par une release suivante.
- Flux : branche thématique → PR vers `main`, seule branche d'intégration. La branche candidate doit **contenir l'ascendance de `main`** (vérifié par la CI, étape « Require main ancestry in every candidate »).
- Un baseline Java/Maven/Gradle/IntelliJ ne change que par décision, par une PR vers `main`.

## Liste de contrôle d'un candidat
1. Branche à jour de `main` : `git fetch origin main && git merge-base --is-ancestor origin/main HEAD`.
2. CI de la PR de promotion verte sur les **checks exigés** (`.github/required-checks.json`) **et** `Docker upgrade evidence gate` (workflow `release-promotion-gate.yml`, `main` seul ; il peut passer « non concerné » quand la PR ne touche que des documents : la preuve A → B d'une PR porte le SHA de sa tête, jamais celui du commit de fusion). Ruleset réel conforme : `python scripts/quality/verify-ruleset.py` doit rendre 0.
3. Preuves de release : `docker-release-validation.yml` (images), `docker-upgrade-qualification.yml` (mise à niveau A → B, manuelle, **toujours lancée sur le SHA à étiqueter**, quelle que soit la portée des dernières PR), `windows-installer.yml` et `windows-in-place-upgrade.yml` (installateur et mise à jour transactionnelle), `intellij-plugin.yml` (qualification du plugin). Lire les run ids, ne pas les supposer.
4. **Critère local, jamais lancé par la CI** : `scripts/release/qualify-offline-install.ps1 -Package minos-<version>-windows-x64.zip` (machine neuve, sans réseau) — à demander à l'utilisateur de lancer ou à lancer sur sa demande.
5. Supply-chain : SBOM CycloneDX et `THIRD-PARTY-NOTICES.txt` produits, `python scripts/release/check-supply-chain.py`, `python scripts/quality/check-tools-manifest.py` (charge d'outils ↔ catalogue), actions épinglées par SHA, images par digest.
6. Documentation : `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md`, notes de version, `docs/user/production-installation.md` à jour (skill `minos-doc-sync`). La note de la version s'écrit avant le tag, dans la PR de release :
   - **avant le `git mv`**, rapprocher les notes de ce qui est livré : `git log --no-renames --diff-filter=A --name-only --format= v<dernière release>..HEAD -- openspec/changes/archive` liste les changements archivés ; pour chacun, dire s'il est visible d'un utilisateur et dans quelle section des notes, limites et action de mise à jour comprises ; relire aussi les commits sans changement OpenSpec (montées d'images, installateur). Consigner le tableau dans la description de la PR ;
   - `python scripts/docs/product-facts.py --check` refuse une commande ou un outil MCP ajouté depuis la dernière release de `STATUS.md` et non nommé entre accents graves dans `unreleased.md` ou dans la note d'une version plus haute. Tag absent du clone : `git fetch --tags`. Il ne voit ni un changement sans nouvelle entrée, ni une annonce inexacte ;
   - `git mv docs/user/release-notes/unreleased.md docs/user/release-notes/<version>.md`, puis titre, statut (« PUBLIÉE — IMMUABLE » une fois le tag posé), date, tag et assets mis à jour ; la note ne décrit que ce que contient le tag ;
   - nouveau `docs/user/release-notes/unreleased.md` avec son seul en-tête (titre « prochaine version (non publiée) » et statut « EN PRÉPARATION ») ;
   - **après la publication**, dans une même PR : section `## Release <version>` de `STATUS.md` (date, SHA publié, assets), version, date et lien de la note dans le `README.md` (sections « État courant » et « Documentation ») et en tête de `docs/user/production-installation.md`, ligne du tableau « Livré » de `ROADMAP.md`, et section du `README.md` « Livré sur `main`, pas encore dans une version publiée » vidée de ce que la release contient (aucun gate ne la contrôle). `check-current-docs.py` refuse la section de `STATUS.md` tant que la version, la date, le lien et la ligne ne suivent pas ;
   - contrôle : `git tag -l | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | while read t; do test -f "docs/user/release-notes/${t#v}.md" || echo "$t"; done` n'affiche rien une fois le tag publié.
7. Publication Windows : workflow manuel `release-windows.yml` (version SemVer en entrée ; seul le job de publication a `contents: write`). Plugin : `release-windows.yml` appelle `intellij-plugin-release.yml` (job `plugin`) puis vérifie que la release porte le zip du plugin et sa somme (job `release-complete`) ; une release créée à la main, ou un échec de ce job, se répare par `workflow_dispatch` de `intellij-plugin-release.yml` avec le tag.
8. Preuves que seule une release produit, à relever à chaque publication et à noter (run ids) dans `docs/project/governance/STATUS.md` :
   - **Provenance** : `gh attestation verify .\MINOS-<version>-windows-x64-setup.exe --repo FTurleque/minos-code-intelligence` sur l'installateur téléchargé ; release non signée (D2 = C, risque R-28) : le texte de la release le dit, aucune signature Authenticode attendue.
   - **Build du plugin** : `release-windows.yml` et `intellij-plugin-release.yml` construisent le plugin par le wrapper `minos-intellij/gradlew`.
   - **Plugin publié** : le job `plugin` s'exécute, la release porte le zip du plugin et sa somme, `release-complete` est vert ; une relance de `intellij-plugin-release.yml` sur le même tag refuse d'écraser l'asset.

## Rapport
Pour chaque point : fait / non fait / non vérifiable ici, avec la commande ou le run. Lister les **actions manuelles** restant au propriétaire (ruleset, secrets, publication). Ne jamais déclarer « prêt » sur la seule base d'une CI verte de PR.
