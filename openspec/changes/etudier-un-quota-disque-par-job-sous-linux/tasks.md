## 1. Étude

- [ ] 1.1 Q1 et Q2 sur un hôte Ubuntu 24.04 préparé selon « Prérequis opérateur — sandbox Linux » de `docs/user/remote-indexing.md`, sans autre réglage (machine, machine virtuelle ou runner de CI d'une branche jetable), avec un compte ordinaire ; noter noyau, bubblewrap et réglage AppArmor. Vérifier : pour chaque borne, l'écriture à la borne réussit et la suivante échoue ; en cas d'arrêt, la raison est écrite
- [ ] 1.2 Q3 : relever les racines inscriptibles dans `LinuxBubblewrapWorkerSandboxBackend` et la supervision d'écriture, puis répondre pour chacune. Vérifier : aucune racine relevée n'est sans réponse
- [ ] 1.3 Q4 et Q5, si l'étude n'est pas arrêtée. Vérifier : chaque chiffre porte sa machine et son nombre d'exécutions, ou la question porte « non répondu »

## 2. Textes

- [ ] 2.1 Écrire `docs/project/research/QUOTA_DISQUE_PAR_JOB_LINUX.md` : questions, commandes, sorties, limites, conclusion selon D4 ; ajouter la note aux index de documentation qui listent ce dossier. Vérifier : une personne peut rejouer chaque essai avec les seules commandes de la note
- [ ] 2.2 Réécrire R-11, DT-13 et les lignes de la feuille de route selon la conclusion. Vérifier : SEC-0070 n'est pas modifié ; aucune de ces lignes ne promet un mécanisme portable ni l'ouverture du code distant

## 3. Clôture

- [ ] 3.1 Remplir la matrice du design. Vérifier : chaque ligne renvoie à une section de la note
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict`. Vérifier : tout passe
- [ ] 3.3 Si la conclusion est positive, transmettre au propriétaire la seule question ouverte : garder ou fermer DT-13. Vérifier : la réponse est écrite dans le registre des risques, ou la question y est notée

## Workflow follow-up

- Archiver par `openspec archive etudier-un-quota-disque-par-job-sous-linux -y` : aucune spec n'est modifiée.
