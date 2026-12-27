# État de l'audit au 27 décembre 2026

Vérification de l'audit du 15/11 sur `origin/main` au commit `7380c26c` (PR #957). 324 fichiers modifiés depuis la vérification du 25/12 (`641f638a`) : sprints 23 à 26, 28 et 30 du mainteneur, soit seize changements OpenSpec archivés (cinq outils MCP de plus, commandes `change-impact`, `architecture-check` et `hotspots`, causes d'échec PostgreSQL, recherche hybride par mots), garde FURY des ADR, règles `git tag`, feuille de route réécrite. Six vérificateurs indépendants (gates et garde-fous, Docker et dépendances, sécurité, architecture-qualité-performance, tests, documentation), puis une contre-relecture par un agent qui n'avait produit aucun constat. **L'axe Documentation est nouveau** : il a porté sur toute la documentation courante, pas seulement sur ce qui a changé.

Gates rejoués sur une copie versionnée : `run_gates.py --fast` 33 sur 33, série complète 97 sur 97 (tests PowerShell sautés), `openspec validate --all --strict` 24 sur 24 (CLI 2.4.1). Build Maven complet (`mvnw verify`, JDK 21, Windows, poste du mainteneur) : BUILD SUCCESS en 39 min 44, 15 projets du reactor, 5 666 tests, 0 échec, 0 erreur, 390 ignorés. Gate JaCoCo rejoué sur ces rapports : couverture globale 0,874 en lignes et 0,760 en branches ; seul le scope PostgreSQL échoue, faute de serveur sur le poste (ses tests sont ignorés), et le scope Linux est sans objet sous Windows.

## Bilan

**31 constats restent à traiter sur 150** (2 Moyenne, 29 Faible), tous ouverts ce jour. Aucun Critique, aucun Élevé.

| Statut | 25/12 | 27/12 |
|---|---:|---:|
| Fermé | 39 | 40 |
| Fermé avec réserve | 76 | 79 |
| Partiel | 0 | 0 |
| Ouvert | 4 | 31 |
| Info | 11 | 12 |

Les quatre constats du sprint 23 sont fermés, deux avec réserve. Sur les 31 constats ouverts, 16 viennent du nouvel axe Documentation, et deux (AUD-SEC-25, AUD-PERF-19) ont leur correctif sur la branche `fury/AUDIT-S31-S32`, hors de `main`.

## Notes par axe

La note Documentation (81) ne mesure pas une dégradation : l'axe est audité pour la première fois, sur toute la documentation courante, et ses 16 constats sont pour la plupart antérieurs au 25/12. Tests (94) baisse pour des preuves manquantes, aucun défaut du code correspondant n'a été trouvé. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des fermetures ne pèsent pas.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | 19/12 | 23/12 | 23/12 soir | 25/12 | 27/12 | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 99 | 98 | 100 | 99 | 95 | 15 / 20 | 5 faible |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 98 | 97 | 98 | 97 | 99 | 31 / 32 | 1 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 98 | 97 | 99 | 100 | 94 | 22 / 28 | 6 faible |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 95 | 14 / 16 | 1 moyenne, 1 faible |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 100 | 98 | 99 | 100 | 99 | 18 / 19 | 1 faible |
| Documentation | – | – | – | – | – | – | – | – | – | – | – | – | – | – | – | – | 81 | 0 / 16 | 1 moyenne, 15 faible |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats non fermés.

## Ce qui presse

1. **AUD-DEP-23** : deux dérogations OSV expirent le 2027-01-15. Passé cette date, `osv-scan`, contrôle exigé, bloque toute PR.
2. **AUD-DOC-01** : arc42 donne une procédure de retour arrière (« revenir au JAR précédent suffit ») que la base migrée au schéma 7 refuse.
3. **Fusion de SPR-31** : elle porte les correctifs d'AUD-SEC-25 et d'AUD-PERF-19. Refaire la mesure Windows après la fusion.

## Causes communes

