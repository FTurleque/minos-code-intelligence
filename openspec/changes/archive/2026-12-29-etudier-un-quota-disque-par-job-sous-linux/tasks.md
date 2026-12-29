## 1. Étude

- [x] 1.1 Q1 et Q2 sous WSL2 (Ubuntu 24.04 du poste), avec un compte ordinaire ; noter noyau, bubblewrap et état d'AppArmor, et étiqueter chaque sortie « WSL2 ». Vérifier : pour chaque borne, l'écriture à la borne réussit et la suivante échoue ; AppArmor étant désactivé sous ce noyau, Q1 est écrite « non répondu sur la cible », sans être tenue pour positive
- [x] 1.2 Q3 : relever les racines inscriptibles dans `LinuxBubblewrapWorkerSandboxBackend` et la supervision d'écriture, puis répondre pour chacune. Vérifier : aucune racine relevée n'est sans réponse
- [x] 1.3 Q4 et Q5. Q4 se mesure sur un index réel si l'un est disponible sous WSL, sinon elle est écrite « non mesurée ». Vérifier : chaque chiffre porte sa machine et son nombre d'exécutions, ou la question porte « non répondu »

## 2. Textes

- [x] 2.1 Écrire `docs/project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md` : questions, commandes, sorties, limites, conclusion selon D4 ; ajouter la note aux index de documentation qui listent ce dossier. Vérifier : une personne peut rejouer chaque essai avec les seules commandes de la note
- [x] 2.2 Réécrire R-11, DT-13 et les lignes de la feuille de route selon la conclusion. Vérifier : SEC-0070 n'est pas modifié ; aucune de ces lignes ne promet un mécanisme portable ni l'ouverture du code distant

## 3. Clôture

- [x] 3.1 Remplir la matrice du design. Vérifier : chaque ligne renvoie à une section de la note
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict`. Vérifier : tout passe. La série complète des gates est lancée par le pilote, sur le résultat intégré
- [x] 3.3 Écrire dans le registre des risques la question que l'étude laisse au propriétaire : essayer Q1 sur un Ubuntu 24.04 natif, ou fermer DT-13. Vérifier : la question y figure, avec un renvoi à la note

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- Propriétaire : répondre à la question de 3.3. Seul un Ubuntu 24.04 natif, avec la restriction AppArmor des espaces de noms, tranche Q1.

## Workflow follow-up

- Archiver par `openspec archive etudier-un-quota-disque-par-job-sous-linux -y` : aucune spec n'est modifiée.
