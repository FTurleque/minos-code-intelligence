# État de l'audit au 19 décembre 2026

Vérification de l'audit du 15/11 sur `origin/main` au commit `e09fc586` (PR #906), 4 commits depuis la vérification du 16/12 (`a7b430d2`) : versions datées de la vérification du 16/12 (PR #906) et remplacement du gabarit d'ADR par le niveau Standard du skill adr-policy (PR #905). Aucun fichier de code, de test, de gate, de workflow ni de spécification n'a changé ; le sprint 19 n'est pas commencé. Vérification faite par l'auditeur sans vérificateur délégué, le changement tenant en un fichier : relecture du gabarit au HEAD et confrontation à GEN-0073, à l'index des ADR, à `.claude/rules/documentation.md`, à `/minos:adr` et aux 49 ADR du registre ; contrôle que les fichiers cités par les quatre constats ouverts sont inchangés. Gates rejoués dans une copie versionnée de `e09fc586` : `run_gates.py --fast` 33 sur 33, `check-current-docs.py` en succès. Pas de build Maven ce jour : aucun fichier Java, POM ni ressource de build n'a changé depuis `a7b430d2`, dont le build complet du 16/12 était vert (5 075 tests, 0 échec). **Non rejoués ce jour** : Archgate (CLI absente), CI sur GitHub, Docker, PostgreSQL, `openspec validate`.

## Bilan

| Statut | 16/12 | 19/12 |
|---|---:|---:|
| Fermé | 31 | 31 |
| Fermé avec réserve | 69 | 69 |
| Partiel | 0 | 0 |
| Ouvert | 4 | 5 |
| Info | 11 | 11 |

Sur 105 constats à traiter : **100 fermés** (31 sans réserve), 0 partiel et 5 ouverts. **5 restent à traiter**, tous Faibles : les quatre du 16/12, que rien n'a encore traités, et un nouveau ce jour (AUD-QUA-28), rangé avec eux au sprint 19. Aucun statut n'a changé depuis le 16/12. Les 11 constats Info tiennent tous.

## Notes par axe

Même barème, calculé sur les constats non fermés. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des 69 fermetures « avec réserve » ne sont pas comptées, et la performance n'est mesurée qu'en mémoire.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | 19/12 | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 99 | 12 / 13 | 1 faible |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 98 | 22 / 24 | 2 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 98 | 18 / 20 | 2 faible |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 14 / 14 | rien |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 100 | 15 / 15 | rien |

## Confirmé par rejeu

- `run_gates.py --fast` 33 sur 33 et `check-current-docs.py` en succès sur une copie versionnée de `e09fc586` ; aucun des deux ne lit le gabarit d'ADR (GEN-0073:76 : « aucun gate Python ne lit les ADR »).
- **Constats ouverts** : AUD-SEC-21, AUD-QUA-27, AUD-TST-22 et AUD-TST-23 restent ouverts ; aucun des fichiers qu'ils citent (`guard_paths.py`, `check-capability-dossiers.py`, `check-test-platform-guards.py`, `check-agent-plugins.py`, `session_start.py` et leurs tests) n'a changé depuis le 16/12.
- **Versions datées (PR #906)** : le dossier `versions/2026-12-16/` et les fichiers courants de l'audit au HEAD sont ceux livrés par l'auditeur le 16/12 (comparaison des données de `findings.json` : identiques).

## Désaccords avec le suivi

- **Gabarit d'ADR (PR #905)** : le nouveau gabarit écrit un identifiant à trois chiffres, un statut en français dans la section Decision et retire la section « Mise en œuvre », alors que l'ADR accepté GEN-0073, l'index des ADR, `.claude/rules/documentation.md` et `/minos:adr` disent le contraire et n'ont pas été modifiés (AUD-QUA-28). La PR ne passe pas par un ADR qui amenderait GEN-0073.
- **Suivi** : `SUIVI.md` est inchangé depuis le 16/12 ; il ne mentionne ni la PR #905 ni le sprint 19, ce qui est cohérent avec un sprint pas encore commencé.

## Constats qui ont changé de statut depuis le 16/12

Statut du 16/12 : celui de l'auditeur, identique au dépôt.

| ID | Sév. | 16/12 | 19/12 | PR | Réserve |
|---|---|---|---|---|---|
| – | – | – | – | – | Aucun changement de statut. |

## Constat nouveau (sprint 19) : 1

Identifiant vérifié libre dans le dépôt.

**AUD-QUA-28** (Faible, Qualité) — Le gabarit d'ADR remplacé par la PR #905 contredit l'ADR accepté GEN-0073 et la commande /minos:adr : identifiant à trois chiffres, statut en français dans le corps, section « Mise en œuvre » retirée

- Preuve : docs/architecture/adr/gabarit/template.md:2 `id: <PREFIXE-NNN>` (trois chiffres) alors que GEN-0073 (Accepted), décision § 2, exige « {PRÉFIXE}-{NNNN} … numéro à quatre chiffres », que README.md:38, .claude/rules/documentation.md:76-78 et .claude/commands/minos/adr.md:10-11 écrivent {NNNN} et que la règle Archgate GEN-0073…rules.ts:14 lit `\d{4}` ; template.md:23 `**Statut : proposée (<date>).**` dans la section Decision, alors que README.md:7-12 et documentation.md:80 fixent les statuts `Proposed | Accepted | Superseded | Rejected` et que 33 des 49 ADR portent une ligne `- **Statut** : …` ; aucune section « Mise en œuvre » (21 ADR sur 49 en ont une), alors que /minos:adr (adr.md:12) la liste parmi les sections d'un nouvel ADR et que adr.md:15 et documentation.md:82 disent de ne compléter un ADR accepté que par elle ; sous-titres `Positive`, `Negative`, `Risks` (:39-45) au lieu de `Positives`, `Négatives`, `Risques` des 25 ADR existants. Le texte d'aide de l'ancien gabarit (préfixes par domaine, règle `rules: true`, titre `#` égal au `title`) a disparu. Rejoué sur copie e09fc586 : run_gates.py --fast 33/33 et check-current-docs SUCCESS, aucun gate Python ne lit le gabarit (GEN-0073:76 « aucun gate Python ne lit les ADR ») ; Archgate non exécuté ici.
- Impact : Un ADR rédigé depuis le gabarit, à la main ou par /minos:adr, part d'un identifiant que la règle Archgate refuse, d'un statut qui ne correspond pas à l'index, et sans la section où se consigne la mise en œuvre : la convention du registre ne tient plus que par la commande et la relecture. Aucun ADR n'a encore été écrit depuis ce gabarit.
- Action : Remettre dans le gabarit `id: <PRÉFIXE>-<NNNN>`, la ligne `- **Statut** : Proposed | Accepted | Superseded | Rejected` (avec la date et l'origine), la section « Mise en œuvre » et les sous-titres en français, ou bien amender GEN-0073 par un ADR et aligner README.md, documentation.md et /minos:adr sur le nouveau modèle ; ajouter à la règle Archgate ou à un gate un contrôle du gabarit (identifiant à quatre chiffres, sections exigées).

## Constats ouverts revus

| ID | Statut | Réserve au 19/12 |
|---|---|---|
| AUD-SEC-21 | Ouvert | — |
| AUD-QUA-27 | Ouvert | — |
| AUD-TST-22 | Ouvert | — |
| AUD-TST-23 | Ouvert | — |

## Code nouveau revu

- **Gabarit d'ADR** (PR #905) : modèle Standard du skill adr-policy au format Archgate (critères de décision, alternatives, réversibilité, contrôle automatique et manuel) ; contredit la convention du registre (AUD-QUA-28). Aucun autre code nouveau.

## Ce qui reste

- **Sprint 19** (pas commencé) : AUD-SEC-21, AUD-QUA-27, AUD-TST-22, AUD-TST-23, AUD-QUA-28.
- **Réserves de fermeture** (non comptées dans la note) : voir le fichier `findings.md`.
- **Tâches manuelles** : la case 2.4 d'AUD-SEC-01 et les cases 2.4 et 5.3 des garde-fous restent décochées dans les archives (le suivi porte la preuve) ; montée du `ref` d'Archgate à chacune de ses publications ; échéance de la dérogation OSV au 2027-01-15.
- **ADR à faire accepter** : SEC-0083 et DATA-0085.
- **Mesures manuelles** : référence du banc (AUD-PERF-13), jeu de 100 000 documents, mesures PIT de minos-storage et minos-explorer, rotation des journaux sous Docker.
