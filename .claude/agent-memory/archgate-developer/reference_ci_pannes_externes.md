---
name: ci-pannes-externes
description: Échecs de CI sans lien avec le contenu de la PR — miroirs et registres, JDK Ubuntu épinglé, avis OSV nouveau, jobs intermittents — et la réponse à chacun
metadata:
  type: reference
---

Lire le log avant de chercher une régression. Une relance partielle (`gh run rerun --failed`) n'est possible qu'une fois le run terminé ; relancer une seule fois.

- **Maven Central en 429 ou 404, miroirs Ubuntu en 503** : transitoire, parfois plus long que les réessais de l'image Docker. Un `Verify` peut échouer sur `curl: (22) … 429` après un `BUILD SUCCESS`. Passer par un miroir est une décision de chaîne d'approvisionnement du propriétaire.
- **Étape scip-java de l'image Docker** : elle se replie sur un miroir (`docs/developer/supply-chain.md`, « Téléchargement de scip-java dans l'image Docker »). « could not be fetched from any repository » se relance ; `scip-java-classpath.sha256: FAILED` ne se relance pas, les jars résolus diffèrent de ceux du catalogue : comparer la liste affichée au verrou.
- **Installation d'`openjdk-21` refusée** (`scripts/ci/install-linux-sandbox-toolchain.sh`) : le paquet Ubuntu est épinglé, chaque mise à jour trimestrielle d'OpenJDK le retire du miroir. Relever `PACKAGED_JDK_PACKAGE`.
- **`osv-scan` rouge sans dépendance touchée** : un avis vient d'être publié et toutes les PR échouent. Lire la ligne « Total N package affected », puis proposer dans une PR séparée une montée, ou une dérogation à échéance (`docs/developer/supply-chain.md`, « Verrous npm »).
- **`Verify` en échec en quelques secondes** (« main is not an ancestor ») : `main` a avancé, mettre la branche à jour.
- **« Transactional upgrade engine »** (sonde MCP de l'installation neuve) et job Windows coupé sans journal : intermittents.
- **PR `UNSTABLE`** : un job non exigé est rouge ; un script qui attend `CLEAN` ne se débloque pas tant qu'il n'est pas relancé et vert.

Montées de dépendances : skill `minos-dependency-update`.
