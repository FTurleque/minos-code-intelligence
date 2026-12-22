---
id: SEC-0061
title: "Écrire un fichier privé à deux niveaux de confidentialité"
domain: security
rules: true
files: ["scripts/architecture/private-io-allowlist.json", "scripts/architecture/check-private-io.py", "minos-engine/src/main/java/com/minos/io/PrivateLocalStorage.java"]
---

# Écrire un fichier privé à deux niveaux de confidentialité

## Context

MINOS écrit des fichiers que seul le compte de l'utilisateur doit lire. Le garde `scripts/architecture/check-private-io.py` interdit de créer ou d'écrire un fichier hors des primitives d'E/S (`PrivateLocalStorage`, `DurableAtomicFile`, `ConfinedFileOpener`, `BoundedFileLease`) et fige les occurrences existantes dans une liste de tolérance nominative.

Un snapshot de plusieurs centaines de Mo, un téléchargement ou l'extraction d'une archive ne tiennent pas en mémoire. Il faut les écrire **en flux**, ce que `writePrivateFile(Path, byte[])` ne sait pas faire. Or ces écritures ne demandent pas toutes la même garantie :

- un fichier de plan de contrôle ou de snapshot est écrit **une fois** et doit être privé et vérifié ;
- l'extraction d'une archive crée des milliers de fichiers dans un arbre dont la racine est déjà privée. Durcir un fichier, c'est réécrire sa liste de contrôle d'accès (DACL) à la première rencontre. Sous Windows, cela coûte 61 ms par fichier, contre 0,46 ms pour une création sans durcissement ;
- sous Windows, un répertoire que MINOS a rendu privé n'hérite pas des droits de son parent. Durcir les fichiers d'un arbre que lit le conteneur du bac à sable retirerait à ce conteneur l'accès qu'il obtient par héritage.

### Critères de décision

1. Un fichier de plan de contrôle est vérifié privé avant d'être rendu à l'appelant. Ce critère prime.
2. L'extraction en masse reste utilisable et ne retire pas l'accès hérité du bac à sable.
3. `PrivateLocalStorage` ne reçoit aucun appel brut nouveau.
4. La garantie la plus faible est nommée, jamais présentée comme la plus forte.

### Alternatives

Étudiées dans le design du changement `completer-les-primitives-d-e-s-privees` (2026-10-18) :

- **Option A, un seul niveau durci partout** — écartée : le coût par fichier rend l'extraction inutilisable et l'accès hérité du conteneur Windows est perdu.
- **Option C, deux ouvertures sans création exclusive durcie** — écartée : `BoundedProcessOutput.openTarget` et `DistributedArtifactBundleStore.copyBounded` referaient cette séquence à la main.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire sur l'option B proposée le 2026-10-18, constat AUD-SEC-03 de l'audit du 2026-10-10.

L'option B est retenue : deux niveaux de confidentialité et trois ouvertures en flux dans `PrivateLocalStorage`.

- **Niveau durci**, deux ouvertures :
  - `openPrivateOutputStream` crée un fichier privé ou durcit celui qui existe, puis le tronque et l'ouvre sans suivre de lien ;
  - `createPrivateOutputStream` crée le fichier de façon exclusive, durcie et vérifiée. Elle sert aux fichiers que MINOS relit dans un dossier où le provider peut écrire.
- **Niveau arbre privé**, une ouverture : `openNewTreeFile` crée le fichier de façon exclusive, sans suivre de lien. Les droits POSIX `0600` sont demandés à la création ; sous Windows, l'ACL est héritée du dossier. La primitive ne réécrit **aucune** DACL et ne revérifie pas le fichier.

Le niveau arbre privé est **partiel** par construction : la confidentialité d'un tel fichier est celle de sa racine. Cette racine est rendue privée par `ensurePrivateDirectory` ou, pour un arbre lu par un provider, acquise par héritage. La Javadoc et `docs/developer/quality-gates.md` déclarent cette limite.

Tout appelant du niveau arbre nomme, dans son test, la racine privée dont il hérite.

Le niveau durci est réservé aux fichiers de plan de contrôle et de snapshot, jamais à la copie en masse. Il n'existe pas de primitive de copie : une copie est une lecture confinée suivie d'une écriture privée, composée par l'appelant.

