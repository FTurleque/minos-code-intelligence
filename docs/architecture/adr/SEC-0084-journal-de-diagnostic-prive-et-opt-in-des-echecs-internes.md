---
id: SEC-0084
title: "Tracer un échec interne par une référence et par un journal privé désactivé par défaut"
domain: security
rules: false
---

# Tracer un échec interne par une référence et par un journal privé désactivé par défaut

## Context

Quand le serveur MCP, la CLI, l'API Java ou le worker WSL rencontre un défaut interne, l'appelant reçoit une erreur **opaque** : ni message d'exception, ni chemin, ni cause (`.claude/rules/securite.md`, règle 7). Sans trace dédiée, l'opérateur ne dispose que de la classe de l'exception et de celle de sa cause racine sur stderr. Pour un `NullPointerException`, il ne connaît ni la classe d'origine, ni la ligne, ni la pile.

Une trace doit respecter ces contraintes :

- le MCP est un serveur STDIO en **lecture seule** ([ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)) : stdout est réservé au protocole, et une surface de lecture n'écrit rien dans les données qu'elle consulte ;
- un message d'exception peut porter un chemin absolu, une chaîne de connexion ou un jeton (règles 2 et 7) ;
- aucune primitive d'E/S privée n'ouvre un fichier en ajout. En ajouter une demanderait des appels bruts, interdits hors des quatre primitives du garde `check-private-io.py` ;
- la règle A11 de `check-module-boundaries.py` interdit à une surface de nommer un type de `minos-engine` hors de deux tables qui ne font que décroître ([ARCH-0058](ARCH-0058-declarer-les-usages-de-modules.md), [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md)) ;
- les plans de requête Docker montent `MINOS_HOME` en lecture seule ;
- le jeu de clés de la requête du worker WSL est fermé, et `MINOS_*` est exclu de l'environnement des processus externes.

### Critères de décision

1. La trace ne révèle rien de plus à l'appelant et n'expose ni chemin ni secret. Ce critère prime.
2. L'opérateur relie une réponse opaque à l'endroit du code qui a échoué.
3. La surface répond de la même façon avec et sans journal.
4. Le garde d'E/S privées et les tables de frontières restent inchangés.

### Alternatives

Étudiées dans le design du changement `tracer-les-echecs-internes-des-surfaces` (2026-11-15) :

- **Écrire la pile sur stderr** — écarté : un message peut porter un chemin, et le démon Docker conserve stderr.
- **Une option `--debug` par commande** — écartée : le MCP et l'API n'ont pas de ligne de commande par appel.
- **N'écrire aucun message d'exception dans le journal** — écarté : le message est souvent la moitié du diagnostic, et la politique publique sait déjà juger s'il est sensible.
- **Un fichier unique en ajout, avec verrou et rotation** — écarté : il faudrait étendre une primitive et la liste nominative du garde.
- **Laisser la réponse du MCP sans référence** — écarté : quand plusieurs appels échouent, l'utilisateur ne pourrait pas dire quelle ligne lire.
- **Un volume d'écriture dédié en Docker** — écarté ici : il ouvre une écriture dans des conteneurs en lecture seule.
- **Capter le stderr du worker WSL** — écarté : il porte la sortie brute du provider, donc des chemins.

## Decision

**Statut : acceptée (2026-11-15).** Origine : constat AUD-QUA-02 de l'audit du 2026-11-15, changement `tracer-les-echecs-internes-des-surfaces`.

La trace d'un échec interne a **deux niveaux** : une ligne sans contenu sensible, toujours écrite, et un journal privé que l'opérateur active.

1. **Ligne de diagnostic sur stderr, toujours**, pour le MCP, l'API Java et l'installation Windows de la voie WSL.
   - Elle nomme l'opération, la classe de l'exception, la classe de la cause racine, la première trame de code MINOS de cette cause (`Classe.méthode:ligne`, ou `unknown`) et une **référence** de huit chiffres hexadécimaux tirée au hasard.
   - Elle ne contient jamais de message d'exception, de valeur d'argument ni de chemin.
   - L'erreur opaque du MCP reprend la référence : `(ref <référence>)`.
   - La CLI n'écrit que, journal actif, une ligne `diagnostic reference: <référence>` après sa ligne `error:`. Journal éteint, sa sortie est identique à l'octet.
