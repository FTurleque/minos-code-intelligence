# Suivi du projet MINOS

Cet espace sert à piloter et auditer le projet. Il ne décrit pas comment utiliser ou construire MINOS (voir [`../user/`](../user/) et [`../developer/`](../developer/)).

| Dossier | Contenu |
|---|---|
| [`governance/`](governance/) | [État opérationnel](governance/STATUS.md) et [roadmap produit](governance/ROADMAP.md), gardés par `check-current-docs.py` et `product-facts.py --check` |
| [`roadmap/`](roadmap/) | plans d'exécution des jalons (`M<n>_EXECUTION.md`) et des chantiers datés (`<chantier>-<AAAA-MM>/`) |
| [`sprints/`](sprints/README.md) | campagnes de sprints : manifeste sous `campaigns/`, tableau de suivi généré par sprint ; [ce que vaut un tableau](sprints/README.md#ce-que-vaut-un-tableau) ; [fiche des agents d'une campagne](fury.md) |
| [`audits/`](audits/README.md) | audit en cours à la racine, audits clos sous `archive/` |
| [`research/`](research/) | études et expériences, dont le [quota disque par job sous Linux](research/QUOTA_DISQUE_PAR_JOB_LINUX.md) |
| [`history/`](history/README.md) | relevés figés : cadrage C0, retours M0, preuves M0 → M13, réconciliations, validations, [ADR archivés et fiches de mise en œuvre](history/adr/README.md) |

## Correspondance des anciens chemins

La documentation a été réorganisée le 2026-10-17. Les relevés datés (historique, audits archivés, changements OpenSpec archivés) citent dans leur prose les chemins de leur date ; leurs liens ont été recalculés.

| Ancien chemin | Nouveau chemin |
|---|---|
| `docs/STATUS.md` | `docs/project/governance/STATUS.md` |
| `docs/ROADMAP.md` | `docs/project/governance/ROADMAP.md` |
| `docs/TOOLCHAIN_POLICY.md` | `docs/developer/TOOLCHAIN_POLICY.md` |
| `docs/adr/` | `docs/architecture/adr/` |
| `docs/architecture/adr/archive/` | `docs/project/history/adr/` |
| `docs/architecture/adr/{ID}-….md` des dix-huit ADR regroupés ou reclassés le 2026-12-23 | `docs/project/history/adr/` ; [sort de chacun](history/adr/README.md) |
| `docs/audit/` | `docs/project/audits/` |
| `docs/project/audits/2026-10-10/` | `docs/project/audits/archive/2026-10-10/` |
| `docs/roadmap/` | `docs/project/roadmap/` |
| `docs/research/` | `docs/project/research/` |
| `docs/history/` | `docs/project/history/` |
| `docs/m0/` | `docs/project/history/m0/` |
| `docs/quality/` | `docs/developer/quality/` |
| `docs/releases/` | `docs/user/release-notes/` |
| `docs/generated/` | `docs/developer/generated/` |
