## ADDED Requirements

### Requirement: Aucun motif de shell ne désigne une archive vérifiée de l'image
L'instruction `RUN` de `docker/Dockerfile.mcp.release` qui vérifie l'empreinte d'une archive SHALL ne porter aucun motif de shell (`*`, `?`, `[...]`) hors guillemets, avant comme après le contrôle. `check-tools-manifest.py` SHALL échouer sinon, en nommant l'`ARG` et la ligne.

#### Scenario: Archive désignée par un motif
- **GIVEN** l'auto-test du gate, avec le Dockerfile livré où `tar -xJf "${node_archive}"` devient `tar -xJf node-v*.tar.xz`
- **WHEN** `python scripts/quality/test_check_tools_manifest.py` est exécuté
- **THEN** le cas constate le refus, message nommant `NODE_LINUX_SHA256` et le motif

#### Scenario: Motif entre guillemets
- **GIVEN** l'auto-test du gate, avec une instruction qui écrit `'a*b'`, `"$?"` et `[ -d /opt ]`
- **WHEN** le même auto-test est exécuté
- **THEN** l'instruction est acceptée
