# Quota disque par job sous Linux

**Étude du 29 décembre 2026.** Question : un compte ordinaire peut-il donner à chaque job un espace d'écriture borné par le noyau, en octets et en nombre d'entrées, sans droit supplémentaire ?

**Conclusion : partielle.** Le mécanisme fonctionne sous WSL2. Il n'a pas été essayé sur Ubuntu 24.04 natif, la cible de qualification : l'étude ne conclut donc pas qu'il est faisable. Rien n'est implémenté. Le quota d'écriture de MINOS reste supervisé, et [SEC-0070](../../architecture/adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) est inchangé.

## Mécanisme étudié

Le `tmpfs` que bubblewrap monte lui-même se borne en octets, pas en entrées ([ADR-0041](../history/adr/0041-indexation-distante-de-code-non-fiable.md), § 3.1, ligne L1). L'étude déplace le montage :

1. un processus gardien crée un espace de noms utilisateur et y monte un `tmpfs` avec `size=` et `nr_inodes=` ;
2. bubblewrap démarre dans cet espace de noms et lie les racines inscriptibles depuis ce montage ;
3. à la fin du job, le parent recopie l'artefact sur le disque ; le montage disparaît avec le gardien.

## Machine des essais

Toutes les sorties de cette note viennent de cette machine, étiquetée **WSL2**.

