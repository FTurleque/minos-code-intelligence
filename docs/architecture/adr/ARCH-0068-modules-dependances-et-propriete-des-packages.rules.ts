/// <reference path="../rules.d.ts" />

// Ports des invariants A7 (check_reactor_modules), A3 (check_package_ownership) et A14 (check_package_roots)
// de scripts/architecture/check-module-boundaries.py, qui reste le gate de la CI. La liste des modules est lue dans la
// source unique de la politique de frontières (scripts/architecture/module-boundaries.json, AUD-ARC-04), la table
// PACKAGE_ROOTS_BY_MODULE dans le module de règles que le script importe (scripts/architecture/module_boundary_ratchets.py) ;
// aucune n'est recopiée ici.
// S'y ajoute le § 6 (règle A17 du même gate) : ModuleArchitectureTest charge cette source par ModuleBoundaryPolicy
// et n'en recopie aucune table.

const SCRIPT = "scripts/architecture/module_boundary_ratchets.py";
const POLICY = "scripts/architecture/module-boundaries.json";
const ROOT_POM = "pom.xml";
const TEST = "minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java";
const READER = "minos-app/src/test/java/com/minos/app/architecture/ModuleBoundaryPolicy.java";
const PACKAGE_DECLARATION = /^\s*package\s+([A-Za-z_][\w.]*)\s*;/;

/** Les modules de la section `modules` de la source unique, dans l'ordre ; vide si le fichier est illisible. */
function governedModules(policy: string): string[] {
  try {
    const parsed = JSON.parse(policy) as { modules?: unknown };
    if (!Array.isArray(parsed.modules)) return [];
    return parsed.modules.map((entry) => (entry as { name?: unknown }).name).filter(
      (name): name is string => typeof name === "string" && name.length > 0,
    );
  } catch {
    return [];
  }
}

// Copies de gabarit/fonctions-communes.ts, contrôlées par GEN-0088 (rule-helpers-match-template).
function reactorModules(pom: string): string[] {
  const withoutComments = pom.replace(/<!--[\s\S]*?-->/g, "");
  return [...withoutComments.matchAll(/<module>\s*([^<]*?)\s*<\/module>/g)].map((match) =>
    match[1].replace(/\/+$/, ""),
  );
}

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

/** Le groupId littéral du POM racine (hors <parent>), comme repository_group_id du script. */
function reactorGroupId(pom: string): string {
  const own = pom.replace(/<!--[\s\S]*?-->/g, "").replace(/<parent>[\s\S]*?<\/parent>/, "");
  const match = /<groupId>\s*([^<\s]+)\s*<\/groupId>/.exec(own);
  return match && !match[1].includes("${") ? match[1] : "";
}

