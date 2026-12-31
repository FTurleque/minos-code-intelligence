# Fiche FURY

Ce que les agents d'une campagne doivent savoir de ce dépôt et que `AGENTS.md`, `CLAUDE.md` et `.claude/rules/` ne disent pas déjà.

## Contrôles par zone

| Zone | Contrôle ciblé, lancé par l'agent |
|---|---|
| `minos-<module>/src/**` | `./mvnw -B -ntp -pl minos-<module> -am test`, puis `python .claude/scripts/run_gates.py --fast` |
| CLI, MCP, API, rendu JSON | le même, puis `./mvnw -B -ntp -pl minos-app -am verify` |
| `scripts/**`, `.claude/**` | l'auto-test du script touché, puis `python .claude/scripts/run_gates.py --only <mot>` |
| `docs/**`, `openspec/**` | `python scripts/docs/check-current-docs.py`, `python scripts/docs/check-capability-dossiers.py`, `openspec validate --all --strict` |
| Scripts `.ps1` | leur test sous `powershell.exe` (5.1) et `pwsh` (7) |

Suite complète, lancée par le pilote : `python .claude/scripts/run_gates.py --with-pwsh` (40 min), `archgate check`, `openspec validate --all --strict`, puis `./mvnw -B -ntp verify`.
Seulement dans la CI : jobs « Verify » sous Linux (Ubuntu 24.04) et Windows Server 2022, planchers JaCoCo sur leurs rapports, SonarCloud, OSV-Scanner, Gitleaks, preuve de mise à jour Docker. Un passage dure environ une heure, à cause du job Windows.

## Relecteurs par zone

La première ligne qui correspond à un fichier touché l'emporte ; deux relecteurs au plus par change.

| Fichiers touchés | Relecteur |
|---|---|
| `minos-integration-git/**`, `minos-runtime-local/**`, `minos-mcp/**`, `minos-storage/**`, `docker/**`, `.claude/hooks/**`, `.github/workflows/**` | `minos-security-reviewer` et `fury:reviewer` |
| `minos-*/src/main/**`, `scripts/architecture/**`, `docs/architecture/adr/**` | `minos-architecture-reviewer` |
| `docs/architecture/**` | `minos-spec-verifier` |
| autres | `fury:reviewer` |

## Ressources Docker

| Besoin | Démarrer | Arrêter et tout retirer |
|---|---|---|
| Base PostgreSQL de test | `scripts/dev/start-test-postgres.sh` | `scripts/dev/start-test-postgres.sh --stop`, volume compris |

Le conteneur `minos-test-postgres` et le port 55432 sont uniques sur le poste, et le démarrage supprime un conteneur du même nom : vérifier d'abord avec `docker ps -a` qu'il n'existe pas. Ne jamais toucher aux conteneurs `minos-mcp-prod*`.

## Skills du projet

| Travail | Skill |
|---|---|
| Choisir les vérifications | `minos-verify-local` |
| Renommer, déplacer, reformuler | `minos-literal-gates` |
| Confinement, Git, E/S privées, MCP, secrets | `minos-security-checklist` |

## Commandes qui demandent une confirmation

| Règle ou hook | À éviter | À la place |
|---|---|---|
| `git tag` | créer ou supprimer une étiquette | pour lire : `git for-each-ref refs/tags` |
| `guard_paths.py` | éditer un golden de `characterization/` | `-Dminos.characterization.write=true`, après relecture des écarts |
| `guard_paths.py` | éditer `openspec/specs/` | `openspec archive <change> --yes` |
| `guard_paths.py` | éditer `.github/workflows/`, `.claude/hooks/` | aucune : le propriétaire confirme, ne pas passer par le shell |

## Pièges connus

- Un seul build Maven à la fois sur le poste, tous worktrees confondus.
- Lancer Maven et les gates depuis Git Bash ; ne jamais lancer `pitest` du plugin IntelliJ.
- `docs/project/audits/*/SUIVI.md`, `STATUS.md` et `ROADMAP.md` : n'y écrire que ce que les tâches du change demandent.
- Un identifiant de 40 caractères hexadécimaux écrit en dur dans un test peut arrêter Gitleaks : le calculer.
- Dépôt public : aucun détail d'une faille non corrigée, aucun chemin du poste.
- Sous Git Bash, `python -` avec un heredoc vide ou sans script ouvre l'interpréteur et ne rend pas la main.
- Le moteur n'ouvre qu'un change à la fois par verrou : un change qui attend son verrou ne s'accepte qu'après celui qui le tient.
- Un dossier de capacité : les lignes de traçabilité d'une exigence n'entrent qu'à l'archivage ; une preuve rangée sous `openspec/changes/<change>/` change de chemin à ce moment.
- Une copie d'un change déjà archivé reste sur les branches parties d'un autre change : à l'intégration, garder la version de la branche de campagne.
- Fichiers protégés (workflows, hooks) : l'agent écrit les blocs exacts dans le scratchpad et les prouve sur une copie ; le pilote les pose par l'outil d'édition.
