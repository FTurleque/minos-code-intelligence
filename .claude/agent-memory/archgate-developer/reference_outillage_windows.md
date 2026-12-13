---
name: outillage-windows
description: Pièges d'outillage d'un poste Windows constatés en session — run_gates sous Git Bash, tar, worktree, filtres de diff, garde de push, scratchpad partagé
metadata:
  type: reference
---

- `run_gates.py` complet se lance depuis Git Bash : sous PowerShell, `bash` peut être celui de WSL, et `test_fetch_verified.py` échoue sur un chemin de lecteur.
- `tar -x -C C:\…` lit `C:` comme un hôte distant : passer par `cygpath -u` ou `(cd dossier && tar -x)`.
- `git worktree remove` échoue (« Permission denied ») si un shell a son dossier courant dans l'arbre : en sortir avant.
- Un script Python qui filtre un diff lit et écrit en binaire (`sys.stdin.buffer`, `sys.stdout.buffer`), sinon les `\r\n` cassent `git apply`.
- `Path.read_text` puis `write_text` peut changer les fins de ligne d'un fichier extrait en CRLF ; le diff Git reste propre.
- Le garde de push refuse un nom de branche tenu par une variable : l'écrire en toutes lettres.
- Des sous-agents parallèles partagent le scratchpad : donner à chacun un sous-dossier nommé.