2. **Journal privé, désactivé par défaut.** `MINOS_DIAGNOSTIC_LOG=enabled`, ou la propriété `minos.diagnostic.log`, qui prime, fait écrire à chaque échec interne **un fichier** `MINOS_HOME/logs/internal-failures/<instant>-<référence>.txt`. Ce fichier porte la chaîne de causes et leurs trames. Toute autre valeur laisse le journal éteint. Le journal est :
   - **privé** : `PrivateLocalStorage` crée le dossier et les fichiers (ACL sous Windows, `0700` et `0600` sous Linux) ;
   - **sans chemin ni secret** : un message d'exception n'y figure que si `PublicErrorMessages.looksSensitive` ne le juge pas sensible ; sinon un texte fixe le remplace. Le journal n'écrit lui-même aucune valeur d'argument, mais un message non sensible peut en reprendre une, comme un genre inconnu ou un motif de recherche ;
   - **borné** : 200 entrées, 60 entrées par minute, 8 causes, 64 trames par cause et 300 caractères par message. Au-delà de 200, les plus anciennes sont supprimées, parmi les seuls fichiers qui portent un nom d'entrée. Au-delà de 60 par minute, la rafale est abandonnée et dite une fois par fenêtre : un appelant ne peut pas inonder le journal ;
   - **écrit par les primitives existantes seulement** (`ensurePrivateDirectory`, `createPrivateOutputStream`, `DurableAtomicFile.deleteIfExists`) : un fichier entier par échec, donc ni ajout, ni verrou, ni renommage, et la liste nominative du garde d'E/S privées est inchangée ;
   - **sans effet sur la réponse** : s'il ne peut être ouvert ou écrit, l'entrée est abandonnée. L'indisponibilité est dite une fois par journal, par la classe de l'erreur, et la surface répond comme sans journal.

### Rapport à la lecture seule

Le journal n'est pas un état de la consultation. Il n'est écrit que sur un échec interne et réglage actif, dans un dossier qui lui est propre, hors des données que la surface lit.

Les exigences qui comparent l'arborescence de `MINOS_HOME` avant et après une consultation s'entendent **réglage absent**. Réglage actif, elles restent vraies tant qu'aucun échec interne ne survient ; sur un échec interne, seul `logs/internal-failures/` change.

### Façade et surfaces tracées

Les surfaces ne nomment aucun type du moteur. Elles passent par `InternalFailureReporter` (`minos-application`, `com.minos.application.diagnostics`) et par le rendu pur `InternalFailureTrace` (`minos-domain`). Le journal, `InternalFailureJournal`, vit dans `minos-engine`, `com.minos.io`. Les tables A11 et le pom de chaque surface sont inchangés.

Les surfaces tracées sont le serveur MCP, l'API Java, la CLI (cadre commun et lanceur), le worker WSL et l'explorateur. `minos explorer serve` lie le journal par `InternalFailureReporter` et rend sa réponse `500` avec la référence.

Seul l'échec interne est tracé. Une erreur d'usage (`UsageException`, document inconnu compris) ne l'est pas, ni un refus attendu : index remplacé pendant la lecture, projet inconnu, registre illisible, refus de mémoire.

### Worker WSL

Le journal n'est pas écrit dans la distribution : son stderr est jeté et le réglage n'y entre pas. Avant sa ligne de statut, le worker émet une ligne `DIAGNOSTIC` du protocole `minos-wsl-worker-v1`. Elle porte la référence, les classes, l'origine et quelques trames, sans message ni chemin. L'installation Windows ne l'accepte que si elle suit une grammaire fermée de longueur bornée, puis journalise de son côté. Le protocole de requête est inchangé.

Périmètre : `minos-domain`, `minos-engine`, `minos-application`, les surfaces MCP, CLI, API Java et explorateur, et la voie WSL de `minos-runtime-local`. Hors périmètre : le journal privé en Docker et dans la distribution WSL, déclaré **non supporté**. En Docker, les données sont en lecture seule et la ligne stderr reste lisible par `docker compose logs` ; un volume d'écriture dédié en Docker est une décision séparée de `distribution-docker`.

## Do's and Don'ts

### Do

