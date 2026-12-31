# Design

**Profil :** court, aucun comportement exécutable ne change : documentation seule.

## Contexte

Chantier `docs/project/roadmap/storage-hexagonal-2026-10/`, issue parente #334. SH-02 à SH-07 sont dites faites. SH-07 garde
pourtant une case vide (`TASKS.md:160`) : la construction de l'adaptateur Ollama a quitté l'application, le déplacement de sa
classe est écarté par décision (ARCH-0087 § 1).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, le 2026-12-28. Les runs sont lus par leur conclusion, pas par leurs journaux.

| Tâche | Ce qui est vrai | Preuve | Reste |
|---|---|---|---|
| SH-01 | close le 2026-11-03, « aucun livrable séparé » | issue #335 | états à aligner |
| SH-08 | port d'ACL livré ; cartographie et garde à livrer | `garder-les-frontieres-des-e-s-et-de-jgit` | ce changement |
| SH-09 | les surfaces ne nomment que les types du moteur de la liste fermée A11, chacun motivé ; aucun accesseur de la façade ne rend un type du moteur | `check-module-boundaries.py`, vert au HEAD | évaluation de `minos-api` à écrire, diagramme |
| SH-10 | découverte par le chargeur de MINOS ; JAR distribué à éprouver, pilote à corriger | `eprouver-le-jar-distribue-dans-un-hote-java` | ce changement |
| SH-11 | règles par package, ArchUnit et auto-tests en place ; checks exigés nommés | `scripts/architecture/`, `.github/required-checks.json`, `docs/developer/quality-gates.md` | JGit, par le même changement que SH-08 |
| SH-12 | preuves dispersées | tableau suivant | `VALIDATION.md` |

### Preuves disponibles pour SH-12

