---
id: SEC-0071
title: "Embarquer le plan de contrôle d'équipe, sur activation explicite et sans service hébergé"
domain: security
rules: false
---

# Embarquer le plan de contrôle d'équipe, sur activation explicite et sans service hébergé

## Context

MINOS est local-first : il fonctionne sur le poste d'une personne, sans serveur. Une équipe a besoin en plus de métadonnées de workspace partagées, d'appartenance, d'autorisation, de rétention et d'audit. Le plan de contrôle d'équipe est la partie de MINOS qui les gère. Il les range par **tenant**, c'est-à-dire par organisation isolée des autres.

Faire du processus existant un service réseau implicite affaiblirait le mode local, brouillerait les frontières entre tenants et obligerait MINOS à détenir des secrets ou à garder des clés.

Un plan de contrôle embarqué peut aussi être pris pour un service SaaS opéré complet, alors que le transport, la disponibilité et les intégrations de l'opérateur ne sont pas fournis.

### Critères de décision

1. L'identité et les clés ne dépendent jamais de ce que l'appelant affirme ni de ce que MINOS stocke. Ce critère prime.
2. Le mode local reste inchangé tant que personne n'active le mode équipe.
3. MINOS ne revendique que ce qu'il fournit et qualifie.

### Alternatives

Rejetées par l'[ADR-0035](../../project/history/adr/0035-opt-in-tenant-control-plane-with-external-keys.md) (2026-07-29), qui les énumère ; les raisons ci-dessous sont une analyse du 2026-12-22 fondée sur son contexte :

- **Croire l'identifiant de tenant ou de principal fourni par l'appelant** — un appelant choisirait le tenant qu'il lit.
- **Stocker les jetons porteurs ou les clés maîtresses dans l'état du tenant** — MINOS deviendrait gardien de clés.
- **Accepter des secrets en argument de CLI ou de MCP** — un argument se retrouve dans des historiques et des journaux.
- **Garder l'état en JSON non chiffré** — un accès au fichier suffirait à lire et à modifier l'état du tenant.
- **Supprimer automatiquement par rétention** — une donnée ou une preuve d'audit disparaîtrait sans décision.
- **Ajouter un serveur HTTP propre au plan de contrôle ou une dépendance cloud obligatoire** — le produit cesserait d'être local-first.

Rejetée par l'[ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) (2026-08-09) :

- **Présenter le mode embarqué comme un SaaS de production** — fédération d'identité, gestion de clés (KMS), transport TLS, isolation des tenants et des processus, sauvegarde, restauration et disponibilité exigent des adaptateurs propres à l'opérateur et une qualification indépendante.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire, qui réunit les décisions de l'ADR-0035 (jalon M27) et de l'ADR-0036, § 4 (jalon M28).

MINOS embarque un plan de contrôle d'équipe activé explicitement. L'identité vient d'un jeton authentifié, les clés viennent de l'extérieur, et ce que l'opérateur doit apporter reste un port visible.

### 1. Un plan de contrôle opt-in et embarquable, pas un SaaS hébergé

- `MINOS_HOSTED_MODE=enabled` compose le service d'équipe ; son absence laisse le mode local inchangé.
- L'identité du tenant est présente dans chaque agrégat d'état et dérive du jeton porteur authentifié. Elle n'est jamais acceptée comme paramètre d'opération.
- Le fournisseur d'identité de référence signe des jetons porteurs `mht1` bornés, par HMAC-SHA-256. Un intégrateur de production peut remplacer le port d'identité.
- Les rôles OWNER, ADMIN, CONTRIBUTOR, VIEWER et AUDITOR correspondent à des permissions explicites.
- Chaque tenant a un fichier chiffré, authentifié par AES-256-GCM, avec versionnement optimiste.
- La matière maîtresse de 256 bits est fournie de l'extérieur (`MINOS_TEAM_KEY_<KEY_ID>`). Les clés de chiffrement, de jeton et d'audit, propres à un usage et à un tenant, sont dérivées en mémoire.
- Les événements d'audit forment une chaîne HMAC-SHA-256. Elle comprend les mutations authentifiées autorisées et celles que les rôles (RBAC) refusent.
- La rotation de clé est explicite. L'ancienne matière reste disponible tant que des événements d'audit conservés y renvoient.
- La rétention se fait en deux temps, plan puis application : aucune suppression ni éviction n'est implicite.
- Les liaisons de projets partagés conservent l'identité exacte du snapshot structuré actif.
- La CLI et l'API Java exposent l'administration. Le MCP expose cinq vues strictement en lecture seule ([ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)) et lit son jeton dans `MINOS_TEAM_TOKEN`, jamais dans un argument d'outil.

