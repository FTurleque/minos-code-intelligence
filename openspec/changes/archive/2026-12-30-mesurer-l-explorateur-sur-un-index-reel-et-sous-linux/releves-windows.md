# Relevé réduit sous Windows

**Provisoire, exécution réduite.** Ce relevé montre que le lanceur et le harnais fonctionnent et que deux exécutions se
comparent. Ses durées ne sont ni une référence, ni un seuil, ni une qualification.

| | |
|---|---|
| Date | 2026-12-30 |
| Commit | `41eef2674` |
| Système | Windows 10, version 10.0.19045 |
| Machine | AMD Ryzen 7 5700G, 16 processeurs logiques, 48 Gio de mémoire |
| JVM | OpenJDK 21.0.12.1 (Microsoft), `-Xmx8g` |
| Stockage | local |
| Jeu | `local-n25000-d768` : 25 000 documents synthétiques, dimension 768, provider `local-hash`, graine 42 |
| Réglages | `-Only local:25000 -Warmup 1 -Iterations 3` |
| Nombre d'exécutions | 2 : la première sous PowerShell 7.6.11, la seconde sous Windows PowerShell 5.1 |

## Ce qui doit être identique

| Mesure | Exécution 1 | Exécution 2 |
|---|---|---|
| Documents | 25 000 | 25 000 |
| Passes sur l'index | 2 | 2 |
| Vecteurs lus | 50 000 | 50 000 |
| Points de la projection | 25 000 | 25 000 |

Les deux exécutions se terminent avec le code 0, sans refus, et `git status --porcelain` du dépôt reste vide.

## Durées, à titre indicatif

| Mesure | Exécution 1 | Exécution 2 |
|---|---|---|
| Durée totale de la JVM | 22 s | 18 s |
| Préparation de la projection | 3,9 s | 3,4 s |
| Liste, première page (p50) | 12 ms | 12 ms |
| Détail (p50) | 21 ms | 18 ms |
| Voisins (p50) | 0,92 s | 0,64 s |
| Points de la projection (p50) | 58 ms | 18 ms |
| Recherche sémantique (p50) | 0,70 s | 0,55 s |

## Source des chiffres

Chaque exécution écrit ses fichiers dans son dossier de sortie, hors du dépôt ; ils ne sont pas versionnés.

- Documents, passes, vecteurs lus, points et durées des routes : lignes `METRIC` de `result.tsv`.
- Durée totale et code de sortie : `elapsedSeconds` et `exitCode` de `summary.json`.
- Commit, système, processeur, mémoire, JVM et réglages : `environment.txt`. Version de PowerShell : notée au lancement.

## Limites

- Trois itérations par route : p50 et p95 n'ont pas de valeur statistique.
- D'autres programmes, dont des builds, pouvaient tourner sur la machine. L'écart entre les deux exécutions le montre.
- Jeu synthétique : ces chiffres ne disent rien d'un index réel, de PostgreSQL ni de Linux.
