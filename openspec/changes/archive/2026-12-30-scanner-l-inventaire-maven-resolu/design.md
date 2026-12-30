# Design

**Profil :** complet, un contrôle de pull request change.

## Contexte

Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876` :

- `.github/workflows/pr-ci.yml`, job `vulnerability-scan` : `--recursive` et les verrous npm, sans inventaire résolu.
- `scripts/release/build-windows-distribution.ps1:223-249` : `makeAggregateBom` après `clean verify`, version lue
  dans `pom.xml` (`cyclonedx.maven.plugin.version`, 2.9.2).
- Action OSV-Scanner v2.7.1 : `exit_code_redirect.sh` rend un succès quand aucun paquet n'est trouvé (code 128).

## Écarts

Le commentaire du workflow et la documentation citent `--experimental-exclude`, déprécié en v2.7.1.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | Quand l'inventaire fait-il échouer la pull request ? | Qualité et gouvernance | `audit-qualite-code` › Les dépendances Maven résolues sont analysées à chaque pull request | dossier `audit-qualite-code` |
| Composants, Séquence, Domaine, États, Persistance, Packages, Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucun type, format persisté, module ni acteur nouveau ; le service d'avis est déjà interrogé | — | — | — |

### Quand l'inventaire fait-il échouer la pull request ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `audit-qualite-code` › Les dépendances Maven résolues sont analysées à chaque pull request

```mermaid
flowchart TD
  B(["clean verify réussi, Ubuntu"]) --> W["makeAggregateBom : target/sbom/minos.cdx.json"]
  W --> G{"Au moins un composant tiers versionné ?"}
  G -->|"non"| E(["Échec"])
  G -->|"oui"| S{"OSV-Scanner signale un avis, ou échoue ?"}
  S -->|"oui"| E
  S -->|"non"| OK(["Succès"])
```

## Décisions

- **D1.** [Décision] Inventaire résolu par Maven, en plus de l'analyse des `pom.xml` (propriétaire, 2026-12-30).
- **D2.** Étapes dans `verify` sous Ubuntu : le check est déjà exigé et le build déjà fait. Écarté : un job à part,
  qui relancerait un build ou échangerait des artefacts et exigerait un changement de ruleset.
- **D3.** Portée de test comprise, à la différence du SBOM de release : un greffon de test s'exécute aussi en CI.

## Qualification des capacités

Partielle tant que la CI n'a pas exécuté les étapes : le garde et le câblage sont prouvés en local, l'écriture de
l'inventaire et l'analyse ne le sont pas.

## Risques et compromis

- [La première exécution signale des avis jusque-là invisibles] → ils bloquent la pull request ; les corriger.
- [Aucune dérogation n'agit sur `target/sbom/`, dossier généré] → un avis sans correctif exigera un fichier de
  dérogations passé par `--config`, à décider alors.
- [Le plugin CycloneDX n'est pas dans le cache Maven écrit sur `main`] → téléchargé à chaque exécution.

## Vérification

`python scripts/quality/test_check_maven_inventory.py`, `python scripts/quality/test_check_ci_wiring.py`, puis le
job `Verify (ubuntu-24.04)` de la pull request.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `audit-qualite-code`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `audit-qualite-code` › Les dépendances Maven résolues sont analysées à chaque pull request | Dépendance transitive vulnérable | vue d'activité | 2.2 | CI |
| même exigence | Inventaire sans rien à juger | vue d'activité, D2 | 1.1 | `InventoryTest` |
| même exigence | Workflow sans l'analyse | D2 | 1.2 | `MavenInventoryScanTest` |

## Questions ouvertes

Aucune.