Aucun site brut ne s'ajoute à `PrivateLocalStorage`. Les appels bruts de la primitive peuvent se répartir entre des classes de `com.minos.io` et de son adaptateur de plateforme, à condition que leur somme ne monte pas.

Périmètre : `com.minos.io` (`minos-engine`) et tous ses appelants. Hors périmètre : la vérification du propriétaire des dossiers privés.

## Do's and Don'ts

### Do

- Écrire un fichier de plan de contrôle ou de snapshot par `openPrivateOutputStream` ou `createPrivateOutputStream`.
- Extraire une archive ou remplir un arbre par `openNewTreeFile`, sous une racine déjà privée que le test de l'appelant nomme.
- Déclarer le niveau arbre comme partiel, dans la Javadoc et dans `docs/developer/quality-gates.md`.
- Composer une copie à partir d'une lecture confinée et d'une écriture privée.

### Don't

- Ne pas utiliser le niveau durci pour une copie en masse.
- N'ajouter aucun site brut dans `PrivateLocalStorage`.
- Ne pas présenter le niveau arbre comme une garantie vérifiée fichier par fichier.
- Ne pas ajouter de primitive de copie.

## Consequences

### Positive

- Les écritures en flux passent par les primitives sans copie en mémoire. `PrivateLocalStorage` garde ses cinq entrées dans la liste de tolérance, car les ouvertures réutilisent ses sites bruts.
- L'extraction en masse reste utilisable et conserve l'accès hérité du bac à sable.
- Un appel brut de plus dans ces classes échoue au garde.

### Negative

- `com.minos.io` compte cinq points d'entrée de plus : trois ouvertures en flux, une lecture par canal et une publication de répertoire.
- Sous Windows, le niveau durci coûte 61 ms par fichier créé et 0,95 ms par fichier déjà durci.

### Risks

- Le niveau arbre n'est pas vérifié par fichier : une racine mal protégée expose ce que l'on y écrit. La racine nommée dans le test de l'appelant et la revue réduisent ce risque.

### Réversibilité

Analyse du 2026-12-22 : revenir à un seul niveau durci demande de changer chaque appelant de `openNewTreeFile` et rend à l'extraction son coût par fichier. Aucun format persisté ne dépend du niveau choisi.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/architecture/check-private-io.py` (job `invariants`) et son auto-test `scripts/architecture/test_check_private_io.py` : aucun appel brut de création ou d'écriture hors des primitives, et aucun maximum de la liste de tolérance dépassé.
- `SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.rules.ts`, par `archgate check --adr SEC-0061` :
  - `private-local-storage-keeps-its-entries` refuse que la liste nommée par la constante `ALLOWLIST` du garde porte, pour `PrivateLocalStorage`, un autre nombre d'entrées que cinq. Le garde Python borne les occurrences de chaque entrée, mais accepte une entrée ajoutée ;
  - `three-stream-openings-exist` refuse l'absence de la déclaration `public static` de l'une des trois ouvertures. Aucun gate Python ne le contrôle.
- `PrivateLocalStorageStreamsTest` (`minos-engine`) : les trois ouvertures, le refus d'un lien, d'un nom déjà pris et d'un parent qui est un lien, et l'héritage de l'ACL sans réécriture sous Windows.
- `ConfinedFileOpenerChannelTest` et `DurableAtomicFileMoveDirectoryTest` (`minos-engine`) : lecture par canal et publication de répertoire.

### Manual Enforcement

- Tout appelant du niveau arbre nomme, dans son test, la racine privée dont il hérite.

## References

- Changement OpenSpec : `completer-les-primitives-d-e-s-privees` ; répartition des appels bruts : `decouper-les-classes-de-plus-de-800-lignes`.
- Audit : [suivi de l'audit du 2026-10-10](../../project/audits/archive/2026-10-10/SUIVI.md) (AUD-SEC-03).
- Mise en œuvre, contexte mesuré et options détaillées : [fiche SEC-0061](../../project/history/adr/mise-en-oeuvre/SEC-0061.md).
- Décisions liées : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (confinement des workers), [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (arbre lu par le conteneur Windows).
