## MODIFIED Requirements

### Requirement: Les liens et ancres des documents courants mènent à leur cible
Dans les fichiers Markdown suivis de `docs/` et `.claude/`, hors `docs/project/history/` et `docs/project/audits/`, la cible d'un lien relatif SHALL exister à la casse près, et son ancre SHALL correspondre à un titre du fichier visé. `check-archived-change-links.py` SHALL échouer sinon en nommant le fichier, la ligne et la cible. Sa règle sur les archives OpenSpec SHALL NOT changer.

#### Scenario: Ancre sans titre
- **GIVEN** un document courant qui lie `page.md#ancien-titre`, la page n'ayant que « Nouveau titre »
- **WHEN** `python scripts/docs/test_check_archived_change_links.py` est exécuté
- **THEN** le cas constate un refus qui nomme le fichier, la ligne et l'ancre

#### Scenario: Document visé absent
- **GIVEN** un document de `docs/developer/` ou de `.claude/rules/` qui lie un ADR déplacé
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Ancres valides
- **GIVEN** des liens vers un titre accentué, un titre qui contient du code en ligne et le deuxième de deux titres identiques
- **WHEN** le même auto-test est exécuté
- **THEN** aucun n'est refusé

#### Scenario: Historique
- **GIVEN** un lien cassé dans `docs/project/audits/archive/`
- **WHEN** le même auto-test est exécuté
- **THEN** il n'est pas signalé

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des références
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Frontière du périmètre
- **GIVEN** le même lien cassé écrit tour à tour dans `docs/architecture/adr/`, `docs/user/`, `docs/project/roadmap/`, `docs/project/governance/`, `docs/project/sprints/` et `.claude/agents/`, puis dans le `SUIVI.md` d'un audit daté
- **WHEN** le même auto-test est exécuté
- **THEN** chaque document courant est refusé, message nommant le fichier, et le suivi d'audit ne l'est pas