### 2. Une façade et des frontières opérateur explicites

- `HostedControlPlaneService` est une façade sur des services cohésifs : tenant, autorisation, appartenance, workspace, rétention, jeton, audit et mutation.
- Les frontières opérateur restent des ports explicites : `HostedIdentityProvider`, `HostedTenantKeyProvider`, `HostedAuditSink`, `HostedTransportSecurityPort`, `HostedAvailabilityPort`.
- La base embarquée expose `HostedProductionBoundary.Mode.EMBEDDED_LOCAL_FIRST`. Elle ne peut revendiquer ni transport ou TLS qualifié, ni sauvegarde ou disponibilité, ni exploitation SaaS, ni isolation de processus qui n'ont pas été fournis et qualifiés indépendamment.

### 3. Partage des responsabilités

- Les opérateurs possèdent l'isolation des processus, l'injection des secrets, la sauvegarde et la disponibilité.
- Le snapshot statique reste l'autorité : l'appartenance et les métadonnées de workspace ne promeuvent aucune capacité de provider et ne changent aucun fait de code intelligence.

Périmètre : `com.minos.hosted` (`minos-engine`) et les surfaces d'administration de la CLI, de l'API Java et du MCP. Hors périmètre : fournisseur d'identité (IdP), KMS, TLS et isolation réseau, que l'opérateur apporte.

## Do's and Don'ts

### Do

- N'activer le plan de contrôle d'équipe que par `MINOS_HOSTED_MODE=enabled`.
- Dériver l'identité du tenant du jeton porteur authentifié.
- Fournir la matière maîtresse de l'extérieur et dériver en mémoire les clés par usage et par tenant.
- Chiffrer l'état de chaque tenant par AES-256-GCM avec versionnement optimiste.
- Chaîner les événements d'audit par HMAC-SHA-256, mutations refusées par le RBAC comprises.
- Appliquer la rétention après un plan, sans suppression ni éviction implicite.
- Faire lire au MCP son jeton dans `MINOS_TEAM_TOKEN`.
- Faire passer un besoin de l'opérateur par l'un des cinq ports, et garder `HostedControlPlaneService` comme façade.

### Don't

- Ne pas accepter un identifiant de tenant ou de principal fourni par l'appelant.
- Ne pas stocker de jeton porteur ni de clé maîtresse dans l'état du tenant.
- Ne pas accepter de secret en argument de CLI ou de MCP.
- Ne pas stocker l'état du plan de contrôle en JSON non chiffré.
- Ne pas supprimer de données par rétention automatique.
- Ne pas ajouter de serveur HTTP propre au plan de contrôle ni de dépendance cloud obligatoire.
- Ne pas présenter le mode embarqué comme un service multi-tenant opéré par MINOS ni comme un SaaS de production.

## Consequences

### Positive

- L'implémentation de référence fonctionne sous Windows et Linux et peut être embarquée derrière un autre transport.
- Les revendications du mode hébergé sont lisibles par machine et échouent fermé.
- De futurs adaptateurs de KMS, d'identité, de transport et de disponibilité gardent des contrats explicites.

### Negative

- Le mode embarqué reste volontairement insuffisant pour un service SaaS opéré.
- L'opérateur apporte lui-même l'IdP, le KMS, le TLS et l'isolation réseau.

### Risks