/** Le dictionnaire PACKAGE_ROOTS_BY_MODULE du script : module -> racines (premier segment sous le groupId). */
function packageRootsByModule(script: string): Map<string, Set<string>> | null {
  const start = /^PACKAGE_ROOTS_BY_MODULE\s*:[^=\n]*=\s*\{/m.exec(script);
  if (!start) return null;
  const end = script.indexOf("\n}", start.index);
  if (end < 0) return null;
  const block = script.slice(start.index + start[0].length, end).replace(/#[^\n]*/g, "");
  const table = new Map<string, Set<string>>();
  for (const entry of block.matchAll(/"([^"]+)"\s*:\s*frozenset\(\s*(\{[^}]*\})?\s*\)/g)) {
    table.set(entry[1], new Set([...(entry[2] ?? "").matchAll(/"([^"]+)"/g)].map((match) => match[1])));
  }
  return table;
}

type Declaration = { module: string; file: string; line: number; pkg: string };

/** Première déclaration `package` de chaque source Java d'un dossier (main ou test) des modules gouvernés. */
async function declarations(ctx: RuleContext, modules: string[], folder: "main" | "test"): Promise<Declaration[]> {
  const matches = await ctx.grepFiles(PACKAGE_DECLARATION, `minos-*/src/${folder}/java/**/*.java`);
  const seen = new Set<string>();
  const result: Declaration[] = [];
  for (const match of matches) {
    const file = match.file.replace(/\\/g, "/");
    const module = file.split("/")[0];
    if (!modules.includes(module) || seen.has(file)) continue;
    const pkg = PACKAGE_DECLARATION.exec(match.content);
    if (!pkg) continue;
    seen.add(file);
    result.push({ module, file, line: match.line, pkg: pkg[1] });
  }
  return result;
}

async function modulesOrViolation(ctx: RuleContext, invariant: string): Promise<string[] | null> {
  const modules = governedModules(await readOrEmpty(ctx, POLICY));
  if (modules.length === 0) {
    ctx.report.violation({
      message: `La source de politique ${POLICY} est absente ou sans section modules : l'invariant ${invariant} ne peut pas être vérifié.`,
      file: POLICY,
    });
    return null;
  }
  return modules;
}

function ligne(texte: string, index: number): number {
  let l = 1;
  for (let k = 0; k < index; k++) if (texte[k] === "\n") l++;
  return l;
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
    "governed-modules-match-reactor": {
      description:
        "A7 : la liste des modules de module-boundaries.json est exactement l'ensemble des <modules> du pom.xml racine",
      severity: "error",
      async check(ctx) {
        const pom = await ctx.readFile(ROOT_POM);
        const governed = governedModules(await readOrEmpty(ctx, POLICY));
        if (governed.length === 0) {
          ctx.report.violation({
            message: `La source de politique ${POLICY} est absente ou sans section modules : l'invariant A7 ne peut pas être vérifié.`,
            file: POLICY,
          });
          return;
        }
        const reactor = reactorModules(pom);
        if (reactor.length === 0) {
          ctx.report.violation({
            message: `Aucun <module> utilisable dans ${ROOT_POM} : l'invariant A7 ne peut pas être vérifié.`,
            file: ROOT_POM,
          });
          return;
        }
        const duplicated = [...new Set(governed.filter((name, index) => governed.indexOf(name) !== index))];
        const missing = reactor.filter((name) => !governed.includes(name));
        const extra = governed.filter((name) => !reactor.includes(name));
        for (const name of duplicated) {
          ctx.report.violation({ message: `La section modules de ${POLICY} liste ${name} plusieurs fois.`, file: POLICY });
        }
        for (const name of missing) {
          ctx.report.violation({
            message: `Le module ${name} du reactor est absent de la section modules de ${POLICY} : il échappe à toutes les règles de frontière.`,
            file: POLICY,
            fix: `Ajouter { "name": "${name}", "family": ... } à la section modules de ${POLICY}.`,
          });
        }
        for (const name of extra) {
          ctx.report.violation({
            message: `La section modules de ${POLICY} liste ${name}, absent des <modules> de ${ROOT_POM}.`,
            file: POLICY,
            fix: `Retirer ${name} de la section modules de ${POLICY} ou l'ajouter au reactor.`,
          });
        }
      },
    },
    "one-package-one-module": {
      description:
        "A3 (§ 3) : un package n'est déclaré que par les sources de production d'un seul module ; un test vit dans le répertoire de son package et dans le module qui possède ce package (second exécutant de check_package_ownership)",
      severity: "error",
      async check(ctx) {
        const modules = await modulesOrViolation(ctx, "A3");
        if (!modules) return;
        const production = await declarations(ctx, modules, "main");
        if (production.length === 0) {
          ctx.report.violation({
            message: "Aucune déclaration `package` trouvée dans minos-*/src/main/java : l'invariant A3 ne peut pas être vérifié.",
          });
          return;
        }
        const owners = new Map<string, Map<string, Declaration>>();
        for (const declaration of production) {
          const byModule = owners.get(declaration.pkg) ?? new Map<string, Declaration>();
          if (!byModule.has(declaration.module)) byModule.set(declaration.module, declaration);
          owners.set(declaration.pkg, byModule);
        }
        for (const [pkg, byModule] of owners) {
          if (byModule.size < 2) continue;
          const sites = [...byModule.values()].map((site) => `${site.file}:${site.line}`).join(", ");
          for (const site of byModule.values()) {
            ctx.report.violation({
              message: `Le package ${pkg} est déclaré par les sources de production de ${byModule.size} modules (${[...byModule.keys()].join(", ")}) : ${sites}. La visibilité package traverserait un jar.`,
              file: site.file,
              line: site.line,
              fix: "Replier le package selon l'ADR 0068 § 3 : déplacer les classes dans le module le plus bas qui peut toutes les accueillir, sinon renommer le côté interne dans l'espace de noms de son module.",
            });
          }
        }
        for (const test of await declarations(ctx, modules, "test")) {
          const prefix = `${test.module}/src/test/java/`;
          const directory = test.file.slice(prefix.length).split("/").slice(0, -1).join(".");
          if (directory !== test.pkg) {
            ctx.report.violation({
              message: `Le test ${test.file} déclare le package ${test.pkg}, mais son répertoire correspond à ${directory || "<package par défaut>"}.`,
              file: test.file,
              line: test.line,
              fix: "Placer le test dans le répertoire de son package (ADR 0068 § 3).",
            });
            continue;
          }
          const byModule = owners.get(test.pkg);
          if (byModule && !byModule.has(test.module)) {
            ctx.report.violation({
              message: `Le test ${test.file} de ${test.module} est déclaré dans le package ${test.pkg}, dont la production appartient à ${[...byModule.keys()].join(", ")}.`,
              file: test.file,
              line: test.line,
              fix: `Déplacer le test dans le module qui possède ${test.pkg}, ou déplacer le code testé (ADR 0068 § 3).`,
            });
          }
        }
      },
    },
    "package-roots-owned-by-module": {
      description:
        "A14 (§ 5) : chaque package de production d'un module est sous une racine com.minos.<x> que ce module possède dans PACKAGE_ROOTS_BY_MODULE (second exécutant de check_package_roots)",
      severity: "error",
      async check(ctx) {
        const modules = await modulesOrViolation(ctx, "A14");
        if (!modules) return;
        const roots = packageRootsByModule(await ctx.readFile(SCRIPT));
        if (!roots || roots.size === 0) {
          ctx.report.violation({
            message: `La table PACKAGE_ROOTS_BY_MODULE est introuvable ou vide dans ${SCRIPT} : l'invariant A14 ne peut pas être vérifié.`,
            file: SCRIPT,
          });
          return;
        }
        const group = reactorGroupId(await ctx.readFile(ROOT_POM));
        if (!group) {
          ctx.report.violation({
            message: `Aucun <groupId> littéral dans ${ROOT_POM} : l'invariant A14 ne peut pas être vérifié.`,
            file: ROOT_POM,
          });
          return;
        }
        for (const module of roots.keys()) {
          if (!modules.includes(module)) {
            ctx.report.violation({
              message: `PACKAGE_ROOTS_BY_MODULE nomme ${module}, qui n'est pas un module gouverné (MODULES).`,
              file: SCRIPT,
              fix: `Retirer l'entrée "${module}" de PACKAGE_ROOTS_BY_MODULE, ou ajouter le module au reactor et à MODULES.`,
            });
          }
        }
        const reported = new Set<string>();
        for (const declaration of await declarations(ctx, modules, "main")) {
          const segment = declaration.pkg.startsWith(`${group}.`)
            ? declaration.pkg.slice(group.length + 1).split(".")[0]
            : "";
          const allowed = roots.get(declaration.module) ?? new Set<string>();
          const key = `${declaration.module}:${segment}`;
          if (allowed.has(segment) || reported.has(key)) continue;
          reported.add(key);
          ctx.report.violation({
            message: `${declaration.module} déclare le package ${declaration.pkg}, sous la racine ${group}.${segment || "<aucune>"} que ce module ne possède pas (racines : ${[...allowed].sort().join(", ") || "aucune"}).`,
            file: declaration.file,
            line: declaration.line,
            fix: `Créer le package sous une racine du module, de préférence son espace de noms ; une nouvelle racine est une décision (ADR 0068 § 5) qui s'ajoute à PACKAGE_ROOTS_BY_MODULE dans ${SCRIPT} par une modification relue citant sa raison.`,
          });
        }
      },
    },
    "allowed-dependency-tables-identical": {
      description:
        "§ 6 : ModuleArchitectureTest charge la politique de module-boundaries.json, source unique lue aussi par check-module-boundaries.py, et n'en recopie aucune table",
      severity: "error",
      async check(ctx) {
        if (!allowedSectionReadable(await readOrEmpty(ctx, POLICY))) {
          ctx.report.violation({
            message: `La section allowedDependencies est absente, vide ou illisible dans ${POLICY} : la politique unique (ADR 0068 § 6) ne peut pas être vérifiée.`,
            file: POLICY,
          });
          return;
        }
        const test = await readOrEmpty(ctx, TEST);
        const reader = await readOrEmpty(ctx, READER);
        if (!test || !reader) {
          ctx.report.violation({
            message: `${!test ? TEST : READER} est absent : la lecture de la politique unique par le test ArchUnit (ADR 0068 § 6) ne peut pas être vérifiée.`,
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
            message: `ModuleArchitectureTest déclare de nouveau la table de politique ${match[1]} : elle se lit dans ${POLICY} (ADR 0068 § 6, une seule politique).`,
            file: TEST,
            line: ligne(test, match.index ?? 0),
            fix: `Remplacer la table littérale ${match[1]} par la valeur chargée de ModuleBoundaryPolicy.`,
          });
        }
      },
    },
  },
} satisfies RuleSet;