| Sujet | Preuve | Limite |
|---|---|---|
| `clean verify` et PostgreSQL strict sous Linux, `clean verify` sous Windows | `PR Validation`, run 52175955093, commit `7380c26c`, vert ; option `minos.postgresql.tests.required=true` à `.github/workflows/pr-ci.yml:522` | commit antérieur aux deux changements requis : il ne les couvre pas ; celui de la pull request est à relever après la fusion |
| Mise à niveau Docker d'une version à la suivante | `Release Promotion Gate`, run 52177955509, commit `4d623b81d`, vert | la version de départ est à lire dans le journal |
| Même gate lors de la promotion de la 1.3.0 | run 42751424244, commit `8af928467`, vert | version de départ à lire dans le journal |
| Mise à niveau Windows en place | run 51843176726, commit `74578cd51`, vert | une seule édition de Windows |
| Livraison | SH-06 est contenue dans `v1.3.0` ; SH-07 (PR #785) est postérieure au tag | SH-07 n'est pas dans une version publiée |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| SH-01 à faire | `TASKS.md`, README du chantier, `docs/project/governance/ROADMAP.md:168` | issue #335 fermée | tâche 3.1 |
| « Reste : SH-12 » | `docs/project/governance/STATUS.md:159` | six tâches ouvertes dans `ROADMAP.md:168-173` | tâche 3.2 |
| Cas d'usage absents du diagramme | `docs/developer/public-surfaces.md`, premier diagramme | `minos-application/src/main/java/com/minos/application/MinosApplication.java` | tâche 1.2 |
| « Golden historiques inchangés » | `TASKS.md`, SH-12 | des goldens ont changé volontairement depuis, par d'autres changements | D3 |
| « Livrer un prompt de reprise » | `TASKS.md`, SH-12 | plus rien à reprendre | D3 |

## Décisions

### D1 — SH-01 : satisfaite sans livrable

[Décision] Déjà prise à la fermeture de #335. Écrire une carte de départ après l'arrivée n'aurait pas d'usage. Les
artefacts de relocation sont sans objet, aucun module n'étant publié.

### D2 — Constater l'état de `minos-api`, sans décider

[Décision] ARCH-0042, point 13, laisse la scission de `minos-api` ouverte, « que cette décision ne ratifie pas ». Ce changement ne
modifie pas cette décision. Il écrit l'évaluation demandée par SH-09 dans « Écarts constatés » : aucun besoin relevé à ce jour,
l'option reste ouverte. Faits : `minos-api` n'est consommé que par `minos-app`, et aucun module n'est publié. Les interfaces ne nomment, hors de leur package, que deux aides de
`minos-domain`, `UsageException` et `Preconditions`, et, depuis la campagne, `DocumentSearchService` de `minos-application` : deux
bornes de `DocumentSearchApi`. À réexaminer si les modules sont publiés dans un
dépôt Maven. Autre voie, si le propriétaire l'accepte à une date écrite : ratifier au point 13 « un seul artefact », ce qui change la
décision et demande la forme prévue par `.claude/rules/adr.md`. Elle n'est pas prise ici.

### D3 — Reformuler les critères inapplicables, sans les cacher

[Proposition] `VALIDATION.md` cite chaque critère d'origine puis dit comment il est jugé :

- SH-07, déplacement de la classe Ollama : écarté par décision, pas fait ; la case reste vide avec sa raison et ne bloque
  pas la clôture ;
- goldens inchangés : jugé lot par lot, sur la pull request de chaque lot, déjà fusionnée, et non sur le HEAD ;
- prompt de reprise : sans objet ; `START-WITH-CLAUDE.md` est marqué historique, pas supprimé ;
- retour arrière : revenir à la version précédente. Aucun lot du chantier n'a changé de format de stockage ; les formats
  changés depuis par d'autres travaux ont leurs propres règles, à nommer.

### D4 — Aucun gate nouveau pour la liste des cas d'usage

[Proposition] Le diagramme de `public-surfaces.md` est complété et renvoie à la classe. Écarté : un gate de plus pour une
liste qui change rarement.

### D5 — Les issues se ferment par le propriétaire

[Proposition] L'agent prépare le texte de clôture de #334 et de #342 à #346, avec les preuves. Il ne ferme rien.

## Diagrammes

Non applicable : profil court. Le diagramme de `public-surfaces.md` est corrigé par la tâche 1.2, sans vue nouvelle.

## Vérification

- Chaque ligne de `VALIDATION.md` cite un test, un fichier, un commit ou un run ; un critère sans preuve s'écrit « non prouvé ».
- `check-current-docs.py`, `product-facts.py --check` et `check-capability-dossiers.py`, puis `run_gates.py --fast`. Le pilote
  de la campagne lance `run_gates.py` complet sur le résultat intégré : des auto-tests lisent les vrais documents.
- Journaux lus à la réalisation (2026-12-30) : les mises à niveau Docker partent d'un commit de `main`, pas d'une version
  publiée. Résultats et limites dans `VALIDATION.md`.
- Non vérifié : un run du plugin IntelliJ. SH-09 reste donc ouverte, comme SH-10 (Linux) et SH-12.

## Traçabilité

Aucune exigence de spec ne change. Les critères suivis sont ceux de `TASKS.md`.

| Critère | Conception | Tâche | Test ou preuve |
|---|---|---|---|
| SH-01, baseline et cartographie | D1 | 3.1 | issue #335 |
| SH-07, déplacement de la classe Ollama | D3 | 3.1 | ARCH-0087 § 1, règle A19 du garde |
| SH-08, SH-11 | dépendances | 2.1 | `019cb7d6b` : `IoPrimitiveIsolationRuleTest`, `JgitOwnershipRuleTest`, verts en local ; passage en CI à relever |
| SH-10 | dépendances | 2.1 | `a6b8f0c23` : `ShadedJarEmbeddedHostIT`, `PostgresDriverLoadingTest`, verts sous Windows ; Linux à relever |
| SH-09, surfaces par cas d'usage | D4 | 1.2 | règle A11, `ModuleArchitectureTest` |
| SH-09, plugin compatible | — | 2.1 | non prouvé : aucun run du plugin relevé |
| SH-09, artefact de contrats | D2 | 1.1 | ARCH-0042, « Écarts constatés », point 13 |
| SH-12, critères reliés à des preuves | D3 | 2.1, 2.2 | `VALIDATION.md` ; run de la pull request à ajouter après la fusion |
| SH-12, retour arrière | D3 | 2.3 | `VALIDATION.md`, « Retour arrière » : établi par lecture, non exécuté |
| SH-12, états de gouvernance | — | 3.1 à 3.3 | `check-current-docs.py`, `product-facts.py --check` |

## Questions ouvertes

Aucune.