- L'export vers un puits d'audit externe exige encore, dans un adaptateur opéré, des reprises idempotentes.
- Une matière de clé retirée trop tôt rend illisibles les événements d'audit conservés qui y renvoient. La rotation explicite réduit ce risque.

### Réversibilité

Sans `MINOS_HOSTED_MODE=enabled`, MINOS revient au mode local, qui n'a pas changé. Analyse du 2026-12-22 : changer le chiffrement ou la chaîne d'audit demanderait de migrer chaque fichier de tenant avec sa matière maîtresse. Une matière perdue est un point de non-retour pour l'état qu'elle protège.

## Compliance and Enforcement

### Automated Enforcement

`scripts/remediation/check-post-mne.py` (job `invariants`) lance deux gates :

- `scripts/quality/check-hosted-control-plane-consistency.py` contrôle notamment :
  - les rôles et les bornes de l'état du tenant, la rétention en plan puis application et la rotation de clé ;
  - le préfixe `MINOS_TEAM_KEY_`, le chiffrement `AES/GCM`, l'absence de sérialisation Java dans le magasin (ni `ObjectInputStream` ni `ObjectOutputStream`) et la chaîne d'audit `HmacSHA256` ;
  - le jeton lu dans `MINOS_TEAM_TOKEN` et un catalogue MCP d'équipe limité aux vues en lecture seule, sans `bearerToken` ni outil de mutation ;
  - l'accord des documents (jalon M27, guides, ADR-0035 archivé) sur l'activation explicite, le tenant, AES-256-GCM, l'audit et la rétention.
- `scripts/quality/check-vertical-decomposition-consistency.py` exige :
  - une façade `HostedControlPlaneService` d'au plus 260 lignes, qui délègue aux services cohésifs ;
  - les cinq ports opérateur ;
  - `EMBEDDED_LOCAL_FIRST` et les refus `HOSTED_NETWORK_TRANSPORT_NOT_PROVIDED`, `HOSTED_BACKUP_AVAILABILITY_NOT_PROVIDED`, `HOSTED_SAAS_OPERATION_NOT_CLAIMED` et `HOSTED_PROCESS_ISOLATION_NOT_QUALIFIED` dans `HostedProductionBoundary` ;
  - les trois cas de `HostedProductionBoundaryTest`.

Tests de `minos-engine`, par `./mvnw -pl minos-engine -am test` :

- `HostedProductionBoundaryTest` : aucune revendication de transport, de disponibilité, de SaaS ni d'isolation ; le puits d'audit externe reçoit les événements autorisés et refusés.
- `HostedReadPermissionTest` : la lecture de l'audit et du plan de rétention est soumise aux permissions, sans événement ajouté à la chaîne.

Aucune règle Archgate : les deux gates tiennent les chaînes vérifiables par lecture de fichiers.

### Manual Enforcement

- Aucune nouvelle opération ne reçoit d'identifiant de tenant ni de secret en paramètre.
- Aucune nouvelle frontière opérateur n'est implémentée dans le cœur à la place d'un port.

## References

- Spécification courante : [`controle-tenant-heberge`](../../../openspec/specs/controle-tenant-heberge/spec.md) ; vue : [dossier de la capacité](../diagrams/capacites/controle-tenant-heberge.md).
- Vues arc42 : [section 8](../arc42/08-concepts-transverses.md), [section 9](../arc42/09-decisions.md).
- Documentation : [guide utilisateur](../../user/team-hosted-mode.md), [guide développeur](../../developer/team-hosted-mode.md).
- Preuves de qualification : [`M27_EXECUTION.md`](../../project/roadmap/M27_EXECUTION.md), [`M28_EXECUTION.md`](../../project/roadmap/M28_EXECUTION.md).
- Remplace : [ADR-0035](../../project/history/adr/0035-opt-in-tenant-control-plane-with-external-keys.md) (§ 1 et § 3), [ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) § 4 (§ 2).
- Décisions liées : [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition), [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) (emplacement du package `hosted`), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) et [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (autres parts de l'ADR-0036).
