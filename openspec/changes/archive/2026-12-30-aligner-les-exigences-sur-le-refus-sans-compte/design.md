# Design

**Profil :** court, aucun comportement exécutable ne change.

## Contexte

Le refus de propriétaire ne nomme plus de compte ; deux exigences d'`analyse-git` décrivaient encore l'ancien message.

## Décisions

[Décision] Les deux exigences sont alignées ; aucune règle ne change.

## Vérification

Tests existants de `minos-mcp` et `minos-integration-git`, et `openspec validate --all --strict`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause | Dépôt d'un autre compte | Décisions | 1.1 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason` |
| analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | Dépôt d'un autre compte sans fichier témoin | Décisions | 1.1 | `minos-integration-git/src/test/java/com/minos/integration/git/NewFileOwnerTest.java#aRepositoryOfAnotherAccountIsStillRefusedWhenTheAccountStandsIn` |