- **Les bornes portent sur ce qui est rendu, pas sur le travail fait.** Texte des commits, nombre de lignes d'une source, symboles visités par l'analyse d'impact : la limite s'applique au résultat, après que la mémoire a été prise. Les nouveaux outils MCP exposent ces coûts, souvent anciens, dans un processus de longue durée. (AUD-SEC-24, AUD-SEC-26, AUD-PERF-18, AUD-PERF-04)
- **La documentation de référence n'a pas suivi le rythme des livraisons.** Deux campagnes en trois jours ont mis à jour les pages qu'un gate lit. arc42, STATUS, le registre des risques et les pages d'installation, que rien ne confronte au code, gardent des faits d'août à octobre. Les mêmes nombres et statuts sont recopiés à plusieurs endroits. (AUD-DOC-01, AUD-DOC-03, AUD-DOC-04, AUD-DOC-05, AUD-DOC-07, AUD-DOC-09)
- **Les tests prouvent le cas prévu, pas la propriété écrite.** Le code livré depuis le 25/12 est correct sur les cas essayés, mais des mutations simples y survivent : liste coupée annoncée complète, étiquette d'identité retirée, campagne FURY élargie. (AUD-TST-26, AUD-TST-27, AUD-TST-28, AUD-TST-29, AUD-TST-31)
- **Les garde-fous d'agent décrivent des formes, pas une intention.** Règles de tag par forme courte, registre d'accord protégé du shell mais pas des outils d'édition : la garde tient les écritures prévues. (AUD-SEC-27, AUD-SEC-28, AUD-DOC-16)

## Constats qui ont changé de statut

| ID | Sév. | 25/12 | 27/12 | Changement | Réserve |
|---|---|---|---|---|---|
| AUD-TST-06 | Faible | Fermé | Fermé avec réserve | réserve reprise | minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridCorpusWeightTest.java:127-130 garde quatre collectes séparées par Thread.sleep(150) ; la segmentation y ajoute deux mesures (compound-short, compound-long). C'est contraire à testing.md (« aucune pause fixe entre deux collectes »). Déjà relevé le 19/11, puis sorti de la réserve. Action : reprendre la lecture stabilisée de QueryViewWeightTest.settledHeap. |
| AUD-SEC-23 | Faible | Ouvert | Fermé avec réserve | PR #945 (juger-le-secret-d-un-env-de-job), archivé le 2026-12-25 | Un déclencheur écrit en clé complexe sous `on:` n'est pas reconnu (acceptation par GitHub non vérifiée) ; un secret référencé dans `container` ou `outputs` d'un job est hors de la règle écrite, qui porte sur `env:` ; les secrets passés à un workflow réutilisable sont une limite déclarée au suivi. |
| AUD-QUA-33 | Faible | Ouvert | Fermé avec réserve | PR #945 (dire-quand-la-migration-postgresql-est-refusee), archivé le 2026-12-25 | L'ancienne lecture reste à deux endroits de mcp-lifecycle.ps1 (:923-934 et :1284). Une valeur Properties échappée ou continuée n'est pas lue (limite déclarée). Tests PowerShell non joués (pwsh absent). |
| AUD-QUA-34 | Faible | Ouvert | Fermé | PR #945, commit « dire où s'exécute le gate de BE-0089 » | Même phrase fausse restée dans ARCH-0072:170 : voir AUD-DOC-15. |
| AUD-QUA-35 | Faible | Ouvert | Fermé | PR #945 (compter-les-diagrammes-de-l-index-des-dossiers), archivé le 2026-12-25 | La colonne « Vues dessinées » n'est lue par aucun gate : limite déclarée dans SUIVI.md (sprint 23). |

## Constats nouveaux : 31 à traiter et 1 Info

Le détail (preuve, impact, action) est dans [`findings.md`](findings.md). Identifiants vérifiés libres dans le dépôt.