- Faire passer tout échec interne opaque d'une surface par `InternalFailureReporter` : ligne stderr et référence, puis entrée de journal quand le réglage est actif.
- Écrire dans le journal privé uniquement par `PrivateLocalStorage` et `DurableAtomicFile`, un fichier entier par échec.
- Tenir le journal éteint sans réglage `enabled`, et ne jamais recopier la valeur du réglage.
- Rendre la même réponse avec et sans journal, y compris quand il est indisponible.
- Valider une ligne de diagnostic du worker contre sa grammaire fermée avant de la journaliser ou de la rendre.
- Ne rendre à l'appelant un message d'argument que pour une `UsageException` (`minos-domain`). Toute autre `IllegalArgumentException` levée pendant l'appel (MCP, API Java, explorateur) est un défaut interne : réponse opaque (MCP, explorateur) ou `EXECUTION_FAILURE` (API Java), et trace.

### Don't

- Ne pas écrire de message d'exception jugé sensible, de valeur d'argument, d'environnement ni de chemin absolu dans la ligne stderr ni dans une entrée.
- Ne pas faire nommer `InternalFailureJournal`, ni aucun type de `com.minos.io`, par le code de production d'une surface ; ne pas allonger les tables A11 pour cela.
- Ne pas tracer une erreur d'usage ni un refus attendu.
- Ne pas ouvrir un fichier en ajout, ni verrouiller ni renommer dans le journal ; ne pas ajouter d'entrée à `private-io-allowlist.json` pour lui.
- Ne pas transmettre le réglage au worker ni dans l'environnement d'un processus externe.

## Consequences

### Positive

- L'opérateur relie la réponse opaque d'un client à sa ligne stderr puis, s'il l'a activé, à la pile. La réponse opaque ne gagne qu'une référence sans signification.
- Un seul composant décrit un échec interne pour toutes les surfaces.

### Negative

- L'erreur générique du MCP porte un suffixe de référence : un client la compare par son préfixe, non à l'égalité.
- Journal actif, un échec interne écrit un fichier dans `MINOS_HOME` depuis un processus de lecture seule.
- En Docker et dans la distribution WSL, un échec se diagnostique sans pile privée.

### Risks

- Un message jugé non sensible par la politique publique peut porter quand même une donnée de projet. Le journal est privé, opt-in et borné ; ne plus conserver aucun message est possible sans changer le format.
- Une rafale d'échecs remplit la borne et chasse une entrée utile. La ligne stderr reste conservée.
- Les tests exercent les deux côtés du worker WSL séparément ; aucune preuve de bout en bout sur une vraie distribution n'existe.

### Réversibilité

Retirer le réglage éteint le journal ; les fichiers de `logs/` restent et se suppriment à la main. Retirer la référence de l'erreur du MCP changerait de nouveau une réponse que des clients comparent. Aucune donnée de MINOS ne dépend du journal.

## Compliance and Enforcement

### Automated Enforcement

- Rendu, journal et façade : `InternalFailureTraceTest` (`minos-domain`), `InternalFailureJournalTest` (`minos-engine`, dont deux JVM filles), `InternalFailureReporterTest` (`minos-application`).
- Surfaces : `MinosMcpInternalFailureTraceTest`, `CliInternalFailureTraceTest`, `MinosApiInternalFailureTraceTest`.
- Voie WSL : `WslLinuxWorkerDiagnosticTest`, `WslIndexWorkerDiagnosticTest`, `WorkerDiagnosticTest`.
- `scripts/architecture/check-private-io.py` (job `invariants`) : aucun appel brut nouveau, liste nominative inchangée.
- `scripts/architecture/check-module-boundaries.py` (job `invariants`) et `ModuleArchitectureTest` (`minos-app`) : tables A11 inchangées.
- Règle Archgate `mcp-no-process-or-file-write` d'ARCH-0017 : aucune écriture dans `minos-mcp/src/main`. Le journal est écrit derrière la façade de `minos-application`.

### Manual Enforcement

- Toute surface nouvelle ou modifiée qui rend une erreur opaque appelle la façade.
- Aucune ligne de diagnostic ne rend un message ou un argument.

## References

- Changement OpenSpec : `tracer-les-echecs-internes-des-surfaces` ; audit du 2026-11-15, AUD-QUA-02.
- Vue : [`journalisation.md`](../diagrams/capacites/journalisation.md) ; utilisateur : [`diagnostic-d-un-echec-interne.md`](../../user/diagnostic-d-un-echec-interne.md).
- Règles de sécurité : `.claude/rules/securite.md`, règles 2, 6 et 7.
- Mise en œuvre et emplacement des branchements : [fiche SEC-0084](../../project/history/adr/mise-en-oeuvre/SEC-0084.md).
- Décisions liées : [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [SEC-0079](SEC-0079-indexation-java-depuis-windows-par-wsl2.md) (voie WSL).
