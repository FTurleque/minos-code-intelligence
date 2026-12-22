/// <reference path="../rules.d.ts" />

// ADR-0070 § 6 : WorkerSandboxQualification porte la limitation lisible par machine
// WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041, sortie publique stable à ne pas renommer
// (Don't). Second exécutant de scripts/docs/product-facts.py --check
// (check_sandbox_claims_match_the_code), qui reste le gate de la CI : une règle vérifie la
// limitation dans le code de production, l'autre que le gate l'exige toujours.

const LIMITATION = "WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041";
const CLASSE = "WorkerSandboxQualification.java";
const GATE = "scripts/docs/product-facts.py";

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

function contientLaLimitation(noeud: unknown): boolean {
  const n = noeud as { _type?: string; value?: unknown };
  return n?._type === "Constant" && typeof n.value === "string" && n.value.includes(LIMITATION);
}

export default {
  rules: {
    "decision-limitation-in-code": {
      description:
        "WorkerSandboxQualification porte le littéral public WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041, inchangé ; second exécutant de product-facts.py --check",
      severity: "error",
      async check(ctx) {
        const trouves = (await ctx.glob(`**/src/main/java/**/${CLASSE}`)).map((c) => c.replace(/\\/g, "/"));
        if (trouves.length !== 1) {
          ctx.report.violation({
            message: `${trouves.length} fichiers ${CLASSE} en production (attendu : un seul) : la limitation de l'ADR-0070 § 6 n'est pas localisable.`,
          });
          return;
        }
        const code = masquerCommentaires(await ctx.readFile(trouves[0]));
        if (!code.includes(`"${LIMITATION}"`)) {
          ctx.report.violation({
            message: `Le littéral "${LIMITATION}" a disparu de ${CLASSE} (hors commentaires) : c'est une sortie publique stable que l'ADR-0070 interdit de renommer.`,
            file: trouves[0],
            fix: `Rétablir la limitation "${LIMITATION}" dans l'unique branche de rétrogradation de WorkerSandboxQualification.`,
          });
        }
      },
    },
    "product-facts-requires-limitation": {
      description:
        "Le gate product-facts.py exige toujours le littéral WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041 (comparaison in / not in lue dans son AST Python, commentaires exclus)",
      severity: "error",
      async check(ctx) {
        const arbre = await ctx.ast(GATE, "python");
        const exigences = ctx.findAstNodes(arbre, "Compare").filter((comparaison) => {
          const operandes = [comparaison.left, ...((comparaison.comparators as unknown[]) ?? [])];
          return operandes.some(contientLaLimitation);
        });
        if (exigences.length === 0) {
          ctx.report.violation({
            message: `${GATE} ne compare plus aucun texte au littéral ${LIMITATION} : la CI n'exige plus la limitation de l'ADR-0070 § 6.`,
            file: GATE,
            fix: `Rétablir dans check_sandbox_claims_match_the_code le contrôle '"${LIMITATION}"' not in qualification.`,
          });
        }
      },
    },
  },
} satisfies RuleSet;