| ID | Sév. | Effort | Sprint | Titre |
|---|---|---|---|---|
| [AUD-PERF-19](findings.md#aud-perf-19) | Moyenne | M | 31 | Fraîcheur et change-impact sans liste relisent tout l'arbre : 37 à 72 s sous Windows pour 4 098 fichiers, correctif prêt hors de main |
| [AUD-SEC-24](findings.md#aud-sec-24) | Faible | S | 34 | Le texte des commits (sujet, auteur) échappe au budget de ressources de l'analyse Git : un dépôt non fiable peut épuiser le tas |
| [AUD-SEC-25](findings.md#aud-sec-25) | Faible | S | 31 | originRemote ne rend pas null pour toute valeur qui n'est pas un remote réseau reconnu, contrairement à la spec analyse-git |
| [AUD-SEC-26](findings.md#aud-sec-26) | Faible | S | 34 | LocalSourceReader borne les octets d'une source mais pas le nombre de lignes : un fichier de 16 Mio de lignes vides retient environ 450 Mio |
| [AUD-SEC-27](findings.md#aud-sec-27) | Faible | S | 33 | Le registre qui prouve l'accord du propriétaire (`.git/fury/<campagne>.json`) n'est pas protégé par guard_paths.py contre les outils d'édition ; la documentation ne déclare que la voie du shell |
| [AUD-SEC-28](findings.md#aud-sec-28) | Faible | S | 33 | Les six règles `ask` de `git tag` ne couvrent que les formes courtes : hors mode default, d'autres créations de tag passent sans confirmation |
| [AUD-QUA-36](findings.md#aud-qua-36) | Faible | S | 34 | Un secret PostgreSQL absent, vide ou illisible n'est rapporté que par « IOException », alors que le dépannage renvoie à ce message |
| [AUD-TST-26](findings.md#aud-tst-26) | Faible | S | 33 | Fraîcheur du snapshot : trois mutants survivent, dont deux qui taisent une liste de changements coupée |
| [AUD-TST-27](findings.md#aud-tst-27) | Faible | S | 33 | Masque d'identité MCP : les étiquettes From, Committer et Co-author peuvent disparaître sans faire échouer un test |
| [AUD-TST-28](findings.md#aud-tst-28) | Faible | S | 33 | Trois propriétés du code ne sont tenues par aucun test : décompte d'un cycle, cinq preuves au plus, fullFile d'une lecture coupée |
| [AUD-TST-29](findings.md#aud-tst-29) | Faible | S | 33 | Lecture du compte du processus Windows : quand le runner est élevé, les tests acceptent n'importe quel refus et rien ne le signale |
| [AUD-TST-30](findings.md#aud-tst-30) | Faible | S | 33 | Les zones créées depuis le 25/12 n'ont pas de scope JaCoCo nominatif, et NewFileOwner et ProcessAccount n'ont pas de plancher de classe |
| [AUD-TST-31](findings.md#aud-tst-31) | Faible | S | 33 | Des mutants du code ajouté depuis le 25/12 survivent à leurs auto-tests : portée d'une campagne FURY, manifeste modifié après l'accord, lecture des secrets d'une étape, volume de la base de test |
| [AUD-PERF-18](findings.md#aud-perf-18) | Faible | M | 34 | L'analyse d'impact n'est bornée ni en symboles visités ni en mémoire : `limit` ne coupe qu'après le parcours, et chaque arête recopie son chemin entier |
| [AUD-DEP-23](findings.md#aud-dep-23) | Faible | S | 33 | Deux dérogations OSV (glob, undertow-core) expirent le 2027-01-15 sans réévaluation planifiée ; le suivi n'en cite qu'une |
| [AUD-ARC-21](findings.md#aud-arc-21) | Info | M | – | La façade et le catalogue MCP grossissent sans cliquet : 4 accesseurs et 5 outils de plus en deux jours, deux constructeurs de câblage au-delà de 80 lignes |
| [AUD-DOC-01](findings.md#aud-doc-01) | Moyenne | M | 36 | Le dossier arc42, présenté comme courant, décrit un état dépassé, dont un retour arrière « au JAR précédent » que la base migrée refuse |
| [AUD-DOC-02](findings.md#aud-doc-02) | Faible | S | 35 | Les guides d'installation contredisent l'assistant Windows : modes MCP « simultanés » et racine des projets Docker qui n'est plus demandée |
| [AUD-DOC-03](findings.md#aud-doc-03) | Faible | S | 35 | STATUS.md se contredit (date d'en-tête, sprints 5 à 11 « à traiter », SH-12 seul reste) et omet les sprints 23 et 30 |
| [AUD-DOC-04](findings.md#aud-doc-04) | Faible | S | 35 | Le registre des risques garde des états d'août : R-23 et R-24 « en qualification », R-25 ouvert et clos, workflow supprimé cité |
| [AUD-DOC-05](findings.md#aud-doc-05) | Faible | S | 35 | Le suivi de l'audit et l'index des audits ne disent rien des sprints 22 et 24 à 30, alors que les tableaux de sprint y renvoient pour la fusion |
| [AUD-DOC-06](findings.md#aud-doc-06) | Faible | S | 35 | L'installation depuis les sources exige « JDK 24.x uniquement » alors que le build refuse tout JDK autre que 21 ; aucun gate ne lit cette page |
| [AUD-DOC-07](findings.md#aud-doc-07) | Faible | S | 35 | Les pages d'installation donnent la 1.0.1 en exemple et des commandes de build en 1.1.0, alors que la 1.3.0 est publiée |
| [AUD-DOC-08](findings.md#aud-doc-08) | Faible | S | 36 | cli.md omet semantic status, hybrid status et les opérations ide ; l'aide générale et le catalogue généré omettent mcp et semantic projection |
| [AUD-DOC-09](findings.md#aud-doc-09) | Faible | S | 36 | Contrats publics périmés dans la documentation développeur : 16, 23 et 26 outils MCP au lieu de 36, code de sortie 3 absent des « codes stables » |
| [AUD-DOC-10](findings.md#aud-doc-10) | Faible | M | 36 | 85 renvois d'arc42 et des diagrammes citent comme preuve ou principe en vigueur des ADR remplacés, sous une forme « ADR-NNNN » qui ne distingue pas les archives |
| [AUD-DOC-11](findings.md#aud-doc-11) | Faible | S | 36 | Deux scénarios qualité citent des tests qui n'existent pas et un type de preuve inexistant ; la commande find-symbol donnée en exemple est refusée |
| [AUD-DOC-12](findings.md#aud-doc-12) | Faible | S | 35 | Les notes de la prochaine version n'annoncent ni l'explorateur, ni la carte 2D, ni pgAdmin, livrés après la 1.3.0 |
| [AUD-DOC-13](findings.md#aud-doc-13) | Faible | S | 35 | Aucune page utilisateur ne présente les réglages d'un PostgreSQL externe hors assistant (clés, variables, secret par fichier) |
| [AUD-DOC-14](findings.md#aud-doc-14) | Faible | S | 35 | La feuille de route date la 1.2.0 du 30 août et renvoie, pour l'explorateur livré, à un plan qui dit « Aucun lot n'est implémenté » |
| [AUD-DOC-15](findings.md#aud-doc-15) | Faible | S | 36 | ARCH-0072 (ADR en vigueur) affirme que check-java-ast-provider-consistency.py n'est lancé par aucun workflow ; la CI le joue à chaque PR |
| [AUD-DOC-16](findings.md#aud-doc-16) | Faible | S | 36 | La documentation de l'accord FURY dit que l'effet finit avec l'arbre de travail et que la demande nomme les ADR ; les deux affirmations ont un contre-exemple |

## Désaccords

**Avec le suivi et les documents du dépôt**

- AUD-QUA-34 est corrigé pour BE-0089, mais ARCH-0072:170 porte la même affirmation fausse (AUD-DOC-15).
- Le suivi et l'état du 25/12 citent une dérogation OSV au 2027-01-15 ; il y en a deux (AUD-DEP-23).
- ROADMAP.md dit les sprints 1 à 30 fusionnés ; les sprints 27 et 29 n'ont pas eu lieu sous ce numéro, et `SUIVI.md` s'arrête au sprint 23 (AUD-DOC-05).
- `multi-repo-git.md` présente `ActivityBudget` comme la frontière de ressources ; le texte des commits y échappe (AUD-SEC-24).
- Le surcoût de la segmentation a été accepté « pour la première requête » ; au tas Docker par défaut, il vaut pour toutes les requêtes d'un corpus qui pesait de 58,7 à 67,6 Mo (réserve d'AUD-PERF-04).

**Entre vérificateurs**

- AUD-SEC-23 : « Fermé » pour l'un, « Fermé avec réserve » pour l'autre ; la version avec réserve est retenue.
- AUD-DOC-02 à 04 : proposés Moyenne, ramenés à Faible par la contre-relecture.
- AUD-PERF-19 : la contre-relecture proposait Info, le coût étant déclaré et la correction planifiée. Il est gardé ouvert en Moyenne : 37 à 72 s peuvent dépasser le délai d'un client MCP, et le correctif n'est pas dans `main`.
- Un constat sur le cache du corpus hybride a été fusionné dans la réserve d'AUD-PERF-04.

## Confirmé

- **Surfaces nouvelles** : `minos_source` vérifie l'appartenance au snapshot avant d'ouvrir ; `minos_git_activity` ne rend ni nom ni adresse d'auteur, hors limites écrites ; `change-impact` n'ouvre pas les fichiers reçus et ne lance aucune commande Git ; le contrôle du propriétaire d'un dépôt n'est pas affaibli ; erreurs MCP à texte fixe.
- **Architecture** : 14 modules, aucun cycle, mêmes arêtes d'import qu'au 15/11, aucun POM modifié ; garde de frontières vert.
- **Algorithmes** : cycles de modules comparés à une fermeture transitive sur 20 000 graphes, segmentation comparée à un calcul de référence sur 300 000 textes, lecteur de règles sur environ 700 fichiers altérés : aucune divergence.
- **PostgreSQL** : états d'erreur relevés sur un serveur 16 réel, tous classés comme la spec le dit ; aucun hôte, utilisateur ni mot de passe dans les messages lus.
- **Campagnes FURY** : manifeste non approuvé, malformé ou repassé à faux, chemins et liens détournés : aucun n'ouvre un ADR.
- **Documentation** : 1 391 liens et ancres sans rupture ; 36 outils MCP, 14 modules et 30 ADR concordants entre catalogue généré et code.

## Non-régression des constats dont un fichier cité a changé

| ID | Statut | Réserve au 27/12 |
|---|---|---|
| AUD-TST-01 | Fermé avec réserve | Rapport JaCoCo réel non lu ici ; les zones créées depuis le 25/12 reproduisent l'écart (AUD-TST-30). |
| AUD-TST-04 | Fermé | — |
| AUD-TST-05 | Fermé | — |
| AUD-TST-07 | Fermé | — |
| AUD-DEP-02 | Fermé avec réserve | Réserve antérieure inchangée. |
| AUD-DEP-05 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-DEP-03 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-DEP-06 | Fermé | Statut reconduit sur fichiers inchangés, sans nouvelle mutation. |
| AUD-DEP-01 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-QUA-02 | Fermé avec réserve | 27/12 : non rejoué : tests Java (pas de Maven) \| Antérieure : Réserve du 20/11 inchangée ; code Java du journal non relu dans ma part, tests Java non exécutés. |
| AUD-QUA-01 | Fermé avec réserve | 27/12 : Inchangée : MinosApiSupport.java:148 traduit toujours une IAE d'ouverture en INVALID_REQUEST, avec trace. \| Antérieure : Réserve inchangée : MinosApiSupport.openApplication traduit toujours toute IAE d'ouverture en INVALID_REQUEST. Les chemins de mutation (HostedTenantService/HostedTenantMutationWriter construisent HostedTenantState) peuvent remonter cette sous-classe comme avant (même type parent). Non tracé jusqu'aux surfaces. |
| AUD-SEC-02 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-SEC-04 | Fermé | — |
| AUD-PERF-01 | Fermé avec réserve | 27/12 : PostgreSQL non exécuté. \| Antérieure : Réserve antérieure maintenue. Requêtes non exécutées contre pgvector (pas d'extension ni de pilote JDBC ici). Le contrat SemanticDocumentReadsContract.theDocumentVersionIsKeptAndRenderedByEveryReading couvre les six lectures en CI. |
| AUD-PERF-04 | Fermé avec réserve | 27/12 : Réserve étendue : la segmentation alourdit le corpus de 15 % à part de tas constante (AUD-PERF-04). Fusion d'un constat proposé le 27/12 : au tas Docker par défaut (35 % de 3 Gio), la part du corpus hybride est de 67,6 Mo ; un corpus qui pesait de 58,7 à 67,6 Mo avant la segmentation n'est plus gardé en cache et se reconstruit à chaque requête. La limite générale est écrite (docker-runtime.md:492) et le propriétaire a accepté +50 % de poids ; restent à écrire ce seuil et à mesurer sous le tas Docker. \| Antérieure : Réserves antérieures maintenues. Preuve :60,79 décalée (:67, :86). |
| AUD-TST-03 | Fermé avec réserve | 27/12 : Inchangée : gate réel non rejoué. \| Antérieure : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : Idem. |
| AUD-TST-08 | Fermé avec réserve | 27/12 : Inchangée ; Gradle non exécuté. \| Antérieure : Inchangée (classes UI sans test par décision) ; Gradle non exécuté. |
| AUD-ARC-02 | Fermé avec réserve | 27/12 : Réserve maintenue ; 4 accesseurs publics de plus (AUD-ARC-21). \| Antérieure : Réserve inchangée en nature. La référence ARCH-0087 est archivée (docs/project/history/adr/). La règle vit désormais dans ARCH-0042:106-108 (points 19 à 21) et :189 (A11). |
| AUD-ARC-01 | Fermé avec réserve | 27/12 : Inchangée : les adaptateurs restent dans minos-application. \| Antérieure : Inchangée. L'ADR citée ARCH-0087 est archivée sous docs/project/history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md. Le contrat en vigueur est ARCH-0042-racine-de-composition.md, points 15 à 18 (:93-102). |
| AUD-ARC-03 | Fermé | — |
| AUD-ARC-05 | Fermé avec réserve | 27/12 : Inchangée. \| Antérieure : Réserve inchangée. |
| AUD-ARC-06 | Fermé | non rejoué : tests Java (pas de Maven) |
| AUD-QUA-04 | Fermé | — |
| AUD-ARC-08 | Fermé | — |
| AUD-DEP-07 | Info | — |
| AUD-PERF-12 | Info | Non mesuré. |
| AUD-QUA-07 | Info | 17 méthodes de plus de 80 lignes selon mon script (16 au 641f638a2, même script) ; le « 13 » d'origine vient d'un autre décompte. Catch vides non recomptés. |
| AUD-SEC-06 | Info | Coût mémoire par ligne : AUD-SEC-26. |
| AUD-SEC-07 | Info | Statut reconduit sur fichiers inchangés, sans nouvelle mutation. |
| AUD-SEC-09 | Info | — |
| AUD-SEC-10 | Info | — |
| AUD-DEP-08 | Fermé | Statut reconduit sur fichiers inchangés, sans nouvelle mutation. |
| AUD-ARC-12 | Fermé avec réserve | 27/12 : Inchangée. \| Antérieure : Inchangée. |
| AUD-SEC-11 | Fermé avec réserve | Réserve antérieure non réexaminée ; aucun test rejoué. |
| AUD-PERF-15 | Fermé avec réserve | 27/12 : Non mesuré. \| Antérieure : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : (1) La page la plus lente mesurée ne lit au plus que 200 000 symboles (colonne « Symboles rendus par page » : 200 000 pour 400 x 500 et 40 x 5 000, 40 000 pour 2 000 x 20) : la combinaison que l'audit décrivait (2 000 documents FILE balayés par page, chacun de |
| AUD-ARC-13 | Fermé | — |
| AUD-ARC-14 | Fermé avec réserve | 27/12 : Un appelant de plus : MinosApplicationMcpBackend.java:267 construit LocalProjectGitQuery(application) à chaque appel. \| Antérieure : Réserve inchangée (hors périmètre du garde). La trace « ARCH-0087:99 » se trouve désormais dans l'ADR archivé docs/project/history/adr/ARCH-0087-…. |
| AUD-ARC-16 | Fermé avec réserve | L'en-tête de controles-de-fusion et de persistance-snapshots reste daté du 23/12 alors que des vues y ont été ajoutées depuis (15 -> 17 et 12 -> 15). \| En-têtes des autres dossiers non relus. \| L'en-tête de garde-fous-d-agent.md ne dit toujours pas sa retouche du 24/12 ; s'y ajoutent controles-de-fusion.md et distribution-docker.md, modifiés après le 24/12 sans que leur en-tête le dise. Aucun gate ne lit l'en-tête. |
| AUD-DEP-09 | Fermé avec réserve | Réserve antérieure inchangée. |
| AUD-DEP-10 | Fermé avec réserve | Réserve antérieure inchangée. |
| AUD-DEP-11 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-DEP-12 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-QUA-09 | Fermé | — |
| AUD-ARC-17 | Fermé avec réserve | 27/12 : Inchangée. \| Antérieure : Inchangée. |
| AUD-TST-15 | Fermé avec réserve | 27/12 : Inchangée. \| Antérieure : Réserve du 29/11 maintenue. Non compilé ni exécuté (pas de Maven/JUnit). |
| AUD-ARC-18 | Fermé avec réserve | 27/12 : inchangée. \| Antérieure : Inchangée : la protection est portée par l'auto-test, pas par le garde. |
| AUD-DEP-17 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-ARC-19 | Fermé avec réserve | 27/12 : Mutations d'en-tête `implements` et de paramètre de type non rejouées. \| Antérieure : Inchangée (limites de revue écrites). |
| AUD-QUA-13 | Fermé avec réserve | 27/12 : Inchangée. \| Antérieure : Réserves (1) à (3) inchangées. |
| AUD-SEC-17 | Fermé avec réserve | 27/12 : inchangée. \| Antérieure : Inchangée : le chargement réel des plugins depuis les commits épinglés n'est pas mesurable ici. |
| AUD-ARC-20 | Fermé | — |
| AUD-QUA-16 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-TST-17 | Fermé avec réserve | 27/12 : Inchangée ; mutants non rejoués, garde hors du delta. \| Antérieure : Inchangée (M22 de _shell.py côté sur-demande, non rejoué). |
| AUD-QUA-21 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-DEP-19 | Fermé avec réserve | Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée. |
| AUD-QUA-22 | Fermé | Le même défaut revient pour les sprints 22 et 24 à 30 : constat nouveau AUD-DOC-05. |
| AUD-QUA-23 | Fermé avec réserve | 27/12 : Inchangée : le gate ne lit pas le sens du texte (non rejouée). \| Antérieure : Limite inchangée, rejouée : une ligne datée (« PR #942 fusionnée le 2026-12-25 : aucun changement actif ») ajoutée à un fichier reference_* passe (rc=0) ; le gate ne lit pas le sens du texte, ce qu'il déclare. |
| AUD-QUA-24 | Fermé | — |
| AUD-TST-19 | Fermé avec réserve | NewFileOwner et ProcessAccount, qui portent désormais le propriétaire attendu, n'ont que le plancher global du scope (0,70 / 0,50) ; retirer leurs préfixes laisse l'auto-test vert. \| Le propriétaire attendu, sorti dans NewFileOwner et ProcessAccount, n'est pas sous ce plancher (AUD-TST-30). |
| AUD-QUA-25 | Fermé avec réserve | 27/12 : Inchangée : liste fermée de documents ; installation.md y échappe (AUD-DOC-06). \| Antérieure : Inchangée : formes non lues déclarées, relevé daté refusé. |
| AUD-QUA-26 | Fermé avec réserve | L'en-tête porte maintenant des relectures du 23/12 et du 26/12 : la réserve « relevé au 04/11 » est levée. Reste qu'aucun gate ne vérifie qu'un scénario a sa preuve. |
| AUD-TST-20 | Fermé avec réserve | 27/12 : Inchangée (formes non lues déclarées). \| Antérieure : Allégée : les formes de AUD-TST-22 sont maintenant refusées ; restent seulement les formes non lues que le gate déclare (@EnabledIf, aide sans « link », Boolean.FALSE.equals, ternaire, présence en variable). |
| AUD-TST-21 | Fermé | — |
| AUD-SEC-20 | Fermé avec réserve | 27/12 : inchangée. \| Antérieure : Réserve allégée : seule demeure la limite déclarée (CLI globale du poste, version signalée par session_start.py sans blocage). |
| AUD-SEC-21 | Fermé | — |
| AUD-QUA-27 | Fermé | — |
| AUD-TST-22 | Fermé | — |
| AUD-TST-23 | Fermé | — |
| AUD-QUA-28 | Fermé avec réserve | archgate check non rejoué (outil absent). |
| AUD-SEC-22 | Fermé | Aucun gate n'impose TerminalText à une nouvelle commande (limite écrite dans SUIVI.md:517). |
| AUD-DEP-20 | Fermé avec réserve | Réserve antérieure inchangée. |
| AUD-DEP-21 | Fermé avec réserve | Réserve antérieure inchangée ; tests PowerShell sautés. |
| AUD-QUA-29 | Fermé avec réserve | Réserve (1) rejouée : un lien cassé ajouté à README, AGENTS, CLAUDE, CONTRIBUTING, audits/README, SUIVI ou openspec/specs donne rc=0. S'y ajoutent les numéros d'ADR archivés d'arc42 (AUD-DOC-10). |
| AUD-QUA-30 | Fermé | — |
| AUD-DEP-22 | Fermé avec réserve | Réserve antérieure inchangée. |
| AUD-QUA-31 | Fermé avec réserve | Le renvoi au suivi ne mène à rien pour les sprints 24 à 30 (AUD-DOC-05) ; le générateur reste hors dépôt. |
| AUD-QUA-32 | Fermé avec réserve | Réserve (1) rejouée : `docker/scripts/mcp-lifecycle.ps1#12` passe (rc=0). Réserve (2) non rejouée. |

## Angles morts

- Build Maven complet (`mvnw verify`, JDK 21, Windows, poste du mainteneur) : BUILD SUCCESS en 39 min 44, 15 projets du reactor, 5 666 tests, 0 échec, 0 erreur, 390 ignorés. Gate JaCoCo rejoué sur ces rapports : couverture globale 0,874 en lignes et 0,760 en branches ; seul le scope PostgreSQL échoue, faute de serveur sur le poste (ses tests sont ignorés), et le scope Linux est sans objet sous Windows.
- Tests exécutés sous Windows seulement : les tests PostgreSQL sans serveur et le bac à sable Linux n'ont pas tourné ici, et la CI n'a pas été relue.
- Non exécutés : scripts PowerShell sous pwsh (dont la garde de migration), hooks sous Windows, démon Docker, plugin IntelliJ et Gradle, PIT, règles Archgate.
- Vulnérabilités connues : OSV, Maven Central et Docker Hub sont inaccessibles depuis l'environnement d'audit. L'absence d'avis nouveau n'est pas établie.
- Mesures mémoire et durée faites sur classes isolées (JGit 5.13.5 au lieu de 7.8.1 pour AUD-SEC-24, graphe synthétique pour AUD-PERF-18) ; les durées Windows d'AUD-PERF-19 viennent du dépôt.
- La branche fury/AUDIT-S31-S32 n'a pas été relue : ses correctifs sont cités d'après le titre de leurs commits.
- Pas de graphe d'appels complet (aucun outil d'indexation, par règle de l'audit) : le code atteint par réflexion ou ServiceLoader est lu, pas tracé. Longues pages de documentation technique contrôlées par script et par extraits.
- Constats antérieurs dont aucun fichier cité n'a changé : reconduits sans nouvelle mutation.

## Ce qui reste

- **Sprint 31** (Déjà porté par la campagne AUDIT-S30-S32 (SPR-31)) : AUD-PERF-19, AUD-SEC-25.
- **Sprint 33** (Dispositif : dérogations, garde-fous et preuves manquantes) : AUD-DEP-23, AUD-SEC-27, AUD-SEC-28, AUD-TST-26, AUD-TST-27, AUD-TST-28, AUD-TST-29, AUD-TST-30, AUD-TST-31.
- **Sprint 34** (Bornes des lectures et message d'un secret absent) : AUD-SEC-24, AUD-SEC-26, AUD-QUA-36, AUD-PERF-18.
- **Sprint 35** (Documentation utilisateur et projet) : AUD-DOC-02, AUD-DOC-03, AUD-DOC-04, AUD-DOC-05, AUD-DOC-06, AUD-DOC-07, AUD-DOC-12, AUD-DOC-13, AUD-DOC-14.
- **Sprint 36** (Documentation d'architecture et développeur) : AUD-DOC-01, AUD-DOC-08, AUD-DOC-09, AUD-DOC-10, AUD-DOC-11, AUD-DOC-15, AUD-DOC-16.
- **Réserves et mesures manuelles** déjà notées le 25/12 : inchangées, hors dérogations OSV devenues AUD-DEP-23.