| Élément | Valeur |
|---|---|
| Système | Ubuntu 24.04.3 LTS sous WSL2 |
| Noyau | 6.18.58.1-microsoft-standard-WSL2 |
| Mémoire | 23,4 Gio, plus 6 Gio d'échange |
| bubblewrap, util-linux | 0.9.0, 2.39.3 |
| AppArmor | désactivé (`/sys/module/apparmor/parameters/enabled` vaut `N`) |
| Restriction Ubuntu des espaces de noms | absente (`kernel.apparmor_restrict_unprivileged_userns` n'existe pas) |
| Compte | ordinaire, sans `sudo` |

## Réponses

| N° | Question | Réponse |
|---|---|---|
| Q1 | Montage sans droit ni réglage supplémentaire sur Ubuntu 24.04 ? | **Non répondu sur la cible.** Oui sous WSL2, où la restriction de la cible n'existe pas |
| Q2 | Octets et entrées bornés sous bubblewrap ? | **Oui**, à la borne exacte pour un fichier unique ; les octets se comptent en pages allouées (WSL2) |
| Q3 | Toutes les racines dans ce montage, artefact lisible après le job ? | **Oui pour les quatre racines de l'essai B** (WSL2), si un gardien garde le montage ouvert jusqu'à la copie |
| Q4 | Coût dans la limite mémoire du job ? | **Mesuré sur un petit projet seulement** : aucun surcoût prouvé. Tout octet écrit dans le `tmpfs` compte dans la limite, sans pouvoir être récupéré |
| Q5 | Une image montée par `fuse2fs` évite-t-elle ce coût ? | **Non répondu** : `fuse2fs` est absent de la machine, et l'installer demande les droits d'administrateur |

### Q1 — Le montage par un compte ordinaire

Sous WSL2, le montage réussit sans `sudo` (essai A). Cela ne vaut pas pour la cible. Ubuntu 24.04 y restreint les espaces de noms des programmes sans profil AppArmor, et le profil que MINOS demande de charger, `bwrap-userns-restrict`, vise bubblewrap ([prérequis](../../user/remote-indexing.md)). Or ici, c'est `unshare` qui monte le `tmpfs`, avant bubblewrap. La cible pourrait donc exiger un réglage de plus ; seul un essai le dira.

### Q2 — Les deux bornes

Essai A, sous bubblewrap :

| Dimension | Borne | À la borne | Juste au-delà |
|---|---|---|---|
| Octets | 1 048 576 | 1 048 576 octets écrits, code 0 | 1 048 577 demandés : `No space left on device` |
| Entrées | 10, racine du montage comprise | 9 fichiers créés | le 10ᵉ : `No space left on device` |

Depuis le bac à sable, la tentative d'agrandir le montage par `mount -o remount` est refusée (essai A).

Le `tmpfs` compte les pages allouées, pas la taille des fichiers. Une page fait ici 4 Kio : 256 fichiers d'un octet remplissent 1 Mio, et l'écriture dans le 257ᵉ est refusée (essai A). La borne en octets n'est donc exacte que pour des fichiers qui remplissent leurs pages.

### Q3 — Les racines inscriptibles

Racines relevées dans `LinuxBubblewrapWorkerSandboxBackend.java:315-324` et `ProcessIndexerExecutor.java:512-519`. L'essai B inventorie en plus, depuis le bac à sable, ce qui reste inscriptible dans le montage étudié :

| Racine | Aujourd'hui | Dans le montage borné |
|---|---|---|
| Espace de travail du provider | disque, supervisée | oui ; le parent y copie les sources par `/proc/<gardien>/root` |
| Dossier de l'artefact | disque, supervisée | oui ; lu et recopié par le parent après le job |
| Dossier du run | disque, supervisée | oui ; les journaux que MINOS y écrit compteraient dans la borne |
| `/tmp` | mémoire, comptée dans la limite du job | oui, lié depuis le montage |
| `/dev/shm` | mémoire, comptée dans la limite du job | oui, lié depuis le montage |
| `/` et `/dev`, créés par bubblewrap | mémoire, comptée dans la limite du job | hors du montage ; l'essai B les remet en lecture seule par `--remount-ro`, ce que MINOS ne fait pas aujourd'hui |

La borne est commune aux quatre racines de l'essai B (WSL2) : espace de travail, dossier du run, `/tmp` et `/dev/shm`. L'artefact y est écrit dans le dossier du run. Avec 40 entrées, dont 9 déjà prises, 31 créations réussissent sur 32, réparties sur quatre racines. Avec 1 Mio, deux fichiers de 600 000 octets dans deux racines ne tiennent pas : le second est refusé.

Conditions pour une réalisation :

- un gardien garde le montage ouvert jusqu'à la fin de la copie, y compris après un échec : sans lui, le montage et son contenu disparaissent avec le job ;
- l'artefact doit être recopié sur le disque. Certains providers l'écrivent aujourd'hui directement à sa place finale (`AbstractScipProcessPlanFactory.java:46`), sans copie ;
- le reste du dossier du run doit être recopié aussi : les deux journaux du provider et `process.txt` (`ProcessIndexerExecutor.java:173-175`) et, après un échec, l'artefact archivé (`:228`).

### Q4 — Le coût en mémoire

**Mesure sur un index réel** (essai D, WSL2) : indexation hors ligne par scip-java 0.13.2 d'un projet Maven d'essai, sous `MemoryMax=8G` et sans échange. Pic lu dans `memory.peak`, cinq exécutions par montage, en alternance.

| Montage | Pic mémoire, minimum à maximum | Médiane |
|---|---|---|
| Disque | 346 à 476 Mio | 352 Mio |
| `tmpfs` borné à 64 Mio | 327 à 358 Mio | 346 Mio |

Le montage « Disque » diffère de MINOS sur un point : l'essai y lie `/tmp` depuis le disque, alors que MINOS monte déjà `/tmp` en `tmpfs`. Les fichiers temporaires comptent donc dès aujourd'hui dans la limite du job, ce que cette ligne ne mesure pas.

Le maximum sur disque, 476 Mio, est la toute première exécution de la série ; les quatre suivantes vont de 346 à 359 Mio. Les plages se recouvrent et l'écart des médianes, environ 6,5 Mio, ne prouve ni surcoût ni gain. Une première série de cinq exécutions donnait l'écart inverse, environ 13 Mio de plus en `tmpfs`.

Ce projet est trop petit pour prédire le coût d'un grand : il laisse 41 Kio sur le montage, face à une JVM de plusieurs centaines de Mio.

**Ce que coûte un octet écrit** (essai C, WSL2, une exécution) : 24 Mio écrits sous une limite mémoire de 16 Mio.

| Destination | Résultat |
|---|---|
| Disque | 24 Mio écrits, code 0 : le noyau récupère le cache |
| `tmpfs` | processus tué par le noyau, code 137, `oom_kill 1` |

Le quota d'écriture et la limite mémoire valent chacun 8 Gio (`ProviderWriteQuota.java:23`, `LinuxBubblewrapWorkerSandboxBackend.java:60`). Avec un `tmpfs`, les écritures du job entament sa mémoire : les deux budgets ne peuvent plus être pleins en même temps. Le besoin réel d'un grand projet n'est pas mesuré.

### Q5 — Une image de fichier

Créer une image ext4 réussit sans droit (essai C). La monter par le noyau échoue : `failed to setup loop device`. La voie `fuse2fs` n'a pas été essayée : le paquet n'est pas installé.

## Limites

- Une seule machine, sous WSL2, sans AppArmor actif.
- Les essais reproduisent les options de bubblewrap utiles à la question. Ils n'exécutent pas MINOS.
- Windows est hors du sujet : l'ADR-0041, § 3.2, y a écarté les trois mécanismes étudiés.
- Un quota par job ne rouvre pas à lui seul l'indexation distante de code non fiable : il faudrait un besoin confirmé et un ADR qui remplace SEC-0070.

## Décision du propriétaire

Le 30 décembre 2026, le propriétaire clôt DT-13 **sans essai** sur Ubuntu 24.04 natif (voir le [registre des risques](../../architecture/risks/register.md)). La conclusion reste partielle : la faisabilité sur la cible de qualification n'est ni établie ni écartée.

## Rejouer les essais

Prérequis :

- essais A et B : `bwrap`, `unshare` et `nsenter` ;
- essais C et D : en plus, un gestionnaire systemd utilisateur ;
- essai C : `mkfs.ext4` sous `/usr/sbin` ;
- essai D : un JDK autonome, dont la configuration n'est pas sous `/etc`, Maven 3.9, scip-java installé par MINOS et un dépôt Maven déjà rempli.

Aucun essai n'emploie `sudo`. Chaque script travaille dans un dossier temporaire de `/var/tmp` et le supprime. Le montage vit dans un espace de noms privé, que `/proc/mounts` de l'hôte ne montre jamais. Chaque script compte donc, à la fin, les processus du compte qui voient encore ce montage : à 0, plus aucun processus ne le garde ouvert. L'essai B fait le même compte pendant que le gardien vit, et vérifie ensuite que le gardien est terminé. Enregistrer chaque bloc dans un fichier à fins de ligne LF.

État de la machine :

```bash
. /etc/os-release; echo "$PRETTY_NAME"; uname -r; bwrap --version; unshare --version
cat /sys/module/apparmor/parameters/enabled
cat /proc/sys/kernel/apparmor_restrict_unprivileged_userns
command -v fuse2fs
```

### Essai A — Bornes (Q1, Q2)

`bash bornes.sh`

```bash
#!/bin/bash
# bornes.sh
set -u
T=$(mktemp -d -p /var/tmp); export T; mkdir "$T/m"
trap 'rm -rf "$T"' EXIT
voient() { grep -l "$T" /proc/[0-9]*/mountinfo 2>/dev/null | wc -l; }
cat > "$T/octets.sh" <<'EOF'
for n in 1048576 1048577; do
  head -c $n /dev/zero > f; echo "$n octets demandes: code=$? ecrits=$(stat -c %s f)"; rm f
done
i=0; while [ $i -lt 1000 ] && head -c 1 /dev/zero > p$i; do i=$((i+1)); done
echo "fichiers d'un octet ecrits: $i ; page: $(getconf PAGESIZE) octets"
EOF
cat > "$T/entrees.sh" <<'EOF'
for i in 1 2 3 4 5 6 7 8 9 10; do touch e$i; echo "entree $i: code=$?"; done
rm e*
mount -o remount,size=4m /w; echo "agrandir le montage: code=$?"
EOF
# essai <options du tmpfs> <commande lancee dans l'espace de noms>
essai() { unshare --user --map-root-user --mount sh -c 'mount -t tmpfs -o "$1" tmpfs "$T/m" && cd "$T/m" && shift && "$@"' sh "$@"; }
bac=(bwrap --die-with-parent --new-session --unshare-all --cap-drop ALL
  --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib --symlink usr/lib64 /lib64
  --dev /dev --proc /proc --ro-bind "$T/octets.sh" /octets.sh --ro-bind "$T/entrees.sh" /entrees.sh
  --bind "$T/m" /w --chdir /w --)
echo "== Q1, compte $(id -u)"; essai size=1m,nr_inodes=10 grep "$T/m" /proc/mounts
echo "== Q2, octets sans bubblewrap"; essai size=1m sh "$T/octets.sh" 2>&1
echo "== Q2, octets sous bubblewrap"; essai size=1m "${bac[@]}" sh /octets.sh 2>&1
echo "== Q2, entrees sous bubblewrap"; essai size=1m,nr_inodes=10 "${bac[@]}" sh /entrees.sh 2>&1
echo "processus qui voient encore le montage: $(voient)"
```

Sortie, WSL2 (le dossier temporaire est remplacé par `<essai>`) :

```text
== Q1, compte 1000
tmpfs <essai>/m tmpfs rw,relatime,size=1024k,nr_inodes=10,uid=1000,gid=1000 0 0
== Q2, octets sans bubblewrap
1048576 octets demandes: code=0 ecrits=1048576
head: write error: No space left on device
1048577 octets demandes: code=1 ecrits=1048576
head: write error: No space left on device
fichiers d'un octet ecrits: 256 ; page: 4096 octets
== Q2, octets sous bubblewrap
1048576 octets demandes: code=0 ecrits=1048576
head: write error: No space left on device
1048577 octets demandes: code=1 ecrits=1048576
head: write error: No space left on device
fichiers d'un octet ecrits: 256 ; page: 4096 octets
== Q2, entrees sous bubblewrap
entree 1: code=0
entree 2: code=0
entree 3: code=0
entree 4: code=0
entree 5: code=0
entree 6: code=0
entree 7: code=0
entree 8: code=0
entree 9: code=0
touch: cannot touch 'e10': No space left on device
entree 10: code=1
mount: /w: permission denied.
       dmesg(1) may have more information after failed mount system call.
agrandir le montage: code=32
processus qui voient encore le montage: 0
```

### Essai B — Racines et lecture de l'artefact (Q3)

`bash racines.sh`

```bash
#!/bin/bash
# racines.sh
set -u
T=$(mktemp -d -p /var/tmp)
trap 'exec 9>&-; wait; rm -rf "$T"' EXIT
H="$T/home"; W="$H/workspaces/w"; R="$H/runs/r"
mkdir "$H"; mkfifo "$T/fin"
voient() { grep -l "$T" /proc/[0-9]*/mountinfo 2>/dev/null | wc -l; }
cat > "$T/inventaire.sh" <<'EOF'
# Essaie une creation dans chaque montage visible.
while read -r _ point type _; do
  case "$type" in proc|sysfs|devpts|cgroup2|mqueue) continue ;; esac
  [ -d "$point" ] || continue
  if touch "$point/essai" 2>/dev/null; then rm "$point/essai"; echo "inscriptible: $point"; fi
done < /proc/self/mounts
EOF
# Le gardien monte 1 Mio et 40 entrees, puis attend.
unshare --user --map-root-user --mount sh -c "
  mount -t tmpfs -o size=1m,nr_inodes=40 tmpfs '$H' && mkdir -p '$W' '$R' '$H/tmp' '$H/shm' && echo pret > '$T/pret'
  read _ < '$T/fin'" &
G=$!
exec 9<>"$T/fin"
for _ in $(seq 50); do [ -s "$T/pret" ] && break; sleep 0.1; done
[ -s "$T/pret" ] || { echo "montage refuse"; kill "$G"; exit 1; }
V="/proc/$G/root"
job() {
  nsenter --preserve-credentials --user --mount --target "$G" -- bwrap --die-with-parent --new-session \
    --unshare-all --cap-drop ALL --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib \
    --symlink usr/lib64 /lib64 --dev /dev --proc /proc --ro-bind "$T/inventaire.sh" /inventaire.sh \
    --bind "$H/tmp" /tmp --bind "$H/shm" /dev/shm --bind "$W" "$W" --bind "$R" "$R" \
    --remount-ro /dev --remount-ro / --chdir "$W" -- "$@"
}
libres() { stat -f -c '%c entrees au total, %d libres' "$V$H"; }
echo "== Le parent depose une source ; l'hote ne voit pas le montage"
echo source > "$V$W/source.txt"; echo "code=$? ; entrees vues par l'hote: $(ls -A "$H" | wc -l)"
echo "gardien vivant, processus qui voient encore le montage: $(voient)"
echo "== Racines inscriptibles depuis le bac a sable"
job sh /inventaire.sh | sed "s#$T#<essai>#"
echo "== Le job ecrit l'artefact, se termine, puis le parent le recopie"
job sh -c "cat source.txt > '$R/index.scip'"; echo "job: code=$?"
cp "$V$R/index.scip" "$T/artefact"; echo "copie: code=$? contenu=$(cat "$T/artefact")"
echo "== Entrees, borne commune"; libres
job sh -c "i=0; for d in '$W' '$R' /tmp /dev/shm; do for n in 1 2 3 4 5 6 7 8; do
  touch \$d/e\$n && i=\$((i+1)); done; done 2>/dev/null; echo \"32 creations demandees, \$i reussies\""; libres
echo "== Octets, borne commune"; rm "$V$R"/e* "$V$W"/e*
job sh -c "head -c 600000 /dev/zero > '$W/a'; echo \"premiere racine: code=\$?\"
  head -c 600000 /dev/zero > '$R/b'; echo \"seconde racine: code=\$?\"" 2>&1
echo "== Fin du gardien"; echo fin >&9; wait "$G"
kill -0 "$G" 2>/dev/null && echo "gardien: vivant" || echo "gardien: termine"
echo "processus qui voient encore le montage: $(voient) ; entrees vues par l'hote: $(ls -A "$H" | wc -l)"
```

Sortie, WSL2 :

```text
== Le parent depose une source ; l'hote ne voit pas le montage
code=0 ; entrees vues par l'hote: 0
gardien vivant, processus qui voient encore le montage: 1
== Racines inscriptibles depuis le bac a sable
inscriptible: /tmp
inscriptible: /dev/shm
inscriptible: <essai>/home/workspaces/w
inscriptible: <essai>/home/runs/r
== Le job ecrit l'artefact, se termine, puis le parent le recopie
job: code=0
copie: code=0 contenu=source
== Entrees, borne commune
40 entrees au total, 31 libres
32 creations demandees, 31 reussies
40 entrees au total, 0 libres
== Octets, borne commune
premiere racine: code=0
head: error writing 'standard output': No space left on device
seconde racine: code=1
== Fin du gardien
gardien: termine
processus qui voient encore le montage: 0 ; entrees vues par l'hote: 0
```

### Essai C — Mémoire et image de fichier (Q4, Q5)

`bash memoire.sh`

```bash
#!/bin/bash
# memoire.sh
set -u
export XDG_RUNTIME_DIR=/run/user/$(id -u)
T=$(mktemp -d -p /var/tmp); export T; mkdir "$T/m"
trap 'rm -rf "$T"' EXIT
voient() { grep -l "$T" /proc/[0-9]*/mountinfo 2>/dev/null | wc -l; }
cat > "$T/ecrire.sh" <<'EOF'
[ "$1" = disque ] || monter='unshare --user --map-root-user --mount'
${monter:-} sh -c '[ "$1" = disque ] || mount -t tmpfs -o size=32m tmpfs "$T/m"
  exec head -c 25165824 /dev/zero > "$T/m/f"' sh "$1"
echo "$1: code=$? $(grep '^oom_kill ' "/sys/fs/cgroup$(cut -d: -f3 /proc/self/cgroup)/memory.events")"
EOF
borne() { systemd-run --user --scope -q -p MemoryMax=16M -p MemorySwapMax=0 -p OOMPolicy=continue -- "$@"; }
echo "== Q4, 24 Mio sous une limite de 16 Mio"
borne sh "$T/ecrire.sh" disque; stat -c '%s octets sur le disque' "$T/m/f"; rm "$T/m/f"
borne sh "$T/ecrire.sh" tmpfs 2>&1
echo "== Q5, image ext4 de 8 Mio"
truncate -s 8M "$T/image"; /usr/sbin/mkfs.ext4 -q -N 64 "$T/image"; echo "creation: code=$?"
unshare --user --map-root-user --mount sh -c 'mount -o loop "$T/image" "$T/m"' 2>&1 | sed "s#$T#<essai>#g"
command -v fuse2fs || echo "fuse2fs: absent"
echo "processus qui voient encore le montage: $(voient)"
```

Sortie, WSL2 :

```text
== Q4, 24 Mio sous une limite de 16 Mio
disque: code=0 oom_kill 0
25165824 octets sur le disque
Killed
tmpfs: code=137 oom_kill 1
== Q5, image ext4 de 8 Mio
creation: code=0
mount: <essai>/m: failed to setup loop device for <essai>/image.
fuse2fs: absent
processus qui voient encore le montage: 0
```

### Essai D — Index réel (Q4)

`bash index.sh <projet Maven> <dépôt Maven rempli> <JDK> <Maven> <classpath de scip-java> <répétitions>`

Le projet mesuré est `fixtures/java/java-multi-module`. Le dépôt Maven doit déjà contenir ses dépendances et ses plugins : l'indexation se fait hors ligne. Le classpath est celui qu'installe `minos tools install scip-java`. La mesure emploie Maven 3.9.16 et un JDK 25.

```bash
#!/bin/bash
# index.sh
set -u
if [ -z "${MODE:-}" ]; then
  export XDG_RUNTIME_DIR=/run/user/$(id -u)
  for _ in $(seq "$6"); do for MODE in disque tmpfs; do
    export MODE
    systemd-run --user --scope -q -p MemoryMax=8G -p MemorySwapMax=0 -- bash "$0" "$@"
  done; done
  exit
fi
if [ -z "${T:-}" ]; then
  T=$(mktemp -d -p /var/tmp); export T; mkdir "$T/h"
  if [ "$MODE" = tmpfs ]; then
    unshare --user --map-root-user --mount sh -c \
      'mount -t tmpfs -o size=64m,nr_inodes=20000 tmpfs "$T/h" && exec bash "$@"' sh "$0" "$@"
  else
    bash "$0" "$@"
  fi
  echo "processus qui voient encore le montage: $(grep -l "$T" /proc/[0-9]*/mountinfo 2>/dev/null | wc -l)"; rm -rf "$T"; exit
fi
DEPOT=$2; JDK=$3; MAVEN=$4; CP=$5; W="$T/h/w"; R="$T/h/r"
mkdir -p "$R/head" "$T/h/tmp"; cp -R "$1" "$W"; echo '<settings/>' > "$R/settings.xml"
CG="/sys/fs/cgroup$(cut -d: -f3 /proc/self/cgroup)"
bwrap --die-with-parent --new-session --unshare-all --cap-drop ALL \
  --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib --symlink usr/lib64 /lib64 \
  --dev /dev --proc /proc --bind "$T/h/tmp" /tmp --ro-bind "$JDK" "$JDK" --ro-bind "$MAVEN" "$MAVEN" \
  --ro-bind "$CP" "$CP" \
  --bind "$W" "$W" --bind "$R" "$R" --ro-bind "$DEPOT" "$DEPOT" --ro-bind "$CG" /sys/fs/cgroup \
  --setenv JAVA_HOME "$JDK" --setenv PATH "$JDK/bin:$MAVEN/bin:/usr/bin:/bin" \
  --chdir "$W" -- "$JDK/bin/java" -jar "$CP/scip-java-launcher.jar" index --output "$R/index.scip" \
  --targetroot "$R/scip-java-targetroot" -- --batch-mode --offline -s "$R/settings.xml" -gs "$R/settings.xml" \
  "-Dmaven.repo.local=$R/head" "-Dmaven.repo.local.tail=$DEPOT" clean verify -DskipTests > "$T/sortie" 2>&1
code=$?
[ $code = 0 ] || tail -20 "$T/sortie"
echo "$MODE: code=$code index=$(stat -c %s "$R/index.scip") pic=$(cat "$CG/memory.peak") ecrits=$(du -sb "$T/h" | cut -f1) entrees=$(find "$T/h" | wc -l) $(grep '^shmem ' "$CG/memory.stat")"
```

Sortie, WSL2 :

```text
disque: code=0 index=12705 pic=499113984 ecrits=41755 entrees=112 shmem 0
processus qui voient encore le montage: 0
tmpfs: code=0 index=12705 pic=365772800 ecrits=41755 entrees=112 shmem 118784
processus qui voient encore le montage: 0
disque: code=0 index=12705 pic=362823680 ecrits=41755 entrees=112 shmem 0
processus qui voient encore le montage: 0
tmpfs: code=0 index=12705 pic=347488256 ecrits=41755 entrees=112 shmem 118784
processus qui voient encore le montage: 0
disque: code=0 index=12705 pic=376291328 ecrits=41755 entrees=112 shmem 0
processus qui voient encore le montage: 0
tmpfs: code=0 index=12705 pic=375357440 ecrits=41755 entrees=112 shmem 118784
processus qui voient encore le montage: 0
disque: code=0 index=12705 pic=364113920 ecrits=41755 entrees=112 shmem 0
processus qui voient encore le montage: 0
tmpfs: code=0 index=12705 pic=342630400 ecrits=41755 entrees=112 shmem 118784
processus qui voient encore le montage: 0
disque: code=0 index=12705 pic=369205248 ecrits=41755 entrees=112 shmem 0
processus qui voient encore le montage: 0
tmpfs: code=0 index=12705 pic=362377216 ecrits=41755 entrees=112 shmem 118784
processus qui voient encore le montage: 0
```
