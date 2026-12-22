/// <reference path="../rules.d.ts" />

// ADR 0058, décision 1 : une seule politique de dépendances entre modules. Sa source unique est
// scripts/architecture/module-boundaries.json (AUD-ARC-04) : le garde Python la lit, et ModuleArchitectureTest la
// charge par ModuleBoundaryPolicy sans en recopier aucune table. Cette règle lit les mêmes fichiers que la règle A17
// de check-module-boundaries.py ; rien n'est recopié ici.

const POLICY = "scripts/architecture/module-boundaries.json";
const TEST = "minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java";
const READER = "minos-app/src/test/java/com/minos/app/architecture/ModuleBoundaryPolicy.java";

function ligne(texte: string, index: number): number {
  let l = 1;
  for (let k = 0; k < index; k++) if (texte[k] === "\n") l++;
  return l;
}

// Copies de gabarit/fonctions-communes.ts, contrôlées par GEN-0088 (rule-helpers-match-template).
type Jeton =
  | { type: "commentaire"; fin: number }
  | { type: "litteral"; fin: number; delimiteur: number }
  | { type: "code"; fin: number };

function finDeJeton(source: string, i: number): Jeton {
  const n = source.length;
  const c = source[i];
  if (c === "/" && source[i + 1] === "/") {
    const fin = source.indexOf("\n", i);
    return { type: "commentaire", fin: fin < 0 ? n : fin };
  }
  if (c === "/" && source[i + 1] === "*") {
    const fin = source.indexOf("*/", i + 2);
    return { type: "commentaire", fin: fin < 0 ? n : fin + 2 };
  }
  if (source.startsWith('"""', i)) {
    let j = i + 3;
    while (j < n && !source.startsWith('"""', j)) j += source[j] === "\\" ? 2 : 1;
    return { type: "litteral", fin: Math.min(n, j + 3), delimiteur: 3 };
  }
  if (c === '"' || c === "'") {
    let j = i + 1;
    while (j < n && source[j] !== c && source[j] !== "\n") j += source[j] === "\\" ? 2 : 1;
    return { type: "litteral", fin: Math.min(n, j + 1), delimiteur: 1 };
  }
  return { type: "code", fin: i + 1 };
}

function masquerJava(source: string, garderLitteraux = false): string {
  const out = source.split("");
  const effacer = (debut: number, fin: number) => {
    for (let k = debut; k < fin; k++) if (out[k] !== "\n" && out[k] !== "\r") out[k] = " ";
  };
  let i = 0;
  while (i < source.length) {
    const jeton = finDeJeton(source, i);
    if (jeton.type === "commentaire") effacer(i, jeton.fin);
    else if (jeton.type === "litteral" && !garderLitteraux) effacer(i + jeton.delimiteur, jeton.fin - jeton.delimiteur);
    i = jeton.fin;
  }
  return out.join("");
}

function masquerCommentaires(source: string): string {
  return masquerJava(source, true);
}

async function readOrEmpty(ctx: RuleContext, file: string): Promise<string> {
  try {
    return await ctx.readFile(file);
  } catch {
    return "";
  }
}

/** La section allowedDependencies de la source unique est un objet non vide de listes. */
function allowedSectionReadable(policy: string): boolean {
  try {
    const section = (JSON.parse(policy) as { allowedDependencies?: unknown }).allowedDependencies;
    return (
      !!section &&
      typeof section === "object" &&
      !Array.isArray(section) &&
      Object.keys(section).length > 0 &&
      Object.values(section as Record<string, unknown>).every((targets) => Array.isArray(targets))
    );
  } catch {
    return false;
  }
}

const COPIED_TABLE =
  /\b(?:private\s+)?static\s+final\s+[^;=]*?\b([A-Z][A-Z0-9_]*)\s*=\s*(?:Map\.ofEntries|Map\.of|Set\.of|List\.of)\s*\(\s*(?:Map\.entry\s*\(\s*)?"minos-/g;

export default {
  rules: {
    "allowed-dependency-tables-identical": {
      description:
        "ADR 0058 : ModuleArchitectureTest charge la politique de module-boundaries.json, source unique lue aussi par check-module-boundaries.py, et n'en recopie aucune table",
      severity: "error",
      async check(ctx) {
        if (!allowedSectionReadable(await readOrEmpty(ctx, POLICY))) {
          ctx.report.violation({
            message: `La section allowedDependencies est absente, vide ou illisible dans ${POLICY} : la politique unique (ADR 0058) ne peut pas être vérifiée.`,
            file: POLICY,
          });
          return;
        }
        const test = await readOrEmpty(ctx, TEST);
        const reader = await readOrEmpty(ctx, READER);
        if (!test || !reader) {
          ctx.report.violation({
            message: `${!test ? TEST : READER} est absent : la lecture de la politique unique par le test ArchUnit (ADR 0058) ne peut pas être vérifiée.`,
            file: !test ? TEST : READER,
          });
          return;
        }
        const code = masquerCommentaires(test);
        if (!/\bModuleBoundaryPolicy\s*\.\s*load\s*\(/.test(code)) {
          ctx.report.violation({
            message: `ModuleArchitectureTest ne charge plus la politique par ModuleBoundaryPolicy.load : il doit lire ${POLICY}.`,
            file: TEST,
            fix: `Charger la politique par ModuleBoundaryPolicy.load(Path.of("")) au lieu d'une table littérale.`,
          });
        }
        if (!/"module-boundaries\.json"/.test(masquerCommentaires(reader))) {
          ctx.report.violation({
            message: `ModuleBoundaryPolicy ne nomme plus module-boundaries.json : le test ArchUnit ne lit plus la source unique.`,
            file: READER,
          });
        }
        for (const match of code.matchAll(COPIED_TABLE)) {
          ctx.report.violation({
            message: `ModuleArchitectureTest déclare de nouveau la table de politique ${match[1]} : elle se lit dans ${POLICY} (ADR 0058, une seule politique).`,
            file: TEST,
            line: ligne(test, match.index ?? 0),
            fix: `Remplacer la table littérale ${match[1]} par la valeur chargée de ModuleBoundaryPolicy.`,
          });
        }
      },
    },
  },
} satisfies RuleSet;
