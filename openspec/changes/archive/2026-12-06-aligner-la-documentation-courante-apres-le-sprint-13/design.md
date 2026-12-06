# Design

## Contexte

Motivation : voir `proposal.md`. Changement documentaire et d'outillage : design réduit à Contexte, état vérifié, écarts, décisions, vérification et traçabilité.

## État vérifié au HEAD

Commit `b64e8ff6` (`origin/main`).

| Fait | Preuve |
|---|---|
| `STATUS.md:324` : « le Dockerfile MCP local utilise lui aussi une base Temurin 25 JRE par digest immuable » ; `ROADMAP.md:136` : « base Temurin 25 JRE désormais épinglée par digest » | lecture |
| `STATUS.md:38` : « les deux images partent d'`eclipse-temurin:21` » ; `TOOLCHAIN_POLICY.md:10` écrit `Temurin **21**` en gras | lecture |
| `docker/Dockerfile.mcp:12` et `:22` : `eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:…` et `…-jre-noble@sha256:…` | lecture |
| Règle 6 : tout `FROM eclipse-temurin:` d'un Dockerfile a le majeur de la baseline ; règle 14 : versions de Maven de `MAVEN_DOCUMENTS` (STATUS, ROADMAP, politique de toolchain, méthode d'audit, page Docker, chaîne d'approvisionnement) | `scripts/quality/check-toolchain-baseline.py:33`, `:85-89`, `:483-490` |
| `release-notes/` : `1.0.0.md`, `1.0.1.md`, `unreleased.md` | `git ls-tree origin/main docs/user/release-notes/` |
| `README.md:39` et `:194` ne renvoient qu'à `1.0.1.md` ; `docs/README.md:28` renvoie au dossier | lecture |
| `check-current-docs.py` tient `RELEASE_101` et exige les chaînes de la 1.0.1 dans le `README.md`, comme `product-facts.py` | `scripts/docs/check-current-docs.py:21`, `:88-91`, `:120-128` ; `scripts/docs/product-facts.py:177-180` |
| `test_check_toolchain_baseline.py` est l'auto-test du gate (aucune option `--self-test`) et cite `MAVEN_DOCUMENTS` | `pr-ci.yml:103` ; `test_check_toolchain_baseline.py:344` |
| Des préversions `v0.2.0-rc1` à `rc4` existent parmi les tags | `git tag -l` |
| Tags `v1.1.0` (2026-08-27), `v1.2.0` (2026-08-31), `v1.3.0` (2026-11-10, `263162302`) ; releases GitHub avec notes : 1.1.0 en anglais (liste de PR générée), 1.2.0 en anglais, 1.3.0 en français | `git log -1 <tag>` ; `gh release view` |
| `unreleased.md` est créé après le tag `v1.3.0` et décrit la 1.4.0 | `git show v1.3.0:docs/user/release-notes/unreleased.md` : absent ; `unreleased.md:1-3` |
| `docs/user/java-api.md` titre sept sections « version 1.3.0 » (`:394`, `:398`, `:407`, `:417`, `:430`, `:441`, `:500`) avec des tables « Signature 1.2.0 → Signature 1.3.0 » (`:411`, `:434`, `:447`) | lecture |
| Le skill `minos-release-promotion` cite « notes de version » parmi la documentation à jour, sans dire quel fichier écrire | `.claude/skills/minos-release-promotion/SKILL.md:21` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le suivi du sprint 13 relevait les deux restes « hors constat » sans les ouvrir | `SUIVI.md`, section « Sprint 13 », paragraphe « Hors constat » | `findings.json` | Ouverts par AUD-QUA-16 et AUD-QUA-17, traités ici |
| Le sprint 12 a déjà trouvé un titre « version 1.3.0 » faux dans `java-api.md` (rupture postérieure au tag) | `SUIVI.md`, section « Sprint 12 », ligne AUD-QUA-09 | `java-api.md:394-500` | La note 1.3.0 ne reprend une rupture qu'après `git diff v1.2.0 v1.3.0` (tâche 2.1) |
| La cause de l'absence des notes est la procédure de release, qui ne nomme pas le fichier à écrire | `minos-release-promotion/SKILL.md:21` | `release-notes/` | Étape écrite dans le skill (D3) |

## Décisions

**D1 — Règle 15 de `check-toolchain-baseline.py`.** [Décision] Recommandation : dans `MAVEN_DOCUMENTS` (nom conservé : l'auto-test le cite), tout « Temurin N », « Temurin **N** » ou `eclipse-temurin:N` écrit a le majeur de la baseline, comme la règle 14 pour Maven, avec auto-test de refus. Alternative : correction seule et commande `git grep` rejouée à la clôture, sans gate (choix retenu pour AUD-QUA-10 au sprint 12). La règle ancre sur la baseline du POM, pas sur une phrase : elle reste dans l'esprit de GEN-0043. **Retenue par le propriétaire le 2026-12-05.**

**D2 — Notes 1.1.0 et 1.2.0 courtes.** [Décision] Recommandation : une page chacune, en français, qui résume la release GitHub (ce qui change pour l'utilisateur, assets, intégrité) et renvoie à elle ; la liste des PR n'est pas recopiée. Alternative : une phrase dans `1.3.0.md` qui assume leur absence. **Retenue par le propriétaire le 2026-12-05.**

**D3 — La release écrit sa note.** [Décision] L'étape 6 du skill `minos-release-promotion` dit : renommer `unreleased.md` en `<version>.md` par `git mv`, titre et statut mis à jour, nouveau `unreleased.md` vide de contenu, lien du `README.md` déplacé.

**D4 — Pas de gate sur la présence des notes.** [Décision] Le gate ne peut pas lire les tags publiés sans réseau, et le numéro de la prochaine version n'est connu qu'à la release. La présence se vérifie par une commande de la spécification, qui affiche le tag sans note, et la procédure (D3) la porte.

## Vérification

`python scripts/quality/check-toolchain-baseline.py` et `test_check_toolchain_baseline.py`, `python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check`, `check-ci-wiring.py`, `run_gates.py --fast` ; liens relatifs des fichiers modifiés vérifiés ; commandes des scénarios.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| socle-d-execution › Le numéro de Temurin écrit dans la documentation courante est celui de la baseline | Temurin d'un autre majeur | D1 | 1.1, 1.2 | `test_check_toolchain_baseline.py`, classe `TemurinMentionTest` : `test_a_status_line_on_another_temurin_major_is_refused`, `test_a_policy_on_another_temurin_major_in_bold_is_refused`, `test_an_image_reference_on_another_major_is_refused`, `test_a_copy_of_the_status_on_another_major_is_refused`, `test_a_missing_document_is_refused` (refus) ; `test_the_same_lines_on_the_baseline_are_accepted`, `test_temurin_without_a_major_is_ignored` (acceptation) |
| idem | Documentation du dépôt | D1 | 1.2 | `check-toolchain-baseline.py` (code 0) ; `TemurinMentionTest.test_the_repository_writes_no_other_temurin_major` |
| chaine-de-livraison › Chaque release publiée a sa note de version | Notes des releases publiées | D2, D3 | 2.2 | commande du scénario (aucune ligne affichée) |
| idem | Lien du README vers la dernière release | D3 | 2.3 | commande du scénario |

## Questions ouvertes

Aucune : D1 (règle 15) et D2 (notes courtes) sont retenues par le propriétaire le 2026-12-05.
